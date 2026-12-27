use crate::app::state::{
    clock_hms, now_ms, AppState, DIAG_HISTORY_CAP, SVC_HISTORY_CAP, TERM_OUTPUT_CAP,
};
use crate::filesystem::browser::{
    clean_path, list_command, parse_ls, read_file_command, save_file_command,
};
use crate::filesystem::operations::encode_file_body;
use crate::models::{
    fmt_bytes, host_of, is_auth_err, DeviceInfo, DiagEntry, SvcOpRecord, UpdateState,
};
use crate::network::devices::{
    block_mac_command, parse_devices, speed_limit_command, DEVICES_COMMAND, SPEED_RATES,
};
use crate::network::diagnostics::{
    diagnostic_command, diagnostic_ok, sanitize_target, DIAG_TOOLS,
};
use crate::network::firewall::{
    block_ip_command, delete_rule_command, is_ipv4, nslookup_command, parse_firewall,
    parse_redirect_target, port_forward_command, redirect_command, LOAD_FW_COMMAND,
};
use crate::router::telemetry::{parse_telemetry, TELEMETRY_COMMAND};
use crate::services::manager::{boot_ssh_command, boot_state_from_output, root_password_command, SERVICE_OPS};
use crate::services::led::apply_led_color;
use crate::ssh::session::SshClient;
use crate::updater::{
    build_client, download_apk, fetch_latest_rust_release, is_update_available,
};
use std::path::Path;
use std::sync::atomic::Ordering;
use std::sync::Arc;
use std::time::{Duration, Instant};

pub enum Action {
    Verify { from_pull: bool },
    SubmitSshPassword,
    ToggleBootSsh(bool),
    StartExploit,
    FetchTelemetry { cpu_ram: bool, net: bool },
    RunTerminal(String),
    CancelTerminal,
    ClearTerminal,
    SaveTerminal,
    LoadDevices,
    ToggleDeviceBlock(DeviceInfo),
    ApplySpeedLimit { device: DeviceInfo, rate_idx: usize },
    LoadFirewall,
    DeleteFirewallRule { is_nat: bool, rule: String },
    BlockIp { ip: String, port: String },
    AddPortForward { ext: String, internal_ip: String, internal_port: String },
    AddRedirect { src: String, src_port: String, dst: String },
    RunDiagnostic { tool_idx: usize },
    LoadDir { path: String, push_back: bool },
    OpenFile { entry: crate::models::FileEntry },
    SaveFile { path: String, text: String },
    ApplyLed { base_color: u32, brightness: f32, turn_on: bool },
    RunService { op_index: usize },
    SetRootPassword(String),
    CheckUpdates,
    CancelUpdate,
    InstallApk { path: String },
    CopyText { label: String, text: String, toast: String },
    ClearSshPassword,
    ClearDataUsage,
}

pub type Wake = Arc<dyn Fn() + Send + Sync>;

struct Emitter {
    tx: tokio::sync::mpsc::UnboundedSender<crate::app::events::AppEvent>,
    wake: Wake,
}

impl Emitter {
    fn apply<F>(&self, f: F)
    where
        F: FnOnce(&mut AppState, &dyn crate::platform::Platform) + Send + 'static,
    {
        let _ = self
            .tx
            .send(crate::app::events::AppEvent::Apply(Box::new(f)));
        (self.wake)();
    }
}

impl Clone for Emitter {
    fn clone(&self) -> Self {
        Self {
            tx: self.tx.clone(),
            wake: self.wake.clone(),
        }
    }
}

pub struct Controller {
    runtime: tokio::runtime::Runtime,
    tx: tokio::sync::mpsc::UnboundedSender<crate::app::events::AppEvent>,
    rx: tokio::sync::mpsc::UnboundedReceiver<crate::app::events::AppEvent>,
    wake: Wake,
}

impl Controller {
    pub fn new(wake: Wake) -> Self {
        let runtime = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(4)
            .enable_all()
            .thread_name("jidu-net")
            .build()
            .expect("tokio runtime");
        let (tx, rx) = tokio::sync::mpsc::unbounded_channel();
        Self {
            runtime,
            tx,
            rx,
            wake,
        }
    }

    fn emitter(&self) -> Emitter {
        Emitter {
            tx: self.tx.clone(),
            wake: self.wake.clone(),
        }
    }

    pub fn drain(&mut self, state: &mut AppState, platform: &dyn crate::platform::Platform) -> bool {
        let mut any = false;
        while let Ok(event) = self.rx.try_recv() {
            any = true;
            match event {
                crate::app::events::AppEvent::Apply(effect) => effect(state, platform),
            }
        }
        any
    }

