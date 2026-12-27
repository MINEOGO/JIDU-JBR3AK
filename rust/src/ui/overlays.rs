use super::action::{Action, FieldId};
use super::draw::*;
use super::state::{shake_offset, FrameCtx, OverlaySnap, UiState};
use super::widgets;
use crate::app::AppState;
use crate::models::{fmt_bytes, UpdateState};

pub fn active(st: &AppState) -> bool {
    st.ssh_pass_prompt
        || st.speed_target.is_some()
        || st.detail_device.is_some()
        || st.show_block_dialog
        || st.show_fwd_dialog
        || st.show_redir_dialog
        || st.pending_delete_fw.is_some()
        || st.editing_file.is_some()
        || st.props_entry.is_some()
        || st.confirm_reboot
        || st.show_root_pw_dialog
        || matches!(
            st.update_state,
            UpdateState::Downloading { .. } | UpdateState::Ready { .. } | UpdateState::Failed(_)
        )
}

pub fn snapshot(st: &AppState) -> Option<OverlaySnap> {
    if st.ssh_pass_prompt {
        Some(OverlaySnap::SshPass)
    } else if let Some(dev) = &st.speed_target {
        Some(OverlaySnap::Speed(dev.clone()))
    } else if let Some(dev) = &st.detail_device {
        Some(OverlaySnap::Detail(dev.clone()))
    } else if st.show_block_dialog {
        Some(OverlaySnap::Block)
    } else if st.show_fwd_dialog {
        Some(OverlaySnap::Forward)
    } else if st.show_redir_dialog {
        Some(OverlaySnap::Redirect)
    } else if let Some((is_nat, rule)) = &st.pending_delete_fw {
        Some(OverlaySnap::DeleteRule(*is_nat, rule.clone()))
    } else if let Some((path, content)) = &st.editing_file {
        Some(OverlaySnap::Editor(path.clone(), content.clone()))
    } else if let Some(entry) = &st.props_entry {
        Some(OverlaySnap::Props(entry.clone()))
    } else if st.confirm_reboot {
        Some(OverlaySnap::Reboot)
    } else if st.show_root_pw_dialog {
        Some(OverlaySnap::RootPw)
    } else if matches!(
        st.update_state,
        UpdateState::Downloading { .. } | UpdateState::Ready { .. } | UpdateState::Failed(_)
    ) {
        Some(OverlaySnap::Update(st.update_state.clone()))
    } else {
        None
    }
}

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let is_live = active(st);
    if !is_live && uis.overlay_t < 0.01 {
        return;
    }
    let prev_hits = ui.hits_enabled;
    ui.hits_enabled = is_live;
    let snap = if is_live { snapshot(st) } else { uis.last_overlay.clone() };
    let extra = if uis.overlay_error.is_some() { 20.0 } else { 0.0 };
    if let Some(ov) = snap {
        match &ov {
            OverlaySnap::SshPass => {
                modal(ui, uis, 400.0, 200.0 + extra, |ui, r| ssh_password(ui, st, uis, ctx, r));
            }
            OverlaySnap::Speed(dev) => {
                sheet(ui, uis, 420.0, 344.0, |ui, r| speed_limit(ui, uis, dev, r));
            }
            OverlaySnap::Detail(dev) => {
                sheet(ui, uis, 420.0, 240.0, |ui, r| device_detail(ui, st, uis, dev, r));
            }
            OverlaySnap::Block => {
                sheet(ui, uis, 420.0, 274.0 + extra, |ui, r| block_dialog(ui, uis, ctx, r));
            }
            OverlaySnap::Forward => {
                sheet(ui, uis, 420.0, 352.0 + extra, |ui, r| forward_dialog(ui, uis, ctx, r));
            }
            OverlaySnap::Redirect => {
                sheet(ui, uis, 420.0, 400.0 + extra, |ui, r| redirect_dialog(ui, uis, ctx, r));
            }
            OverlaySnap::DeleteRule(_is_nat, rule) => {
                modal(ui, uis, 400.0, 186.0, |ui, r| delete_confirm(ui, uis, rule, r));
            }
            OverlaySnap::Editor(path, content) => {
                modal(ui, uis, 440.0, 386.0, |ui, r| editor(ui, uis, path, content, r));
            }
            OverlaySnap::Props(entry) => {
                sheet(ui, uis, 420.0, 306.0, |ui, r| properties(ui, uis, entry, r));
            }
            OverlaySnap::Reboot => {
                modal(ui, uis, 400.0, 186.0, |ui, r| reboot_confirm(ui, uis, r));
            }
            OverlaySnap::RootPw => {
                modal(ui, uis, 400.0, 200.0 + extra, |ui, r| root_password(ui, uis, ctx, r));
            }
            OverlaySnap::Update(upd) => {
                let h = match upd {
                    UpdateState::Downloading { .. } => 180.0,
                    _ => 176.0,
                };
                modal(ui, uis, 400.0, h, |ui, r| update_dialog(ui, upd, uis, r));
            }
        }
    }
    ui.hits_enabled = prev_hits;
}

