use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets::{self, BtnKind};
use super::card_title;
use super::PAD;
use crate::app::AppState;
use crate::models::{fmt_bytes, ServiceStatus, UpdateState};
use crate::services::manager::{ActionIcon, SERVICE_OPS};

pub const PRESETS: [u32; 7] = [0xFF00E5FF, 0xFF2F81F7, 0xFF8B5CF6, 0xFFEF4444, 0xFFF59E0B, 0xFF22C55E, 0xFFFFFFFF];

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let off = uis.scroll_off(ScrollId::Controls);
    let mut total_h = 0.0f32;
    ui.with_clip(vp, |ui| {
        ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 8.0;
        y = led_card(ui, st, uis, ctx, x, y, w, ctx.time) + 12.0;
        y = service_card(ui, st, uis, x, y, w) + 12.0;
        y = app_card(ui, st, x, y, w) + 12.0;
        total_h = y - vp.y + 8.0;
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Controls, total_h, vp.h);
}

pub fn argb_to_hue_sat(color: u32) -> (f32, f32) {
    let r = ((color >> 16) & 0xFF) as f32 / 255.0;
    let g = ((color >> 8) & 0xFF) as f32 / 255.0;
    let b = (color & 0xFF) as f32 / 255.0;
    let max = r.max(g).max(b);
    let min = r.min(g).min(b);
    let d = max - min;
    if d < 1e-5 {
        return (0.0, 0.0);
    }
    let mut h = if (max - r).abs() < 1e-5 {
        ((g - b) / d).rem_euclid(6.0)
    } else if (max - g).abs() < 1e-5 {
        (b - r) / d + 2.0
    } else {
        (r - g) / d + 4.0
    };
    h *= 60.0;
    if h < 0.0 {
        h += 360.0;
    }
    (h, if max <= 0.0 { 0.0 } else { d / max })
}

