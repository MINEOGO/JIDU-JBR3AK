use super::action::{Action, FieldId};
use super::draw::*;
use super::icons::{self, Icon};
use super::overlays;
use super::screens;
use super::state::{spring_step, AnimTrack, FrameCtx, ScrollId, UiState};
use crate::app::controller::Action as CoreAction;
use crate::app::state::AppState;
use crate::app::Controller;
use crate::models::{hsv_to_argb, NetSection, Screen, UpdateState};
use crate::network::devices::SPEED_RATES;
use crate::platform::{HapticKind, Platform};
use crate::services::manager::SERVICE_OPS;
use std::sync::Arc;
use std::time::{Duration, Instant};

const DOCK_H: f32 = 58.0;
const HEADER_H: f32 = 54.0;
const DOCK_GAP: f32 = 12.0;
const DOCK_MARGIN: f32 = 18.0;
const LONG_PRESS_S: f32 = 0.45;
const DRAG_THRESHOLD: f32 = 10.0;

#[derive(Clone, Copy, PartialEq, Eq)]
enum DragMode {
    None,
    Vertical(ScrollId),
    HorizScroll(&'static str),
    TermScroll,
    ConsoleScroll,
    Slider,
    Wheel,
    Pager,
    SheetDrag,
}

struct PointerState {
    active: bool,
    down_x: f32,
    down_y: f32,
    drag_origin_x: f32,
    drag_origin_y: f32,
    last_x: f32,
    last_y: f32,
    down_inst: Instant,
    last_inst: Instant,
    start_t: f32,
    samples: [(f32, f32, Instant); 8],
    sample_len: usize,
    sample_idx: usize,
    moved: bool,
    long_fired: bool,
    mode: DragMode,
    scroll_at_down: f32,
    term_at_down: f32,
    horiz_at_down: f32,
    console_at_down: f32,
    page_base: f32,
    hit: Option<Hit>,
}

impl PointerState {
    fn new() -> Self {
        let now = Instant::now();
        Self {
            active: false,
            down_x: 0.0,
            down_y: 0.0,
            drag_origin_x: 0.0,
            drag_origin_y: 0.0,
            last_x: 0.0,
            last_y: 0.0,
            down_inst: now,
            last_inst: now,
            start_t: 0.0,
            samples: [(0.0, 0.0, now); 8],
            sample_len: 0,
            sample_idx: 0,
            moved: false,
            long_fired: false,
            mode: DragMode::None,
            scroll_at_down: 0.0,
            term_at_down: 0.0,
            horiz_at_down: 0.0,
            console_at_down: 0.0,
            page_base: 0.0,
            hit: None,
        }
    }

    fn push_sample(&mut self, x: f32, y: f32, now: Instant) {
        self.samples[self.sample_idx] = (x, y, now);
        self.sample_idx = (self.sample_idx + 1) % 8;
        if self.sample_len < 8 {
            self.sample_len += 1;
        }
        self.last_x = x;
        self.last_y = y;
        self.last_inst = now;
    }

    fn velocity(&self) -> (f32, f32) {
        if self.sample_len < 2 || self.last_inst.elapsed() > Duration::from_millis(75) {
            return (0.0, 0.0);
        }
        let newest_idx = (self.sample_idx + 7) % 8;
        let (nx, ny, nt) = self.samples[newest_idx];
        let mut best = None;
        for back in 1..self.sample_len {
            let idx = (self.sample_idx + 7 - back) % 8;
            let (ox, oy, ot) = self.samples[idx];
            let dt = nt.saturating_duration_since(ot).as_secs_f32();
            if dt >= 0.004 && dt <= 0.10 {
                best = Some((ox, oy, dt));
                if dt >= 0.045 {
                    break;
                }
            }
        }
        let Some((ox, oy, dt)) = best else {
            return (0.0, 0.0);
        };
        let vx = ((nx - ox) / dt).clamp(-5000.0, 5000.0);
        let vy = ((ny - oy) / dt).clamp(-5000.0, 5000.0);
        (vx, vy)
    }
}

pub struct App {
    pub state: AppState,
    pub uis: UiState,
    pub controller: Controller,
    pub platform: Arc<dyn Platform>,
    ptr: PointerState,
    scroll_vel: f32,
    prev_page_pos: f32,
    last_hits: Vec<Hit>,
    pub width: f32,
    pub height: f32,
    pub top_inset: f32,
    pub bottom_inset: f32,
    pub scale: f32,
}

impl App {
    pub fn new(state: AppState, platform: Arc<dyn Platform>, wake: crate::app::Wake) -> Self {
        let controller = Controller::new(wake);
        Self {
            state,
            uis: UiState::new(),
            controller,
            platform,
            ptr: PointerState::new(),
            scroll_vel: 0.0,
            prev_page_pos: 0.0,
            last_hits: Vec::new(),
            width: 360.0,
            height: 720.0,
            top_inset: 0.0,
            bottom_inset: 0.0,
            scale: 2.0,
        }
    }

    pub fn resize(&mut self, width: f32, height: f32, top: f32, bottom: f32, scale: f32) {
        self.width = width.max(1.0);
        self.height = height.max(1.0);
        self.top_inset = top;
        self.bottom_inset = bottom;
        self.scale = scale;
    }

    pub fn advance(&mut self, dt: f32) {
        let dt = dt.clamp(0.0, 0.1);
        self.uis.time += dt;
        self.uis.blink_on = ((self.uis.time / 0.52).floor() as i64) % 2 == 0;
        self.advance_pointer(dt);
        self.advance_scroll_fling(dt);
        self.advance_page(dt);
        self.advance_motion(dt);
        self.sync_modal_focus();
    }

    fn push_tab_history(&mut self, cur: usize) {
        if cur != self.uis.last_recorded_tab {
            if self.uis.tab_history.last().copied() != Some(self.uis.last_recorded_tab) {
                self.uis.tab_history.push(self.uis.last_recorded_tab);
            }
            if self.uis.tab_history.len() > 12 {
                self.uis.tab_history.remove(0);
            }
            self.uis.last_recorded_tab = cur;
        }
    }

