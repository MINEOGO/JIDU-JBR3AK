use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{fmt_session, shake_offset, FrameCtx, ScrollId, UiState};
use super::super::widgets::{self, BtnKind};
use super::PAD;
use super::{kv_row, segmented};
use crate::app::state::now_ms;
use crate::app::AppState;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let off = uis.scroll_off(ScrollId::Overview);
    let mut total_h = 0.0f32;
    ui.with_clip(vp, |ui| {
        ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 8.0;
        let gap = if st.compact_dashboard { 9.0 } else { 12.0 };

        let compact_sel = st.compact_dashboard;
        let cw1 = widgets::pill_tint(ui, x, y, 36.0, if compact_sel { "Standard" } else { "Compact" }, compact_sel, FIBER_BLUE, Action::ToggleCompact);
        let cw2 = widgets::pill_tint(ui, x + cw1 + 6.0, y, 36.0, "Widgets", uis.widgets_open, FIBER_BLUE, Action::ToggleWidgets);
        let _ = cw2;
        icons::draw(ui, Icon::Refresh, x + w - 36.0 + 9.0, y + 9.0, 18.0, FIBER_BLUE);
        ui.hit(Action::RefreshOverview, Rect::new(x + w - 36.0, y, 36.0, 36.0));
        y += 36.0 + 8.0;

        if uis.widgets_open {
            let mut px = x;
            let mut py = y;
            for (label, on, act) in [
                ("Telemetry Charts", st.show_chart_widget, Action::ToggleChartWidget),
                ("Flash Storage", st.show_storage_widget, Action::ToggleStorageWidget),
                ("Jailbreak Exploit", st.show_unlock_widget, Action::ToggleUnlockWidget),
            ] {
                let pw = text_width(label, 12.0) + 26.0;
                if px + pw > x + w {
                    px = x;
                    py += 38.0;
                }
                widgets::pill_tint(ui, px, py, 34.0, label, on, ROOT_GREEN, act);
                px += pw + 6.0;
            }
            y = py + 34.0 + 10.0;
        }

        y = router_card(ui, st, uis, x, y, w, ctx.time) + gap;

        if st.show_chart_widget {
            y = telemetry_card(ui, st, uis, x, y, w, ctx.time) + gap;
        }
        if st.show_storage_widget {
            y = storage_card(ui, st, uis, x, y, w) + gap;
        }
        if st.show_unlock_widget {
            y = jailbreak_card(ui, st, uis, x, y, w, ctx.time) + gap;
        }
        total_h = y - vp.y + 12.0;
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Overview, total_h, vp.h);
}

