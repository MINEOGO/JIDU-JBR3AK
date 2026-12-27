use super::action::{Action, FieldId};
use super::draw::*;
use super::icons::Icon;
use super::state::{FrameCtx, UiState};
use super::widgets::{self, BtnKind};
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

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, _ctx: &mut FrameCtx) {
    if st.ssh_pass_prompt {
        modal(ui, 380.0, 196.0, |ui, r| ssh_password(ui, st, uis, r));
    } else if let Some(dev) = &st.speed_target {
        sheet(ui, 400.0, 404.0, |ui, r| speed_limit(ui, st, dev, r));
    } else if let Some(dev) = &st.detail_device {
        sheet(ui, 392.0, 286.0, |ui, r| device_detail(ui, st, dev, r));
    } else if st.show_block_dialog {
        sheet(ui, 376.0, 306.0, |ui, r| block_dialog(ui, uis, r));
    } else if st.show_fwd_dialog {
        sheet(ui, 396.0, 392.0, |ui, r| forward_dialog(ui, uis, r));
    } else if st.show_redir_dialog {
        sheet(ui, 396.0, 430.0, |ui, r| redirect_dialog(ui, uis, r));
    } else if let Some((is_nat, rule)) = &st.pending_delete_fw {
        let _ = is_nat;
        modal(ui, 380.0, 190.0, |ui, r| delete_confirm(ui, rule, r));
    } else if let Some((path, content)) = &st.editing_file {
        let h = (ui.vh - ui.top_inset - ui.bottom_inset - 48.0).clamp(320.0, 540.0);
        editor(ui, st, uis, path, content, h);
    } else if let Some(entry) = &st.props_entry {
        sheet(ui, 396.0, 356.0, |ui, r| properties(ui, entry, r));
    } else if st.confirm_reboot {
        modal(ui, 380.0, 204.0, |ui, r| reboot_confirm(ui, r));
    } else if st.show_root_pw_dialog {
        modal(ui, 380.0, 196.0, |ui, r| root_password(ui, uis, r));
    } else if matches!(
        st.update_state,
        UpdateState::Downloading { .. } | UpdateState::Ready { .. } | UpdateState::Failed(_)
    ) {
        let h = match &st.update_state {
            UpdateState::Downloading { .. } => 206.0,
            UpdateState::Ready { .. } => 226.0,
            _ => 222.0,
        };
        modal(ui, 390.0, h, |ui, r| update_dialog(ui, st, r));
    }
}

fn scrim(ui: &mut Ui) {
    let full = Rect::new(0.0, 0.0, ui.vw, ui.vh);
    ui.rect(full, 0.0, 0xAD000000);
    ui.hit(Action::DismissOverlay, full);
}

fn modal<F: FnOnce(&mut Ui, Rect)>(ui: &mut Ui, max_w: f32, h: f32, f: F) {
    scrim(ui);
    let w = (ui.vw - 40.0).min(max_w).max(240.0);
    let x = (ui.vw - w) * 0.5;
    let y = ((ui.vh - h) * 0.5).max(ui.top_inset + 12.0);
    let r = Rect::new(x, y, w, h);
    ui.blur_shaped(r, 14.0, 0x6610141C, 22.0, false);
    ui.rect(r, 22.0, 0xFA101218);
    ui.stroke(r, 22.0, BORDER_STRONG, 0.9);
    ui.hit(Action::None, r);
    f(ui, r.inset(18.0, 18.0));
}

fn sheet<F: FnOnce(&mut Ui, Rect)>(ui: &mut Ui, max_w: f32, h: f32, f: F) {
    scrim(ui);
    let w = (ui.vw - 20.0).min(max_w).max(260.0);
    let x = (ui.vw - w) * 0.5;
    let bottom = ui.vh - ui.bottom_inset - 12.0;
    let hh = h.min(ui.vh - ui.top_inset - 24.0);
    let y = bottom - hh;
    let r = Rect::new(x, y, w, hh);
    ui.blur_shaped(r, 16.0, 0x7010141C, 26.0, false);
    ui.rect(r, 26.0, 0xFF101218);
    ui.stroke(r, 26.0, BORDER_STRONG, 0.9);
    ui.rect(Rect::new(r.x + r.w * 0.5 - 19.0, y + 9.0, 38.0, 4.0), 2.0, 0x45FFFFFF);
    ui.hit(Action::None, r);
    f(ui, r.inset(18.0, 18.0));
}

