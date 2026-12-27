use super::action::FieldId;
use super::draw::Rect;
use crate::models::{DeviceInfo, FileEntry, UpdateState};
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

#[derive(Clone, Copy, Debug)]
pub struct AnimTrack {
    pub val: f32,
    pub vel: f32,
    pub target: f32,
    pub stiffness: f32,
    pub damping: f32,
    pub rate: f32,
    pub touched_at: f32,
}

#[derive(Clone, Debug)]
pub enum OverlaySnap {
    SshPass,
    Speed(DeviceInfo),
    Detail(DeviceInfo),
    Block,
    Forward,
    Redirect,
    DeleteRule(bool, String),
    Editor(String, String),
    Props(FileEntry),
    Reboot,
    RootPw,
    Update(UpdateState),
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
    pub page_spring_vel: f32,
    pub scroll_target: Option<(ScrollId, f32)>,
    pub scroll_blur_norm: f32,
    pub overscroll_bottom: f32,
    pub overscroll_bottom_vel: f32,
    pub pull_vel: f32,
    pub seg_range_vel: f32,
    pub seg_net_vel: f32,
    pub dock_vis_vel: f32,
    pub sheet_snap_vel: f32,
    pub device_blur_scale: f32,
    pub slow_frame_streak: u8,
    pub fast_frame_streak: u8,
    pub reduced_motion: bool,
    pub anim_led_preset_t: [f32; 7],
    pub overlay_shake_t: f32,
    pub overlay_error: Option<String>,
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
    pub hdr_vel: f32,
    pub tab_history: Vec<usize>,
    pub last_recorded_tab: usize,
    pub tab_visited: [bool; 5],
    pub tab_enter_t: [f32; 5],
    pub banner_t: f32,
    pub banner_vel: f32,
    pub banner_check_t: f32,
    pub last_banner_text: String,
    pub last_banner_color: u32,
    pub last_banner_ok: bool,
    pub seg_range_pos: f32,
    pub seg_net_pos: f32,
    pub boot_sw_t: f32,
    pub boot_sw_vel: f32,
    pub led_sw_t: f32,
    pub led_sw_vel: f32,
    pub anim_led_preset_vel: [f32; 7],
    pub dock_slot_vel: [f32; 5],
    pub anim_led_rgb: [f32; 3],
    pub anim_led_rgb_vel: [f32; 3],
    pub anim_led_brightness: f32,
    pub anim_exploit_prog: f32,
    pub anim_exploit_prog_vel: f32,
    pub anim_dl_prog: f32,
    pub anim_dl_prog_vel: f32,
    pub anim_term_rad: f32,
    pub anim_term_rad_vel: f32,
    pub anim_term_hpad: f32,
    pub anim_term_hpad_vel: f32,
    pub anim_term_scroll_btn: f32,
    pub anim_term_scroll_btn_vel: f32,
    pub term_scroll_target: Option<f32>,
    pub exploit_log_scroll: f32,
    pub exploit_log_max: f32,
    pub prev_logs_len: usize,
    pub prev_term_sugs: Vec<String>,
    pub prev_fm_path: String,
    pub fm_dir_enter_t: f32,
    pub fm_dir_enter_vel: f32,
    pub last_overlay: Option<OverlaySnap>,
    pub tracks: HashMap<String, AnimTrack>,
    pub horiz_scroll: HashMap<&'static str, f32>,
    pub horiz_max: HashMap<&'static str, f32>,
    pub horiz_rects: HashMap<&'static str, Rect>,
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
            page_spring_vel: 0.0,
            scroll_target: None,
            scroll_blur_norm: 0.0,
            overscroll_bottom: 0.0,
            overscroll_bottom_vel: 0.0,
            pull_vel: 0.0,
            seg_range_vel: 0.0,
            seg_net_vel: 0.0,
            dock_vis_vel: 0.0,
            sheet_snap_vel: 0.0,
            device_blur_scale: 1.0,
            slow_frame_streak: 0,
            fast_frame_streak: 0,
            reduced_motion: false,
            anim_led_preset_t: [0.0; 7],
            overlay_shake_t: -10.0,
            overlay_error: None,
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
            hdr_vel: 0.0,
            tab_history: Vec::new(),
            last_recorded_tab: 0,
            tab_visited: [true, false, false, false, false],
            tab_enter_t: [0.0, 0.0, 0.0, 0.0, 0.0],
            banner_t: 0.0,
            banner_vel: 0.0,
            banner_check_t: 0.0,
            last_banner_text: String::new(),
            last_banner_color: 0xFF22C55E,
            last_banner_ok: true,
            seg_range_pos: 0.0,
            seg_net_pos: 0.0,
            boot_sw_t: 0.0,
            boot_sw_vel: 0.0,
            led_sw_t: 0.0,
            led_sw_vel: 0.0,
            anim_led_preset_vel: [0.0; 7],
            dock_slot_vel: [0.0; 5],
            anim_led_rgb: [0.0, 229.0 / 255.0, 1.0],
            anim_led_rgb_vel: [0.0; 3],
            anim_led_brightness: 1.0,
            anim_exploit_prog: 0.0,
            anim_exploit_prog_vel: 0.0,
            anim_dl_prog: 0.0,
            anim_dl_prog_vel: 0.0,
            anim_term_rad: 16.0,
            anim_term_rad_vel: 0.0,
            anim_term_hpad: 14.0,
            anim_term_hpad_vel: 0.0,
            anim_term_scroll_btn: 0.0,
            anim_term_scroll_btn_vel: 0.0,
            term_scroll_target: None,
            exploit_log_scroll: 0.0,
            exploit_log_max: 0.0,
            prev_logs_len: 0,
            prev_term_sugs: Vec::new(),
            prev_fm_path: "/".to_string(),
            fm_dir_enter_t: 1.0,
            fm_dir_enter_vel: 0.0,
            last_overlay: None,
            tracks: HashMap::new(),
            horiz_scroll: HashMap::new(),
            horiz_max: HashMap::new(),
            horiz_rects: HashMap::new(),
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