    fn advance_motion(&mut self, dt: f32) {
        let k_fast = 1.0 - (-dt * 18.0).exp();
        let k_spring = 1.0 - (-dt * 14.0).exp();
        let k_num = 1.0 - (-dt * 8.5).exp();

        let cur = self.uis.screen;
        self.push_tab_history(cur);
        if cur != self.uis.hdr_screen {
            self.uis.hdr_prev = self.uis.hdr_screen;
            self.uis.hdr_screen = cur;
            self.uis.hdr_t = 0.0;
            self.uis.hdr_vel = 0.0;
        } else if self.uis.hdr_t < 1.0 || self.uis.hdr_vel.abs() > 0.002 {
            spring_step(&mut self.uis.hdr_t, &mut self.uis.hdr_vel, 1.0, 440.0, 0.85, dt);
        }

        if !self.uis.tab_visited[cur] {
            self.uis.tab_visited[cur] = true;
            self.uis.tab_enter_t[cur] = 0.0;
        }
        for i in 0..5 {
            if self.uis.tab_visited[i] && self.uis.tab_enter_t[i] < 0.6 {
                self.uis.tab_enter_t[i] = (self.uis.tab_enter_t[i] + dt).min(0.6);
            }
        }

        let overlay = overlays::active(&self.state);
        if overlay {
            self.uis.last_overlay = overlays::snapshot(&self.state);
        } else if self.uis.overlay_t <= 0.01 {
            self.uis.last_overlay = None;
        }
        let dock_should_show = !self.state.term_expanded && !self.uis.ime_visible && self.uis.focus.is_none() && !overlay;
        let dock_target = if dock_should_show { 1.0 } else { 0.0 };
        spring_step(&mut self.uis.dock_vis, &mut self.uis.dock_vis_vel, dock_target, 440.0, 0.85, dt);

        if let Some(b) = self.state.banner_active().cloned() {
            let is_new = self.uis.last_banner_text != b.text;
            self.uis.last_banner_text = b.text;
            self.uis.last_banner_color = b.color;
            self.uis.last_banner_ok = b.is_success;
            if is_new {
                self.uis.banner_check_t = 0.0;
            }
            spring_step(&mut self.uis.banner_t, &mut self.uis.banner_vel, 1.0, 460.0, 0.68, dt);
            self.uis.banner_check_t = (self.uis.banner_check_t + dt / 0.30).min(1.0);
        } else {
            self.uis.banner_vel = 0.0;
            self.uis.banner_t += (0.0 - self.uis.banner_t) * k_fast;
            if self.uis.banner_t < 0.01 {
                self.uis.banner_t = 0.0;
                self.uis.banner_check_t = 0.0;
            }
        }

        let net_t = self.state.net_section as usize as f32;
        spring_step(&mut self.uis.seg_net_pos, &mut self.uis.seg_net_vel, net_t, 520.0, 0.78, dt);
        let rng_t = self.state.telemetry_range_idx as f32;
        spring_step(&mut self.uis.seg_range_pos, &mut self.uis.seg_range_vel, rng_t, 520.0, 0.78, dt);

        let boot_t = if self.state.boot_ssh { 1.0 } else { 0.0 };
        spring_step(&mut self.uis.boot_sw_t, &mut self.uis.boot_sw_vel, boot_t, 460.0, 0.68, dt);
        let led_t = if self.state.led_enabled { 1.0 } else { 0.0 };
        spring_step(&mut self.uis.led_sw_t, &mut self.uis.led_sw_vel, led_t, 460.0, 0.68, dt);
        for (i, &c) in super::screens::controls::PRESETS.iter().enumerate() {
            let sel = if self.state.led_enabled && self.state.led_base_color == c { 1.0 } else { 0.0 };
            spring_step(&mut self.uis.anim_led_preset_t[i], &mut self.uis.anim_led_preset_vel[i], sel, 460.0, 0.68, dt);
        }
        let eff_c = self.state.effective_led_color();
        let tgt_rgb = [
            ((eff_c >> 16) & 0xFF) as f32 / 255.0,
            ((eff_c >> 8) & 0xFF) as f32 / 255.0,
            (eff_c & 0xFF) as f32 / 255.0,
        ];
        for ch in 0..3 {
            spring_step(&mut self.uis.anim_led_rgb[ch], &mut self.uis.anim_led_rgb_vel[ch], tgt_rgb[ch], 440.0, 0.85, dt);
        }
        let k_slider = 1.0 - (-dt * 26.0).exp();
        self.uis.anim_led_brightness += (self.state.led_brightness - self.uis.anim_led_brightness) * k_slider;
        if (self.state.led_brightness - self.uis.anim_led_brightness).abs() < 0.001 {
            self.uis.anim_led_brightness = self.state.led_brightness;
        }
        spring_step(&mut self.uis.anim_exploit_prog, &mut self.uis.anim_exploit_prog_vel, self.state.exploit_progress.clamp(0.0, 1.0), 440.0, 0.85, dt);
        let dl_tgt = match &self.state.update_state {
            UpdateState::Downloading { progress, .. } => progress.clamp(0.0, 1.0),
            _ => 0.0,
        };
        spring_step(&mut self.uis.anim_dl_prog, &mut self.uis.anim_dl_prog_vel, dl_tgt, 440.0, 0.85, dt);

        let term_rad_t = if self.state.term_expanded { 22.0 } else { 16.0 };
        spring_step(&mut self.uis.anim_term_rad, &mut self.uis.anim_term_rad_vel, term_rad_t, 440.0, 0.85, dt);
        let term_hpad_t = if self.state.term_expanded { 6.0 } else { 14.0 };
        spring_step(&mut self.uis.anim_term_hpad, &mut self.uis.anim_term_hpad_vel, term_hpad_t, 440.0, 0.85, dt);
        let max_tscroll = self.uis.scroll_max_of(ScrollId::Terminal);
        let cur_tscroll = self.uis.term_scroll.clamp(0.0, max_tscroll);
        let scroll_btn_t = if max_tscroll > 36.0 && cur_tscroll > 24.0 { 1.0 } else { 0.0 };
        if scroll_btn_t > 0.5 {
            spring_step(&mut self.uis.anim_term_scroll_btn, &mut self.uis.anim_term_scroll_btn_vel, 1.0, 460.0, 0.68, dt);
        } else {
            self.uis.anim_term_scroll_btn_vel = 0.0;
            self.uis.anim_term_scroll_btn += (0.0 - self.uis.anim_term_scroll_btn) * k_fast;
            if self.uis.anim_term_scroll_btn < 0.01 {
                self.uis.anim_term_scroll_btn = 0.0;
            }
        }
        if self.state.term_out.len() != self.uis.term_out_len {
            let was_at_bottom = self.uis.term_scroll <= 28.0;
            self.uis.term_out_len = self.state.term_out.len();
            if was_at_bottom && self.uis.term_scroll > 0.5 {
                self.uis.term_scroll_target = Some(0.0);
            }
        }
        if let Some(tgt) = self.uis.term_scroll_target {
            let k_ts = 1.0 - (-dt * 18.0).exp();
            self.uis.term_scroll += (tgt - self.uis.term_scroll) * k_ts;
            if (tgt - self.uis.term_scroll).abs() < 0.6 {
                self.uis.term_scroll = tgt;
                self.uis.term_scroll_target = None;
            }
        }

        if self.state.logs.len() != self.uis.prev_logs_len {
            self.uis.prev_logs_len = self.state.logs.len();
            self.uis.exploit_log_scroll = self.uis.exploit_log_max;
        }
        let cur_sugs = super::screens::terminal::matching_suggestions(&self.state.term_cmd);
        if !cur_sugs.is_empty() {
            self.uis.prev_term_sugs = cur_sugs.into_iter().map(|s| s.to_string()).collect();
        }
        if self.state.fm_path != self.uis.prev_fm_path {
            self.uis.prev_fm_path = self.state.fm_path.clone();
            self.uis.fm_dir_enter_t = 0.0;
            self.uis.fm_dir_enter_vel = 0.0;
        }
        if self.uis.fm_dir_enter_t < 1.0 || self.uis.fm_dir_enter_vel.abs() > 0.002 {
            spring_step(&mut self.uis.fm_dir_enter_t, &mut self.uis.fm_dir_enter_vel, 1.0, 440.0, 0.85, dt);
        }

        let nearest = self.uis.page_pos.round().clamp(0.0, 4.0) as usize;
        for i in 0..5 {
            let tgt = if i == nearest { 1.0 } else { 0.0 };
            spring_step(&mut self.uis.dock_slot_t[i], &mut self.uis.dock_slot_vel[i], tgt, 460.0, 0.68, dt);
        }

        let now_t = self.uis.time;
        for tr in self.uis.tracks.values_mut() {
            if tr.rate > 0.0 {
                let d = tr.target - tr.val;
                let step = tr.rate * dt;
                if d.abs() <= step {
                    tr.val = tr.target;
                } else {
                    tr.val += d.signum() * step;
                }
                tr.vel = 0.0;
            } else {
                spring_step(&mut tr.val, &mut tr.vel, tr.target, tr.stiffness, tr.damping, dt);
            }
        }
        self.uis.tracks.retain(|_, tr| {
            now_t - tr.touched_at < 4.0 || (tr.val - tr.target).abs() > 0.002 || tr.vel.abs() > 0.004
        });

        step_bool(&mut self.uis.anim_widgets, self.uis.widgets_open, k_spring);
        step_bool(&mut self.uis.anim_conn_details, self.uis.conn_details_open, k_spring);
        step_bool(&mut self.uis.anim_unlock_card, self.uis.unlock_card_open, k_spring);
        step_bool(&mut self.uis.anim_sys_tele, self.uis.expand_sys_tele, k_spring);
        step_bool(&mut self.uis.anim_net_tele, self.uis.expand_net_tele, k_spring);
        step_bool(&mut self.uis.anim_disk_details, self.uis.show_disk_details, k_spring);
        step_bool(&mut self.uis.anim_https_tip, self.uis.show_https_tooltip, k_spring);
        step_bool(&mut self.uis.anim_diag_hist, self.uis.show_diag_history, k_spring);
        step_bool(&mut self.uis.anim_fm_search, self.uis.show_fm_search, k_spring);
        step_bool(&mut self.uis.anim_fm_sel, self.state.fm_selection_mode, k_spring);
        step_bool(&mut self.uis.anim_svc_hist, self.uis.show_svc_history, k_spring);
        step_bool(&mut self.uis.anim_term_search, self.uis.term_show_search, k_spring);
        step_bool(&mut self.uis.anim_term_hist, self.uis.term_show_history, k_spring);
        step_bool(&mut self.uis.anim_term_style, self.uis.term_show_style, k_spring);

        if !matches!(self.ptr.mode, DragMode::Vertical(_)) {
            if self.uis.pull_offset > 0.0 || self.uis.pull_vel.abs() > 0.001 {
                spring_step(&mut self.uis.pull_offset, &mut self.uis.pull_vel, 0.0, 440.0, 0.84, dt);
                if self.uis.pull_offset < 0.35 && self.uis.pull_vel.abs() < 1.0 {
                    self.uis.pull_offset = 0.0;
                    self.uis.pull_vel = 0.0;
                }
            }
            if self.uis.overscroll_bottom > 0.0 || self.uis.overscroll_bottom_vel.abs() > 0.001 {
                spring_step(&mut self.uis.overscroll_bottom, &mut self.uis.overscroll_bottom_vel, 0.0, 460.0, 0.84, dt);
                if self.uis.overscroll_bottom < 0.35 && self.uis.overscroll_bottom_vel.abs() < 1.0 {
                    self.uis.overscroll_bottom = 0.0;
                    self.uis.overscroll_bottom_vel = 0.0;
                }
            }
        }

        let lh_target = if self.uis.log_expanded { 230.0 } else { 130.0 };
        self.uis.exploit_log_h += (lh_target - self.uis.exploit_log_h) * k_spring;
        if (lh_target - self.uis.exploit_log_h).abs() < 0.2 {
            self.uis.exploit_log_h = lh_target;
        }

        self.uis.anim_cpu += (self.state.cpu_raw - self.uis.anim_cpu) * k_num;
        self.uis.anim_ram_pct += (self.state.ram_pct as f32 - self.uis.anim_ram_pct) * k_num;
        self.uis.anim_dl_kb += (self.state.dl_raw_kb - self.uis.anim_dl_kb) * k_num;
        self.uis.anim_ul_kb += (self.state.ul_raw_kb - self.uis.anim_ul_kb) * k_num;
        self.uis.anim_disk_pct += (self.state.disk_pct as f32 - self.uis.anim_disk_pct) * k_num;
        let dev_n = crate::network::devices::filter_devices(
            &self.state.devices,
            &self.state.device_query,
            self.state.device_sort_idx,
            self.state.device_filter_blocked,
        )
        .len() as f32;
        self.uis.anim_dev_count += (dev_n - self.uis.anim_dev_count) * k_fast;

        let ov_target = if overlay { 1.0 } else { 0.0 };
        self.uis.overlay_t += (ov_target - self.uis.overlay_t) * k_fast;
        if self.ptr.mode != DragMode::SheetDrag {
            spring_step(&mut self.uis.sheet_snap_y, &mut self.uis.sheet_snap_vel, self.uis.sheet_drag_y, 440.0, 0.85, dt);
            if !overlay {
                self.uis.sheet_drag_y = 0.0;
                self.uis.sheet_snap_y = 0.0;
                self.uis.sheet_snap_vel = 0.0;
            }
        } else {
            self.uis.sheet_snap_y = self.uis.sheet_drag_y;
            self.uis.sheet_snap_vel = 0.0;
        }

        let sb_target = if self.scroll_vel.abs() > 750.0 {
            ((self.scroll_vel.abs() - 750.0) / 2200.0).clamp(0.0, 1.0)
        } else {
            0.0
        };
        self.uis.scroll_blur_norm += (sb_target - self.uis.scroll_blur_norm) * (1.0 - (-dt * 16.0).exp());
        if sb_target == 0.0 && self.uis.scroll_blur_norm < 0.02 {
            self.uis.scroll_blur_norm = 0.0;
        }

        let page_delta = (self.uis.page_pos - self.prev_page_pos).abs();
        self.prev_page_pos = self.uis.page_pos;
        if page_delta > 0.0002 && dt > 0.0005 {
            let inst_norm = ((page_delta / dt) / 11.0).clamp(0.0, 1.0);
            self.uis.page_velocity = self.uis.page_velocity * 0.4 + inst_norm * 0.6;
            self.uis.page_vel_t = self.uis.time;
        } else if self.uis.time - self.uis.page_vel_t > 0.045 || self.page_settled() {
            self.uis.page_velocity = 0.0;
        }

        let press_ready = self.ptr.down_inst.elapsed().as_secs_f32() >= self.uis.press_delay;
        let press_target = if self.ptr.active && self.uis.press_rect.is_some() && !self.ptr.moved && press_ready {
            1.0
        } else {
            0.0
        };
        self.uis.press_t += (press_target - self.uis.press_t) * (1.0 - (-dt * 24.0).exp());
        if press_target == 0.0 && self.uis.press_t < 0.02 {
            self.uis.press_t = 0.0;
            self.uis.press_rect = None;
        }
    }

    fn sync_modal_focus(&mut self) {
        if self.state.ssh_pass_prompt && self.uis.focus != Some(FieldId::SshPassDraft) {
            self.focus_field(Some(FieldId::SshPassDraft));
        }
    }

    fn advance_pointer(&mut self, dt: f32) {
        if !self.ptr.active || self.ptr.mode != DragMode::None || self.ptr.long_fired {
            return;
        }
        if self.uis.time - self.ptr.start_t >= LONG_PRESS_S {
            if let Some(hit) = self.ptr.hit.clone() {
                if let Some(long) = hit.long {
                    self.ptr.long_fired = true;
                    self.platform.haptic(HapticKind::LongPress);
                    self.dispatch(long);
                }
            }
        }
        let _ = dt;
    }

    fn advance_scroll_fling(&mut self, dt: f32) {
        if let Some((id, tgt)) = self.uis.scroll_target {
            let cur = self.uis.scroll_off(id);
            let k = 1.0 - (-dt * 16.0).exp();
            let next = cur + (tgt - cur) * k;
            if (tgt - next).abs() < 0.6 {
                self.uis.scroll.insert(id, tgt);
                self.uis.scroll_target = None;
            } else {
                self.uis.scroll.insert(id, next);
            }
            self.scroll_vel = 0.0;
            return;
        }
        if self.ptr.active || self.scroll_vel.abs() < 10.0 {
            self.scroll_vel = 0.0;
            return;
        }
        let id = self.screen_scroll_id();
        let cur = self.uis.scroll_off(id);
        let max = self.uis.scroll_max_of(id);
        let next = (cur + self.scroll_vel * dt).clamp(0.0, max);
        self.uis.scroll.insert(id, next);
        self.scroll_vel *= (-dt * 3.1).exp();
        if next <= 0.0 || next >= max {
            self.scroll_vel = 0.0;
        }
    }

    fn advance_page(&mut self, dt: f32) {
        if self.ptr.active && self.ptr.mode == DragMode::Pager {
            return;
        }
        let target = self.uis.page_target as f32;
        if (target - self.uis.page_pos).abs() > 0.0012 || self.uis.page_spring_vel.abs() > 0.004 {
            spring_step(&mut self.uis.page_pos, &mut self.uis.page_spring_vel, target, 440.0, 0.86, dt);
        } else {
            self.uis.page_pos = target;
            self.uis.page_spring_vel = 0.0;
            self.uis.page_velocity = 0.0;
        }
        self.uis.page_pos = self.uis.page_pos.clamp(0.0, 4.0);
        self.uis.screen = self.uis.page_target.min(4);
        if self.page_settled() {
            self.trigger_tab_loads(self.uis.screen);
        }
    }

    fn trigger_tab_loads(&mut self, tab: usize) {
        if !self.state.is_verified {
            return;
        }
        if tab == 2 {
            if self.state.devices.is_empty() && !self.state.loading_devices {
                self.controller.dispatch(CoreAction::LoadDevices, &mut self.state, self.platform.as_ref());
            }
            if self.state.fw_rules.is_empty() && !self.state.loading_fw {
                self.controller.dispatch(CoreAction::LoadFirewall, &mut self.state, self.platform.as_ref());
            }
        } else if tab == 3 && self.state.fm_entries.is_empty() && !self.state.loading_files {
            let p = self.state.fm_path.clone();
            self.controller.dispatch(CoreAction::LoadDir { path: p, push_back: false }, &mut self.state, self.platform.as_ref());
        }
    }

    fn page_settled(&self) -> bool {
        (self.uis.page_pos - self.uis.page_target as f32).abs() < 0.002
    }

    fn screen_scroll_id(&self) -> ScrollId {
        match self.uis.page_target {
            0 => ScrollId::Overview,
            1 => ScrollId::Terminal,
            2 => ScrollId::Network,
            3 => ScrollId::Files,
            _ => ScrollId::Controls,
        }
    }

    pub fn drain_background(&mut self) -> bool {
        let banner_before = self.state.banner_active().is_some();
        let expired = self.state.expire_banner();
        let drained = self.controller.drain(&mut self.state, self.platform.as_ref());
        if drained {
            self.uis.live_pulse_until = self.uis.time + 1.1;
        }
        let screen_active = self.uis.screen == 0 && self.page_settled();
        self.controller
            .tick(&mut self.state, self.platform.as_ref(), screen_active);
        if self.state.ssh_pass_prompt && self.uis.focus.is_none() {
            self.focus_field(Some(FieldId::SshPassDraft));
            return true;
        }
        let banner_after = self.state.banner_active().is_some();
        drained || expired || banner_before != banner_after
    }

