use super::action::{Action, FieldId};
use ab_glyph::{Font, FontRef, PxScale, ScaleFont};
use std::sync::OnceLock;

pub const BG_ROOT: u32 = 0xFF08090C;
pub const SURFACE1: u32 = 0xFF101218;
pub const SURFACE2: u32 = 0xFF161922;
pub const SURFACE3: u32 = 0xFF1E222E;
pub const CONSOLE: u32 = 0xFF090B10;
pub const BORDER_HAIR: u32 = 0x18FFFFFF;
pub const BORDER_STRONG: u32 = 0x2EFFFFFF;
pub const RIM_TOP: u32 = 0x32FFFFFF;
pub const RIM_BOTTOM: u32 = 0x0EFFFFFF;
pub const FIBER_BLUE: u32 = 0xFF2F81F7;
pub const SIGNAL_CYAN: u32 = 0xFF38BDF8;
pub const ROOT_GREEN: u32 = 0xFF22C55E;
pub const WARM_AMBER: u32 = 0xFFF59E0B;
pub const SYSTEM_RED: u32 = 0xFFEF4444;
pub const INDIGO: u32 = 0xFF6366F1;
pub const VIOLET: u32 = 0xFF8B5CF6;
pub const INK_PRIMARY: u32 = 0xFFF4F6FB;
pub const INK_MUTED: u32 = 0xFF9EA6BA;
pub const INK_DIM: u32 = 0xFF646C82;
pub const WHITE: u32 = 0xFFFFFFFF;

pub const FONT_BYTES: &[u8] = include_bytes!("../../assets/sf.otf");

pub fn font() -> &'static FontRef<'static> {
    static F: OnceLock<FontRef<'static>> = OnceLock::new();
    F.get_or_init(|| FontRef::try_from_slice(FONT_BYTES).expect("embedded sf.otf"))
}

fn ascii_advances() -> &'static [f32; 95] {
    static A: OnceLock<[f32; 95]> = OnceLock::new();
    A.get_or_init(|| {
        let f = font();
        let sf = f.as_scaled(PxScale::from(100.0));
        let mut t = [0.0f32; 95];
        for i in 0..95 {
            let ch = (i as u8 + b' ') as char;
            t[i] = sf.h_advance(f.glyph_id(ch)) * 0.01;
        }
        t
    })
}

#[inline]
fn char_advance(f: &FontRef<'static>, size: f32, c: char) -> f32 {
    let code = c as u32;
    if (32..=126).contains(&code) {
        ascii_advances()[(code - 32) as usize] * size
    } else {
        f.as_scaled(PxScale::from(size)).h_advance(f.glyph_id(c))
    }
}

pub fn text_width_styled(text: &str, size: f32, mono: bool) -> f32 {
    if mono {
        return text.chars().filter(|&c| c != '\n' && c != '\r').count() as f32 * size * 0.58;
    }
    let f = font();
    let tbl = ascii_advances();
    let mut sum = 0.0f32;
    for c in text.chars() {
        let code = c as u32;
        if (32..=126).contains(&code) {
            sum += tbl[(code - 32) as usize] * size;
        } else {
            sum += f.as_scaled(PxScale::from(size)).h_advance(f.glyph_id(c));
        }
    }
    sum
}

pub fn text_width(text: &str, size: f32) -> f32 {
    text_width_styled(text, size, false)
}

pub fn ellipsize_styled(text: &str, size: f32, max_w: f32, mono: bool) -> String {
    if text_width_styled(text, size, mono) <= max_w {
        return text.to_string();
    }
    let f = font();
    let dw = if mono { size * 0.58 } else { char_advance(f, size, '…') };
    let mut out = String::with_capacity(text.len().min(64));
    let mut w = 0.0f32;
    for c in text.chars() {
        let cw = if mono { size * 0.58 } else { char_advance(f, size, c) };
        if w + cw + dw > max_w {
            break;
        }
        out.push(c);
        w += cw;
    }
    out.push('…');
    out
}