fn title(ui: &mut Ui, r: Rect, text: &str) {
    ui.text(text, r.x, r.y, 16.0, INK_PRIMARY);
}

fn actions(ui: &mut Ui, r: Rect, primary: &str, kind: BtnKind, primary_action: Action, enabled: bool) {
    let bw = 104.0;
    let ph = 42.0;
    let py = r.bottom() - ph;
    widgets::button(ui, Rect::new(r.right() - bw, py, bw, ph), primary, primary_action, kind, enabled);
    widgets::button(ui, Rect::new(r.right() - bw * 2.0 - 8.0, py, bw, ph), "Cancel", Action::DismissOverlay, BtnKind::Surface, true);
}

fn ssh_password(ui: &mut Ui, st: &AppState, uis: &UiState, r: Rect) {
    title(ui, r, "SSH Password Required");
    ui.text("Root password", r.x, r.y + 38.0, 11.0, INK_MUTED);
    let field = Rect::new(r.x, r.y + 56.0, r.w, 44.0);
    if st.ssh_pass_draft.is_empty() {
        ui.ellipsized("Enter root password", r.x + 13.0, field.y + 13.0, field.w - 26.0, 14.0, INK_DIM);
    } else {
        let shown = "•".repeat(st.ssh_pass_draft.chars().count());
        ui.ellipsized(&shown, r.x + 13.0, field.y + 13.0, field.w - 26.0, 14.0, INK_PRIMARY);
    }
    ui.rect(field, 11.0, SURFACE2);
    let focused = uis.focus == Some(FieldId::SshPassDraft);
    ui.stroke(field, 11.0, if focused { 0xCC2F81F7 } else { BORDER_HAIR }, if focused { 1.3 } else { 0.8 });
    if focused && uis.blink_on {
        let w = text_width(&"•".repeat(st.ssh_pass_draft.chars().count()), 14.0).min(field.w - 28.0);
        ui.rect(Rect::new(field.x + 14.0 + w + 1.5, field.y + 13.0, 1.6, 18.0), 0.8, FIBER_BLUE);
    }
    ui.hit(Action::Focus(FieldId::SshPassDraft), field);
    let row = Rect::new(r.x, r.bottom() - 42.0, r.w, 42.0);
    widgets::button(ui, Rect::new(row.right() - 104.0, row.y, 104.0, 42.0), "Connect", Action::SshPassSubmit, BtnKind::Primary, !st.ssh_pass_draft.is_empty());
    widgets::button(ui, Rect::new(row.right() - 216.0, row.y, 104.0, 42.0), "Cancel", Action::SshPassCancel, BtnKind::Surface, true);
}

fn speed_limit(ui: &mut Ui, st: &AppState, dev: &crate::models::DeviceInfo, r: Rect) {
    let _ = st;
    title(ui, r, &format!("Limit Speed • {}", dev.name));
    let rates = [
        ("Unlimited", "0"),
        ("1 Mbps", "125kb/s"),
        ("5 Mbps", "625kb/s"),
        ("10 Mbps", "1250kb/s"),
        ("25 Mbps", "3125kb/s"),
    ];
    let mut y = r.y + 34.0;
    for (i, (lbl, rate)) in rates.iter().enumerate() {
        let br = Rect::new(r.x, y, r.w, 44.0);
        let kind = if i == 0 { BtnKind::Success } else { BtnKind::Amber };
        widgets::button(ui, br, &format!("{lbl}  •  {rate}"), Action::ChooseSpeed(i), kind, true);
        y += 50.0;
    }
    let _ = y;
    let cr = Rect::new(r.right() - 104.0, r.bottom() - 42.0, 104.0, 42.0);
    widgets::button(ui, cr, "Close", Action::CloseDetail, BtnKind::Surface, true);
}

fn detail_kv(ui: &mut Ui, r: Rect, y: f32, k: &str, v: &str, value_w: f32) {
    ui.ellipsized(k, r.x, y, 92.0, 12.0, INK_MUTED);
    ui.ellipsized_r(v, r.right(), y, value_w, 12.0, INK_PRIMARY);
}

