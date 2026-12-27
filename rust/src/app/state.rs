use crate::models::{
    cmp_ver, parse_ver, BannerState, DeviceInfo, DiagEntry, FileEntry, NetSection, Screen,
    ServiceStatus, SvcOpRecord, TelemetrySample, UpdateState, VerifyInfo,
};
use crate::router::telemetry::TelemetryAccum;
use crate::storage::Prefs;
use std::collections::{BTreeMap, VecDeque};
use std::path::PathBuf;
use std::sync::atomic::AtomicBool;
use std::sync::Arc;
use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

pub const TERM_OUTPUT_CAP: usize = 24_000;
pub const TERM_HISTORY_CAP: usize = 20;
pub const LOG_CAP: usize = 160;
pub const HIST_CAP: usize = 180;
pub const DIAG_HISTORY_CAP: usize = 12;
pub const SVC_HISTORY_CAP: usize = 15;
pub const LED_HISTORY_CAP: usize = 6;
pub const BANNER_MS: u64 = 2400;

pub fn now_ms() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}

pub fn clock_hms() -> String {
    let secs = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as libc::time_t)
        .unwrap_or(0);
    unsafe {
        let mut tm: libc::tm = std::mem::zeroed();
        libc::localtime_r(&secs, &mut tm);
        format!("{:02}:{:02}:{:02}", tm.tm_hour, tm.tm_min, tm.tm_sec)
    }
}

pub fn file_stamp() -> String {
    let secs = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs() as libc::time_t)
        .unwrap_or(0);
    unsafe {
        let mut tm: libc::tm = std::mem::zeroed();
        libc::localtime_r(&secs, &mut tm);
        format!(
            "{:04}{:02}{:02}-{:02}{:02}{:02}",
            tm.tm_year + 1900,
            tm.tm_mon + 1,
            tm.tm_mday,
            tm.tm_hour,
            tm.tm_min,
            tm.tm_sec
        )
    }
}

pub fn parse_iso_epoch_ms(s: &str) -> u64 {
    let bytes = s.as_bytes();
    if bytes.len() < 19 {
        return 0;
    }
    let num = |a: usize, b: usize| -> i64 { s[a..b].parse::<i64>().unwrap_or(0) };
    let (y, m, d) = (num(0, 4), num(5, 7), num(8, 10));
    let (hh, mm, ss) = (num(11, 13), num(14, 16), num(17, 19));
    let days = days_from_civil(y, m, d);
    let secs = days * 86_400 + hh * 3600 + mm * 60 + ss;
    (secs.max(0) as u64) * 1000
}

fn days_from_civil(y: i64, m: i64, d: i64) -> i64 {
    let y = if m <= 2 { y - 1 } else { y };
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = y - era * 400;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468
}