fn led_card(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let card_h = 14.0 + 44.0 + 8.0 + 38.0 + 10.0 + 210.0 + 10.0 + 18.0 + 34.0 + 8.0 + 44.0 + 12.0 + 18.0 + 40.0 + 12.0 + 18.0 + 40.0 + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    ui.rect(Rect::new(cx, cy + 2.0, 40.0, 38.0), 11.0, with_alpha(SIGNAL_CYAN, 0.16));
    icons::draw(ui, Icon::Key, cx + 10.0, cy + 12.0, 20.0, SIGNAL_CYAN);
    ui.ellipsized("RGB LED Controller", cx + 50.0, cy - 2.0, cw - 50.0 - 58.0, 15.0, INK_PRIMARY);
    let pct = (st.led_brightness * 100.0).round() as i32;
    ui.ellipsized(&format!("Brightness {pct}%"), cx + 50.0, cy + 18.0, cw - 50.0 - 58.0, 11.0, INK_MUTED);
    widgets::switch(ui, cx + cw - 46.0, cy + 8.0, st.led_enabled);
    ui.hit(Action::LedOn, Rect::new(cx + cw - 54.0, cy + 2.0, 54.0, 40.0));
    cy += 44.0 + 8.0;
    let eff = st.effective_led_color();
    let sw_r = Rect::new(cx, cy, 46.0, 38.0);
    ui.rect(sw_r, 10.0, eff);
    ui.stroke(sw_r, 10.0, BORDER_STRONG, 1.0);
    ui.text(if st.led_enabled { "LED On" } else { "LED Off" }, cx + 58.0, cy + 2.0, 13.0, INK_PRIMARY);
    let hex = format!("#{:06X}", eff & 0xFFFFFF);
    ui.text(&format!("Applied color {hex}"), cx + 58.0, cy + 20.0, 11.0, INK_MUTED);
    ui.text_r(&format!("Base #{:06X}", st.led_base_color & 0xFFFFFF), cx + cw, cy + 11.0, 11.0, INK_DIM);
    cy += 38.0 + 10.0;

    let wheel_r = 105.0;
    let wcx = cx + cw * 0.5;
    let wcy = cy + wheel_r;
    let (hue, sat) = argb_to_hue_sat(st.led_base_color);
    ui.with_clip(Rect::new(cx, cy - 4.0, cw, 218.0), |ui| {
        ui.wheel(wcx, wcy, wheel_r, hue, sat);
    });
    ctx.rects
        .insert("led_wheel", Rect::new(wcx - wheel_r, wcy - wheel_r, wheel_r * 2.0, wheel_r * 2.0));
    if sat > 0.03 {
        let a = hue.to_radians();
        let dx = wcx + a.cos() * sat * (wheel_r - 8.0);
        let dy = wcy + a.sin() * sat * (wheel_r - 8.0);
        ui.circle(dx, dy, 13.0, 0xFF141311);
        ui.circle(dx, dy, 8.0, 0xFFF4EFE3);
    } else {
        ui.circle(wcx, wcy, 7.0, 0xFF141311);
        ui.circle(wcx, wcy, 5.0, 0xFFF4EFE3);
    }
    ui.circle(wcx, wcy, wheel_r + 2.0, 0x00000000);
    ui.hit(Action::LedWheel, Rect::new(wcx - wheel_r, wcy - wheel_r, wheel_r * 2.0, wheel_r * 2.0));
    cy += 210.0 + 10.0;

    ui.text("Brightness", cx, cy, 12.0, INK_MUTED);
    ui.text_r(&format!("{pct}%"), cx + cw, cy, 12.0, INK_PRIMARY);
    cy += 18.0;
    let slider_r = Rect::new(cx + 8.0, cy, cw - 16.0, 34.0);
    ctx.rects.insert("led_slider", slider_r);
    let slider_col = if st.led_base_color == 0xFF000000 { FIBER_BLUE } else { st.led_base_color };
    widgets::slider(ui, slider_r, st.led_brightness, slider_col, true);
    ui.hit(Action::LedSlider, Rect::new(cx, cy, cw, 34.0));
    cy += 34.0 + 8.0;
    let apply_label = if st.led_busy { "Applying…" } else { "Apply Brightness" };
    widgets::button(ui, Rect::new(cx, cy, cw, 44.0), apply_label, Action::LedApply, BtnKind::Primary, !st.led_busy);
    cy += 44.0 + 12.0;

    ui.text("Presets", cx, cy, 11.5, INK_MUTED);
    cy += 18.0;
    let sw_d = 34.0;
    let step = if PRESETS.len() > 1 { (cw - sw_d) / (PRESETS.len() - 1) as f32 } else { 0.0 };
    for (i, c) in PRESETS.iter().enumerate() {
        let sx = cx + step * i as f32;
        let r = Rect::new(sx, cy + 2.0, sw_d, sw_d);
        ui.rect(r, sw_d * 0.5, *c);
        if *c == st.led_base_color {
            ui.stroke(Rect::new(sx - 3.0, cy - 1.0, sw_d + 6.0, sw_d + 6.0), (sw_d + 6.0) * 0.5, FIBER_BLUE, 1.8);
        } else {
            ui.stroke(r, sw_d * 0.5, BORDER_STRONG, 1.0);
        }
        ui.hit(Action::LedPreset(*c), Rect::new(sx - 3.0, cy - 1.0, sw_d + 6.0, sw_d + 6.0));
    }
    cy += 40.0 + 12.0;
    ui.text("Recent", cx, cy, 11.5, INK_MUTED);
    cy += 18.0;
    if st.led_history.is_empty() {
        ui.text("No recent colors yet", cx, cy + 10.0, 11.5, INK_DIM);
    } else {
        for (i, c) in st.led_history.iter().take(6).enumerate() {
            let sx = cx + (sw_d + 10.0) * i as f32;
            let r = Rect::new(sx, cy + 2.0, sw_d, sw_d);
            ui.rect(r, sw_d * 0.5, *c);
            ui.stroke(r, sw_d * 0.5, BORDER_STRONG, 1.0);
            ui.hit(Action::LedRecent(*c), Rect::new(sx - 2.0, cy, sw_d + 4.0, sw_d + 4.0));
        }
    }
    let _ = (time, uis);
    y + card_h
}

fn svc_icon(a: ActionIcon) -> Icon {
    match a {
        ActionIcon::Restart => Icon::Refresh,
        ActionIcon::Dns => Icon::Globe,
        ActionIcon::Archive => Icon::Save,
        ActionIcon::Terminal => Icon::Terminal,
        ActionIcon::Memory => Icon::Cpu,
        ActionIcon::Power => Icon::Power,
        ActionIcon::Lock => Icon::Lock,
        ActionIcon::Key => Icon::Key,
    }
}