fn router_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let inner = 16.0;
    let cw = w - inner * 2.0;
    let err_lines = st
        .verify_error
        .as_ref()
        .map(|e| wrap_text(e, 12.0, cw - 110.0).len())
        .unwrap_or(0);
    let err_h = if st.verify_error.is_some() && !st.is_verified {
        ((err_lines as f32 * 16.0 + 16.0).max(40.0)) + 10.0
    } else {
        0.0
    };
    let expand_h = if uis.conn_details_open { 6.0 + 1.0 + 10.0 + 24.0 * 3.0 + 8.0 } else { 0.0 };
    let status_h = if st.is_verified { 52.0 } else { 38.0 };
    let card_h = 14.0 + 36.0 + 10.0 + status_h + err_h + expand_h + 4.0 + 58.0 + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let tint = if st.is_verified { ROOT_GREEN } else if st.is_jailbroken || st.verifying { WARM_AMBER } else { INK_MUTED };
    let verify_label = if st.verifying { "Checking" } else if st.is_verified { "Verified" } else { "Verify" };
    let bx = cx + cw - 102.0;
    let br = Rect::new(bx, y + 15.0, 102.0, 34.0);
    ui.rect(br, 17.0, if st.is_verified { 0x2422C55E } else { 0x2B2F81F7 });
    ui.stroke(br, 17.0, if st.is_verified { 0x6622C55E } else { 0x6E2F81F7 }, 0.9);
    let mut label_x = br.x + 12.0;
    if st.verifying {
        ui.circle(label_x + 5.0, br.y + 17.0, 4.0, FIBER_BLUE);
        label_x += 16.0;
    } else if st.is_verified {
        icons::draw(ui, Icon::Check, label_x - 1.0, br.y + 8.0, 18.0, ROOT_GREEN);
        label_x += 18.0;
    } else {
        icons::draw(ui, Icon::Shield, label_x - 1.0, br.y + 8.0, 18.0, FIBER_BLUE);
        label_x += 18.0;
    }
    ui.text(verify_label, label_x, br.y + 9.0, 12.0, if st.is_verified { ROOT_GREEN } else { 0xFFB9D4FF });
    ui.hit(Action::Verify, br);

    ui.rect(Rect::new(cx, y + 15.0, 36.0, 36.0), 10.0, SURFACE2);
    ui.stroke(Rect::new(cx, y + 15.0, 36.0, 36.0), 10.0, BORDER_HAIR, 0.8);
    icons::draw(ui, Icon::Globe, cx + 8.0, y + 23.0, 20.0, tint);
    ui.ellipsized("Router Connection", cx + 46.0, y + 14.0, cw - 152.0, 15.0, INK_PRIMARY);
    let sub = if st.is_verified {
        format!("{} • {}", st.model_text, st.target_host)
    } else {
        st.target_host.clone()
    };
    ui.ellipsized(&sub, cx + 46.0, y + 34.0, cw - 152.0, 11.0, INK_MUTED);

    let mut cy = y + 14.0 + 36.0 + 10.0;
    ui.rect(Rect::new(cx, cy, 40.0, 40.0), 11.0, SURFACE2);
    ui.stroke(Rect::new(cx, cy, 40.0, 40.0), 11.0, BORDER_HAIR, 0.8);
    icons::draw(ui, Icon::Globe, cx + 10.0, cy + 10.0, 20.0, tint);
    let badge_color = if st.is_verified {
        ROOT_GREEN
    } else if st.verifying || st.is_jailbroken {
        WARM_AMBER
    } else {
        SYSTEM_RED
    };
    widgets::badge(ui, cx + 51.0, cy - 1.0, &ellipsize(&st.status_text, 10.0, cw - 110.0), badge_color, true);
    if st.is_verified {
        let secs = if st.connected_since_ms > 0 {
            now_ms().saturating_sub(st.connected_since_ms) / 1000
        } else {
            0
        };
        let q = if (1..=40).contains(&st.latency_ms) {
            "Strong"
        } else if st.latency_ms <= 120 {
            "Fair"
        } else {
            "Slow"
        };
        let line = format!("Session {} • {}ms ({})", fmt_session(secs), st.latency_ms, q);
        ui.ellipsized(&line, cx + 51.0, cy + 26.0, cw - 100.0, 11.0, INK_MUTED);
    }
    let mut ex_icon = Icon::ChevronDown;
    let _ = &mut ex_icon;
    icons::draw(ui, if uis.conn_details_open { Icon::ChevronDown } else { Icon::ChevronRight }, cx + cw - 36.0 + 8.0, cy + 8.0, 20.0, INK_MUTED);
    ui.hit(Action::ToggleConnDetails, Rect::new(cx + cw - 40.0, cy, 40.0, 40.0));
    cy += status_h;

    if let Some(err) = &st.verify_error {
        if !st.is_verified {
            let h = super::error_banner(ui, Rect::new(cx, cy, cw, 40.0), err, "Retry", Action::Verify);
            cy += h + 10.0;
        }
    }
    if uis.conn_details_open {
        cy += 6.0;
        ui.rect(Rect::new(cx, cy, cw, 1.0), 0.0, BORDER_HAIR);
        cy += 11.0;
        kv_row(ui, cx, cy, cw, "Target Gateway", &st.target_host, INK_PRIMARY);
        cy += 24.0;
        kv_row(ui, cx, cy, cw, "Router Model", &st.model_text, INK_PRIMARY);
        cy += 24.0;
        kv_row(ui, cx, cy, cw, "Root Account", if st.is_verified { "uid=0 (root)" } else { "Unverified" }, if st.is_verified { ROOT_GREEN } else { INK_DIM });
        cy += 24.0 + 8.0;
    }
    cy += 4.0;
    let row = Rect::new(cx, cy, cw, 58.0);
    ui.rect(row, 14.0, SURFACE2);
    ui.stroke(row, 14.0, BORDER_HAIR, 0.8);
    ui.rect(Rect::new(row.x + 12.0, row.y + 15.0, 28.0, 28.0), 8.0, if st.boot_ssh { ROOT_GREEN } else { SURFACE3 });
    icons::draw(ui, Icon::Power, row.x + 18.0, row.y + 21.0, 16.0, WHITE);
    ui.text("SSH on Boot", row.x + 50.0, row.y + 10.0, 13.0, INK_PRIMARY);
    ui.text("Auto-start dropbear daemon", row.x + 50.0, row.y + 30.0, 11.0, INK_MUTED);
    if st.is_verified {
        widgets::switch(ui, row.right() - 13.0 - 46.0, row.y + (row.h - 27.0) * 0.5, st.boot_ssh);
        ui.hit(Action::ToggleBootSsh, row);
    } else {
        ui.rect(Rect::new(row.right() - 13.0 - 46.0, row.y + 15.5, 46.0, 27.0), 14.0, with_alpha(SURFACE3, 0.5));
        ui.circle(row.right() - 13.0 - 46.0 + 11.5, row.y + 15.5 + 13.5, 10.0, with_alpha(INK_MUTED, 0.5));
    }
    let _ = time;
    y + card_h
}

