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
    pub unlock_card_open: bool,
    pub expand_sys_tele: bool,
    pub expand_net_tele: bool,
    pub show_https_tooltip: bool,
    pub expanded_fw_rule: Option<String>,
    pub expanded_diag_idx: Option<usize>,
    pub reveal_fields: HashSet<FieldId>,
    pub log_expanded: bool,
    pub exploit_log_h: f32,
    pub show_disk_details: bool,
    pub show_diag_history: bool,
    pub show_fm_search: bool,
    pub show_svc_history: bool,
    pub show_svc_log: bool,
    pub term_show_search: bool,
    pub term_show_history: bool,
    pub term_show_style: bool,
    pub ime_visible: bool,
    pub dock_vis: f32,
    pub hdr_screen: usize,
    pub hdr_prev: usize,
    pub hdr_t: f32,
    pub tab_visited: [bool; 5],
    pub tab_enter_t: [f32; 5],
    pub banner_t: f32,
    pub banner_check_t: f32,
    pub last_banner_text: String,
    pub last_banner_color: u32,
    pub last_banner_ok: bool,
    pub seg_range_pos: f32,
    pub seg_net_pos: f32,
    pub boot_sw_t: f32,
    pub led_sw_t: f32,
    pub anim_cpu: f32,
    pub anim_ram_pct: f32,
    pub anim_dl_kb: f32,
    pub anim_ul_kb: f32,
    pub anim_disk_pct: f32,
    pub anim_dev_count: f32,
    pub overlay_t: f32,
    pub sheet_drag_y: f32,
    pub sheet_snap_y: f32,
    pub diag_copy_ack_until: f32,
    pub fm_path_ack_until: f32,
    pub term_copy_ack_until: f32,
    pub press_rect: Option<Rect>,
    pub press_pos: (f32, f32),
    pub press_t: f32,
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
    pub live_pulse_until: f32,
    pub press_delay: f32,
    pub page_vel_t: f32,
    pub dock_slot_t: [f32; 5],
    pub pull_offset: f32,
    pub anim_widgets: f32,
    pub anim_conn_details: f32,
    pub anim_unlock_card: f32,
    pub anim_sys_tele: f32,
    pub anim_net_tele: f32,
    pub anim_disk_details: f32,
    pub anim_https_tip: f32,
    pub anim_diag_hist: f32,
    pub anim_fm_search: f32,
    pub anim_fm_sel: f32,
    pub anim_svc_hist: f32,
    pub anim_term_search: f32,
    pub anim_term_hist: f32,
    pub anim_term_style: f32,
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
            unlock_card_open: true,
            expand_sys_tele: false,
            expand_net_tele: false,
            show_https_tooltip: false,
            expanded_fw_rule: None,
            expanded_diag_idx: None,
            reveal_fields: HashSet::new(),
            log_expanded: false,
            exploit_log_h: 130.0,
            show_disk_details: false,
            show_diag_history: false,
            show_fm_search: false,
            show_svc_history: false,
            show_svc_log: false,
            term_show_search: false,
            term_show_history: false,
            term_show_style: false,
            ime_visible: false,
            dock_vis: 0.0,
            hdr_screen: 0,
            hdr_prev: 0,
            hdr_t: 1.0,
            tab_visited: [true, false, false, false, false],
            tab_enter_t: [0.0, 0.0, 0.0, 0.0, 0.0],
            banner_t: 0.0,
            banner_check_t: 0.0,
            last_banner_text: String::new(),
            last_banner_color: 0xFF22C55E,
            last_banner_ok: true,
            seg_range_pos: 0.0,
            seg_net_pos: 0.0,
            boot_sw_t: 0.0,
            led_sw_t: 0.0,
            anim_cpu: 0.0,
            anim_ram_pct: 0.0,
            anim_dl_kb: 0.0,
            anim_ul_kb: 0.0,
            anim_disk_pct: 0.0,
            anim_dev_count: 0.0,
            overlay_t: 0.0,
            sheet_drag_y: 0.0,
            sheet_snap_y: 0.0,
            diag_copy_ack_until: 0.0,
            fm_path_ack_until: 0.0,
            term_copy_ack_until: 0.0,
            press_rect: None,
            press_pos: (0.0, 0.0),
            press_t: 0.0,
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
            live_pulse_until: -10.0,
            press_delay: 0.0,
            page_vel_t: -10.0,
            dock_slot_t: [1.0, 0.0, 0.0, 0.0, 0.0],
            pull_offset: 0.0,
            anim_widgets: 0.0,
            anim_conn_details: 0.0,
            anim_unlock_card: 1.0,
            anim_sys_tele: 0.0,
            anim_net_tele: 0.0,
            anim_disk_details: 0.0,
            anim_https_tip: 0.0,
            anim_diag_hist: 0.0,
            anim_fm_search: 0.0,
            anim_fm_sel: 0.0,
            anim_svc_hist: 0.0,
            anim_term_search: 0.0,
            anim_term_hist: 0.0,
            anim_term_style: 0.0,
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

    pub fn press_frac(&self, r: Rect) -> f32 {
        let Some(pr) = self.press_rect else {
            return 0.0;
        };
        if (pr.x - r.x).abs() < 2.0
            && (pr.y - r.y).abs() < 2.0
            && (pr.w - r.w).abs() < 2.0
            && (pr.h - r.h).abs() < 2.0
        {
            self.press_t
        } else {
            0.0
        }
    }

    pub fn card_enter(&self, tab: usize, index: usize) -> (f32, f32, f32) {
        let raw = self.tab_enter_t.get(tab).copied().unwrap_or(1.0);
        let delay = (index.min(4) as f32) * 0.032;
        let t = ((raw - delay) / 0.28).clamp(0.0, 1.0);
        let ease = 1.0 - (1.0 - t).powi(3);
        let alpha = ease;
        let dy = (1.0 - ease) * 14.0;
        let scale = 0.988 + ease * 0.012;
        (alpha, dy, scale)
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