    pub fn tick(&mut self, state: &mut AppState, platform: &dyn crate::platform::Platform, overview_active: bool) {
        let expired = state.expire_banner();
        if overview_active
            && state.is_verified
            && state.is_app_foreground
            && !state.telemetry_paused
            && !state.telemetry_inflight
            && state
                .last_telemetry_fetch
                .map(|t| t.elapsed() >= Duration::from_millis(2500))
                .unwrap_or(true)
        {
            self.dispatch(
                Action::FetchTelemetry {
                    cpu_ram: false,
                    net: false,
                },
                state,
                platform,
            );
        }
        if state.verifying {
            (self.wake)();
        } else if expired {
            (self.wake)();
        }
    }

    pub fn dispatch(&mut self, action: Action, state: &mut AppState, platform: &dyn crate::platform::Platform) {
        match action {
            Action::Verify { from_pull } => self.start_verify(state, from_pull),
            Action::SubmitSshPassword => {
                let pw = state.ssh_pass_draft.clone();
                if pw.is_empty() {
                    return;
                }
                state.save_ssh_password(&pw);
                state.ssh_pass_prompt = false;
                self.start_verify(state, false);
            }
            Action::ToggleBootSsh(enable) => self.toggle_boot_ssh(enable, state),
            Action::StartExploit => self.start_exploit(state),
            Action::FetchTelemetry { cpu_ram, net } => self.fetch_telemetry(cpu_ram, net, state),
            Action::RunTerminal(raw) => self.run_terminal(raw, state),
            Action::CancelTerminal => {
                state.term_cancel_flag.store(true, Ordering::SeqCst);
                state.term_running = false;
            }
            Action::ClearTerminal => {
                state.term_out = "SSH session ready.\n".to_string();
            }
            Action::SaveTerminal => self.save_terminal(state, platform),
            Action::LoadDevices => self.load_devices(state),
            Action::ToggleDeviceBlock(dev) => self.toggle_device_block(dev, state),
            Action::ApplySpeedLimit { device, rate_idx } => self.apply_speed_limit(device, rate_idx, state),
            Action::LoadFirewall => self.load_firewall(state),
            Action::DeleteFirewallRule { is_nat, rule } => self.delete_firewall_rule(is_nat, rule, state),
            Action::BlockIp { ip, port } => self.block_ip(ip, port, state),
            Action::AddPortForward {
                ext,
                internal_ip,
                internal_port,
            } => self.add_port_forward(ext, internal_ip, internal_port, state),
            Action::AddRedirect { src, src_port, dst } => self.add_redirect(src, src_port, dst, state),
            Action::RunDiagnostic { tool_idx } => self.run_diagnostic(tool_idx, state),
            Action::LoadDir { path, push_back } => self.load_dir(path, push_back, state),
            Action::OpenFile { entry } => self.open_file(entry, state),
            Action::SaveFile { path, text } => self.save_file(path, text, state),
            Action::ApplyLed {
                base_color,
                brightness,
                turn_on,
            } => self.apply_led(base_color, brightness, turn_on, state),
            Action::RunService { op_index } => self.run_service(op_index, state),
            Action::SetRootPassword(pw) => self.set_root_password(pw, state),
            Action::CheckUpdates => self.check_and_download_update(state, platform),
            Action::CancelUpdate => {
                state.update_cancelled.store(true, Ordering::SeqCst);
            }
            Action::InstallApk { path } => {
                match platform.install_apk(Path::new(&path)) {
                    Ok(()) => {
                        state.update_state = UpdateState::Idle;
                    }
                    Err(e) => {
                        state.show_banner(format!("Install failed: {e}"), 0xFFEF4444, false);
                    }
                }
            }
            Action::CopyText { label, text, toast } => {
                platform.copy_text(&label, &text);
                state.show_banner(toast, 0xFF22C55E, true);
            }
            Action::ClearSshPassword => {
                state.clear_ssh_password();
                state.svc_out = "Saved SSH password cleared.".to_string();
                state.show_banner("Saved SSH password cleared", 0xFF2F81F7, true);
            }
            Action::ClearDataUsage => {}
        }
    }

