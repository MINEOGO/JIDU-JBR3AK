use super::draw::{Rect, Ui};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Icon {
    Overview,
    Terminal,
    Network,
    Folder,
    Controls,
    Download,
    Check,
    Close,
    Search,
    Copy,
    Save,
    Trash,
    Play,
    Pause,
    Stop,
    Refresh,
    Sort,
    Back,
    ChevronDown,
    ChevronRight,
    Info,
    Cpu,
    Ram,
    ArrowDown,
    ArrowUp,
    Shield,
    Globe,
    Power,
    Lock,
    File,
    Edit,
    Plus,
    Minus,
    List,
    History,
    Expand,
    Shrink,
    Clock,
    Device,
    Block,
    Gauge,
    Key,
    Scan,
    Redirect,
    Warning,
    Filter,
    Dots,
    Eye,
    EyeOff,
    Dashboard,
    Compact,
}

pub fn draw(ui: &mut Ui, icon: Icon, x: f32, y: f32, size: f32, color: u32) {
    draw_rot(ui, icon, x, y, size, color, 0.0);
}

pub fn draw_pulse_dot(ui: &mut Ui, cx: f32, cy: f32, color: u32, active: bool, time: f32) {
    if active {
        let phase = (time / 1.5).fract();
        let rad = 3.5 * (1.0 + phase * 1.3);
        let alpha = 0.55 * (1.0 - phase);
        ui.circle(cx, cy, rad, super::draw::with_alpha(color, alpha));
    }
    ui.circle(cx, cy, 3.5, color);
}

pub fn draw_check_progress(ui: &mut Ui, x: f32, y: f32, size: f32, color: u32, progress: f32) {
    let p = progress.clamp(0.0, 1.0);
    if p <= 0.0 {
        return;
    }
    let w = (size * 0.11).max(1.4);
    let ax = x + size * 0.18;
    let ay = y + size * 0.54;
    let bx = x + size * 0.42;
    let by = y + size * 0.78;
    let cx = x + size * 0.84;
    let cy = y + size * 0.24;
    let l1 = ((bx - ax).hypot(by - ay)).max(0.01);
    let l2 = ((cx - bx).hypot(cy - by)).max(0.01);
    let tot = l1 + l2;
    let cur = p * tot;
    if cur <= l1 {
        let f = cur / l1;
        ui.line(ax, ay, ax + (bx - ax) * f, ay + (by - ay) * f, w, color);
    } else {
        ui.line(ax, ay, bx, by, w, color);
        let f = ((cur - l1) / l2).clamp(0.0, 1.0);
        ui.line(bx, by, bx + (cx - bx) * f, by + (cy - by) * f, w, color);
    }
}

