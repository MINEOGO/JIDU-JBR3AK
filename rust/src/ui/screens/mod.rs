pub mod controls;
pub mod files;
pub mod network;
pub mod overview;
pub mod terminal;

use super::action::Action;
use super::draw::*;
use super::icons::{self, Icon};
use super::state::UiState;
use super::widgets;

pub const PAD: f32 = 14.0;

pub fn jidu_section_card<F: FnOnce(&mut Ui, f32)>(
    ui: &mut Ui,
    uis: &UiState,
    tab: usize,
    index: usize,
    x: f32,
    y: f32,
    w: f32,
    h: f32,
    f: F,
) -> f32 {
    let (alpha, dy, scale) = uis.card_enter(tab, index);
    let r = Rect::new(x, y + dy, w, h);
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, scale, alpha, |ui| {
        ui.rect(r, 18.0, SURFACE1);
        ui.stroke(r, 18.0, BORDER_HAIR, 0.8);
        ui.rect(Rect::new(r.x + 18.0, r.y + 0.5, (r.w - 36.0).max(0.0), 0.8), 0.4, 0x16FFFFFF);
        f(ui, r.y);
    });
    y + h
}

pub fn segmented<F: Fn(usize) -> Action>(
    ui: &mut Ui,
    r: Rect,
    options: &[&str],
    selected: usize,
    anim_pos: f32,
    action: F,
) {
    ui.rect(r, 12.0, SURFACE1);
    ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
    let n = options.len().max(1) as f32;
    let inner = r.inset(3.0, 3.0);
    let seg_w = inner.w / n;
    let pos = anim_pos.clamp(0.0, (options.len().saturating_sub(1)) as f32);
    let pill_r = Rect::new(inner.x + seg_w * pos, inner.y, seg_w, inner.h);
    ui.rect(pill_r, 9.0, SURFACE3);
    ui.stroke(pill_r, 9.0, BORDER_STRONG, 0.8);
    for (i, opt) in options.iter().enumerate() {
        let sr = Rect::new(inner.x + seg_w * i as f32, inner.y, seg_w, inner.h);
        let col = if i == selected { INK_PRIMARY } else { INK_MUTED };
        let lbl = ellipsize(opt, 12.0, seg_w - 8.0);
        if i == selected {
            ui.text_c_sb(&lbl, sr.x + sr.w * 0.5, sr.y + (sr.h - 12.0 * 1.28) * 0.5, 12.0, col);
        } else {
            ui.text_c(&lbl, sr.x + sr.w * 0.5, sr.y + (sr.h - 12.0 * 1.28) * 0.5, 12.0, col);
        }
        ui.hit(action(i), sr);
    }
}

pub fn error_banner(ui: &mut Ui, uis: &UiState, r: Rect, message: &str, action_label: &str, action: Action) -> f32 {
    let text_w = r.w - 38.0 - if action_label.is_empty() { 12.0 } else { 88.0 };
    let lines = wrap_text(message, 12.0, text_w.max(60.0));
    let h = (lines.len() as f32 * 16.0 + 20.0).max(46.0);
    let rr = Rect::new(r.x, r.y, r.w, h);
    ui.rect(rr, 12.0, with_alpha(SYSTEM_RED, 0.14));
    ui.stroke(rr, 12.0, with_alpha(SYSTEM_RED, 0.40), 0.8);
    icons::draw(ui, Icon::ErrorOutline, r.x + 12.0, r.y + (h - 18.0) * 0.5, 18.0, SYSTEM_RED);
    let mut ty = r.y + (h - lines.len() as f32 * 16.0) * 0.5;
    for l in &lines {
        ui.ellipsized(l, r.x + 40.0, ty, text_w.max(60.0), 12.0, 0xFFFCA5A5);
        ty += 16.0;
    }
    if !action_label.is_empty() {
        let pw = widgets::jidu_pill_width(action_label, false).min(88.0);
        let br = Rect::new(r.right() - pw - 10.0, r.y + (h - 34.0) * 0.5, pw, 34.0);
        widgets::jidu_pill_rect(ui, uis, br, action_label, None, SYSTEM_RED, true, false, false, true, action);
    }
    h
}

pub fn empty_state(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    w: f32,
    icon: Icon,
    title: &str,
    subtitle: &str,
    button: Option<(&str, Action)>,
) -> f32 {
    let mut cy = y + 22.0;
    let bob = (uis.time * std::f32::consts::PI / 1.8).sin() * 2.0;
    let box_r = Rect::new(x + (w - 46.0) * 0.5, cy + bob, 46.0, 46.0);
    ui.rect(box_r, 14.0, SURFACE2);
    ui.stroke(box_r, 14.0, BORDER_HAIR, 0.8);
    icons::draw(ui, icon, box_r.x + 12.0, box_r.y + 12.0, 22.0, INK_MUTED);
    cy += 54.0;
    ui.text_c(title, x + w * 0.5, cy, 14.0, INK_PRIMARY);
    cy += 22.0;
    if !subtitle.is_empty() {
        let lines = wrap_text(subtitle, 12.0, w - 28.0);
        for l in &lines {
            ui.text_c(l, x + w * 0.5, cy, 12.0, INK_MUTED);
            cy += 17.0;
        }
    }
    if let Some((label, action)) = button {
        cy += 8.0;
        let bw = widgets::jidu_pill_width(label, false).max(110.0);
        let br = Rect::new(x + (w - bw) * 0.5, cy, bw, 36.0);
        widgets::jidu_pill_rect(ui, uis, br, label, None, FIBER_BLUE, true, false, false, true, action);
        cy += 36.0;
    }
    cy + 20.0
}

pub fn console(ui: &mut Ui, r: Rect, text: &str, size: f32, color: u32) {
    ui.rect(r, 12.0, CONSOLE);
    ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
    let lh = size * 1.42;
    let inner = r.inset(10.0, 8.0);
    ui.with_clip(inner, |ui| {
        let lines: Vec<&str> = text.split('\n').collect();
        let total = lines.len() as f32 * lh;
        let max_scroll = (total - inner.h).max(0.0);
        let off = max_scroll;
        let mut y = inner.y - off;
        for line in lines {
            if y + lh >= inner.y - lh && y <= inner.bottom() + lh {
                let shown = ellipsize(line, size, inner.w);
                ui.text(&shown, inner.x, y, size, color);
            }
            y += lh;
        }
    });
}

pub fn shimmer(ui: &mut Ui, r: Rect, phase: f32) {
    ui.rect(r, 8.0, 0x12FFFFFF);
    let w = r.w * 0.40;
    let t = (phase * 0.9) % 2.0 - 0.5;
    let x = r.x + r.w * t;
    let a = (x.max(r.x)).min(r.right());
    let b = (x + w).min(r.right());
    if b > a {
        ui.rect(Rect::new(a, r.y, b - a, r.h), 8.0, 0x18FFFFFF);
    }
}

pub fn kv_row(ui: &mut Ui, x: f32, y: f32, w: f32, label: &str, value: &str, value_color: u32) {
    ui.ellipsized(label, x, y, w * 0.48, 12.0, INK_MUTED);
    ui.ellipsized_r(value, x + w, y, w * 0.52, 12.0, value_color);
}

pub fn label(ui: &mut Ui, text: &str, x: f32, y: f32, color: u32) {
    ui.text(text, x, y, 12.0, color);
}
