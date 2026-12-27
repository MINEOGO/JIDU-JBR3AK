use crate::platform::{HapticKind, Platform};
use std::path::{Path, PathBuf};
#[cfg(feature = "android-app")]
use jni::objects::{JObject, JValue};

#[cfg(feature = "android-app")]
mod jni_ctx {
    use jni::objects::{GlobalRef, JObject, JValue};
    use jni::JavaVM;
    use std::sync::{Mutex, OnceLock};

    pub struct Ctx {
        pub vm: JavaVM,
        pub activity: GlobalRef,
    }

    static CTX: OnceLock<Ctx> = OnceLock::new();
    static APP: OnceLock<android_activity::AndroidApp> = OnceLock::new();
    static IME: Mutex<ImeState> = Mutex::new(ImeState {
        active: false,
        multiline: false,
        cursor: None,
    });

    pub struct ImeState {
        pub active: bool,
        pub multiline: bool,
        pub cursor: Option<(f32, f32)>,
    }

    pub fn init(vm: JavaVM, activity: GlobalRef) {
        let _ = CTX.set(Ctx { vm, activity });
    }

    pub fn set_app(app: android_activity::AndroidApp) {
        let _ = APP.set(app);
    }

    pub fn app() -> Option<&'static android_activity::AndroidApp> {
        APP.get()
    }

    pub fn ctx() -> Option<&'static Ctx> {
        CTX.get()
    }

    pub fn ime_state() -> (bool, bool, Option<(f32, f32)>) {
        let g = IME.lock().unwrap();
        (g.active, g.multiline, g.cursor)
    }

    pub fn update_ime(active: bool, cursor: Option<(f32, f32)>, multiline: bool) {
        let mut g = IME.lock().unwrap();
        let changed = g.active != active || g.multiline != multiline;
        g.active = active;
        g.multiline = multiline;
        g.cursor = cursor;
        drop(g);
        if changed {
            if let Some(app) = APP.get() {
                if active {
                    app.show_soft_input(false);
                } else {
                    app.hide_soft_input(false);
                }
            }
        }
    }

    pub fn with_env<R>(f: impl FnOnce(&mut jni::JNIEnv) -> R) -> Option<R> {
        let c = CTX.get()?;
        let mut env = c.vm.attach_current_thread().ok()?;
        let r = f(&mut env);
        if let Ok(true) = env.exception_check() {
            let _ = env.exception_describe();
            let _ = env.exception_clear();
        }
        Some(r)
    }

    pub fn jstr<'a>(env: &mut jni::JNIEnv<'a>, s: &str) -> Option<jni::objects::JString<'a>> {
        env.new_string(s).ok()
    }

    pub fn activity_obj<'a>(env: &mut jni::JNIEnv<'a>, c: &Ctx) -> Option<JObject<'a>> {
        let _ = env;
        Some(unsafe { JObject::from_raw(c.activity.as_obj().as_raw()) })
    }

    pub fn call_obj<'a>(
        env: &mut jni::JNIEnv<'a>,
        obj: &JObject<'a>,
        name: &str,
        sig: &str,
        args: &[JValue],
    ) -> Option<JObject<'static>> {
        let v = env.call_method(obj, name, sig, args).ok()?;
        let o = v.l().ok()?;
        Some(unsafe { JObject::from_raw(o.as_raw()) })
    }

    pub fn call_str<'a>(env: &mut jni::JNIEnv<'a>, obj: &JObject<'a>, name: &str, sig: &str, args: &[JValue]) -> Option<String> {
        let o = call_obj(env, obj, name, sig, args)?;
        let s = jni::objects::JString::from(o);
        env.get_string(&s).ok().map(|x| x.into())
    }

    pub fn dimen_px<'a>(env: &mut jni::JNIEnv<'a>, act: &JObject<'a>, key: &str) -> i32 {
        let Some(res) = call_obj(env, act, "getResources", "()Landroid/content/res/Resources;", &[]) else {
            return 0;
        };
        let Some(k) = jstr(env, key) else { return 0; };
        let Some(tp) = jstr(env, "dimen") else { return 0; };
        let Some(pkg) = jstr(env, "android") else { return 0; };
        let Ok(id) = env
            .call_method(
                &res,
                "getIdentifier",
                "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)I",
                &[JValue::Object(&k), JValue::Object(&tp), JValue::Object(&pkg)],
            )
            .and_then(|v| v.i())
        else {
            return 0;
        };
        if id <= 0 {
            return 0;
        }
        env.call_method(&res, "getDimensionPixelSize", "(I)I", &[JValue::Int(id)])
            .and_then(|v| v.i())
            .unwrap_or(0)
    }

    pub fn window_insets_px() -> Option<(f32, f32, bool)> {
        with_env(|env| -> Option<(f32, f32, bool)> {
            let c = ctx()?;
            let act = activity_obj(env, c)?;
            let win = call_obj(env, &act, "getWindow", "()Landroid/view/Window;", &[])?;
            let decor = call_obj(env, &win, "getDecorView", "()Landroid/view/View;", &[])?;
            let root = call_obj(env, &decor, "getRootWindowInsets", "()Landroid/view/WindowInsets;", &[]);
            let sdk = android_activity::AndroidApp::sdk_version();
            if let Some(wi) = root {
                if !wi.is_null() {
                    if sdk >= 30 {
                        let st_m = env
                            .call_static_method("android/view/WindowInsets$Type", "statusBars", "()I", &[])
                            .and_then(|v| v.i())
                            .unwrap_or(1);
                        let nav_m = env
                            .call_static_method("android/view/WindowInsets$Type", "navigationBars", "()I", &[])
                            .and_then(|v| v.i())
                            .unwrap_or(2);
                        let ime_m = env
                            .call_static_method("android/view/WindowInsets$Type", "ime", "()I", &[])
                            .and_then(|v| v.i())
                            .unwrap_or(8);
                        let st_ins = env
                            .call_method(&wi, "getInsets", "(I)Landroid/graphics/Insets;", &[JValue::Int(st_m)])
                            .ok()?
                            .l()
                            .ok()?;
                        let nav_ins = env
                            .call_method(&wi, "getInsets", "(I)Landroid/graphics/Insets;", &[JValue::Int(nav_m)])
                            .ok()?
                            .l()
                            .ok()?;
                        let top = env.get_field(&st_ins, "top", "I").and_then(|v| v.i()).unwrap_or(0);
                        let bot = env.get_field(&nav_ins, "bottom", "I").and_then(|v| v.i()).unwrap_or(0);
                        let ime_vis = env
                            .call_method(&wi, "isVisible", "(I)Z", &[JValue::Int(ime_m)])
                            .and_then(|v| v.z())
                            .unwrap_or(false);
                        let ime_bot = env
                            .call_method(&wi, "getInsets", "(I)Landroid/graphics/Insets;", &[JValue::Int(ime_m)])
                            .ok()
                            .and_then(|v| v.l().ok())
                            .and_then(|i| env.get_field(&i, "bottom", "I").and_then(|v| v.i()).ok())
                            .unwrap_or(0);
                        return Some((top.max(0) as f32, bot.max(0) as f32, ime_vis || ime_bot > bot + 4));
                    }
                    let mut top = env
                        .call_method(&wi, "getSystemWindowInsetTop", "()I", &[])
                        .and_then(|v| v.i())
                        .unwrap_or(0);
                    let bot_sys = env
                        .call_method(&wi, "getSystemWindowInsetBottom", "()I", &[])
                        .and_then(|v| v.i())
                        .unwrap_or(0);
                    if sdk >= 28 {
                        if let Some(cut) = call_obj(env, &wi, "getDisplayCutout", "()Landroid/view/DisplayCutout;", &[]) {
                            if !cut.is_null() {
                                let ctop = env
                                    .call_method(&cut, "getSafeInsetTop", "()I", &[])
                                    .and_then(|v| v.i())
                                    .unwrap_or(0);
                                top = top.max(ctop);
                            }
                        }
                    }
                    let nav_h = dimen_px(env, &act, "navigation_bar_height");
                    let ime_vis = bot_sys > (nav_h.max(48) * 3 / 2);
                    let bot = if ime_vis { nav_h } else { bot_sys };
                    return Some((top.max(0) as f32, bot.max(0) as f32, ime_vis));
                }
            }
            let st_h = dimen_px(env, &act, "status_bar_height");
            let nav_h = dimen_px(env, &act, "navigation_bar_height");
            Some((st_h.max(0) as f32, nav_h.max(0) as f32, false))
        })
        .flatten()
    }

    pub fn enable_high_refresh_rate() {
        with_env(|env| -> Option<()> {
            let c = ctx()?;
            let act = activity_obj(env, c)?;
            let win = call_obj(env, &act, "getWindow", "()Landroid/view/Window;", &[])?;
            let sdk = android_activity::AndroidApp::sdk_version();
            let disp = if sdk >= 30 {
                call_obj(env, &act, "getDisplay", "()Landroid/view/Display;", &[])?
            } else {
                let wm = call_obj(env, &act, "getWindowManager", "()Landroid/view/WindowManager;", &[])?;
                call_obj(env, &wm, "getDefaultDisplay", "()Landroid/view/Display;", &[])?
            };
            if disp.is_null() {
                return None;
            }
            let cur = call_obj(env, &disp, "getMode", "()Landroid/view/Display$Mode;", &[])?;
            let cur_id = env.get_method_id("android/view/Display$Mode", "getModeId", "()I").ok()?;
            let _ = cur_id;
            let best_id_cur = env.call_method(&cur, "getModeId", "()I", &[]).and_then(|v| v.i()).ok()?;
            let cw = env.call_method(&cur, "getPhysicalWidth", "()I", &[]).and_then(|v| v.i()).ok()?;
            let ch = env.call_method(&cur, "getPhysicalHeight", "()I", &[]).and_then(|v| v.i()).ok()?;
            let mut max_hz = env.call_method(&cur, "getRefreshRate", "()F", &[]).and_then(|v| v.f()).unwrap_or(60.0);
            let mut best_id = best_id_cur;
            let modes_obj = call_obj(env, &disp, "getSupportedModes", "()[Landroid/view/Display$Mode;", &[])?;
            let modes: jni::objects::JObjectArray = modes_obj.into();
            let len = env.get_array_length(&modes).ok()?;
            for i in 0..len {
                let Ok(m) = env.get_object_array_element(&modes, i) else { continue; };
                let mw = env.call_method(&m, "getPhysicalWidth", "()I", &[]).and_then(|v| v.i()).unwrap_or(0);
                let mh = env.call_method(&m, "getPhysicalHeight", "()I", &[]).and_then(|v| v.i()).unwrap_or(0);
                let hz = env.call_method(&m, "getRefreshRate", "()F", &[]).and_then(|v| v.f()).unwrap_or(0.0);
                let mid = env.call_method(&m, "getModeId", "()I", &[]).and_then(|v| v.i()).unwrap_or(best_id);
                if mw == cw && mh == ch && hz > max_hz {
                    max_hz = hz;
                    best_id = mid;
                }
            }
            if best_id != best_id_cur {
                let lp = call_obj(env, &win, "getAttributes", "()Landroid/view/WindowManager$LayoutParams;", &[])?;
                env.set_field(&lp, "preferredDisplayModeId", "I", JValue::Int(best_id)).ok()?;
                env.call_method(&win, "setAttributes", "(Landroid/view/WindowManager$LayoutParams;)V", &[JValue::Object(&lp)]).ok()?;
            }
            Some(())
        });
    }
}