fn service_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let tiles = SERVICE_OPS.len() + 2;
    let rows = (tiles + 1) / 2;
    let tile_h = 58.0;
    let hist_h = if uis.show_svc_history {
        14.0 + 22.0 + st.svc_history.len().max(1) as f32 * 32.0 + 6.0
    } else {
        0.0
    };
    let log_h = if uis.show_svc_log { 10.0 + 130.0 } else { 0.0 };
    let card_h = 14.0 + 36.0 + 10.0 + rows as f32 * (tile_h + 8.0) - 8.0 + hist_h + log_h + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    ui.rect(Rect::new(cx, cy, 36.0, 36.0), 10.0, with_alpha(FIBER_BLUE, 0.16));
    icons::draw(ui, Icon::Controls, cx + 8.0, cy + 8.0, 20.0, FIBER_BLUE);
    ui.ellipsized("Service Management", cx + 46.0, cy - 1.0, cw - 46.0 - 122.0, 15.0, INK_PRIMARY);
    ui.ellipsized(&format!("{} operations recorded", st.svc_history.len()), cx + 46.0, cy + 19.0, cw - 46.0 - 122.0, 11.0, INK_MUTED);
    let lx = cx + cw - 112.0;
    widgets::pill_tint(ui, lx, cy + 3.0, 30.0, "History", uis.show_svc_history, FIBER_BLUE, Action::SvcToggleHistory);
    widgets::pill_tint(ui, lx + 62.0, cy + 3.0, 30.0, if uis.show_svc_log { "Hide Log" } else { "Log" }, uis.show_svc_log, FIBER_BLUE, Action::SvcToggleLog);
    cy += 36.0 + 10.0;
    let gap = 8.0;
    let tw = (cw - gap) * 0.5;
    for i in 0..tiles {
        let col = i % 2;
        let row = i / 2;
        let r = Rect::new(cx + (tw + gap) * col as f32, cy + (tile_h + gap) * row as f32, tw, tile_h);
        let (title, icon, tint, action, status): (String, Icon, u32, Action, Option<ServiceStatus>) = if i < SERVICE_OPS.len() {
            let op = &SERVICE_OPS[i];
            let action = if op.danger { Action::RebootRouter } else { Action::SvcRun(i) };
            (op.label.to_string(), svc_icon(op.icon), op.color, action, st.svc_status_map.get(op.label).copied())
        } else if i == SERVICE_OPS.len() {
            ("Root Password".to_string(), Icon::Key, FIBER_BLUE, Action::OpenRootPw, None)
        } else {
            ("Clear Saved Pass".to_string(), Icon::Lock, WARM_AMBER, Action::ClearSavedPass, None)
        };
        ui.rect(r, 12.0, SURFACE2);
        ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
        let is_running = status == Some(ServiceStatus::Running);
        ui.rect(Rect::new(r.x + 9.0, r.y + (r.h - 30.0) * 0.5, 30.0, 30.0), 9.0, with_alpha(tint, 0.16));
        icons::draw(ui, icon, r.x + 16.0, r.y + (r.h - 30.0) * 0.5 + 7.0, 16.0, tint);
        ui.ellipsized(&title, r.x + 46.0, r.y + 12.0, r.w - 52.0, 12.0, if is_running { INK_MUTED } else { INK_PRIMARY });
        let sub = match status {
            Some(ServiceStatus::Running) => Some(("Running…".to_string(), FIBER_BLUE)),
            Some(ServiceStatus::Success) => Some(("Done".to_string(), ROOT_GREEN)),
            Some(ServiceStatus::Error) => Some(("Failed".to_string(), SYSTEM_RED)),
            _ => None,
        };
        if let Some((text, c)) = sub {
            ui.ellipsized(&text, r.x + 46.0, r.y + 31.0, r.w - 52.0, 10.0, c);
        }
        if !is_running {
            ui.hit(action, r);
        }
    }
    cy += rows as f32 * (tile_h + gap) - gap;
    if uis.show_svc_history {
        cy += 14.0;
        ui.text("History", cx, cy, 11.0, INK_MUTED);
        cy += 22.0;
        if st.svc_history.is_empty() {
            ui.rect(Rect::new(cx, cy, cw, 30.0), 9.0, SURFACE2);
            ui.text("No operations recorded yet.", cx + 10.0, cy + 8.0, 11.0, INK_DIM);
            cy += 32.0;
        } else {
            for rec in &st.svc_history {
                let rr = Rect::new(cx, cy, cw, 28.0);
                ui.rect(rr, 9.0, SURFACE2);
                let line = format!("{} • {}", rec.time, rec.name);
                ui.ellipsized(&line, rr.x + 10.0, rr.y + 7.0, rr.w - 100.0, 11.0, INK_PRIMARY);
                ui.text_r(&ellipsize(&rec.status, 10.5, 86.0), rr.right() - 10.0, rr.y + 7.0, 10.5, if rec.ok { ROOT_GREEN } else { SYSTEM_RED });
                cy += 32.0;
            }
        }
        cy += 6.0;
    }
    if uis.show_svc_log {
        cy += 10.0;
        let log_r = Rect::new(cx, cy, cw, 130.0);
        ui.rect(log_r, 12.0, CONSOLE);
        ui.stroke(log_r, 12.0, BORDER_HAIR, 0.8);
        let box_r = log_r.inset(10.0, 8.0);
        ui.with_clip(box_r, |ui| {
            let mut ly = box_r.y + 2.0;
            for line in st.svc_out.lines() {
                if ly > box_r.bottom() - 4.0 {
                    break;
                }
                let shown = ellipsize(line, 11.0, box_r.w);
                let low = line.to_lowercase();
                let c = if low.contains("[err]") || low.contains("fail") || low.contains("error") {
                    SYSTEM_RED
                } else if low.contains("ok") || low.contains("done") || low.contains("updated") {
                    ROOT_GREEN
                } else {
                    0xFFC7D2E5
                };
                ui.text(&shown, box_r.x, ly, 11.0, c);
                ly += 15.5;
            }
        });
    }
    y + card_h
}