fn stat_tile(ui: &mut Ui, r: Rect, title: &str, value: &str, icon: Icon, tint: u32, values: &[f32], max_hint: Option<f32>, detail: &[String], compact: bool, loading: bool, time: f32) {
    ui.rect(r, 14.0, SURFACE2);
    ui.stroke(r, 14.0, BORDER_HAIR, 0.8);
    icons::draw(ui, icon, r.x + 10.0, r.y + 10.0, 14.0, tint);
    ui.text(title, r.x + 28.0, r.y + 9.0, 11.0, INK_MUTED);
    if loading {
        ui.rect(Rect::new(r.right() - 20.0, r.y + 11.0, 8.0, 8.0), 4.0, with_alpha(SIGNAL_CYAN, 0.5 + 0.5 * (time * 4.0).sin().abs()));
    }
    let vs = ellipsize(value, if compact { 17.0 } else { 19.0 }, r.w - 20.0);
    ui.text(&vs, r.x + 10.0, r.y + 25.0, if compact { 17.0 } else { 19.0 }, INK_PRIMARY);
    let chart_h = if compact { 30.0 } else { 42.0 };
    let chart = Rect::new(r.x + 10.0, r.y + 54.0, r.w - 20.0, chart_h);
    widgets::line_chart(ui, chart, values, tint, max_hint);
    if !compact {
        let mut dy = chart.bottom() + 5.0;
        for d in detail {
            ui.ellipsized(d, r.x + 10.0, dy, r.w - 20.0, 10.5, INK_MUTED);
            dy += 14.0;
        }
    }
}

