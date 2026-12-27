use super::action::{Action, FieldId};
use super::draw::*;
use super::icons::{self, Icon};
use super::state::UiState;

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

fn apply_press(ui: &mut Ui, uis: &UiState, r: Rect, scale_down: f32) -> (f32, bool) {
    let p = uis.press_frac(r);
    if p > 0.001 {
        let s = 1.0 - (1.0 - scale_down) * p;
        (s, true)
    } else {
        let _ = ui;
        (1.0, false)
    }
}

pub fn jidu_primary_button(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    label: &str,
    icon: Option<Icon>,
    color: u32,
    busy: bool,
    enabled: bool,
    action: Action,
) {
    let active = enabled && !busy;
    let a = if enabled { 1.0 } else { 0.35 };
    let (sc, pressed) = if active { apply_press(ui, uis, r, 0.96) } else { (1.0, false) };
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, sc, 1.0, |ui| {
        let top = with_alpha(color, a);
        let bot = with_alpha(mix(color, 0xFF000000, 0.22), a);
        ui.grad(r, 12.0, top, bot);
        ui.stroke(r, 12.0, with_alpha(0x45FFFFFF, a), 0.8);
        if pressed {
            let rp = 0.35 + 0.65 * uis.press_frac(r);
            ui.with_clip(r, |ui| {
                ui.circle(uis.press_pos.0, uis.press_pos.1, (r.w * 0.32).min(46.0) * rp, 0x26FFFFFF);
            });
        }
        let sz = 14.0;
        let tw = text_width(label, sz);
        let has_ico = icon.is_some() || busy;
        let total_w = if has_ico { tw + 26.0 } else { tw };
        let sx = cx - total_w * 0.5;
        let ty = r.y + (r.h - sz * 1.25) * 0.5;
        if busy {
            let icx = sx + 8.0;
            let icy = cy;
            let a0 = uis.time * 6.0;
            for k in 0..8 {
                let ang = a0 + k as f32 * std::f32::consts::TAU / 8.0;
                let al = 0.2 + 0.8 * (k as f32 / 8.0);
                ui.circle(icx + ang.cos() * 6.0, icy + ang.sin() * 6.0, 1.5, with_alpha(WHITE, al));
            }
            ui.ellipsized_w(&ellipsize(label, sz, r.w - 36.0), sx + 26.0, ty, r.w - 36.0, sz, WHITE, 1, false);
        } else if let Some(ico) = icon {
            icons::draw(ui, ico, sx, cy - 9.0, 18.0, WHITE);
            ui.ellipsized_w(&ellipsize(label, sz, r.w - 36.0), sx + 26.0, ty, r.w - 36.0, sz, WHITE, 1, false);
        } else {
            ui.text_c_sb(&ellipsize(label, sz, r.w - 14.0), cx, ty, sz, WHITE);
        }
    });
    if active {
        ui.hit(action, r);
    }
}

