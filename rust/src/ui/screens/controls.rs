use super::super::action::Action;
use super::super::draw::*;
use super::super::icons::Icon;
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets;
use super::{jidu_section_card, PAD};
use crate::app::AppState;
use crate::models::{fmt_bytes, ServiceStatus, UpdateState};
use crate::services::manager::{ActionIcon, SERVICE_OPS};

pub const PRESETS: [u32; 7] = [0xFF00E5FF, 0xFF2F81F7, 0xFF8B5CF6, 0xFFEF4444, 0xFFF59E0B, 0xFF22C55E, 0xFFFFFFFF];

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let full = Rect::new(0.0, 0.0, ui.vw, ui.vh);
    let off = uis.scroll_off(ScrollId::Controls) + uis.overscroll_bottom;
    let mut total_h = 0.0f32;
    ui.with_hit_clip(vp, |ui| {
        ui.with_clip(full, |ui| {
            ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 4.0;
        y = led_card(ui, st, uis, ctx, x, y, w) + 12.0;
        y = service_card(ui, st, uis, x, y, w) + 12.0;
        y = app_card(ui, st, uis, ctx, x, y, w) + 12.0;
        total_h = y - vp.y + 8.0;
        });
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

fn led_card(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let rec_t = ctx.anim(uis, "led_rec", !st.led_history.is_empty()).clamp(0.0, 1.0);
    let recent_h = (gap + 22.0) * rec_t;
    let card_h = pad + 36.0 + gap + 210.0 + gap + 18.0 + 34.0 + 4.0 + 36.0 + gap + 32.0 + recent_h + pad;

    jidu_section_card(ui, uis, 4, 0, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        let pct = (st.led_brightness * 100.0).round() as i32;
        ui.text_sb("RGB LED Controller", cx, cy + 1.0, 14.0, INK_PRIMARY);
        let sub = if st.led_enabled {
            format!("Brightness {pct}%")
        } else {
            "LED Off".to_string()
        };
        ui.ellipsized(&sub, cx, cy + 20.0, cw - 88.0, 11.0, INK_MUTED);
        let eff = uis.led_preview_color();
        let prev_cx = cx + cw - 46.0 - 8.0 - 12.0;
        let prev_cy = cy + 18.0;
        ui.circle(prev_cx, prev_cy, 12.0, eff);
        ui.stroke(Rect::new(prev_cx - 12.0, prev_cy - 12.0, 24.0, 24.0), 12.0, BORDER_STRONG, 1.0);
        widgets::jidu_switch(ui, cx + cw - 46.0, cy + 4.5, uis.led_sw_t, true);
        ui.hit(Action::LedOn, Rect::new(cx + cw - 52.0, cy, 52.0, 36.0));
        cy += 36.0 + gap;

        let wheel_r = 105.0;
        let wcx = cx + cw * 0.5;
        let wcy = cy + wheel_r;
        let (hue, sat) = argb_to_hue_sat(st.led_base_color);
        ui.with_clip(Rect::new(cx, cy - 4.0, cw, 218.0), |ui| {
            ui.wheel(wcx, wcy, wheel_r, hue, sat);
        });
        ctx.rects.insert("led_wheel", Rect::new(wcx - wheel_r, wcy - wheel_r, wheel_r * 2.0, wheel_r * 2.0));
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
        ui.hit(Action::LedWheel, Rect::new(wcx - wheel_r, wcy - wheel_r, wheel_r * 2.0, wheel_r * 2.0));
        cy += 210.0 + gap;

        ui.text("Brightness", cx, cy, 12.0, INK_MUTED);
        ui.text_r(&format!("{pct}%"), cx + cw, cy, 12.0, INK_PRIMARY);
        cy += 18.0;
        let slider_r = Rect::new(cx, cy, cw, 34.0);
        ctx.rects.insert("led_slider", slider_r);
        let slider_col = if st.led_base_color == 0xFF000000 { FIBER_BLUE } else { st.led_base_color };
        widgets::slider(ui, slider_r, uis.anim_led_brightness, slider_col, true);
        ui.hit(Action::LedSlider, slider_r);
        cy += 34.0 + 4.0;
        widgets::jidu_pill_rect(
            ui,
            uis,
            Rect::new(cx, cy, cw, 36.0),
            if st.led_busy { "Applying…" } else { "Apply Brightness" },
            Some(Icon::Lightbulb),
            FIBER_BLUE,
            true,
            st.led_busy,
            false,
            !st.led_busy,
            Action::LedApply,
        );
        cy += 36.0 + gap;

        ui.text("Presets", cx, cy + 8.0, 11.0, INK_MUTED);
        let sw_d = 26.0;
        let sw_gap = 8.0;
        let row_w = PRESETS.len() as f32 * sw_d + (PRESETS.len() - 1) as f32 * sw_gap;
        let mut sx = cx + cw - row_w;
        for (i, c) in PRESETS.iter().enumerate() {
            let sel = st.led_enabled && st.led_base_color == *c;
            let anim_t = uis.anim_led_preset_t.get(i).copied().unwrap_or(0.0).clamp(0.0, 1.0);
            let rad = sw_d * 0.5 * (1.0 + 0.18 * anim_t);
            let px = sx + sw_d * 0.5;
            let py = cy + 16.0;
            ui.circle(px, py, rad, *c);
            ui.stroke(
                Rect::new(px - rad, py - rad, rad * 2.0, rad * 2.0),
                rad,
                if sel { WHITE } else { BORDER_HAIR },
                if sel { 2.0 } else { 0.8 },
            );
            ui.hit(Action::LedPreset(*c), Rect::new(sx - 5.0, cy - 2.0, sw_d + 10.0, 36.0));
            sx += sw_d + sw_gap;
        }
        cy += 32.0;

        if rec_t > 0.01 && !st.led_history.is_empty() {
            ui.with_clip(Rect::new(cx, cy, cw, recent_h), |ui| {
                ui.with_alpha(rec_t, |ui| {
                    cy += gap;
                    ui.text("Recent", cx, cy + 3.0, 11.0, INK_MUTED);
                    let n = st.led_history.len().min(6);
                    let r_w = n as f32 * 20.0 + (n - 1) as f32 * 6.0;
                    let mut rx = cx + cw - r_w;
                    for c in st.led_history.iter().take(6) {
                        ui.circle(rx + 10.0, cy + 10.0, 10.0, *c);
                        ui.stroke(Rect::new(rx, cy, 20.0, 20.0), 10.0, BORDER_HAIR, 0.8);
                        ui.hit(Action::LedRecent(*c), Rect::new(rx - 4.0, cy - 8.0, 28.0, 36.0));
                        rx += 26.0;
                    }
                });
            });
        }
    })
}

fn svc_icon(a: ActionIcon) -> Icon {
    match a {
        ActionIcon::Restart => Icon::RestartAlt,
        ActionIcon::Dns => Icon::Dns,
        ActionIcon::Archive => Icon::Archive,
        ActionIcon::Terminal => Icon::Terminal,
        ActionIcon::Memory => Icon::Cpu,
        ActionIcon::Power => Icon::Power,
        ActionIcon::Lock => Icon::Lock,
        ActionIcon::Key => Icon::Key,
    }
}

fn service_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let tiles = SERVICE_OPS.len() + 2;
    let rows = (tiles + 1) / 2;
    let tile_h = 48.0;
    let grid_h = rows as f32 * tile_h + (rows - 1) as f32 * 8.0;
    let sh_t = uis.anim_svc_hist.clamp(0.0, 1.0);
    let hist_items = st.svc_history.len().min(6);
    let hist_h = if hist_items > 0 {
        (gap + hist_items as f32 * 22.0) * sh_t
    } else {
        0.0
    };
    let card_h = pad + 36.0 + gap + grid_h + hist_h + gap + 130.0 + pad;

    jidu_section_card(ui, uis, 4, 1, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Service Management", cx, cy + 1.0, 14.0, INK_PRIMARY);
        ui.ellipsized(&format!("{} operations recorded", st.svc_history.len()), cx, cy + 20.0, cw - 92.0, 11.0, INK_MUTED);
        let h_lbl = if uis.show_svc_history { "Hide Log" } else { "History" };
        let h_w = widgets::jidu_pill_width(h_lbl, false);
        widgets::jidu_pill_rect(
            ui,
            uis,
            Rect::new(cx + cw - h_w, cy, h_w, 36.0),
            h_lbl,
            None,
            INK_MUTED,
            false,
            false,
            false,
            true,
            Action::SvcToggleHistory,
        );
        cy += 36.0 + gap;

        let tw = (cw - 8.0) * 0.5;
        for i in 0..tiles {
            let col = i % 2;
            let row = i / 2;
            let r = Rect::new(cx + (tw + 8.0) * col as f32, cy + (tile_h + 8.0) * row as f32, tw, tile_h);
            let (title, ico, tint, danger, action, status): (&str, Icon, u32, bool, Action, Option<ServiceStatus>) = if i < SERVICE_OPS.len() {
                let op = &SERVICE_OPS[i];
                let act = if op.danger { Action::RebootRouter } else { Action::SvcRun(i) };
                (op.label, svc_icon(op.icon), op.color, op.danger, act, st.svc_status_map.get(op.label).copied())
            } else if i == SERVICE_OPS.len() {
                ("Root Password", Icon::Lock, FIBER_BLUE, false, Action::OpenRootPw, None)
            } else {
                ("Clear Saved Pass", Icon::Key, 0xFF4B5563, false, Action::ClearSavedPass, None)
            };
            let sub = match status {
                Some(ServiceStatus::Running) => Some("Running…"),
                Some(ServiceStatus::Success) => Some("Done"),
                Some(ServiceStatus::Error) => Some("Failed"),
                _ => None,
            };
            let is_running = status == Some(ServiceStatus::Running);
            widgets::jidu_action_tile(
                ui,
                uis,
                r,
                ico,
                title,
                tint,
                danger,
                is_running,
                sub,
                !is_running,
                action,
            );
        }
        cy += grid_h;

        if sh_t > 0.01 && hist_items > 0 {
            ui.with_clip(Rect::new(cx, cy, cw, hist_h), |ui| {
                ui.with_alpha(sh_t, |ui| {
                    let mut hy = cy + gap;
                    for rec in st.svc_history.iter().take(6) {
                        ui.ellipsized(&format!("{} • {}", rec.time, rec.name), cx, hy, cw - 92.0, 11.0, INK_PRIMARY);
                        ui.ellipsized_r(&rec.status, cx + cw, hy, 86.0, 11.0, if rec.ok { ROOT_GREEN } else { SYSTEM_RED });
                        hy += 22.0;
                    }
                });
            });
            cy += hist_h;
        }
        cy += gap;

        let log_r = Rect::new(cx, cy, cw, 130.0);
        ui.rect(log_r, 12.0, CONSOLE);
        ui.stroke(log_r, 12.0, BORDER_HAIR, 0.8);
        let box_r = log_r.inset(10.0, 10.0);
        ui.with_clip(box_r, |ui| {
            let mut ly = box_r.y;
            for line in st.svc_out.lines() {
                if ly > box_r.bottom() - 4.0 {
                    break;
                }
                ui.ellipsized_w(line, box_r.x, ly, box_r.w, 11.0, INK_MUTED, 0, true);
                ly += 15.0;
            }
        });
    })
}

