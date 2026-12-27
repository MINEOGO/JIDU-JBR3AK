use super::draw::{Rect, Ui};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
#[repr(u16)]
pub enum Icon {
    Overview = 0,
    Terminal = 1,
    Network = 2,
    Folder = 3,
    Controls = 4,
    Download = 5,
    Check = 6,
    CheckCircle = 7,
    Close = 8,
    ErrorOutline = 9,
    Search = 10,
    Copy = 11,
    Save = 12,
    ClearAll = 13,
    Trash = 14,
    Play = 15,
    Pause = 16,
    Stop = 17,
    Refresh = 18,
    RestartAlt = 19,
    Sort = 20,
    Back = 21,
    ChevronDown = 22,
    KeyboardArrowDown = 23,
    ChevronRight = 24,
    Info = 25,
    Cpu = 26,
    Ram = 27,
    ArrowDown = 28,
    ArrowUp = 29,
    Shield = 30,
    Security = 31,
    Globe = 32,
    Router = 33,
    Power = 34,
    Lock = 35,
    File = 36,
    Code = 37,
    Settings = 38,
    Description = 39,
    FolderOpen = 40,
    Edit = 41,
    Plus = 42,
    Minus = 43,
    List = 44,
    History = 45,
    Expand = 46,
    Shrink = 47,
    Clock = 48,
    Device = 49,
    Phone = 50,
    Computer = 51,
    Tv = 52,
    Block = 53,
    Gauge = 54,
    Key = 55,
    Lightbulb = 56,
    Scan = 57,
    Redirect = 58,
    Dns = 59,
    Archive = 60,
    Warning = 61,
    Filter = 62,
    Dots = 63,
    Eye = 64,
    EyeOff = 65,
    Dashboard = 66,
    Compact = 67,
    Inbox = 68,
}

impl Icon {
    pub const ALL: [Icon; 69] = [
        Icon::Overview,
        Icon::Terminal,
        Icon::Network,
        Icon::Folder,
        Icon::Controls,
        Icon::Download,
        Icon::Check,
        Icon::CheckCircle,
        Icon::Close,
        Icon::ErrorOutline,
        Icon::Search,
        Icon::Copy,
        Icon::Save,
        Icon::ClearAll,
        Icon::Trash,
        Icon::Play,
        Icon::Pause,
        Icon::Stop,
        Icon::Refresh,
        Icon::RestartAlt,
        Icon::Sort,
        Icon::Back,
        Icon::ChevronDown,
        Icon::KeyboardArrowDown,
        Icon::ChevronRight,
        Icon::Info,
        Icon::Cpu,
        Icon::Ram,
        Icon::ArrowDown,
        Icon::ArrowUp,
        Icon::Shield,
        Icon::Security,
        Icon::Globe,
        Icon::Router,
        Icon::Power,
        Icon::Lock,
        Icon::File,
        Icon::Code,
        Icon::Settings,
        Icon::Description,
        Icon::FolderOpen,
        Icon::Edit,
        Icon::Plus,
        Icon::Minus,
        Icon::List,
        Icon::History,
        Icon::Expand,
        Icon::Shrink,
        Icon::Clock,
        Icon::Device,
        Icon::Phone,
        Icon::Computer,
        Icon::Tv,
        Icon::Block,
        Icon::Gauge,
        Icon::Key,
        Icon::Lightbulb,
        Icon::Scan,
        Icon::Redirect,
        Icon::Dns,
        Icon::Archive,
        Icon::Warning,
        Icon::Filter,
        Icon::Dots,
        Icon::Eye,
        Icon::EyeOff,
        Icon::Dashboard,
        Icon::Compact,
        Icon::Inbox,
    ];
}

pub fn draw(ui: &mut Ui, icon: Icon, x: f32, y: f32, size: f32, color: u32) {
    ui.icon_rot(icon, Rect::new(x, y, size, size), color, 0.0);
}

pub fn draw_rot(ui: &mut Ui, icon: Icon, x: f32, y: f32, size: f32, color: u32, rot_rad: f32) {
    ui.icon_rot(icon, Rect::new(x, y, size, size), color, rot_rad);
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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_material_rounded_icons_rasterize() {
        for &ico in &Icon::ALL {
            let svg = super::super::icon_paths::svg_path(ico);
            assert!(!svg.is_empty(), "{ico:?} missing svg");
            let buf = super::super::vector::rasterize_svg(svg, 48);
            let nonzero = buf.iter().filter(|&&b| b > 0).count();
            assert!(nonzero > 20, "{ico:?} rasterized empty");
        }
    }
}
