use super::action::{Action, FieldId};
use super::draw::*;
use super::icons::{self, Icon};
use super::overlays;
use super::screens;
use super::state::{FrameCtx, ScrollId, UiState};
use crate::app::controller::Action as CoreAction;
use crate::app::state::AppState;
use crate::app::Controller;
use crate::models::{hsv_to_argb, NetSection, Screen, UpdateState};
use crate::network::devices::SPEED_RATES;
use crate::platform::{HapticKind, Platform};
use crate::services::manager::SERVICE_OPS;
use std::sync::Arc;

const DOCK_H: f32 = 58.0;
const HEADER_H: f32 = 54.0;
const DOCK_GAP: f32 = 12.0;
const DOCK_MARGIN: f32 = 18.0;
const LONG_PRESS_S: f32 = 0.45;
const DRAG_THRESHOLD: f32 = 8.0;

#[derive(Clone, Copy, PartialEq, Eq)]
enum DragMode {
    None,
    Vertical(ScrollId),
    TermScroll,
    Slider,
    Wheel,
    Pager,
    SheetDrag,
}

struct PointerState {
    active: bool,
    down_x: f32,
    down_y: f32,
    last_x: f32,
    last_y: f32,
    last_t: f32,
    start_t: f32,
    vel_x: f32,
    vel_y: f32,
    moved: bool,
    long_fired: bool,
    mode: DragMode,
    scroll_at_down: f32,
    term_at_down: f32,
    page_base: f32,
    hit: Option<Hit>,
}

impl PointerState {
    fn new() -> Self {
        Self {
            active: false,
            down_x: 0.0,
            down_y: 0.0,
            last_x: 0.0,
            last_y: 0.0,
            last_t: 0.0,
            start_t: 0.0,
            vel_x: 0.0,
            vel_y: 0.0,
            moved: false,
            long_fired: false,
            mode: DragMode::None,
            scroll_at_down: 0.0,
            term_at_down: 0.0,
            page_base: 0.0,
            hit: None,
        }
    }
}

pub struct App {
    pub state: AppState,
    pub uis: UiState,
    pub controller: Controller,
    pub platform: Arc<dyn Platform>,
    ptr: PointerState,
    scroll_vel: f32,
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

