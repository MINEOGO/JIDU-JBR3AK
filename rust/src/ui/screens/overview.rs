use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{fmt_session, shake_offset, FrameCtx, ScrollId, UiState};
use super::super::widgets;
use super::{error_banner, jidu_section_card, kv_row, segmented, shimmer, PAD};
use crate::app::state::now_ms;
use crate::app::AppState;
use crate::models::fmt_bytes;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let full = Rect::new(0.0, 0.0, ui.vw, ui.vh);
    let off = uis.scroll_off(ScrollId::Overview) + uis.overscroll_bottom;
    let mut total_h = 0.0f32;
    ui.with_hit_clip(vp, |ui| {
        ui.with_clip(full, |ui| {
            ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 4.0 + uis.pull_offset * 0.55;
        let gap = if st.compact_dashboard { 9.0 } else { 12.0 };

        let compact_sel = st.compact_dashboard;
        let cw1 = widgets::jidu_pill_button(
            ui,
            uis,
            x,
            y,
            if compact_sel { "Standard" } else { "Compact" },
            Some(Icon::Compact),
            if compact_sel { FIBER_BLUE } else { INK_MUTED },
            compact_sel,
            false,
            false,
            true,
            Action::ToggleCompact,
        );
        widgets::jidu_pill_button(
            ui,
            uis,
            x + cw1 + 6.0,
            y,
            "Widgets",
            Some(Icon::Dashboard),
            if uis.widgets_open { FIBER_BLUE } else { INK_MUTED },
            uis.widgets_open,
            false,
            false,
            true,
            Action::ToggleWidgets,
        );
        widgets::jidu_icon_button(
            ui,
            uis,
            x + w - 36.0,
            y,
            Icon::Refresh,
            FIBER_BLUE,
            st.verifying || st.refreshing_overview,
            false,
            true,
            Action::RefreshOverview,
        );
        y += 36.0;

        let wt = uis.anim_widgets.clamp(0.0, 1.0);
        if wt > 0.01 {
            let mut px = x;
            let mut lines = 1usize;
            for (lbl, on, _) in [
                ("Telemetry Charts", st.show_chart_widget, Action::ToggleChartWidget),
                ("Flash Storage", st.show_storage_widget, Action::ToggleStorageWidget),
                ("Jailbreak Exploit", st.show_unlock_widget, Action::ToggleUnlockWidget),
            ] {
                let pw = widgets::jidu_pill_width(lbl, on);
                if px + pw > x + w && px > x {
                    px = x;
                    lines += 1;
                }
                px += pw + 6.0;
            }
            let full_h = 8.0 + lines as f32 * 36.0 + (lines - 1) as f32 * 6.0;
            let vis_h = full_h * wt;
            ui.with_clip(Rect::new(x, y, w, vis_h), |ui| {
                ui.with_alpha(wt, |ui| {
                    let mut px = x;
                    let mut py = y + 8.0;
                    for (lbl, on, act) in [
                        ("Telemetry Charts", st.show_chart_widget, Action::ToggleChartWidget),
                        ("Flash Storage", st.show_storage_widget, Action::ToggleStorageWidget),
                        ("Jailbreak Exploit", st.show_unlock_widget, Action::ToggleUnlockWidget),
                    ] {
                        let pw = widgets::jidu_pill_width(lbl, on);
                        if px + pw > x + w && px > x {
                            px = x;
                            py += 42.0;
                        }
                        widgets::jidu_pill_button(
                            ui,
                            uis,
                            px,
                            py,
                            lbl,
                            None,
                            if on { ROOT_GREEN } else { INK_MUTED },
                            on,
                            false,
                            on,
                            true,
                            act,
                        );
                        px += pw + 6.0;
                    }
                });
            });
            y += vis_h;
        }

        y += gap;
        y = router_card(ui, st, uis, ctx, x, y, w) + gap;

        if st.show_chart_widget {
            y = telemetry_card(ui, st, uis, x, y, w, ctx.time) + gap;
        }
        if st.show_storage_widget {
            y = storage_card(ui, st, uis, x, y, w, ctx.time) + gap;
        }
        if st.show_unlock_widget {
            y = jailbreak_card(ui, st, uis, ctx, x, y, w) + gap;
        }
        total_h = y - vp.y + 8.0;
        });
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Overview, total_h, vp.h);
}

