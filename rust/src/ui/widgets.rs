use super::action::{Action, FieldId};
use super::draw::*;
use super::icons::{self, Icon};

#[derive(Clone, Copy, PartialEq, Eq)]
pub enum BtnKind {
    Primary,
    Surface,
    Blue,
    Danger,
    Success,
    Amber,
    Ghost,
    Console,
}

pub fn button(ui: &mut Ui, r: Rect, label: &str, action: Action, kind: BtnKind, enabled: bool) {
    let a = if enabled { 1.0 } else { 0.42 };
    match kind {
        BtnKind::Primary => {
            let c = FIBER_BLUE;
            ui.grad(r, 12.0, with_alpha(c, a), with_alpha(mix(c, 0xFF000000, 0.22), a));
            ui.stroke(r, 12.0, with_alpha(RIM_TOP, a), 0.9);
        }
        BtnKind::Blue => {
            let c = 0x2E2F81F7;
            ui.rect(r, 12.0, with_alpha(c, a));
            ui.stroke(r, 12.0, with_alpha(0x6B2F81F7, a), 0.9);
        }
        BtnKind::Danger => {
            ui.rect(r, 12.0, with_alpha(0x26EF4444, a));
            ui.stroke(r, 12.0, with_alpha(0x80EF4444, a), 0.9);
        }
        BtnKind::Success => {
            ui.rect(r, 12.0, with_alpha(0x2622C55E, a));
            ui.stroke(r, 12.0, with_alpha(0x8022C55E, a), 0.9);
        }
        BtnKind::Amber => {
            ui.rect(r, 12.0, with_alpha(0x26F59E0B, a));
            ui.stroke(r, 12.0, with_alpha(0x80F59E0B, a), 0.9);
        }
        BtnKind::Surface => {
            ui.rect(r, 12.0, with_alpha(SURFACE3, a));
            ui.stroke(r, 12.0, with_alpha(BORDER_STRONG, a), 0.9);
        }
        BtnKind::Ghost => {}
        BtnKind::Console => {
            ui.rect(r, 12.0, with_alpha(CONSOLE, a));
            ui.stroke(r, 12.0, with_alpha(BORDER_HAIR, a), 0.9);
        }
    }
    let size = if r.h >= 42.0 { 14.0 } else { 12.5 };
    let (fx, col) = match kind {
        BtnKind::Primary => (INK_PRIMARY, WHITE),
        BtnKind::Danger => (SYSTEM_RED, SYSTEM_RED),
        BtnKind::Success => (ROOT_GREEN, ROOT_GREEN),
        BtnKind::Amber => (WARM_AMBER, WARM_AMBER),
        BtnKind::Blue => (SIGNAL_CYAN, SIGNAL_CYAN),
        _ => (INK_PRIMARY, INK_PRIMARY),
    };
    let _ = fx;
    let ty = r.y + (r.h - size * 1.25) * 0.5;
    ui.text_c(&ellipsize(label, size, r.w - 14.0), r.x + r.w * 0.5, ty, size, with_alpha(col, a));
    if enabled {
        ui.hit(action, r);
    }
}

pub fn icon_button(ui: &mut Ui, x: f32, y: f32, size: f32, icon: Icon, tint: u32, bg: Option<u32>, action: Action) {
    let r = Rect::new(x, y, size, size);
    if let Some(bg) = bg {
        ui.rect(r, 10.0, bg);
        ui.stroke(r, 10.0, BORDER_HAIR, 0.8);
    }
    let is = size * 0.52;
    icons::draw(ui, icon, x + (size - is) * 0.5, y + (size - is) * 0.5, is, tint);
    ui.hit(action, r);
}

pub fn field(
    ui: &mut Ui,
    r: Rect,
    value: &str,
    placeholder: &str,
    focused: bool,
    id: FieldId,
    mono: bool,
    masked: bool,
    blink: bool,
) {
    ui.rect(r, 11.0, SURFACE2);
    ui.stroke(r, 11.0, if focused { 0xCC2F81F7 } else { BORDER_HAIR }, if focused { 1.3 } else { 0.8 });
    let size = 14.0;
    let pad = 13.0;
    let ty = r.y + (r.h - size * 1.28) * 0.5;
    let shown_owned;
    let shown: &str = if masked {
        shown_owned = "•".repeat(value.chars().count());
        &shown_owned
    } else {
        value
    };
    let max_w = r.w - pad * 2.0;
    if shown.is_empty() {
        ui.ellipsized(placeholder, r.x + pad, ty, max_w, size, INK_DIM);
    } else {
        let w = ui.ellipsized(shown, r.x + pad, ty, max_w, size, INK_PRIMARY);
        if focused && blink {
            let cx = (r.x + pad + w + 1.5).min(r.right() - pad);
            ui.rect(Rect::new(cx, r.y + (r.h - 18.0) * 0.5, 1.6, 18.0), 0.8, FIBER_BLUE);
        }
    }
    let _ = mono;
    ui.hit(Action::Focus(id), r);
}

