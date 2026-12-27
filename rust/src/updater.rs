use crate::models::cmp_ver;
use futures_util::StreamExt;
use serde_json::Value;
use sha2::{Digest, Sha256};
use std::fs;
use std::io::{self, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::time::{Duration, Instant};

pub const RELEASES_URL: &str =
    "https://api.github.com/repos/MINEOGO/JIDU-JBR3AK/releases?per_page=30";
pub const USER_AGENT: &str = "airfiber-jbr3ak";
pub const RUST_TAG_PREFIX: &str = "rust-v";
pub const UPDATE_APK_NAME: &str = "airfiber-jbr3ak-update.apk";

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ReleaseInfo {
    pub tag: String,
    pub apk_url: String,
    pub apk_size: Option<u64>,
}

#[derive(Debug)]
pub enum UpdateError {
    Http(String),
    Json(String),
    NoRelease,
    NoAsset,
    Io(String),
    Cancelled,
}

impl UpdateError {
    pub fn message(&self) -> String {
        match self {
            UpdateError::Http(m) => m.clone(),
            UpdateError::Json(m) => m.clone(),
            UpdateError::NoRelease => "No Rust APK release found".to_string(),
            UpdateError::NoAsset => "No APK asset in release".to_string(),
            UpdateError::Io(m) => m.clone(),
            UpdateError::Cancelled => "Download cancelled".to_string(),
        }
    }
}

impl std::fmt::Display for UpdateError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.message())
    }
}

impl std::error::Error for UpdateError {}

pub fn build_client(api_timeout: Option<Duration>) -> Result<reqwest::Client, UpdateError> {
    let mut builder = reqwest::Client::builder()
        .user_agent(USER_AGENT)
        .redirect(reqwest::redirect::Policy::limited(7))
        .connect_timeout(Duration::from_millis(12_000))
        .timeout(api_timeout.unwrap_or(Duration::from_secs(300)));
    builder = builder.no_proxy();
    builder.build().map_err(|e| UpdateError::Http(e.to_string()))
}

pub fn select_rust_release(body: &Value) -> Option<ReleaseInfo> {
    let list = body.as_array()?;
    for rel in list {
        let tag = rel.get("tag_name")?.as_str()?.to_string();
        if !tag.starts_with(RUST_TAG_PREFIX) {
            continue;
        }
        let assets = rel.get("assets")?.as_array()?;
        for asset in assets {
            let name = asset.get("name").and_then(|n| n.as_str()).unwrap_or("");
            if !name.ends_with(".apk") {
                continue;
            }
            let url = asset
                .get("browser_download_url")
                .and_then(|u| u.as_str())
                .unwrap_or("");
            if url.is_empty() {
                continue;
            }
            let size = asset.get("size").and_then(|s| s.as_u64());
            return Some(ReleaseInfo {
                tag,
                apk_url: url.to_string(),
                apk_size: size,
            });
        }
    }
    None
}

pub async fn fetch_latest_rust_release(
    client: &reqwest::Client,
) -> Result<ReleaseInfo, UpdateError> {
    let resp = client
        .get(RELEASES_URL)
        .header("Accept", "application/vnd.github+json")
        .send()
        .await
        .map_err(|e| UpdateError::Http(e.to_string()))?;
    let status = resp.status();
    if !status.is_success() {
        return Err(UpdateError::Http(format!("GitHub HTTP {}", status.as_u16())));
    }
    let body: Value = resp
        .json()
        .await
        .map_err(|e| UpdateError::Json(e.to_string()))?;
    select_rust_release(&body).ok_or(UpdateError::NoRelease)
}

pub fn is_update_available(tag: &str, current: &str) -> bool {
    cmp_ver(tag, current) == std::cmp::Ordering::Greater
}

#[derive(Debug, Clone)]
pub struct DownloadedApk {
    pub path: PathBuf,
    pub sha256: String,
    pub bytes: u64,
}