fn router_card(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let time = ctx.time;
    let pad = if st.compact_dashboard { 11.0 } else { 14.0 };
    let gap = if st.compact_dashboard { 8.0 } else { 12.0 };
    let cw = w - pad * 2.0;
    let err_show = st.verify_error.is_some() && !st.is_verified;
    let err_t = ctx.anim(uis, "err_verify", err_show).clamp(0.0, 1.0);
    let verify_chk = ctx.check_progress(uis, "verify_chk", st.is_verified && !st.verifying);
    let err_raw_h = if let Some(err) = &st.verify_error {
        let tw = cw - 38.0 - 88.0;
        let lines = wrap_text(err, 12.0, tw.max(60.0)).len();
        (lines as f32 * 16.0 + 20.0).max(46.0) + gap
    } else {
        0.0
    };
    let err_h = err_raw_h * err_t;
    let dt = uis.anim_conn_details.clamp(0.0, 1.0);
    let details_full_h = 1.0 + 8.0 * 4.0 + 18.0 * 3.0 + gap;
    let details_h = details_full_h * dt;
    let boot_h = 58.0;
    let card_h = pad + 36.0 + gap + 40.0 + gap + err_h + details_h + boot_h + pad;

    jidu_section_card(ui, uis, 0, 0, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        let verify_lbl = if st.verifying {
            "Checking"
        } else if st.is_verified {
            "Verified"
        } else {
            "Verify"
        };
        let pill_w = widgets::jidu_pill_width(verify_lbl, true).clamp(92.0, 124.0);
        ui.text_sb("Router Connection", cx, cy + 1.0, 14.0, INK_PRIMARY);
        let sub = if st.is_verified {
            format!("{} • {}", st.model_text, st.target_host)
        } else {
            st.target_host.clone()
        };
        ui.ellipsized_w(&sub, cx, cy + 20.0, cw - pill_w - 10.0, 11.0, INK_MUTED, 0, true);
        widgets::jidu_pill_rect_p(
            ui,
            uis,
            Rect::new(cx + cw - pill_w, cy, pill_w, 36.0),
            verify_lbl,
            Some(Icon::Shield),
            FIBER_BLUE,
            true,
            st.verifying,
            st.is_verified && !st.verifying,
            verify_chk,
            true,
            Action::Verify,
        );
        cy += 36.0 + gap;

        let tint = if st.is_verified {
            ROOT_GREEN
        } else if st.is_jailbroken {
            WARM_AMBER
        } else {
            INK_MUTED
        };
        ui.rect(Rect::new(cx, cy, 40.0, 40.0), 11.0, SURFACE2);
        ui.stroke(Rect::new(cx, cy, 40.0, 40.0), 11.0, BORDER_HAIR, 0.8);
        icons::draw(ui, Icon::Router, cx + 10.0, cy + 10.0, 20.0, tint);

        let badge_color = if st.is_verified {
            ROOT_GREEN
        } else if st.verifying || st.is_jailbroken {
            WARM_AMBER
        } else {
            SYSTEM_RED
        };
        let b_active = st.is_verified || st.verifying;
        widgets::jidu_status_badge(
            ui,
            cx + 51.0,
            cy + if st.is_verified { 0.0 } else { 9.0 },
            &ellipsize(&st.status_text, 10.0, cw - 116.0),
            badge_color,
            b_active,
            time,
        );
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
            ui.ellipsized_w(&line, cx + 51.0, cy + 25.0, cw - 96.0, 11.0, INK_MUTED, 0, true);
        }
        let det_rot = -std::f32::consts::FRAC_PI_2 * (1.0 - dt);
        widgets::jidu_icon_button_rot(
            ui,
            uis,
            cx + cw - 36.0,
            cy + 2.0,
            Icon::ChevronDown,
            INK_MUTED,
            det_rot,
            false,
            true,
            Action::ToggleConnDetails,
        );
        cy += 40.0 + gap;

        if let Some(err) = &st.verify_error {
            if err_t > 0.01 && !st.is_verified {
                ui.with_clip(Rect::new(cx, cy, cw, err_h), |ui| {
                    ui.with_alpha(err_t, |ui| {
                        error_banner(ui, uis, Rect::new(cx, cy, cw, 46.0), err, "Retry", Action::Verify);
                    });
                });
                cy += err_h;
            }
        }

        if dt > 0.01 {
            ui.with_clip(Rect::new(cx, cy, cw, details_h), |ui| {
                ui.with_alpha(dt, |ui| {
                    ui.rect(Rect::new(cx, cy, cw, 0.7), 0.0, BORDER_HAIR);
                    let mut dy = cy + 9.0;
                    kv_row(ui, cx, dy, cw, "Target Gateway", &st.target_host, INK_PRIMARY);
                    dy += 24.0;
                    kv_row(ui, cx, dy, cw, "Router Model", &st.model_text, INK_PRIMARY);
                    dy += 24.0;
                    kv_row(
                        ui,
                        cx,
                        dy,
                        cw,
                        "Root Account",
                        if st.is_verified { "uid=0 (root)" } else { "Unverified" },
                        if st.is_verified { ROOT_GREEN } else { INK_DIM },
                    );
                });
            });
            cy += details_h;
        }

        let row = Rect::new(cx, cy, cw, boot_h);
        widgets::interactive_row_card(
            ui,
            uis,
            row,
            false,
            FIBER_BLUE,
            SURFACE2,
            if st.is_verified { Action::ToggleBootSsh } else { Action::None },
            None,
            |ui, _ir| {
                ui.rect(Rect::new(row.x + 12.0, row.y + 15.0, 28.0, 28.0), 8.0, if st.boot_ssh { ROOT_GREEN } else { SURFACE3 });
                icons::draw(ui, Icon::Power, row.x + 18.0, row.y + 21.0, 16.0, WHITE);
                ui.ellipsized_w("SSH on Boot", row.x + 50.0, row.y + 11.0, row.w - 118.0, 13.0, INK_PRIMARY, 1, false);
                ui.ellipsized("Auto-start dropbear daemon", row.x + 50.0, row.y + 30.0, row.w - 118.0, 11.0, INK_MUTED);
                widgets::jidu_switch(ui, row.right() - 12.0 - 46.0, row.y + (row.h - 27.0) * 0.5, uis.boot_sw_t, st.is_verified);
            },
        );
    })
}