    pub fn horiz_off(&self, id: &'static str) -> f32 {
        self.horiz_scroll.get(&id).copied().unwrap_or(0.0)
    }

    pub fn track_val(&self, key: &str, fallback: f32) -> f32 {
        self.tracks.get(key).map(|t| t.val).unwrap_or(fallback)
    }

    pub fn led_preview_color(&self) -> u32 {
        let r = (self.anim_led_rgb[0].clamp(0.0, 1.0) * 255.0).round() as u32;
        let g = (self.anim_led_rgb[1].clamp(0.0, 1.0) * 255.0).round() as u32;
        let b = (self.anim_led_rgb[2].clamp(0.0, 1.0) * 255.0).round() as u32;
        0xFF00_0000 | (r << 16) | (g << 8) | b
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
        if self.reduced_motion {
            return (1.0, 0.0, 1.0);
        }
        let raw = self.tab_enter_t.get(tab).copied().unwrap_or(1.0);
        let delay = (index.min(4) as f32) * 0.032;
        let t = ((raw - delay) / 0.28).clamp(0.0, 1.0);
        let ease = 1.0 - (1.0 - t).powi(3);
        let alpha = ease;
        let dy = (1.0 - ease) * 14.0;
        let scale = 0.988 + ease * 0.012;
        (alpha, dy, scale)
    }