    fn start_verify(&mut self, state: &mut AppState, from_pull: bool) {
        if !state.url_input.is_empty() {
            state.target_host = host_of(&state.url_input);
        }
        let host = state.target_host.clone();
        state.verifying = true;
        state.verify_error = None;
        if from_pull {
            state.refreshing_overview = true;
        }
        state.status_text = format!("Verifying {host}…");
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            verify_task(&em, host, password).await;
        });
    }

    fn toggle_boot_ssh(&mut self, enable: bool, state: &mut AppState) {
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(boot_ssh_command(enable)).await;
            em.apply(move |st, _| match res {
                Ok(out) => {
                    let on = boot_state_from_output(&out);
                    st.boot_ssh = on;
                    st.show_banner(
                        if on {
                            "SSH on Boot enabled"
                        } else {
                            "SSH on Boot disabled"
                        },
                        0xFF2F81F7,
                        true,
                    );
                }
                Err(e) => {
                    let msg = e.message();
                    st.handle_ssh_error(&msg);
                    st.show_banner("Failed to toggle Boot SSH", 0xFFEF4444, false);
                }
            });
        });
    }

    fn start_exploit(&mut self, state: &mut AppState) {
        if state.busy {
            return;
        }
        state.busy = true;
        state.exploit_progress = 0.08;
        state.prefs.set("last_url", &state.url_input);
        let _ = state.prefs.save();
        let url = state.url_input.clone();
        let pass = state.pass_input.clone();
        let host = host_of(&url);
        state.target_host = host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let sink_em = em.clone();
            let sink: crate::router::connection::LineSink = Arc::new(move |line: &str| {
                let line = line.to_string();
                let progress = if line.contains("[01]") {
                    Some(0.15)
                } else if line.contains("[03]") {
                    Some(0.30)
                } else if line.contains("[04]") {
                    Some(0.50)
                } else if line.contains("[06]") {
                    Some(0.72)
                } else if line.contains("[08]") {
                    Some(0.85)
                } else if line.contains("SSH ONLINE") {
                    Some(1.0)
                } else {
                    None
                };
                sink_em.apply(move |st, _| {
                    st.log(line);
                    if let Some(p) = progress {
                        st.exploit_progress = p;
                    }
                });
            });
            let res = crate::router::commands::unlock(&url, &pass, sink).await;
            match res {
                Ok(true) => {
                    let host_v = host.clone();
                    em.apply(move |st, _| {
                        st.exploit_progress = 1.0;
                        st.is_jailbroken = true;
                        st.prefs.set_bool("is_jailbroken", true);
                        st.prefs.set("jailbroken_host", &host_v);
                        let _ = st.prefs.save();
                    });
                    let host_pw = host.clone();
                    verify_task(&em, host_pw, password).await;
                }
                Ok(false) => {}
                Err(e) => {
                    let msg = e.message();
                    let em2 = em.clone();
                    em2.apply(move |st, _| {
                        st.log(format!("[err] {msg}"));
                        st.show_banner(format!("Exploit failed: {msg}"), 0xFFEF4444, false);
                    });
                }
            }
            em.apply(|st, _| {
                st.busy = false;
                st.exploit_progress = 0.0;
            });
        });
    }

    fn fetch_telemetry(&mut self, cpu_ram: bool, net: bool, state: &mut AppState) {
        if !state.is_verified || state.telemetry_inflight {
            return;
        }
        state.telemetry_inflight = true;
        if cpu_ram {
            state.refreshing_cpu_ram = true;
        }
        if net {
            state.refreshing_net = true;
        }
        state.last_telemetry_fetch = Some(Instant::now());
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            match client.exec(TELEMETRY_COMMAND).await {
                Ok(out) => {
                    let now = now_ms();
                    let stamp = clock_hms();
                    let mut acc = crate::router::telemetry::TelemetryAccum::default();
                    let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
                        parse_telemetry(&out, now, &stamp, &mut acc)
                    }));
                    match result {
                        Ok(update) => {
                            em.apply(move |st, _| {
                                st.telemetry_acc = acc;
                                st.apply_telemetry(update);
                            });
                        }
                        Err(_) => {
                            em.apply(|st, _| {
                                st.refreshing_cpu_ram = false;
                                st.refreshing_net = false;
                                st.telemetry_inflight = false;
                            });
                        }
                    }
                }
                Err(_) => {
                    em.apply(|st, _| {
                        st.refreshing_cpu_ram = false;
                        st.refreshing_net = false;
                        st.telemetry_inflight = false;
                    });
                }
            }
        });
    }

    fn run_terminal(&mut self, raw: String, state: &mut AppState) {
        let c = raw.trim().to_string();
        if c.is_empty() || state.term_running {
            return;
        }
        state.term_cmd.clear();
        state.record_terminal_history(&c);
        state.term_cancel_flag.store(false, Ordering::SeqCst);
        state.term_running = true;
        state.term_out.push_str(&format!("\n$ {c}\n"));
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let cancel = state.term_cancel_flag.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let started = Instant::now();
            let client = SshClient::new(&host, &password);
            let res = client.exec(&c).await;
            let dt = started.elapsed().as_millis() as u64;
            em.apply(move |st, _| {
                let cancelled = cancel.load(Ordering::SeqCst);
                match res {
                    Ok(out) => {
                        if !cancelled {
                            st.term_exec_duration_ms = dt;
                            let mut next = st.term_out.clone();
                            if out.is_empty() {
                                next.push_str("(ok)\n");
                            } else {
                                next.push_str(&out);
                            }
                            st.term_out = cap_tail(next, TERM_OUTPUT_CAP);
                        } else {
                            st.term_out.push_str("[stopped]\n");
                        }
                    }
                    Err(e) => {
                        let msg = e.message();
                        st.term_exec_duration_ms = dt;
                        st.term_out.push_str(&format!("[err] {msg}\n"));
                        st.handle_ssh_error(&msg);
                    }
                }
                st.term_running = false;
            });
        });
    }

    fn save_terminal(&mut self, state: &mut AppState, platform: &dyn crate::platform::Platform) {
        let name = format!("jidu-term-{}.txt", crate::app::state::file_stamp());
        match platform.save_download(&name, &state.term_out) {
            Ok(msg) => state.show_banner(msg, 0xFF22C55E, true),
            Err(_) => {
                platform.copy_text("term", &state.term_out);
                state.show_banner("Saved to clipboard", 0xFF22C55E, true);
            }
        }
    }

    fn load_devices(&mut self, state: &mut AppState) {
        if state.devices_inflight {
            return;
        }
        state.devices_inflight = true;
        state.loading_devices = true;
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(DEVICES_COMMAND).await;
            let stamp = clock_hms();
            em.apply(move |st, _| {
                st.devices_inflight = false;
                st.loading_devices = false;
                match res {
                    Ok(out) => {
                        let list = parse_devices(&out);
                        for d in &list {
                            st.device_history
                                .insert(d.mac.clone(), format!("Seen {stamp} • {}", d.ip));
                        }
                        st.devices = list;
                        st.devices_version = st.devices_version.wrapping_add(1);
                    }
                    Err(e) => {
                        let msg = e.message();
                        st.handle_ssh_error(&msg);
                    }
                }
            });
        });
    }

    fn toggle_device_block(&mut self, dev: DeviceInfo, state: &mut AppState) {
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        let was_blocked = dev.blocked;
        let name = dev.name.clone();
        let cmd = block_mac_command(&dev.mac, was_blocked);
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            let refreshed = if res.is_ok() {
                client.exec(DEVICES_COMMAND).await.ok()
            } else {
                None
            };
            let stamp = clock_hms();
            em.apply(move |st, _| match res {
                Ok(_) => {
                    st.show_banner(
                        if was_blocked {
                            format!("Unblocked {name}")
                        } else {
                            format!("Blocked {name}")
                        },
                        0xFF2F81F7,
                        true,
                    );
                    if let Some(out) = refreshed {
                        let list = parse_devices(&out);
                        for d in &list {
                            st.device_history
                                .insert(d.mac.clone(), format!("Seen {stamp} • {}", d.ip));
                        }
                        st.devices = list;
                        st.devices_version = st.devices_version.wrapping_add(1);
                    }
                }
                Err(e) => {
                    st.handle_ssh_error(&e.message());
                }
            });
        });
    }

    fn apply_speed_limit(&mut self, dev: DeviceInfo, rate_idx: usize, state: &mut AppState) {
        let Some((label, rate)) = SPEED_RATES.get(rate_idx).copied() else {
            return;
        };
        let cmd = speed_limit_command(&dev.ip, rate);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        let name = dev.name.clone();
        let label = label.to_string();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            if let Ok(res) = client.exec(&cmd).await {
                em.apply(move |st, _| {
                    st.net_out = if res.is_empty() {
                        format!("Applied {label}")
                    } else {
                        res
                    };
                    st.show_banner(format!("{name} limit: {label}"), 0xFF22C55E, true);
                });
            }
        });
    }

    fn load_firewall(&mut self, state: &mut AppState) {
        if state.fw_inflight {
            return;
        }
        state.fw_inflight = true;
        state.loading_fw = true;
        state.fw_error = None;
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(LOAD_FW_COMMAND).await;
            em.apply(move |st, _| {
                st.fw_inflight = false;
                st.loading_fw = false;
                match res {
                    Ok(out) => {
                        let view = parse_firewall(&out);
                        st.fw_rules = view.filter_rules;
                        st.redir_rules = view.nat_rules;
                        st.fw_version = st.fw_version.wrapping_add(1);
                    }
                    Err(e) => {
                        let msg = e.message();
                        st.fw_error = Some(msg.clone());
                        st.handle_ssh_error(&msg);
                    }
                }
            });
        });
    }

    fn delete_firewall_rule(&mut self, is_nat: bool, rule: String, state: &mut AppState) {
        let Some(cmd) = delete_rule_command(is_nat, &rule) else {
            return;
        };
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            let refreshed = if res.is_ok() {
                client.exec(LOAD_FW_COMMAND).await.ok()
            } else {
                None
            };
            em.apply(move |st, _| match res {
                Ok(_) => {
                    if let Some(out) = refreshed {
                        let view = parse_firewall(&out);
                        st.fw_rules = view.filter_rules;
                        st.redir_rules = view.nat_rules;
                        st.fw_version = st.fw_version.wrapping_add(1);
                    }
                    st.show_banner("Rule removed", 0xFFF59E0B, true);
                }
                Err(e) => {
                    st.handle_ssh_error(&e.message());
                    st.show_banner("Failed to delete rule", 0xFFEF4444, false);
                }
            });
        });
    }

    fn block_ip(&mut self, ip: String, port: String, state: &mut AppState) {
        let Some(cmd) = block_ip_command(&ip, &port) else {
            return;
        };
        let sanitized = crate::network::firewall::sanitize_ipv4_input(&ip);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            if client.exec(&cmd).await.is_ok() {
                let refreshed = client.exec(LOAD_FW_COMMAND).await.ok();
                em.apply(move |st, _| {
                    if let Some(out) = refreshed {
                        let view = parse_firewall(&out);
                        st.fw_rules = view.filter_rules;
                        st.redir_rules = view.nat_rules;
                        st.fw_version = st.fw_version.wrapping_add(1);
                    }
                    st.show_banner(format!("Blocked {sanitized}"), 0xFFEF4444, true);
                });
            }
        });
    }

    fn add_port_forward(&mut self, ext: String, internal_ip: String, internal_port: String, state: &mut AppState) {
        let Some(cmd) = port_forward_command(&ext, &internal_ip, &internal_port) else {
            return;
        };
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        let desc = format!("Forward {ext} -> {internal_ip}:{internal_port} added");
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            if let Ok(r) = client.exec(&cmd).await {
                em.apply(move |st, _| {
                    st.net_out = if r.is_empty() { "Added".to_string() } else { r };
                    st.show_banner(desc, 0xFF22C55E, true);
                });
            }
        });
    }

    fn add_redirect(&mut self, src: String, src_port: String, dst: String, state: &mut AppState) {
        let raw = dst.trim().to_string();
        if raw.is_empty() {
            return;
        }
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let target = parse_redirect_target(&raw, &src_port);
            let client = SshClient::new(&host, &password);
            let mut ip = target.host.clone();
            if !is_ipv4(&ip) {
                match client.exec(&nslookup_command(&ip)).await {
                    Ok(out) => ip = out.trim().to_string(),
                    Err(_) => ip = String::new(),
                }
            }
            if is_ipv4(&ip) {
                let cmd = redirect_command(&src, &src_port, &ip, &target.port);
                match client.exec(&cmd).await {
                    Ok(res) => {
                        let dest = format!("{ip}:{}", target.port);
                        em.apply(move |st, _| {
                            st.net_out = if res.is_empty() {
                                format!("Redirect -> {dest}")
                            } else {
                                res
                            };
                            st.show_banner(
                                format!("Redirect applied -> {dest}"),
                                0xFF22C55E,
                                true,
                            );
                        });
                    }
                    Err(e) => {
                        let msg = e.message();
                        em.apply(move |st, _| {
                            st.net_out = format!("[err] {msg}");
                            st.handle_ssh_error(&msg);
                        });
                    }
                }
            } else {
                let h = target.host.clone();
                em.apply(move |st, _| {
                    st.net_out = format!("Could not resolve {h}");
                    st.show_banner(format!("Could not resolve {h}"), 0xFFEF4444, false);
                });
            }
        });
    }

    fn run_diagnostic(&mut self, tool_idx: usize, state: &mut AppState) {
        let Some(tool) = DIAG_TOOLS.get(tool_idx).copied() else {
            return;
        };
        let target = sanitize_target(&state.net_host);
        let cmd = diagnostic_command(tool.base, &state.net_host);
        state.active_diag_tool = Some(tool.label.to_string());
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let started = Instant::now();
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            let dt = started.elapsed().as_millis() as u64;
            let stamp = clock_hms();
            em.apply(move |st, _| {
                st.active_diag_tool = None;
                match res {
                    Ok(out) => {
                        let ok = diagnostic_ok(&out);
                        st.last_diag_ok = Some(ok);
                        st.last_diag_ms = dt;
                        st.net_out = if out.is_empty() {
                            "(no output)".to_string()
                        } else {
                            out
                        };
                        st.diag_history.insert(
                            0,
                            DiagEntry {
                                tool: tool.label.to_string(),
                                target: target.clone(),
                                duration_ms: dt,
                                ok,
                                output: st.net_out.clone(),
                                time: stamp,
                            },
                        );
                        if st.diag_history.len() > DIAG_HISTORY_CAP {
                            st.diag_history.truncate(DIAG_HISTORY_CAP);
                        }
                    }
                    Err(e) => {
                        let msg = e.message();
                        st.last_diag_ok = Some(false);
                        st.last_diag_ms = dt;
                        st.net_out = format!("[err] {msg}");
                        st.handle_ssh_error(&msg);
                    }
                }
            });
        });
    }

    fn load_dir(&mut self, path: String, push_back: bool, state: &mut AppState) {
        let clean = clean_path(&path);
        if push_back && state.fm_path != clean {
            state.fm_back_stack.push(state.fm_path.clone());
        }
        state.loading_files = true;
        state.files_inflight = true;
        state.fm_error = None;
        state.fm_selection_mode = false;
        state.fm_selected_paths.clear();
        let cmd = list_command(&clean);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            let parsed: Result<Vec<crate::models::FileEntry>, String> = match res {
                Ok(out) => parse_ls(&out, &clean),
                Err(e) => Err(e.message()),
            };
            let ssh_err = match &parsed {
                Err(e) if e.starts_with("ssh ") => Some(e.clone()),
                _ => None,
            };
            em.apply(move |st, _| {
                st.loading_files = false;
                st.files_inflight = false;
                match parsed {
                    Ok(entries) => {
                        st.fm_path = clean;
                        st.fm_entries = entries;
                        st.files_version = st.files_version.wrapping_add(1);
                    }
                    Err(e) => {
                        st.fm_error = Some(e.clone());
                        if let Some(msg) = ssh_err {
                            st.handle_ssh_error(&msg);
                        }
                    }
                }
            });
        });
    }

    fn open_file(&mut self, entry: crate::models::FileEntry, state: &mut AppState) {
        let path = entry.path;
        let cmd = read_file_command(&path);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            match client.exec(&cmd).await {
                Ok(content) => {
                    em.apply(move |st, _| {
                        st.editing_file = Some((path, content));
                    });
                }
                Err(e) => {
                    let msg = e.message();
                    em.apply(move |st, _| {
                        st.handle_ssh_error(&msg);
                    });
                }
            }
        });
    }

    fn save_file(&mut self, path: String, text: String, state: &mut AppState) {
        let b64 = encode_file_body(&text);
        let cmd = save_file_command(&path, &b64);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let current_dir = state.fm_path.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            let refreshed = if res.is_ok() {
                client.exec(&list_command(&current_dir)).await.ok()
            } else {
                None
            };
            em.apply(move |st, _| match res {
                Ok(_) => {
                    if let Some(out) = refreshed {
                        if let Ok(entries) = parse_ls(&out, &current_dir) {
                            st.fm_path = current_dir.clone();
                            st.fm_entries = entries;
                            st.files_version = st.files_version.wrapping_add(1);
                        }
                    }
                    st.show_banner(format!("Saved {path}"), 0xFF22C55E, true);
                }
                Err(e) => {
                    st.handle_ssh_error(&e.message());
                    st.show_banner("Failed to save file", 0xFFEF4444, false);
                }
            });
        });
    }

    fn apply_led(&mut self, base_color: u32, brightness: f32, turn_on: bool, state: &mut AppState) {
        let final_color = state.prepare_led(base_color, brightness, turn_on);
        let enabled = state.led_enabled;
        state.led_busy = true;
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let outcome = apply_led_color(&client, final_color).await;
            let lines = outcome.lines();
            let ok = outcome.ok();
            em.apply(move |st, _| {
                for line in lines {
                    st.log(line);
                }
                st.led_busy = false;
                if ok {
                    st.show_banner(
                        if enabled { "LED updated" } else { "LED turned off" },
                        0xFF22C55E,
                        true,
                    );
                } else {
                    st.show_banner("LED command failed", 0xFFEF4444, false);
                }
            });
        });
    }

    fn run_service(&mut self, op_index: usize, state: &mut AppState) {
        let Some(op) = SERVICE_OPS.get(op_index) else {
            return;
        };
        let name = op.label.to_string();
        let command = op.command.to_string();
        if state.svc_status_map.get(&name) == Some(&crate::models::ServiceStatus::Running) {
            return;
        }
        state
            .svc_status_map
            .insert(name.clone(), crate::models::ServiceStatus::Running);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let stamp = clock_hms();
            let client = SshClient::new(&host, &password);
            let res = client.exec(&command).await;
            let name2 = name.clone();
            em.apply(move |st, _| match res {
                Ok(out) => {
                    st.svc_status_map
                        .insert(name2.clone(), crate::models::ServiceStatus::Success);
                    st.svc_out = if out.is_empty() {
                        "(done)".to_string()
                    } else {
                        out
                    };
                    st.svc_history.insert(
                        0,
                        SvcOpRecord {
                            name: name2.clone(),
                            status: "Success".to_string(),
                            ok: true,
                            time: stamp.clone(),
                        },
                    );
                    if st.svc_history.len() > SVC_HISTORY_CAP {
                        st.svc_history.truncate(SVC_HISTORY_CAP);
                    }
                    st.show_banner(format!("{name2} completed"), 0xFF22C55E, true);
                }
                Err(e) => {
                    let msg = e.message();
                    st.svc_status_map
                        .insert(name2.clone(), crate::models::ServiceStatus::Error);
                    st.svc_out = format!("[err] {msg}");
                    st.svc_history.insert(
                        0,
                        SvcOpRecord {
                            name: name2.clone(),
                            status: msg.clone(),
                            ok: false,
                            time: stamp.clone(),
                        },
                    );
                    if st.svc_history.len() > SVC_HISTORY_CAP {
                        st.svc_history.truncate(SVC_HISTORY_CAP);
                    }
                    st.handle_ssh_error(&msg);
                }
            });
        });
    }

    fn set_root_password(&mut self, pw: String, state: &mut AppState) {
        let cmd = root_password_command(&pw);
        let host = state.target_host.clone();
        let password = state.ssh_password.clone();
        let em = self.emitter();
        self.runtime.spawn(async move {
            let client = SshClient::new(&host, &password);
            let res = client.exec(&cmd).await;
            em.apply(move |st, _| match res {
                Ok(r) => {
                    st.svc_out = if r.is_empty() {
                        "Password updated".to_string()
                    } else {
                        r
                    };
                    st.show_banner("Root password updated", 0xFF22C55E, true);
                }
                Err(e) => {
                    let msg = e.message();
                    st.svc_out = format!("[err] {msg}");
                    st.handle_ssh_error(&msg);
                }
            });
        });
    }

    fn check_and_download_update(&mut self, state: &mut AppState, platform: &dyn crate::platform::Platform) {
        if state.update_state.is_busy() {
            return;
        }
        state.update_cancelled.store(false, Ordering::SeqCst);
        state.update_state = UpdateState::Checking;
        state.log("[upd] checking…");
        state.show_banner("Checking GitHub releases…", 0xFF2F81F7, false);
        let em = self.emitter();
        let version = state.app_version.clone();
        let cancel = state.update_cancelled.clone();
        let cache = platform.cache_dir();
        self.runtime.spawn(async move {
            let client = match build_client(Some(Duration::from_secs(20))) {
                Ok(c) => c,
                Err(e) => {
                    let msg = e.message();
                    em.apply(move |st, _| {
                        st.update_state = UpdateState::Failed(msg);
                    });
                    return;
                }
            };
            let release = fetch_latest_rust_release(&client).await;
            let rel = match release {
                Ok(r) => r,
                Err(e) => {
                    let msg = e.message();
                    em.apply(move |st, _| {
                        st.log(format!("[upd] {msg}"));
                        st.update_state = UpdateState::Failed(msg.clone());
                        st.show_banner(format!("Update failed: {msg}"), 0xFFEF4444, false);
                    });
                    return;
                }
            };
            if !is_update_available(&rel.tag, &version) {
                let tag = rel.tag.clone();
                em.apply(move |st, _| {
                    st.update_state = UpdateState::Idle;
                    st.log(format!("[upd] up to date ({tag})"));
                    st.show_banner(format!("Already on latest ({tag})"), 0xFF22C55E, true);
                });
                return;
            }
            let tag = rel.tag.clone();
            let apk_size = rel.apk_size;
            let apk_url = rel.apk_url.clone();
            let tag_for_events = tag.clone();
            em.apply(move |st, _| {
                st.log(format!("[upd] downloading {tag}…"));
                st.update_state = UpdateState::Downloading {
                    tag: tag.clone(),
                    progress: 0.0,
                    downloaded: 0,
                    total: apk_size.unwrap_or(0),
                };
            });
            let dl_client = match build_client(Some(Duration::from_secs(300))) {
                Ok(c) => c,
                Err(e) => {
                    let msg = e.message();
                    em.apply(move |st, _| {
                        st.update_state = UpdateState::Failed(msg);
                    });
                    return;
                }
            };
            let progress_em = em.clone();
            let progress_tag = tag_for_events.clone();
            let result = download_apk(
                &dl_client,
                &apk_url,
                &cache,
                apk_size,
                &cancel,
                move |copied, total| {
                    let frac = if total > 0 {
                        (copied as f32 / total as f32).clamp(0.0, 1.0)
                    } else {
                        0.0
                    };
                    let tag = progress_tag.clone();
                    progress_em.apply(move |st, _| {
                        if let UpdateState::Downloading { .. } = st.update_state {
                            st.update_state = UpdateState::Downloading {
                                tag,
                                progress: frac,
                                downloaded: copied,
                                total,
                            };
                        }
                    });
                },
            )
            .await;
            match result {
                Ok(apk) => {
                    let file = apk.path.to_string_lossy().into_owned();
                    let tag = tag_for_events;
                    em.apply(move |st, _| {
                        st.prefs.set("last_release_tag", &tag);
                        let _ = st.prefs.save();
                        st.update_state = UpdateState::Ready { tag, file };
                    });
                }
                Err(crate::updater::UpdateError::Cancelled) => {
                    em.apply(|st, _| {
                        st.update_state = UpdateState::Idle;
                        st.show_banner("Download cancelled", 0xFFF59E0B, false);
                    });
                }
                Err(e) => {
                    let msg = e.message();
                    em.apply(move |st, _| {
                        st.log(format!("[upd] {msg}"));
                        st.update_state = UpdateState::Failed(msg.clone());
                        st.show_banner(format!("Update failed: {msg}"), 0xFFEF4444, false);
                    });
                }
            }
        });
    }
}