fn telemetry_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let inner = 16.0;
    let cw = w - inner * 2.0;
    let compact = st.compact_dashboard;
    let tile_h = if compact { 90.0 } else { 138.0 };
    let card_h = 14.0 + 36.0 + 10.0 + 38.0 + 12.0 + tile_h * 2.0 + 10.0 + 38.0 + 12.0 + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let tint = if st.is_verified { ROOT_GREEN } else { INK_MUTED };
    ui.rect(Rect::new(cx, y + 15.0, 36.0, 36.0), 10.0, with_alpha(SIGNAL_CYAN, 0.16));
    icons::draw(ui, Icon::Gauge, cx + 8.0, y + 23.0, 20.0, SIGNAL_CYAN);
    ui.ellipsized("System Telemetry", cx + 46.0, y + 14.0, cw - 146.0, 15.0, INK_PRIMARY);
    let sub = if let Some(s) = st.ul_hist.last() {
        format!("Updated {}", s.time_label)
    } else if st.is_verified {
        "Sampling…".to_string()
    } else {
        "Connect SSH to stream".to_string()
    };
    ui.ellipsized(&sub, cx + 46.0, y + 34.0, cw - 146.0, 11.0, INK_MUTED);
    let pause_x = cx + cw - 36.0 - 6.0 - 36.0;
    icons::draw(ui, if st.telemetry_paused { Icon::Play } else { Icon::Stop }, pause_x + 9.0, y + 23.0, 18.0, if st.telemetry_paused { WARM_AMBER } else { INK_MUTED });
    ui.hit(Action::ToggleTelemetryPause, Rect::new(pause_x, y + 14.0, 36.0, 36.0));
    icons::draw(ui, Icon::Refresh, cx + cw - 36.0 + 9.0, y + 23.0, 18.0, if st.is_verified { FIBER_BLUE } else { INK_DIM });
    ui.hit_if(st.is_verified, Action::SampleNow, Rect::new(cx + cw - 36.0, y + 14.0, 36.0, 36.0));

    let mut cy = y + 14.0 + 36.0 + 10.0;
    segmented(ui, Rect::new(cx, cy, cw, 38.0), &["30s Live", "2m Window", "10m History"], st.telemetry_range_idx, Action::SetRange);
    cy += 38.0 + 12.0;
    let tile_w = (cw - 10.0) * 0.5;
    let cpu_vals: Vec<f32> = st.visible_samples(&st.cpu_hist).iter().map(|s| s.value).collect();
    let ram_vals: Vec<f32> = st.visible_samples(&st.ram_hist).iter().map(|s| s.value).collect();
    let dl_vals: Vec<f32> = st.visible_samples(&st.dl_hist).iter().map(|s| s.value).collect();
    let ul_vals: Vec<f32> = st.visible_samples(&st.ul_hist).iter().map(|s| s.value).collect();
    let loading = st.verifying || st.refreshing_cpu_ram || st.refreshing_net;
    let cpu_detail: Vec<String> = if compact { vec![] } else { vec![format!("Samples: {}", cpu_vals.len())] };
    let ram_detail: Vec<String> = if compact {
        vec![]
    } else {
        vec![format!("RAM Total: {}", st.ram_total_label), format!("Load Avg: {}", st.load_text)]
    };
    let dl_detail: Vec<String> = if compact { vec![] } else { vec![format!("Uptime {}", st.uptime_text)] };
    let range_label = ["30s", "2m", "10m"][st.telemetry_range_idx.min(2)];
    let ul_detail: Vec<String> = if compact {
        vec![]
    } else {
        vec![format!("Samples: {}", ul_vals.len()), format!("Range: {}", range_label)]
    };
    let cpu_val = if st.telemetry_pulse > 0 { format!("{:.1}%", st.cpu_raw) } else { st.cpu_text.clone() };
    let ram_val = if st.telemetry_pulse > 0 {
        format!("{} ({}%)", st.ram_used_label, st.ram_pct)
    } else {
        st.ram_text.clone()
    };
    stat_tile(ui, Rect::new(cx, cy, tile_w, tile_h), "CPU", &cpu_val, Icon::Cpu, SIGNAL_CYAN, &cpu_vals, Some(100.0), &cpu_detail, compact, loading && st.refreshing_cpu_ram, time);
    stat_tile(ui, Rect::new(cx + tile_w + 10.0, cy, tile_w, tile_h), "Memory", &ram_val, Icon::Ram, FIBER_BLUE, &ram_vals, Some(100.0), &ram_detail, compact, loading && st.refreshing_cpu_ram, time);
    cy += tile_h + 10.0;
    stat_tile(ui, Rect::new(cx, cy, tile_w, tile_h), "Download", &st.dl_text, Icon::ArrowDown, ROOT_GREEN, &dl_vals, None, &dl_detail, compact, loading && st.refreshing_net, time);
    stat_tile(ui, Rect::new(cx + tile_w + 10.0, cy, tile_w, tile_h), "Upload", &st.ul_text, Icon::ArrowUp, WARM_AMBER, &ul_vals, None, &ul_detail, compact, loading && st.refreshing_net, time);
    cy += tile_h + 10.0;
    let _ = (uis, tint);
    widgets::button(ui, Rect::new(cx, cy, cw, 38.0), "Sample Now", Action::SampleNow, BtnKind::Blue, st.is_verified);
    y + card_h
}