fn telemetry_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let pad = if st.compact_dashboard { 11.0 } else { 14.0 };
    let gap = if st.compact_dashboard { 8.0 } else { 12.0 };
    let cw = w - pad * 2.0;
    let is_shimmer = st.verifying && st.telemetry_pulse == 0;
    let tile1_h = 114.0;
    let tile2_h = 126.0;
    let st_t = uis.anim_sys_tele.clamp(0.0, 1.0);
    let nt_t = uis.anim_net_tele.clamp(0.0, 1.0);
    let sys_exp_h = (34.0 + gap) * st_t;
    let net_exp_h = (52.0 + gap) * nt_t;
    let body_h = if is_shimmer {
        20.0 + gap + 68.0
    } else {
        tile1_h + gap + sys_exp_h + tile2_h + net_exp_h
    };
    let card_h = pad + 36.0 + gap + 40.0 + gap + body_h + pad;

    jidu_section_card(ui, uis, 0, 1, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("System Telemetry", cx, cy + 1.0, 14.0, INK_PRIMARY);
        let sub = if let Some(s) = st.ul_hist.last() {
            format!("Updated {}", s.time_label)
        } else if st.is_verified {
            "Sampling…".to_string()
        } else {
            "Connect SSH to stream".to_string()
        };
        ui.ellipsized(&sub, cx, cy + 20.0, cw - 86.0, 11.0, INK_MUTED);
        widgets::jidu_icon_button(
            ui,
            uis,
            cx + cw - 78.0,
            cy,
            if st.telemetry_paused { Icon::Play } else { Icon::Pause },
            if st.telemetry_paused { WARM_AMBER } else { INK_MUTED },
            false,
            false,
            true,
            Action::ToggleTelemetryPause,
        );
        widgets::jidu_icon_button(
            ui,
            uis,
            cx + cw - 36.0,
            cy,
            Icon::Refresh,
            FIBER_BLUE,
            st.refreshing_cpu_ram || st.refreshing_net,
            false,
            st.is_verified,
            Action::SampleNow,
        );
        cy += 36.0 + gap;

        segmented(
            ui,
            Rect::new(cx, cy, cw, 40.0),
            &["30s Live", "2m Window", "10m History"],
            st.telemetry_range_idx,
            uis.seg_range_pos,
            Action::SetRange,
        );
        cy += 40.0 + gap;

        if is_shimmer {
            shimmer(ui, Rect::new(cx, cy, cw * 0.5, 20.0), time);
            shimmer(ui, Rect::new(cx, cy + 20.0 + gap, cw, 68.0), time + 0.15);
            return;
        }

        let live = st.is_verified && !st.telemetry_paused;
        let mut cpu_buf = [0.0f32; 18];
        let mut ram_buf = [0.0f32; 18];
        let mut dl_buf = [0.0f32; 18];
        let mut ul_buf = [0.0f32; 18];
        let fill_buf = |src: &[crate::models::TelemetrySample], dst: &mut [f32; 18]| -> usize {
            let n = src.len().min(18);
            let skip = src.len().saturating_sub(n);
            for (i, s) in src[skip..].iter().enumerate() {
                dst[i] = s.value;
            }
            n
        };
        let cpu_n = fill_buf(st.visible_samples(&st.cpu_hist), &mut cpu_buf);
        let ram_n = fill_buf(st.visible_samples(&st.ram_hist), &mut ram_buf);
        let dl_samples = st.visible_samples(&st.dl_hist);
        let ul_samples = st.visible_samples(&st.ul_hist);
        let dl_n = fill_buf(dl_samples, &mut dl_buf);
        let ul_n = fill_buf(ul_samples, &mut ul_buf);
        let cpu_vals = &cpu_buf[..cpu_n];
        let ram_vals = &ram_buf[..ram_n];
        let dl_vals = &dl_buf[..dl_n];
        let ul_vals = &ul_buf[..ul_n];

        let tw = (cw - 10.0) * 0.5;
        let cpu_r = Rect::new(cx, cy, tw, tile1_h);
        widgets::interactive_row_card(ui, uis, cpu_r, false, SIGNAL_CYAN, SURFACE2, Action::ToggleTelemetrySys, None, |ui, ir| {
            icons::draw(ui, Icon::Cpu, ir.x, ir.y + 1.0, 14.0, SIGNAL_CYAN);
            ui.text("CPU", ir.x + 19.0, ir.y, 11.0, INK_MUTED);
            if st.refreshing_cpu_ram {
                icons::draw_pulse_dot(ui, ir.right() - 6.0, ir.y + 7.0, SIGNAL_CYAN, true, time);
            }
            let cpu_s = if st.telemetry_pulse > 0 {
                format!("{:.1}%", uis.anim_cpu)
            } else {
                st.cpu_text.clone()
            };
            ui.ellipsized_w(&cpu_s, ir.x, ir.y + 20.0, ir.w, 19.0, INK_PRIMARY, 2, false);
            let ch = Rect::new(ir.x, ir.bottom() - 42.0, ir.w, 42.0);
            widgets::live_area_chart(ui, ch, &cpu_vals, SIGNAL_CYAN, live, Some(1.0), time);
        });

        let ram_r = Rect::new(cx + tw + 10.0, cy, tw, tile1_h);
        widgets::interactive_row_card(ui, uis, ram_r, false, FIBER_BLUE, SURFACE2, Action::ToggleTelemetrySys, None, |ui, ir| {
            icons::draw(ui, Icon::Gauge, ir.x, ir.y + 1.0, 14.0, FIBER_BLUE);
            ui.text("Memory", ir.x + 19.0, ir.y, 11.0, INK_MUTED);
            let ram_s = if st.telemetry_pulse > 0 {
                format!("{} ({}%)", st.ram_used_label, uis.anim_ram_pct.round() as i32)
            } else {
                st.ram_text.clone()
            };
            ui.ellipsized_w(&ram_s, ir.x, ir.y + 22.0, ir.w, 14.0, INK_PRIMARY, 2, false);
            let ch = Rect::new(ir.x, ir.bottom() - 42.0, ir.w, 42.0);
            widgets::live_area_chart(ui, ch, &ram_vals, FIBER_BLUE, live, Some(1.0), time);
        });
        cy += tile1_h + gap;

        if st_t > 0.01 {
            ui.with_clip(Rect::new(cx, cy, cw, sys_exp_h), |ui| {
                ui.with_alpha(st_t, |ui| {
                    let sr = Rect::new(cx, cy, cw, 34.0);
                    ui.rect(sr, 10.0, SURFACE2);
                    ui.text(&format!("RAM Total: {}", st.ram_total_label), sr.x + 12.0, sr.y + 9.5, 11.0, INK_MUTED);
                    ui.text_r(&format!("Load Avg: {}", st.load_text), sr.right() - 12.0, sr.y + 9.5, 11.0, INK_PRIMARY);
                });
            });
            cy += sys_exp_h;
        }

        let dl_r = Rect::new(cx, cy, tw, tile2_h);
        widgets::interactive_row_card(ui, uis, dl_r, false, ROOT_GREEN, SURFACE2, Action::ToggleTelemetryNet, None, |ui, ir| {
            ui.text("Download", ir.x, ir.y, 11.0, ROOT_GREEN);
            if let Some(s) = dl_samples.first() {
                ui.text_r(&s.time_label, ir.right(), ir.y + 1.0, 9.0, INK_DIM);
            }
            let dl_s = if st.telemetry_pulse > 0 {
                format!("{}/s", fmt_bytes((uis.anim_dl_kb.max(0.0) * 1024.0) as u64))
            } else {
                st.dl_text.clone()
            };
            ui.ellipsized_w(&dl_s, ir.x, ir.y + 18.0, ir.w, 15.0, INK_PRIMARY, 2, false);
            let ch = Rect::new(ir.x, ir.y + 42.0, ir.w, 38.0);
            widgets::live_area_chart(ui, ch, &dl_vals, ROOT_GREEN, live, Some(1.0), time);
            ui.ellipsized(&format!("Uptime {}", st.uptime_text), ir.x, ir.bottom() - 13.0, ir.w, 10.0, INK_MUTED);
        });

        let ul_r = Rect::new(cx + tw + 10.0, cy, tw, tile2_h);
        widgets::interactive_row_card(ui, uis, ul_r, false, WARM_AMBER, SURFACE2, Action::ToggleTelemetryNet, None, |ui, ir| {
            ui.text("Upload", ir.x, ir.y, 11.0, WARM_AMBER);
            if let Some(s) = ul_samples.last() {
                ui.text_r(&s.time_label, ir.right(), ir.y + 1.0, 9.0, INK_DIM);
            }
            let ul_s = if st.telemetry_pulse > 0 {
                format!("{}/s", fmt_bytes((uis.anim_ul_kb.max(0.0) * 1024.0) as u64))
            } else {
                st.ul_text.clone()
            };
            ui.ellipsized_w(&ul_s, ir.x, ir.y + 18.0, ir.w, 15.0, INK_PRIMARY, 2, false);
            let ch = Rect::new(ir.x, ir.y + 42.0, ir.w, 38.0);
            widgets::live_area_chart(ui, ch, &ul_vals, WARM_AMBER, live, Some(1.0), time);
            ui.ellipsized(&format!("Samples: {}", dl_vals.len()), ir.x, ir.bottom() - 13.0, ir.w, 10.0, INK_MUTED);
        });
        cy += tile2_h;

        if nt_t > 0.01 {
            ui.with_clip(Rect::new(cx, cy, cw, net_exp_h), |ui| {
                ui.with_alpha(nt_t, |ui| {
                    let ny = cy + gap;
                    let sr = Rect::new(cx, ny, cw, 52.0);
                    ui.rect(sr, 10.0, SURFACE2);
                    let range_txt = ["Last 30s", "Last 2m", "Last 10m"][st.telemetry_range_idx.min(2)];
                    ui.text(&format!("Range: {range_txt}"), sr.x + 12.0, sr.y + 19.0, 11.0, INK_MUTED);
                    let pw = widgets::jidu_pill_width("Sample Now", false);
                    widgets::jidu_pill_rect(
                        ui,
                        uis,
                        Rect::new(sr.right() - pw - 10.0, sr.y + 8.0, pw, 36.0),
                        "Sample Now",
                        None,
                        FIBER_BLUE,
                        false,
                        false,
                        false,
                        st.is_verified,
                        Action::SampleNow,
                    );
                });
            });
        }
    })
}

