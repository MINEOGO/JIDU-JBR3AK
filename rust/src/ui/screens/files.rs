use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets;
use super::{empty_state, error_banner, shimmer, PAD};
use crate::app::AppState;
use crate::filesystem::browser::{breadcrumbs, file_icon_for, visible_entries, FileIcon};
use crate::models::fmt_bytes;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let x = PAD;
    let w = ui.vw - PAD * 2.0;
    let top_y = vp.y + 4.0 + uis.pull_offset * 0.55;
    let has_back = !st.fm_back_stack.is_empty() || st.fm_path != "/";
    let pad = 10.0;
    let fms_t = uis.anim_fm_search.clamp(0.0, 1.0);
    let sel_t = uis.anim_fm_sel.clamp(0.0, 1.0);
    let search_h = 52.0 * fms_t;
    let sel_h = 56.0 * sel_t;
    let top_card_h = pad + 36.0 + 8.0 + 36.0 + search_h + sel_h + pad;

    let card_r = Rect::new(x, top_y, w, top_card_h);
    ui.rect(card_r, 14.0, SURFACE1);
    ui.stroke(card_r, 14.0, BORDER_HAIR, 0.8);

    let cx = x + pad;
    let cw = w - pad * 2.0;
    let mut cy = top_y + pad;

    let back_t = ctx.anim(uis, "fm_back", has_back).clamp(0.0, 1.0);
    let path_x = cx + 42.0 * back_t;
    if back_t > 0.01 {
        ui.with_clip(Rect::new(cx, cy, 42.0 * back_t, 36.0), |ui| {
            ui.with_alpha(back_t, |ui| {
                widgets::jidu_icon_button(ui, uis, cx, cy, Icon::Back, FIBER_BLUE, false, false, true, Action::FmBack);
            });
        });
    }
    let btns_w = 4.0 * 36.0 + 3.0 * 5.0;
    let path_w = (cx + cw - path_x - btns_w - 6.0).max(40.0);
    ui.ellipsized_w(&st.fm_path, path_x, cy + 10.0, path_w, 12.0, SIGNAL_CYAN, 0, true);

    let mut ix = cx + cw - btns_w;
    let path_copied = ctx.time < uis.fm_path_ack_until;
    let copy_chk = ctx.check_progress(uis, "fm_copy", path_copied);
    widgets::jidu_icon_button_p(ui, uis, ix, cy, Icon::Copy, INK_MUTED, false, path_copied, copy_chk, true, Action::FmCopyPath);
    ix += 41.0;
    widgets::jidu_icon_button(ui, uis, ix, cy, Icon::Search, if uis.show_fm_search { FIBER_BLUE } else { INK_MUTED }, false, false, true, Action::FmToggleSearch);
    ix += 41.0;
    widgets::jidu_icon_button(ui, uis, ix, cy, Icon::Sort, INK_MUTED, false, false, true, Action::FmSort);
    ix += 41.0;
    widgets::jidu_icon_button(ui, uis, ix, cy, Icon::Refresh, FIBER_BLUE, st.loading_files, false, true, Action::FmReload);
    cy += 36.0 + 8.0;

    let crumbs = breadcrumbs(&st.fm_path);
    let crumb_clip = Rect::new(cx, cy, cw, 36.0);
    let total_crumb_w = widgets::jidu_pill_width("/", false)
        + 6.0
        + crumbs.iter().map(|(n, _)| widgets::jidu_pill_width(n, false) + 6.0).sum::<f32>();
    ctx.record_horiz("fm_crumbs", crumb_clip, total_crumb_w);
    let coff = uis.horiz_off("fm_crumbs");
    ui.with_clip(crumb_clip, |ui| {
        let mut crx = cx - coff;
        let root_w = widgets::jidu_pill_width("/", false);
        if crx + root_w >= crumb_clip.x - 4.0 && crx <= crumb_clip.right() + 4.0 {
            widgets::jidu_pill_button(
                ui,
                uis,
                crx,
                cy,
                "/",
                None,
                FIBER_BLUE,
                st.fm_path == "/",
                false,
                false,
                true,
                Action::FmCrumb("/".to_string()),
            );
        }
        crx += root_w + 6.0;
        for (name, path) in &crumbs {
            let pw = widgets::jidu_pill_width(name, false);
            if crx + pw >= crumb_clip.x - 4.0 && crx <= crumb_clip.right() + 4.0 {
                widgets::jidu_pill_button(
                    ui,
                    uis,
                    crx,
                    cy,
                    name,
                    None,
                    INK_PRIMARY,
                    path == &st.fm_path,
                    false,
                    false,
                    true,
                    Action::FmCrumb(path.clone()),
                );
            }
            crx += pw + 6.0;
        }
    });
    cy += 36.0;

    if fms_t > 0.01 {
        ui.with_clip(Rect::new(cx, cy, cw, search_h), |ui| {
            ui.with_alpha(fms_t, |ui| {
                widgets::jidu_field(
                    ui,
                    uis,
                    Rect::new(cx, cy + 8.0, cw, 44.0),
                    &st.fm_search,
                    &format!("Filter files in {}…", st.fm_path),
                    FieldId::FmSearch,
                    false,
                    true,
                );
            });
        });
        cy += search_h;
    }

    if sel_t > 0.01 {
        ui.with_clip(Rect::new(cx, cy, cw, sel_h), |ui| {
            ui.with_alpha(sel_t, |ui| {
                let bar = Rect::new(cx, cy + 8.0, cw, 48.0);
                ui.rect(bar, 10.0, with_alpha(FIBER_BLUE, 0.14));
                ui.ellipsized(&format!("{} selected", st.fm_selected_paths.len()), bar.x + 10.0, bar.y + 16.0, bar.w - 170.0, 12.0, FIBER_BLUE);
                let copy_pw = widgets::jidu_pill_width("Copy Paths", false);
                widgets::jidu_pill_rect(
                    ui,
                    uis,
                    Rect::new(bar.right() - 42.0 - copy_pw, bar.y + 6.0, copy_pw, 36.0),
                    "Copy Paths",
                    None,
                    FIBER_BLUE,
                    false,
                    false,
                    false,
                    !st.fm_selected_paths.is_empty(),
                    Action::FmCopySelected,
                );
                widgets::jidu_icon_button(ui, uis, bar.right() - 42.0, bar.y + 6.0, Icon::Close, INK_MUTED, false, false, true, Action::FmExitSelection);
            });
        });
    }

    let mut list_top = card_r.bottom() + 10.0;
    let err_t = ctx.anim(uis, "err_fm", st.fm_error.is_some()).clamp(0.0, 1.0);
    if let Some(err) = &st.fm_error {
        if err_t > 0.01 {
            let tw = w - 38.0 - 88.0;
            let lines = wrap_text(err, 12.0, tw.max(60.0)).len();
            let raw_h = (lines as f32 * 16.0 + 20.0).max(46.0) + 10.0;
            let anim_h = raw_h * err_t;
            ui.with_clip(Rect::new(x, list_top, w, anim_h), |ui| {
                ui.with_alpha(err_t, |ui| {
                    error_banner(ui, uis, Rect::new(x, list_top, w, 46.0), err, "Retry", Action::FmReload);
                });
            });
            list_top += anim_h;
        }
    }

    let list_vp = Rect::new(0.0, list_top, ui.vw, (vp.bottom() - list_top).max(1.0));
    let list_clip = Rect::new(0.0, list_top, ui.vw, (ui.vh - list_top).max(1.0));
    let visible = visible_entries(&st.fm_entries, &st.fm_search, st.fm_sort_idx);

    if st.loading_files && st.fm_entries.is_empty() {
        for i in 0..3 {
            shimmer(ui, Rect::new(x, list_top + i as f32 * 62.0, w, 52.0), ctx.time + i as f32 * 0.12);
        }
        ctx.record_scroll(ScrollId::Files, 0.0, list_vp.h);
        return;
    }

    if visible.is_empty() {
        let sub = if st.fm_search.is_empty() {
            format!("No files or subdirectories in {}.", st.fm_path)
        } else {
            format!("No items match '{}'.", st.fm_search)
        };
        empty_state(ui, uis, x, list_top, w, Icon::FolderOpen, "Directory is empty", &sub, Some(("Refresh", Action::FmReload)));
        ctx.record_scroll(ScrollId::Files, 0.0, list_vp.h);
        return;
    }

    let off = uis.scroll_off(ScrollId::Files) + uis.overscroll_bottom;
    let ft = uis.fm_dir_enter_t.clamp(0.0, 1.0);
    let mut row_sel_ts = Vec::with_capacity(visible.len());
    for e in &visible {
        let selected = st.fm_selected_paths.iter().any(|p| p == &e.path);
        row_sel_ts.push(ctx.anim(uis, format!("fm_sel:{}", e.path), selected).clamp(0.0, 1.0));
    }
    let mut total_h = 0.0f32;
    ui.with_hit_clip(list_vp, |ui| {
        ui.with_clip(list_clip, |ui| {
            ui.translate_y = -off + (1.0 - ft) * 8.0;
            ui.with_alpha(ft, |ui| {
        let mut ly = list_top;
        for (idx, e) in visible.iter().enumerate() {
            let row_h = 58.0;
            let r = Rect::new(x, ly, w, row_h);
            if ly + row_h - off >= list_top - 4.0 && ly - off <= list_vp.bottom() + 4.0 {
                let row_sel = row_sel_ts[idx];
                let tap_action = if st.fm_selection_mode {
                    Action::FmToggleSelect(e.path.clone())
                } else if e.is_dir {
                    Action::FmDir(e.path.clone())
                } else {
                    Action::FmFile(e.path.clone())
                };
                widgets::interactive_row_card_t(
                    ui,
                    uis,
                    r,
                    row_sel,
                    FIBER_BLUE,
                    SURFACE1,
                    tap_action,
                    Some(Action::FmToggleSelect(e.path.clone())),
                    |ui, ir| {
                        let mut tx = ir.x;
                        if sel_t > 0.01 {
                            ui.with_alpha(sel_t, |ui| {
                                if row_sel > 0.01 {
                                    ui.with_alpha(row_sel, |ui| {
                                        icons::draw(ui, Icon::CheckCircle, tx, ir.y + ir.h * 0.5 - 10.0, 20.0, FIBER_BLUE);
                                    });
                                }
                                if row_sel < 0.99 {
                                    ui.stroke(Rect::new(tx + 2.0, ir.y + ir.h * 0.5 - 8.0, 16.0, 16.0), 8.0, with_alpha(INK_DIM, 1.0 - row_sel), 1.5);
                                }
                            });
                            tx += 26.0 * sel_t;
                        }
                        let icon = match file_icon_for(e) {
                            FileIcon::Folder => Icon::Folder,
                            FileIcon::Code => Icon::Code,
                            FileIcon::Settings => Icon::Settings,
                            FileIcon::Description => Icon::Description,
                            FileIcon::File => Icon::File,
                        };
                        let tint = if e.is_dir { WARM_AMBER } else { SIGNAL_CYAN };
                        icons::draw(ui, icon, tx, ir.y + (ir.h - 20.0) * 0.5, 20.0, tint);
                        tx += 30.0;
                        let tail_w = if e.is_dir { 62.0 } else { 42.0 };
                        let tw = (ir.right() - tx - tail_w).max(20.0);
                        ui.ellipsized_w(&e.name, tx, ir.y + 1.0, tw, 13.0, INK_PRIMARY, 1, false);
                        let meta = if e.is_dir {
                            format!("{} • {}", e.perms, e.modified)
                        } else {
                            format!("{} • {}", fmt_bytes(e.size_bytes), e.perms)
                        };
                        ui.ellipsized_w(&meta, tx, ir.y + 20.0, tw, 10.0, INK_MUTED, 0, true);
                        let info_x = ir.right() - if e.is_dir { 58.0 } else { 36.0 };
                        widgets::jidu_icon_button(
                            ui,
                            uis,
                            info_x,
                            ir.y + (ir.h - 36.0) * 0.5,
                            Icon::Info,
                            INK_MUTED,
                            false,
                            false,
                            true,
                            Action::FmProps(e.path.clone()),
                        );
                        if e.is_dir {
                            icons::draw(ui, Icon::ChevronRight, ir.right() - 18.0, ir.y + (ir.h - 18.0) * 0.5, 18.0, INK_DIM);
                        }
                    },
                );
            }
            ly += row_h + 6.0;
        }
        total_h = ly - list_top + 6.0;
            });
        });
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Files, total_h, list_vp.h);
}