pub fn ellipsize(text: &str, size: f32, max_w: f32) -> String {
    ellipsize_styled(text, size, max_w, false)
}

pub fn wrap_text(text: &str, size: f32, max_w: f32) -> Vec<String> {
    let f = font();
    let space = char_advance(f, size, ' ');
    let mut lines = Vec::new();
    for raw in text.split('\n') {
        if raw.is_empty() {
            lines.push(String::new());
            continue;
        }
        let mut cur = String::new();
        let mut cur_w = 0.0f32;
        for word in raw.split(' ') {
            let ww = text_width(word, size);
            let sep = if cur.is_empty() { 0.0 } else { space };
            if !cur.is_empty() && cur_w + sep + ww > max_w {
                lines.push(std::mem::take(&mut cur));
                cur_w = 0.0;
            }
            if ww > max_w && cur.is_empty() {
                let mut chunk = String::new();
                let mut cw = 0.0f32;
                for ch in word.chars() {
                    let chw = char_advance(f, size, ch);
                    if cw + chw > max_w && !chunk.is_empty() {
                        lines.push(std::mem::take(&mut chunk));
                        cw = 0.0;
                    }
                    chunk.push(ch);
                    cw += chw;
                }
                cur = chunk;
                cur_w = cw;
                continue;
            }
            if !cur.is_empty() {
                cur.push(' ');
                cur_w += sep;
            }
            cur.push_str(word);
            cur_w += ww;
        }
        lines.push(cur);
    }
    lines
}

pub fn with_alpha(color: u32, alpha: f32) -> u32 {
    let a = ((color >> 24) & 0xFF) as f32 * alpha.clamp(0.0, 1.0);
    (color & 0x00FF_FFFF) | (((a as u32).min(255)) << 24)
}

pub fn mix(c1: u32, c2: u32, t: f32) -> u32 {
    let t = t.clamp(0.0, 1.0);
    let ch = |sh: u32| {
        let a = ((c1 >> sh) & 0xFF) as f32;
        let b = ((c2 >> sh) & 0xFF) as f32;
        ((a + (b - a) * t) as u32) & 0xFF
    };
    (ch(24) << 24) | (ch(16) << 16) | (ch(8) << 8) | ch(0)
}

#[derive(Clone, Copy, Debug, Default, PartialEq)]
pub struct Rect {
    pub x: f32,
    pub y: f32,
    pub w: f32,
    pub h: f32,
}

impl Rect {
    pub fn new(x: f32, y: f32, w: f32, h: f32) -> Self {
        Self { x, y, w, h }
    }
    pub fn right(&self) -> f32 {
        self.x + self.w
    }
    pub fn bottom(&self) -> f32 {
        self.y + self.h
    }
    pub fn center(&self) -> (f32, f32) {
        (self.x + self.w * 0.5, self.y + self.h * 0.5)
    }
    pub fn inset(&self, dx: f32, dy: f32) -> Self {
        Self {
            x: self.x + dx,
            y: self.y + dy,
            w: (self.w - dx * 2.0).max(0.0),
            h: (self.h - dy * 2.0).max(0.0),
        }
    }
    pub fn contains(&self, px: f32, py: f32) -> bool {
        px >= self.x && px <= self.right() && py >= self.y && py <= self.bottom()
    }
    pub fn intersect(&self, o: &Rect) -> Rect {
        let x = self.x.max(o.x);
        let y = self.y.max(o.y);
        let r = self.right().min(o.right());
        let b = self.bottom().min(o.bottom());
        Rect::new(x, y, (r - x).max(0.0), (b - y).max(0.0))
    }
}