fn storage_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32) -> f32 {
    let inner = 16.0;
    let cw = w - inner * 2.0;
    let warn = st.disk_pct >= 85;
    let detail_lines = if uis.show_disk_details && !st.disk_details.is_empty() {
        wrap_text(&st.disk_details, 11.0, cw).len()
    } else {
        0
    };
    let card_h = 14.0 + 36.0 + 10.0 + (if warn { 30.0 } else { 0.0 }) + 26.0 + 10.0 + 10.0 + 10.0 + 26.0 + 8.0
        + if uis.show_disk_details { 8.0 + 1.0 + 10.0 + detail_lines as f32 * 16.0 + 6.0 } else { 0.0 }
        + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    widgets::section_header(ui, cx, y + 15.0, cw, "Flash Storage", &format!("{} • {}", st.disk_text, st.disk_avail_text), Icon::Save, WARM_AMBER);
    let mut cy = y + 14.0 + 36.0 + 10.0;
    if warn {
        ui.rect(Rect::new(cx, cy, cw, 26.0), 8.0, 0x1FF59E0B);
        icons::draw(ui, Icon::Warning, cx + 7.0, cy + 6.0, 14.0, WARM_AMBER);
        ui.text("Low flash storage remaining", cx + 27.0, cy + 6.0, 11.0, WARM_AMBER);
        cy += 30.0;
    }
    let pct_label = format!("{}%", st.disk_pct);
    ui.text("Root filesystem", cx, cy + 2.0, 12.0, INK_MUTED);
    ui.text_r(&pct_label, cx + cw, cy - 2.0, if warn { 18.0 } else { 16.0 }, if warn { WARM_AMBER } else { INK_PRIMARY });
    cy += 26.0;
    widgets::progress(ui, Rect::new(cx, cy, cw, 10.0), st.disk_pct as f32 / 100.0, if warn { WARM_AMBER } else { SIGNAL_CYAN });
    cy += 10.0 + 10.0;
    let tap = Rect::new(cx, cy, cw, 26.0);
    ui.text("Tap for partition breakdown", cx, cy + 3.0, 11.0, INK_DIM);
    let toggle_label = if uis.show_disk_details { "Hide" } else { "Details" };
    ui.text_r(toggle_label, cx + cw, cy + 3.0, 11.5, FIBER_BLUE);
    ui.hit(Action::ToggleDiskDetails, tap);
    cy += 26.0 + 8.0;
    if uis.show_disk_details {
        cy += 8.0;
        ui.rect(Rect::new(cx, cy, cw, 1.0), 0.0, BORDER_HAIR);
        cy += 10.0;
        if st.disk_details.is_empty() {
            ui.text("No partition detail available.", cx, cy, 11.0, INK_DIM);
        } else {
            let lines = wrap_text(&st.disk_details, 11.0, cw);
            for l in lines {
                ui.text(&l, cx, cy, 11.0, INK_MUTED);
                cy += 16.0;
            }
        }
    }
    y + card_h
}