#[derive(Debug)]
pub struct AppState {
    pub prefs: Prefs,
    pub app_version: String,
    pub is_app_foreground: bool,
    pub target_host: String,
    pub url_input: String,
    pub pass_input: String,
    pub is_jailbroken: bool,
    pub is_verified: bool,
    pub verifying: bool,
    pub verify_error: Option<String>,
    pub status_text: String,
    pub model_text: String,
    pub latency_ms: u64,
    pub connected_since_ms: u64,
    pub boot_ssh: bool,
    pub busy: bool,
    pub exploit_progress: f32,
    pub compact_dashboard: bool,
    pub show_chart_widget: bool,
    pub show_storage_widget: bool,
    pub show_unlock_widget: bool,
    pub logs: VecDeque<String>,
    pub telemetry_paused: bool,
    pub telemetry_range_idx: usize,
    pub refreshing_overview: bool,
    pub refreshing_cpu_ram: bool,
    pub refreshing_net: bool,
    pub telemetry_pulse: u32,
    pub cpu_text: String,
    pub cpu_raw: f32,
    pub ram_text: String,
    pub ram_pct: i32,
    pub ram_used_label: String,
    pub ram_total_label: String,
    pub dl_text: String,
    pub dl_raw_kb: f32,
    pub ul_text: String,
    pub ul_raw_kb: f32,
    pub uptime_text: String,
    pub load_text: String,
    pub disk_text: String,
    pub disk_avail_text: String,
    pub disk_pct: i32,
    pub disk_details: String,
    pub cpu_hist: Vec<TelemetrySample>,
    pub ram_hist: Vec<TelemetrySample>,
    pub dl_hist: Vec<TelemetrySample>,
    pub ul_hist: Vec<TelemetrySample>,
    pub telemetry_acc: TelemetryAccum,
    pub ssh_password: String,
    pub ssh_pass_prompt: bool,
    pub ssh_pass_draft: String,
    pub term_out: String,
    pub term_cmd: String,
    pub term_running: bool,
    pub term_cancel_flag: Arc<AtomicBool>,
    pub term_exec_duration_ms: u64,
    pub term_expanded: bool,
    pub term_font_size_sp: i32,
    pub term_theme_idx: usize,
    pub term_search_query: String,
    pub term_history: Vec<String>,
    pub net_section: NetSection,
    pub devices: Vec<DeviceInfo>,
    pub devices_version: u64,
    pub device_history: BTreeMap<String, String>,
    pub loading_devices: bool,
    pub device_query: String,
    pub device_sort_idx: usize,
    pub device_filter_blocked: bool,
    pub detail_device: Option<DeviceInfo>,
    pub speed_target: Option<DeviceInfo>,
    pub fw_rules: Vec<String>,
    pub redir_rules: Vec<String>,
    pub fw_version: u64,
    pub fw_query: String,
    pub fw_error: Option<String>,
    pub loading_fw: bool,
    pub show_block_dialog: bool,
    pub show_fwd_dialog: bool,
    pub show_redir_dialog: bool,
    pub pending_delete_fw: Option<(bool, String)>,
    pub net_out: String,
    pub net_host: String,
    pub active_diag_tool: Option<String>,
    pub last_diag_ok: Option<bool>,
    pub last_diag_ms: u64,
    pub diag_history: Vec<DiagEntry>,
    pub fm_path: String,
    pub fm_back_stack: Vec<String>,
    pub fm_entries: Vec<FileEntry>,
    pub files_version: u64,
    pub fm_selected_paths: Vec<String>,
    pub fm_selection_mode: bool,
    pub loading_files: bool,
    pub fm_error: Option<String>,
    pub fm_search: String,
    pub fm_sort_idx: usize,
    pub editing_file: Option<(String, String)>,
    pub props_entry: Option<FileEntry>,
    pub led_base_color: u32,
    pub led_applied_color: u32,
    pub led_brightness: f32,
    pub led_enabled: bool,
    pub led_busy: bool,
    pub led_history: Vec<u32>,
    pub svc_out: String,
    pub svc_status_map: BTreeMap<String, ServiceStatus>,
    pub svc_history: Vec<SvcOpRecord>,
    pub confirm_reboot: bool,
    pub show_root_pw_dialog: bool,
    pub update_state: UpdateState,
    pub update_cancelled: Arc<AtomicBool>,
    pub banner: Option<BannerState>,
    pub banner_until: Option<Instant>,
    pub telemetry_inflight: bool,
    pub devices_inflight: bool,
    pub fw_inflight: bool,
    pub files_inflight: bool,
    pub last_telemetry_fetch: Option<Instant>,
    pub last_boot_check: Option<Instant>,
}