fn device_detail(ui: &mut Ui, st: &AppState, dev: &crate::models::DeviceInfo, r: Rect) {
    ui.text(&dev.name, r.x, r.y, 17.0, INK_PRIMARY);
    let mut y = r.y + 38.0;
    detail_kv(ui, r, y, "IP Address", &dev.ip, r.w - 108.0);
    y += 30.0;
    detail_kv(ui, r, y, "MAC Address", &dev.mac, r.w - 108.0);
    y += 30.0;
    let hist = st.device_history.get(&dev.mac).map(|s| s.as_str()).unwrap_or("Active");
    detail_kv(ui, r, y, "History", hist, r.w - 108.0);
    let by = r.bottom() - 44.0;
    let bw = (r.w - 8.0) * 0.5;
    widgets::button(ui, Rect::new(r.x, by, bw, 44.0), "Speed Limit", Action::DeviceLimit(dev.mac.clone()), BtnKind::Amber, true);
    widgets::button(ui, Rect::new(r.x + bw + 8.0, by, bw, 44.0), "Copy MAC", Action::CopyDetailMac, BtnKind::Blue, true);
}

fn field_label(ui: &mut Ui, r: Rect, y: f32, label: &str, value: &str, placeholder: &str, id: FieldId, uis: &UiState) -> f32 {
    ui.text(label, r.x, y, 11.0, INK_MUTED);
    let fr = Rect::new(r.x, y + 18.0, r.w, 42.0);
    widgets::field(ui, fr, value, placeholder, uis.focus == Some(id), id, false, false, uis.blink_on);
    fr.bottom()
}

fn block_dialog(ui: &mut Ui, uis: &UiState, r: Rect) {
    title(ui, r, "Block IP / Port");
    let y1 = field_label(ui, r, r.y + 36.0, "IP Address", &uis.block_ip, "192.168.31.50", FieldId::BlockIp, uis);
    let _ = field_label(ui, r, y1 + 12.0, "Port (optional)", &uis.block_port, "443", FieldId::BlockPort, uis);
    actions(ui, r, "Block", BtnKind::Danger, Action::ConfirmBlockIp, !uis.block_ip.trim().is_empty());
}

fn forward_dialog(ui: &mut Ui, uis: &UiState, r: Rect) {
    title(ui, r, "Add Port Forward (TCP)");
    let y1 = field_label(ui, r, r.y + 34.0, "External port", &uis.fwd_ext, "8080", FieldId::ForwardExt, uis);
    let y2 = field_label(ui, r, y1 + 8.0, "Internal IP", &uis.fwd_ip, "192.168.31.100", FieldId::ForwardIp, uis);
    let _ = field_label(ui, r, y2 + 8.0, "Internal port", &uis.fwd_port, "80", FieldId::ForwardPort, uis);
    let enabled = !uis.fwd_ext.trim().is_empty() && !uis.fwd_ip.trim().is_empty() && !uis.fwd_port.trim().is_empty();
    actions(ui, r, "Add", BtnKind::Primary, Action::ConfirmForward, enabled);
}

fn redirect_dialog(ui: &mut Ui, uis: &UiState, r: Rect) {
    title(ui, r, "Add Traffic Redirect");
    let y1 = field_label(ui, r, r.y + 32.0, "ALL or device IP", &uis.redir_src, "ALL", FieldId::RedirectSrc, uis);
    let y2 = field_label(ui, r, y1 + 6.0, "Source port (80/53/443)", &uis.redir_port, "80", FieldId::RedirectPort, uis);
    let y3 = field_label(ui, r, y2 + 6.0, "URL or IP:port", &uis.redir_dst, "https://example.com", FieldId::RedirectDst, uis);
    ui.para(
        "HTTPS (443) redirects show a TLS warning unless the destination serves a trusted cert.",
        r.x,
        y3 + 8.0,
        r.w,
        11.0,
        15.0,
        WARM_AMBER,
    );
    actions(ui, r, "Apply", BtnKind::Amber, Action::ConfirmRedirect, !uis.redir_dst.trim().is_empty());
}