fn jailbreak_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let inner = 16.0;
    let cw = w - inner * 2.0;
    let console_h = 130.0f32;
    let show_ssh = st.is_jailbroken || st.is_verified;
    let card_h = 14.0 + 36.0 + 10.0 + 60.0 + 12.0 + 46.0 + 12.0
        + if st.busy && st.exploit_progress > 0.0 { 16.0 } else { 0.0 }
        + 28.0 + console_h + if show_ssh { 12.0 + 48.0 } else { 0.0 }
        + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    widgets::section_header(ui, cx, y + 15.0, cw, "Jailbreak Exploit", "Router WCGI unlock pipeline", Icon::Power, VIOLET);
    if st.busy {
        let pct = format!("{}%", (st.exploit_progress * 100.0).round() as i32);
        let bw = text_width(&pct, 10.0) + 20.0;
        widgets::badge(ui, cx + cw - bw, y + 22.0, &pct, FIBER_BLUE, true);
    }
    let mut cy = y + 14.0 + 36.0 + 10.0;
    let gap = 10.0;
    let fw1 = (cw - gap) * 1.15 / 2.0;
    let fw2 = (cw - gap) - fw1;
    let shake = shake_offset(time, uis.jailbreak_shake_t);
    let fx1 = cx + shake;
    super::label(ui, "Router URL", fx1, cy, INK_MUTED);
    super::label(ui, "Admin Pass", cx + fw1 + gap + shake, cy, INK_MUTED);
    let fr1 = Rect::new(fx1, cy + 17.0, fw1, 43.0);
    let fr2 = Rect::new(cx + fw1 + gap + shake, cy + 17.0, fw2, 43.0);
    widgets::field(ui, fr1, &st.url_input, "https://192.168.31.1", uis.is_open(FieldId::Url), FieldId::Url, false, false, uis.blink_on);
    widgets::field(ui, fr2, &st.pass_input, "Admin Pass", uis.is_open(FieldId::AdminPass), FieldId::AdminPass, false, true, uis.blink_on);
    cy += 60.0 + 6.0;
    let label = if st.busy { "Running Exploit…" } else { "Start Jailbreak" };
    let br = Rect::new(cx, cy, cw, 46.0);
    let a = if st.busy { 0.55 } else { 1.0 };
    ui.grad(br, 12.0, with_alpha(SYSTEM_RED, a), with_alpha(mix(SYSTEM_RED, 0xFF000000, 0.25), a));
    ui.stroke(br, 12.0, with_alpha(RIM_TOP, a), 0.9);
    icons::draw(ui, Icon::Power, cx + cw * 0.5 - text_width(label, 14.0) * 0.5 - 24.0, cy + 13.0, 20.0, WHITE);
    ui.text_c(label, cx + cw * 0.5 + 6.0, cy + 14.0, 14.0, WHITE);
    if !st.busy {
        ui.hit(Action::StartExploit, br);
    }
    cy += 46.0 + 12.0;
    if st.busy && st.exploit_progress > 0.0 {
        widgets::progress(ui, Rect::new(cx, cy, cw, 5.0), st.exploit_progress, SYSTEM_RED);
        cy += 16.0;
    }
    let con_r = Rect::new(cx, cy, cw, 28.0 + console_h);
    ui.rect(con_r, 14.0, CONSOLE);
    ui.stroke(con_r, 14.0, BORDER_HAIR, 0.8);
    ui.rect(Rect::new(cx, cy, cw, 28.0), 14.0, SURFACE2);
    ui.rect(Rect::new(cx, cy + 14.0, cw, 14.0), 0.0, SURFACE2);
    ui.text("Exploit Console", cx + 10.0, cy + 7.0, 11.0, INK_MUTED);
    let hint = format!("{} lines • Tap to resize", st.logs.len());
    ui.text_r(&hint, cx + cw - 10.0, cy + 7.0, 10.0, INK_DIM);
    ui.hit(Action::ResizeConsole, Rect::new(cx, cy, cw, 28.0));
    cy += 28.0;
    let lh = 15.0;
    let fit = ((console_h - 16.0) / lh).floor().max(1.0) as usize;
    let start = st.logs.len().saturating_sub(fit);
    let list: Vec<String> = st.logs.iter().skip(start).cloned().collect();
    let box_r = Rect::new(cx + 10.0, cy, cw - 20.0, console_h - 8.0);
    ui.with_clip(box_r, |ui| {
        let mut ly = cy + 6.0;
        for line in &list {
            let shown = ellipsize(line, 11.0, box_r.w);
            if let Some(color) = log_color(line) {
                ui.text(&shown, box_r.x, ly, 11.0, color);
            } else {
                ui.text(&shown, box_r.x, ly, 11.0, 0xFF86EFAC);
            }
            ly += lh;
        }
    });
    cy += console_h;
    if show_ssh {
        cy += 12.0;
        let row = Rect::new(cx, cy, cw, 48.0);
        ui.rect(row, 12.0, SURFACE2);
        ui.stroke(row, 12.0, BORDER_HAIR, 0.8);
        let cmd = format!("ssh root@{}", st.target_host);
        ui.ellipsized(&cmd, row.x + 12.0, row.y + 15.0, row.w - 64.0, 12.0, SIGNAL_CYAN);
        let copied = time < uis.copy_ack_until;
        let ir = Rect::new(row.right() - 48.0, row.y + 6.0, 36.0, 36.0);
        ui.rect(ir, 10.0, if copied { 0x2222C55E } else { SURFACE3 });
        ui.stroke(ir, 10.0, if copied { 0x6622C55E } else { BORDER_HAIR }, 0.8);
        icons::draw(ui, if copied { Icon::Check } else { Icon::Copy }, ir.x + 9.0, ir.y + 9.0, 18.0, if copied { ROOT_GREEN } else { INK_PRIMARY });
        ui.hit(Action::CopySshCommand, ir);
    }
    y + card_h
}

fn log_color(line: &str) -> Option<u32> {
    let low = line.to_ascii_lowercase();
    if low.contains("[err]") || low.contains("fail") || low.contains("error") {
        Some(SYSTEM_RED)
    } else if low.contains("warn") {
        Some(WARM_AMBER)
    } else if low.contains("ok") || low.contains("online") || low.contains("verified") {
        Some(ROOT_GREEN)
    } else {
        None
    }
}