pub fn switch(ui: &mut Ui, x: f32, y: f32, on: bool) {
    let r = Rect::new(x, y, 46.0, 27.0);
    ui.rect(r, 14.0, if on { FIBER_BLUE } else { SURFACE3 });
    ui.stroke(r, 14.0, if on { 0x55FFFFFF } else { BORDER_STRONG }, 0.8);
    let kx = if on { x + 46.0 - 11.5 } else { x + 11.5 };
    ui.circle(kx, y + 13.5, 10.0, INK_PRIMARY);
}

pub fn slider(ui: &mut Ui, r: Rect, frac: f32, color: u32, enabled: bool) {
    let f = frac.clamp(0.0, 1.0);
    let cy = r.y + r.h * 0.5;
    let track = Rect::new(r.x, cy - 3.0, r.w, 6.0);
    ui.rect(track, 3.0, with_alpha(SURFACE3, if enabled { 1.0 } else { 0.5 }));
    let fill = Rect::new(r.x, cy - 3.0, r.w * f, 6.0);
    ui.rect(fill, 3.0, with_alpha(color, if enabled { 1.0 } else { 0.4 }));
    ui.circle(r.x + r.w * f, cy, 9.0, INK_PRIMARY);
    ui.circle(r.x + r.w * f, cy, 4.0, with_alpha(color, if enabled { 1.0 } else { 0.4 }));
}

pub fn progress(ui: &mut Ui, r: Rect, frac: f32, color: u32) {
    ui.rect(r, r.h * 0.5, SURFACE3);
    let f = frac.clamp(0.0, 1.0);
    if f > 0.0 {
        let w = (r.w * f).max(r.h);
        ui.rect(Rect::new(r.x, r.y, w, r.h), r.h * 0.5, color);
    }
}

pub fn badge(ui: &mut Ui, x: f32, y: f32, text: &str, color: u32, filled: bool) -> f32 {
    let size = 10.0;
    let tw = text_width(text, size);
    let w = (tw + 18.0).max(44.0);
    let r = Rect::new(x, y, w, 22.0);
    if filled {
        ui.rect(r, 11.0, with_alpha(color, 0.2));
        ui.stroke(r, 11.0, with_alpha(color, 0.55), 0.8);
    } else {
        ui.rect(r, 11.0, with_alpha(color, 0.14));
    }
    ui.text_c(text, x + w * 0.5, y + 5.0, size, color);
    w
}

pub fn pill(ui: &mut Ui, x: f32, y: f32, h: f32, text: &str, selected: bool, action: Action) -> f32 {
    let size = 12.0;
    let tw = text_width(text, size);
    let w = tw + 26.0;
    let r = Rect::new(x, y, w, h);
    if selected {
        ui.rect(r, h * 0.5, 0x2B2F81F7);
        ui.stroke(r, h * 0.5, 0x6E2F81F7, 0.9);
    } else {
        ui.rect(r, h * 0.5, SURFACE2);
        ui.stroke(r, h * 0.5, BORDER_HAIR, 0.8);
    }
    ui.text_c(text, x + w * 0.5, y + (h - size * 1.3) * 0.5, size, if selected { 0xFFA9CBFF } else { INK_MUTED });
    ui.hit(action, r);
    w
}

pub fn icon_chip(ui: &mut Ui, x: f32, y: f32, icon: Icon, selected: bool, action: Action, size: f32) -> f32 {
    let r = Rect::new(x, y, size, size);
    if selected {
        ui.rect(r, size * 0.3, 0x2B2F81F7);
        ui.stroke(r, size * 0.3, 0x6E2F81F7, 0.9);
    } else {
        ui.rect(r, size * 0.3, SURFACE2);
        ui.stroke(r, size * 0.3, BORDER_HAIR, 0.8);
    }
    let is = size * 0.52;
    icons::draw(ui, icon, x + (size - is) * 0.5, y + (size - is) * 0.5, is, if selected { SIGNAL_CYAN } else { INK_MUTED });
    ui.hit(action, r);
    size
}

pub fn section_header(ui: &mut Ui, x: f32, y: f32, w: f32, title: &str, subtitle: &str, icon: Icon, tint: u32) -> f32 {
    let cy = y + 18.0;
    ui.rect(Rect::new(x, y, 36.0, 36.0), 10.0, with_alpha(tint, 0.16));
    icons::draw(ui, icon, x + 8.0, y + 8.0, 20.0, tint);
    ui.ellipsized(title, x + 46.0, y - 1.0, w - 46.0, 15.0, INK_PRIMARY);
    if !subtitle.is_empty() {
        ui.ellipsized(subtitle, x + 46.0, y + 19.0, w - 46.0, 11.0, INK_MUTED);
    }
    cy
}

