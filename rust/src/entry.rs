use crate::app::controller::Action as CoreAction;
use crate::app::state::AppState;
use crate::app::Wake;
use crate::graphics::{rss_kb, Renderer};
use crate::platform::android::AndroidPlatform;
use crate::platform::Platform;
use crate::storage::prefs::Prefs;
use crate::ui::app::App;
use std::future::Future;
use std::pin::Pin;
use std::sync::Arc;
use std::task::{Context, Poll, RawWaker, RawWakerVTable, Waker};
use std::time::{Duration, Instant};
use winit::application::ApplicationHandler;
use winit::event::{
    ElementState, Ime, MouseButton, MouseScrollDelta, TouchPhase, WindowEvent,
};
use winit::event_loop::{ActiveEventLoop, ControlFlow, EventLoop, EventLoopProxy};
use winit::keyboard::{Key, NamedKey};
use winit::window::{Window, WindowId};

fn block_on<F: Future>(fut: F) -> F::Output {
    fn noop(_: *const ()) {}
    fn clone(p: *const ()) -> RawWaker {
        RawWaker::new(p, &VTABLE)
    }
    static VTABLE: RawWakerVTable = RawWakerVTable::new(clone, noop, noop, noop);
    let waker = unsafe { Waker::from_raw(RawWaker::new(std::ptr::null(), &VTABLE)) };
    let mut cx = Context::from_waker(&waker);
    let mut fut = Box::pin(fut);
    loop {
        if let Poll::Ready(v) = Pin::as_mut(&mut fut).poll(&mut cx) {
            return v;
        }
        std::thread::yield_now();
    }
}

struct View {
    window: Arc<Window>,
    renderer: Renderer,
}

struct Root {
    proxy: EventLoopProxy<()>,
    platform: Arc<dyn Platform>,
    app: Option<App>,
    view: Option<View>,
    android_app: Option<winit::platform::android::activity::AndroidApp>,
    width_px: u32,
    height_px: u32,
    cursor: (f32, f32),
    mouse_down: bool,
    touch_id: Option<u64>,
    last_tick: Instant,
    stats_t0: Instant,
    frames: u32,
    cpu_ms: f32,
    log_failures: u32,
    last_insets: (f32, f32, bool),
    last_insets_t: Instant,
    was_animating: bool,
    last_focus: Option<crate::ui::action::FieldId>,
}

impl Root {
    fn new(
        proxy: EventLoopProxy<()>,
        platform: Arc<dyn Platform>,
        android_app: Option<winit::platform::android::activity::AndroidApp>,
    ) -> Self {
        Self {
            proxy,
            platform,
            app: None,
            view: None,
            android_app,
            width_px: 1,
            height_px: 1,
            cursor: (0.0, 0.0),
            mouse_down: false,
            touch_id: None,
            last_tick: Instant::now(),
            stats_t0: Instant::now(),
            frames: 0,
            cpu_ms: 0.0,
            log_failures: 0,
            last_insets: (0.0, 0.0, false),
            last_insets_t: Instant::now() - Duration::from_secs(1),
            was_animating: false,
            last_focus: None,
        }
    }

    fn insets_px(&self) -> (f32, f32, bool) {
        #[cfg(feature = "android-app")]
        if let Some(got) = AndroidPlatform::window_insets_px() {
            return got;
        }
        if let Some(a) = &self.android_app {
            if let Some(r) = a.window_insets(winit::platform::android::activity::InsetType::SystemBars) {
                return (r.top.max(0) as f32, r.bottom.max(0) as f32, false);
            }
        }
        (0.0, 0.0, false)
    }

    fn sync_insets(&mut self) -> bool {
        let cur = self.insets_px();
        self.last_insets_t = Instant::now();
        if (cur.0 - self.last_insets.0).abs() > 0.5
            || (cur.1 - self.last_insets.1).abs() > 0.5
            || cur.2 != self.last_insets.2
        {
            self.last_insets = cur;
            let scale = self.scale();
            let lw = self.width_px as f32 / scale;
            let lh = self.height_px as f32 / scale;
            if let Some(app) = &mut self.app {
                app.resize(lw, lh, cur.0 / scale, cur.1 / scale, scale);
                app.uis.ime_visible = cur.2;
            }
            return true;
        }
        false
    }