#[derive(Clone, Debug)]
pub enum Draw {
    Rect {
        r: Rect,
        radius: f32,
        rot: f32,
        fill: u32,
        fill2: u32,
        border: u32,
        bw: f32,
        clip: Option<Rect>,
    },
    Circle {
        cx: f32,
        cy: f32,
        r: f32,
        color: u32,
        clip: Option<Rect>,
    },
    Text {
        x: f32,
        y: f32,
        size: f32,
        color: u32,
        text: String,
        align: u8,
        weight: u8,
        mono: bool,
        clip: Option<Rect>,
    },
    Wheel {
        cx: f32,
        cy: f32,
        r: f32,
        hue: f32,
        sat: f32,
        clip: Option<Rect>,
    },
    Icon {
        r: Rect,
        icon: super::icons::Icon,
        color: u32,
        rot: f32,
        clip: Option<Rect>,
    },
    Blur {
        r: Rect,
        radius: f32,
        tint: u32,
        corner: f32,
        fade_bottom: bool,
    },
    Image {
        r: Rect,
        radius: f32,
        name: &'static str,
        clip: Option<Rect>,
    },
}

#[derive(Clone, Debug)]
pub struct Hit {
    pub rect: Rect,
    pub action: Action,
    pub long: Option<Action>,
    pub fg: bool,
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub enum Layer {
    Bg,
    Fg,
}

pub struct Ui {
    pub bg: Vec<Draw>,
    pub fg: Vec<Draw>,
    pub hits: Vec<Hit>,
    pub layer: Layer,
    pub clip: Option<Rect>,
    pub hit_clip: Option<Rect>,
    pub vw: f32,
    pub vh: f32,
    pub top_inset: f32,
    pub bottom_inset: f32,
    pub translate_x: f32,
    pub translate_y: f32,
    pub alpha_mul: f32,
    pub scale_xform: Option<(f32, f32, f32)>,
    pub hits_enabled: bool,
    pub image: Option<(&'static str, Rect, f32)>,
}

impl Ui {
    pub fn new(vw: f32, vh: f32, top_inset: f32, bottom_inset: f32) -> Self {
        Self {
            bg: Vec::new(),
            fg: Vec::new(),
            hits: Vec::new(),
            layer: Layer::Bg,
            clip: None,
            hit_clip: None,
            vw,
            vh,
            top_inset,
            bottom_inset,
            translate_x: 0.0,
            translate_y: 0.0,
            alpha_mul: 1.0,
            scale_xform: None,
            hits_enabled: true,
            image: None,
        }
    }

    fn xf_pt(&self, x: f32, y: f32) -> (f32, f32) {
        let px = x + self.translate_x;
        let py = y + self.translate_y;
        if let Some((ox, oy, s)) = self.scale_xform {
            let wox = ox + self.translate_x;
            let woy = oy + self.translate_y;
            (wox + (px - wox) * s, woy + (py - woy) * s)
        } else {
            (px, py)
        }
    }

    fn xf_rect(&self, r: Rect) -> Rect {
        let (x, y) = self.xf_pt(r.x, r.y);
        if let Some((_, _, s)) = self.scale_xform {
            Rect::new(x, y, r.w * s, r.h * s)
        } else {
            Rect::new(x, y, r.w, r.h)
        }
    }

    fn xf_scale(&self) -> f32 {
        self.scale_xform.map(|v| v.2).unwrap_or(1.0)
    }

    fn xf_col(&self, c: u32) -> u32 {
        if self.alpha_mul >= 0.999 {
            c
        } else {
            with_alpha(c, alpha_of(c) * self.alpha_mul)
        }
    }

    pub fn with_xform<F: FnOnce(&mut Self)>(&mut self, cx: f32, cy: f32, scale: f32, alpha: f32, f: F) {
        let prev_a = self.alpha_mul;
        let prev_s = self.scale_xform;
        self.alpha_mul = (prev_a * alpha).clamp(0.0, 1.0);
        if (scale - 1.0).abs() > 0.0005 {
            self.scale_xform = Some(match prev_s {
                Some((ox, oy, ps)) => {
                    let nx = ox + (cx - ox) * ps;
                    let ny = oy + (cy - oy) * ps;
                    (nx, ny, ps * scale)
                }
                None => (cx, cy, scale),
            });
        }
        f(self);
        self.alpha_mul = prev_a;
        self.scale_xform = prev_s;
    }