fn app_card(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let dl_active = matches!(st.update_state, UpdateState::Downloading { .. });
    let dl_t = ctx.anim(uis, "ctrl_dl", dl_active).clamp(0.0, 1.0);
    let dl_h = (gap + 7.0 + 6.0 + 16.0) * dl_t;
    let card_h = pad + 26.0 + gap + 38.0 + dl_h + pad;

    jidu_section_card(ui, uis, 4, 2, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Application & Updates", cx, cy + 2.0, 14.0, INK_PRIMARY);
        cy += 26.0 + gap;

        let (btn_lbl, busy) = match &st.update_state {
            UpdateState::Checking => ("Checking".to_string(), true),
            UpdateState::Downloading { progress, .. } => (format!("{}%", (progress * 100.0).round() as i32), true),
            UpdateState::Ready { .. } => ("Install".to_string(), false),
            _ => ("Check Updates".to_string(), false),
        };
        let bw = widgets::jidu_pill_width(&btn_lbl, true);
        ui.text_sb("airfiber jbr3ak", cx, cy + 2.0, 15.0, INK_PRIMARY);
        ui.ellipsized(&format!("v{} • JIDU 6j01 / 6j11", st.app_version), cx, cy + 22.0, cw - bw - 10.0, 12.0, INK_MUTED);
        let act = if matches!(st.update_state, UpdateState::Ready { .. }) {
            Action::UpdateInstall
        } else {
            Action::CheckUpdates
        };
        widgets::jidu_pill_rect(
            ui,
            uis,
            Rect::new(cx + cw - bw, cy + 1.0, bw, 36.0),
            &btn_lbl,
            Some(Icon::Download),
            FIBER_BLUE,
            true,
            busy,
            false,
            true,
            act,
        );
        cy += 38.0;

        if dl_t > 0.01 {
            if let UpdateState::Downloading { progress, downloaded, total, .. } = &st.update_state {
                ui.with_clip(Rect::new(cx, cy, cw, dl_h), |ui| {
                    ui.with_alpha(dl_t, |ui| {
                        cy += gap;
                        widgets::progress(ui, Rect::new(cx, cy, cw, 7.0), uis.anim_dl_prog.clamp(0.0, 1.0), FIBER_BLUE);
                        cy += 13.0;
                        let dl_txt = if *total > 0 {
                            format!("{} / {}", fmt_bytes(*downloaded), fmt_bytes(*total))
                        } else {
                            fmt_bytes(*downloaded)
                        };
                        ui.text(&dl_txt, cx, cy, 11.0, INK_MUTED);
                        ui.text_r(&format!("{}%", (progress * 100.0).round() as i32), cx + cw, cy, 11.0, FIBER_BLUE);
                    });
                });
            }
        }
    })
}