pub async fn download_apk<F>(
    client: &reqwest::Client,
    url: &str,
    cache_dir: &Path,
    size_hint: Option<u64>,
    cancel: &AtomicBool,
    mut progress: F,
) -> Result<DownloadedApk, UpdateError>
where
    F: FnMut(u64, u64),
{
    let resp = client
        .get(url)
        .header("Accept", "application/octet-stream")
        .send()
        .await
        .map_err(|e| UpdateError::Http(e.to_string()))?;
    let status = resp.status();
    if !status.is_success() {
        return Err(UpdateError::Http(format!(
            "Download HTTP {}",
            status.as_u16()
        )));
    }
    let total = resp
        .content_length()
        .filter(|n| *n > 0)
        .or(size_hint)
        .unwrap_or(0);
    fs::create_dir_all(cache_dir).map_err(|e| UpdateError::Io(e.to_string()))?;
    let tmp = cache_dir.join(format!("{UPDATE_APK_NAME}.tmp"));
    let out = cache_dir.join(UPDATE_APK_NAME);
    if tmp.exists() {
        fs::remove_file(&tmp).map_err(|e| UpdateError::Io(e.to_string()))?;
    }
    let mut file = fs::File::create(&tmp).map_err(|e| UpdateError::Io(e.to_string()))?;
    let mut hasher = Sha256::new();
    let mut copied: u64 = 0;
    let mut last_ui = Instant::now() - Duration::from_secs(1);
    let mut stream = resp.bytes_stream();
    let result: Result<(), UpdateError> = async {
        while let Some(chunk) = stream.next().await {
            if cancel.load(Ordering::Relaxed) {
                return Err(UpdateError::Cancelled);
            }
            let bytes = chunk.map_err(|e| UpdateError::Http(e.to_string()))?;
            file.write_all(&bytes)
                .map_err(|e| UpdateError::Io(e.to_string()))?;
            hasher.update(&bytes);
            copied += bytes.len() as u64;
            let now = Instant::now();
            if now.duration_since(last_ui) >= Duration::from_millis(60)
                || (total > 0 && copied >= total)
            {
                last_ui = now;
                progress(copied, total);
            }
        }
        Ok(())
    }
    .await;
    drop(file);
    if let Err(e) = result {
        let _ = fs::remove_file(&tmp);
        return Err(e);
    }
    if cancel.load(Ordering::Relaxed) {
        let _ = fs::remove_file(&tmp);
        return Err(UpdateError::Cancelled);
    }
    if out.exists() {
        fs::remove_file(&out).map_err(|e| UpdateError::Io(e.to_string()))?;
    }
    fs::rename(&tmp, &out).map_err(|e| UpdateError::Io(e.to_string()))?;
    let digest = hasher.finalize();
    progress(copied, total.max(copied));
    Ok(DownloadedApk {
        path: out,
        sha256: hex::encode(digest),
        bytes: copied,
    })
}

pub fn sha256_file(path: &Path) -> io::Result<String> {
    let bytes = fs::read(path)?;
    let mut hasher = Sha256::new();
    hasher.update(&bytes);
    Ok(hex::encode(hasher.finalize()))
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn picks_only_rust_channel_releases() {
        let body = json!([
            {
                "tag_name": "v1.6.42",
                "assets": [{"name": "airfiber-jbr3ak-1.6.42.apk", "browser_download_url": "https://example.invalid/prod.apk", "size": 10}]
            },
            {
                "tag_name": "rust-v1.0.1",
                "assets": [
                    {"name": "notes.txt", "browser_download_url": "https://example.invalid/notes.txt"},
                    {"name": "jidu-rust.apk", "browser_download_url": "https://example.invalid/rust.apk", "size": 1234}
                ]
            }
        ]);
        let rel = select_rust_release(&body).unwrap();
        assert_eq!(rel.tag, "rust-v1.0.1");
        assert_eq!(rel.apk_url, "https://example.invalid/rust.apk");
        assert_eq!(rel.apk_size, Some(1234));
    }

    #[test]
    fn production_release_is_never_selected() {
        let body = json!([
            {"tag_name": "v1.6.99", "assets": [{"name": "airfiber-jbr3ak-1.6.99.apk", "browser_download_url": "https://example.invalid/prod.apk"}]}
        ]);
        assert!(select_rust_release(&body).is_none());
        assert!(select_rust_release(&json!({})).is_none());
    }

    #[test]
    fn version_gate_compares_against_current() {
        assert!(is_update_available("rust-v1.0.1", "1.0.0"));
        assert!(!is_update_available("rust-v1.0.0", "1.0.0"));
        assert!(!is_update_available("rust-v0.9.9", "1.0.0"));
    }
}