pub fn jidu_pill_rect(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    label: &str,
    icon: Option<Icon>,
    tint: u32,
    accent_fill: bool,
    busy: bool,
    verified: bool,
    enabled: bool,
    action: Action,
) {
    jidu_pill_rect_p(ui, uis, r, label, icon, tint, accent_fill, busy, verified, 1.0, enabled, action);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_pill_rect_p(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    label: &str,
    icon: Option<Icon>,
    tint: u32,
    accent_fill: bool,
    busy: bool,
    verified: bool,
    check_p: f32,
    enabled: bool,
    action: Action,
) {
    let active = enabled && !busy;
    let (sc, pressed) = if active { apply_press(ui, uis, r, 0.96) } else { (1.0, false) };
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, sc, 1.0, |ui| {
        let bg = if !enabled {
            with_alpha(SURFACE2, 0.5)
        } else if verified {
            with_alpha(ROOT_GREEN, 0.20)
        } else if accent_fill {
            with_alpha(tint, 0.16)
        } else {
            SURFACE3
        };
        let rim = if verified {
            with_alpha(ROOT_GREEN, 0.50)
        } else if accent_fill {
            with_alpha(tint, 0.45)
        } else {
            BORDER_HAIR
        };
        ui.rect(r, 10.0, bg);
        ui.stroke(r, 10.0, rim, 0.8);
        if pressed {
            let rp = 0.35 + 0.65 * uis.press_frac(r);
            ui.with_clip(r, |ui| {
                ui.circle(uis.press_pos.0, uis.press_pos.1, (r.w * 0.28).min(34.0) * rp, 0x22FFFFFF);
            });
        }
        let fg = if !enabled {
            INK_DIM
        } else if verified {
            ROOT_GREEN
        } else {
            tint
        };
        let sz = 12.0;
        let has_lead = busy || verified || icon.is_some();
        let tw = text_width(label, sz).min(r.w - if has_lead { 40.0 } else { 18.0 });
        let tot = tw + if has_lead { 21.0 } else { 0.0 };
        let sx = (cx - tot * 0.5).max(r.x + 8.0);
        let ty = r.y + (r.h - sz * 1.28) * 0.5;
        if busy {
            let icx = sx + 7.0;
            let a0 = uis.time * 6.0;
            for k in 0..8 {
                let ang = a0 + k as f32 * std::f32::consts::TAU / 8.0;
                let al = 0.2 + 0.8 * (k as f32 / 8.0);
                ui.circle(icx + ang.cos() * 5.2, cy + ang.sin() * 5.2, 1.3, with_alpha(tint, al));
            }
            ui.ellipsized_w(label, sx + 21.0, ty, (r.right() - 8.0 - (sx + 21.0)).max(8.0), sz, fg, 1, false);
        } else if verified {
            icons::draw_check_progress(ui, sx, cy - 7.5, 15.0, ROOT_GREEN, check_p);
            ui.ellipsized_w(label, sx + 21.0, ty, (r.right() - 8.0 - (sx + 21.0)).max(8.0), sz, fg, 1, false);
        } else if let Some(ico) = icon {
            icons::draw(ui, ico, sx, cy - 7.5, 15.0, fg);
            ui.ellipsized_w(label, sx + 21.0, ty, (r.right() - 8.0 - (sx + 21.0)).max(8.0), sz, fg, 1, false);
        } else {
            ui.text_c_sb(&ellipsize(label, sz, r.w - 14.0), cx, ty, sz, fg);
        }
    });
    if active {
        ui.hit(action, r);
    }
}

pub fn jidu_pill_width(label: &str, has_icon: bool) -> f32 {
    let tw = text_width(label, 12.0);
    tw + 24.0 + if has_icon { 21.0 } else { 0.0 }
}

pub fn jidu_pill_button(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    label: &str,
    icon: Option<Icon>,
    tint: u32,
    accent_fill: bool,
    busy: bool,
    verified: bool,
    enabled: bool,
    action: Action,
) -> f32 {
    let has_lead = busy || verified || icon.is_some();
    let w = jidu_pill_width(label, has_lead);
    let r = Rect::new(x, y, w, 36.0);
    jidu_pill_rect(ui, uis, r, label, icon, tint, accent_fill, busy, verified, enabled, action);
    w
}