    pub fn pump(&mut self, dt: f32) -> bool {
        self.advance(dt);
        self.drain_background()
    }

    pub fn is_dragging_pager(&self) -> bool {
        self.ptr.active && self.ptr.mode == DragMode::Pager
    }

    pub fn idle_wait(&self) -> Duration {
        if self.is_animating() {
            return Duration::from_millis(8);
        }
        let terminal_cursor = self.uis.page_target == 1 && self.page_settled() && self.state.is_app_foreground;
        if terminal_cursor {
            let phase = self.uis.time % 0.52;
            let rem_ms = (((0.52 - phase) * 1000.0).ceil() as u64).clamp(16, 250);
            return Duration::from_millis(rem_ms);
        }
        if self.state.banner_until.is_some() {
            return Duration::from_millis(120);
        }
        Duration::from_millis(250)
    }

    pub fn is_animating(&self) -> bool {
        let st = &self.state;
        let page_moving = (self.uis.page_pos - self.uis.page_target as f32).abs() > 0.002 || self.is_dragging_pager();
        let focus = self.uis.focus.is_some();
        let scroll_fling = self.scroll_vel.abs() >= 10.0 || self.uis.scroll_target.is_some() || self.uis.term_scroll_target.is_some();
        let hdr_anim = (self.uis.hdr_t - 1.0).abs() > 0.003 || self.uis.hdr_vel.abs() > 0.005;
        let tab_enter = self.uis.tab_enter_t.iter().enumerate().any(|(i, t)| self.uis.tab_visited[i] && *t < 0.599);
        let fm_anim = (self.uis.fm_dir_enter_t - 1.0).abs() > 0.003 || self.uis.fm_dir_enter_vel.abs() > 0.005;
        let dock_anim = (self.uis.dock_vis - 0.0).abs() > 0.01 && (self.uis.dock_vis - 1.0).abs() > 0.01;
        let banner_target = if st.banner_active().is_some() { 1.0 } else { 0.0 };
        let banner_anim = (self.uis.banner_t - banner_target).abs() > 0.01
            || (st.banner_active().is_some() && self.uis.banner_check_t < 0.999);
        let seg_anim = (self.uis.seg_net_pos - self.state.net_section as usize as f32).abs() > 0.004
            || (self.uis.seg_range_pos - self.state.telemetry_range_idx as f32).abs() > 0.004;
        let ov_anim = (self.uis.overlay_t - if overlays::active(st) { 1.0 } else { 0.0 }).abs() > 0.01;
        let press_anim = self.uis.press_t > 0.01
            || (self.ptr.active && self.uis.press_rect.is_some() && !self.ptr.moved);
        let dock_pulse = self.uis.time >= self.uis.dock_pulse_t && self.uis.time - self.uis.dock_pulse_t < 0.56;
        let shake_anim = (self.uis.time >= self.uis.jailbreak_shake_t && self.uis.time - self.uis.jailbreak_shake_t < 0.44)
            || (self.uis.time >= self.uis.term_shake_t && self.uis.time - self.uis.term_shake_t < 0.44)
            || (self.uis.time >= self.uis.overlay_shake_t && self.uis.time - self.uis.overlay_shake_t < 0.44);
        let live_pulse = self.uis.time < self.uis.live_pulse_until && st.is_app_foreground;
        let nearest = self.uis.page_pos.round().clamp(0.0, 4.0) as usize;
        let dock_slots = (0..5).any(|i| (self.uis.dock_slot_t[i] - if i == nearest { 1.0 } else { 0.0 }).abs() > 0.006 || self.uis.dock_slot_vel[i].abs() > 0.01);
        let preset_anim = super::screens::controls::PRESETS.iter().enumerate().any(|(i, &c)| {
            let sel = st.led_enabled && st.led_base_color == c;
            (self.uis.anim_led_preset_t[i] - bool_f(sel)).abs() > 0.006 || self.uis.anim_led_preset_vel[i].abs() > 0.01
        });
        let sw_anim = (self.uis.boot_sw_t - bool_f(st.boot_ssh)).abs() > 0.005
            || self.uis.boot_sw_vel.abs() > 0.01
            || (self.uis.led_sw_t - bool_f(st.led_enabled)).abs() > 0.005
            || self.uis.led_sw_vel.abs() > 0.01
            || (self.uis.anim_led_brightness - st.led_brightness).abs() > 0.003
            || self.uis.anim_led_rgb_vel.iter().any(|v| v.abs() > 0.005);
        let tracks_anim = self.uis.tracks.values().any(|tr| (tr.val - tr.target).abs() > 0.002 || tr.vel.abs() > 0.004);
        let term_morph = (self.uis.anim_term_rad - if st.term_expanded { 22.0 } else { 16.0 }).abs() > 0.05
            || (self.uis.anim_term_hpad - if st.term_expanded { 6.0 } else { 14.0 }).abs() > 0.05
            || self.uis.anim_term_scroll_btn_vel.abs() > 0.01;
        let expand_anim = self.uis.pull_offset > 0.4
            || self.uis.overscroll_bottom > 0.4
            || self.uis.scroll_blur_norm > 0.01
            || (self.uis.exploit_log_h - if self.uis.log_expanded { 230.0 } else { 130.0 }).abs() > 0.25
            || (self.uis.anim_widgets - bool_f(self.uis.widgets_open)).abs() > 0.006
            || (self.uis.anim_conn_details - bool_f(self.uis.conn_details_open)).abs() > 0.006
            || (self.uis.anim_unlock_card - bool_f(self.uis.unlock_card_open)).abs() > 0.006
            || (self.uis.anim_sys_tele - bool_f(self.uis.expand_sys_tele)).abs() > 0.006
            || (self.uis.anim_net_tele - bool_f(self.uis.expand_net_tele)).abs() > 0.006
            || (self.uis.anim_disk_details - bool_f(self.uis.show_disk_details)).abs() > 0.006
            || (self.uis.anim_https_tip - bool_f(self.uis.show_https_tooltip)).abs() > 0.006
            || (self.uis.anim_diag_hist - bool_f(self.uis.show_diag_history)).abs() > 0.006
            || (self.uis.anim_fm_search - bool_f(self.uis.show_fm_search)).abs() > 0.006
            || (self.uis.anim_fm_sel - bool_f(st.fm_selection_mode)).abs() > 0.006
            || (self.uis.anim_svc_hist - bool_f(self.uis.show_svc_history)).abs() > 0.006
            || (self.uis.anim_term_search - bool_f(self.uis.term_show_search)).abs() > 0.006
            || (self.uis.anim_term_hist - bool_f(self.uis.term_show_history)).abs() > 0.006
            || (self.uis.anim_term_style - bool_f(self.uis.term_show_style)).abs() > 0.006;
        let ack_anim = self.uis.time < self.uis.copy_ack_until
            || self.uis.time < self.uis.diag_copy_ack_until
            || self.uis.time < self.uis.fm_path_ack_until
            || self.uis.time < self.uis.term_copy_ack_until;
        let active_work = st.verifying
            || st.busy
            || st.refreshing_overview
            || st.refreshing_cpu_ram
            || st.refreshing_net
            || st.loading_devices
            || st.loading_fw
            || st.loading_files
            || st.term_running
            || st.led_busy
            || st.active_diag_tool.is_some()
            || st.update_state.is_busy();
        page_moving || focus || scroll_fling || hdr_anim || tab_enter || fm_anim || dock_anim || banner_anim || seg_anim || ov_anim || press_anim || dock_pulse || dock_slots || preset_anim || sw_anim || tracks_anim || term_morph || expand_anim || shake_anim || live_pulse || ack_anim || active_work
    }

    pub fn has_overlay(&self) -> bool {
        overlays::active(&self.state)
    }

    pub fn focus_field(&mut self, id: Option<FieldId>) {
        if self.uis.focus == id {
            if let Some(f) = id {
                let multiline = f == FieldId::Editor;
                self.platform.set_text_input(true, Some((self.width * 0.5, self.height * 0.72)), multiline);
            }
            return;
        }
        self.uis.focus = id;
        let multiline = id == Some(FieldId::Editor);
        self.platform
            .set_text_input(id.is_some(), Some((self.width * 0.5, self.height * 0.72)), multiline);
    }

    pub fn blur(&mut self) {
        if self.uis.focus.is_some() {
            self.focus_field(None);
        }
    }

    fn hit_at(&self, x: f32, y: f32) -> Option<Hit> {
        for h in self.last_hits.iter().rev() {
            if h.rect.contains(x, y) {
                return Some(h.clone());
            }
        }
        None
    }

    pub fn pointer_down(&mut self, x: f32, y: f32) {
        let hit = self.hit_at(x, y);
        let now = Instant::now();
        self.scroll_vel = 0.0;
        self.uis.scroll_target = None;
        self.uis.term_scroll_target = None;
        self.ptr = PointerState::new();
        self.ptr.active = true;
        self.ptr.down_x = x;
        self.ptr.down_y = y;
        self.ptr.down_inst = now;
        self.ptr.start_t = self.uis.time;
        self.ptr.push_sample(x, y, now);
        self.ptr.scroll_at_down = self.uis.scroll_off(self.screen_scroll_id());
        self.ptr.term_at_down = self.uis.term_scroll;
        self.ptr.console_at_down = self.uis.exploit_log_scroll;
        self.ptr.page_base = self.uis.page_pos;
        self.ptr.hit = hit.clone();
        self.uis.press_pos = (x, y);
        let row_like = hit.as_ref().is_some_and(|h| {
            matches!(
                h.action,
                Action::FwExpandRule(_)
                    | Action::DeviceExpand(_)
                    | Action::FmDir(_)
                    | Action::FmFile(_)
                    | Action::FmToggleSelect(_)
                    | Action::DiagSelect(_)
                    | Action::DiagExpand(_)
                    | Action::TermHistory(_)
                    | Action::TermQuick(_)
                    | Action::TermPickSuggestion(_)
            )
        });
        self.uis.press_delay = if row_like { 0.085 } else { 0.0 };
        self.uis.press_rect = hit.as_ref().and_then(|h| {
            if h.action != Action::None && !matches!(h.action, Action::Focus(_)) {
                Some(h.rect)
            } else {
                None
            }
        });
        if let Some(h) = hit {
            match h.action {
                Action::LedSlider => {
                    self.ptr.mode = DragMode::Slider;
                    self.apply_led_drag(x, y);
                }
                Action::LedWheel => {
                    self.ptr.mode = DragMode::Wheel;
                    self.apply_led_drag(x, y);
                }
                Action::SheetHandle => {
                    self.ptr.mode = DragMode::SheetDrag;
                }
                _ => {}
            }
        }
    }