fn scrim(ui: &mut Ui, uis: &UiState) {
    let t = uis.overlay_t.clamp(0.0, 1.0);
    let full = Rect::new(0.0, 0.0, ui.vw, ui.vh);
    ui.rect(full, 0.0, with_alpha(0xFF000000, 0.68 * t));
    ui.hit(Action::DismissOverlay, full);
}

fn modal<F: FnOnce(&mut Ui, Rect)>(ui: &mut Ui, uis: &UiState, max_w: f32, h: f32, f: F) {
    scrim(ui, uis);
    let t = uis.overlay_t.clamp(0.0, 1.0);
    let scale = 0.90 + 0.10 * t;
    let w = (ui.vw - 40.0).min(max_w).max(240.0);
    let x = (ui.vw - w) * 0.5;
    let y = ((ui.vh - h) * 0.5).max(ui.top_inset + 24.0);
    let r = Rect::new(x, y, w, h);
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, scale, t, |ui| {
        ui.rect(r, 20.0, SURFACE1);
        ui.stroke(r, 20.0, BORDER_STRONG, 0.9);
        ui.hit(Action::None, r);
        f(ui, r.inset(18.0, 18.0));
    });
}

fn sheet<F: FnOnce(&mut Ui, Rect)>(ui: &mut Ui, uis: &UiState, max_w: f32, h: f32, f: F) {
    scrim(ui, uis);
    let t = uis.overlay_t.clamp(0.0, 1.0);
    let w = (ui.vw - 20.0).min(max_w).max(260.0);
    let x = (ui.vw - w) * 0.5;
    let bottom = ui.vh - ui.bottom_inset - 12.0;
    let hh = h.min(ui.vh - ui.top_inset - 24.0);
    let slide = (1.0 - t) * (hh * 0.5) + uis.sheet_snap_y;
    let y = bottom - hh + slide;
    let rad = if uis.sheet_drag_y > 12.0 { 28.0 } else { 20.0 };
    let r = Rect::new(x, y, w, hh);
    ui.with_alpha(t, |ui| {
        ui.rect(r, rad, SURFACE1);
        ui.stroke(r, rad, BORDER_STRONG, 0.9);
        ui.rect(Rect::new(r.x + r.w * 0.5 - 19.0, y + 11.0, 38.0, 4.0), 2.0, 0x45FFFFFF);
        ui.hit(Action::None, r);
        ui.hit(Action::SheetHandle, Rect::new(r.x, r.y, r.w, 34.0));
        f(ui, Rect::new(r.x + 18.0, r.y + 24.0, r.w - 36.0, r.h - 42.0));
    });
}

fn title(ui: &mut Ui, r: Rect, text: &str) {
    ui.ellipsized_w(text, r.x, r.y, r.w, 16.0, INK_PRIMARY, 1, false);
}

fn overlay_err_text(ui: &mut Ui, uis: &UiState, r: Rect) {
    if let Some(err) = &uis.overlay_error {
        ui.ellipsized(err, r.x, r.bottom() - 56.0, r.w, 11.0, SYSTEM_RED);
    }
}