#[derive(Debug, Clone)]
pub struct AndroidPlatform {
    root: PathBuf,
}

impl Default for AndroidPlatform {
    fn default() -> Self {
        let root = std::env::var("JIDURS_DATA_DIR")
            .map(PathBuf::from)
            .unwrap_or_else(|_| std::env::temp_dir().join("jidurs"));
        Self { root }
    }
}

impl AndroidPlatform {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn cache_dir_path(&self) -> PathBuf {
        self.root.join("cache")
    }

    pub fn files_dir_path(&self) -> PathBuf {
        self.root.join("files")
    }

    #[cfg(feature = "android-app")]
    pub fn init_jni(vm: jni::JavaVM, activity: jni::objects::GlobalRef) {
        jni_ctx::init(vm, activity);
    }

    #[cfg(feature = "android-app")]
    pub fn set_app(app: android_activity::AndroidApp) {
        jni_ctx::set_app(app);
    }

    #[cfg(feature = "android-app")]
    pub fn app() -> Option<&'static android_activity::AndroidApp> {
        jni_ctx::app()
    }

    #[cfg(feature = "android-app")]
    pub fn ime_state() -> (bool, bool, Option<(f32, f32)>) {
        jni_ctx::ime_state()
    }

    #[cfg(feature = "android-app")]
    pub fn window_insets_px() -> Option<(f32, f32, bool)> {
        jni_ctx::window_insets_px()
    }

    #[cfg(feature = "android-app")]
    pub fn enable_high_refresh_rate() {
        jni_ctx::enable_high_refresh_rate();
    }

    fn resolve_dir(&self, cache: bool) -> PathBuf {
        #[cfg(feature = "android-app")]
        {
            let got = jni_ctx::with_env(|env| {
                let c = jni_ctx::ctx()?;
                let act = jni_ctx::activity_obj(env, c)?;
                let name = if cache { "getCacheDir" } else { "getFilesDir" };
                let dir = jni_ctx::call_obj(env, &act, name, "()Ljava/io/File;", &[])?;
                jni_ctx::call_str(env, &dir, "getAbsolutePath", "()Ljava/lang/String;", &[])
            })
            .flatten();
            if let Some(p) = got {
                return PathBuf::from(p);
            }
        }
        if cache {
            self.cache_dir_path()
        } else {
            self.files_dir_path()
        }
    }

    #[cfg(feature = "android-app")]
    fn copy_impl(&self, label: &str, text: &str) -> bool {
        jni_ctx::with_env(|env| {
            let c = jni_ctx::ctx()?;
            let act = jni_ctx::activity_obj(env, c)?;
            let label_s = jni_ctx::jstr(env, label)?;
            let text_s = jni_ctx::jstr(env, text)?;
            let svc_name: JObject = jni_ctx::jstr(env, "clipboard")?.into();
            let clip = jni_ctx::call_obj(env, &act, "getSystemService", "(Ljava/lang/String;)Ljava/lang/Object;", &[JValue::Object(&svc_name)])?;
            let clip_data = env
                .call_static_method(
                    "android/content/ClipData",
                    "newPlainText",
                    "(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Landroid/content/ClipData;",
                    &[JValue::Object(&label_s), JValue::Object(&text_s)],
                )
                .ok()?
                .l()
                .ok()?;
            env.call_method(&clip, "setPrimaryClip", "(Landroid/content/ClipData;)V", &[JValue::Object(&clip_data)])
                .ok()?;
            Some(())
        })
        .is_some()
    }

    #[cfg(not(feature = "android-app"))]
    fn copy_impl(&self, _label: &str, _text: &str) -> bool {
        false
    }

    #[cfg(feature = "android-app")]
    fn save_download_impl(&self, name: &str, bytes: &[u8]) -> Result<String, String> {
        let files_dir = self.resolve_dir(false);
        let _ = std::fs::create_dir_all(&files_dir);
        let sdk = android_activity::AndroidApp::sdk_version();
        if sdk >= 29 {
            let res = jni_ctx::with_env(|env| -> Option<Result<String, String>> {
                let c = jni_ctx::ctx()?;
                let act = jni_ctx::activity_obj(env, c)?;
                let resolver = jni_ctx::call_obj(env, &act, "getContentResolver", "()Landroid/content/ContentResolver;", &[])?;
                let values = env
                    .new_object("android/content/ContentValues", "()V", &[])
                    .ok()?;
                let k_name = jni_ctx::jstr(env, "_display_name")?;
                let v_name = jni_ctx::jstr(env, name)?;
                env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/String;)V", &[JValue::Object(&k_name), JValue::Object(&v_name)]).ok()?;
                let uri_cls = env.find_class("android/provider/MediaStore$Downloads").ok()?;
                let base = env
                    .get_static_field(uri_cls, "EXTERNAL_CONTENT_URI", "Landroid/net/Uri;")
                    .ok()?
                    .l()
                    .ok()?;
                let uri = env
                    .call_method(&resolver, "insert", "(Landroid/net/Uri;Landroid/content/ContentValues;)Landroid/net/Uri;", &[JValue::Object(&base), JValue::Object(&values)])
                    .ok()?
                    .l()
                    .ok()?;
                if uri.is_null() {
                    return Some(Err("MediaStore insert failed".to_string()));
                }
                let mode = jni_ctx::jstr(env, "w")?;
                let fos = env
                    .call_method(&resolver, "openOutputStream", "(Landroid/net/Uri;Ljava/lang/String;)Ljava/io/OutputStream;", &[JValue::Object(&uri), JValue::Object(&mode)])
                    .ok()?
                    .l()
                    .ok()?;
                let arr = env.byte_array_from_slice(bytes).ok()?;
                env.call_method(&fos, "write", "([B)V", &[JValue::Object(&arr)]).ok()?;
                env.call_method(&fos, "close", "()V", &[]).ok()?;
                let pending = jni_ctx::jstr(env, "is_pending")?;
                let zero = env.new_object("java/lang/Integer", "(I)V", &[JValue::Int(0)]).ok()?;
                env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/Integer;)V", &[JValue::Object(&pending), JValue::Object(&zero)]).ok()?;
                env.call_method(&resolver, "update", "(Landroid/net/Uri;Landroid/content/ContentValues;Ljava/lang/String;[Ljava/lang/String;)I", &[JValue::Object(&uri), JValue::Object(&values), JValue::Object(&JObject::null()), JValue::Object(&JObject::null())]).ok()?;
                Some(Ok(format!("Saved to Downloads/{name}")))
            })
            .flatten();
            if let Some(r) = res {
                return r;
            }
        }
        let path = files_dir.join(name);
        std::fs::write(&path, bytes).map_err(|e| e.to_string())?;
        Ok(format!("Saved {name}"))
    }

    #[cfg(not(feature = "android-app"))]
    fn save_download_impl(&self, name: &str, bytes: &[u8]) -> Result<String, String> {
        let dir = self.resolve_dir(false);
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
        std::fs::write(dir.join(name), bytes).map_err(|e| e.to_string())?;
        Ok(format!("Saved {name}"))
    }

    #[cfg(feature = "android-app")]
    fn install_apk_impl(&self, path: &Path) -> Result<(), String> {
        let bytes = std::fs::read(path).map_err(|e| format!("read apk: {e}"))?;
        let name = "jidu-rust-update.apk";
        let res = jni_ctx::with_env(|env| -> Option<Result<(), String>> {
            let c = jni_ctx::ctx()?;
            let act = jni_ctx::activity_obj(env, c)?;
            let resolver = jni_ctx::call_obj(env, &act, "getContentResolver", "()Landroid/content/ContentResolver;", &[])?;
            let values = env.new_object("android/content/ContentValues", "()V", &[]).ok()?;
            let k_name = jni_ctx::jstr(env, "_display_name")?;
            let v_name = jni_ctx::jstr(env, name)?;
            env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/String;)V", &[JValue::Object(&k_name), JValue::Object(&v_name)]).ok()?;
            let k_mime = jni_ctx::jstr(env, "mime_type")?;
            let v_mime = jni_ctx::jstr(env, "application/vnd.android.package-archive")?;
            env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/String;)V", &[JValue::Object(&k_mime), JValue::Object(&v_mime)]).ok()?;
            let k_pending = jni_ctx::jstr(env, "is_pending")?;
            let one = env.new_object("java/lang/Integer", "(I)V", &[JValue::Int(1)]).ok()?;
            env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/Integer;)V", &[JValue::Object(&k_pending), JValue::Object(&one)]).ok()?;
            let uri_cls = env.find_class("android/provider/MediaStore$Downloads").ok()?;
            let base = env.get_static_field(uri_cls, "EXTERNAL_CONTENT_URI", "Landroid/net/Uri;").ok()?.l().ok()?;
            let uri = env
                .call_method(&resolver, "insert", "(Landroid/net/Uri;Landroid/content/ContentValues;)Landroid/net/Uri;", &[JValue::Object(&base), JValue::Object(&values)])
                .ok()?
                .l()
                .ok()?;
            if uri.is_null() {
                return Some(Err("MediaStore insert failed".to_string()));
            }
            let mode = jni_ctx::jstr(env, "w")?;
            let fos = env
                .call_method(&resolver, "openOutputStream", "(Landroid/net/Uri;Ljava/lang/String;)Ljava/io/OutputStream;", &[JValue::Object(&uri), JValue::Object(&mode)])
                .ok()?
                .l()
                .ok()?;
            let arr = env.byte_array_from_slice(&bytes).ok()?;
            env.call_method(&fos, "write", "([B)V", &[JValue::Object(&arr)]).ok()?;
            env.call_method(&fos, "close", "()V", &[]).ok()?;
            let zero = env.new_object("java/lang/Integer", "(I)V", &[JValue::Int(0)]).ok()?;
            env.call_method(&values, "put", "(Ljava/lang/String;Ljava/lang/Integer;)V", &[JValue::Object(&k_pending), JValue::Object(&zero)]).ok()?;
            env.call_method(&resolver, "update", "(Landroid/net/Uri;Landroid/content/ContentValues;Ljava/lang/String;[Ljava/lang/String;)I", &[JValue::Object(&uri), JValue::Object(&values), JValue::Object(&JObject::null()), JValue::Object(&JObject::null())]).ok()?;
            let view_action: JObject = jni_ctx::jstr(env, "android.intent.action.VIEW")?.into();
            let intent = env.new_object("android/content/Intent", "(Ljava/lang/String;)V", &[JValue::Object(&view_action)]).ok()?;
            let mime = jni_ctx::jstr(env, "application/vnd.android.package-archive")?;
            env.call_method(&intent, "setDataAndType", "(Landroid/net/Uri;Ljava/lang/String;)Landroid/content/Intent;", &[JValue::Object(&uri), JValue::Object(&mime)]).ok()?;
            let flags = 1 | 0x1000_0000;
            env.call_method(&intent, "addFlags", "(I)Landroid/content/Intent;", &[JValue::Int(flags)]).ok()?;
            env.call_method(&act, "startActivity", "(Landroid/content/Intent;)V", &[JValue::Object(&intent)]).ok()?;
            Some(Ok(()))
        })
        .flatten();
        res.unwrap_or_else(|| Err("installer launch failed".to_string()))
    }

    #[cfg(not(feature = "android-app"))]
    fn install_apk_impl(&self, path: &Path) -> Result<(), String> {
        if path.exists() {
            Ok(())
        } else {
            Err(format!("APK not found: {}", path.display()))
        }
    }

    #[cfg(feature = "android-app")]
    fn version_impl(&self) -> Option<String> {
        jni_ctx::with_env(|env| {
            let c = jni_ctx::ctx()?;
            let act = jni_ctx::activity_obj(env, c)?;
            let pkg = jni_ctx::call_str(env, &act, "getPackageName", "()Ljava/lang/String;", &[])?;
            let pm = jni_ctx::call_obj(env, &act, "getPackageManager", "()Landroid/content/pm/PackageManager;", &[])?;
            let pkg_s = jni_ctx::jstr(env, &pkg)?;
            let info = env
                .call_method(&pm, "getPackageInfo", "(Ljava/lang/String;I)Landroid/content/pm/PackageInfo;", &[JValue::Object(&pkg_s), JValue::Int(0)])
                .ok()?
                .l()
                .ok()?;
            let ver = env.get_field(&info, "versionName", "Ljava/lang/String;").ok()?.l().ok()?;
            let s = jni::objects::JString::from(ver);
            env.get_string(&s).ok().map(|x| x.into())
        })
        .flatten()
    }

    #[cfg(feature = "android-app")]
    fn haptic_impl(&self, ms: i64) {
        jni_ctx::with_env(|env| -> Option<()> {
            let c = jni_ctx::ctx()?;
            let act = jni_ctx::activity_obj(env, c)?;
            let vib_name: JObject = jni_ctx::jstr(env, "vibrator")?.into();
            let svc = jni_ctx::call_obj(env, &act, "getSystemService", "(Ljava/lang/String;)Ljava/lang/Object;", &[JValue::Object(&vib_name)])?;
            let sdk = android_activity::AndroidApp::sdk_version();
            if sdk >= 26 {
                let effect = env
                    .call_static_method("android/os/VibrationEffect", "createOneShot", "(JI)Landroid/os/VibrationEffect;", &[JValue::Long(ms), JValue::Int(-1)])
                    .ok()?
                    .l()
                    .ok()?;
                env.call_method(&svc, "vibrate", "(Landroid/os/VibrationEffect;)V", &[JValue::Object(&effect)]).ok()?;
            } else {
                env.call_method(&svc, "vibrate", "(J)V", &[JValue::Long(ms)]).ok()?;
            }
            Some(())
        });
    }

    #[cfg(not(feature = "android-app"))]
    fn haptic_impl(&self, _ms: i64) {}

    #[cfg(feature = "android-app")]
    fn log_impl(&self, msg: &str) {
        eprintln!("{msg}");
    }

    #[cfg(not(feature = "android-app"))]
    fn log_impl(&self, msg: &str) {
        log_line(msg);
    }
}

