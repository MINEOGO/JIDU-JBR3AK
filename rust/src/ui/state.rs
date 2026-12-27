use super::action::FieldId;
use super::draw::Rect;
use std::collections::{HashMap, HashSet};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum ScrollId {
    Overview,
    Terminal,
    Network,
    Files,
    Controls,
    Overlay,
    Editor,
}

#[derive(Clone, Debug, PartialEq)]
pub enum Dialog {
    None,
    SpeedLimit,
    BlockIp,
    PortForward,
    Redirect,
    DeleteRule(bool, String),
    Reboot,
    RootPassword,
    Update,
}

pub struct UiState {
    pub focus: Option<FieldId>,
    pub time: f32,
    pub blink_on: bool,
    pub scroll: HashMap<ScrollId, f32>,
    pub scroll_max: HashMap<ScrollId, f32>,
    pub screen: usize,
    pub page_pos: f32,
    pub page_target: usize,
    pub page_velocity: f32,
    pub widgets_open: bool,
    pub conn_details_open: bool,
    pub show_disk_details: bool,
    pub show_diag_history: bool,
    pub show_fm_search: bool,
    pub show_svc_history: bool,
    pub show_svc_log: bool,
    pub term_show_history: bool,
    pub term_show_style: bool,
    pub expanded_devices: HashSet<String>,
    pub dialog: Dialog,
    pub block_ip: String,
    pub block_port: String,
    pub fwd_ext: String,
    pub fwd_ip: String,
    pub fwd_port: String,
    pub redir_src: String,
    pub redir_port: String,
    pub redir_dst: String,
    pub root_pw: String,
    pub jailbreak_shake_t: f32,
    pub term_shake_t: f32,
    pub copy_ack_until: f32,
    pub update_sheet: bool,
    pub term_scroll: f32,
    pub term_out_len: usize,
    pub editor_scroll: f32,
    pub conn_banner_vis: f32,
    pub dock_pulse_t: f32,
    pub dock_pulse_idx: usize,
    pub last_layout: HashMap<ScrollId, LayoutInfo>,
    pub rects: HashMap<&'static str, Rect>,
    pub debug_overlay: bool,
}

#[derive(Clone, Copy, Default)]
pub struct LayoutInfo {
    pub content_h: f32,
    pub view_h: f32,
}

impl UiState {
    pub fn new() -> Self {
        Self {
            focus: None,
            time: 0.0,
            blink_on: true,
            scroll: HashMap::new(),
            scroll_max: HashMap::new(),
            screen: 0,
            page_pos: 0.0,
            page_target: 0,
            page_velocity: 0.0,
            widgets_open: false,
            conn_details_open: false,
            show_disk_details: false,
            show_diag_history: false,
            show_fm_search: false,
            show_svc_history: false,
            show_svc_log: true,
            term_show_history: true,
            term_show_style: true,
            expanded_devices: HashSet::new(),
            dialog: Dialog::None,
            block_ip: String::new(),
            block_port: String::new(),
            fwd_ext: String::new(),
            fwd_ip: String::new(),
            fwd_port: String::new(),
            redir_src: String::new(),
            redir_port: String::new(),
            redir_dst: String::new(),
            root_pw: String::new(),
            jailbreak_shake_t: -10.0,
            term_shake_t: -10.0,
            copy_ack_until: 0.0,
            update_sheet: false,
            term_scroll: 0.0,
            term_out_len: 0,
            editor_scroll: 0.0,
            conn_banner_vis: 0.0,
            dock_pulse_t: -10.0,
            dock_pulse_idx: 0,
            last_layout: HashMap::new(),
            rects: HashMap::new(),
            debug_overlay: false,
        }
    }

    pub fn scroll_off(&self, id: ScrollId) -> f32 {
        self.scroll.get(&id).copied().unwrap_or(0.0)
    }

    pub fn scroll_max_of(&self, id: ScrollId) -> f32 {
        self.scroll_max.get(&id).copied().unwrap_or(0.0)
    }

    pub fn clamp_scroll(&mut self, id: ScrollId) {
        let max = self.scroll_max.get(&id).copied().unwrap_or(0.0).max(0.0);
        let cur = self.scroll.entry(id).or_insert(0.0);
        if *cur > max {
            *cur = max;
        }
        if *cur < 0.0 {
            *cur = 0.0;
        }
    }

    pub fn is_open(&self, id: FieldId) -> bool {
        self.focus == Some(id)
    }
}

pub struct FrameCtx {
    pub time: f32,
    pub blink_on: bool,
    pub content_top: f32,
    pub content_bottom: f32,
    pub dock_hidden: bool,
    pub scroll_max: HashMap<ScrollId, f32>,
    pub layout: HashMap<ScrollId, LayoutInfo>,
    pub rects: HashMap<&'static str, Rect>,
    pub width: f32,
    pub scale: f32,
}

impl FrameCtx {
    pub fn record_scroll(&mut self, id: ScrollId, content_h: f32, view_h: f32) {
        let max = (content_h - view_h).max(0.0);
        self.scroll_max.insert(id, max);
        self.layout.insert(
            id,
            LayoutInfo {
                content_h,
                view_h,
            },
        );
    }
}

pub fn shake_offset(time: f32, start: f32) -> f32 {
    let dt = time - start;
    if dt < 0.0 || dt > 0.42 {
        return 0.0;
    }
    let amp = 7.0 * (1.0 - dt / 0.42);
    (dt * 46.0).sin() * amp
}

pub fn fmt_session(secs: u64) -> String {
    format!("{:02}:{:02}", secs / 60, secs % 60)
}