fn delete_confirm(ui: &mut Ui, rule: &str, r: Rect) {
    title(ui, r, "Delete Firewall Rule?");
    let lines = wrap_text(rule, 11.0, r.w);
    let mut y = r.y + 38.0;
    for l in lines.iter().take(3) {
        ui.ellipsized(l, r.x, y, r.w, 11.0, INK_MUTED);
        y += 16.0;
    }
    actions(ui, r, "Delete", BtnKind::Danger, Action::ConfirmDeleteRule, true);
}

fn editor(ui: &mut Ui, st: &AppState, uis: &UiState, path: &str, content: &str, h: f32) {
    scrim(ui);
    let w = (ui.vw - 24.0).min(520.0).max(280.0);
    let x = (ui.vw - w) * 0.5;
    let y = ((ui.vh - h) * 0.5).max(ui.top_inset + 12.0);
    let r = Rect::new(x, y, w, h);
    ui.blur_shaped(r, 14.0, 0x6610141C, 22.0, false);
    ui.rect(r, 22.0, 0xFF101218);
    ui.stroke(r, 22.0, BORDER_STRONG, 0.9);
    ui.hit(Action::None, r);
    let ir = r.inset(14.0, 14.0);
    ui.ellipsized(path, ir.x, ir.y + 2.0, ir.w, 13.0, INK_PRIMARY);
    widgets::icon_button(ui, ir.right() - 34.0, ir.y - 4.0, 34.0, Icon::Close, INK_MUTED, None, Action::EditorClose);
    let box_r = Rect::new(ir.x, ir.y + 34.0, ir.w, ir.h - 34.0 - 54.0);
    ui.rect(box_r, 12.0, CONSOLE);
    let focused = uis.focus == Some(FieldId::Editor);
    ui.stroke(box_r, 12.0, if focused { 0x992F81F7 } else { BORDER_HAIR }, if focused { 1.2 } else { 0.8 });
    let inner = box_r.inset(10.0, 8.0);
    let lines = wrap_text(content, 11.0, inner.w - 4.0);
    let lh = 16.0;
    let total = lines.len() as f32 * lh;
    let max_scroll = (total - inner.h).max(0.0);
    let off = max_scroll;
    ui.with_clip(inner, |ui| {
        let mut ly = inner.y - off;
        for line in &lines {
            if ly + lh >= inner.y - lh && ly <= inner.bottom() + lh {
                ui.text(line, inner.x, ly, 11.0, 0xFFE2E8F0);
            }
            ly += lh;
        }
        if focused && uis.blink_on {
            let last = lines.last().map(|s| s.as_str()).unwrap_or("");
            let lw = text_width(last, 11.0).min(inner.w - 8.0);
            let cy = if lines.is_empty() { inner.y - off } else { inner.y - off + (lines.len() - 1) as f32 * lh };
            ui.rect(Rect::new(inner.x + lw + 1.0, cy, 1.6, lh - 2.0), 0.8, FIBER_BLUE);
        }
    });
    ui.hit(Action::Focus(FieldId::Editor), box_r);
    let _ = st;
    let by = ir.bottom() - 44.0;
    widgets::button(ui, Rect::new(ir.right() - 104.0, by, 104.0, 44.0), "Save", Action::EditorSave, BtnKind::Primary, true);
    widgets::button(ui, Rect::new(ir.right() - 216.0, by, 104.0, 44.0), "Close", Action::EditorClose, BtnKind::Surface, true);
}

fn properties(ui: &mut Ui, entry: &crate::models::FileEntry, r: Rect) {
    title(ui, r, &format!("Properties • {}", ellipsize(&entry.name, 16.0, r.w)));
    let mut y = r.y + 38.0;
    let rows = [
        ("Path", entry.path.clone()),
        ("Size", if entry.is_dir { "Directory".to_string() } else { fmt_bytes(entry.size_bytes) }),
        ("Permissions", entry.perms.clone()),
        ("Owner", entry.owner.clone()),
        ("Modified", entry.modified.clone()),
    ];
    for (k, v) in rows {
        ui.ellipsized(k, r.x, y, 92.0, 12.0, INK_MUTED);
        ui.ellipsized_r(&v, r.right(), y, r.w - 108.0, if k == "Path" || k == "Permissions" || k == "Owner" { 11.0 } else { 12.0 }, INK_PRIMARY);
        y += 32.0;
    }
    widgets::button(ui, Rect::new(r.x, r.bottom() - 44.0, r.w, 44.0), "Copy Full Path", Action::CopyPropsPath, BtnKind::Primary, true);
}