pub fn log_line(msg: &str) {
    #[cfg(all(target_os = "android", feature = "android-app"))]
    {
        log::info!("{msg}");
    }
    #[cfg(not(all(target_os = "android", feature = "android-app")))]
    {
        eprintln!("{msg}");
    }
}

impl Platform for AndroidPlatform {
    fn copy_text(&self, label: &str, text: &str) {
        self.copy_impl(label, text);
    }

    fn app_version(&self) -> String {
        #[cfg(feature = "android-app")]
        {
            if let Some(v) = self.version_impl() {
                if !v.is_empty() {
                    return v;
                }
            }
        }
        env!("CARGO_PKG_VERSION").to_string()
    }

    fn cache_dir(&self) -> PathBuf {
        let d = self.resolve_dir(true);
        let _ = std::fs::create_dir_all(&d);
        d
    }

    fn files_dir(&self) -> PathBuf {
        let d = self.resolve_dir(false);
        let _ = std::fs::create_dir_all(&d);
        d
    }

    fn install_apk(&self, path: &Path) -> Result<(), String> {
        self.install_apk_impl(path)
    }

    fn save_download(&self, name: &str, content: &str) -> Result<String, String> {
        self.save_download_impl(name, content.as_bytes())
    }

    fn haptic(&self, kind: HapticKind) {
        let ms = match kind {
            HapticKind::Tick => 12,
            HapticKind::LongPress => 28,
        };
        self.haptic_impl(ms);
    }

    fn set_text_input(&self, active: bool, cursor: Option<(f32, f32)>, multiline: bool) {
        #[cfg(feature = "android-app")]
        jni_ctx::update_ime(active, cursor, multiline);
        #[cfg(not(feature = "android-app"))]
        {
            let _ = (active, cursor, multiline);
        }
    }

    fn log(&self, msg: &str) {
        self.log_impl(msg);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn saves_into_files_dir_without_jni() {
        let root = std::env::temp_dir().join(format!("jidurs-android-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let p = AndroidPlatform { root: root.clone() };
        let msg = p.save_download("note.txt", "abc").unwrap();
        assert_eq!(msg, "Saved note.txt");
        assert_eq!(std::fs::read_to_string(root.join("files").join("note.txt")).unwrap(), "abc");
        let _ = std::fs::remove_dir_all(&root);
    }
}