pub fn draw_rot(ui: &mut Ui, icon: Icon, x: f32, y: f32, size: f32, color: u32, rot_rad: f32) {
    let u = size / 24.0;
    let has_rot = rot_rad.abs() > 0.001;
    let (sn, cs) = rot_rad.sin_cos();
    let xform = |lx: f32, ly: f32| -> (f32, f32) {
        if has_rot {
            let dx = lx - 12.0;
            let dy = ly - 12.0;
            (x + (12.0 + dx * cs - dy * sn) * u, y + (12.0 + dx * sn + dy * cs) * u)
        } else {
            (x + lx * u, y + ly * u)
        }
    };
    let l = |ui: &mut Ui, x1: f32, y1: f32, x2: f32, y2: f32, w: f32| {
        let (ax, ay) = xform(x1, y1);
        let (bx, by) = xform(x2, y2);
        ui.line(ax, ay, bx, by, (w * u).max(1.1), color);
    };
    let c = |ui: &mut Ui, cx: f32, cy: f32, r: f32| {
        let (ax, ay) = xform(cx, cy);
        ui.circle(ax, ay, r * u, color);
    };
    let ring = |ui: &mut Ui, cx: f32, cy: f32, r: f32, w: f32| {
        let n = 20;
        let mut px = cx + r;
        let mut py = cy;
        for i in 1..=n {
            let a = i as f32 / n as f32 * std::f32::consts::TAU;
            let nx = cx + a.cos() * r;
            let ny = cy + a.sin() * r;
            l(ui, px, py, nx, ny, w);
            px = nx;
            py = ny;
        }
    };
    let bx = |ui: &mut Ui, x1: f32, y1: f32, w: f32, h: f32, t: f32| {
        ui.stroke(Rect::new(x + x1 * u, y + y1 * u, w * u, h * u), t * u * 0.8, color, (t * u).max(1.1));
    };
    let fillr = |ui: &mut Ui, x1: f32, y1: f32, w: f32, h: f32, rad: f32| {
        ui.rect(Rect::new(x + x1 * u, y + y1 * u, w * u, h * u), rad * u, color);
    };
    match icon {
        Icon::Overview => {
            fillr(ui, 4.0, 4.0, 7.0, 7.0, 2.0);
            fillr(ui, 13.0, 4.0, 7.0, 7.0, 2.0);
            fillr(ui, 4.0, 13.0, 7.0, 7.0, 2.0);
            fillr(ui, 13.0, 13.0, 7.0, 7.0, 2.0);
        }
        Icon::Terminal => {
            bx(ui, 3.0, 4.0, 18.0, 16.0, 2.0);
            l(ui, 7.0, 9.0, 10.0, 12.0, 2.0);
            l(ui, 10.0, 12.0, 7.0, 15.0, 2.0);
            l(ui, 12.5, 15.0, 17.0, 15.0, 2.0);
        }
        Icon::Network => {
            l(ui, 12.0, 14.0, 12.0, 20.0, 2.0);
            l(ui, 8.0, 20.0, 16.0, 20.0, 2.0);
            for (r, w) in [(3.5, 1.6), (7.0, 1.6), (10.5, 1.6)] {
                let n = 12;
                let mut px = 12.0 - r;
                let mut py = 13.0;
                for i in 1..=n {
                    let a = std::f32::consts::PI + i as f32 / n as f32 * std::f32::consts::PI;
                    let nx = 12.0 + a.cos() * r;
                    let ny = 13.0 + a.sin() * r;
                    l(ui, px, py, nx, ny, w);
                    px = nx;
                    py = ny;
                }
            }
            c(ui, 12.0, 13.5, 1.8);
        }
        Icon::Folder => {
            l(ui, 3.0, 7.0, 10.0, 7.0, 2.0);
            l(ui, 10.0, 7.0, 12.5, 9.5, 2.0);
            l(ui, 3.0, 7.0, 3.0, 19.0, 2.0);
            l(ui, 21.0, 9.5, 21.0, 19.0, 2.0);
            l(ui, 3.0, 19.0, 21.0, 19.0, 2.0);
            l(ui, 12.5, 9.5, 21.0, 9.5, 2.0);
        }
        Icon::Controls => {
            for (yy, xx) in [(7.0, 9.0), (12.0, 15.0), (17.0, 8.0)] {
                l(ui, 4.0, yy, 20.0, yy, 2.0);
                c(ui, xx, yy, 2.3);
            }
        }
        Icon::Download => {
            l(ui, 12.0, 4.0, 12.0, 15.0, 2.2);
            l(ui, 7.5, 11.0, 12.0, 15.5, 2.2);
            l(ui, 16.5, 11.0, 12.0, 15.5, 2.2);
            l(ui, 5.0, 19.0, 19.0, 19.0, 2.2);
        }
        Icon::Check => {
            l(ui, 5.0, 12.5, 10.0, 17.5, 2.6);
            l(ui, 10.0, 17.5, 19.0, 7.0, 2.6);
        }
        Icon::Close => {
            l(ui, 6.0, 6.0, 18.0, 18.0, 2.4);
            l(ui, 18.0, 6.0, 6.0, 18.0, 2.4);
        }
        Icon::Search => {
            ring(ui, 10.5, 10.5, 6.0, 2.2);
            l(ui, 15.0, 15.0, 20.0, 20.0, 2.4);
        }
        Icon::Copy => {
            bx(ui, 8.0, 8.0, 12.0, 12.0, 2.0);
            l(ui, 5.0, 16.0, 5.0, 13.0, 2.0);
            l(ui, 5.0, 13.0, 8.0, 13.0, 2.0);
        }
        Icon::Save => {
            bx(ui, 4.0, 4.0, 16.0, 16.0, 2.0);
            fillr(ui, 8.0, 4.0, 8.0, 6.0, 1.0);
            bx(ui, 8.0, 13.0, 8.0, 7.0, 1.6);
        }
        Icon::Trash => {
            l(ui, 4.0, 7.0, 20.0, 7.0, 2.2);
            l(ui, 9.0, 4.5, 15.0, 4.5, 2.2);
            l(ui, 6.0, 7.0, 7.0, 20.0, 2.0);
            l(ui, 18.0, 7.0, 17.0, 20.0, 2.0);
            l(ui, 7.0, 20.0, 17.0, 20.0, 2.0);
            l(ui, 10.0, 11.0, 10.0, 16.5, 1.8);
            l(ui, 14.0, 11.0, 14.0, 16.5, 1.8);
        }
        Icon::Play => {
            l(ui, 8.0, 5.0, 8.0, 19.0, 2.5);
            l(ui, 8.0, 5.0, 19.0, 12.0, 2.5);
            l(ui, 19.0, 12.0, 8.0, 19.0, 2.5);
        }
        Icon::Pause => {
            fillr(ui, 6.5, 5.0, 3.8, 14.0, 1.2);
            fillr(ui, 13.7, 5.0, 3.8, 14.0, 1.2);
        }
        Icon::Stop => {
            fillr(ui, 6.0, 6.0, 12.0, 12.0, 2.0);
        }
        Icon::Refresh => {
            let n = 16;
            let start = -0.35f32;
            let sweep = std::f32::consts::TAU * 0.78;
            let r = 7.5;
            let mut px = 12.0 + start.cos() * r;
            let mut py = 12.0 + start.sin() * r;
            for i in 1..=n {
                let a = start + sweep * (i as f32 / n as f32);
                let nx = 12.0 + a.cos() * r;
                let ny = 12.0 + a.sin() * r;
                l(ui, px, py, nx, ny, 2.2);
                px = nx;
                py = ny;
            }
            let head_x = 12.0 + (start + sweep).cos() * r;
            let head_y = 12.0 + (start + sweep).sin() * r;
            l(ui, head_x - 3.6, head_y - 1.5, head_x, head_y, 2.2);
            l(ui, head_x - 0.5, head_y + 3.6, head_x, head_y, 2.2);
        }
        Icon::Sort => {
            l(ui, 4.0, 7.0, 17.0, 7.0, 2.2);
            l(ui, 4.0, 12.0, 13.0, 12.0, 2.2);
            l(ui, 4.0, 17.0, 9.0, 17.0, 2.2);
            l(ui, 18.5, 10.0, 18.5, 20.0, 2.2);
            l(ui, 15.5, 17.0, 18.5, 20.0, 2.2);
            l(ui, 21.5, 17.0, 18.5, 20.0, 2.2);
        }
        Icon::Back => {
            l(ui, 15.0, 5.0, 8.0, 12.0, 2.4);
            l(ui, 8.0, 12.0, 15.0, 19.0, 2.4);
        }
        Icon::ChevronDown => {
            l(ui, 6.0, 9.0, 12.0, 15.0, 2.4);
            l(ui, 12.0, 15.0, 18.0, 9.0, 2.4);
        }
        Icon::ChevronRight => {
            l(ui, 9.0, 6.0, 15.0, 12.0, 2.4);
            l(ui, 15.0, 12.0, 9.0, 18.0, 2.4);
        }
        Icon::Info => {
            ring(ui, 12.0, 12.0, 8.5, 1.8);
            c(ui, 12.0, 8.0, 1.3);
            l(ui, 12.0, 11.0, 12.0, 16.5, 2.2);
        }
        Icon::Cpu => {
            bx(ui, 6.0, 6.0, 12.0, 12.0, 1.8);
            fillr(ui, 10.0, 10.0, 4.0, 4.0, 1.0);
            for p in [8.0, 12.0, 16.0] {
                l(ui, p, 2.0, p, 6.0, 1.8);
                l(ui, p, 18.0, p, 22.0, 1.8);
                l(ui, 2.0, p, 6.0, p, 1.8);
                l(ui, 18.0, p, 22.0, p, 1.8);
            }
        }
        Icon::Ram => {
            bx(ui, 3.0, 7.0, 18.0, 10.0, 1.8);
            for p in [7.0, 11.0, 15.0] {
                fillr(ui, p, 10.0, 2.5, 2.5, 0.6);
                l(ui, p + 1.25, 17.0, p + 1.25, 20.0, 1.8);
            }
        }
        Icon::ArrowDown => {
            l(ui, 12.0, 4.0, 12.0, 19.0, 2.4);
            l(ui, 6.0, 13.0, 12.0, 19.0, 2.4);
            l(ui, 18.0, 13.0, 12.0, 19.0, 2.4);
        }
        Icon::ArrowUp => {
            l(ui, 12.0, 20.0, 12.0, 5.0, 2.4);
            l(ui, 6.0, 11.0, 12.0, 5.0, 2.4);
            l(ui, 18.0, 11.0, 12.0, 5.0, 2.4);
        }
        Icon::Shield => {
            l(ui, 12.0, 3.0, 19.0, 6.0, 2.2);
            l(ui, 19.0, 6.0, 18.0, 14.0, 2.2);
            l(ui, 18.0, 14.0, 12.0, 21.0, 2.2);
            l(ui, 12.0, 21.0, 6.0, 14.0, 2.2);
            l(ui, 6.0, 14.0, 5.0, 6.0, 2.2);
            l(ui, 5.0, 6.0, 12.0, 3.0, 2.2);
        }
        Icon::Globe => {
            ring(ui, 12.0, 12.0, 9.0, 1.8);
            l(ui, 3.0, 12.0, 21.0, 12.0, 1.6);
            l(ui, 12.0, 3.0, 12.0, 21.0, 1.6);
            l(ui, 7.0, 5.0, 17.0, 19.0, 1.4);
            l(ui, 17.0, 5.0, 7.0, 19.0, 1.4);
        }
        Icon::Power => {
            ring(ui, 12.0, 13.0, 7.5, 2.2);
            l(ui, 12.0, 3.0, 12.0, 11.0, 2.4);
        }
        Icon::Lock => {
            bx(ui, 5.0, 11.0, 14.0, 10.0, 2.0);
            l(ui, 8.0, 11.0, 8.0, 7.0, 2.2);
            l(ui, 16.0, 11.0, 16.0, 7.0, 2.2);
            l(ui, 8.0, 7.0, 12.0, 4.0, 2.2);
            l(ui, 12.0, 4.0, 16.0, 7.0, 2.2);
            c(ui, 12.0, 16.0, 1.6);
        }
        Icon::File => {
            bx(ui, 5.0, 3.0, 14.0, 18.0, 2.0);
            l(ui, 9.0, 9.0, 15.0, 9.0, 1.8);
            l(ui, 9.0, 13.0, 15.0, 13.0, 1.8);
            l(ui, 9.0, 17.0, 13.0, 17.0, 1.8);
        }
        Icon::Edit => {
            l(ui, 4.0, 20.0, 8.0, 19.0, 2.2);
            l(ui, 8.0, 19.0, 20.0, 7.0, 2.4);
            l(ui, 4.0, 20.0, 5.0, 16.0, 2.2);
            l(ui, 5.0, 16.0, 17.5, 4.0, 2.4);
            l(ui, 17.5, 4.0, 20.0, 7.0, 2.4);
            l(ui, 7.0, 17.0, 10.0, 19.5, 2.0);
        }
        Icon::Plus => {
            l(ui, 12.0, 5.0, 12.0, 19.0, 2.4);
            l(ui, 5.0, 12.0, 19.0, 12.0, 2.4);
        }
        Icon::Minus => {
            l(ui, 5.0, 12.0, 19.0, 12.0, 2.4);
        }
        Icon::List => {
            for yy in [6.0, 12.0, 18.0] {
                c(ui, 5.0, yy, 1.5);
                l(ui, 9.0, yy, 20.0, yy, 2.2);
            }
        }
        Icon::History => {
            ring(ui, 12.0, 12.0, 8.0, 2.0);
            l(ui, 12.0, 7.0, 12.0, 12.0, 2.0);
            l(ui, 12.0, 12.0, 16.0, 14.0, 2.0);
            l(ui, 3.0, 4.0, 4.0, 8.0, 2.0);
            l(ui, 4.0, 8.0, 8.0, 7.0, 2.0);
        }
        Icon::Expand => {
            l(ui, 4.0, 9.0, 4.0, 4.0, 2.2);
            l(ui, 4.0, 4.0, 9.0, 4.0, 2.2);
            l(ui, 20.0, 9.0, 20.0, 4.0, 2.2);
            l(ui, 20.0, 4.0, 15.0, 4.0, 2.2);
            l(ui, 4.0, 15.0, 4.0, 20.0, 2.2);
            l(ui, 4.0, 20.0, 9.0, 20.0, 2.2);
            l(ui, 20.0, 15.0, 20.0, 20.0, 2.2);
            l(ui, 20.0, 20.0, 15.0, 20.0, 2.2);
        }
        Icon::Shrink => {
            l(ui, 4.0, 9.0, 9.0, 9.0, 2.2);
            l(ui, 9.0, 9.0, 9.0, 4.0, 2.2);
            l(ui, 15.0, 4.0, 15.0, 9.0, 2.2);
            l(ui, 15.0, 9.0, 20.0, 9.0, 2.2);
            l(ui, 4.0, 15.0, 9.0, 15.0, 2.2);
            l(ui, 9.0, 15.0, 9.0, 20.0, 2.2);
            l(ui, 15.0, 20.0, 15.0, 15.0, 2.2);
            l(ui, 15.0, 15.0, 20.0, 15.0, 2.2);
        }
        Icon::Clock => {
            ring(ui, 12.0, 12.0, 8.5, 2.0);
            l(ui, 12.0, 7.0, 12.0, 12.0, 2.0);
            l(ui, 12.0, 12.0, 16.0, 13.5, 2.0);
        }
        Icon::Device => {
            bx(ui, 5.0, 3.0, 14.0, 18.0, 2.0);
            l(ui, 10.0, 17.5, 14.0, 17.5, 1.8);
        }
        Icon::Block => {
            ring(ui, 12.0, 12.0, 8.5, 2.2);
            l(ui, 6.0, 6.0, 18.0, 18.0, 2.2);
        }
        Icon::Gauge => {
            let n = 14;
            let mut px = 4.0;
            let mut py = 17.0;
            for i in 1..=n {
                let a = std::f32::consts::PI + i as f32 / n as f32 * std::f32::consts::PI;
                let nx = 12.0 + a.cos() * 8.5;
                let ny = 17.0 + a.sin() * 8.5;
                l(ui, px, py, nx, ny, 2.0);
                px = nx;
                py = ny;
            }
            l(ui, 12.0, 17.0, 16.0, 10.0, 2.2);
            c(ui, 12.0, 17.0, 1.8);
        }
        Icon::Key => {
            ring(ui, 8.0, 9.0, 4.5, 2.0);
            l(ui, 11.0, 13.0, 20.0, 20.0, 2.2);
            l(ui, 16.0, 18.0, 18.0, 16.0, 2.0);
        }
        Icon::Scan => {
            l(ui, 4.0, 8.0, 4.0, 4.0, 2.2);
            l(ui, 4.0, 4.0, 8.0, 4.0, 2.2);
            l(ui, 20.0, 8.0, 20.0, 4.0, 2.2);
            l(ui, 16.0, 4.0, 20.0, 4.0, 2.2);
            l(ui, 4.0, 16.0, 4.0, 20.0, 2.2);
            l(ui, 4.0, 20.0, 8.0, 20.0, 2.2);
            l(ui, 20.0, 16.0, 20.0, 20.0, 2.2);
            l(ui, 16.0, 20.0, 20.0, 20.0, 2.2);
            l(ui, 4.0, 12.0, 20.0, 12.0, 1.8);
        }
        Icon::Redirect => {
            l(ui, 4.0, 17.0, 4.0, 5.0, 2.2);
            l(ui, 4.0, 5.0, 12.0, 5.0, 2.2);
            l(ui, 12.0, 5.0, 12.0, 11.0, 2.2);
            l(ui, 12.0, 11.0, 18.0, 11.0, 2.2);
            l(ui, 15.0, 8.0, 18.0, 11.0, 2.2);
            l(ui, 15.0, 14.0, 18.0, 11.0, 2.2);
            l(ui, 18.0, 11.0, 21.0, 11.0, 2.2);
            ring(ui, 19.0, 18.0, 2.0, 1.8);
        }
        Icon::Warning => {
            l(ui, 12.0, 4.0, 20.0, 19.0, 2.2);
            l(ui, 20.0, 19.0, 4.0, 19.0, 2.2);
            l(ui, 4.0, 19.0, 12.0, 4.0, 2.2);
            l(ui, 12.0, 9.0, 12.0, 14.0, 2.0);
            c(ui, 12.0, 16.5, 1.1);
        }
        Icon::Filter => {
            l(ui, 4.0, 5.0, 20.0, 5.0, 2.2);
            l(ui, 7.0, 10.0, 17.0, 10.0, 2.2);
            l(ui, 10.0, 15.0, 14.0, 15.0, 2.2);
            l(ui, 12.0, 15.0, 12.0, 20.0, 2.2);
        }
        Icon::Dots => {
            c(ui, 6.0, 12.0, 1.7);
            c(ui, 12.0, 12.0, 1.7);
            c(ui, 18.0, 12.0, 1.7);
        }
        Icon::Eye => {
            l(ui, 3.0, 12.0, 7.0, 7.5, 2.0);
            l(ui, 7.0, 7.5, 17.0, 7.5, 2.0);
            l(ui, 17.0, 7.5, 21.0, 12.0, 2.0);
            l(ui, 21.0, 12.0, 17.0, 16.5, 2.0);
            l(ui, 17.0, 16.5, 7.0, 16.5, 2.0);
            l(ui, 7.0, 16.5, 3.0, 12.0, 2.0);
            c(ui, 12.0, 12.0, 2.5);
        }
        Icon::EyeOff => {
            l(ui, 4.0, 4.0, 20.0, 20.0, 2.2);
            l(ui, 4.0, 12.0, 8.0, 8.0, 2.0);
            l(ui, 16.0, 16.0, 20.0, 12.0, 2.0);
            ring(ui, 12.0, 12.0, 2.8, 1.8);
        }
        Icon::Dashboard => {
            fillr(ui, 4.0, 4.0, 7.0, 9.0, 1.8);
            fillr(ui, 13.0, 4.0, 7.0, 5.0, 1.8);
            fillr(ui, 13.0, 11.0, 7.0, 9.0, 1.8);
            fillr(ui, 4.0, 15.0, 7.0, 5.0, 1.8);
        }
        Icon::Compact => {
            l(ui, 5.0, 9.0, 19.0, 9.0, 2.0);
            l(ui, 5.0, 15.0, 19.0, 15.0, 2.0);
            l(ui, 12.0, 3.0, 12.0, 8.0, 2.0);
            l(ui, 9.0, 5.5, 12.0, 8.5, 2.0);
            l(ui, 15.0, 5.5, 12.0, 8.5, 2.0);
            l(ui, 12.0, 21.0, 12.0, 16.0, 2.0);
            l(ui, 9.0, 18.5, 12.0, 15.5, 2.0);
            l(ui, 15.0, 18.5, 12.0, 15.5, 2.0);
        }
    }
}