fn app_card(ui: &mut Ui, st: &AppState, x: f32, y: f32, w: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let body_h = match &st.update_state {
        UpdateState::Idle => 70.0,
        UpdateState::Checking => 78.0,
        UpdateState::Downloading { .. } => 112.0,
        UpdateState::Ready { .. } => 112.0,
        UpdateState::Failed(_) => 112.0,
    };
    let card_h = 14.0 + 36.0 + 10.0 + body_h + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    ui.rect(Rect::new(cx, cy, 36.0, 36.0), 10.0, with_alpha(FIBER_BLUE, 0.16));
    icons::draw(ui, Icon::Download, cx + 8.0, cy + 8.0, 20.0, FIBER_BLUE);
    ui.ellipsized("Application & Updates", cx + 46.0, cy - 1.0, cw - 46.0 - 96.0, 15.0, INK_PRIMARY);
    ui.ellipsized("airfiber jbr3ak", cx + 46.0, cy + 19.0, cw - 46.0 - 96.0, 11.0, INK_MUTED);
    if matches!(st.update_state, UpdateState::Ready { .. }) {
        widgets::badge(ui, cx + cw - 66.0, cy + 8.0, "Ready", ROOT_GREEN, true);
    }
    cy += 36.0 + 10.0;
    ui.ellipsized(&format!("v{} • JIDU 6j01 / 6j11", st.app_version), cx, cy, cw, 12.0, INK_MUTED);
    cy += 22.0;
    match &st.update_state {
        UpdateState::Idle => {
            widgets::button(ui, Rect::new(cx, cy, cw, 44.0), "Check Updates", Action::CheckUpdates, BtnKind::Blue, true);
        }
        UpdateState::Checking => {
            ui.text("Checking GitHub releases…", cx, cy + 4.0, 12.0, INK_MUTED);
            widgets::progress(ui, Rect::new(cx, cy + 26.0, cw, 6.0), 0.35, FIBER_BLUE);
        }
        UpdateState::Downloading { tag, progress, downloaded, total } => {
            ui.ellipsized(&format!("Downloading {tag}"), cx, cy, cw - 60.0, 12.0, INK_PRIMARY);
            ui.text_r(&format!("{}%", (progress * 100.0).round() as i32), cx + cw, cy, 12.0, SIGNAL_CYAN);
            widgets::progress(ui, Rect::new(cx, cy + 22.0, cw, 6.0), *progress, FIBER_BLUE);
            ui.ellipsized(&format!("{} / {}", fmt_bytes(*downloaded), fmt_bytes(*total)), cx, cy + 36.0, cw - 100.0, 11.0, INK_MUTED);
            widgets::button(ui, Rect::new(cx + cw - 94.0, cy + 40.0, 94.0, 36.0), "Cancel", Action::UpdateCancel, BtnKind::Surface, true);
        }
        UpdateState::Ready { tag, .. } => {
            ui.ellipsized(&format!("Update Ready ({tag})"), cx, cy, cw, 13.0, ROOT_GREEN);
            ui.para("The signed APK finished downloading and is ready to install.", cx, cy + 22.0, cw - 160.0, 11.0, 15.0, INK_MUTED);
            widgets::button(ui, Rect::new(cx + cw - 148.0, cy + 46.0, 148.0, 42.0), "Install", Action::UpdateInstall, BtnKind::Primary, true);
        }
        UpdateState::Failed(msg) => {
            ui.ellipsized("Update Error", cx, cy, cw, 13.0, SYSTEM_RED);
            let m = ellipsize(msg, 11.0, cw - 8.0);
            ui.text(&m, cx, cy + 22.0, 11.0, 0xFFFCA5A5);
            widgets::button(ui, Rect::new(cx + cw - 208.0, cy + 46.0, 98.0, 42.0), "Dismiss", Action::UpdateDismiss, BtnKind::Surface, true);
            widgets::button(ui, Rect::new(cx + cw - 100.0, cy + 46.0, 100.0, 42.0), "Retry", Action::CheckUpdates, BtnKind::Blue, true);
        }
    }
    let _ = (card_title, FieldId::Url);
    y + card_h
}