    pub fn with_alpha<F: FnOnce(&mut Self)>(&mut self, alpha: f32, f: F) {
        let prev = self.alpha_mul;
        self.alpha_mul = (prev * alpha).clamp(0.0, 1.0);
        f(self);
        self.alpha_mul = prev;
    }

    pub fn bg_mode(&mut self) {
        self.layer = Layer::Bg;
    }

    pub fn fg_mode(&mut self) {
        self.layer = Layer::Fg;
    }

    fn push(&mut self, d: Draw) {
        match self.layer {
            Layer::Bg => self.bg.push(d),
            Layer::Fg => self.fg.push(d),
        }
    }

    fn clip_of(&self) -> Option<Rect> {
        self.clip
    }

    pub fn rect(&mut self, r: Rect, radius: f32, color: u32) {
        let c = self.xf_col(color);
        if r.w <= 0.0 || r.h <= 0.0 || (c >> 24) == 0 {
            return;
        }
        let rr = self.xf_rect(r);
        self.push(Draw::Rect {
            r: rr,
            radius: radius * self.xf_scale(),
            rot: 0.0,
            fill: c,
            fill2: c,
            border: 0,
            bw: 0.0,
            clip: self.clip_of(),
        });
    }

    pub fn rect_rot(&mut self, r: Rect, radius: f32, rot: f32, color: u32) {
        let c = self.xf_col(color);
        if r.w <= 0.0 || r.h <= 0.0 || (c >> 24) == 0 {
            return;
        }
        let rr = self.xf_rect(r);
        self.push(Draw::Rect {
            r: rr,
            radius: radius * self.xf_scale(),
            rot,
            fill: c,
            fill2: c,
            border: 0,
            bw: 0.0,
            clip: self.clip_of(),
        });
    }

    pub fn grad(&mut self, r: Rect, radius: f32, top: u32, bottom: u32) {
        if r.w <= 0.0 || r.h <= 0.0 {
            return;
        }
        let rr = self.xf_rect(r);
        let c1 = self.xf_col(top);
        let c2 = self.xf_col(bottom);
        self.push(Draw::Rect {
            r: rr,
            radius: radius * self.xf_scale(),
            rot: 0.0,
            fill: c1,
            fill2: c2,
            border: 0,
            bw: 0.0,
            clip: self.clip_of(),
        });
    }

    pub fn stroke(&mut self, r: Rect, radius: f32, color: u32, w: f32) {
        let c = self.xf_col(color);
        if r.w <= 0.0 || r.h <= 0.0 || (c >> 24) == 0 {
            return;
        }
        let rr = self.xf_rect(r);
        self.push(Draw::Rect {
            r: rr,
            radius: radius * self.xf_scale(),
            rot: 0.0,
            fill: 0,
            fill2: 0,
            border: c,
            bw: w * self.xf_scale(),
            clip: self.clip_of(),
        });
    }

    pub fn card(&mut self, r: Rect) {
        self.rect(r, 18.0, SURFACE1);
        self.stroke(r, 18.0, BORDER_HAIR, 0.8);
    }

    pub fn circle(&mut self, cx: f32, cy: f32, rad: f32, color: u32) {
        let c = self.xf_col(color);
        if rad <= 0.0 || (c >> 24) == 0 {
            return;
        }
        let (x, y) = self.xf_pt(cx, cy);
        self.push(Draw::Circle {
            cx: x,
            cy: y,
            r: rad * self.xf_scale(),
            color: c,
            clip: self.clip_of(),
        });
    }