pub fn jidu_icon_button(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    icon: Icon,
    tint: u32,
    spinning: bool,
    show_check: bool,
    enabled: bool,
    action: Action,
) {
    let rot = if spinning { uis.time * std::f32::consts::TAU * 1.1 } else { 0.0 };
    jidu_icon_button_anim(ui, uis, x, y, icon, tint, rot, show_check, 1.0, enabled, action);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_icon_button_p(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    icon: Icon,
    tint: u32,
    spinning: bool,
    show_check: bool,
    check_p: f32,
    enabled: bool,
    action: Action,
) {
    let rot = if spinning { uis.time * std::f32::consts::TAU * 1.1 } else { 0.0 };
    jidu_icon_button_anim(ui, uis, x, y, icon, tint, rot, show_check, check_p, enabled, action);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_icon_button_rot(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    icon: Icon,
    tint: u32,
    rot_rad: f32,
    show_check: bool,
    enabled: bool,
    action: Action,
) {
    jidu_icon_button_anim(ui, uis, x, y, icon, tint, rot_rad, show_check, 1.0, enabled, action);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_icon_button_anim(
    ui: &mut Ui,
    uis: &UiState,
    x: f32,
    y: f32,
    icon: Icon,
    tint: u32,
    rot_rad: f32,
    show_check: bool,
    check_p: f32,
    enabled: bool,
    action: Action,
) {
    let r = Rect::new(x, y, 36.0, 36.0);
    let (sc, _) = if enabled { apply_press(ui, uis, r, 0.91) } else { (1.0, false) };
    let cx = x + 18.0;
    let cy = y + 18.0;
    ui.with_xform(cx, cy, sc, 1.0, |ui| {
        let bg = if show_check {
            with_alpha(ROOT_GREEN, 0.20)
        } else {
            SURFACE3
        };
        let rim = if show_check {
            with_alpha(ROOT_GREEN, 0.50)
        } else {
            BORDER_HAIR
        };
        ui.rect(r, 10.0, bg);
        ui.stroke(r, 10.0, rim, 0.8);
        if show_check {
            icons::draw_check_progress(ui, x + 10.0, y + 10.0, 16.0, ROOT_GREEN, check_p);
        } else {
            icons::draw_rot(ui, icon, x + 9.5, y + 9.5, 17.0, if enabled { tint } else { INK_DIM }, rot_rad);
        }
    });
    if enabled {
        ui.hit(action, r);
    }
}

pub fn jidu_action_tile(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    icon: Icon,
    label: &str,
    badge_color: u32,
    danger: bool,
    busy: bool,
    status_label: Option<&str>,
    enabled: bool,
    action: Action,
) {
    let active = enabled && !busy;
    let (sc, pressed) = if active { apply_press(ui, uis, r, 0.96) } else { (1.0, false) };
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, sc, 1.0, |ui| {
        let bg = if danger { with_alpha(SYSTEM_RED, 0.13) } else { SURFACE2 };
        let rim = if danger { with_alpha(SYSTEM_RED, 0.36) } else { BORDER_HAIR };
        ui.rect(r, 12.0, bg);
        ui.stroke(r, 12.0, rim, 0.8);
        if pressed {
            let rp = 0.35 + 0.65 * uis.press_frac(r);
            ui.with_clip(r, |ui| {
                ui.circle(uis.press_pos.0, uis.press_pos.1, (r.w * 0.3).min(36.0) * rp, 0x20FFFFFF);
            });
        }
        let br = Rect::new(r.x + 10.0, r.y + (r.h - 28.0) * 0.5, 28.0, 28.0);
        ui.rect(br, 8.0, with_alpha(badge_color, if enabled { 1.0 } else { 0.4 }));
        if busy {
            let icx = br.x + 14.0;
            let icy = br.y + 14.0;
            let a0 = uis.time * 6.0;
            for k in 0..8 {
                let ang = a0 + k as f32 * std::f32::consts::TAU / 8.0;
                ui.circle(icx + ang.cos() * 5.0, icy + ang.sin() * 5.0, 1.3, WHITE);
            }
        } else {
            icons::draw(ui, icon, br.x + 6.0, br.y + 6.0, 16.0, WHITE);
        }
        let tx = br.right() + 9.0;
        let tw = (r.right() - tx - 8.0).max(10.0);
        let tc = if !enabled {
            INK_DIM
        } else if danger {
            0xFFFCA5A5
        } else {
            INK_PRIMARY
        };
        if let Some(sub) = status_label {
            ui.ellipsized(label, tx, r.y + 9.0, tw, 12.0, tc);
            ui.ellipsized(sub, tx, r.y + 26.0, tw, 10.0, INK_MUTED);
        } else {
            ui.ellipsized(label, tx, r.y + (r.h - 15.0) * 0.5, tw, 12.0, tc);
        }
    });
    if active {
        ui.hit(action, r);
    }
}

pub fn interactive_row_card<F: FnOnce(&mut Ui, Rect)>(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    selected: bool,
    accent_border: u32,
    bg_color: u32,
    action: Action,
    long_action: Option<Action>,
    f: F,
) {
    interactive_row_card_t(ui, uis, r, if selected { 1.0 } else { 0.0 }, accent_border, bg_color, action, long_action, f);
}

#[allow(clippy::too_many_arguments)]
pub fn interactive_row_card_t<F: FnOnce(&mut Ui, Rect)>(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    sel_t: f32,
    accent_border: u32,
    bg_color: u32,
    action: Action,
    long_action: Option<Action>,
    f: F,
) {
    let st = sel_t.clamp(0.0, 1.0);
    let (sc, pressed) = apply_press(ui, uis, r, 0.97);
    let cx = r.x + r.w * 0.5;
    let cy = r.y + r.h * 0.5;
    ui.with_xform(cx, cy, sc, 1.0, |ui| {
        let bg = mix(bg_color, with_alpha(accent_border, 0.14), st);
        let rim = mix(BORDER_HAIR, with_alpha(accent_border, 0.7), st);
        ui.rect(r, 14.0, bg);
        ui.stroke(r, 14.0, rim, 0.8 + 0.3 * st);
        if pressed {
            let rp = 0.35 + 0.65 * uis.press_frac(r);
            ui.with_clip(r, |ui| {
                ui.circle(uis.press_pos.0, uis.press_pos.1, (r.w * 0.25).min(42.0) * rp, 0x1AFFFFFF);
            });
        }
        f(ui, r.inset(12.0, 12.0));
    });
    if let Some(la) = long_action {
        ui.hit_long(action, la, r);
    } else if action != Action::None {
        ui.hit(action, r);
    }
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
            let c = 0x292F81F7;
            ui.rect(r, 10.0, with_alpha(c, a));
            ui.stroke(r, 10.0, with_alpha(0x732F81F7, a), 0.8);
        }
        BtnKind::Danger => {
            ui.rect(r, 10.0, with_alpha(0x26EF4444, a));
            ui.stroke(r, 10.0, with_alpha(0x73EF4444, a), 0.8);
        }
        BtnKind::Success => {
            ui.rect(r, 10.0, with_alpha(0x2622C55E, a));
            ui.stroke(r, 10.0, with_alpha(0x7322C55E, a), 0.8);
        }
        BtnKind::Amber => {
            ui.rect(r, 10.0, with_alpha(0x26F59E0B, a));
            ui.stroke(r, 10.0, with_alpha(0x73F59E0B, a), 0.8);
        }
        BtnKind::Surface => {
            ui.rect(r, 10.0, with_alpha(SURFACE3, a));
            ui.stroke(r, 10.0, with_alpha(BORDER_HAIR, a), 0.8);
        }
        BtnKind::Ghost => {}
        BtnKind::Console => {
            ui.rect(r, 10.0, with_alpha(CONSOLE, a));
            ui.stroke(r, 10.0, with_alpha(BORDER_HAIR, a), 0.8);
        }
    }
    let size = if r.h >= 42.0 { 14.0 } else { 12.0 };
    let col = match kind {
        BtnKind::Primary => WHITE,
        BtnKind::Danger => SYSTEM_RED,
        BtnKind::Success => ROOT_GREEN,
        BtnKind::Amber => WARM_AMBER,
        BtnKind::Blue => FIBER_BLUE,
        _ => INK_PRIMARY,
    };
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
    let is = size * 0.48;
    icons::draw(ui, icon, x + (size - is) * 0.5, y + (size - is) * 0.5, is, tint);
    ui.hit(action, r);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_field(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    value: &str,
    placeholder: &str,
    id: FieldId,
    is_password: bool,
    leading_search: bool,
) {
    jidu_field_ex(ui, uis, r, value, placeholder, id, is_password, leading_search, false, false);
}

#[allow(clippy::too_many_arguments)]
pub fn jidu_field_ex(
    ui: &mut Ui,
    uis: &UiState,
    r: Rect,
    value: &str,
    placeholder: &str,
    id: FieldId,
    is_password: bool,
    leading_search: bool,
    shaking: bool,
    mono: bool,
) {
    let focused = uis.focus == Some(id);
    let revealed = is_password && uis.reveal_fields.contains(&id);
    ui.rect(r, 11.0, SURFACE2);
    if shaking {
        ui.stroke(r.inset(-1.0, -1.0), 12.0, with_alpha(SYSTEM_RED, 0.24), 1.4);
        ui.stroke(r, 11.0, SYSTEM_RED, 1.2);
    } else if focused {
        ui.stroke(r.inset(-1.0, -1.0), 12.0, with_alpha(FIBER_BLUE, 0.22), 1.4);
        ui.stroke(r, 11.0, FIBER_BLUE, 1.2);
    } else {
        ui.stroke(r, 11.0, BORDER_HAIR, 0.9);
    }
    let mut left_pad = 12.0;
    if leading_search {
        icons::draw(ui, Icon::Search, r.x + 11.0, r.y + (r.h - 16.0) * 0.5, 16.0, INK_DIM);
        left_pad = 34.0;
    }
    let mut right_pad = 12.0;
    if is_password {
        right_pad = 36.0;
    } else if leading_search && !value.is_empty() {
        right_pad = 34.0;
    }
    let size = 14.0;
    let ty = r.y + (r.h - size * 1.28) * 0.5;
    let shown_owned;
    let shown: &str = if is_password && !revealed {
        shown_owned = "•".repeat(value.chars().count());
        &shown_owned
    } else {
        value
    };
    let max_w = (r.w - left_pad - right_pad).max(10.0);
    let tap_w = r.w - if is_password || (leading_search && !value.is_empty()) { 34.0 } else { 0.0 };
    if shown.is_empty() {
        ui.ellipsized(placeholder, r.x + left_pad, ty, max_w, size, INK_DIM);
        if focused && uis.blink_on {
            ui.rect(Rect::new(r.x + left_pad + 1.0, r.y + (r.h - 18.0) * 0.5, 1.6, 18.0), 0.8, FIBER_BLUE);
        }
    } else {
        let w = ui.ellipsized_w(shown, r.x + left_pad, ty, max_w, size, INK_PRIMARY, 0, mono && !(is_password && !revealed));
        if focused && uis.blink_on {
            let cx = (r.x + left_pad + w + 1.5).min(r.right() - right_pad);
            ui.rect(Rect::new(cx, r.y + (r.h - 18.0) * 0.5, 1.6, 18.0), 0.8, FIBER_BLUE);
        }
    }
    ui.hit(Action::Focus(id), Rect::new(r.x, r.y, tap_w, r.h));
    if is_password {
        let er = Rect::new(r.right() - 36.0, r.y + 4.0, 32.0, r.h - 8.0);
        icons::draw(ui, if revealed { Icon::EyeOff } else { Icon::Eye }, er.x + 7.0, er.y + (er.h - 18.0) * 0.5, 18.0, INK_MUTED);
        ui.hit(Action::TogglePasswordReveal(id), er);
    } else if leading_search && !value.is_empty() {
        let cr = Rect::new(r.right() - 34.0, r.y + 4.0, 30.0, r.h - 8.0);
        icons::draw(ui, Icon::Close, cr.x + 7.0, cr.y + (cr.h - 16.0) * 0.5, 16.0, INK_MUTED);
        ui.hit(Action::ClearField(id), cr);
    }
}

pub fn field(
    ui: &mut Ui,
    r: Rect,
    value: &str,
    placeholder: &str,
    focused: bool,
    id: FieldId,
    _mono: bool,
    masked: bool,
    blink: bool,
) {
    ui.rect(r, 11.0, SURFACE2);
    if focused {
        ui.stroke(r.inset(-1.0, -1.0), 12.0, with_alpha(FIBER_BLUE, 0.22), 1.4);
        ui.stroke(r, 11.0, FIBER_BLUE, 1.2);
    } else {
        ui.stroke(r, 11.0, BORDER_HAIR, 0.9);
    }
    let size = 14.0;
    let pad = 12.0;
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
        if focused && blink {
            ui.rect(Rect::new(r.x + pad + 1.0, r.y + (r.h - 18.0) * 0.5, 1.6, 18.0), 0.8, FIBER_BLUE);
        }
    } else {
        let w = ui.ellipsized(shown, r.x + pad, ty, max_w, size, INK_PRIMARY);
        if focused && blink {
            let cx = (r.x + pad + w + 1.5).min(r.right() - pad);
            ui.rect(Rect::new(cx, r.y + (r.h - 18.0) * 0.5, 1.6, 18.0), 0.8, FIBER_BLUE);
        }
    }
    ui.hit(Action::Focus(id), r);
}

