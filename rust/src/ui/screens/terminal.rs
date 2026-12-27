use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{shake_offset, FrameCtx, ScrollId, UiState};
use super::super::widgets::{self, BtnKind};
use super::PAD;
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

const THEME_NAMES: [&str; 3] = ["Mint", "Blue", "Amber"];
pub const THEME_TEXT: [u32; 3] = [0xFFA7F3D0, 0xFFA9CBFF, 0xFFF5D08A];
pub const THEME_ACCENT: [u32; 3] = [0xFF34D399, 0xFF60A5FA, 0xFFFBBF24];

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    if st.term_expanded {
        let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
        let r = Rect::new(PAD, vp.y + 4.0, ui.vw - PAD * 2.0, vp.h - 8.0);
        draw_console(ui, st, uis, ctx, r, true);
        return;
    }
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let off = uis.scroll_off(ScrollId::Terminal);
    let mut total_h = 0.0f32;
    ui.with_clip(vp, |ui| {
        ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 8.0;

        let search_r = Rect::new(x, y, w, 42.0);
        widgets::field(ui, search_r, &st.term_search_query, "Search terminal output…", uis.is_open(FieldId::TermSearch), FieldId::TermSearch, true, false, uis.blink_on);
        icons::draw(ui, Icon::Search, search_r.x + 10.0, search_r.y + 12.0, 16.0, INK_DIM);
        if !st.term_search_query.is_empty() {
            let cr = Rect::new(search_r.right() - 34.0, search_r.y + 6.0, 30.0, 30.0);
            icons::draw(ui, Icon::Close, cr.x + 8.0, cr.y + 8.0, 14.0, INK_MUTED);
            ui.hit(Action::ClearField(FieldId::TermSearch), cr);
        }
        y += 42.0 + 8.0;

        if uis.term_show_style {
            let sr = Rect::new(x, y, w, 54.0);
            ui.rect(sr, 14.0, SURFACE1);
            ui.stroke(sr, 14.0, BORDER_HAIR, 0.8);
            let mut bx = sr.x + 10.0;
            let by = sr.y + 10.0;
            for (label, delta) in [("A-", -1i32), ("A+", 1i32)] {
                let br = Rect::new(bx, by, 42.0, 34.0);
                widgets::button(ui, br, label, Action::TermFont(delta), BtnKind::Surface, true);
                bx += 46.0;
                if delta < 0 {
                    ui.text_c(&format!("{}sp", st.term_font_size_sp), bx + 22.0, by + 8.0, 12.5, INK_PRIMARY);
                    bx += 50.0;
                }
            }
            let mut tx = sr.right() - 10.0 - 3.0 * 62.0 - 2.0 * 6.0;
            for (i, name) in THEME_NAMES.iter().enumerate() {
                let sel = st.term_theme_idx == i;
                let tr = Rect::new(tx, by, 62.0, 34.0);
                if sel {
                    ui.rect(tr, 17.0, with_alpha(THEME_ACCENT[i], 0.16));
                    ui.stroke(tr, 17.0, with_alpha(THEME_ACCENT[i], 0.6), 0.9);
                } else {
                    ui.rect(tr, 17.0, SURFACE2);
                    ui.stroke(tr, 17.0, BORDER_HAIR, 0.8);
                }
                ui.text_c(name, tr.x + 31.0, tr.y + 9.0, 12.0, if sel { THEME_ACCENT[i] } else { INK_MUTED });
                ui.hit(Action::TermTheme(i), tr);
                tx += 62.0 + 6.0;
            }
            y += 54.0 + 10.0;
        }

        if uis.term_show_history && !st.term_history.is_empty() {
            ui.text("Recent Commands", x, y, 11.5, INK_MUTED);
            y += 20.0;
            let mut px = x;
            let mut rows = 1.0;
            for (i, cmd) in st.term_history.iter().enumerate() {
                let cw = text_width(cmd, 11.5) + 26.0;
                let cw = cw.min(w);
                if px + cw > x + w && px > x {
                    px = x;
                    y += 36.0;
                    rows += 1.0;
                }
                let cr = Rect::new(px, y, cw, 30.0);
                ui.rect(cr, 15.0, SURFACE2);
                ui.stroke(cr, 15.0, BORDER_HAIR, 0.8);
                ui.ellipsized(cmd, cr.x + 13.0, cr.y + 8.0, cw - 26.0, 11.5, INK_PRIMARY);
                ui.hit(Action::TermHistory(i), cr);
                px += cw + 6.0;
            }
            y += 30.0 + 12.0;
            let _ = rows;
        }

        let console_h = 330.0 + (st.term_font_size_sp as f32 - 12.0) * 6.0;
        let con = Rect::new(x, y, w, console_h + 38.0);
        draw_console(ui, st, uis, ctx, con, false);
        y += con.h + 10.0;

        let cmd_field = Rect::new(x, y, w, 46.0);
        let cx = x + shake_offset(ctx.time, uis.term_shake_t);
        let field_r = Rect::new(cx, y, w - 86.0, 46.0);
        widgets::field(ui, field_r, &st.term_cmd, "Enter SSH command…", uis.is_open(FieldId::TermCmd), FieldId::TermCmd, true, false, uis.blink_on);
        let run_r = Rect::new(cx + w - 80.0, y, 80.0, 46.0);
        widgets::button(ui, run_r, if st.term_running { "..." } else { "Run" }, Action::TermRun, BtnKind::Primary, !st.term_running);
        y += 46.0 + 12.0;

        let mut qx = x;
        for (i, cmd) in QUICK.iter().enumerate() {
            let cw = text_width(cmd, 11.5) + 26.0;
            if qx + cw > x + w && qx > x {
                qx = x;
                y += 36.0;
            }
            widgets::pill(ui, qx, y, 30.0, cmd, false, Action::TermQuick(i));
            qx += cw + 6.0;
        }
        y += 30.0 + 10.0;
        let _ = cmd_field;
        total_h = y - vp.y + 8.0;
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Terminal, total_h, vp.h);
}