fn actions(ui: &mut Ui, uis: &UiState, r: Rect, primary: &str, tint: u32, primary_action: Action, enabled: bool) {
    let pw = widgets::jidu_pill_width(primary, false).max(88.0);
    let cw = widgets::jidu_pill_width("Cancel", false).max(82.0);
    let py = r.bottom() - 36.0;
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - pw, py, pw, 36.0), primary, None, tint, true, false, false, enabled, primary_action);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - pw - 8.0 - cw, py, cw, 36.0), "Cancel", None, INK_MUTED, false, false, false, true, Action::DismissOverlay);
}

fn ssh_password(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, r: Rect) {
    title(ui, r, "SSH Password Required");
    let shake = shake_offset(ctx.time, uis.overlay_shake_t);
    let shaking = shake.abs() > 0.1;
    ui.text("Root password", r.x + shake, r.y + 34.0, 12.0, INK_MUTED);
    widgets::jidu_field_ex(ui, uis, Rect::new(r.x + shake, r.y + 56.0, r.w, 44.0), &st.ssh_pass_draft, "Enter root password", FieldId::SshPassDraft, true, false, shaking, false);
    overlay_err_text(ui, uis, r);
    let py = r.bottom() - 36.0;
    let cw = widgets::jidu_pill_width("Connect", false).max(94.0);
    let xw = widgets::jidu_pill_width("Cancel", false).max(82.0);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - cw, py, cw, 36.0), "Connect", None, FIBER_BLUE, true, false, false, true, Action::SshPassSubmit);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - cw - 8.0 - xw, py, xw, 36.0), "Cancel", None, INK_MUTED, false, false, false, true, Action::SshPassCancel);
}

fn speed_limit(ui: &mut Ui, uis: &UiState, dev: &crate::models::DeviceInfo, r: Rect) {
    title(ui, r, &format!("Limit Speed • {}", dev.name));
    let rates = ["Unlimited", "1 Mbps", "5 Mbps", "10 Mbps", "25 Mbps"];
    let mut y = r.y + 34.0;
    for (i, lbl) in rates.iter().enumerate() {
        widgets::jidu_pill_rect(
            ui,
            uis,
            Rect::new(r.x, y, r.w, 36.0),
            lbl,
            None,
            if i == 0 { ROOT_GREEN } else { WARM_AMBER },
            true,
            false,
            false,
            true,
            Action::ChooseSpeed(i),
        );
        y += 44.0;
    }
    let cw = widgets::jidu_pill_width("Close", false).max(80.0);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - cw, r.bottom() - 36.0, cw, 36.0), "Close", None, INK_MUTED, false, false, false, true, Action::CloseDetail);
}

fn detail_kv(ui: &mut Ui, r: Rect, y: f32, k: &str, v: &str, value_w: f32, mono: bool) {
    ui.ellipsized(k, r.x, y, 92.0, 12.0, INK_MUTED);
    let s = ellipsize_styled(v, 12.0, value_w.max(0.0), mono);
    ui.text_styled(&s, r.right(), y, 12.0, INK_PRIMARY, 2, 0, mono);
}

fn device_detail(ui: &mut Ui, st: &AppState, uis: &UiState, dev: &crate::models::DeviceInfo, r: Rect) {
    ui.ellipsized_w(&dev.name, r.x, r.y, r.w, 17.0, INK_PRIMARY, 1, false);
    let mut y = r.y + 34.0;
    detail_kv(ui, r, y, "IP Address", &dev.ip, r.w - 108.0, true);
    y += 28.0;
    detail_kv(ui, r, y, "MAC Address", &dev.mac, r.w - 108.0, true);
    y += 28.0;
    let hist = st.device_history.get(&dev.mac).map(|s| s.as_str()).unwrap_or("Active");
    detail_kv(ui, r, y, "History", hist, r.w - 108.0, false);
    let by = r.bottom() - 36.0;
    let bw = (r.w - 8.0) * 0.5;
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.x, by, bw, 36.0), "Speed Limit", None, WARM_AMBER, true, false, false, true, Action::DeviceLimit(dev.mac.clone()));
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.x + bw + 8.0, by, bw, 36.0), "Copy MAC", None, FIBER_BLUE, false, false, false, true, Action::CopyDetailMac);
}