async fn verify_task(em: &Emitter, host: String, password: String) {
    if !crate::ssh::session::ssh_port_open(&host).await {
        let h = host.clone();
        em.apply(move |st, _| {
            st.verifying = false;
            st.refreshing_overview = false;
            st.is_verified = false;
            st.verify_error = Some(format!("SSH port 22 closed on {h}"));
            st.status_text = if st.is_jailbroken {
                "Saved • Offline".to_string()
            } else {
                "Not Jailbroken".to_string()
            };
        });
        return;
    }
    let client = SshClient::new(&host, &password);
    match client.verify_root().await {
        Ok((info, _raw)) => {
            if info.is_root() {
                let host2 = host.clone();
                em.apply(move |st, _| {
                    st.apply_verify_success(&host2, info);
                });
                let host3 = host.clone();
                let pw3 = password.clone();
                let boot_client = SshClient::new(&host3, &pw3);
                if let Ok(out) = boot_client
                    .exec(crate::services::manager::BOOT_SSH_CHECK_COMMAND)
                    .await
                {
                    let on = boot_state_from_output(&out);
                    em.apply(move |st, _| {
                        st.boot_ssh = on;
                    });
                }
                if let Ok(out) = SshClient::new(&host, &password).exec(TELEMETRY_COMMAND).await {
                    let now = now_ms();
                    let stamp = clock_hms();
                    let mut acc = crate::router::telemetry::TelemetryAccum::default();
                    if let Ok(update) = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
                        parse_telemetry(&out, now, &stamp, &mut acc)
                    })) {
                        em.apply(move |st, _| {
                            st.telemetry_acc = acc;
                            st.apply_telemetry(update);
                        });
                    }
                }
            } else {
                let msg = format!("SSH connected as uid={} instead of root", info.uid);
                em.apply(move |st, _| {
                    st.verifying = false;
                    st.refreshing_overview = false;
                    st.is_verified = false;
                    st.verify_error = Some(msg.clone());
                    st.status_text = "Unverified".to_string();
                });
            }
        }
        Err(e) => {
            let msg = e.message();
            let auth = is_auth_err(&msg);
            em.apply(move |st, _| {
                st.apply_verify_failure(msg.clone(), auth);
                st.handle_ssh_error(&msg);
            });
        }
    }
}