    pub fn line(&mut self, x1: f32, y1: f32, x2: f32, y2: f32, w: f32, color: u32) {
        let c = self.xf_col(color);
        if (c >> 24) == 0 {
            return;
        }
        let dx = x2 - x1;
        let dy = y2 - y1;
        let len = (dx * dx + dy * dy).sqrt();
        if len <= 0.01 || w <= 0.0 {
            return;
        }
        let cx = (x1 + x2) * 0.5;
        let cy = (y1 + y2) * 0.5;
        let r = Rect::new(cx - len * 0.5, cy - w * 0.5, len, w);
        let rot = dy.atan2(dx);
        let rr = self.xf_rect(r);
        self.push(Draw::Rect {
            r: rr,
            radius: w * 0.5 * self.xf_scale(),
            rot,
            fill: c,
            fill2: c,
            border: 0,
            bw: 0.0,
            clip: self.clip_of(),
        });
    }

    pub fn text_styled(&mut self, text: &str, x: f32, y: f32, size: f32, color: u32, align: u8, weight: u8, mono: bool) -> f32 {
        let w = text_width_styled(text, size, mono);
        let c = self.xf_col(color);
        if text.is_empty() || (c >> 24) == 0 {
            return w;
        }
        let (px, py) = self.xf_pt(x, y);
        self.push(Draw::Text {
            x: px,
            y: py,
            size: size * self.xf_scale(),
            color: c,
            text: text.to_string(),
            align,
            weight,
            mono,
            clip: self.clip_of(),
        });
        w
    }

    pub fn text(&mut self, text: &str, x: f32, y: f32, size: f32, color: u32) -> f32 {
        self.text_styled(text, x, y, size, color, 0, 0, false)
    }

    pub fn text_sb(&mut self, text: &str, x: f32, y: f32, size: f32, color: u32) -> f32 {
        self.text_styled(text, x, y, size, color, 0, 1, false)
    }

    pub fn text_b(&mut self, text: &str, x: f32, y: f32, size: f32, color: u32) -> f32 {
        self.text_styled(text, x, y, size, color, 0, 2, false)
    }

    pub fn text_mono(&mut self, text: &str, x: f32, y: f32, size: f32, color: u32) -> f32 {
        self.text_styled(text, x, y, size, color, 0, 0, true)
    }

    pub fn text_c(&mut self, text: &str, cx: f32, y: f32, size: f32, color: u32) {
        self.text_styled(text, cx, y, size, color, 1, 0, false);
    }

    pub fn text_c_sb(&mut self, text: &str, cx: f32, y: f32, size: f32, color: u32) {
        self.text_styled(text, cx, y, size, color, 1, 1, false);
    }

    pub fn text_r(&mut self, text: &str, rx: f32, y: f32, size: f32, color: u32) {
        self.text_styled(text, rx, y, size, color, 2, 0, false);
    }

    pub fn text_r_sb(&mut self, text: &str, rx: f32, y: f32, size: f32, color: u32) {
        self.text_styled(text, rx, y, size, color, 2, 1, false);
    }

    pub fn text_r_mono(&mut self, text: &str, rx: f32, y: f32, size: f32, color: u32) {
        self.text_styled(text, rx, y, size, color, 2, 0, true);
    }

    pub fn para(&mut self, text: &str, x: f32, y: f32, max_w: f32, size: f32, lh: f32, color: u32) -> f32 {
        let lines = wrap_text(text, size, max_w);
        let mut cy = y;
        for l in &lines {
            self.text(l, x, cy, size, color);
            cy += lh;
        }
        lines.len() as f32 * lh
    }

    pub fn wheel(&mut self, cx: f32, cy: f32, r: f32, hue: f32, sat: f32) {
        let (px, py) = self.xf_pt(cx, cy);
        self.push(Draw::Wheel {
            cx: px,
            cy: py,
            r: r * self.xf_scale(),
            hue,
            sat,
            clip: self.clip_of(),
        });
    }

