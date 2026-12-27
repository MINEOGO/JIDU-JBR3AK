use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;
use std::fs;
use std::io;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Default, Serialize, Deserialize)]
struct PrefsFile {
    entries: BTreeMap<String, String>,
}

#[derive(Debug, Clone)]
pub struct Prefs {
    path: Option<PathBuf>,
    entries: BTreeMap<String, String>,
}

impl Prefs {
    pub fn in_memory() -> Self {
        Self {
            path: None,
            entries: BTreeMap::new(),
        }
    }

    pub fn load(path: impl Into<PathBuf>) -> Self {
        let path = path.into();
        let entries = match fs::read_to_string(&path) {
            Ok(text) => serde_json::from_str::<PrefsFile>(&text)
                .map(|p| p.entries)
                .unwrap_or_default(),
            Err(_) => BTreeMap::new(),
        };
        Self {
            path: Some(path),
            entries,
        }
    }

    pub fn path(&self) -> Option<&Path> {
        self.path.as_deref()
    }

    pub fn get(&self, key: &str) -> Option<&str> {
        self.entries.get(key).map(|s| s.as_str())
    }

    pub fn string(&self, key: &str, default: &str) -> String {
        self.entries
            .get(key)
            .cloned()
            .unwrap_or_else(|| default.to_string())
    }

    pub fn bool(&self, key: &str, default: bool) -> bool {
        match self.entries.get(key).map(|s| s.as_str()) {
            Some("true") | Some("1") => true,
            Some("false") | Some("0") => false,
            _ => default,
        }
    }

    pub fn int(&self, key: &str, default: i64) -> i64 {
        self.entries
            .get(key)
            .and_then(|s| s.parse::<i64>().ok())
            .unwrap_or(default)
    }

    pub fn set(&mut self, key: &str, value: impl Into<String>) {
        self.entries.insert(key.to_string(), value.into());
    }

    pub fn set_bool(&mut self, key: &str, value: bool) {
        self.set(key, if value { "true" } else { "false" });
    }

    pub fn set_int(&mut self, key: &str, value: i64) {
        self.set(key, value.to_string());
    }

    pub fn remove(&mut self, key: &str) {
        self.entries.remove(key);
    }

    pub fn save(&self) -> io::Result<()> {
        let Some(path) = &self.path else {
            return Ok(());
        };
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        let body = serde_json::to_string_pretty(&PrefsFile {
            entries: self.entries.clone(),
        })
        .map_err(io::Error::other)?;
        let tmp = path.with_extension("json.tmp");
        fs::write(&tmp, body)?;
        fs::rename(&tmp, path)?;
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn round_trips_through_disk() {
        let dir = std::env::temp_dir().join(format!("jidurs-prefs-{}", std::process::id()));
        let _ = fs::remove_dir_all(&dir);
        let path = dir.join("prefs.json");
        let mut p = Prefs::load(&path);
        p.set("host", "192.168.31.1");
        p.set_bool("compact", true);
        p.set_int("font", 14);
        p.save().unwrap();
        let loaded = Prefs::load(&path);
        assert_eq!(loaded.string("host", ""), "192.168.31.1");
        assert!(loaded.bool("compact", false));
        assert_eq!(loaded.int("font", 12), 14);
        assert_eq!(loaded.bool("missing", true), true);
        let _ = fs::remove_dir_all(&dir);
    }

    #[test]
    fn memory_prefs_behave_like_defaults() {
        let mut p = Prefs::in_memory();
        assert_eq!(p.string("a", "b"), "b");
        p.set("a", "c");
        p.remove("a");
        assert_eq!(p.get("a"), None);
        p.save().unwrap();
    }
}
