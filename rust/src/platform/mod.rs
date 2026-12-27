use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum HapticKind {
    Tick,
    LongPress,
}

pub trait Platform: Send + Sync {
    fn copy_text(&self, label: &str, text: &str);
    fn app_version(&self) -> String;
    fn cache_dir(&self) -> PathBuf;
    fn files_dir(&self) -> PathBuf;
    fn install_apk(&self, path: &Path) -> Result<(), String>;
    fn save_download(&self, name: &str, content: &str) -> Result<String, String>;
    fn haptic(&self, kind: HapticKind);
    fn set_text_input(&self, active: bool, cursor: Option<(f32, f32)>, multiline: bool);
    fn log(&self, msg: &str);
}

#[derive(Debug, Clone)]
pub struct HostPlatform {
    root: PathBuf,
    version: String,
}

impl Default for HostPlatform {
    fn default() -> Self {
        let root = std::env::temp_dir().join("jidurs-host");
        Self {
            root,
            version: env!("CARGO_PKG_VERSION").to_string(),
        }
    }
}

impl HostPlatform {
    pub fn with_root(root: PathBuf) -> Self {
        Self {
            root,
            version: env!("CARGO_PKG_VERSION").to_string(),
        }
    }

    pub fn cache_dir_path(&self) -> PathBuf {
        self.root.join("cache")
    }

    pub fn files_dir_path(&self) -> PathBuf {
        self.root.join("files")
    }
}

impl Platform for HostPlatform {
    fn copy_text(&self, _label: &str, _text: &str) {}

    fn app_version(&self) -> String {
        self.version.clone()
    }

    fn cache_dir(&self) -> PathBuf {
        self.cache_dir_path()
    }

    fn files_dir(&self) -> PathBuf {
        self.files_dir_path()
    }

    fn install_apk(&self, path: &Path) -> Result<(), String> {
        if path.exists() {
            Ok(())
        } else {
            Err(format!("APK not found: {}", path.display()))
        }
    }

    fn save_download(&self, name: &str, content: &str) -> Result<String, String> {
        let dir = self.files_dir_path();
        std::fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
        let file = dir.join(name);
        std::fs::write(&file, content).map_err(|e| e.to_string())?;
        Ok(format!("Saved {name}"))
    }

    fn haptic(&self, _kind: HapticKind) {}

    fn set_text_input(&self, _active: bool, _cursor: Option<(f32, f32)>, _multiline: bool) {}

    fn log(&self, _msg: &str) {}
}

#[cfg(target_os = "android")]
pub mod android;

#[cfg(not(target_os = "android"))]
pub mod host;

#[cfg(not(target_os = "android"))]
pub use host::HostPlatform as DefaultPlatform;

#[cfg(target_os = "android")]
pub use android::AndroidPlatform as DefaultPlatform;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn host_platform_saves_downloads() {
        let root = std::env::temp_dir().join(format!("jidurs-plat-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let p = HostPlatform::with_root(root.clone());
        assert_eq!(p.app_version(), env!("CARGO_PKG_VERSION"));
        let msg = p.save_download("x.txt", "hello").unwrap();
        assert_eq!(msg, "Saved x.txt");
        assert_eq!(
            std::fs::read_to_string(p.files_dir_path().join("x.txt")).unwrap(),
            "hello"
        );
        assert!(p.install_apk(Path::new("/nonexistent.apk")).is_err());
        let _ = std::fs::remove_dir_all(&root);
    }
}
