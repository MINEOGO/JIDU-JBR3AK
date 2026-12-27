use serde::{Deserialize, Serialize};
use std::fmt;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DeviceInfo {
    pub name: String,
    pub ip: String,
    pub mac: String,
    pub blocked: bool,
    pub expiry_epoch: i64,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TelemetrySample {
    pub value: f32,
    pub time_label: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DiagEntry {
    pub tool: String,
    pub target: String,
    pub duration_ms: u64,
    pub ok: bool,
    pub output: String,
    pub time: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FileEntry {
    pub name: String,
    pub path: String,
    pub is_dir: bool,
    pub size_bytes: u64,
    pub perms: String,
    pub owner: String,
    pub modified: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct SvcOpRecord {
    pub name: String,
    pub status: String,
    pub ok: bool,
    pub time: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum ServiceStatus {
    #[default]
    Idle,
    Running,
    Success,
    Error,
}

#[derive(Debug, Clone, PartialEq)]
pub enum UpdateState {
    Idle,
    Checking,
    Downloading {
        tag: String,
        progress: f32,
        downloaded: u64,
        total: u64,
    },
    Ready {
        tag: String,
        file: String,
    },
    Failed(String),
}

impl UpdateState {
    pub fn is_busy(&self) -> bool {
        matches!(self, UpdateState::Checking | UpdateState::Downloading { .. })
    }
}

#[derive(Debug, Clone, PartialEq)]
pub struct BannerState {
    pub text: String,
    pub color: u32,
    pub is_success: bool,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash)]
pub enum Screen {
    Overview = 0,
    Terminal = 1,
    Network = 2,
    Files = 3,
    Controls = 4,
}

impl Screen {
    pub const ALL: [Screen; 5] = [
        Screen::Overview,
        Screen::Terminal,
        Screen::Network,
        Screen::Files,
        Screen::Controls,
    ];

    pub fn index(self) -> usize {
        self as usize
    }

    pub fn from_index(i: usize) -> Screen {
        match i {
            1 => Screen::Terminal,
            2 => Screen::Network,
            3 => Screen::Files,
            4 => Screen::Controls,
            _ => Screen::Overview,
        }
    }

    pub fn title(self) -> &'static str {
        match self {
            Screen::Overview => "Overview",
            Screen::Terminal => "Terminal",
            Screen::Network => "Network",
            Screen::Files => "Files",
            Screen::Controls => "Controls",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Default)]
pub enum NetSection {
    #[default]
    Devices = 0,
    Firewall = 1,
    Diagnostics = 2,
}

impl NetSection {
    pub fn from_index(i: usize) -> Self {
        match i {
            1 => NetSection::Firewall,
            2 => NetSection::Diagnostics,
            _ => NetSection::Devices,
        }
    }
}

pub type Argb = u32;

pub fn fmt_bytes(bytes: u64) -> String {
    if bytes < 1024 {
        return format!("{bytes} B");
    }
    let kb = bytes as f64 / 1024.0;
    if kb < 1024.0 {
        return format!("{kb:.1} KB");
    }
    let mb = kb / 1024.0;
    if mb < 1024.0 {
        return format!("{mb:.1} MB");
    }
    format!("{:.2} GB", mb / 1024.0)
}

pub fn fmt_bytes_i64(bytes: i64) -> String {
    fmt_bytes(bytes.max(0) as u64)
}

pub fn parse_ver(v: &str) -> Vec<u32> {
    let clean = v.trim().trim_start_matches(['v', 'V']);
    let nums: Vec<u32> = clean
        .split(|c: char| !c.is_ascii_digit())
        .filter(|s| !s.is_empty())
        .filter_map(|s| s.parse::<u32>().ok())
        .collect();
    if nums.is_empty() {
        vec![0]
    } else {
        nums
    }
}

pub fn cmp_ver(a: &str, b: &str) -> std::cmp::Ordering {
    let va = parse_ver(a);
    let vb = parse_ver(b);
    let n = va.len().max(vb.len());
    for i in 0..n {
        let ai = *va.get(i).unwrap_or(&0);
        let bi = *vb.get(i).unwrap_or(&0);
        if ai != bi {
            return ai.cmp(&bi);
        }
    }
    std::cmp::Ordering::Equal
}

pub fn host_of(raw: &str) -> String {
    let trimmed = raw.trim();
    let with_scheme = if trimmed.starts_with("http://") || trimmed.starts_with("https://") {
        trimmed.to_string()
    } else {
        format!("https://{trimmed}")
    };
    reqwest::Url::parse(&with_scheme)
        .ok()
        .and_then(|u| u.host_str().map(|h| h.to_string()))
        .filter(|h| !h.is_empty())
        .unwrap_or_else(|| "192.168.31.1".to_string())
}

pub fn normalize_base_url(raw: &str) -> Result<String, String> {
    let trimmed = raw.trim();
    let trimmed = if trimmed.is_empty() { "https://192.168.31.1" } else { trimmed };
    let trimmed = trimmed.trim_end_matches('/');
    let base = if let Some(rest) = trimmed.strip_prefix("http://") {
        format!("https://{rest}")
    } else if trimmed.starts_with("https://") {
        trimmed.to_string()
    } else {
        format!("https://{trimmed}")
    };
    let url = reqwest::Url::parse(&base).map_err(|_| "bad router url".to_string())?;
    if url.host_str().unwrap_or("").is_empty() {
        return Err("bad router url".to_string());
    }
    Ok(base)
}

pub fn is_auth_err(msg: &str) -> bool {
    let m = msg.to_ascii_lowercase();
    m.contains("auth fail")
        || m.contains("userauth")
        || m.contains("authentication")
        || m.contains("password")
}

pub fn clamp_channel(v: u8) -> u8 {
    if v >= 128 {
        255
    } else {
        0
    }
}

pub fn quantize_argb(argb: Argb) -> Argb {
    let r = clamp_channel(((argb >> 16) & 0xFF) as u8) as u32;
    let g = clamp_channel(((argb >> 8) & 0xFF) as u8) as u32;
    let b = clamp_channel((argb & 0xFF) as u8) as u32;
    0xFF00_0000 | (r << 16) | (g << 8) | b
}

pub fn scale_argb_by_brightness(color: Argb, brightness: f32) -> Argb {
    let f = brightness.clamp(0.0, 1.0);
    let r = (((color >> 16) & 0xFF) as f32 * f) as u32;
    let g = (((color >> 8) & 0xFF) as f32 * f) as u32;
    let b = ((color & 0xFF) as f32 * f) as u32;
    0xFF00_0000 | (r.min(255) << 16) | (g.min(255) << 8) | b.min(255)
}

pub fn led_command_for(argb: Argb) -> String {
    let q = quantize_argb(argb);
    let r = (q >> 16) & 0xFF;
    let g = (q >> 8) & 0xFF;
    let b = q & 0xFF;
    format!(
        "echo {r} > /sys/class/leds/led0_r/brightness; echo {g} > /sys/class/leds/led0_g/brightness; echo {b} > /sys/class/leds/led0_b/brightness"
    )
}

pub fn hsv_to_argb(h: f32, s: f32, v: f32) -> Argb {
    let h = ((h % 360.0) + 360.0) % 360.0;
    let s = s.clamp(0.0, 1.0);
    let v = v.clamp(0.0, 1.0);
    let c = v * s;
    let hp = h / 60.0;
    let x = c * (1.0 - (hp % 2.0 - 1.0).abs());
    let (r1, g1, b1) = match hp as u32 {
        0 => (c, x, 0.0),
        1 => (x, c, 0.0),
        2 => (0.0, c, x),
        3 => (0.0, x, c),
        4 => (x, 0.0, c),
        _ => (c, 0.0, x),
    };
    let m = v - c;
    let r = ((r1 + m) * 255.0) as u32;
    let g = ((g1 + m) * 255.0) as u32;
    let b = ((b1 + m) * 255.0) as u32;
    0xFF00_0000 | (r << 16) | (g << 8) | b
}

impl fmt::Display for Screen {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(self.title())
    }
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct VerifyInfo {
    pub uid: String,
    pub model: String,
    pub rtt_ms: u64,
}

impl VerifyInfo {
    pub fn is_root(&self) -> bool {
        self.uid.trim() == "0"
    }
}

pub const LED_PRESETS: [Argb; 7] = [
    0xFF00E5FF, 0xFF2F81F7, 0xFF8B5CF6, 0xFFEF4444, 0xFFF59E0B, 0xFF22C55E, 0xFFFFFFFF,
];

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn formats_bytes_like_original() {
        assert_eq!(fmt_bytes(512), "512 B");
        assert_eq!(fmt_bytes(2048), "2.0 KB");
        assert_eq!(fmt_bytes(5 * 1024 * 1024), "5.0 MB");
        assert_eq!(fmt_bytes(3 * 1024 * 1024 * 1024), "3.00 GB");
    }

    #[test]
    fn compares_versions_numerically() {
        assert_eq!(cmp_ver("v1.6.10", "1.6.9"), std::cmp::Ordering::Greater);
        assert_eq!(cmp_ver("rust-v1.0.2", "1.0.2"), std::cmp::Ordering::Equal);
        assert_eq!(cmp_ver("", "0.0.1"), std::cmp::Ordering::Less);
    }

    #[test]
    fn extracts_host() {
        assert_eq!(host_of("https://192.168.31.1"), "192.168.31.1");
        assert_eq!(host_of("192.168.31.1:8443"), "192.168.31.1");
        assert_eq!(host_of("http://router.local/"), "router.local");
        assert_eq!(host_of("::::"), "192.168.31.1");
    }

    #[test]
    fn normalizes_base_url() {
        assert_eq!(normalize_base_url("192.168.31.1/").unwrap(), "https://192.168.31.1");
        assert_eq!(normalize_base_url("http://10.0.0.1").unwrap(), "https://10.0.0.1");
        assert!(normalize_base_url("   ").is_ok());
    }

    #[test]
    fn led_quantises_channels() {
        assert_eq!(quantize_argb(0xFF7F7F7F), 0xFF00_0000);
        assert_eq!(quantize_argb(0xFF808080), 0xFFFF_FFFF);
        assert_eq!(led_command_for(0xFFFF0000), "echo 255 > /sys/class/leds/led0_r/brightness; echo 0 > /sys/class/leds/led0_g/brightness; echo 0 > /sys/class/leds/led0_b/brightness");
    }

    #[test]
    fn brightness_scales_channels() {
        assert_eq!(scale_argb_by_brightness(0xFF808080, 0.5), 0xFF40_4040);
        assert_eq!(scale_argb_by_brightness(0xFFFFFFFF, 2.0), 0xFFFF_FFFF);
    }

    #[test]
    fn hsv_primary_colours() {
        assert_eq!(hsv_to_argb(0.0, 1.0, 1.0), 0xFFFF0000);
        assert_eq!(hsv_to_argb(120.0, 1.0, 1.0), 0xFF00FF00);
        assert_eq!(hsv_to_argb(240.0, 1.0, 1.0), 0xFF0000FF);
    }

    #[test]
    fn auth_error_classification() {
        assert!(is_auth_err("SSH auth failed"));
        assert!(is_auth_err("userauth password rejected"));
        assert!(!is_auth_err("connection refused"));
    }
}