fn draw_console(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, con: Rect, expanded: bool) {
    let theme = st.term_theme_idx.min(2);
    let text_color = THEME_TEXT[theme];
    let accent = THEME_ACCENT[theme];
    let fs = st.term_font_size_sp.clamp(10, 16) as f32;
    ui.rect(con, 14.0, CONSOLE);
    ui.stroke(con, 14.0, BORDER_HAIR, 0.8);
    let header = Rect::new(con.x, con.y, con.w, 38.0);
    let cw = header.w;
    let title = format!("root@{}", st.target_host);
    let buttons_w = 8.0 * 28.0 + 7.0 * 2.0;
    let title_max = if expanded { cw - buttons_w - 26.0 } else { (cw * 0.36).max(60.0) };
    ui.ellipsized(&title, header.x + 12.0, header.y + 11.0, title_max, 12.0, INK_PRIMARY);
    let mut bx = header.right() - 8.0 - buttons_w;
    let by = header.y + 5.0;
    let running = st.term_running;
    let mut ib = |ui: &mut Ui, icon: Icon, tint: u32, enabled: bool, action: Action| {
        let r = Rect::new(bx, by, 28.0, 28.0);
        ui.rect(r, 8.0, if enabled { SURFACE2 } else { with_alpha(SURFACE2, 0.5) });
        ui.stroke(r, 8.0, BORDER_HAIR, 0.7);
        icons::draw(ui, icon, r.x + 6.0, r.y + 6.0, 16.0, if enabled { tint } else { INK_DIM });
        if enabled {
            ui.hit(action, r);
        }
        bx += 30.0;
    };
    ib(ui, Icon::Stop, SYSTEM_RED, running, Action::TermStop);
    ib(ui, Icon::Search, INK_MUTED, true, Action::Focus(FieldId::TermSearch));
    ib(ui, Icon::History, if uis.term_show_history { SIGNAL_CYAN } else { INK_MUTED }, true, Action::TermToggleHistory);
    ib(ui, Icon::Controls, if uis.term_show_style { SIGNAL_CYAN } else { INK_MUTED }, true, Action::TermToggleStyle);
    ib(ui, Icon::Expand, if expanded { SIGNAL_CYAN } else { INK_MUTED }, true, Action::TermToggleFullscreen);
    ib(ui, Icon::Copy, INK_MUTED, true, Action::TermCopy);
    ib(ui, Icon::Save, INK_MUTED, true, Action::TermSave);
    ib(ui, Icon::Trash, INK_MUTED, true, Action::TermClear);

    let body = Rect::new(con.x, header.bottom(), con.w, (con.h - 38.0).max(10.0));
    if !expanded {
        let status = if running {
            "running…".to_string()
        } else {
            format!("{} • {}ms", st.target_host, st.term_exec_duration_ms)
        };
        ui.text_r(&status, header.right() - 8.0 - buttons_w - 8.0, header.y + 12.0, 10.5, INK_DIM);
    }
    let box_r = Rect::new(body.x + 12.0, body.y + 8.0, body.w - 24.0, body.h - 16.0);
    let lh = (fs * 1.46).max(14.0);
    let query = st.term_search_query.trim().to_lowercase();
    let raw_lines: Vec<&str> = st.term_out.split('\n').collect();
    let lines: Vec<&str> = raw_lines
        .into_iter()
        .filter(|l| query.is_empty() || l.to_lowercase().contains(&query))
        .collect();
    let total = lines.len() as f32 * lh;
    let max_scroll = (total - box_r.h).max(0.0);
    ctx.record_scroll(ScrollId::Terminal, total, box_r.h);
    let scroll_from_bottom = uis.term_scroll.clamp(0.0, max_scroll);
    let offset = (max_scroll - scroll_from_bottom).max(0.0);
    ui.with_clip(box_r, |ui| {
        let mut y = box_r.y - offset;
        for line in &lines {
            if y + lh >= box_r.y - 1.0 && y <= box_r.bottom() + 1.0 {
                draw_term_line(ui, line, box_r.x, y, fs, text_color, accent, box_r.w, !query.is_empty());
            }
            y += lh;
        }
        let last_line = lines.last().copied().unwrap_or("");
        let cursor_y = y;
        if cursor_y >= box_r.y - lh && cursor_y <= box_r.bottom() + 4.0 && uis.blink_on {
            let mut lw = text_width(last_line, fs);
            if lw > box_r.w - 8.0 {
                lw = box_r.w - 8.0;
            }
            ui.rect(Rect::new(box_r.x + lw + 1.5, cursor_y + 1.0, 2.0, lh - 4.0), 1.0, accent);
        }
    });
    ctx.rects.insert("term_console", box_r);
    ctx.rects.insert("term_console_outer", con);
    if max_scroll > 0.0 && scroll_from_bottom > 12.0 {
        let br = Rect::new(con.right() - 46.0, con.bottom() - 46.0, 36.0, 36.0);
        ui.circle(br.x + 18.0, br.y + 18.0, 18.0, SURFACE3);
        ui.circle(br.x + 18.0, br.y + 18.0, 17.4, with_alpha(FIBER_BLUE, 0.25));
        icons::draw(ui, Icon::ChevronDown, br.x + 9.0, br.y + 9.0, 18.0, SIGNAL_CYAN);
        ui.hit(Action::TermScrollBottom, br);
    }
}

fn draw_term_line(ui: &mut Ui, line: &str, x: f32, y: f32, fs: f32, base: u32, accent: u32, max_w: f32, searching: bool) {
    let low = line.to_lowercase();
    let is_cmd = line.starts_with("$ ");
    let is_err = low.contains("[err]") || low.contains("error") || low.contains("failed") || low.contains("timeout");
    let is_warn = low.contains("warn");
    let is_ok = low.contains("ok") || low.contains("online") || low.contains("verified");
    let mut color = base;
    if is_err {
        color = SYSTEM_RED;
    } else if is_warn {
        color = WARM_AMBER;
    } else if is_ok {
        color = ROOT_GREEN;
    } else if is_cmd {
        color = accent;
    }
    if searching && !is_err {
        color = WARM_AMBER;
    }
    let shown = ellipsize(line, fs, max_w);
    if is_cmd && !searching && !is_err {
        let p = "$ ";
        let pw = ui.text(p, x, y, fs, accent);
        ui.text(&shown[p.len().min(shown.len())..], x + pw, y, fs, base);
        return;
    }
    ui.text(&shown, x, y, fs, color);
}