    fn ensure_app(&mut self) -> Result<(), String> {
        if self.app.is_some() {
            return Ok(());
        }
        let files = self.platform.files_dir();
        let _ = std::fs::create_dir_all(&files);
        let prefs = Prefs::load(files.join("prefs.json"));
        let state = AppState::new(prefs, self.platform.app_version());
        let proxy = self.proxy.clone();
        let wake: Wake = Arc::new(move || {
            let _ = proxy.send_event(());
        });
        let mut app = App::new(state, self.platform.clone(), wake);
        app.controller.dispatch(
            CoreAction::Verify { from_pull: false },
            &mut app.state,
            self.platform.as_ref(),
        );
        self.app = Some(app);
        Ok(())
    }

    fn apply_size(&mut self, w: u32, h: u32) {
        self.width_px = w.max(1);
        self.height_px = h.max(1);
        let ins = self.insets_px();
        self.last_insets = ins;
        self.last_insets_t = Instant::now();
        if let (Some(app), Some(view)) = (&mut self.app, &mut self.view) {
            let scale = view.window.scale_factor() as f32;
            let scale = if scale.is_finite() && scale > 0.05 { scale } else { 1.0 };
            let lw = self.width_px as f32 / scale;
            let lh = self.height_px as f32 / scale;
            app.resize(lw, lh, ins.0 / scale, ins.1 / scale, scale);
            app.uis.ime_visible = ins.2;
            view.renderer.resize(self.width_px, self.height_px);
            view.window.request_redraw();
        }
    }

    fn render(&mut self) {
        let (Some(app), Some(view)) = (&mut self.app, &mut self.view) else {
            return;
        };
        if self.width_px <= 1 || self.height_px <= 1 {
            return;
        }
        let blur_scale = app.uis.device_blur_scale.clamp(0.0, 1.0);
        let moving = (app.uis.page_pos - app.uis.page_target as f32).abs() > 0.002 || app.is_dragging_pager();
        let mx_dp = if moving {
            (app.uis.page_velocity * 5.0 * blur_scale).clamp(0.0, 5.0)
        } else {
            0.0
        };
        let my_dp = (app.uis.scroll_blur_norm * 2.6 * blur_scale).clamp(0.0, 2.6);
        let motion_x = if mx_dp > 0.45 { mx_dp * app.scale } else { 0.0 };
        let motion_y = if my_dp > 0.45 { my_dp * app.scale } else { 0.0 };
        let ui = app.build_scene();
        match view.renderer.render(&ui, app.scale, motion_x, motion_y) {
            Ok(()) => {
                self.frames += 1;
                self.cpu_ms += view.renderer.stats.cpu_ms;
                app.uis.record_frame_ms(view.renderer.stats.cpu_ms);
            }
            Err(e) => {
                if self.log_failures < 5 {
                    self.log_failures += 1;
                    app.platform.log(&format!("[gfx] render: {e}"));
                }
            }
        }
    }

    fn log_stats(&mut self) {
        let elapsed = self.stats_t0.elapsed();
        if elapsed < Duration::from_secs(5) {
            return;
        }
        if self.frames > 0 {
            let secs = elapsed.as_secs_f32().max(0.001);
            let (inst, blurs) = match &self.view {
                Some(v) => (v.renderer.stats.instances, v.renderer.stats.blurs),
                None => (0, 0),
            };
            let avg = self.cpu_ms / self.frames as f32;
            self.platform.log(&format!(
                "[perf] frames={} fps={:.1} cpu_ms={:.2} inst={} blurs={} rss_kb={}",
                self.frames,
                self.frames as f32 / secs,
                avg,
                inst,
                blurs,
                rss_kb()
            ));
        }
        self.frames = 0;
        self.cpu_ms = 0.0;
        self.stats_t0 = Instant::now();
    }

