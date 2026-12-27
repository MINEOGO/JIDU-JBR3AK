use std::f32::consts::TAU;

struct Parser<'a> {
    b: &'a [u8],
    pos: usize,
}

impl<'a> Parser<'a> {
    fn new(s: &'a str) -> Self {
        Self {
            b: s.as_bytes(),
            pos: 0,
        }
    }

    fn skip_sep(&mut self) {
        while self.pos < self.b.len() {
            let c = self.b[self.pos];
            if c == b' ' || c == b'\t' || c == b'\n' || c == b'\r' || c == b',' {
                self.pos += 1;
            } else {
                break;
            }
        }
    }

    fn peek(&mut self) -> Option<u8> {
        self.skip_sep();
        self.b.get(self.pos).copied()
    }

    fn has_num(&mut self) -> bool {
        match self.peek() {
            Some(b'0'..=b'9' | b'+' | b'-' | b'.') => true,
            _ => false,
        }
    }

    fn next_cmd(&mut self) -> Option<u8> {
        let c = self.peek()?;
        if c.is_ascii_alphabetic() {
            self.pos += 1;
            Some(c)
        } else {
            None
        }
    }

    fn next_num(&mut self) -> Option<f32> {
        self.skip_sep();
        let start = self.pos;
        if self.pos >= self.b.len() {
            return None;
        }
        if matches!(self.b[self.pos], b'+' | b'-') {
            self.pos += 1;
        }
        let mut digits = false;
        while self.pos < self.b.len() && self.b[self.pos].is_ascii_digit() {
            self.pos += 1;
            digits = true;
        }
        if self.pos < self.b.len() && self.b[self.pos] == b'.' {
            self.pos += 1;
            while self.pos < self.b.len() && self.b[self.pos].is_ascii_digit() {
                self.pos += 1;
                digits = true;
            }
        }
        if !digits {
            self.pos = start;
            return None;
        }
        if self.pos < self.b.len() && matches!(self.b[self.pos], b'e' | b'E') {
            let save = self.pos;
            self.pos += 1;
            if self.pos < self.b.len() && matches!(self.b[self.pos], b'+' | b'-') {
                self.pos += 1;
            }
            let mut exp_digits = false;
            while self.pos < self.b.len() && self.b[self.pos].is_ascii_digit() {
                self.pos += 1;
                exp_digits = true;
            }
            if !exp_digits {
                self.pos = save;
            }
        }
        std::str::from_utf8(&self.b[start..self.pos])
            .ok()
            .and_then(|s| s.parse::<f32>().ok())
    }

    fn next_flag(&mut self) -> Option<bool> {
        self.skip_sep();
        let c = self.b.get(self.pos).copied()?;
        if c == b'0' || c == b'1' {
            self.pos += 1;
            Some(c == b'1')
        } else {
            None
        }
    }
}

fn push_seg(edges: &mut Vec<(f32, f32, f32, f32)>, a: (f32, f32), b: (f32, f32)) {
    if (a.1 - b.1).abs() > 1e-5 {
        edges.push((a.0, a.1, b.0, b.1));
    }
}

fn flatten_cubic(
    edges: &mut Vec<(f32, f32, f32, f32)>,
    p0: (f32, f32),
    p1: (f32, f32),
    p2: (f32, f32),
    p3: (f32, f32),
    scale: f32,
) {
    let chord = ((p3.0 - p0.0).hypot(p3.1 - p0.1) * scale).max(1.0);
    let len = (((p1.0 - p0.0).hypot(p1.1 - p0.1)
        + (p2.0 - p1.0).hypot(p2.1 - p1.1)
        + (p3.0 - p2.0).hypot(p3.1 - p2.1))
        * scale)
        .max(chord);
    let steps = ((len * 0.5).ceil() as usize).clamp(4, 24);
    let mut prev = p0;
    for i in 1..=steps {
        let t = i as f32 / steps as f32;
        let u = 1.0 - t;
        let x = u * u * u * p0.0 + 3.0 * u * u * t * p1.0 + 3.0 * u * t * t * p2.0 + t * t * t * p3.0;
        let y = u * u * u * p0.1 + 3.0 * u * u * t * p1.1 + 3.0 * u * t * t * p2.1 + t * t * t * p3.1;
        let cur = (x, y);
        push_seg(edges, prev, cur);
        prev = cur;
    }
}