    pub fn pointer_move(&mut self, x: f32, y: f32) {
        if !self.ptr.active {
            return;
        }
        let now = Instant::now();
        self.ptr.push_sample(x, y, now);
        let total_dx = x - self.ptr.down_x;
        let total_dy = y - self.ptr.down_y;
        if !self.ptr.moved && (total_dx * total_dx + total_dy * total_dy).sqrt() > DRAG_THRESHOLD {
            self.ptr.moved = true;
            self.ptr.drag_origin_x = x;
            self.ptr.drag_origin_y = y;
            self.uis.press_rect = None;
            self.uis.press_t = 0.0;
            if matches!(self.ptr.mode, DragMode::Slider | DragMode::Wheel) {
                self.ptr.mode = match self.ptr.mode {
                    DragMode::Slider => DragMode::Slider,
                    _ => DragMode::Wheel,
                };
                self.blur();
            } else if self.ptr.hit.as_ref().map(|h| h.fg).unwrap_or(false) {
                self.ptr.mode = DragMode::None;
            } else if total_dx.abs() > total_dy.abs() * 1.5 && !self.moved_locked() {
                if !self.has_overlay() && self.uis.focus.is_none() {
                    if let Some((&hid, _)) = self
                        .uis
                        .horiz_rects
                        .iter()
                        .find(|(_, r)| r.contains(self.ptr.down_x, self.ptr.down_y))
                    {
                        self.ptr.mode = DragMode::HorizScroll(hid);
                        self.ptr.horiz_at_down = self.uis.horiz_off(hid);
                        self.blur();
                    } else {
                        self.ptr.mode = DragMode::Pager;
                        self.blur();
                        self.ptr.page_base = self.uis.page_pos;
                    }
                } else {
                    self.ptr.mode = DragMode::None;
                }
            } else {
                self.finish_pager_if_needed();
                let tid = self.screen_scroll_id();
                if !self.has_overlay() && self.uis.focus.is_none() {
                    self.blur();
                    if tid == ScrollId::Terminal {
                        if let Some(rect) = self.uis.rects.get("term_console").copied() {
                            if rect.contains(self.ptr.down_x, self.ptr.down_y) && !self.state.term_expanded {
                                self.ptr.mode = DragMode::TermScroll;
                            } else {
                                self.ptr.mode = DragMode::Vertical(tid);
                            }
                        } else {
                            self.ptr.mode = DragMode::Vertical(tid);
                        }
                    } else if tid == ScrollId::Overview {
                        if let Some(rect) = self.uis.rects.get("exploit_console").copied() {
                            if rect.contains(self.ptr.down_x, self.ptr.down_y) && self.uis.exploit_log_max > 1.0 {
                                self.ptr.mode = DragMode::ConsoleScroll;
                            } else {
                                self.ptr.mode = DragMode::Vertical(tid);
                            }
                        } else {
                            self.ptr.mode = DragMode::Vertical(tid);
                        }
                    } else {
                        self.ptr.mode = DragMode::Vertical(tid);
                    }
                } else {
                    self.ptr.mode = DragMode::None;
                }
            }
        }
        let drag_dx = x - self.ptr.drag_origin_x;
        let drag_dy = y - self.ptr.drag_origin_y;
        match self.ptr.mode {
            DragMode::Slider | DragMode::Wheel => self.apply_led_drag(x, y),
            DragMode::HorizScroll(hid) => {
                let max = self.uis.horiz_max.get(&hid).copied().unwrap_or(0.0);
                let next = (self.ptr.horiz_at_down - drag_dx).clamp(0.0, max);
                self.uis.horiz_scroll.insert(hid, next);
            }
            DragMode::ConsoleScroll => {
                let next = (self.ptr.console_at_down - drag_dy).clamp(0.0, self.uis.exploit_log_max);
                self.uis.exploit_log_scroll = next;
            }
            DragMode::Pager => {
                let vw = self.width.max(1.0);
                let pos = self.ptr.page_base - drag_dx / vw;
                self.uis.page_pos = pos.clamp(0.0, 4.0);
            }
            DragMode::Vertical(id) => {
                let max = self.uis.scroll_max_of(id);
                let base = self.ptr.scroll_at_down;
                let raw = base - drag_dy;
                let can_pull = matches!(id, ScrollId::Overview | ScrollId::Network | ScrollId::Files);
                if can_pull && raw < 0.0 {
                    let over = -raw;
                    self.uis.pull_offset = 108.0 * (over / (over + 160.0));
                    self.uis.overscroll_bottom = 0.0;
                    self.uis.scroll.insert(id, 0.0);
                } else if raw > max {
                    let over = raw - max;
                    self.uis.overscroll_bottom = 64.0 * (over / (over + 150.0));
                    self.uis.pull_offset = 0.0;
                    self.uis.scroll.insert(id, max);
                } else {
                    self.uis.pull_offset = 0.0;
                    self.uis.overscroll_bottom = 0.0;
                    self.uis.scroll.insert(id, raw.clamp(0.0, max));
                }
            }
            DragMode::TermScroll => {
                let off = (self.ptr.term_at_down - drag_dy).max(0.0);
                self.uis.term_scroll = off;
            }
            DragMode::SheetDrag => {
                self.uis.sheet_drag_y = drag_dy.max(0.0);
            }
            DragMode::None => {}
        }
    }

    fn moved_locked(&self) -> bool {
        self.has_overlay()
    }

    fn finish_pager_if_needed(&mut self) {
        if self.ptr.mode == DragMode::Pager {
            let clean = self.uis.page_pos.round().clamp(0.0, 4.0) as usize;
            self.uis.page_pos = clean as f32;
            self.uis.page_target = clean;
        }
    }

    pub fn pointer_up(&mut self, x: f32, y: f32) {
        if !self.ptr.active {
            return;
        }
        let now = Instant::now();
        self.ptr.push_sample(x, y, now);
        let (vel_x, vel_y) = self.ptr.velocity();
        self.ptr.active = false;
        let mode = self.ptr.mode;
        match mode {
            DragMode::Pager => {
                let vw = self.width.max(1.0);
                let total_dx = x - self.ptr.down_x;
                let vel_pages = vel_x / vw;
                let mut target = self.uis.page_pos.round() as i32;
                if vel_pages.abs() > 0.85 {
                    target = if vel_pages < 0.0 {
                        self.uis.page_pos.floor() as i32 + 1
                    } else {
                        self.uis.page_pos.ceil() as i32 - 1
                    };
                } else if total_dx.abs() > vw * 0.22 {
                    target = if total_dx < 0.0 {
                        self.uis.page_pos.floor() as i32 + 1
                    } else {
                        self.uis.page_pos.ceil() as i32 - 1
                    };
                }
                let target = target.clamp(0, 4) as usize;
                self.uis.page_target = target;
                self.uis.page_spring_vel = (-vel_pages).clamp(-6.5, 6.5);
                if target != self.uis.screen {
                    self.platform.haptic(HapticKind::Tick);
                }
            }
            DragMode::Vertical(id) => {
                if self.uis.pull_offset >= 64.0 {
                    self.platform.haptic(HapticKind::Tick);
                    match id {
                        ScrollId::Overview => self.dispatch(Action::RefreshOverview),
                        ScrollId::Network => match self.state.net_section {
                            NetSection::Devices => self.dispatch(Action::ScanDevices),
                            NetSection::Firewall => self.dispatch(Action::FwReload),
                            NetSection::Diagnostics => {}
                        },
                        ScrollId::Files => self.dispatch(Action::FmReload),
                        _ => {}
                    }
                }
                self.scroll_vel = if vel_y.abs() >= 55.0 && self.uis.pull_offset < 4.0 && self.uis.overscroll_bottom < 4.0 {
                    -vel_y
                } else {
                    0.0
                };
            }
            DragMode::Slider | DragMode::Wheel | DragMode::HorizScroll(_) | DragMode::ConsoleScroll => {}
            DragMode::TermScroll => {}
            DragMode::SheetDrag => {
                if self.uis.sheet_drag_y > 110.0 || vel_y > 420.0 {
                    self.close_overlays();
                }
                self.uis.sheet_drag_y = 0.0;
            }
            DragMode::None => {
                if !self.ptr.moved && !self.ptr.long_fired {
                    if let Some(hit) = self.ptr.hit.clone() {
                        self.dispatch(hit.action);
                    }
                }
            }
        }
        self.ptr.mode = DragMode::None;
        self.ptr.hit = None;
    }

    pub fn pointer_cancel(&mut self) {
        if self.ptr.active && self.ptr.mode == DragMode::Pager {
            self.uis.page_target = self.uis.page_pos.round().clamp(0.0, 4.0) as usize;
            self.uis.page_pos = self.uis.page_target as f32;
        }
        self.ptr.active = false;
        self.ptr.mode = DragMode::None;
        self.ptr.hit = None;
    }

    fn apply_led_drag(&mut self, x: f32, y: f32) {
        if self.ptr.mode == DragMode::Slider {
            if let Some(r) = self.uis.rects.get("led_slider").copied() {
                let f = ((x - r.x) / r.w.max(1.0)).clamp(0.0, 1.0);
                self.state.led_brightness = f;
            }
        } else if self.ptr.mode == DragMode::Wheel {
            if let Some(r) = self.uis.rects.get("led_wheel").copied() {
                let cx = r.x + r.w * 0.5;
                let cy = r.y + r.h * 0.5;
                let rad = r.w * 0.5 - 8.0;
                let dx = x - cx;
                let dy = y - cy;
                let dist = (dx * dx + dy * dy).sqrt();
                let sat = (dist / rad.max(1.0)).clamp(0.0, 1.0);
                let mut hue = dy.atan2(dx).to_degrees();
                if hue < 0.0 {
                    hue += 360.0;
                }
                let c = hsv_to_argb(hue, sat, 1.0);
                self.state.led_base_color = c;
                if sat > 0.02 {
                    self.state.led_enabled = true;
                }
            }
        }
    }

    pub fn scroll_wheel(&mut self, delta: f32, _mouse: bool) {
        let id = self.screen_scroll_id();
        let max = self.uis.scroll_max_of(id);
        let off = self.uis.scroll_off(id);
        self.uis.scroll.insert(id, (off + delta).clamp(0.0, max));
    }

    pub fn on_char(&mut self, c: char) {
        if c.is_control() {
            return;
        }
        if let Some(f) = self.uis.focus {
            self.insert_text_at_focus(&c.to_string());
            let _ = f;
        }
    }

    pub fn on_ime_commit(&mut self, text: &str) {
        if self.uis.focus.is_none() || text.is_empty() {
            return;
        }
        let multiline = self.uis.focus == Some(FieldId::Editor);
        let clean: String = if multiline {
            text.replace("\r\n", "\n").replace('\r', "\n")
        } else {
            text.replace(['\n', '\r'], " ")
        };
        self.insert_text_at_focus(&clean);
    }

    fn insert_text_at_focus(&mut self, text: &str) {
        self.uis.overlay_error = None;
        match self.uis.focus {
            Some(FieldId::Url) => self.state.url_input.push_str(text),
            Some(FieldId::AdminPass) => self.state.pass_input.push_str(text),
            Some(FieldId::SshPassDraft) => self.state.ssh_pass_draft.push_str(text),
            Some(FieldId::TermCmd) => self.state.term_cmd.push_str(text),
            Some(FieldId::TermSearch) => self.state.term_search_query.push_str(text),
            Some(FieldId::DeviceSearch) => self.state.device_query.push_str(text),
            Some(FieldId::FwFilter) => self.state.fw_query.push_str(text),
            Some(FieldId::NetHost) => self.state.net_host.push_str(text),
            Some(FieldId::FmSearch) => self.state.fm_search.push_str(text),
            Some(FieldId::BlockIp) => self.uis.block_ip.push_str(text),
            Some(FieldId::BlockPort) => self.uis.block_port.push_str(text),
            Some(FieldId::ForwardExt) => self.uis.fwd_ext.push_str(text),
            Some(FieldId::ForwardIp) => self.uis.fwd_ip.push_str(text),
            Some(FieldId::ForwardPort) => self.uis.fwd_port.push_str(text),
            Some(FieldId::RedirectSrc) => self.uis.redir_src.push_str(text),
            Some(FieldId::RedirectPort) => self.uis.redir_port.push_str(text),
            Some(FieldId::RedirectDst) => self.uis.redir_dst.push_str(text),
            Some(FieldId::RootPw) => self.uis.root_pw.push_str(text),
            Some(FieldId::Editor) => {
                if let Some((_, content)) = self.state.editing_file.as_mut() {
                    content.push_str(text);
                }
            }
            None => {}
        }
    }

    pub fn on_backspace(&mut self) {
        self.uis.overlay_error = None;
        match self.uis.focus {
            Some(FieldId::Url) => pop_char(&mut self.state.url_input),
            Some(FieldId::AdminPass) => pop_char(&mut self.state.pass_input),
            Some(FieldId::SshPassDraft) => pop_char(&mut self.state.ssh_pass_draft),
            Some(FieldId::TermCmd) => pop_char(&mut self.state.term_cmd),
            Some(FieldId::TermSearch) => pop_char(&mut self.state.term_search_query),
            Some(FieldId::DeviceSearch) => pop_char(&mut self.state.device_query),
            Some(FieldId::FwFilter) => pop_char(&mut self.state.fw_query),
            Some(FieldId::NetHost) => pop_char(&mut self.state.net_host),
            Some(FieldId::FmSearch) => pop_char(&mut self.state.fm_search),
            Some(FieldId::BlockIp) => pop_char(&mut self.uis.block_ip),
            Some(FieldId::BlockPort) => pop_char(&mut self.uis.block_port),
            Some(FieldId::ForwardExt) => pop_char(&mut self.uis.fwd_ext),
            Some(FieldId::ForwardIp) => pop_char(&mut self.uis.fwd_ip),
            Some(FieldId::ForwardPort) => pop_char(&mut self.uis.fwd_port),
            Some(FieldId::RedirectSrc) => pop_char(&mut self.uis.redir_src),
            Some(FieldId::RedirectPort) => pop_char(&mut self.uis.redir_port),
            Some(FieldId::RedirectDst) => pop_char(&mut self.uis.redir_dst),
            Some(FieldId::RootPw) => pop_char(&mut self.uis.root_pw),
            Some(FieldId::Editor) => {
                if let Some((_, content)) = self.state.editing_file.as_mut() {
                    pop_char(content);
                }
            }
            None => {}
        }
    }

    pub fn on_enter(&mut self) {
        if let Some(id) = self.uis.focus {
            if id == FieldId::Editor {
                if let Some((_, c)) = self.state.editing_file.as_mut() {
                    c.push('\n');
                }
            } else {
                self.submit_field(id);
            }
        }
    }