    fn advance_motion(&mut self, dt: f32) {
        let k_fast = 1.0 - (-dt * 18.0).exp();
        let k_spring = 1.0 - (-dt * 14.0).exp();
        let k_num = 1.0 - (-dt * 8.5).exp();

        let cur = self.uis.screen;
        if cur != self.uis.hdr_screen {
            self.uis.hdr_prev = self.uis.hdr_screen;
            self.uis.hdr_screen = cur;
            self.uis.hdr_t = 0.0;
        } else if self.uis.hdr_t < 1.0 {
            self.uis.hdr_t = (self.uis.hdr_t + dt / 0.17).min(1.0);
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
        let dock_should_show = !self.state.term_expanded && !self.uis.ime_visible && self.uis.focus.is_none() && !overlay;
        let dock_target = if dock_should_show { 1.0 } else { 0.0 };
        self.uis.dock_vis += (dock_target - self.uis.dock_vis) * k_spring;
        if (self.uis.dock_vis - dock_target).abs() < 0.002 {
            self.uis.dock_vis = dock_target;
        }

        if let Some(b) = self.state.banner_active().cloned() {
            let is_new = self.uis.last_banner_text != b.text;
            self.uis.last_banner_text = b.text;
            self.uis.last_banner_color = b.color;
            self.uis.last_banner_ok = b.is_success;
            if is_new {
                self.uis.banner_check_t = 0.0;
            }
            self.uis.banner_t += (1.0 - self.uis.banner_t) * k_fast;
            self.uis.banner_check_t = (self.uis.banner_check_t + dt / 0.30).min(1.0);
        } else {
            self.uis.banner_t += (0.0 - self.uis.banner_t) * k_fast;
            if self.uis.banner_t < 0.01 {
                self.uis.banner_t = 0.0;
                self.uis.banner_check_t = 0.0;
            }
        }

        let net_t = self.state.net_section as usize as f32;
        self.uis.seg_net_pos += (net_t - self.uis.seg_net_pos) * k_fast;
        let rng_t = self.state.telemetry_range_idx as f32;
        self.uis.seg_range_pos += (rng_t - self.uis.seg_range_pos) * k_fast;

        let boot_t = if self.state.boot_ssh { 1.0 } else { 0.0 };
        self.uis.boot_sw_t += (boot_t - self.uis.boot_sw_t) * k_fast;
        let led_t = if self.state.led_enabled { 1.0 } else { 0.0 };
        self.uis.led_sw_t += (led_t - self.uis.led_sw_t) * k_fast;

        let lh_target = if self.uis.log_expanded { 230.0 } else { 130.0 };
        self.uis.exploit_log_h += (lh_target - self.uis.exploit_log_h) * k_spring;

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
            self.uis.sheet_snap_y += (self.uis.sheet_drag_y - self.uis.sheet_snap_y) * k_spring;
            if !overlay {
                self.uis.sheet_drag_y = 0.0;
                self.uis.sheet_snap_y = 0.0;
            }
        } else {
            self.uis.sheet_snap_y = self.uis.sheet_drag_y;
        }

        let press_target = if self.ptr.active && self.uis.press_rect.is_some() && !self.ptr.moved {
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
        if self.ptr.active || self.scroll_vel.abs() < 12.0 {
            self.scroll_vel = 0.0;
            return;
        }
        let cur = self.uis.scroll_off(self.screen_scroll_id());
        let max = self.uis.scroll_max_of(self.screen_scroll_id());
        let next = (cur + self.scroll_vel * dt).clamp(0.0, max);
        self.uis.scroll.insert(self.screen_scroll_id(), next);
        self.scroll_vel *= (-dt * 5.5).exp();
        if next <= 0.0 || next >= max {
            self.scroll_vel = 0.0;
        }
    }

    fn advance_page(&mut self, dt: f32) {
        if self.ptr.active && self.ptr.mode == DragMode::Pager {
            return;
        }
        let target = self.uis.page_target as f32;
        let diff = target - self.uis.page_pos;
        if diff.abs() > 0.0015 {
            let k = 1.0 - (-dt * 15.0).exp();
            self.uis.page_pos += diff * k;
            self.uis.page_velocity = diff * 12.0;
        } else {
            self.uis.page_pos = target;
            self.uis.page_velocity = 0.0;
        }
        self.uis.page_pos = self.uis.page_pos.clamp(0.0, 4.0);
        if self.uis.page_pos != self.uis.page_target as f32 {
            self.uis.screen = self.uis.page_target.min(4);
        } else {
            self.uis.screen = self.uis.page_target.min(4);
        }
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

    pub fn pump(&mut self, dt: f32) -> bool {
        let banner_before = self.state.banner_active().is_some();
        let expired = self.state.expire_banner();
        self.advance(dt);
        let drained = self.controller.drain(&mut self.state, self.platform.as_ref());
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

    pub fn is_animating(&self) -> bool {
        let st = &self.state;
        let page_moving = (self.uis.page_pos - self.uis.page_target as f32).abs() > 0.002;
        let terminal_cursor = self.uis.page_target == 1 && self.page_settled();
        let focus = self.uis.focus.is_some();
        let scroll_fling = self.scroll_vel.abs() >= 12.0;
        let hdr_anim = self.uis.hdr_t < 0.999;
        let tab_enter = self.uis.tab_enter_t.iter().enumerate().any(|(i, t)| self.uis.tab_visited[i] && *t < 0.599);
        let dock_anim = (self.uis.dock_vis - 0.0).abs() > 0.01 && (self.uis.dock_vis - 1.0).abs() > 0.01;
        let banner_anim = self.uis.banner_t > 0.01;
        let seg_anim = (self.uis.seg_net_pos - self.state.net_section as usize as f32).abs() > 0.004
            || (self.uis.seg_range_pos - self.state.telemetry_range_idx as f32).abs() > 0.004;
        let ov_anim = (self.uis.overlay_t - if overlays::active(st) { 1.0 } else { 0.0 }).abs() > 0.01;
        let press_anim = self.uis.press_t > 0.01;
        let live_pulse = (self.uis.page_target == 0 || self.uis.page_target == 2) && st.is_verified && st.is_app_foreground;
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
            || st.update_state.is_busy()
            || st.banner_active().is_some();
        page_moving || terminal_cursor || focus || scroll_fling || hdr_anim || tab_enter || dock_anim || banner_anim || seg_anim || ov_anim || press_anim || live_pulse || active_work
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
        let t = self.uis.time;
        self.scroll_vel = 0.0;
        self.ptr = PointerState::new();
        self.ptr.active = true;
        self.ptr.down_x = x;
        self.ptr.down_y = y;
        self.ptr.last_x = x;
        self.ptr.last_y = y;
        self.ptr.last_t = t;
        self.ptr.start_t = t;
        self.ptr.scroll_at_down = self.uis.scroll_off(self.screen_scroll_id());
        self.ptr.term_at_down = self.uis.term_scroll;
        self.ptr.page_base = self.uis.page_pos;
        self.ptr.hit = hit.clone();
        self.uis.press_pos = (x, y);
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
        let t = self.uis.time;
        let dt = (t - self.ptr.last_t).max(0.0001);
        let dx = x - self.ptr.last_x;
        let dy = y - self.ptr.last_y;
        self.ptr.vel_x = self.ptr.vel_x * 0.6 + (dx / dt) * 0.4;
        self.ptr.vel_y = self.ptr.vel_y * 0.6 + (dy / dt) * 0.4;
        self.ptr.last_x = x;
        self.ptr.last_y = y;
        self.ptr.last_t = t;
        let total_dx = x - self.ptr.down_x;
        let total_dy = y - self.ptr.down_y;
        if !self.ptr.moved && (total_dx * total_dx + total_dy * total_dy).sqrt() > DRAG_THRESHOLD {
            self.ptr.moved = true;
            if matches!(self.ptr.mode, DragMode::Slider | DragMode::Wheel) {
                self.ptr.mode = match self.ptr.mode {
                    DragMode::Slider => DragMode::Slider,
                    _ => DragMode::Wheel,
                };
                self.blur();
            } else if self.ptr.hit.as_ref().map(|h| h.fg).unwrap_or(false) {
                self.ptr.mode = DragMode::None;
            } else if total_dx.abs() > total_dy.abs() * 1.15 && !self.moved_locked() {
                if !self.has_overlay() && self.uis.focus.is_none() {
                    self.ptr.mode = DragMode::Pager;
                    self.blur();
                    self.ptr.page_base = self.uis.page_pos;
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
                    } else {
                        self.ptr.mode = DragMode::Vertical(tid);
                    }
                } else {
                    self.ptr.mode = DragMode::None;
                }
            }
        }
        match self.ptr.mode {
            DragMode::Slider | DragMode::Wheel => self.apply_led_drag(x, y),
            DragMode::Pager => {
                let vw = self.width.max(1.0);
                let pos = self.ptr.page_base - total_dx / vw;
                self.uis.page_pos = pos.clamp(-0.05, 4.05);
                self.uis.page_velocity = self.ptr.vel_x * 0.75;
            }
            DragMode::Vertical(id) => {
                let max = self.uis.scroll_max_of(id);
                let base = self.ptr.scroll_at_down;
                let off = (base - total_dy).clamp(0.0, max);
                self.uis.scroll.insert(id, off);
            }
            DragMode::TermScroll => {
                let off = (self.ptr.term_at_down - total_dy).max(0.0);
                self.uis.term_scroll = off;
            }
            DragMode::SheetDrag => {
                self.uis.sheet_drag_y = total_dy.max(0.0);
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
        let _ = (x, y);
        self.ptr.active = false;
        let mode = self.ptr.mode;
        match mode {
            DragMode::Pager => {
                let vw = self.width.max(1.0);
                let total_dx = x - self.ptr.down_x;
                let vel_pages = self.ptr.vel_x / vw;
                let mut target = self.uis.page_pos.round() as i32;
                if vel_pages.abs() > 1.2 {
                    target = if vel_pages > 0.0 {
                        self.uis.page_pos.floor() as i32 + 1
                    } else {
                        self.uis.page_pos.ceil() as i32 - 1
                    };
                } else if total_dx.abs() > vw * 0.18 {
                    target = if total_dx < 0.0 {
                        self.uis.page_pos.floor() as i32 + 1
                    } else {
                        self.uis.page_pos.ceil() as i32 - 1
                    };
                }
                let target = target.clamp(0, 4) as usize;
                self.uis.page_target = target;
                self.uis.page_velocity = self.ptr.vel_x * 0.5;
                if target != self.uis.screen {
                    self.platform.haptic(HapticKind::Tick);
                }
            }
            DragMode::Vertical(_) => {
                self.scroll_vel = -self.ptr.vel_y;
            }
            DragMode::Slider | DragMode::Wheel => {}
            DragMode::TermScroll => {}
            DragMode::SheetDrag => {
                if self.uis.sheet_drag_y > 110.0 || self.ptr.vel_y > 420.0 {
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
        if self.uis.page_target != 0 {
            self.uis.page_target = 0;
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
                    self.uis.scroll.insert(id, 0.0);
                    self.uis.term_scroll = 0.0;
                    self.uis.dock_pulse_t = self.uis.time;
                    self.uis.dock_pulse_idx = i;
                } else {
                    self.uis.page_target = i;
                    self.uis.screen = i;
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
            Action::TermScrollBottom => self.uis.term_scroll = 0.0,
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
                self.state.show_block_dialog = true;
                self.focus_field(Some(FieldId::BlockIp));
            }
            Action::OpenForward => {
                self.uis.fwd_ext.clear();
                self.uis.fwd_ip.clear();
                self.uis.fwd_port.clear();
                self.state.show_fwd_dialog = true;
                self.focus_field(Some(FieldId::ForwardExt));
            }
            Action::OpenRedirect => {
                self.uis.redir_src = "ALL".to_string();
                self.uis.redir_port = "80".to_string();
                self.uis.redir_dst.clear();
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
                    self.focus_field(Some(FieldId::BlockIp));
                    return;
                }
                let port = self.uis.block_port.trim().to_string();
                self.state.show_block_dialog = false;
                self.blur();
                self.controller.dispatch(CoreAction::BlockIp { ip, port }, &mut self.state, self.platform.as_ref());
            }
            Action::ConfirmForward => {
                let ext = self.uis.fwd_ext.trim().to_string();
                let internal_ip = self.uis.fwd_ip.trim().to_string();
                let internal_port = self.uis.fwd_port.trim().to_string();
                if ext.is_empty() || internal_ip.is_empty() || internal_port.is_empty() {
                    return;
                }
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
                    return;
                }
                let src_raw = self.uis.redir_src.trim().to_string();
                let src = if src_raw.eq_ignore_ascii_case("ALL") || src_raw.is_empty() {
                    "ALL".to_string()
                } else {
                    src_raw
                };
                let src_port = self.uis.redir_port.trim().to_string();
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
                self.state.show_root_pw_dialog = true;
                self.focus_field(Some(FieldId::RootPw));
            }
            Action::ConfirmRootPw => {
                let pw = self.uis.root_pw.clone();
                if pw.is_empty() {
                    return;
                }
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
                    self.focus_field(Some(FieldId::SshPassDraft));
                    return;
                }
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
            layout: std::collections::HashMap::new(),
            rects: std::collections::HashMap::new(),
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
        for (id, h) in ctx.scroll_max.clone() {
            self.uis.scroll_max.insert(id, h);
            self.uis.clamp_scroll(id);
        }
        for (id, l) in ctx.layout.clone() {
            self.uis.last_layout.insert(id, l);
        }
        self.uis.rects = ctx.rects.clone();

        ui.fg_mode();
        self.draw_chrome(&mut ui, content_top, content_bottom, dock_hidden);
        if overlay || self.uis.overlay_t > 0.01 {
            overlays::draw(&mut ui, &self.state, &self.uis, &mut ctx);
        }
        self.last_hits = ui.hits.clone();
        ui
    }

    fn draw_chrome(&mut self, ui: &mut Ui, _content_top: f32, _content_bottom: f32, dock_hidden: bool) {
        let w = self.width;
        let top = self.top_inset;
        let header_h = HEADER_H;
        ui.blur_shaped(Rect::new(0.0, 0.0, w, top + 64.0), 13.0, 0x3A08090C, 0.0, true);
        ui.grad(
            Rect::new(0.0, 0.0, w, top + 64.0),
            0.0,
            0xEB08090C,
            0x0008090C,
        );
        let active_scroll = self.uis.scroll_off(self.screen_scroll_id());
        let parallax_y = -(active_scroll * 0.05).min(12.0) * 0.25;
        let hdr_base_y = top + 14.0 + parallax_y;
        let t = self.uis.hdr_t.clamp(0.0, 1.0);
        let ease = 1.0 - (1.0 - t).powi(3);
        if ease < 0.98 && self.uis.hdr_prev != self.uis.hdr_screen {
            let old_title = Screen::from_index(self.uis.hdr_prev).title();
            let old_sc = 1.0 - 0.04 * ease;
            let old_y = hdr_base_y - 10.0 * ease;
            ui.with_xform(16.0, old_y + 12.0, old_sc, 1.0 - ease, |ui| {
                ui.text(old_title, 16.0, old_y, 20.0, INK_PRIMARY);
            });
        }
        let title = Screen::from_index(self.uis.hdr_screen).title();
        let new_sc = 0.94 + 0.06 * ease;
        let new_y = hdr_base_y + 10.0 * (1.0 - ease);
        ui.with_xform(16.0, new_y + 12.0, new_sc, ease, |ui| {
            ui.text(title, 16.0, new_y, 20.0, INK_PRIMARY);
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
        ui.hit(Action::Verify, Rect::new(pill.x + 2.0, pill.y + 4.0, 34.0, 28.0));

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
        ui.hit(upd_action, Rect::new(pill.right() - 37.0, pill.y + 4.0, 34.0, 28.0));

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
            ui.blur_shaped(dock, 16.0, 0x44000000, 26.0, false);
            ui.rect(dock, 26.0, 0xD8141720);
            ui.stroke(dock, 26.0, BORDER_STRONG, 0.9);
            let inner = dock.inset(4.0, 4.0);
            let slot_w = inner.w / 5.0;
            let fill_pos = self.uis.page_pos.clamp(0.0, 4.0);
            let sel_x = inner.x + slot_w * fill_pos;
            let sel = Rect::new(sel_x, inner.y, slot_w, inner.h);
            ui.rect(sel, 22.0, with_alpha(FIBER_BLUE, 0.18));
            ui.stroke(sel, 22.0, with_alpha(FIBER_BLUE, 0.42), 0.8);
            let icons_list = [Icon::Overview, Icon::Terminal, Icon::Network, Icon::Folder, Icon::Controls];
            let nearest = self.uis.page_pos.round() as usize;
            for i in 0..5 {
                let slot = Rect::new(inner.x + slot_w * i as f32, inner.y, slot_w, inner.h);
                let selected = i == nearest;
                let tint = if selected { FIBER_BLUE } else { INK_MUTED };
                let mut scale = if selected { 1.12 } else { 0.94 };
                if self.uis.dock_pulse_idx == i {
                    let dt = self.uis.time - self.uis.dock_pulse_t;
                    if (0.0..0.55).contains(&dt) {
                        let k = dt / 0.55;
                        scale *= 1.0 + 0.22 * (1.0 - k) * (k * std::f32::consts::PI * 2.0).sin().abs().max(1.0 - k);
                    }
                }
                let isz = 23.0 * scale.max(0.6);
                let cx = slot.x + slot.w * 0.5;
                let cy = slot.y + slot.h * 0.5 - if selected { 1.0 } else { 0.0 };
                icons::draw(ui, icons_list[i], cx - isz * 0.5, cy - isz * 0.5, isz, tint);
                if vis > 0.8 {
                    ui.hit(Action::DockTap(i), slot);
                }
            }
        });
    }
}

fn pop_char(s: &mut String) {
    s.pop();
}

pub fn wrap_label(text: &str, size: f32, max_w: f32) -> String {
    ellipsize(text, size, max_w)
}