pub fn jidu_switch(ui: &mut Ui, x: f32, y: f32, anim_t: f32, enabled: bool) {
    let t = anim_t.clamp(0.0, 1.0);
    let r = Rect::new(x, y, 46.0, 27.0);
    let track = mix(SURFACE3, ROOT_GREEN, t);
    ui.rect(r, 14.0, with_alpha(track, if enabled { 1.0 } else { 0.45 }));
    ui.stroke(r, 14.0, BORDER_STRONG, 0.8);
    let kx = x + 12.5 + 19.0 * t;
    let kr = 10.5 * (0.94 + 0.10 * t);
    ui.circle(kx, y + 13.5, kr, WHITE);
}

pub fn switch(ui: &mut Ui, x: f32, y: f32, on: bool) {
    jidu_switch(ui, x, y, if on { 1.0 } else { 0.0 }, true);
}

pub fn slider(ui: &mut Ui, r: Rect, frac: f32, color: u32, enabled: bool) {
    let f = frac.clamp(0.05, 1.0);
    let cy = r.y + r.h * 0.5;
    let track = Rect::new(r.x, cy - 4.0, r.w, 8.0);
    ui.rect(track, 4.0, with_alpha(SURFACE3, if enabled { 1.0 } else { 0.5 }));
    let fill = Rect::new(r.x, cy - 4.0, r.w * f, 8.0);
    ui.rect(fill, 4.0, with_alpha(color, if enabled { 1.0 } else { 0.4 }));
    let kx = r.x + 10.0 + (r.w - 20.0).max(1.0) * f;
    ui.circle(kx, cy, 10.0, WHITE);
    ui.circle(kx, cy, 7.6, WHITE);
    ui.rect(Rect::new(kx - 10.0, cy - 10.0, 20.0, 20.0), 10.0, 0x00000000);
    ui.stroke(Rect::new(kx - 10.0, cy - 10.0, 20.0, 20.0), 10.0, with_alpha(color, if enabled { 1.0 } else { 0.4 }), 2.0);
}