fn field_label(ui: &mut Ui, uis: &UiState, r: Rect, y: f32, label: &str, value: &str, placeholder: &str, id: FieldId, shaking: bool) -> f32 {
    ui.text(label, r.x, y, 12.0, INK_MUTED);
    let fr = Rect::new(r.x, y + 20.0, r.w, 44.0);
    widgets::jidu_field_ex(ui, uis, fr, value, placeholder, id, false, false, shaking, false);
    fr.bottom()
}

fn block_dialog(ui: &mut Ui, uis: &UiState, ctx: &mut FrameCtx, r: Rect) {
    title(ui, r, "Block IP / Port");
    let shake = shake_offset(ctx.time, uis.overlay_shake_t);
    let shaking = shake.abs() > 0.1;
    let sr = Rect::new(r.x + shake, r.y, r.w, r.h);
    let y1 = field_label(ui, uis, sr, sr.y + 32.0, "IP Address", &uis.block_ip, "192.168.31.50", FieldId::BlockIp, shaking);
    let _ = field_label(ui, uis, sr, y1 + 12.0, "Port (optional)", &uis.block_port, "443", FieldId::BlockPort, false);
    overlay_err_text(ui, uis, r);
    actions(ui, uis, r, "Block", SYSTEM_RED, Action::ConfirmBlockIp, true);
}

fn forward_dialog(ui: &mut Ui, uis: &UiState, ctx: &mut FrameCtx, r: Rect) {
    title(ui, r, "Add Port Forward (TCP)");
    let shake = shake_offset(ctx.time, uis.overlay_shake_t);
    let shaking = shake.abs() > 0.1;
    let sr = Rect::new(r.x + shake, r.y, r.w, r.h);
    let y1 = field_label(ui, uis, sr, sr.y + 32.0, "External port", &uis.fwd_ext, "8080", FieldId::ForwardExt, shaking && uis.fwd_ext.trim().is_empty());
    let y2 = field_label(ui, uis, sr, y1 + 10.0, "Internal IP", &uis.fwd_ip, "192.168.31.100", FieldId::ForwardIp, shaking && uis.fwd_ip.trim().is_empty());
    let _ = field_label(ui, uis, sr, y2 + 10.0, "Internal port", &uis.fwd_port, "80", FieldId::ForwardPort, shaking && uis.fwd_port.trim().is_empty());
    overlay_err_text(ui, uis, r);
    actions(ui, uis, r, "Add", FIBER_BLUE, Action::ConfirmForward, true);
}

fn redirect_dialog(ui: &mut Ui, uis: &UiState, ctx: &mut FrameCtx, r: Rect) {
    title(ui, r, "Add Traffic Redirect");
    let shake = shake_offset(ctx.time, uis.overlay_shake_t);
    let shaking = shake.abs() > 0.1;
    let sr = Rect::new(r.x + shake, r.y, r.w, r.h);
    let y1 = field_label(ui, uis, sr, sr.y + 32.0, "ALL or device IP", &uis.redir_src, "ALL", FieldId::RedirectSrc, false);
    let y2 = field_label(ui, uis, sr, y1 + 8.0, "Source port (80/53/443)", &uis.redir_port, "80", FieldId::RedirectPort, false);
    let y3 = field_label(ui, uis, sr, y2 + 8.0, "URL or IP:port", &uis.redir_dst, "https://example.com", FieldId::RedirectDst, shaking);
    ui.para(
        "HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.",
        r.x,
        y3 + 10.0,
        r.w,
        11.0,
        15.0,
        WARM_AMBER,
    );
    overlay_err_text(ui, uis, r);
    actions(ui, uis, r, "Apply", WARM_AMBER, Action::ConfirmRedirect, true);
}