impl AppState {
    pub fn new(prefs: Prefs, app_version: String) -> Self {
        let target_host = prefs.string("jailbroken_host", "192.168.31.1");
        let url_input = prefs.string("last_url", "https://192.168.31.1");
        let is_jailbroken = prefs.bool("is_jailbroken", false);
        let ssh_password = prefs.string("ssh_password", "");
        let compact_dashboard = prefs.bool("compact_dash", false);
        let show_chart_widget = prefs.bool("w_charts", true);
        let show_storage_widget = prefs.bool("w_storage", true);
        let show_unlock_widget = prefs.bool("w_unlock", true);
        let term_font_size_sp = prefs.int("term_font_sp", 12).clamp(10, 16) as i32;
        let term_theme_idx = prefs.int("term_theme_idx", 0).clamp(0, 2) as usize;
        let mut term_history: Vec<String> = prefs
            .string("term_hist", "")
            .lines()
            .filter(|l| !l.is_empty())
            .map(|l| l.to_string())
            .collect();
        if term_history.len() > TERM_HISTORY_CAP {
            let cut = term_history.len() - TERM_HISTORY_CAP;
            term_history.drain(0..cut);
        }
        let mut logs = VecDeque::new();
        logs.push_back("[boot] ready".to_string());
        Self {
            prefs,
            app_version,
            is_app_foreground: true,
            target_host,
            url_input,
            pass_input: "Jiocentrum".to_string(),
            is_jailbroken,
            is_verified: false,
            verifying: false,
            verify_error: None,
            status_text: if is_jailbroken {
                "Verifying SSH…".to_string()
            } else {
                "Ready".to_string()
            },
            model_text: "JIDU 6j01 / 6j11".to_string(),
            latency_ms: 0,
            connected_since_ms: 0,
            boot_ssh: false,
            busy: false,
            exploit_progress: 0.0,
            compact_dashboard,
            show_chart_widget,
            show_storage_widget,
            show_unlock_widget,
            logs,
            telemetry_paused: false,
            telemetry_range_idx: 0,
            refreshing_overview: false,
            refreshing_cpu_ram: false,
            refreshing_net: false,
            telemetry_pulse: 0,
            cpu_text: "—".to_string(),
            cpu_raw: 0.0,
            ram_text: "—".to_string(),
            ram_pct: 0,
            ram_used_label: "—".to_string(),
            ram_total_label: "—".to_string(),
            dl_text: "—".to_string(),
            dl_raw_kb: 0.0,
            ul_text: "—".to_string(),
            ul_raw_kb: 0.0,
            uptime_text: "—".to_string(),
            load_text: "—".to_string(),
            disk_text: "—".to_string(),
            disk_avail_text: "—".to_string(),
            disk_pct: 0,
            disk_details: String::new(),
            cpu_hist: Vec::new(),
            ram_hist: Vec::new(),
            dl_hist: Vec::new(),
            ul_hist: Vec::new(),
            telemetry_acc: TelemetryAccum::default(),
            ssh_password,
            ssh_pass_prompt: false,
            ssh_pass_draft: String::new(),
            term_out: "SSH session ready.\n".to_string(),
            term_cmd: String::new(),
            term_running: false,
            term_cancel_flag: Arc::new(AtomicBool::new(false)),
            term_exec_duration_ms: 0,
            term_expanded: false,
            term_font_size_sp,
            term_theme_idx,
            term_search_query: String::new(),
            term_history,
            net_section: NetSection::Devices,
            devices: Vec::new(),
            devices_version: 0,
            device_history: BTreeMap::new(),
            loading_devices: false,
            device_query: String::new(),
            device_sort_idx: 0,
            device_filter_blocked: false,
            detail_device: None,
            speed_target: None,
            fw_rules: Vec::new(),
            redir_rules: Vec::new(),
            fw_version: 0,
            fw_query: String::new(),
            fw_error: None,
            loading_fw: false,
            show_block_dialog: false,
            show_fwd_dialog: false,
            show_redir_dialog: false,
            pending_delete_fw: None,
            net_out: "Run Ping, Traceroute, or DNS lookup to inspect connectivity.".to_string(),
            net_host: "1.1.1.1".to_string(),
            active_diag_tool: None,
            last_diag_ok: None,
            last_diag_ms: 0,
            diag_history: Vec::new(),
            fm_path: "/".to_string(),
            fm_back_stack: Vec::new(),
            fm_entries: Vec::new(),
            files_version: 0,
            fm_selected_paths: Vec::new(),
            fm_selection_mode: false,
            loading_files: false,
            fm_error: None,
            fm_search: String::new(),
            fm_sort_idx: 0,
            editing_file: None,
            props_entry: None,
            led_base_color: 0xFF00_FFFF,
            led_applied_color: 0xFF00_0000,
            led_brightness: 1.0,
            led_enabled: false,
            led_busy: false,
            led_history: Vec::new(),
            svc_out: "Service output appears here.".to_string(),
            svc_status_map: BTreeMap::new(),
            svc_history: Vec::new(),
            confirm_reboot: false,
            show_root_pw_dialog: false,
            update_state: UpdateState::Idle,
            update_cancelled: Arc::new(AtomicBool::new(false)),
            banner: None,
            banner_until: None,
            telemetry_inflight: false,
            devices_inflight: false,
            fw_inflight: false,
            files_inflight: false,
            last_telemetry_fetch: None,
            last_boot_check: None,
        }
    }

