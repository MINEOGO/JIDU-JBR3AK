use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{shake_offset, FrameCtx, ScrollId, UiState};
use super::super::widgets;
use super::shimmer;
use crate::app::AppState;

pub const QUICK: [&str; 7] = [
    "uname -a",
    "uptime",
    "free -m",
    "df -h",
    "ps",
    "ls /etc",
    "logread | tail -n 30",
];

const KNOWN_CMDS: [&str; 16] = [
    "uname -a",
    "uptime",
    "free -m",
    "df -h",
    "ps",
    "ls -la /etc/config",
    "logread | tail -n 40",
    "dmesg | tail -n 40",
    "uci show wireless",
    "uci show network",
    "iptables -S FORWARD",
    "iptables -t nat -S PREROUTING",
    "cat /tmp/dhcp.leases",
    "cat /proc/net/dev",
    "/etc/init.d/idu-ssh status",
    "/etc/init.d/dnsmasq restart",
];

const THEME_NAMES: [&str; 3] = ["Mint", "Blue", "Amber"];
pub const THEME_TEXT: [u32; 3] = [0xFFA7F3D0, 0xFFBAE6FD, 0xFFFDE68A];

pub fn matching_suggestions(query: &str) -> Vec<&'static str> {
    let q = query.trim();
    if q.is_empty() {
        return Vec::new();
    }
    let ql = q.to_lowercase();
    KNOWN_CMDS
        .iter()
        .copied()
        .filter(|c| c.to_lowercase().contains(&ql))
        .take(5)
        .collect()
}

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let hpad = uis.anim_term_hpad;
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    ui.with_clip(vp, |ui| {
        let x = hpad;
        let w = (ui.vw - hpad * 2.0).max(200.0);
        let mut top_y = vp.y + 4.0;

        let ts_t = uis.anim_term_search.clamp(0.0, 1.0);
        if ts_t > 0.01 {
            let h = 52.0 * ts_t;
            ui.with_clip(Rect::new(x, top_y, w, h), |ui| {
                ui.with_alpha(ts_t, |ui| {
                    widgets::jidu_field(
                        ui,
                        uis,
                        Rect::new(x, top_y, w, 44.0),
                        &st.term_search_query,
                        "Search terminal output…",
                        FieldId::TermSearch,
                        false,
                        true,
                    );
                });
            });
            top_y += h;
        }

        let sty_t = uis.anim_term_style.clamp(0.0, 1.0);
        if sty_t > 0.01 {
            let h = 60.0 * sty_t;
            ui.with_clip(Rect::new(x, top_y, w, h), |ui| {
                ui.with_alpha(sty_t, |ui| {
                    let sr = Rect::new(x, top_y, w, 52.0);
                    ui.rect(sr, 12.0, SURFACE1);
                    ui.stroke(sr, 12.0, BORDER_HAIR, 0.8);
                    let mut bx = sr.x + 12.0;
                    let by = sr.y + 8.0;
                    let sp = format!("{}sp", st.term_font_size_sp);
                    ui.text(&sp, bx, by + 10.0, 11.0, INK_MUTED);
                    bx += text_width(&sp, 11.0) + 8.0;
                    bx += widgets::jidu_pill_button(ui, uis, bx, by, "A-", None, INK_PRIMARY, false, false, false, true, Action::TermFont(-1)) + 6.0;
                    widgets::jidu_pill_button(ui, uis, bx, by, "A+", None, INK_PRIMARY, false, false, false, true, Action::TermFont(1));
                    let mut tx = sr.right() - 12.0;
                    for i in (0..3).rev() {
                        let pw = widgets::jidu_pill_width(THEME_NAMES[i], false);
                        tx -= pw;
                        widgets::jidu_pill_rect(
                            ui,
                            uis,
                            Rect::new(tx, by, pw, 36.0),
                            THEME_NAMES[i],
                            None,
                            THEME_TEXT[i],
                            st.term_theme_idx == i,
                            false,
                            false,
                            true,
                            Action::TermTheme(i),
                        );
                        tx -= 6.0;
                    }
                });
            });
            top_y += h;
        }

        let th_t = uis.anim_term_hist.clamp(0.0, 1.0);
        if th_t > 0.01 && !st.term_history.is_empty() {
            let h = 74.0 * th_t;
            ui.with_clip(Rect::new(x, top_y, w, h), |ui| {
                ui.with_alpha(th_t, |ui| {
                    let hr = Rect::new(x, top_y, w, 66.0);
                    ui.rect(hr, 12.0, SURFACE1);
                    ui.stroke(hr, 12.0, BORDER_HAIR, 0.8);
                    ui.text_sb("Recent Commands", hr.x + 10.0, hr.y + 7.0, 11.0, INK_MUTED);
                    let hist_clip = Rect::new(hr.x + 8.0, hr.y + 23.0, hr.w - 16.0, 38.0);
                    let mut total_hw = 0.0f32;
                    for cmd in &st.term_history {
                        total_hw += widgets::jidu_pill_width(cmd, false).min(180.0) + 6.0;
                    }
                    ctx.record_horiz("term_hist", hist_clip, total_hw);
                    let hoff = uis.horiz_off("term_hist");
                    ui.with_clip(hist_clip, |ui| {
                        let mut hx = hist_clip.x - hoff;
                        for (i, cmd) in st.term_history.iter().enumerate() {
                            let pw = widgets::jidu_pill_width(cmd, false).min(180.0);
                            if hx + pw >= hist_clip.x - 4.0 && hx <= hist_clip.right() + 4.0 {
                                widgets::jidu_pill_rect(
                                    ui,
                                    uis,
                                    Rect::new(hx, hist_clip.y, pw, 36.0),
                                    cmd,
                                    None,
                                    FIBER_BLUE,
                                    false,
                                    false,
                                    false,
                                    true,
                                    Action::TermHistory(i),
                                );
                            }
                            hx += pw + 6.0;
                        }
                    });
                });
            });
            top_y += h;
        }

        let sugs = matching_suggestions(&st.term_cmd);
        let sug_t = ctx.anim(uis, "term_sug", !sugs.is_empty()).clamp(0.0, 1.0);
        let input_h = 44.0;
        let quick_h = 36.0;
        let sug_h = 44.0 * sug_t;
        let bottom_block = input_h + 8.0 + quick_h + sug_h + 6.0;
        let console_h = (vp.bottom() - top_y - bottom_block - 8.0).max(120.0);
        let con = Rect::new(x, top_y, w, console_h);
        draw_console(ui, st, uis, ctx, con);

        let mut by = con.bottom() + 8.0;
        if sug_t > 0.01 {
            let show_owned: Vec<String> = if sugs.is_empty() {
                uis.prev_term_sugs.clone()
            } else {
                sugs.iter().map(|s| (*s).to_string()).collect()
            };
            if !show_owned.is_empty() {
                let sug_clip = Rect::new(x, by, w, 36.0 * sug_t);
                let mut total_sw = 0.0f32;
                for s in &show_owned {
                    total_sw += widgets::jidu_pill_width(s, false) + 6.0;
                }
                ctx.record_horiz("term_sugs", Rect::new(x, by, w, 36.0), total_sw);
                let soff = uis.horiz_off("term_sugs");
                ui.with_clip(sug_clip, |ui| {
                    ui.with_alpha(sug_t, |ui| {
                        let mut sx = x - soff;
                        for s in &show_owned {
                            let pw = widgets::jidu_pill_width(s, false);
                            if sx + pw >= x - 4.0 && sx <= x + w + 4.0 {
                                widgets::jidu_pill_rect(
                                    ui,
                                    uis,
                                    Rect::new(sx, by, pw, 36.0),
                                    s,
                                    None,
                                    SIGNAL_CYAN,
                                    true,
                                    false,
                                    false,
                                    true,
                                    Action::TermPickSuggestion(s.clone()),
                                );
                            }
                            sx += pw + 6.0;
                        }
                    });
                });
            }
            by += sug_h;
        }

        let quick_clip = Rect::new(x, by, w, 36.0);
        let mut total_qw = 0.0f32;
        for c in QUICK {
            total_qw += widgets::jidu_pill_width(c, false) + 6.0;
        }
        ctx.record_horiz("term_quick", quick_clip, total_qw);
        let qoff = uis.horiz_off("term_quick");
        ui.with_clip(quick_clip, |ui| {
            let mut qx = x - qoff;
            for (i, c) in QUICK.iter().enumerate() {
                let pw = widgets::jidu_pill_width(c, false);
                if qx + pw >= x - 4.0 && qx <= x + w + 4.0 {
                    widgets::jidu_pill_rect(
                        ui,
                        uis,
                        Rect::new(qx, by, pw, 36.0),
                        c,
                        None,
                        SIGNAL_CYAN,
                        false,
                        false,
                        false,
                        !st.term_running,
                        Action::TermQuick(i),
                    );
                }
                qx += pw + 6.0;
            }
        });
        by += quick_h + 8.0;

        let shake = shake_offset(ctx.time, uis.term_shake_t);
        let run_w = 100.0;
        widgets::jidu_field_ex(
            ui,
            uis,
            Rect::new(x + shake, by, w - run_w - 8.0, 44.0),
            &st.term_cmd,
            "Enter SSH command…",
            FieldId::TermCmd,
            false,
            false,
            shake.abs() > 0.1,
            true,
        );
        widgets::jidu_primary_button(
            ui,
            uis,
            Rect::new(x + w - run_w + shake, by, run_w, 44.0),
            if st.term_running { "…" } else { "Run" },
            Some(Icon::Play),
            FIBER_BLUE,
            st.term_running,
            !st.term_running,
            Action::TermRun,
        );
    });
}