    pub fn record_frame_ms(&mut self, dt_ms: f32) {
        if self.reduced_motion {
            self.device_blur_scale = 0.0;
            return;
        }
        if dt_ms > 28.0 {
            self.slow_frame_streak = self.slow_frame_streak.saturating_add(1);
            self.fast_frame_streak = 0;
            if self.slow_frame_streak >= 8 {
                self.device_blur_scale = (self.device_blur_scale - 0.25).max(0.0);
                self.slow_frame_streak = 0;
            }
        } else if (2.0..=18.0).contains(&dt_ms) {
            self.fast_frame_streak = self.fast_frame_streak.saturating_add(1);
            self.slow_frame_streak = 0;
            if self.fast_frame_streak >= 45 && self.device_blur_scale < 1.0 {
                self.device_blur_scale = (self.device_blur_scale + 0.25).min(1.0);
                self.fast_frame_streak = 0;
            }
        }
    }
}

pub fn spring_step(pos: &mut f32, vel: &mut f32, target: f32, stiffness: f32, damping_ratio: f32, dt: f32) {
    let dt = dt.clamp(0.0, 0.05);
    if dt <= 0.0 {
        return;
    }
    let steps = ((dt / 0.004).ceil() as usize).clamp(1, 10);
    let h = dt / steps as f32;
    let c = 2.0 * damping_ratio * stiffness.sqrt();
    for _ in 0..steps {
        let accel = stiffness * (target - *pos) - c * (*vel);
        *vel += accel * h;
        *pos += *vel * h;
    }
    if (target - *pos).abs() < 0.0012 && vel.abs() < 0.004 {
        *pos = target;
        *vel = 0.0;
    }
}

pub struct FrameCtx {
    pub time: f32,
    pub blink_on: bool,
    pub content_top: f32,
    pub content_bottom: f32,
    pub dock_hidden: bool,
    pub scroll_max: HashMap<ScrollId, f32>,
    pub exploit_log_max: f32,
    pub layout: HashMap<ScrollId, LayoutInfo>,
    pub rects: HashMap<&'static str, Rect>,
    pub wanted_tracks: Vec<(String, f32, f32, f32, f32, f32)>,
    pub horiz_max: HashMap<&'static str, f32>,
    pub horiz_rects: HashMap<&'static str, Rect>,
    pub width: f32,
    pub scale: f32,
}

impl FrameCtx {
    pub fn anim(&mut self, uis: &UiState, key: impl Into<String>, target: bool) -> f32 {
        let k = key.into();
        let tgt = if target { 1.0 } else { 0.0 };
        let val = uis.tracks.get(&k).map(|t| t.val).unwrap_or(tgt);
        self.wanted_tracks.push((k, tgt, val, 440.0, 0.85, 0.0));
        val
    }

    pub fn anim_spring(&mut self, uis: &UiState, key: impl Into<String>, target: f32, init: f32, stiffness: f32, damping: f32) -> f32 {
        let k = key.into();
        let val = uis.tracks.get(&k).map(|t| t.val).unwrap_or(init);
        self.wanted_tracks.push((k, target, init, stiffness, damping, 0.0));
        val
    }

    pub fn anim_rate(&mut self, uis: &UiState, key: impl Into<String>, target: f32, init: f32, rate: f32) -> f32 {
        let k = key.into();
        let val = uis.tracks.get(&k).map(|t| t.val).unwrap_or(init);
        self.wanted_tracks.push((k, target, init, 0.0, 0.0, rate));
        val
    }

    pub fn check_progress(&mut self, uis: &UiState, key: impl Into<String>, active: bool) -> f32 {
        let k = key.into();
        if !active {
            self.wanted_tracks.push((k, 0.0, 0.0, 0.0, 0.0, 100.0));
            return 0.0;
        }
        let val = uis.tracks.get(&k).map(|t| t.val).unwrap_or(0.0);
        self.wanted_tracks.push((k, 1.0, 0.0, 0.0, 0.0, 1.0 / 0.30));
        val.clamp(0.0, 1.0)
    }

    pub fn record_horiz(&mut self, id: &'static str, rect: Rect, content_w: f32) {
        let max = (content_w - rect.w).max(0.0);
        self.horiz_max.insert(id, max);
        if max > 1.0 {
            self.horiz_rects.insert(id, rect);
        }
    }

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