    pub fn icon_rot(&mut self, icon: super::icons::Icon, r: Rect, color: u32, rot: f32) {
        let c = self.xf_col(color);
        if r.w <= 0.0 || r.h <= 0.0 || (c >> 24) == 0 {
            return;
        }
        let rr = self.xf_rect(r);
        self.push(Draw::Icon {
            r: rr,
            icon,
            color: c,
            rot,
            clip: self.clip_of(),
        });
    }

    pub fn blur(&mut self, r: Rect, radius: f32, tint: u32) {
        self.blur_shaped(r, radius, tint, 0.0, false);
    }

    pub fn blur_shaped(&mut self, r: Rect, radius: f32, tint: u32, corner: f32, fade_bottom: bool) {
        if r.w <= 0.0 || r.h <= 0.0 {
            return;
        }
        let rr = self.xf_rect(r);
        self.push(Draw::Blur {
            r: rr,
            radius,
            tint: self.xf_col(tint),
            corner: corner * self.xf_scale(),
            fade_bottom,
        });
    }

    pub fn hit(&mut self, action: Action, r: Rect) {
        if !self.hits_enabled {
            return;
        }
        let rr = Rect::new(r.x + self.translate_x, r.y + self.translate_y, r.w, r.h);
        if let Some(hc) = self.hit_clip {
            if !hc.contains(rr.x + rr.w * 0.5, rr.y + rr.h * 0.5) {
                return;
            }
        }
        self.hits.push(Hit {
            rect: rr,
            action,
            long: None,
            fg: self.layer == Layer::Fg,
        });
    }

    pub fn hit_long(&mut self, action: Action, long: Action, r: Rect) {
        if !self.hits_enabled {
            return;
        }
        let rr = Rect::new(r.x + self.translate_x, r.y + self.translate_y, r.w, r.h);
        if let Some(hc) = self.hit_clip {
            if !hc.contains(rr.x + rr.w * 0.5, rr.y + rr.h * 0.5) {
                return;
            }
        }
        self.hits.push(Hit {
            rect: rr,
            action,
            long: Some(long),
            fg: self.layer == Layer::Fg,
        });
    }

    pub fn hit_if(&mut self, cond: bool, action: Action, r: Rect) {
        if cond {
            self.hit(action, r);
        }
    }

    pub fn with_hit_clip<F: FnOnce(&mut Self)>(&mut self, rect: Rect, f: F) {
        let prev = self.hit_clip;
        let rr = self.xf_rect(rect);
        self.hit_clip = Some(match prev {
            Some(p) => p.intersect(&rr),
            None => rr,
        });
        f(self);
        self.hit_clip = prev;
    }

    pub fn with_clip<F: FnOnce(&mut Self)>(&mut self, rect: Rect, f: F) {
        let prev = self.clip;
        let rr = self.xf_rect(rect);
        self.clip = Some(match prev {
            Some(p) => p.intersect(&rr),
            None => rr,
        });
        f(self);
        self.clip = prev;
    }

    pub fn ellipsized(&mut self, text: &str, x: f32, y: f32, max_w: f32, size: f32, color: u32) -> f32 {
        let s = ellipsize(text, size, max_w.max(0.0));
        self.text(&s, x, y, size, color)
    }

    pub fn ellipsized_w(&mut self, text: &str, x: f32, y: f32, max_w: f32, size: f32, color: u32, weight: u8, mono: bool) -> f32 {
        let s = ellipsize_styled(text, size, max_w.max(0.0), mono);
        self.text_styled(&s, x, y, size, color, 0, weight, mono)
    }

    pub fn ellipsized_r(&mut self, text: &str, rx: f32, y: f32, max_w: f32, size: f32, color: u32) {
        let s = ellipsize(text, size, max_w.max(0.0));
        self.text_r(&s, rx, y, size, color);
    }

    pub fn is_focused(&self, focused: Option<FieldId>, id: FieldId) -> bool {
        focused == Some(id)
    }
}

pub fn alpha_of(color: u32) -> f32 {
    ((color >> 24) & 0xFF) as f32 / 255.0
}