pub fn progress(ui: &mut Ui, r: Rect, frac: f32, color: u32) {
    ui.rect(r, r.h * 0.5, SURFACE3);
    let f = frac.clamp(0.0, 1.0);
    if f > 0.0 {
        let w = (r.w * f).max(r.h);
        ui.rect(Rect::new(r.x, r.y, w, r.h), r.h * 0.5, color);
    }
}

pub fn jidu_status_badge(ui: &mut Ui, x: f32, y: f32, text: &str, color: u32, breathing: bool, time: f32) -> f32 {
    let size = 10.0;
    let tw = text_width(text, size);
    let dot_w = if breathing { 18.0 } else { 0.0 };
    let w = (tw + 16.0 + dot_w).max(38.0);
    let r = Rect::new(x, y, w, 22.0);
    ui.rect(r, 8.0, with_alpha(color, 0.16));
    ui.stroke(r, 8.0, with_alpha(color, 0.35), 0.7);
    if breathing {
        icons::draw_pulse_dot(ui, x + 13.0, y + 11.0, color, true, time);
        ui.text_sb(text, x + 23.0, y + 5.0, size, color);
    } else {
        ui.text_c_sb(text, x + w * 0.5, y + 5.0, size, color);
    }
    w
}

pub fn badge(ui: &mut Ui, x: f32, y: f32, text: &str, color: u32, filled: bool) -> f32 {
    let size = 10.0;
    let tw = text_width(text, size);
    let w = (tw + 16.0).max(40.0);
    let r = Rect::new(x, y, w, 22.0);
    if filled {
        ui.rect(r, 8.0, with_alpha(color, 0.16));
        ui.stroke(r, 8.0, with_alpha(color, 0.35), 0.7);
    } else {
        ui.rect(r, 8.0, with_alpha(color, 0.14));
    }
    ui.text_c(text, x + w * 0.5, y + 5.0, size, color);
    w
}