pub fn action_tile(ui: &mut Ui, r: Rect, icon: Icon, title: &str, subtitle: &str, action: Action, tint: u32, enabled: bool) {
    let a = if enabled { 1.0 } else { 0.45 };
    ui.rect(r, 12.0, SURFACE2);
    ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
    let is = 20.0;
    icons::draw(ui, icon, r.x + 12.0, r.y + (r.h - is) * 0.5, is, with_alpha(tint, a));
    let tx = r.x + 40.0;
    if subtitle.is_empty() {
        ui.ellipsized(title, tx, r.y + (r.h - 15.0) * 0.5, r.w - 48.0, 12.5, with_alpha(INK_PRIMARY, a));
    } else {
        ui.ellipsized(title, tx, r.y + 8.0, r.w - 48.0, 12.5, with_alpha(INK_PRIMARY, a));
        ui.ellipsized(subtitle, tx, r.y + 25.0, r.w - 48.0, 10.5, with_alpha(INK_MUTED, a));
    }
    if enabled {
        ui.hit(action, r);
    }
}

pub fn toggle_row(ui: &mut Ui, x: f32, y: f32, w: f32, title: &str, subtitle: &str, on: bool, action: Action) {
    let h = if subtitle.is_empty() { 44.0 } else { 56.0 };
    let r = Rect::new(x, y, w, h);
    ui.rect(r, 12.0, SURFACE2);
    ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
    if subtitle.is_empty() {
        ui.ellipsized(title, x + 13.0, y + (h - 13.0 * 1.3) * 0.5, w - 78.0, 13.0, INK_PRIMARY);
    } else {
        ui.ellipsized(title, x + 13.0, y + 9.0, w - 78.0, 13.0, INK_PRIMARY);
        ui.ellipsized(subtitle, x + 13.0, y + 28.0, w - 78.0, 10.5, INK_MUTED);
    }
    switch(ui, r.right() - 13.0 - 46.0, y + (h - 27.0) * 0.5, on);
    ui.hit(action, r);
}

pub fn line_chart(ui: &mut Ui, r: Rect, values: &[f32], color: u32, max_hint: Option<f32>) {
    if r.w < 4.0 || r.h < 4.0 {
        return;
    }
    for i in 1..4 {
        let y = r.y + r.h * i as f32 / 4.0;
        ui.rect(Rect::new(r.x, y, r.w, 0.7), 0.0, 0x10FFFFFF);
    }
    if values.len() < 2 {
        let cy = r.y + r.h * 0.5;
        ui.rect(Rect::new(r.x + r.w * 0.1, cy, r.w * 0.8, 1.0), 0.5, with_alpha(color, 0.25));
        return;
    }
    let mut maxv = 1.0f32;
    for v in values {
        if v.is_finite() && *v > maxv {
            maxv = *v;
        }
    }
    if let Some(mh) = max_hint {
        maxv = maxv.max(mh);
    }
    maxv *= 1.12;
    let n = values.len();
    let step = r.w / (n - 1) as f32;
    let mut prev = (r.x, r.y + r.h - (values[0].clamp(0.0, maxv) / maxv) * r.h);
    let bar_w = (step * 0.9).max(1.0);
    let base_y = r.y + r.h;
    for (i, v) in values.iter().enumerate().skip(1) {
        let x = r.x + step * i as f32;
        let y = r.y + r.h - (v.clamp(0.0, maxv) / maxv) * r.h;
        ui.rect(Rect::new(x - step * 0.5, y, bar_w, base_y - y), 0.0, with_alpha(color, 0.11));
        ui.line(prev.0, prev.1, x, y, 2.0, color);
        prev = (x, y);
    }
    ui.circle(prev.0, prev.1, 4.5, with_alpha(color, 0.35));
    ui.circle(prev.0, prev.1, 2.6, WHITE);
}

pub fn pill_tint(ui: &mut Ui, x: f32, y: f32, h: f32, text: &str, selected: bool, color: u32, action: Action) -> f32 {
    let size = 12.0;
    let tw = text_width(text, size);
    let w = tw + 26.0;
    let r = Rect::new(x, y, w, h);
    if selected {
        ui.rect(r, h * 0.5, with_alpha(color, 0.18));
        ui.stroke(r, h * 0.5, with_alpha(color, 0.55), 0.9);
    } else {
        ui.rect(r, h * 0.5, SURFACE2);
        ui.stroke(r, h * 0.5, BORDER_HAIR, 0.8);
    }
    ui.text_c(text, x + w * 0.5, y + (h - size * 1.3) * 0.5, 12.0, if selected { color } else { INK_MUTED });
    ui.hit(action, r);
    w
}