    fn scale(&self) -> f32 {
        self.view
            .as_ref()
            .map(|v| {
                let s = v.window.scale_factor() as f32;
                if s.is_finite() && s > 0.05 {
                    s
                } else {
                    1.0
                }
            })
            .unwrap_or(1.0)
    }

    fn pointer_pos(&self) -> (f32, f32) {
        let s = self.scale();
        (self.cursor.0 / s, self.cursor.1 / s)
    }
}

impl ApplicationHandler<()> for Root {
    fn resumed(&mut self, event_loop: &ActiveEventLoop) {
        if self.view.is_some() {
            return;
        }
        if let Some(app) = &mut self.app {
            app.state.is_app_foreground = true;
        }
        if let Err(e) = self.ensure_app() {
            self.platform.log(&format!("[boot] state init failed: {e}"));
            event_loop.exit();
            return;
        }
        let attrs = Window::default_attributes()
            .with_title("JIDU Rust")
            .with_theme(Some(winit::window::Theme::Dark));
        let window = match event_loop.create_window(attrs) {
            Ok(w) => Arc::new(w),
            Err(e) => {
                self.platform.log(&format!("[boot] window failed: {e}"));
                event_loop.exit();
                return;
            }
        };
        let renderer = match block_on(Renderer::new(window.clone())) {
            Ok(r) => r,
            Err(e) => {
                self.platform.log(&format!("[boot] renderer init failed: {e}"));
                event_loop.exit();
                return;
            }
        };
        let size = window.inner_size();
        #[cfg(feature = "android-app")]
        AndroidPlatform::enable_high_refresh_rate();
        self.view = Some(View { window, renderer });
        self.apply_size(size.width, size.height);
        let anim = matches!(self.app.as_ref(), Some(a) if a.is_animating());
        self.last_tick = Instant::now();
        if !anim {
            self.was_animating = false;
        }
        event_loop.set_control_flow(ControlFlow::WaitUntil(
            Instant::now() + Duration::from_millis(250),
        ));
    }

    fn suspended(&mut self, _event_loop: &ActiveEventLoop) {
        if let Some(app) = &mut self.app {
            app.state.is_app_foreground = false;
            app.blur();
        }
        self.view = None;
        self.mouse_down = false;
        self.touch_id = None;
    }

    fn user_event(&mut self, _event_loop: &ActiveEventLoop, _event: ()) {
        if let Some(view) = &self.view {
            view.window.request_redraw();
        }
    }