pub fn pill(ui: &mut Ui, x: f32, y: f32, h: f32, text: &str, selected: bool, action: Action) -> f32 {
    let size = 12.0;
    let tw = text_width(text, size);
    let w = tw + 24.0;
    let r = Rect::new(x, y, w, h);
    if selected {
        ui.rect(r, 10.0, with_alpha(FIBER_BLUE, 0.16));
        ui.stroke(r, 10.0, with_alpha(FIBER_BLUE, 0.45), 0.8);
    } else {
        ui.rect(r, 10.0, SURFACE3);
        ui.stroke(r, 10.0, BORDER_HAIR, 0.8);
    }
    ui.text_c(text, x + w * 0.5, y + (h - size * 1.28) * 0.5, size, if selected { FIBER_BLUE } else { INK_MUTED });
    ui.hit(action, r);
    w
}

pub fn live_area_chart(
    ui: &mut Ui,
    r: Rect,
    values: &[f32],
    accent: u32,
    is_live: bool,
    max_hint: Option<f32>,
    time: f32,
) {
    if r.w < 6.0 || r.h < 6.0 {
        return;
    }
    let pad = 4.0;
    let usable_h = (r.h - pad * 2.0).max(4.0);
    let g1 = r.y + pad + usable_h * 0.33;
    let g2 = r.y + pad + usable_h * 0.66;
    ui.rect(Rect::new(r.x, g1, r.w, 0.8), 0.0, 0x10FFFFFF);
    ui.rect(Rect::new(r.x, g2, r.w, 0.8), 0.0, 0x10FFFFFF);

    let count = 18usize;
    let step_x = r.w / (count - 1) as f32;
    let start_slot = count.saturating_sub(values.len());
    let norm_max = max_hint.unwrap_or(1.0).max(0.001);
    let sample = |slot: usize| -> f32 {
        if slot >= start_slot && (slot - start_slot) < values.len() {
            (values[slot - start_slot] / norm_max).clamp(0.0, 1.0)
        } else {
            0.0
        }
    };
    let mut pts = [(0.0f32, 0.0f32); 18];
    for (i, pt) in pts.iter_mut().enumerate() {
        let v = sample(i);
        *pt = (r.x + i as f32 * step_x, r.y + pad + usable_h * (1.0 - v));
    }
    let base_y = r.y + r.h;
    if values.is_empty() || pts.windows(2).all(|w| (w[0].1 - w[1].1).abs() < 0.05) {
        let fy = pts[0].1;
        let fill_h = (base_y - fy).max(0.0);
        if fill_h > 0.5 {
            ui.grad(Rect::new(r.x, fy, r.w, fill_h), 0.0, with_alpha(accent, 0.24), with_alpha(accent, 0.01));
        }
        ui.rect(Rect::new(r.x, fy - 1.0, r.w, 2.0), 1.0, accent);
    } else {
        let sub = 2usize;
        let mut prev = pts[0];
        let strip_w = (step_x / sub as f32) + 0.7;
        for i in 1..count {
            let p0 = pts[i - 1];
            let p1 = pts[i];
            if (p0.1 - p1.1).abs() < 0.05 {
                let col_h = (base_y - p0.1).max(0.0);
                if col_h > 0.5 {
                    ui.grad(Rect::new(p0.0, p0.1, (p1.0 - p0.0).max(0.5), col_h), 0.0, with_alpha(accent, 0.24), with_alpha(accent, 0.01));
                }
                ui.rect(Rect::new(p0.0, p0.1 - 1.0, (p1.0 - p0.0).max(0.5), 2.0), 1.0, accent);
                prev = p1;
                continue;
            }
            let mid_x = (p0.0 + p1.0) * 0.5;
            for s in 1..=sub {
                let t = s as f32 / sub as f32;
                let mt = 1.0 - t;
                let cx = mt * mt * mt * p0.0
                    + 3.0 * mt * mt * t * mid_x
                    + 3.0 * mt * t * t * mid_x
                    + t * t * t * p1.0;
                let cy = mt * mt * mt * p0.1
                    + 3.0 * mt * mt * t * p0.1
                    + 3.0 * mt * t * t * p1.1
                    + t * t * t * p1.1;
                let col_h = (base_y - cy).max(0.0);
                if col_h > 0.5 {
                    ui.grad(
                        Rect::new(cx - strip_w * 0.5, cy, strip_w, col_h),
                        0.0,
                        with_alpha(accent, 0.24),
                        with_alpha(accent, 0.01),
                    );
                }
                ui.line(prev.0, prev.1, cx, cy, 2.0, accent);
                prev = (cx, cy);
            }
        }
    }
    if !values.is_empty() {
        let last_v = sample(count - 1);
        let ex = r.right() - 1.5;
        let ey = r.y + pad + usable_h * (1.0 - last_v);
        if is_live {
            let phase = (time / 1.3).fract();
            let halo_r = 4.5 * (1.0 + phase * 1.2);
            let halo_a = 0.55 * (1.0 - phase);
            ui.circle(ex, ey, halo_r, with_alpha(accent, halo_a));
        }
        ui.circle(ex, ey, 3.3, accent);
        ui.circle(ex, ey, 2.0, WHITE);
    }
}

pub fn line_chart(ui: &mut Ui, r: Rect, values: &[f32], color: u32, max_hint: Option<f32>) {
    live_area_chart(ui, r, values, color, true, max_hint, 0.0);
}

pub fn pill_tint(ui: &mut Ui, x: f32, y: f32, h: f32, text: &str, selected: bool, color: u32, action: Action) -> f32 {
    let size = 12.0;
    let tw = text_width(text, size);
    let w = tw + 24.0;
    let r = Rect::new(x, y, w, h);
    if selected {
        ui.rect(r, 10.0, with_alpha(color, 0.16));
        ui.stroke(r, 10.0, with_alpha(color, 0.45), 0.8);
    } else {
        ui.rect(r, 10.0, SURFACE3);
        ui.stroke(r, 10.0, BORDER_HAIR, 0.8);
    }
    ui.text_c(text, x + w * 0.5, y + (h - size * 1.28) * 0.5, size, if selected { color } else { INK_MUTED });
    ui.hit(action, r);
    w
}