fn storage_card(ui: &mut Ui, st: &AppState, uis: &UiState, x: f32, y: f32, w: f32, time: f32) -> f32 {
    let pad = if st.compact_dashboard { 11.0 } else { 14.0 };
    let gap = if st.compact_dashboard { 8.0 } else { 12.0 };
    let cw = w - pad * 2.0;
    let warn = st.disk_pct >= 85;
    let dd_t = uis.anim_disk_details.clamp(0.0, 1.0);
    let det_lines = if !st.disk_details.is_empty() {
        wrap_text(&st.disk_details, 10.0, cw - 20.0).len()
    } else {
        0
    };
    let det_h = if !st.disk_details.is_empty() && dd_t > 0.01 {
        ((det_lines as f32 * 14.5 + 20.0) + gap) * dd_t
    } else {
        0.0
    };
    let card_h = pad + 36.0 + gap + 8.0 + gap + 18.0 + det_h + pad;

    jidu_section_card(ui, uis, 0, 2, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Flash Storage", cx, cy + 1.0, 14.0, INK_PRIMARY);
        let sub = if st.disk_avail_text != "—" {
            format!("{} • {}", st.disk_text, st.disk_avail_text)
        } else {
            "Root filesystem".to_string()
        };
        ui.ellipsized(&sub, cx, cy + 20.0, cw - 68.0, 11.0, INK_MUTED);
        let pct = uis.anim_disk_pct.round() as i32;
        if warn {
            let warn_a = 0.45 + 0.55 * ((time * std::f32::consts::PI / 0.9).sin() * 0.5 + 0.5);
            icons::draw(ui, Icon::Warning, cx + cw - 54.0, cy + 8.0, 18.0, with_alpha(SYSTEM_RED, warn_a));
        }
        ui.text_r(&format!("{pct}%"), cx + cw, cy + 9.0, 13.0, if warn { SYSTEM_RED } else { INK_PRIMARY });
        cy += 36.0 + gap;

        let bar_col = if warn {
            SYSTEM_RED
        } else if st.disk_pct > 65 {
            WARM_AMBER
        } else {
            FIBER_BLUE
        };
        widgets::progress(ui, Rect::new(cx, cy, cw, 8.0), (uis.anim_disk_pct / 100.0).clamp(0.0, 1.0), bar_col);
        cy += 8.0 + gap;

        let tap = Rect::new(cx, cy - 12.0, cw, 44.0);
        ui.text(
            if warn { "Low flash storage remaining" } else { "Tap for partition breakdown" },
            cx,
            cy,
            11.0,
            if warn { SYSTEM_RED } else { INK_MUTED },
        );
        ui.text_r_sb(if uis.show_disk_details { "Hide" } else { "Details" }, cx + cw, cy, 11.0, FIBER_BLUE);
        ui.hit(Action::ToggleDiskDetails, tap);
        cy += 18.0 + gap;

        if dd_t > 0.01 && !st.disk_details.is_empty() {
            let lines = wrap_text(&st.disk_details, 10.0, cw - 20.0);
            let bh = lines.len() as f32 * 14.5 + 20.0;
            ui.with_clip(Rect::new(cx, cy, cw, bh * dd_t), |ui| {
                ui.with_alpha(dd_t, |ui| {
                    let br = Rect::new(cx, cy, cw, bh);
                    ui.rect(br, 10.0, CONSOLE);
                    ui.stroke(br, 10.0, BORDER_HAIR, 0.8);
                    let mut ly = br.y + 10.0;
                    for l in &lines {
                        ui.text(l, br.x + 10.0, ly, 10.0, INK_MUTED);
                        ly += 14.5;
                    }
                });
            });
        }
    })
}

