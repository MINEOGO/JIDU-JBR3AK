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

pub fn segmented<F: Fn(usize) -> Action>(ui: &mut Ui, r: Rect, options: &[&str], selected: usize, action: F) {
    ui.rect(r, 14.0, SURFACE2);
    ui.stroke(r, 14.0, BORDER_HAIR, 0.8);
    let n = options.len().max(1) as f32;
    let seg_w = (r.w - 8.0) / n;
    for (i, opt) in options.iter().enumerate() {
        let sr = Rect::new(r.x + 4.0 + seg_w * i as f32, r.y + 4.0, seg_w, r.h - 8.0);
        if i == selected {
            ui.rect(sr, 10.0, with_alpha(FIBER_BLUE, 0.24));
            ui.stroke(sr, 10.0, with_alpha(FIBER_BLUE, 0.58), 0.8);
        }
        ui.text_c(&ellipsize(opt, 12.0, seg_w - 8.0), sr.x + sr.w * 0.5, sr.y + (sr.h - 12.0 * 1.3) * 0.5, 12.0, if i == selected { 0xFFB9D4FF } else { INK_MUTED });
        ui.hit(action(i), sr);
    }
}

pub fn error_banner(ui: &mut Ui, r: Rect, message: &str, action_label: &str, action: Action) -> f32 {
    let lines = wrap_text(message, 12.0, r.w - 110.0);
    let h = (lines.len() as f32 * 16.0 + 16.0).max(40.0);
    let rr = Rect::new(r.x, r.y, r.w, h);
    ui.rect(rr, 12.0, 0x1FEF4444);
    ui.stroke(rr, 12.0, 0x66EF4444, 0.9);
    icons::draw(ui, Icon::Warning, r.x + 11.0, r.y + (h - 16.0) * 0.5, 16.0, SYSTEM_RED);
    let mut ty = r.y + (h - lines.len() as f32 * 16.0) * 0.5;
    for l in &lines {
        ui.ellipsized(l, r.x + 34.0, ty, r.w - 115.0, 12.0, 0xFFFCA5A5);
        ty += 16.0;
    }
    if !action_label.is_empty() {
        let br = Rect::new(r.right() - 78.0, r.y + (h - 30.0) * 0.5, 68.0, 30.0);
        widgets::button(ui, br, action_label, action, widgets::BtnKind::Danger, true);
    }
    h
}

pub fn empty_state(ui: &mut Ui, x: f32, y: f32, w: f32, icon: Icon, title: &str, subtitle: &str, button: Option<(&str, Action)>) -> f32 {
    let mut cy = y + 14.0;
    ui.circle(x + w * 0.5, cy + 24.0, 24.0, SURFACE2);
    icons::draw(ui, icon, x + w * 0.5 - 12.0, cy + 12.0, 24.0, INK_DIM);
    cy += 60.0;
    ui.text_c(title, x + w * 0.5, cy, 13.5, INK_PRIMARY);
    cy += 22.0;
    if !subtitle.is_empty() {
        let lines = wrap_text(subtitle, 11.5, w - 32.0);
        for l in &lines {
            ui.text_c(l, x + w * 0.5, cy, 11.5, INK_MUTED);
            cy += 17.0;
        }
    }
    if let Some((label, action)) = button {
        cy += 10.0;
        let bw = (text_width(label, 13.0) + 44.0).max(120.0);
        let br = Rect::new(x + (w - bw) * 0.5, cy, bw, 40.0);
        widgets::button(ui, br, label, action, widgets::BtnKind::Blue, true);
        cy += 40.0;
    }
    cy + 16.0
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
    ui.rect(r, 10.0, SURFACE2);
    let w = r.w * 0.35;
    let x = r.x + (r.w + w) * ((phase * 0.6) % 1.0) - w;
    let c = ((x.max(r.x) - x).min(r.w) / r.w).clamp(0.0, 1.0);
    let _ = c;
    let a = (x.max(r.x)).min(r.right());
    let b = (x + w).min(r.right());
    if b > a {
        ui.rect(Rect::new(a, r.y, b - a, r.h), 10.0, 0x0EFFFFFF);
    }
}

pub fn card_title(ui: &mut Ui, x: f32, y: f32, w: f32, icon: Icon, title: &str, subtitle: &str, tint: u32, trailing_w: f32) -> f32 {
    let cy = y + 18.0;
    ui.rect(Rect::new(x, y, 36.0, 36.0), 10.0, with_alpha(tint, 0.16));
    icons::draw(ui, icon, x + 8.0, y + 8.0, 20.0, tint);
    ui.ellipsized(title, x + 46.0, y - 1.0, w - trailing_w - 46.0, 15.0, INK_PRIMARY);
    if !subtitle.is_empty() {
        ui.ellipsized(subtitle, x + 46.0, y + 19.0, w - trailing_w - 46.0, 11.0, INK_MUTED);
    }
    cy
}

pub fn kv_row(ui: &mut Ui, x: f32, y: f32, w: f32, label: &str, value: &str, value_color: u32) {
    ui.ellipsized(label, x, y, w * 0.5, 12.0, INK_MUTED);
    ui.ellipsized_r(value, x + w, y, w * 0.52, 12.0, value_color);
}

pub fn label(ui: &mut Ui, text: &str, x: f32, y: f32, color: u32) {
    ui.text(text, x, y, 11.0, color);
}

pub fn safe_blink(uis: &UiState) -> bool {
    uis.blink_on
}
