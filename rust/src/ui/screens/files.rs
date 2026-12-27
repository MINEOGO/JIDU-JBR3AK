use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets::{self, BtnKind};
use super::{empty_state, error_banner};
use super::PAD;
use crate::app::AppState;
use crate::filesystem::browser::{breadcrumbs, file_icon_for, visible_entries, FileIcon};
use crate::models::fmt_bytes;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let off = uis.scroll_off(ScrollId::Files);
    let mut total_h = 0.0f32;
    ui.with_clip(vp, |ui| {
        ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 8.0;
        let visible = visible_entries(&st.fm_entries, &st.fm_search, st.fm_sort_idx);
        let crumbs = breadcrumbs(&st.fm_path);
        let err_h = if let Some(e) = &st.fm_error {
            wrap_text(e, 12.0, w - 24.0 - 110.0).len() as f32 * 16.0 + 26.0 + 10.0
        } else {
            0.0
        };
        let sel_h = if st.fm_selection_mode { 46.0 } else { 0.0 };
        let search_h = if uis.show_fm_search { 48.0 } else { 0.0 };
        let top_h = 12.0 + 40.0 + 26.0 + search_h + sel_h + err_h + 10.0;
        ui.card(Rect::new(x, y, w, top_h));
        let inner = 12.0;
        let cx = x + inner;
        let cw = w - inner * 2.0;
        let mut cy = y + 12.0;
        let mut bx = cx;
        let has_back = !st.fm_back_stack.is_empty();
        if has_back {
            icons::draw(ui, Icon::Back, bx + 7.0, cy + 9.0, 20.0, INK_PRIMARY);
            ui.hit(Action::FmBack, Rect::new(bx, cy + 2.0, 34.0, 34.0));
        }
        bx += 36.0;
        let mut right_icons = 4.0 * 34.0;
        if !has_back {
            right_icons += 0.0;
        }
        let path_w = cw - 36.0 - right_icons - 4.0;
        ui.ellipsized(&st.fm_path, bx, cy + 10.0, path_w, 12.5, SIGNAL_CYAN);
        let mut ix = cx + cw - 4.0 * 34.0;
        for (icon, action, tint) in [
            (Icon::Search, Action::FmToggleSearch, if uis.show_fm_search { SIGNAL_CYAN } else { INK_MUTED }),
            (Icon::Sort, Action::FmSort, INK_MUTED),
            (Icon::Refresh, Action::FmReload, FIBER_BLUE),
            (Icon::Copy, Action::FmCopyPath, INK_MUTED),
        ] {
            let r = Rect::new(ix, cy + 2.0, 34.0, 34.0);
            ui.rect(r, 9.0, SURFACE2);
            ui.stroke(r, 9.0, BORDER_HAIR, 0.8);
            icons::draw(ui, icon, r.x + 8.0, r.y + 8.0, 18.0, tint);
            ui.hit(action, r);
            ix += 34.0;
        }
        cy += 40.0;
        let mut crx = cx;
        let root_w = ui.text("/", crx, cy + 4.0, 11.5, INK_MUTED);
        ui.hit(Action::FmCrumb("/".to_string()), Rect::new(crx - 2.0, cy, root_w + 6.0, 22.0));
        crx += root_w;
        for (i, (name, path)) in crumbs.iter().enumerate() {
            let sep = if i == 0 && crumbs.len() == 1 { "" } else { "›" };
            let _ = sep;
            if crx + 30.0 > cx + cw {
                break;
            }
            let sep_w = ui.text("›", crx, cy + 4.0, 11.5, INK_DIM);
            crx += sep_w + 3.0;
            let avail = cx + cw - crx;
            let shown = ellipsize(name, 11.5, avail.max(10.0));
            let tw = ui.text(&shown, crx, cy + 4.0, 11.5, if i + 1 == crumbs.len() { INK_PRIMARY } else { SIGNAL_CYAN });
            if i + 1 != crumbs.len() {
                ui.hit(Action::FmCrumb(path.clone()), Rect::new(crx - 2.0, cy, tw + 4.0, 22.0));
            }
            crx += tw + 3.0;
        }
        cy += 26.0;
        if uis.show_fm_search {
            widgets::field(ui, Rect::new(cx, cy, cw, 40.0), &st.fm_search, &format!("Filter files in {}…", st.fm_path), uis.is_open(FieldId::FmSearch), FieldId::FmSearch, false, false, uis.blink_on);
            cy += 40.0 + 8.0;
        }
        if st.fm_selection_mode {
            let bar = Rect::new(cx, cy, cw, 38.0);
            ui.rect(bar, 10.0, 0x242F81F7);
            ui.stroke(bar, 10.0, 0x662F81F7, 0.8);
            ui.ellipsized(&format!("{} selected", st.fm_selected_paths.len()), bar.x + 12.0, bar.y + 10.0, bar.w - 180.0, 12.0, 0xFFB9D4FF);
            let copy_r = Rect::new(bar.right() - 118.0, bar.y + 4.0, 84.0, 30.0);
            widgets::button(ui, copy_r, "Copy Paths", Action::FmCopySelected, BtnKind::Blue, !st.fm_selected_paths.is_empty());
            let xr = Rect::new(bar.right() - 32.0, bar.y + 4.0, 30.0, 30.0);
            icons::draw(ui, Icon::Close, xr.x + 8.0, xr.y + 8.0, 14.0, INK_MUTED);
            ui.hit(Action::FmExitSelection, xr);
            cy += 38.0 + 8.0;
        }
        if let Some(err) = &st.fm_error {
            let h = error_banner(ui, Rect::new(cx, cy, cw, 40.0), err, "Retry", Action::FmReload);
            cy += h + 10.0;
        }
        y += top_h + 8.0;
        let _ = cy;

        if st.loading_files && st.fm_entries.is_empty() {
            let card = Rect::new(x, y, w, 280.0);
            ui.card(card);
            for i in 0..6 {
                super::shimmer(ui, Rect::new(x + 14.0, y + 14.0 + i as f32 * 43.0, w - 28.0, 32.0), ctx.time * 1.5 + i as f32 * 0.1);
            }
            y += 280.0 + 8.0;
        } else if st.fm_entries.is_empty() {
            let card = Rect::new(x, y, w, 228.0);
            ui.card(card);
            empty_state(ui, x, y, w, Icon::Folder, "Directory is empty", &format!("No files or subdirectories in {}.", st.fm_path), Some(("Refresh", Action::FmReload)));
            y += 228.0 + 8.0;
        } else if visible.is_empty() {
            let card = Rect::new(x, y, w, 200.0);
            ui.card(card);
            empty_state(ui, x, y, w, Icon::Search, "No matching files", &format!("No items match '{}'.", st.fm_search), None);
            y += 200.0 + 8.0;
        } else {
            for e in &visible {
                let r = Rect::new(x, y, w, 62.0);
                ui.rect(r, 14.0, SURFACE1);
                ui.stroke(r, 14.0, BORDER_HAIR, 0.8);
                let selected = st.fm_selected_paths.iter().any(|p| p == &e.path);
                let icon = match file_icon_for(e) {
                    FileIcon::Folder => Icon::Folder,
                    FileIcon::Code => Icon::Terminal,
                    FileIcon::Settings => Icon::Controls,
                    FileIcon::Description => Icon::File,
                    FileIcon::File => Icon::File,
                };
                let tint = match file_icon_for(e) {
                    FileIcon::Folder => SIGNAL_CYAN,
                    FileIcon::Code => VIOLET,
                    FileIcon::Settings => WARM_AMBER,
                    FileIcon::Description => ROOT_GREEN,
                    FileIcon::File => INK_MUTED,
                };
                let ibr = Rect::new(x + 12.0, y + 12.0, 38.0, 38.0);
                ui.rect(ibr, 10.0, if selected { 0x332F81F7 } else { SURFACE2 });
                ui.stroke(ibr, 10.0, if selected { 0x882F81F7 } else { BORDER_HAIR }, 0.8);
                icons::draw(ui, icon, ibr.x + 9.0, ibr.y + 9.0, 20.0, tint);
                if selected {
                    ui.circle(ibr.right() - 4.0, ibr.bottom() - 4.0, 8.0, FIBER_BLUE);
                    icons::draw(ui, Icon::Check, ibr.right() - 10.0, ibr.bottom() - 10.0, 12.0, WHITE);
                }
                let text_x = x + 60.0;
                let text_w = w - 60.0 - 46.0;
                ui.ellipsized(&e.name, text_x, y + 13.0, text_w, 13.5, INK_PRIMARY);
                let meta = if e.is_dir {
                    format!("{} • {}", e.perms, e.modified)
                } else {
                    format!("{} • {}", fmt_bytes(e.size_bytes), e.perms)
                };
                ui.ellipsized(&meta, text_x, y + 34.0, text_w, 10.5, INK_MUTED);
                let ir = Rect::new(x + w - 42.0, y + 13.0, 34.0, 34.0);
                icons::draw(ui, Icon::Info, ir.x + 8.0, ir.y + 8.0, 18.0, INK_DIM);
                ui.hit(Action::FmProps(e.path.clone()), ir);
                let tap_rect = Rect::new(x, y, w - 46.0, 62.0);
                let tap_action = if st.fm_selection_mode {
                    Action::FmToggleSelect(e.path.clone())
                } else if e.is_dir {
                    Action::FmDir(e.path.clone())
                } else {
                    Action::FmFile(e.path.clone())
                };
                if st.fm_selection_mode {
                    ui.hit_long(tap_action, Action::FmToggleSelect(e.path.clone()), Rect::new(x, y, w, 62.0));
                } else {
                    ui.hit_long(tap_action, Action::FmToggleSelect(e.path.clone()), tap_rect);
                }
                y += 62.0 + 8.0;
            }
        }
        let _ = BtnKind::Blue;
        total_h = y - vp.y + 8.0;
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Files, total_h, vp.h);
}