fn flatten_quad(
    edges: &mut Vec<(f32, f32, f32, f32)>,
    p0: (f32, f32),
    p1: (f32, f32),
    p2: (f32, f32),
    scale: f32,
) {
    let len = (((p1.0 - p0.0).hypot(p1.1 - p0.1) + (p2.0 - p1.0).hypot(p2.1 - p1.1)) * scale).max(1.0);
    let steps = ((len * 0.5).ceil() as usize).clamp(4, 20);
    let mut prev = p0;
    for i in 1..=steps {
        let t = i as f32 / steps as f32;
        let u = 1.0 - t;
        let x = u * u * p0.0 + 2.0 * u * t * p1.0 + t * t * p2.0;
        let y = u * u * p0.1 + 2.0 * u * t * p1.1 + t * t * p2.1;
        let cur = (x, y);
        push_seg(edges, prev, cur);
        prev = cur;
    }
}

fn vec_angle(ux: f32, uy: f32, vx: f32, vy: f32) -> f32 {
    let len = ((ux * ux + uy * uy) * (vx * vx + vy * vy)).sqrt();
    if len < 1e-9 {
        return 0.0;
    }
    let cos_v = ((ux * vx + uy * vy) / len).clamp(-1.0, 1.0);
    let ang = cos_v.acos();
    if ux * vy - uy * vx < 0.0 {
        -ang
    } else {
        ang
    }
}

fn flatten_arc(
    edges: &mut Vec<(f32, f32, f32, f32)>,
    p1: (f32, f32),
    mut rx: f32,
    mut ry: f32,
    rot_deg: f32,
    large_arc: bool,
    sweep: bool,
    p2: (f32, f32),
    scale: f32,
) {
    if (p1.0 - p2.0).abs() < 1e-5 && (p1.1 - p2.1).abs() < 1e-5 {
        return;
    }
    rx = rx.abs();
    ry = ry.abs();
    if rx < 1e-5 || ry < 1e-5 {
        push_seg(edges, p1, p2);
        return;
    }
    let phi = rot_deg.to_radians();
    let cp = phi.cos();
    let sp = phi.sin();
    let dx2 = (p1.0 - p2.0) * 0.5;
    let dy2 = (p1.1 - p2.1) * 0.5;
    let x1p = cp * dx2 + sp * dy2;
    let y1p = -sp * dx2 + cp * dy2;
    let lam = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry);
    if lam > 1.0 {
        let s = lam.sqrt();
        rx *= s;
        ry *= s;
    }
    let rx2 = rx * rx;
    let ry2 = ry * ry;
    let num = (rx2 * ry2 - rx2 * y1p * y1p - ry2 * x1p * x1p).max(0.0);
    let den = rx2 * y1p * y1p + ry2 * x1p * x1p;
    let mut coef = if den > 1e-9 { (num / den).sqrt() } else { 0.0 };
    if large_arc == sweep {
        coef = -coef;
    }
    let cxp = coef * (rx * y1p / ry);
    let cyp = coef * -(ry * x1p / rx);
    let cx = cp * cxp - sp * cyp + (p1.0 + p2.0) * 0.5;
    let cy = sp * cxp + cp * cyp + (p1.1 + p2.1) * 0.5;
    let theta1 = vec_angle(1.0, 0.0, (x1p - cxp) / rx, (y1p - cyp) / ry);
    let mut dtheta = vec_angle(
        (x1p - cxp) / rx,
        (y1p - cyp) / ry,
        (-x1p - cxp) / rx,
        (-y1p - cyp) / ry,
    );
    if !sweep && dtheta > 0.0 {
        dtheta -= TAU;
    } else if sweep && dtheta < 0.0 {
        dtheta += TAU;
    }
    let arc_len = dtheta.abs() * rx.max(ry) * scale;
    let steps = ((arc_len * 0.6).ceil() as usize).clamp(6, 48);
    let mut prev = p1;
    for i in 1..=steps {
        let th = theta1 + dtheta * (i as f32 / steps as f32);
        let ex = rx * th.cos();
        let ey = ry * th.sin();
        let px = cp * ex - sp * ey + cx;
        let py = sp * ex + cp * ey + cy;
        let cur = (px, py);
        push_seg(edges, prev, cur);
        prev = cur;
    }
}