    pub fn handle_back(&mut self) -> bool {
        if self.uis.focus.is_some() {
            self.blur();
            return true;
        }
        if overlays::active(&self.state) {
            self.dispatch(Action::DismissOverlay);
            return true;
        }
        if self.state.term_expanded {
            self.state.term_expanded = false;
            return true;
        }
        if let Some(prev) = self.uis.tab_history.pop() {
            let p = prev.min(4);
            self.uis.last_recorded_tab = p;
            self.uis.page_target = p;
            self.uis.screen = p;
            return true;
        }
        if self.uis.page_target != 0 {
            self.uis.last_recorded_tab = 0;
            self.uis.page_target = 0;
            self.uis.screen = 0;
            return true;
        }
        false
    }

    fn submit_field(&mut self, id: FieldId) {
        match id {
            FieldId::Url | FieldId::AdminPass => {
                self.blur();
                self.dispatch(Action::StartExploit);
            }
            FieldId::SshPassDraft => self.dispatch(Action::SshPassSubmit),
            FieldId::TermCmd => self.dispatch(Action::TermRun),
            FieldId::BlockIp | FieldId::BlockPort => {
                let target = if id == FieldId::BlockIp { FieldId::BlockPort } else { FieldId::BlockIp };
                self.focus_field(Some(target));
            }
            FieldId::ForwardExt => self.focus_field(Some(FieldId::ForwardIp)),
            FieldId::ForwardIp => self.focus_field(Some(FieldId::ForwardPort)),
            FieldId::ForwardPort => self.dispatch(Action::ConfirmForward),
            FieldId::RedirectSrc => self.focus_field(Some(FieldId::RedirectPort)),
            FieldId::RedirectPort => self.focus_field(Some(FieldId::RedirectDst)),
            FieldId::RedirectDst => self.dispatch(Action::ConfirmRedirect),
            FieldId::RootPw => self.dispatch(Action::ConfirmRootPw),
            FieldId::NetHost => {
                self.blur();
                self.dispatch(Action::DiagRun(0));
            }
            _ => self.blur(),
        }
    }

    fn copy(&mut self, label: &str, text: &str, toast: &str) {
        self.controller.dispatch(
            CoreAction::CopyText {
                label: label.to_string(),
                text: text.to_string(),
                toast: toast.to_string(),
            },
            &mut self.state,
            self.platform.as_ref(),
        );
    }

    fn close_overlays(&mut self) {
        self.state.show_block_dialog = false;
        self.state.show_fwd_dialog = false;
        self.state.show_redir_dialog = false;
        self.state.pending_delete_fw = None;
        self.state.props_entry = None;
        self.state.confirm_reboot = false;
        self.state.show_root_pw_dialog = false;
        self.state.editing_file = None;
        self.state.detail_device = None;
        self.state.speed_target = None;
        self.state.ssh_pass_prompt = false;
        match &self.state.update_state {
            UpdateState::Downloading { .. } => {
                self.controller.dispatch(CoreAction::CancelUpdate, &mut self.state, self.platform.as_ref());
            }
            UpdateState::Ready { .. } | UpdateState::Failed(_) => {
                self.state.update_state = UpdateState::Idle;
            }
            _ => {}
        }
        self.uis.dialog = super::state::Dialog::None;
        self.uis.overlay_error = None;
        self.blur();
    }