    fn window_event(&mut self, event_loop: &ActiveEventLoop, _window_id: WindowId, event: WindowEvent) {
        match event {
            WindowEvent::Resized(size) => {
                self.apply_size(size.width, size.height);
            }
            WindowEvent::ScaleFactorChanged { .. } => {
                let size = self.view.as_ref().map(|v| v.window.inner_size());
                if let Some(s) = size {
                    self.apply_size(s.width, s.height);
                }
            }
            WindowEvent::RedrawRequested => {
                if self.app.is_none() || self.view.is_none() {
                    return;
                }
                let (focus, keep_going) = {
                    let app = self.app.as_mut().unwrap();
                    let now = Instant::now();
                    let dt = if self.was_animating {
                        (now - self.last_tick).as_secs_f32().clamp(0.001, 0.033)
                    } else {
                        (now - self.last_tick).as_secs_f32().clamp(0.001, 0.016)
                    };
                    self.last_tick = now;
                    app.pump(dt);
                    (app.uis.focus, app.is_animating())
                };
                if focus != self.last_focus {
                    self.last_focus = focus;
                    self.sync_insets();
                }
                self.render();
                self.was_animating = keep_going;
                if keep_going {
                    if let Some(view) = &self.view {
                        view.window.request_redraw();
                    }
                }
            }
            WindowEvent::Touch(t) => {
                let s = self.scale();
                let lx = t.location.x as f32 / s;
                let ly = t.location.y as f32 / s;
                match t.phase {
                    TouchPhase::Started => {
                        self.touch_id = Some(t.id);
                        self.mouse_down = false;
                        if let Some(app) = &mut self.app {
                            app.pointer_down(lx, ly);
                        }
                    }
                    TouchPhase::Moved => {
                        if self.touch_id == Some(t.id) {
                            if let Some(app) = &mut self.app {
                                app.pointer_move(lx, ly);
                            }
                        }
                    }
                    TouchPhase::Ended => {
                        if self.touch_id == Some(t.id) {
                            self.touch_id = None;
                            if let Some(app) = &mut self.app {
                                app.pointer_up(lx, ly);
                            }
                        }
                    }
                    TouchPhase::Cancelled => {
                        if self.touch_id == Some(t.id) {
                            self.touch_id = None;
                            if let Some(app) = &mut self.app {
                                app.pointer_cancel();
                            }
                        }
                    }
                }
                if let Some(view) = &self.view {
                    view.window.request_redraw();
                }
            }
            WindowEvent::CursorMoved { position, .. } => {
                self.cursor = (position.x as f32, position.y as f32);
                if self.mouse_down {
                    let (lx, ly) = self.pointer_pos();
                    if let Some(app) = &mut self.app {
                        app.pointer_move(lx, ly);
                    }
                }
            }
            WindowEvent::MouseInput { state, button, .. } => {
                if button == MouseButton::Left {
                    let (lx, ly) = self.pointer_pos();
                    match state {
                        ElementState::Pressed => {
                            self.mouse_down = true;
                            if let Some(app) = &mut self.app {
                                app.pointer_down(lx, ly);
                            }
                        }
                        ElementState::Released => {
                            self.mouse_down = false;
                            if let Some(app) = &mut self.app {
                                app.pointer_up(lx, ly);
                            }
                        }
                    }
                    if let Some(view) = &self.view {
                        view.window.request_redraw();
                    }
                }
            }
            WindowEvent::MouseWheel { delta, .. } => {
                let dy = match delta {
                    MouseScrollDelta::LineDelta(_, y) => y * 48.0,
                    MouseScrollDelta::PixelDelta(p) => p.y as f32,
                };
                if let Some(app) = &mut self.app {
                    app.scroll_wheel(-dy, true);
                }
                if let Some(view) = &self.view {
                    view.window.request_redraw();
                }
            }
            WindowEvent::KeyboardInput { event, .. } => {
                if event.state != ElementState::Pressed {
                    return;
                }
                let mut consumed = true;
                match &event.logical_key {
                    Key::Named(NamedKey::BrowserBack) => {
                        let handled = self.app.as_mut().map(|a| a.handle_back()).unwrap_or(false);
                        if !handled {
                            event_loop.exit();
                        }
                    }
                    Key::Named(NamedKey::Escape) => {
                        if let Some(app) = &mut self.app {
                            let handled = app.handle_back();
                            if !handled {
                                app.blur();
                            }
                        }
                    }
                    Key::Named(NamedKey::Enter) => {
                        if let Some(app) = &mut self.app {
                            app.on_enter();
                        }
                        if let Some(view) = &self.view {
                            view.window.request_redraw();
                        }
                    }
                    Key::Named(NamedKey::Backspace) => {
                        if let Some(app) = &mut self.app {
                            app.on_backspace();
                        }
                        if let Some(view) = &self.view {
                            view.window.request_redraw();
                        }
                    }
                    Key::Named(NamedKey::Space) => {
                        if let Some(app) = &mut self.app {
                            app.on_char(' ');
                        }
                        if let Some(view) = &self.view {
                            view.window.request_redraw();
                        }
                    }
                    Key::Character(s) => {
                        if let Some(app) = &mut self.app {
                            for c in s.chars() {
                                app.on_char(c);
                            }
                        }
                        if let Some(view) = &self.view {
                            view.window.request_redraw();
                        }
                    }
                    _ => consumed = false,
                }
                let _ = consumed;
            }
            WindowEvent::Ime(ime) => match ime {
                Ime::Commit(text) => {
                    if let Some(app) = &mut self.app {
                        app.on_ime_commit(&text);
                    }
                    if let Some(view) = &self.view {
                        view.window.request_redraw();
                    }
                }
                _ => {}
            },
            WindowEvent::Focused(focused) => {
                if let Some(app) = &mut self.app {
                    app.state.is_app_foreground = focused;
                }
                if focused {
                    self.sync_insets();
                }
                if let Some(view) = &self.view {
                    view.window.request_redraw();
                }
            }
            WindowEvent::Occluded(occluded) => {
                if let Some(app) = &mut self.app {
                    app.state.is_app_foreground = !occluded;
                }
            }
            WindowEvent::CloseRequested => {
                event_loop.exit();
            }
            _ => {}
        }
    }