fn delete_confirm(ui: &mut Ui, uis: &UiState, rule: &str, r: Rect) {
    title(ui, r, "Delete Firewall Rule?");
    let lines = wrap_text(rule, 11.0, r.w);
    let mut y = r.y + 34.0;
    for l in lines.iter().take(3) {
        ui.ellipsized_w(l, r.x, y, r.w, 11.0, INK_MUTED, 0, true);
        y += 16.0;
    }
    actions(ui, uis, r, "Delete", SYSTEM_RED, Action::ConfirmDeleteRule, true);
}

fn editor(ui: &mut Ui, uis: &UiState, path: &str, content: &str, r: Rect) {
    ui.ellipsized_w(path, r.x, r.y, r.w, 13.0, INK_PRIMARY, 1, true);
    let box_r = Rect::new(r.x, r.y + 28.0, r.w, 250.0);
    ui.rect(box_r, 12.0, CONSOLE);
    let focused = uis.focus == Some(FieldId::Editor);
    ui.stroke(box_r, 12.0, if focused { FIBER_BLUE } else { BORDER_HAIR }, 0.8);
    let inner = box_r.inset(10.0, 10.0);
    let lines = wrap_text(content, 11.0, inner.w - 4.0);
    let lh = 16.0;
    let total = lines.len() as f32 * lh;
    let off = (total - inner.h).max(0.0);
    ui.with_clip(inner, |ui| {
        let mut ly = inner.y - off;
        for line in &lines {
            if ly + lh >= inner.y - lh && ly <= inner.bottom() + lh {
                ui.text_mono(line, inner.x, ly, 11.0, INK_PRIMARY);
            }
            ly += lh;
        }
        if focused && uis.blink_on {
            let last = lines.last().map(|s| s.as_str()).unwrap_or("");
            let lw = text_width_styled(last, 11.0, true).min(inner.w - 8.0);
            let cy = if lines.is_empty() { inner.y - off } else { inner.y - off + (lines.len() - 1) as f32 * lh };
            ui.rect(Rect::new(inner.x + lw + 1.0, cy, 1.6, lh - 2.0), 0.8, FIBER_BLUE);
        }
    });
    ui.hit(Action::Focus(FieldId::Editor), box_r);
    let by = r.bottom() - 36.0;
    let sw = widgets::jidu_pill_width("Save", false).max(86.0);
    let cw = widgets::jidu_pill_width("Close", false).max(82.0);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - sw, by, sw, 36.0), "Save", None, FIBER_BLUE, true, false, false, true, Action::EditorSave);
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - sw - 8.0 - cw, by, cw, 36.0), "Close", None, INK_MUTED, false, false, false, true, Action::EditorClose);
}

fn properties(ui: &mut Ui, uis: &UiState, entry: &crate::models::FileEntry, r: Rect) {
    title(ui, r, &format!("Properties • {}", ellipsize(&entry.name, 16.0, r.w)));
    let mut y = r.y + 34.0;
    let rows = [
        ("Path", entry.path.clone()),
        ("Size", if entry.is_dir { "Directory".to_string() } else { fmt_bytes(entry.size_bytes) }),
        ("Permissions", entry.perms.clone()),
        ("Owner", entry.owner.clone()),
        ("Modified", entry.modified.clone()),
    ];
    for (k, v) in rows {
        ui.ellipsized(k, r.x, y, 92.0, 12.0, INK_MUTED);
        ui.ellipsized_r(&v, r.right(), y, r.w - 108.0, if k == "Path" { 11.0 } else { 12.0 }, INK_PRIMARY);
        y += 30.0;
    }
    widgets::jidu_pill_rect(ui, uis, Rect::new(r.x, r.bottom() - 36.0, r.w, 36.0), "Copy Full Path", None, FIBER_BLUE, true, false, false, true, Action::CopyPropsPath);
}