fn draw_console(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, con: Rect) {
    let theme = st.term_theme_idx.min(2);
    let accent_text = THEME_TEXT[theme];
    let fs = st.term_font_size_sp.clamp(10, 16) as f32;
    let rad = uis.anim_term_rad;
    ui.rect(con, rad, CONSOLE);
    ui.stroke(con, rad, BORDER_HAIR, 0.9);

    let header_h = 46.0;
    let header = Rect::new(con.x, con.y, con.w, header_h);
    ui.rect(header, rad, SURFACE2);
    ui.rect(Rect::new(header.x, header.y + header.h - 14.0, header.w, 14.0), 0.0, SURFACE2);

    let running = st.term_running;
    let btn_count = if running { 8 } else { 7 };
    let btns_w = btn_count as f32 * 36.0 + (btn_count - 1) as f32 * 4.0;
    let dot_col = if running {
        FIBER_BLUE
    } else if st.is_verified {
        ROOT_GREEN
    } else {
        WARM_AMBER
    };
    icons::draw_pulse_dot(ui, header.x + 15.0, header.y + header_h * 0.5, dot_col, st.is_verified || running, ctx.time);
    let status_str = if running {
        "running…".to_string()
    } else if st.term_exec_duration_ms > 0 {
        format!("{} • {}ms", st.target_host, st.term_exec_duration_ms)
    } else {
        format!("root@{}", st.target_host)
    };
    let status_max = (header.w - 32.0 - btns_w - 14.0).max(40.0);
    ui.ellipsized(&status_str, header.x + 28.0, header.y + 16.0, status_max, 11.0, INK_MUTED);

    let mut bx = header.right() - 8.0 - btns_w;
    let by = header.y + 5.0;
    let copied = ctx.time < uis.term_copy_ack_until;
    if running {
        widgets::jidu_icon_button(ui, uis, bx, by, Icon::Stop, SYSTEM_RED, false, false, true, Action::TermStop);
        bx += 40.0;
    }
    widgets::jidu_icon_button(ui, uis, bx, by, Icon::Search, if uis.term_show_search { FIBER_BLUE } else { INK_MUTED }, false, false, true, Action::TermToggleSearch);
    bx += 40.0;
    widgets::jidu_icon_button(ui, uis, bx, by, Icon::History, if uis.term_show_history { FIBER_BLUE } else { INK_MUTED }, false, false, true, Action::TermToggleHistory);
    bx += 40.0;
    widgets::jidu_icon_button(ui, uis, bx, by, Icon::Controls, if uis.term_show_style { FIBER_BLUE } else { INK_MUTED }, false, false, true, Action::TermToggleStyle);
    bx += 40.0;
    widgets::jidu_icon_button(ui, uis, bx, by, if st.term_expanded { Icon::Shrink } else { Icon::Expand }, INK_MUTED, false, false, true, Action::TermToggleFullscreen);
    bx += 40.0;
    let copy_chk = ctx.check_progress(uis, "term_copy", copied);
    widgets::jidu_icon_button_p(ui, uis, bx, by, Icon::Copy, INK_MUTED, false, copied, copy_chk, true, Action::TermCopy);
    bx += 40.0;
    widgets::jidu_icon_button(ui, uis, bx, by, Icon::Save, INK_MUTED, false, false, true, Action::TermSave);
    bx += 40.0;
    widgets::jidu_icon_button(ui, uis, bx, by, Icon::ClearAll, INK_MUTED, false, false, true, Action::TermClear);

    let run_t = ctx.anim(uis, "term_run", running).clamp(0.0, 1.0);
    let mut body_top = header.bottom();
    if run_t > 0.01 {
        ui.with_alpha(run_t, |ui| {
            shimmer(ui, Rect::new(con.x, body_top, con.w, 2.5 * run_t), ctx.time * 1.4);
        });
        body_top += 3.0 * run_t;
    }
    let body = Rect::new(con.x, body_top, con.w, (con.bottom() - body_top).max(10.0));
    let box_r = body.inset(12.0, 10.0);
    let lh = fs + 5.0;
    let query = st.term_search_query.trim().to_lowercase();
    let line_count = st.term_out.bytes().filter(|&b| b == b'\n').count() + 1;
    let total = line_count as f32 * lh + 18.0;
    let max_scroll = (total - box_r.h).max(0.0);
    ctx.record_scroll(ScrollId::Terminal, total, box_r.h);
    let scroll_from_bottom = uis.term_scroll.clamp(0.0, max_scroll);
    let offset = (max_scroll - scroll_from_bottom).max(0.0);

    ui.with_clip(box_r, |ui| {
        let mut y = box_r.y - offset;
        for line in st.term_out.split('\n') {
            if y + lh >= box_r.y - 2.0 && y <= box_r.bottom() + 2.0 {
                draw_term_line(ui, line, box_r.x, y, fs, accent_text, box_r.w, &query);
            }
            y += lh;
        }
        let cy = y + 3.0;
        if cy >= box_r.y - 16.0 && cy <= box_r.bottom() + 2.0 {
            let ca = if uis.blink_on { 1.0 } else { 0.08 };
            ui.rect(Rect::new(box_r.x, cy, 7.0, 14.0), 1.0, with_alpha(ROOT_GREEN, ca));
        }
    });
    ctx.rects.insert("term_console", box_r);
    let sbt = uis.anim_term_scroll_btn.clamp(0.0, 1.2);
    if sbt > 0.01 {
        let sbx = con.right() - 48.0;
        let sby = con.bottom() - 48.0;
        ui.with_xform(sbx + 18.0, sby + 18.0, 0.72 + 0.28 * sbt, sbt.clamp(0.0, 1.0), |ui| {
            widgets::jidu_icon_button(
                ui,
                uis,
                sbx,
                sby,
                Icon::KeyboardArrowDown,
                FIBER_BLUE,
                false,
                false,
                true,
                Action::TermScrollBottom,
            );
        });
    }
}