    pub fn save_dash_prefs(&mut self) {
        self.prefs.set_bool("compact_dash", self.compact_dashboard);
        self.prefs.set_bool("w_charts", self.show_chart_widget);
        self.prefs.set_bool("w_storage", self.show_storage_widget);
        self.prefs.set_bool("w_unlock", self.show_unlock_widget);
        let _ = self.prefs.save();
    }

    pub fn save_term_style_prefs(&mut self) {
        self.prefs.set_int("term_font_sp", self.term_font_size_sp as i64);
        self.prefs.set_int("term_theme_idx", self.term_theme_idx as i64);
        let _ = self.prefs.save();
    }

    pub fn save_term_history(&mut self) {
        self.prefs.set("term_hist", self.term_history.join("\n"));
        let _ = self.prefs.save();
    }

    pub fn save_ssh_password(&mut self, password: &str) {
        self.ssh_password = password.to_string();
        self.prefs.set("ssh_password", password);
        let _ = self.prefs.save();
    }

    pub fn clear_ssh_password(&mut self) {
        self.ssh_password.clear();
        self.prefs.remove("ssh_password");
        let _ = self.prefs.save();
    }

    pub fn show_banner(&mut self, text: impl Into<String>, color: u32, ok: bool) {
        self.banner = Some(BannerState {
            text: text.into(),
            color,
            is_success: ok,
        });
        self.banner_until = Some(Instant::now() + Duration::from_millis(BANNER_MS));
    }

    pub fn banner_active(&self) -> Option<&BannerState> {
        if let Some(until) = self.banner_until {
            if Instant::now() >= until {
                return None;
            }
        }
        self.banner.as_ref()
    }

    pub fn expire_banner(&mut self) -> bool {
        if let Some(until) = self.banner_until {
            if Instant::now() >= until {
                self.banner = None;
                self.banner_until = None;
                return true;
            }
        }
        false
    }

    pub fn log(&mut self, msg: impl Into<String>) {
        let line = format!("{} {}", clock_hms(), msg.into());
        self.logs.push_back(line);
        while self.logs.len() > LOG_CAP {
            self.logs.pop_front();
        }
    }

    pub fn handle_ssh_error(&mut self, message: &str) {
        if crate::models::is_auth_err(message) {
            self.ssh_pass_prompt = true;
        }
    }