    pub fn dispatch(&mut self, action: Action) {
        match action {
            Action::None | Action::OpenMenu | Action::CloseMenu => {}
            Action::DockTap(i) => {
                let i = i.min(4);
                self.close_overlays();
                if self.uis.page_target == i && self.page_settled() {
                    let id = match i {
                        0 => ScrollId::Overview,
                        1 => ScrollId::Terminal,
                        2 => ScrollId::Network,
                        3 => ScrollId::Files,
                        _ => ScrollId::Controls,
                    };
                    if i == 1 {
                        self.uis.term_scroll = 0.0;
                    } else if self.uis.scroll_off(id) > 1.0 {
                        self.uis.scroll_target = Some((id, 0.0));
                    }
                    self.uis.dock_pulse_t = self.uis.time;
                    self.uis.dock_pulse_idx = i;
                } else {
                    self.uis.page_target = i;
                    self.uis.screen = i;
                    self.push_tab_history(i);
                }
                self.platform.haptic(HapticKind::Tick);
            }
            Action::Verify => {
                self.controller.dispatch(CoreAction::Verify { from_pull: false }, &mut self.state, self.platform.as_ref());
            }
            Action::RefreshOverview => {
                self.controller.dispatch(CoreAction::Verify { from_pull: true }, &mut self.state, self.platform.as_ref());
            }
            Action::ToggleCompact => {
                self.state.compact_dashboard = !self.state.compact_dashboard;
                self.state.save_dash_prefs();
            }
            Action::ToggleChartWidget => {
                self.state.show_chart_widget = !self.state.show_chart_widget;
                self.state.save_dash_prefs();
            }
            Action::ToggleStorageWidget => {
                self.state.show_storage_widget = !self.state.show_storage_widget;
                self.state.save_dash_prefs();
            }
            Action::ToggleUnlockWidget => {
                self.state.show_unlock_widget = !self.state.show_unlock_widget;
                self.state.save_dash_prefs();
            }
            Action::ToggleBootSsh => {
                if self.state.is_verified {
                    let enable = !self.state.boot_ssh;
                    self.controller.dispatch(CoreAction::ToggleBootSsh(enable), &mut self.state, self.platform.as_ref());
                }
            }
            Action::StartExploit => {
                if self.state.busy {
                    return;
                }
                if self.state.url_input.trim().is_empty() || self.state.pass_input.is_empty() {
                    self.uis.jailbreak_shake_t = self.uis.time;
                    self.blur();
                    return;
                }
                self.blur();
                self.controller.dispatch(CoreAction::StartExploit, &mut self.state, self.platform.as_ref());
            }
            Action::ResizeConsole => {
                self.uis.log_expanded = !self.uis.log_expanded;
            }
            Action::CopySshCommand => {
                let cmd = format!("ssh root@{}", self.state.target_host);
                self.uis.copy_ack_until = self.uis.time + 1.5;
                self.copy("ssh", &cmd, "SSH command copied");
            }
            Action::SetRange(i) => {
                self.state.telemetry_range_idx = i.min(2);
                self.controller.dispatch(CoreAction::FetchTelemetry { cpu_ram: true, net: true }, &mut self.state, self.platform.as_ref());
            }
            Action::ToggleTelemetryPause => {
                self.state.telemetry_paused = !self.state.telemetry_paused;
            }
            Action::SampleNow => {
                self.controller.dispatch(CoreAction::FetchTelemetry { cpu_ram: false, net: true }, &mut self.state, self.platform.as_ref());
            }
            Action::ToggleDiskDetails => self.uis.show_disk_details = !self.uis.show_disk_details,
            Action::ToggleConnDetails => self.uis.conn_details_open = !self.uis.conn_details_open,
            Action::ToggleWidgets => self.uis.widgets_open = !self.uis.widgets_open,
            Action::ToggleUnlockCard => self.uis.unlock_card_open = !self.uis.unlock_card_open,
            Action::ToggleTelemetrySys => self.uis.expand_sys_tele = !self.uis.expand_sys_tele,
            Action::ToggleTelemetryNet => self.uis.expand_net_tele = !self.uis.expand_net_tele,
            Action::ToggleHttpsTooltip => self.uis.show_https_tooltip = !self.uis.show_https_tooltip,
            Action::FwExpandRule(rule) => {
                if self.uis.expanded_fw_rule.as_deref() == Some(rule.as_str()) {
                    self.uis.expanded_fw_rule = None;
                } else {
                    self.uis.expanded_fw_rule = Some(rule);
                }
            }
            Action::DiagExpand(idx) => {
                if self.uis.expanded_diag_idx == Some(idx) {
                    self.uis.expanded_diag_idx = None;
                } else {
                    self.uis.expanded_diag_idx = Some(idx);
                }
            }
            Action::TogglePasswordReveal(id) => {
                if self.uis.reveal_fields.contains(&id) {
                    self.uis.reveal_fields.remove(&id);
                } else {
                    self.uis.reveal_fields.insert(id);
                }
            }
            Action::TermToggleSearch => {
                self.uis.term_show_search = !self.uis.term_show_search;
                if self.uis.term_show_search {
                    self.focus_field(Some(FieldId::TermSearch));
                } else {
                    self.blur();
                }
            }
            Action::TermPickSuggestion(s) => {
                self.state.term_cmd = s;
            }
            Action::SheetHandle => {}
            Action::Focus(id) => self.focus_field(Some(id)),
            Action::Blur => self.blur(),
            Action::SubmitField(id) => self.submit_field(id),
            Action::Backspace => self.on_backspace(),
            Action::ClearField(id) => match id {
                FieldId::TermSearch => self.state.term_search_query.clear(),
                FieldId::DeviceSearch => self.state.device_query.clear(),
                FieldId::FwFilter => self.state.fw_query.clear(),
                FieldId::FmSearch => self.state.fm_search.clear(),
                FieldId::Url => self.state.url_input.clear(),
                FieldId::AdminPass => self.state.pass_input.clear(),
                FieldId::SshPassDraft => self.state.ssh_pass_draft.clear(),
                FieldId::TermCmd => self.state.term_cmd.clear(),
                FieldId::NetHost => self.state.net_host.clear(),
                FieldId::BlockIp => self.uis.block_ip.clear(),
                FieldId::BlockPort => self.uis.block_port.clear(),
                FieldId::ForwardExt => self.uis.fwd_ext.clear(),
                FieldId::ForwardIp => self.uis.fwd_ip.clear(),
                FieldId::ForwardPort => self.uis.fwd_port.clear(),
                FieldId::RedirectSrc => self.uis.redir_src.clear(),
                FieldId::RedirectPort => self.uis.redir_port.clear(),
                FieldId::RedirectDst => self.uis.redir_dst.clear(),
                FieldId::RootPw => self.uis.root_pw.clear(),
                FieldId::Editor => {
                    if let Some((_, c)) = self.state.editing_file.as_mut() {
                        c.clear();
                    }
                }
            },
            Action::TermQuick(i) => {
                if let Some(cmd) = screens::terminal::QUICK.get(i).copied() {
                    if !self.state.term_running {
                        self.controller.dispatch(CoreAction::RunTerminal(cmd.to_string()), &mut self.state, self.platform.as_ref());
                    }
                }
            }
            Action::TermRun => {
                let cmd = self.state.term_cmd.trim().to_string();
                if cmd.is_empty() || self.state.term_running {
                    self.uis.term_shake_t = self.uis.time;
                    return;
                }
                self.controller.dispatch(CoreAction::RunTerminal(cmd), &mut self.state, self.platform.as_ref());
            }
            Action::TermStop => {
                self.controller.dispatch(CoreAction::CancelTerminal, &mut self.state, self.platform.as_ref());
            }
            Action::TermClear => {
                self.controller.dispatch(CoreAction::ClearTerminal, &mut self.state, self.platform.as_ref());
            }
            Action::TermCopy => {
                self.uis.term_copy_ack_until = self.uis.time + 1.5;
                self.copy("term", &self.state.term_out.clone(), "Terminal output copied");
            }
            Action::TermSave => {
                self.controller.dispatch(CoreAction::SaveTerminal, &mut self.state, self.platform.as_ref());
            }
            Action::TermHistory(i) => {
                if let Some(cmd) = self.state.term_history.get(i).cloned() {
                    self.state.term_cmd = cmd;
                }
            }
            Action::TermFont(d) => {
                self.state.term_font_size_sp = (self.state.term_font_size_sp + d).clamp(10, 16);
                self.state.save_term_style_prefs();
            }
            Action::TermTheme(i) => {
                self.state.term_theme_idx = i.min(2);
                self.state.save_term_style_prefs();
            }
            Action::TermToggleStyle => self.uis.term_show_style = !self.uis.term_show_style,
            Action::TermToggleHistory => self.uis.term_show_history = !self.uis.term_show_history,
            Action::TermScrollBottom => self.uis.term_scroll_target = Some(0.0),
            Action::TermToggleFullscreen => {
                self.state.term_expanded = !self.state.term_expanded;
                self.blur();
            }
            Action::NetSection(i) => {
                self.state.net_section = NetSection::from_index(i);
                self.uis.scroll.insert(ScrollId::Network, 0.0);
            }
            Action::ScanDevices => {
                self.controller.dispatch(CoreAction::LoadDevices, &mut self.state, self.platform.as_ref());
            }
            Action::DevicesSort(_) => {
                self.state.device_sort_idx = (self.state.device_sort_idx + 1) % 3;
            }
            Action::ToggleBlockedOnly => {
                self.state.device_filter_blocked = !self.state.device_filter_blocked;
            }
            Action::DeviceExpand(mac) => {
                if self.uis.expanded_devices.contains(&mac) {
                    self.uis.expanded_devices.remove(&mac);
                } else {
                    self.uis.expanded_devices.insert(mac);
                }
            }
            Action::DeviceBlock(mac) => {
                if let Some(dev) = self.state.devices.iter().find(|d| d.mac == mac).cloned() {
                    self.controller.dispatch(CoreAction::ToggleDeviceBlock(dev), &mut self.state, self.platform.as_ref());
                }
            }
            Action::DeviceLimit(mac) => {
                if let Some(dev) = self.state.devices.iter().find(|d| d.mac == mac).cloned() {
                    self.state.detail_device = None;
                    self.state.speed_target = Some(dev);
                }
            }
            Action::DeviceDetails(mac) => {
                if let Some(dev) = self.state.devices.iter().find(|d| d.mac == mac).cloned() {
                    self.state.detail_device = Some(dev);
                }
            }
            Action::CloseDetail => {
                self.state.speed_target = None;
                self.state.detail_device = None;
                self.blur();
            }
            Action::ChooseSpeed(i) => {
                if let Some(dev) = self.state.speed_target.clone() {
                    if i < SPEED_RATES.len() {
                        self.state.speed_target = None;
                        self.blur();
                        self.controller.dispatch(
                            CoreAction::ApplySpeedLimit { device: dev, rate_idx: i },
                            &mut self.state,
                            self.platform.as_ref(),
                        );
                    }
                }
            }
            Action::FwReload => {
                self.controller.dispatch(CoreAction::LoadFirewall, &mut self.state, self.platform.as_ref());
            }
            Action::OpenBlockIp => {
                self.uis.block_ip.clear();
                self.uis.block_port.clear();
                self.uis.overlay_error = None;
                self.state.show_block_dialog = true;
                self.focus_field(Some(FieldId::BlockIp));
            }
            Action::OpenForward => {
                self.uis.fwd_ext.clear();
                self.uis.fwd_ip.clear();
                self.uis.fwd_port.clear();
                self.uis.overlay_error = None;
                self.state.show_fwd_dialog = true;
                self.focus_field(Some(FieldId::ForwardExt));
            }
            Action::OpenRedirect => {
                self.uis.redir_src = "ALL".to_string();
                self.uis.redir_port = "80".to_string();
                self.uis.redir_dst.clear();
                self.uis.overlay_error = None;
                self.state.show_redir_dialog = true;
                self.focus_field(Some(FieldId::RedirectSrc));
            }
            Action::DeleteRule(is_nat, rule) => {
                self.state.pending_delete_fw = Some((is_nat, rule));
                self.blur();
            }
            Action::ConfirmDeleteRule => {
                if let Some((is_nat, rule)) = self.state.pending_delete_fw.take() {
                    self.controller.dispatch(
                        CoreAction::DeleteFirewallRule { is_nat, rule },
                        &mut self.state,
                        self.platform.as_ref(),
                    );
                }
                self.blur();
            }
            Action::ConfirmBlockIp => {
                let ip = self.uis.block_ip.trim().to_string();
                if ip.is_empty() {
                    self.uis.overlay_shake_t = self.uis.time;
                    self.uis.overlay_error = Some("Enter a valid target IP address".to_string());
                    self.focus_field(Some(FieldId::BlockIp));
                    return;
                }
                let port = self.uis.block_port.trim().to_string();
                self.uis.overlay_error = None;
                self.state.show_block_dialog = false;
                self.blur();
                self.controller.dispatch(CoreAction::BlockIp { ip, port }, &mut self.state, self.platform.as_ref());
            }
            Action::ConfirmForward => {
                let ext = self.uis.fwd_ext.trim().to_string();
                let internal_ip = self.uis.fwd_ip.trim().to_string();
                let internal_port = self.uis.fwd_port.trim().to_string();
                if ext.is_empty() || internal_ip.is_empty() || internal_port.is_empty() {
                    self.uis.overlay_shake_t = self.uis.time;
                    self.uis.overlay_error = Some("External port, internal IP, and internal port are required".to_string());
                    return;
                }
                self.uis.overlay_error = None;
                self.state.show_fwd_dialog = false;
                self.blur();
                self.controller.dispatch(
                    CoreAction::AddPortForward { ext, internal_ip, internal_port },
                    &mut self.state,
                    self.platform.as_ref(),
                );
            }
            Action::ConfirmRedirect => {
                let dst = self.uis.redir_dst.trim().to_string();
                if dst.is_empty() {
                    self.uis.overlay_shake_t = self.uis.time;
                    self.uis.overlay_error = Some("Enter a destination URL or IP:port".to_string());
                    self.focus_field(Some(FieldId::RedirectDst));
                    return;
                }
                let src_raw = self.uis.redir_src.trim().to_string();
                let src = if src_raw.eq_ignore_ascii_case("ALL") || src_raw.is_empty() {
                    "ALL".to_string()
                } else {
                    src_raw
                };
                let src_port = self.uis.redir_port.trim().to_string();
                self.uis.overlay_error = None;
                self.state.show_redir_dialog = false;
                self.blur();
                self.controller.dispatch(
                    CoreAction::AddRedirect { src, src_port, dst },
                    &mut self.state,
                    self.platform.as_ref(),
                );
            }
            Action::DiagRun(i) => {
                if self.state.active_diag_tool.is_none() {
                    self.controller.dispatch(CoreAction::RunDiagnostic { tool_idx: i }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::DiagCopy => {
                let text = self.state.net_out.clone();
                self.uis.diag_copy_ack_until = self.uis.time + 1.5;
                self.copy("diag", &text, "Diagnostic output copied");
            }
            Action::ToggleDiagHistory => self.uis.show_diag_history = !self.uis.show_diag_history,
            Action::DiagSelect(i) => {
                if let Some(entry) = self.state.diag_history.get(i).cloned() {
                    self.state.net_out = entry.output;
                    self.state.last_diag_ok = Some(entry.ok);
                    self.state.last_diag_ms = entry.duration_ms;
                    self.state.active_diag_tool = None;
                }
            }
            Action::FmReload => {
                let path = self.state.fm_path.clone();
                self.controller.dispatch(CoreAction::LoadDir { path, push_back: false }, &mut self.state, self.platform.as_ref());
            }
            Action::FmBack => {
                if let Some(prev) = self.state.fm_back_stack.pop() {
                    self.controller.dispatch(CoreAction::LoadDir { path: prev, push_back: false }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::FmCrumb(path) => {
                if path != self.state.fm_path {
                    self.controller.dispatch(CoreAction::LoadDir { path, push_back: true }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::FmDir(path) => {
                self.controller.dispatch(CoreAction::LoadDir { path, push_back: true }, &mut self.state, self.platform.as_ref());
            }
            Action::FmFile(path) => {
                if let Some(entry) = self.state.fm_entries.iter().find(|e| e.path == path).cloned() {
                    self.controller.dispatch(CoreAction::OpenFile { entry }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::FmCopyPath => {
                let p = self.state.fm_path.clone();
                self.uis.fm_path_ack_until = self.uis.time + 1.5;
                self.copy("path", &p, &format!("Copied path {p}"));
            }
            Action::FmCopySelected => {
                let paths = self.state.fm_selected_paths.join("\n");
                if !paths.is_empty() {
                    self.copy("paths", &paths, "Selected paths copied");
                }
            }
            Action::FmExitSelection => {
                self.state.fm_selection_mode = false;
                self.state.fm_selected_paths.clear();
            }
            Action::FmToggleSelect(path) => {
                if !self.state.fm_selection_mode {
                    self.state.fm_selection_mode = true;
                }
                if let Some(pos) = self.state.fm_selected_paths.iter().position(|p| p == &path) {
                    self.state.fm_selected_paths.remove(pos);
                } else {
                    self.state.fm_selected_paths.push(path);
                }
                if self.state.fm_selected_paths.is_empty() {
                    self.state.fm_selection_mode = false;
                }
            }
            Action::FmProps(path) => {
                if let Some(entry) = self.state.fm_entries.iter().find(|e| e.path == path).cloned() {
                    self.state.props_entry = Some(entry);
                }
            }
            Action::FmSort => {
                self.state.fm_sort_idx = (self.state.fm_sort_idx + 1) % 3;
            }
            Action::CopyPropsPath => {
                if let Some(entry) = self.state.props_entry.clone() {
                    self.state.props_entry = None;
                    self.blur();
                    self.copy("fpath", &entry.path, &format!("Copied {}", entry.path));
                }
            }
            Action::CopyDetailMac => {
                if let Some(dev) = self.state.detail_device.clone() {
                    self.copy("mac", &dev.mac, &format!("Copied MAC {}", dev.mac));
                }
            }
            Action::DismissOverlay => self.close_overlays(),
            Action::FmToggleSearch => {
                self.uis.show_fm_search = !self.uis.show_fm_search;
                if self.uis.show_fm_search {
                    self.focus_field(Some(FieldId::FmSearch));
                } else {
                    self.blur();
                }
            }
            Action::FmMove(_) => {}
            Action::LedOn => {
                let next = !self.state.led_enabled;
                let base = self.state.led_base_color;
                let b = self.state.led_brightness;
                self.controller.dispatch(CoreAction::ApplyLed { base_color: base, brightness: b, turn_on: next }, &mut self.state, self.platform.as_ref());
            }
            Action::LedApply => {
                if !self.state.led_busy {
                    let base = self.state.led_base_color;
                    let brightness = self.state.led_brightness;
                    let on = self.state.led_enabled;
                    self.controller.dispatch(
                        CoreAction::ApplyLed { base_color: base, brightness, turn_on: on },
                        &mut self.state,
                        self.platform.as_ref(),
                    );
                }
            }
            Action::LedSlider => {}
            Action::LedWheel => {}
            Action::LedPreset(c) | Action::LedRecent(c) => {
                let b = self.state.led_brightness;
                self.controller.dispatch(
                    CoreAction::ApplyLed { base_color: c, brightness: b, turn_on: true },
                    &mut self.state,
                    self.platform.as_ref(),
                );
            }
            Action::SvcRun(i) => {
                self.controller.dispatch(CoreAction::RunService { op_index: i }, &mut self.state, self.platform.as_ref());
            }
            Action::SvcToggleLog => self.uis.show_svc_log = !self.uis.show_svc_log,
            Action::SvcToggleHistory => self.uis.show_svc_history = !self.uis.show_svc_history,
            Action::OpenRootPw => {
                self.uis.root_pw.clear();
                self.uis.overlay_error = None;
                self.state.show_root_pw_dialog = true;
                self.focus_field(Some(FieldId::RootPw));
            }
            Action::ConfirmRootPw => {
                let pw = self.uis.root_pw.clone();
                if pw.is_empty() {
                    self.uis.overlay_shake_t = self.uis.time;
                    self.uis.overlay_error = Some("Password cannot be empty".to_string());
                    self.focus_field(Some(FieldId::RootPw));
                    return;
                }
                self.uis.overlay_error = None;
                self.state.show_root_pw_dialog = false;
                self.uis.root_pw.clear();
                self.blur();
                self.controller.dispatch(CoreAction::SetRootPassword(pw), &mut self.state, self.platform.as_ref());
            }
            Action::ClearSavedPass => {
                self.controller.dispatch(CoreAction::ClearSshPassword, &mut self.state, self.platform.as_ref());
            }
            Action::RebootRouter => {
                self.state.confirm_reboot = true;
                self.blur();
            }
            Action::ConfirmReboot => {
                self.state.confirm_reboot = false;
                if let Some(idx) = SERVICE_OPS.iter().position(|o| o.label == "Reboot Router") {
                    self.controller.dispatch(CoreAction::RunService { op_index: idx }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::CheckUpdates => {
                self.controller.dispatch(CoreAction::CheckUpdates, &mut self.state, self.platform.as_ref());
            }
            Action::UpdateInstall => {
                if let UpdateState::Ready { file, .. } = &self.state.update_state {
                    let path = file.clone();
                    self.controller.dispatch(CoreAction::InstallApk { path }, &mut self.state, self.platform.as_ref());
                }
            }
            Action::UpdateDismiss | Action::UpdateLater => {
                if !self.state.update_state.is_busy() {
                    self.state.update_state = UpdateState::Idle;
                }
            }
            Action::UpdateCancel => {
                self.controller.dispatch(CoreAction::CancelUpdate, &mut self.state, self.platform.as_ref());
            }
            Action::OpenUpdateSheet => {}
            Action::CloseUpdateSheet => {
                if !self.state.update_state.is_busy() {
                    self.state.update_state = UpdateState::Idle;
                }
            }
            Action::SshPassCancel => {
                self.state.ssh_pass_prompt = false;
                self.blur();
            }
            Action::SshPassSubmit => {
                if self.state.ssh_pass_draft.is_empty() {
                    self.uis.overlay_shake_t = self.uis.time;
                    self.uis.overlay_error = Some("Enter router SSH root password".to_string());
                    self.focus_field(Some(FieldId::SshPassDraft));
                    return;
                }
                self.uis.overlay_error = None;
                self.state.ssh_pass_prompt = false;
                self.blur();
                self.controller.dispatch(CoreAction::SubmitSshPassword, &mut self.state, self.platform.as_ref());
            }
            Action::CloseOverlay => self.close_overlays(),
            Action::EditorSave => {
                if let Some((path, text)) = self.state.editing_file.clone() {
                    self.state.editing_file = None;
                    self.blur();
                    self.controller.dispatch(
                        CoreAction::SaveFile { path, text },
                        &mut self.state,
                        self.platform.as_ref(),
                    );
                }
            }
            Action::EditorClose => {
                self.state.editing_file = None;
                self.blur();
            }
            Action::BannerDismiss => {
                self.state.banner = None;
                self.state.banner_until = None;
            }
            Action::ScrollToTop(i) => {
                let id = match i {
                    0 => ScrollId::Overview,
                    1 => ScrollId::Terminal,
                    2 => ScrollId::Network,
                    3 => ScrollId::Files,
                    _ => ScrollId::Controls,
                };
                self.uis.scroll.insert(id, 0.0);
            }
        }
    }

    pub fn build_scene(&mut self) -> Ui {
        let mut ui = Ui::new(self.width, self.height, self.top_inset, self.bottom_inset);
        let overlay = overlays::active(&self.state);
        let dock_hidden = self.uis.dock_vis < 0.02;
        let content_top = self.top_inset + 68.0;
        let content_bottom = if self.uis.ime_visible || self.uis.focus.is_some() {
            self.height - self.bottom_inset - 12.0
        } else if self.state.term_expanded && self.uis.screen == 1 {
            self.height - self.bottom_inset - 8.0
        } else {
            self.height - self.bottom_inset - 88.0
        };
        let mut ctx = FrameCtx {
            time: self.uis.time,
            blink_on: self.uis.blink_on,
            content_top,
            content_bottom,
            dock_hidden,
            scroll_max: std::collections::HashMap::new(),
            exploit_log_max: self.uis.exploit_log_max,
            layout: std::collections::HashMap::new(),
            rects: std::collections::HashMap::new(),
            wanted_tracks: Vec::new(),
            horiz_max: std::collections::HashMap::new(),
            horiz_rects: std::collections::HashMap::new(),
            width: self.width,
            scale: self.scale,
        };

        ui.bg_mode();
        ui.rect(Rect::new(0.0, 0.0, self.width, self.height), 0.0, BG_ROOT);
        let pos = self.uis.page_pos;
        let settled = self.page_settled();
        let center = pos.round() as i32;
        let lo = (center - 1).max(0);
        let hi = (center + 1).min(4);
        for idx in lo..=hi {
            let dx = (idx as f32 - pos) * self.width;
            if dx <= -self.width - 1.0 || dx >= self.width + 1.0 {
                continue;
            }
            let off = (idx as f32 - pos).abs().clamp(0.0, 1.0);
            let p_scale = 1.0 - off * 0.022;
            let p_alpha = 1.0 - off * 0.14;
            ui.translate_x = dx;
            ui.translate_y = 0.0;
            ui.clip = Some(Rect::new(0.0, 0.0, self.width, self.height));
            ui.hits_enabled = settled && idx as usize == self.uis.screen && !overlay;
            let pcx = self.width * 0.5;
            let pcy = self.height * 0.5;
            ui.with_xform(pcx, pcy, p_scale, p_alpha, |ui| match idx {
                0 => screens::overview::draw(ui, &self.state, &self.uis, &mut ctx),
                1 => screens::terminal::draw(ui, &self.state, &self.uis, &mut ctx),
                2 => screens::network::draw(ui, &self.state, &self.uis, &mut ctx),
                3 => screens::files::draw(ui, &self.state, &self.uis, &mut ctx),
                _ => screens::controls::draw(ui, &self.state, &self.uis, &mut ctx),
            });
        }
        ui.translate_x = 0.0;
        ui.translate_y = 0.0;
        ui.clip = None;
        ui.hits_enabled = true;
        for (id, h) in std::mem::take(&mut ctx.scroll_max) {
            self.uis.scroll_max.insert(id, h);
            self.uis.clamp_scroll(id);
        }
        for (id, l) in std::mem::take(&mut ctx.layout) {
            self.uis.last_layout.insert(id, l);
        }
        self.uis.rects = std::mem::take(&mut ctx.rects);
        self.uis.exploit_log_max = ctx.exploit_log_max;
        self.uis.exploit_log_scroll = self.uis.exploit_log_scroll.clamp(0.0, self.uis.exploit_log_max);
        self.uis.horiz_max = std::mem::take(&mut ctx.horiz_max);
        self.uis.horiz_rects = std::mem::take(&mut ctx.horiz_rects);
        for (k, max) in &self.uis.horiz_max {
            if let Some(v) = self.uis.horiz_scroll.get_mut(k) {
                *v = (*v).clamp(0.0, *max);
            }
        }

        ui.fg_mode();
        self.draw_chrome(&mut ui, &mut ctx, content_top, content_bottom, dock_hidden);
        if overlay || self.uis.overlay_t > 0.01 {
            overlays::draw(&mut ui, &self.state, &self.uis, &mut ctx);
        }
        let now_t = self.uis.time;
        for (key, target, init, stiffness, damping, rate) in ctx.wanted_tracks {
            self.uis
                .tracks
                .entry(key)
                .and_modify(|tr| {
                    if tr.rate > 0.0 && target <= 0.0 {
                        tr.val = 0.0;
                    }
                    tr.target = target;
                    tr.stiffness = stiffness;
                    tr.damping = damping;
                    tr.rate = rate;
                    tr.touched_at = now_t;
                })
                .or_insert(AnimTrack {
                    val: init,
                    vel: 0.0,
                    target,
                    stiffness,
                    damping,
                    rate,
                    touched_at: now_t,
                });
        }
        self.last_hits.clear();
        self.last_hits.extend_from_slice(&ui.hits);
        ui
    }

    fn draw_chrome(&mut self, ui: &mut Ui, _ctx: &mut FrameCtx, _content_top: f32, _content_bottom: f32, dock_hidden: bool) {
        let w = self.width;
        let top = self.top_inset;
        let header_h = HEADER_H;
        ui.blur_shaped(Rect::new(0.0, 0.0, w, top + 64.0), 14.0, 0x2208090C, 0.0, true);
        let split_y = top + 34.0;
        ui.grad(Rect::new(0.0, 0.0, w, split_y), 0.0, 0xEB08090C, 0x9908090C);
        ui.grad(Rect::new(0.0, split_y, w, (top + 64.0 - split_y).max(1.0)), 0.0, 0x9908090C, 0x0008090C);
        let active_scroll = self.uis.scroll_off(self.screen_scroll_id());
        let parallax_y = -(active_scroll * 0.05).min(12.0) * 0.25;
        let hdr_base_y = top + 14.0 + parallax_y;
        let t = self.uis.hdr_t.clamp(0.0, 1.0);
        let ease = self.uis.hdr_t.clamp(0.0, 1.15);
        if t < 0.98 && self.uis.hdr_prev != self.uis.hdr_screen {
            let old_title = Screen::from_index(self.uis.hdr_prev).title();
            let old_sc = 1.0 - 0.04 * t;
            let old_y = hdr_base_y - 10.0 * t;
            ui.with_xform(16.0, old_y + 12.0, old_sc, 1.0 - t, |ui| {
                ui.text_sb(old_title, 16.0, old_y, 20.0, INK_PRIMARY);
            });
        }
        let title = Screen::from_index(self.uis.hdr_screen).title();
        let new_sc = 0.94 + 0.06 * ease;
        let new_y = hdr_base_y + 10.0 * (1.0 - ease);
        ui.with_xform(16.0, new_y + 12.0, new_sc, t, |ui| {
            ui.text_sb(title, 16.0, new_y, 20.0, INK_PRIMARY);
        });

        let pill_w = 78.0;
        let pill_h = 36.0;
        let pill = Rect::new(w - 16.0 - pill_w, top + (header_h - pill_h) * 0.5 + parallax_y, pill_w, pill_h);
        ui.rect(pill, 18.0, SURFACE2);
        ui.stroke(pill, 18.0, BORDER_HAIR, 0.8);
        let dot_x = pill.x + 5.0 + 16.0;
        let dot_y = pill.y + pill_h * 0.5;
        let dot_col = if self.state.is_verified {
            ROOT_GREEN
        } else if self.state.verifying || self.state.is_jailbroken {
            WARM_AMBER
        } else {
            SYSTEM_RED
        };
        let dot_active = self.state.is_app_foreground && (self.state.is_verified || self.state.verifying);
        icons::draw_pulse_dot(ui, dot_x, dot_y, dot_col, dot_active, self.uis.time);
        ui.hit(Action::Verify, Rect::new(pill.x - 2.0, pill.y - 3.0, 41.0, 42.0));

        let up_x = pill.right() - 5.0 - 16.0;
        let update_busy = self.state.update_state.is_busy();
        if update_busy {
            let a0 = self.uis.time * 5.0;
            for k in 0..8 {
                let a = a0 + k as f32 * std::f32::consts::TAU / 8.0;
                let alpha = 0.25 + 0.75 * (k as f32 / 8.0);
                ui.circle(up_x + a.cos() * 5.5, dot_y + a.sin() * 5.5, 1.5, with_alpha(FIBER_BLUE, alpha));
            }
        } else {
            let tint = if matches!(self.state.update_state, UpdateState::Ready { .. }) {
                ROOT_GREEN
            } else {
                INK_PRIMARY
            };
            icons::draw(ui, Icon::Download, up_x - 8.5, dot_y - 8.5, 17.0, tint);
        }
        let upd_action = if matches!(self.state.update_state, UpdateState::Ready { .. }) {
            Action::UpdateInstall
        } else if matches!(self.state.update_state, UpdateState::Checking | UpdateState::Downloading { .. }) {
            Action::None
        } else {
            Action::CheckUpdates
        };
        ui.hit(upd_action, Rect::new(pill.right() - 39.0, pill.y - 3.0, 41.0, 42.0));

        if self.uis.banner_t > 0.01 && !self.uis.last_banner_text.is_empty() {
            let bt = self.uis.banner_t.clamp(0.0, 1.0);
            let tw = text_width(&self.uis.last_banner_text, 12.0);
            let bw = (tw + 52.0).min(w - 28.0);
            let target_y = top + 10.0;
            let by = target_y - (1.0 - bt) * 44.0;
            let br = Rect::new((w - bw) * 0.5, by, bw, 36.0);
            ui.with_alpha(bt, |ui| {
                ui.blur_shaped(br, 12.0, 0x55000000, 18.0, false);
                ui.rect(br, 18.0, SURFACE2);
                ui.stroke(br, 18.0, BORDER_STRONG, 0.8);
                if self.uis.last_banner_ok {
                    icons::draw_check_progress(ui, br.x + 13.0, br.y + 10.5, 15.0, self.uis.last_banner_color, self.uis.banner_check_t);
                } else {
                    ui.circle(br.x + 18.5, br.y + 18.0, 3.5, self.uis.last_banner_color);
                }
                let shown = ellipsize(&self.uis.last_banner_text, 12.0, bw - 50.0);
                ui.text(&shown, br.x + 35.0, br.y + 10.0, 12.0, INK_PRIMARY);
            });
            ui.hit(Action::BannerDismiss, br);
        }

        if self.uis.pull_offset > 3.0 {
            let p = (self.uis.pull_offset / 64.0).clamp(0.0, 1.0);
            let py = self.top_inset + 68.0 + self.uis.pull_offset * 0.42 - 14.0;
            let pr = Rect::new(w * 0.5 - 15.0, py, 30.0, 30.0);
            ui.with_alpha(p, |ui| {
                ui.rect(pr, 15.0, SURFACE2);
                ui.stroke(pr, 15.0, if p >= 1.0 { with_alpha(FIBER_BLUE, 0.7) } else { BORDER_STRONG }, 1.0);
                let col = if p >= 1.0 { FIBER_BLUE } else { INK_MUTED };
                let rot = self.uis.pull_offset * 0.06;
                icons::draw_rot(ui, Icon::Refresh, pr.x + 7.0, pr.y + 7.0, 16.0, col, rot);
            });
        }

        if !dock_hidden {
            self.draw_dock(ui);
        }
    }

    fn draw_dock(&mut self, ui: &mut Ui) {
        let vis = self.uis.dock_vis.clamp(0.0, 1.0);
        let slide_y = (1.0 - vis) * 110.0;
        let bottom = self.height - self.bottom_inset - DOCK_GAP + slide_y;
        let dw = (self.width - DOCK_MARGIN * 2.0).min(390.0).max(220.0);
        let dx = (self.width - dw) * 0.5;
        let dock = Rect::new(dx, bottom - DOCK_H, dw, DOCK_H);
        ui.with_alpha(vis, |ui| {
            let shadow = Rect::new(dock.x - 1.5, dock.y + 3.0, dock.w + 3.0, dock.h + 4.0);
            ui.rect(shadow, 28.0, 0x46000000);
            ui.blur_shaped(dock, 18.0, 0xC6141720, 26.0, false);
            ui.stroke(dock, 26.0, RIM_BOTTOM, 0.9);
            ui.rect(Rect::new(dock.x + 18.0, dock.y + 0.5, (dock.w - 36.0).max(0.0), 1.0), 0.5, RIM_TOP);
            let inner = dock.inset(4.0, 4.0);
            let slot_w = inner.w / 5.0;
            let fill_pos = self.uis.page_pos.clamp(0.0, 4.0);
            let sel_x = inner.x + slot_w * fill_pos;
            let trail_v = self.uis.page_spring_vel;
            if trail_v.abs() > 0.35 && self.uis.page_velocity > 0.05 {
                let tw = (trail_v.abs() * 3.8).min(slot_w * 0.45);
                let tx = if trail_v > 0.0 { sel_x - tw } else { sel_x + slot_w };
                let trail_a = (self.uis.page_velocity * 0.16).clamp(0.0, 0.14);
                ui.rect(Rect::new(tx.max(inner.x), inner.y + 2.0, tw, inner.h - 4.0), 20.0, with_alpha(FIBER_BLUE, trail_a));
            }
            let sel = Rect::new(sel_x, inner.y, slot_w, inner.h);
            ui.rect(sel, 22.0, with_alpha(FIBER_BLUE, 0.18));
            ui.stroke(sel, 22.0, with_alpha(FIBER_BLUE, 0.42), 0.8);
            let icons_list = [Icon::Overview, Icon::Terminal, Icon::Network, Icon::Folder, Icon::Controls];
            for i in 0..5 {
                let slot = Rect::new(inner.x + slot_w * i as f32, inner.y, slot_w, inner.h);
                let t = self.uis.dock_slot_t[i].clamp(0.0, 1.0);
                let tint = mix(INK_MUTED, FIBER_BLUE, t);
                let mut scale = 0.94 + 0.18 * t;
                if self.uis.dock_pulse_idx == i {
                    let dt = self.uis.time - self.uis.dock_pulse_t;
                    if (0.0..0.46).contains(&dt) {
                        let pulse = if dt < 0.14 {
                            let u = dt / 0.14;
                            1.0 + 0.22 * (1.0 - (1.0 - u) * (1.0 - u))
                        } else {
                            let u = ((dt - 0.14) / 0.32).clamp(0.0, 1.0);
                            1.0 + 0.22 * (1.0 - u) * (1.0 - u) * (u * 3.8).cos()
                        };
                        scale *= pulse;
                    }
                }
                let isz = 23.0 * scale.max(0.6);
                let cx = slot.x + slot.w * 0.5;
                let cy = slot.y + slot.h * 0.5 - t;
                icons::draw(ui, icons_list[i], cx - isz * 0.5, cy - isz * 0.5, isz, tint);
                if vis > 0.8 {
                    ui.hit(Action::DockTap(i), slot);
                }
            }
        });
    }
}

fn bool_f(v: bool) -> f32 {
    if v {
        1.0
    } else {
        0.0
    }
}

fn step_bool(cur: &mut f32, target: bool, k: f32) {
    let tgt = bool_f(target);
    *cur += (tgt - *cur) * k;
    if (*cur - tgt).abs() < 0.002 {
        *cur = tgt;
    }
}

fn pop_char(s: &mut String) {
    s.pop();
}

pub fn wrap_label(text: &str, size: f32, max_w: f32) -> String {
    ellipsize(text, size, max_w)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::storage::Prefs;

    fn make_app() -> App {
        let state = AppState::new(Prefs::in_memory(), "1.0.5".to_string());
        let plat: Arc<dyn Platform> = Arc::new(crate::platform::DefaultPlatform::new());
        let wake: crate::app::Wake = Arc::new(|| {});
        let mut app = App::new(state, plat, wake);
        app.resize(390.0, 844.0, 44.0, 28.0, 3.0);
        for _ in 0..80 {
            app.advance(0.016);
        }
        let _ = app.build_scene();
        app
    }

    #[test]
    fn slanted_vertical_scroll_never_triggers_pager_shake() {
        let mut app = make_app();
        app.pointer_down(180.0, 400.0);
        for step in 1..=8 {
            let x = 180.0 + step as f32 * 4.0;
            let y = 400.0 - step as f32 * 18.0;
            app.pointer_move(x, y);
            app.advance(0.008);
        }
        assert!(!app.is_dragging_pager());
        assert_eq!(app.uis.page_pos, 0.0);
        assert_eq!(app.uis.page_velocity, 0.0);
        assert!(app.uis.scroll_off(ScrollId::Overview) > 50.0);
        app.pointer_up(212.0, 256.0);
        assert_eq!(app.uis.page_target, 0);
    }

    #[test]
    fn horizontal_swipe_direction_matches_finger_and_bounds() {
        let mut app = make_app();
        app.pointer_down(320.0, 420.0);
        for step in 1..=8 {
            app.pointer_move(320.0 - step as f32 * 26.0, 420.0);
            std::thread::sleep(Duration::from_millis(6));
            app.advance(0.006);
        }
        assert!(app.is_dragging_pager());
        assert!(app.uis.page_pos > 0.2);
        app.pointer_up(112.0, 420.0);
        assert_eq!(app.uis.page_target, 1);

        for _ in 0..60 {
            app.advance(0.016);
        }
        assert_eq!(app.uis.screen, 1);

        app.pointer_down(60.0, 420.0);
        for step in 1..=8 {
            app.pointer_move(60.0 + step as f32 * 26.0, 420.0);
            std::thread::sleep(Duration::from_millis(6));
            app.advance(0.006);
        }
        assert!(app.is_dragging_pager());
        assert!(app.uis.page_pos < 0.8);
        app.pointer_up(268.0, 420.0);
        assert_eq!(app.uis.page_target, 0);
    }

    #[test]
    fn idle_verified_overview_settles_with_no_continuous_redraws() {
        let mut app = make_app();
        app.state.is_verified = true;
        app.state.is_app_foreground = true;
        for _ in 0..90 {
            app.advance(0.016);
        }
        assert!(!app.is_animating());
    }

    #[test]
    fn scene_build_performance_all_tabs() {
        let mut app = make_app();
        app.state.is_verified = true;
        let t0 = Instant::now();
        let mut max_bg = 0usize;
        let mut max_fg = 0usize;
        for frame in 0..250 {
            app.uis.page_target = (frame / 50) % 5;
            app.uis.page_pos = app.uis.page_target as f32;
            app.advance(0.016);
            let ui = app.build_scene();
            max_bg = max_bg.max(ui.bg.len());
            max_fg = max_fg.max(ui.fg.len());
        }
        let per_frame_us = t0.elapsed().as_secs_f64() * 1_000_000.0 / 250.0;
        assert!(per_frame_us < 8000.0, "scene build too slow: {per_frame_us:.1} us");
        assert!(max_bg > 20 && max_bg < 2500);
        assert!(max_fg > 5 && max_fg < 400);
    }

    #[test]
    fn spring_fling_carries_velocity_and_settles_cleanly() {
        let mut app = make_app();
        app.state.is_verified = true;
        app.pointer_down(330.0, 420.0);
        for step in 1..=6 {
            app.pointer_move(330.0 - step as f32 * 30.0, 420.0);
            std::thread::sleep(Duration::from_millis(6));
            app.advance(0.006);
        }
        app.pointer_up(150.0, 420.0);
        assert_eq!(app.uis.page_target, 1);
        assert!(app.uis.page_spring_vel.abs() > 0.2);
        for _ in 0..120 {
            app.advance(0.016);
        }
        assert_eq!(app.uis.page_pos, 1.0);
        assert_eq!(app.uis.page_spring_vel, 0.0);
        assert_eq!(app.uis.page_velocity, 0.0);
        assert!(!app.is_animating());
    }

    #[test]
    fn overlay_empty_submit_triggers_shake_and_inline_error() {
        let mut app = make_app();
        app.dispatch(Action::OpenBlockIp);
        assert!(app.state.show_block_dialog);
        app.dispatch(Action::ConfirmBlockIp);
        assert!(app.state.show_block_dialog);
        assert!(app.uis.overlay_error.is_some());
        assert!(app.uis.overlay_shake_t >= 0.0);
        app.on_char('1');
        assert!(app.uis.overlay_error.is_none());
    }

    #[test]
    fn overscroll_bottom_rubber_bands_and_springs_back() {
        let mut app = make_app();
        let max = app.uis.scroll_max_of(ScrollId::Overview);
        app.uis.scroll.insert(ScrollId::Overview, max);
        app.pointer_down(200.0, 500.0);
        app.pointer_move(200.0, 480.0);
        app.pointer_move(200.0, 360.0);
        assert!(app.uis.overscroll_bottom > 5.0 && app.uis.overscroll_bottom < 64.0);
        app.pointer_up(200.0, 360.0);
        for _ in 0..120 {
            app.advance(0.016);
        }
        assert_eq!(app.uis.overscroll_bottom, 0.0);
    }

    #[test]
    fn device_expand_animates_smoothly_and_settles() {
        let mut app = make_app();
        let mac = "aa:bb:cc:dd:ee:ff".to_string();
        app.state.devices.push(crate::models::DeviceInfo {
            name: "phone".into(),
            ip: "192.168.31.50".into(),
            mac: mac.clone(),
            blocked: false,
            expiry_epoch: 0,
        });
        app.uis.screen = 2;
        app.uis.page_target = 2;
        app.uis.page_pos = 2.0;
        app.uis.anim_dev_count = 1.0;
        for _ in 0..90 {
            app.advance(0.016);
        }
        let _ = app.build_scene();
        let key = format!("dev:{mac}");
        assert_eq!(app.uis.track_val(&key, 9.0), 0.0);

        app.dispatch(Action::DeviceExpand(mac.clone()));
        app.advance(0.016);
        let _ = app.build_scene();
        app.advance(0.032);
        let mid = app.uis.track_val(&key, 0.0);
        assert!(mid > 0.05 && mid < 0.99, "mid was {mid}");
        assert!(app.is_animating());

        for _ in 0..120 {
            app.advance(0.016);
            let _ = app.build_scene();
        }
        let settled = app.uis.track_val(&key, 0.0);
        assert!((settled - 1.0).abs() < 0.005, "settled was {settled}");
        assert!(!app.is_animating());
    }

    #[test]
    fn overlay_exit_retains_snapshot_until_collapsed() {
        let mut app = make_app();
        app.dispatch(Action::OpenBlockIp);
        for _ in 0..60 {
            app.advance(0.016);
            let _ = app.build_scene();
        }
        assert!(app.uis.overlay_t > 0.95);
        assert!(app.uis.last_overlay.is_some());

        app.dispatch(Action::DismissOverlay);
        app.advance(0.016);
        let ui = app.build_scene();
        assert!(!app.state.show_block_dialog);
        assert!(app.uis.overlay_t > 0.05);
        assert!(app.uis.last_overlay.is_some());
        assert!(ui.fg.len() > 12);

        for _ in 0..80 {
            app.advance(0.016);
            let _ = app.build_scene();
        }
        assert!(app.uis.overlay_t < 0.01);
        assert!(app.uis.last_overlay.is_none());
    }

    #[test]
    fn tab_history_back_pops_previous_tab() {
        let mut app = make_app();
        app.dispatch(Action::DockTap(2));
        app.dispatch(Action::DockTap(3));
        assert!(app.handle_back());
        assert_eq!(app.uis.page_target, 2);
        assert!(app.handle_back());
        assert_eq!(app.uis.page_target, 0);
        assert!(!app.handle_back());
    }

    #[test]
    fn terminal_suggestions_and_dir_transition_animate_and_settle() {
        let mut app = make_app();
        app.uis.screen = 1;
        app.uis.page_target = 1;
        app.uis.page_pos = 1.0;
        let _ = app.build_scene();
        app.state.term_cmd = "log".to_string();
        for _ in 0..4 {
            app.advance(0.016);
            let _ = app.build_scene();
        }
        assert!(!app.uis.prev_term_sugs.is_empty());
        let st = app.uis.track_val("term_sug", 0.0);
        assert!(st > 0.05);
        app.state.term_cmd.clear();
        app.advance(0.016);
        let _ = app.build_scene();
        assert!(!app.uis.prev_term_sugs.is_empty());

        app.state.fm_path = "/etc".to_string();
        app.advance(0.016);
        assert!(app.uis.fm_dir_enter_t < 0.9 && app.uis.fm_dir_enter_t > 0.0);
        for _ in 0..100 {
            app.advance(0.016);
        }
        assert!((app.uis.fm_dir_enter_t - 1.0).abs() < 0.005);
    }
}