fn draw_term_line(ui: &mut Ui, line: &str, x: f32, y: f32, fs: f32, base: u32, max_w: f32, q: &str) {
    let trim = line.trim_start();
    let low = line.to_lowercase();
    let color = if trim.starts_with("$ ") {
        SIGNAL_CYAN
    } else if trim.starts_with("[err]") || low.contains("error") || low.contains("failed") {
        SYSTEM_RED
    } else if low.contains("warn") {
        WARM_AMBER
    } else if trim == "(ok)" || trim == "ok" {
        ROOT_GREEN
    } else {
        base
    };
    let shown = ellipsize_styled(line, fs, max_w, true);
    if !q.is_empty() {
        let sl = shown.to_lowercase();
        if let Some(pos) = sl.find(q) {
            let before = &shown[..pos];
            let hit = &shown[pos..pos + q.len().min(shown.len() - pos)];
            let after = &shown[pos + hit.len()..];
            let bw = ui.text_mono(before, x, y, fs, color);
            let hw = text_width_styled(hit, fs, true);
            ui.rect(Rect::new(x + bw, y, hw, fs * 1.25), 2.0, WARM_AMBER);
            ui.text_mono(hit, x + bw, y, fs, 0xFF000000);
            ui.text_mono(after, x + bw + hw, y, fs, color);
            return;
        }
    }
    ui.text_mono(&shown, x, y, fs, color);
}