fn jailbreak_card(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let time = ctx.time;
    let pad = if st.compact_dashboard { 11.0 } else { 14.0 };
    let gap = if st.compact_dashboard { 8.0 } else { 12.0 };
    let cw = w - pad * 2.0;
    let show_ssh = st.is_jailbroken || st.is_verified;
    let show_prog = st.busy && st.exploit_progress > 0.0;
    let prog_t = ctx.anim(uis, "exp_prog", show_prog).clamp(0.0, 1.0);
    let ssh_t = ctx.anim(uis, "ssh_row", show_ssh).clamp(0.0, 1.0);
    let copied = time < uis.copy_ack_until;
    let ssh_chk = ctx.check_progress(uis, "ssh_copy", copied);
    let con_h = uis.exploit_log_h;
    let uc_t = uis.anim_unlock_card.clamp(0.0, 1.0);
    let body_full_h = {
        let prog_h = (6.0 + gap) * prog_t;
        let ssh_h = (gap + 48.0) * ssh_t;
        gap + 66.0 + gap + 44.0 + gap + prog_h + 28.0 + con_h + ssh_h
    };
    let body_h = body_full_h * uc_t;
    let card_h = pad + 26.0 + body_h + pad;

    jidu_section_card(ui, uis, 0, 3, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Jailbreak Exploit", cx, cy + 2.0, 14.0, INK_PRIMARY);
        if st.busy {
            let pct = format!("{}%", (st.exploit_progress * 100.0).round() as i32);
            let bw = text_width(&pct, 10.0) + 34.0;
            widgets::jidu_status_badge(ui, cx + cw - 28.0 - bw, cy + 1.0, &pct, FIBER_BLUE, true, time);
        }
        icons::draw_rot(
            ui,
            Icon::ChevronDown,
            cx + cw - 20.0,
            cy + 2.0,
            20.0,
            INK_MUTED,
            -std::f32::consts::FRAC_PI_2 * (1.0 - uc_t),
        );
        ui.hit(Action::ToggleUnlockCard, Rect::new(cx, cy - 10.0, cw, 44.0));
        if uc_t <= 0.01 {
            return;
        }
        cy += 26.0;
        ui.with_clip(Rect::new(cx, cy, cw, body_h), |ui| {
            ui.with_alpha(uc_t, |ui| {
                cy += gap;

        let fgap = 10.0;
        let fw1 = (cw - fgap) * 1.15 / 2.0;
        let fw2 = (cw - fgap) - fw1;
        let shake = shake_offset(time, uis.jailbreak_shake_t);
        let shaking = shake.abs() > 0.1;
        ui.text("Router URL", cx + shake, cy, 12.0, INK_MUTED);
        ui.text("Admin Pass", cx + fw1 + fgap + shake, cy, 12.0, INK_MUTED);
        widgets::jidu_field_ex(
            ui,
            uis,
            Rect::new(cx + shake, cy + 22.0, fw1, 44.0),
            &st.url_input,
            "https://192.168.31.1",
            FieldId::Url,
            false,
            false,
            shaking,
            false,
        );
        widgets::jidu_field_ex(
            ui,
            uis,
            Rect::new(cx + fw1 + fgap + shake, cy + 22.0, fw2, 44.0),
            &st.pass_input,
            "Password",
            FieldId::AdminPass,
            true,
            false,
            shaking,
            false,
        );
        cy += 66.0 + gap;

        widgets::jidu_primary_button(
            ui,
            uis,
            Rect::new(cx, cy, cw, 44.0),
            if st.busy { "Running Exploit…" } else { "Start Jailbreak" },
            Some(Icon::Overview),
            SYSTEM_RED,
            st.busy,
            !st.busy,
            Action::StartExploit,
        );
        cy += 44.0 + gap;

        if prog_t > 0.01 {
            let ph = (6.0 + gap) * prog_t;
            ui.with_clip(Rect::new(cx, cy, cw, ph), |ui| {
                ui.with_alpha(prog_t, |ui| {
                    widgets::progress(ui, Rect::new(cx, cy, cw, 6.0), uis.anim_exploit_prog.clamp(0.0, 1.0), SYSTEM_RED);
                });
            });
            cy += ph;
        }

        let con_r = Rect::new(cx, cy, cw, 28.0 + con_h);
        ui.rect(con_r, 14.0, CONSOLE);
        ui.stroke(con_r, 14.0, BORDER_HAIR, 0.8);
        ui.rect(Rect::new(cx, cy, cw, 28.0), 14.0, SURFACE2);
        ui.rect(Rect::new(cx, cy + 14.0, cw, 14.0), 0.0, SURFACE2);
        ui.text("Exploit Console", cx + 10.0, cy + 7.0, 11.0, INK_MUTED);
        ui.text_r(&format!("{} lines • Tap to resize", st.logs.len()), cx + cw - 10.0, cy + 7.0, 10.0, INK_DIM);
        ui.hit(Action::ResizeConsole, Rect::new(cx, cy, cw, 28.0));
        cy += 28.0;
        let lh = 15.0;
        let box_r = Rect::new(cx + 10.0, cy, cw - 20.0, con_h);
        let total_log_h = st.logs.len() as f32 * lh + 16.0;
        let max_log_scroll = (total_log_h - con_h).max(0.0);
        ctx.exploit_log_max = max_log_scroll;
        ctx.rects.insert("exploit_console", box_r);
        let log_off = uis.exploit_log_scroll.clamp(0.0, max_log_scroll);
        ui.with_clip(box_r, |ui| {
            let mut ly = cy + 8.0 - log_off;
            for line in &st.logs {
                if ly + lh >= box_r.y - 2.0 && ly <= box_r.bottom() + 2.0 {
                    let shown = ellipsize_styled(line, 11.0, box_r.w, true);
                    let col = if line.contains("[!!]") || line.contains("[err]") {
                        0xFFFCA5A5
                    } else if line.contains("warn") {
                        WARM_AMBER
                    } else {
                        0xFF86EFAC
                    };
                    ui.text_mono(&shown, box_r.x, ly, 11.0, col);
                }
                ly += lh;
            }
        });
        cy += con_h;

        if ssh_t > 0.01 {
            let sh = (gap + 48.0) * ssh_t;
            ui.with_clip(Rect::new(cx, cy, cw, sh), |ui| {
                ui.with_alpha(ssh_t, |ui| {
                    let ry = cy + gap;
                    let row = Rect::new(cx, ry, cw, 48.0);
                    ui.rect(row, 12.0, SURFACE2);
                    ui.stroke(row, 12.0, BORDER_HAIR, 0.8);
                    ui.ellipsized_w(&format!("ssh root@{}", st.target_host), row.x + 12.0, row.y + 16.0, row.w - 60.0, 12.0, SIGNAL_CYAN, 0, true);
                    widgets::jidu_icon_button_p(
                        ui,
                        uis,
                        row.right() - 42.0,
                        row.y + 6.0,
                        Icon::Copy,
                        INK_PRIMARY,
                        false,
                        copied,
                        ssh_chk,
                        true,
                        Action::CopySshCommand,
                    );
                });
            });
        }
            });
        });
    })
}