pub fn cap_tail(mut s: String, cap: usize) -> String {
    if s.len() <= cap {
        return s;
    }
    let mut idx = s.len() - cap;
    while idx < s.len() && !s.is_char_boundary(idx) {
        idx += 1;
    }
    s.drain(0..idx);
    s
}

pub fn format_progress(downloaded: u64, total: u64) -> String {
    if total > 0 {
        format!("{} / {}", fmt_bytes(downloaded), fmt_bytes(total))
    } else {
        fmt_bytes(downloaded)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::sync::atomic::AtomicBool;

    fn run_controller() -> Controller {
        Controller::new(Arc::new(|| {}))
    }

    #[test]
    fn cap_tail_preserves_utf8_and_length() {
        let s = "é".repeat(30_000);
        let out = cap_tail(s, 24_000);
        assert_eq!(out.len(), 24_000);
        assert!(out.chars().all(|c| c == 'é'));
    }

    #[test]
    fn shell_task_result_applies_to_state() {
        let mut c = run_controller();
        let mut st = AppState::new(crate::storage::Prefs::in_memory(), "1.0.0".into());
        let em = c.emitter();
        let flag = Arc::new(AtomicBool::new(false));
        let f2 = flag.clone();
        em.apply(move |st, _| {
            st.term_out = format!("{} done", f2.load(Ordering::SeqCst));
        });
        let platform = crate::platform::HostPlatform::default();
        std::thread::sleep(Duration::from_millis(20));
        assert!(c.drain(&mut st, &platform));
        assert_eq!(st.term_out, "false done");
        assert_eq!(format_progress(2048, 4096), "2.0 KB / 4.0 KB");
        assert_eq!(format_progress(2048, 0), "2.0 KB");
    }
}