    pub fn visible_samples<'a>(&self, list: &'a [TelemetrySample]) -> &'a [TelemetrySample] {
        let count = match self.telemetry_range_idx {
            0 => 14,
            1 => 48,
            _ => 160,
        };
        if list.len() <= count {
            list
        } else {
            &list[list.len() - count..]
        }
    }

    pub fn push_sample(list: &mut Vec<TelemetrySample>, value: f32, label: String) {
        list.push(TelemetrySample {
            value,
            time_label: label,
        });
        if list.len() > HIST_CAP {
            let cut = list.len() - HIST_CAP;
            list.drain(0..cut);
        }
    }

    pub fn record_terminal_history(&mut self, command: &str) {
        if self.term_history.first().map(|s| s.as_str()) != Some(command) {
            self.term_history.insert(0, command.to_string());
            if self.term_history.len() > TERM_HISTORY_CAP {
                self.term_history.truncate(TERM_HISTORY_CAP);
            }
            self.save_term_history();
        }
    }

    pub fn check_boot_state(&mut self) -> bool {
        let due = self
            .last_boot_check
            .map(|t| t.elapsed() >= Duration::from_millis(1500))
            .unwrap_or(true);
        if due {
            self.last_boot_check = Some(Instant::now());
            true
        } else {
            false
        }
    }

    pub fn apply_verify_success(&mut self, host: &str, info: VerifyInfo) {
        self.verifying = false;
        self.refreshing_overview = false;
        self.latency_ms = info.rtt_ms;
        if !self.is_verified {
            self.connected_since_ms = now_ms();
        }
        self.is_jailbroken = true;
        self.is_verified = true;
        self.verify_error = None;
        self.model_text = info.model.clone();
        self.status_text = "Verified • SSH Online".to_string();
        self.target_host = host.to_string();
        self.prefs.set_bool("is_jailbroken", true);
        self.prefs.set("jailbroken_host", host);
        let _ = self.prefs.save();
        self.log(format!(
            "[chk] verified uid=0 • {} ({}ms)",
            info.model, info.rtt_ms
        ));
        self.show_banner(
            format!("Connected • {} ({}ms)", info.model, info.rtt_ms),
            0xFF22C55E,
            true,
        );
    }

    pub fn apply_verify_failure(&mut self, error: String, auth_required: bool) {
        self.verifying = false;
        self.refreshing_overview = false;
        self.is_verified = false;
        self.verify_error = Some(error.clone());
        self.status_text = if auth_required {
            "Auth Required".to_string()
        } else {
            "Unverified".to_string()
        };
        self.log(format!("[chk] {error}"));
    }

    pub fn apply_telemetry(&mut self, update: crate::router::telemetry::TelemetryUpdate) {
        self.refreshing_cpu_ram = false;
        self.refreshing_net = false;
        self.telemetry_inflight = false;
        if let Some(v) = update.cpu_text.clone() {
            self.cpu_text = v;
        }
        if let Some(v) = update.cpu_raw {
            self.cpu_raw = v;
        }
        if let Some(v) = update.ram_text.clone() {
            self.ram_text = v;
        }
        if let Some(v) = update.ram_pct {
            self.ram_pct = v;
        }
        if let Some(v) = update.ram_used_label.clone() {
            self.ram_used_label = v;
        }
        if let Some(v) = update.ram_total_label.clone() {
            self.ram_total_label = v;
        }
        if let Some(v) = update.dl_text.clone() {
            self.dl_text = v;
        }
        if let Some(v) = update.dl_raw_kb {
            self.dl_raw_kb = v;
        }
        if let Some(v) = update.ul_text.clone() {
            self.ul_text = v;
        }
        if let Some(v) = update.ul_raw_kb {
            self.ul_raw_kb = v;
        }
        if let Some(v) = update.uptime_text.clone() {
            self.uptime_text = v;
        }
        if let Some(v) = update.load_text.clone() {
            self.load_text = v;
        }
        if let Some(v) = update.disk_text.clone() {
            self.disk_text = v;
        }
        if let Some(v) = update.disk_avail_text.clone() {
            self.disk_avail_text = v;
        }
        if let Some(v) = update.disk_pct {
            self.disk_pct = v;
        }
        if let Some(v) = update.disk_details.clone() {
            self.disk_details = v;
        }
        if update.new_cpu_sample {
            if let Some(s) = update.cpu_sample() {
                Self::push_sample(&mut self.cpu_hist, s.value, s.time_label);
            }
        }
        if update.new_ram_sample {
            if let Some(s) = update.ram_sample() {
                Self::push_sample(&mut self.ram_hist, s.value, s.time_label);
            }
        }
        if update.new_dl_sample {
            if let Some(s) = update.dl_sample() {
                Self::push_sample(&mut self.dl_hist, s.value, s.time_label);
            }
        }
        if update.new_ul_sample {
            if let Some(s) = update.ul_sample() {
                Self::push_sample(&mut self.ul_hist, s.value, s.time_label);
            }
        }
        self.telemetry_pulse = self.telemetry_pulse.wrapping_add(1);
    }

    pub fn effective_led_color(&self) -> u32 {
        if self.led_enabled {
            crate::models::scale_argb_by_brightness(self.led_base_color, self.led_brightness)
        } else {
            0xFF00_0000
        }
    }

    pub fn prepare_led(&mut self, base_color: u32, brightness: f32, turn_on: bool) -> u32 {
        self.led_base_color = base_color;
        self.led_brightness = brightness.clamp(0.0, 1.0);
        self.led_enabled = turn_on && base_color != 0xFF00_0000;
        let final_color = self.effective_led_color();
        self.led_applied_color = final_color;
        if self.led_enabled && self.led_history.first().copied() != Some(base_color) {
            self.led_history.insert(0, base_color);
            if self.led_history.len() > LED_HISTORY_CAP {
                self.led_history.truncate(LED_HISTORY_CAP);
            }
        }
        final_color
    }

    pub fn current_screen_placeholder(&self) -> Screen {
        Screen::Overview
    }

    pub fn default_update_target_dir(&self) -> PathBuf {
        PathBuf::from(".")
    }

    pub fn update_comparison(&self, tag: &str) -> bool {
        cmp_ver(tag, &self.app_version) == std::cmp::Ordering::Greater
    }

    pub fn version_numbers(&self) -> Vec<u32> {
        parse_ver(&self.app_version)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn new_state_matches_original_defaults() {
        let st = AppState::new(Prefs::in_memory(), "1.0.0".into());
        assert_eq!(st.target_host, "192.168.31.1");
        assert_eq!(st.url_input, "https://192.168.31.1");
        assert_eq!(st.pass_input, "Jiocentrum");
        assert_eq!(st.status_text, "Ready");
        assert_eq!(st.model_text, "JIDU 6j01 / 6j11");
        assert_eq!(st.term_out, "SSH session ready.\n");
        assert_eq!(st.net_out, "Run Ping, Traceroute, or DNS lookup to inspect connectivity.");
        assert_eq!(st.svc_out, "Service output appears here.");
        assert_eq!(st.fm_path, "/");
        assert_eq!(st.led_base_color, 0xFF00FFFF);
        assert_eq!(st.led_brightness, 1.0);
        assert!(st.show_chart_widget && st.show_storage_widget && st.show_unlock_widget);
        assert_eq!(st.logs.front().map(|s| s.as_str()), Some("[boot] ready"));
    }

    #[test]
    fn visible_samples_slices_by_range() {
        let mut st = AppState::new(Prefs::in_memory(), "1.0.0".into());
        let list: Vec<TelemetrySample> = (0..100)
            .map(|i| TelemetrySample {
                value: i as f32,
                time_label: String::new(),
            })
            .collect();
        st.telemetry_range_idx = 0;
        assert_eq!(st.visible_samples(&list).len(), 14);
        st.telemetry_range_idx = 1;
        assert_eq!(st.visible_samples(&list).len(), 48);
        st.telemetry_range_idx = 2;
        assert_eq!(st.visible_samples(&list).len(), 100);
    }

    #[test]
    fn telemetry_history_caps_at_180() {
        let mut list = Vec::new();
        for i in 0..250 {
            AppState::push_sample(&mut list, i as f32, "t".into());
        }
        assert_eq!(list.len(), HIST_CAP);
        assert_eq!(list[0].value, 70.0);
    }

    #[test]
    fn banner_expires() {
        let mut st = AppState::new(Prefs::in_memory(), "1.0.0".into());
        st.show_banner("ok", 0xFF22C55E, true);
        assert!(st.banner_active().is_some());
        st.banner_until = Some(Instant::now() - Duration::from_millis(1));
        assert!(st.expire_banner());
        assert!(st.banner.is_none());
        assert!(st.banner_active().is_none());
    }

    #[test]
    fn led_scales_and_records_history() {
        let mut st = AppState::new(Prefs::in_memory(), "1.0.0".into());
        let c = st.prepare_led(0xFF2F81F7, 0.5, true);
        assert_eq!(c, 0xFF17407B);
        assert!(st.led_enabled);
        assert_eq!(st.led_history, vec![0xFF2F81F7]);
        let off = st.prepare_led(0xFF2F81F7, 0.5, false);
        assert_eq!(off, 0xFF00_0000);
        assert!(!st.led_enabled);
    }

    #[test]
    fn iso_timestamp_conversion() {
        assert_eq!(parse_iso_epoch_ms("1970-01-01T00:00:00Z"), 0);
        assert_eq!(parse_iso_epoch_ms("2024-01-01T00:00:00Z"), 1_704_067_200_000);
    }
}