fn reboot_confirm(ui: &mut Ui, uis: &UiState, r: Rect) {
    title(ui, r, "Reboot Router?");
    ui.para(
        "Active Wi-Fi and SSH sessions will disconnect briefly while the router restarts.",
        r.x,
        r.y + 36.0,
        r.w,
        12.0,
        17.0,
        INK_MUTED,
    );
    actions(ui, uis, r, "Reboot", SYSTEM_RED, Action::ConfirmReboot, true);
}

fn root_password(ui: &mut Ui, uis: &UiState, ctx: &mut FrameCtx, r: Rect) {
    title(ui, r, "Set Root Password");
    let shake = shake_offset(ctx.time, uis.overlay_shake_t);
    let shaking = shake.abs() > 0.1;
    ui.text("New password", r.x + shake, r.y + 34.0, 12.0, INK_MUTED);
    widgets::jidu_field_ex(ui, uis, Rect::new(r.x + shake, r.y + 56.0, r.w, 44.0), &uis.root_pw, "", FieldId::RootPw, true, false, shaking, false);
    overlay_err_text(ui, uis, r);
    actions(ui, uis, r, "Set", FIBER_BLUE, Action::ConfirmRootPw, true);
}

fn update_dialog(ui: &mut Ui, upd: &UpdateState, uis: &UiState, r: Rect) {
    match upd {
        UpdateState::Downloading { tag, downloaded, total, .. } => {
            title(ui, r, &format!("Downloading {tag}"));
            let prog = uis.anim_dl_prog.clamp(0.0, 1.0);
            widgets::progress(ui, Rect::new(r.x, r.y + 38.0, r.w, 8.0), prog, FIBER_BLUE);
            let left = if *total > 0 {
                format!("{} / {}", fmt_bytes(*downloaded), fmt_bytes(*total))
            } else {
                fmt_bytes(*downloaded)
            };
            ui.text(&left, r.x, r.y + 58.0, 12.0, INK_MUTED);
            ui.text_r_sb(&format!("{}%", (prog * 100.0).round() as i32), r.right(), r.y + 58.0, 12.0, FIBER_BLUE);
            let cw = widgets::jidu_pill_width("Cancel", false).max(86.0);
            widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - cw, r.bottom() - 36.0, cw, 36.0), "Cancel", None, SYSTEM_RED, false, false, false, true, Action::UpdateCancel);
        }
        UpdateState::Ready { tag, .. } => {
            title(ui, r, &format!("Update Ready ({tag})"));
            ui.para(
                "The signed APK finished downloading and is ready to install.",
                r.x,
                r.y + 36.0,
                r.w,
                13.0,
                18.0,
                INK_MUTED,
            );
            let y = r.bottom() - 36.0;
            let iw = widgets::jidu_pill_width("Install", false).max(88.0);
            let lw = widgets::jidu_pill_width("Later", false).max(78.0);
            widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - iw, y, iw, 36.0), "Install", None, ROOT_GREEN, true, false, false, true, Action::UpdateInstall);
            widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - iw - 8.0 - lw, y, lw, 36.0), "Later", None, INK_MUTED, false, false, false, true, Action::UpdateLater);
        }
        UpdateState::Failed(msg) => {
            ui.text_sb("Update Error", r.x, r.y, 16.0, SYSTEM_RED);
            let lines = wrap_text(msg, 12.0, r.w);
            let mut y = r.y + 34.0;
            for l in lines.iter().take(3) {
                ui.ellipsized(l, r.x, y, r.w, 12.0, INK_MUTED);
                y += 17.0;
            }
            let by = r.bottom() - 36.0;
            let rw = widgets::jidu_pill_width("Retry", false).max(84.0);
            let dw = widgets::jidu_pill_width("Dismiss", false).max(88.0);
            widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - rw, by, rw, 36.0), "Retry", None, FIBER_BLUE, true, false, false, true, Action::CheckUpdates);
            widgets::jidu_pill_rect(ui, uis, Rect::new(r.right() - rw - 8.0 - dw, by, dw, 36.0), "Dismiss", None, INK_MUTED, false, false, false, true, Action::UpdateDismiss);
        }
        _ => {}
    }
}