fn parse_edges(svg: &str, px: u32) -> Vec<(f32, f32, f32, f32)> {
    let mut p = Parser::new(svg);
    let mut edges = Vec::new();
    let scale = px as f32 / 24.0;
    let mut cur = (0.0f32, 0.0f32);
    let mut start = (0.0f32, 0.0f32);
    let mut last_ctrl_c = (0.0f32, 0.0f32);
    let mut last_ctrl_q = (0.0f32, 0.0f32);
    let mut last_cmd = 0u8;
    while p.peek().is_some() {
        let cmd = match p.next_cmd() {
            Some(c) => c,
            None => match last_cmd {
                b'M' => b'L',
                b'm' => b'l',
                0 => break,
                c => c,
            },
        };
        let rel = cmd.is_ascii_lowercase();
        let uc = cmd.to_ascii_uppercase();
        match uc {
            b'M' => {
                let (Some(mut x), Some(mut y)) = (p.next_num(), p.next_num()) else {
                    break;
                };
                if rel {
                    x += cur.0;
                    y += cur.1;
                }
                cur = (x, y);
                start = cur;
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            b'L' => {
                let (Some(mut x), Some(mut y)) = (p.next_num(), p.next_num()) else {
                    break;
                };
                if rel {
                    x += cur.0;
                    y += cur.1;
                }
                push_seg(&mut edges, cur, (x, y));
                cur = (x, y);
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            b'H' => {
                let Some(mut x) = p.next_num() else {
                    break;
                };
                if rel {
                    x += cur.0;
                }
                push_seg(&mut edges, cur, (x, cur.1));
                cur.0 = x;
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            b'V' => {
                let Some(mut y) = p.next_num() else {
                    break;
                };
                if rel {
                    y += cur.1;
                }
                push_seg(&mut edges, cur, (cur.0, y));
                cur.1 = y;
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            b'C' => {
                let (Some(mut x1), Some(mut y1), Some(mut x2), Some(mut y2), Some(mut x), Some(mut y)) = (
                    p.next_num(),
                    p.next_num(),
                    p.next_num(),
                    p.next_num(),
                    p.next_num(),
                    p.next_num(),
                ) else {
                    break;
                };
                if rel {
                    x1 += cur.0;
                    y1 += cur.1;
                    x2 += cur.0;
                    y2 += cur.1;
                    x += cur.0;
                    y += cur.1;
                }
                flatten_cubic(&mut edges, cur, (x1, y1), (x2, y2), (x, y), scale);
                last_ctrl_c = (x2, y2);
                cur = (x, y);
                last_ctrl_q = cur;
            }
            b'S' => {
                let (Some(mut x2), Some(mut y2), Some(mut x), Some(mut y)) =
                    (p.next_num(), p.next_num(), p.next_num(), p.next_num())
                else {
                    break;
                };
                let (x1, y1) = if matches!(last_cmd, b'C' | b'c' | b'S' | b's') {
                    (2.0 * cur.0 - last_ctrl_c.0, 2.0 * cur.1 - last_ctrl_c.1)
                } else {
                    cur
                };
                if rel {
                    x2 += cur.0;
                    y2 += cur.1;
                    x += cur.0;
                    y += cur.1;
                }
                flatten_cubic(&mut edges, cur, (x1, y1), (x2, y2), (x, y), scale);
                last_ctrl_c = (x2, y2);
                cur = (x, y);
                last_ctrl_q = cur;
            }
            b'Q' => {
                let (Some(mut x1), Some(mut y1), Some(mut x), Some(mut y)) =
                    (p.next_num(), p.next_num(), p.next_num(), p.next_num())
                else {
                    break;
                };
                if rel {
                    x1 += cur.0;
                    y1 += cur.1;
                    x += cur.0;
                    y += cur.1;
                }
                flatten_quad(&mut edges, cur, (x1, y1), (x, y), scale);
                last_ctrl_q = (x1, y1);
                cur = (x, y);
                last_ctrl_c = cur;
            }
            b'T' => {
                let (Some(mut x), Some(mut y)) = (p.next_num(), p.next_num()) else {
                    break;
                };
                let (x1, y1) = if matches!(last_cmd, b'Q' | b'q' | b'T' | b't') {
                    (2.0 * cur.0 - last_ctrl_q.0, 2.0 * cur.1 - last_ctrl_q.1)
                } else {
                    cur
                };
                if rel {
                    x += cur.0;
                    y += cur.1;
                }
                flatten_quad(&mut edges, cur, (x1, y1), (x, y), scale);
                last_ctrl_q = (x1, y1);
                cur = (x, y);
                last_ctrl_c = cur;
            }
            b'A' => {
                let (
                    Some(rx),
                    Some(ry),
                    Some(rot),
                    Some(large_arc),
                    Some(sweep),
                    Some(mut x),
                    Some(mut y),
                ) = (
                    p.next_num(),
                    p.next_num(),
                    p.next_num(),
                    p.next_flag(),
                    p.next_flag(),
                    p.next_num(),
                    p.next_num(),
                )
                else {
                    break;
                };
                if rel {
                    x += cur.0;
                    y += cur.1;
                }
                flatten_arc(&mut edges, cur, rx, ry, rot, large_arc, sweep, (x, y), scale);
                cur = (x, y);
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            b'Z' => {
                push_seg(&mut edges, cur, start);
                cur = start;
                last_ctrl_c = cur;
                last_ctrl_q = cur;
            }
            _ => break,
        }
        last_cmd = cmd;
        if uc == b'M' && p.has_num() {
            last_cmd = cmd;
        }
    }
    edges
}

pub fn rasterize_svg(svg: &str, px: u32) -> Vec<u8> {
    let w = px.max(1);
    let edges = parse_edges(svg, w);
    let scale = w as f32 / 24.0;
    let scaled: Vec<(f32, f32, f32, f32)> = edges
        .into_iter()
        .map(|(x0, y0, x1, y1)| (x0 * scale, y0 * scale, x1 * scale, y1 * scale))
        .collect();
    let mut out = vec![0u8; (w * w) as usize];
    let mut row_acc = vec![0u16; w as usize];
    let mut hits: Vec<(f32, i32)> = Vec::with_capacity(32);
    let cols = w * 4;
    for py in 0..w {
        row_acc.fill(0);
        for sub_y in 0..4 {
            let y = (py * 4 + sub_y) as f32 * 0.25 + 0.125;
            hits.clear();
            for &(x0, y0, x1, y1) in &scaled {
                if y0 <= y && y1 > y {
                    let ix = x0 + (y - y0) / (y1 - y0) * (x1 - x0);
                    hits.push((ix * 4.0, 1));
                } else if y1 <= y && y0 > y {
                    let ix = x0 + (y - y0) / (y1 - y0) * (x1 - x0);
                    hits.push((ix * 4.0, -1));
                }
            }
            if hits.is_empty() {
                continue;
            }
            hits.sort_by(|a, b| a.0.total_cmp(&b.0));
            let mut cursor = 0usize;
            let mut winding = 0i32;
            for sx in 0..cols {
                let cx = sx as f32 + 0.5;
                while cursor < hits.len() && hits[cursor].0 <= cx {
                    winding += hits[cursor].1;
                    cursor += 1;
                }
                if winding != 0 {
                    row_acc[(sx >> 2) as usize] += 1;
                }
            }
        }
        let base = (py * w) as usize;
        for px_x in 0..w as usize {
            let c = row_acc[px_x];
            if c > 0 {
                out[base + px_x] = ((c * 255 + 8) / 16).min(255) as u8;
            }
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn bolt_rasterizes_nonzero_coverage() {
        let px = rasterize_svg(crate::ui::icon_paths::svg_path(crate::ui::icons::Icon::Overview), 48);
        let filled = px.iter().filter(|&&v| v > 128).count();
        assert!(filled > 150 && filled < 48 * 48 / 2);
    }
}