fn reboot_confirm(ui: &mut Ui, r: Rect) {
    title(ui, r, "Reboot Router?");
    ui.para(
        "Active Wi-Fi and SSH sessions will disconnect briefly while the router restarts.",
        r.x,
        r.y + 40.0,
        r.w,
        12.0,
        18.0,
        INK_MUTED,
    );
    actions(ui, r, "Reboot", BtnKind::Danger, Action::ConfirmReboot, true);
}

fn root_password(ui: &mut Ui, uis: &UiState, r: Rect) {
    title(ui, r, "Set Root Password");
    ui.text("New password", r.x, r.y + 38.0, 11.0, INK_MUTED);
    let field = Rect::new(r.x, r.y + 56.0, r.w, 44.0);
    widgets::field(ui, field, &uis.root_pw, "", uis.focus == Some(FieldId::RootPw), FieldId::RootPw, false, true, uis.blink_on);
    let row = Rect::new(r.x, r.bottom() - 42.0, r.w, 42.0);
    widgets::button(ui, Rect::new(row.right() - 104.0, row.y, 104.0, 42.0), "Set", Action::ConfirmRootPw, BtnKind::Primary, !uis.root_pw.is_empty());
    widgets::button(ui, Rect::new(row.right() - 216.0, row.y, 104.0, 42.0), "Cancel", Action::DismissOverlay, BtnKind::Surface, true);
}

fn update_dialog(ui: &mut Ui, st: &AppState, r: Rect) {
    match &st.update_state {
        UpdateState::Downloading { tag, progress, downloaded, total } => {
            title(ui, r, &format!("Downloading {tag}"));
            widgets::progress(ui, Rect::new(r.x, r.y + 44.0, r.w, 8.0), *progress, FIBER_BLUE);
            let left = if *total > 0 {
                format!("{} / {}", fmt_bytes(*downloaded), fmt_bytes(*total))
            } else {
                fmt_bytes(*downloaded)
            };
            ui.text(&left, r.x, r.y + 64.0, 12.0, INK_MUTED);
            ui.text_r(&format!("{}%", (progress * 100.0).round() as i32), r.right(), r.y + 64.0, 12.0, FIBER_BLUE);
            widgets::button(ui, Rect::new(r.right() - 108.0, r.bottom() - 42.0, 108.0, 42.0), "Cancel", Action::UpdateCancel, BtnKind::Danger, true);
        }
        UpdateState::Ready { tag, .. } => {
            title(ui, r, &format!("Update Ready ({tag})"));
            ui.para(
                "The signed APK finished downloading and is ready to install.",
                r.x,
                r.y + 42.0,
                r.w,
                13.0,
                19.0,
                INK_MUTED,
            );
            let y = r.bottom() - 42.0;
            widgets::button(ui, Rect::new(r.right() - 104.0, y, 104.0, 42.0), "Install", Action::UpdateInstall, BtnKind::Success, true);
            widgets::button(ui, Rect::new(r.right() - 216.0, y, 104.0, 42.0), "Later", Action::UpdateLater, BtnKind::Surface, true);
        }
        UpdateState::Failed(msg) => {
            ui.text("Update Error", r.x, r.y, 16.0, SYSTEM_RED);
            let lines = wrap_text(msg, 12.0, r.w);
            let mut y = r.y + 40.0;
            for l in lines.iter().take(3) {
                ui.ellipsized(l, r.x, y, r.w, 12.0, INK_MUTED);
                y += 17.0;
            }
            let by = r.bottom() - 42.0;
            widgets::button(ui, Rect::new(r.right() - 104.0, by, 104.0, 42.0), "Retry", Action::CheckUpdates, BtnKind::Primary, true);
            widgets::button(ui, Rect::new(r.right() - 216.0, by, 104.0, 42.0), "Dismiss", Action::UpdateDismiss, BtnKind::Surface, true);
        }
        _ => {}
    }
}