    fn about_to_wait(&mut self, event_loop: &ActiveEventLoop) {
        if self.app.is_none() || self.view.is_none() {
            event_loop.set_control_flow(ControlFlow::Wait);
            return;
        }
        let insets_changed = if self.last_focus.is_some() && self.last_insets_t.elapsed() >= Duration::from_millis(160) {
            self.sync_insets()
        } else {
            false
        };
        let (changed, anim, wait) = match &mut self.app {
            Some(app) => {
                let ch = app.drain_background();
                (ch, app.is_animating(), app.idle_wait())
            }
            None => (false, false, Duration::from_millis(250)),
        };
        if changed || insets_changed || (anim && !self.was_animating) {
            if let Some(view) = &self.view {
                view.window.request_redraw();
            }
        }
        self.log_stats();
        if anim {
            event_loop.set_control_flow(ControlFlow::Wait);
        } else {
            event_loop.set_control_flow(ControlFlow::WaitUntil(Instant::now() + wait));
        }
    }
}

pub fn run() {
    let event_loop = match EventLoop::builder().build() {
        Ok(e) => e,
        Err(e) => {
            crate::platform::android::log_line(&format!("[boot] event loop failed: {e}"));
            return;
        }
    };
    let proxy = event_loop.create_proxy();
    let platform: Arc<dyn Platform> = Arc::new(AndroidPlatform::new());
    let mut root = Root::new(proxy, platform, None);
    if let Err(e) = event_loop.run_app(&mut root) {
        crate::platform::android::log_line(&format!("[boot] run failed: {e}"));
    }
}

#[cfg(target_os = "android")]
#[no_mangle]
pub fn android_main(app: winit::platform::android::activity::AndroidApp) {
    use winit::platform::android::EventLoopBuilderExtAndroid;
    android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("JiduRust"),
    );
    let vm = match unsafe { jni::JavaVM::from_raw(app.vm_as_ptr() as *mut jni::sys::JavaVM) } {
        Ok(v) => v,
        Err(e) => {
            crate::platform::android::log_line(&format!("[boot] jvm: {e}"));
            return;
        }
    };
    let global = (|| -> Result<jni::objects::GlobalRef, String> {
        let env = vm.attach_current_thread().map_err(|e| format!("attach: {e}"))?;
        let act = unsafe { jni::objects::JObject::from_raw(app.activity_as_ptr() as jni::sys::jobject) };
        env.new_global_ref(act).map_err(|e| format!("global: {e}"))
    })();
    match global {
        Ok(g) => AndroidPlatform::init_jni(vm, g),
        Err(e) => {
            crate::platform::android::log_line(&format!("[boot] jni: {e}"));
            return;
        }
    }
    AndroidPlatform::set_app(app.clone());
    let event_loop = match EventLoop::builder().with_android_app(app.clone()).build() {
        Ok(e) => e,
        Err(e) => {
            crate::platform::android::log_line(&format!("[boot] event loop failed: {e}"));
            return;
        }
    };
    let proxy = event_loop.create_proxy();
    let platform: Arc<dyn Platform> = Arc::new(AndroidPlatform::new());
    let mut root = Root::new(proxy, platform, Some(app));
    if let Err(e) = event_loop.run_app(&mut root) {
        crate::platform::android::log_line(&format!("[boot] run failed: {e}"));
    }
}
