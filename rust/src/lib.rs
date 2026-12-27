pub mod app;
pub mod filesystem;
pub mod models;
pub mod network;
pub mod platform;
pub mod router;
pub mod services;
pub mod ssh;
pub mod storage;
pub mod updater;

#[cfg(feature = "android-app")]
pub mod entry;
#[cfg(feature = "android-app")]
pub mod graphics;
#[cfg(feature = "android-app")]
pub mod ui;

pub const APP_VERSION: &str = env!("CARGO_PKG_VERSION");
pub const PACKAGE_ID: &str = "com.mineogo.jidutool.rust";
pub const APP_LABEL: &str = "JIDU Rust";
pub const DEFAULT_HOST: &str = "192.168.31.1";
pub const DEFAULT_URL: &str = "https://192.168.31.1";
pub const DEFAULT_ADMIN_PASSWORD: &str = "Jiocentrum";
