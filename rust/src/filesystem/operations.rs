use super::browser::{clean_path, parent_path};
use base64::Engine;

pub fn encode_file_body(text: &str) -> String {
    base64::engine::general_purpose::STANDARD.encode(text.as_bytes())
}

pub fn decode_file_body(b64: &str) -> Result<String, String> {
    base64::engine::general_purpose::STANDARD
        .decode(b64.trim())
        .map_err(|e| e.to_string())
        .map(|bytes| String::from_utf8_lossy(&bytes).into_owned())
}

#[derive(Debug, Clone, Default)]
pub struct BrowserState {
    pub path: String,
    pub back_stack: Vec<String>,
    pub entries: Vec<crate::models::FileEntry>,
    pub version: u64,
    pub selected_paths: Vec<String>,
    pub selection_mode: bool,
    pub loading: bool,
    pub error: Option<String>,
    pub search: String,
    pub sort_idx: usize,
}

impl BrowserState {
    pub fn root() -> Self {
        Self {
            path: "/".to_string(),
            ..Default::default()
        }
    }

    pub fn prepare_navigation(&mut self, requested: &str, push_back: bool) -> String {
        let clean = clean_path(requested);
        if push_back && self.path != clean {
            self.back_stack.push(self.path.clone());
        }
        self.loading = true;
        self.error = None;
        self.selection_mode = false;
        self.selected_paths.clear();
        clean
    }

    pub fn apply_listing(&mut self, clean: &str, result: Result<Vec<crate::models::FileEntry>, String>) {
        self.loading = false;
        match result {
            Ok(entries) => {
                self.path = clean.to_string();
                self.entries = entries;
                self.version += 1;
            }
            Err(e) => self.error = Some(e),
        }
    }

    pub fn go_back(&mut self) -> String {
        if let Some(prev) = self.back_stack.pop() {
            prev
        } else {
            parent_path(&self.path)
        }
    }

    pub fn toggle_selection(&mut self, path: &str) {
        if let Some(pos) = self.selected_paths.iter().position(|p| p == path) {
            self.selected_paths.remove(pos);
        } else {
            self.selected_paths.push(path.to_string());
        }
        self.selection_mode = !self.selected_paths.is_empty();
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn base64_roundtrip_preserves_utf8() {
        let body = "uci set wireless.radio0.disabled='0'\n# café\n";
        let enc = encode_file_body(body);
        assert_eq!(decode_file_body(&enc).unwrap(), body);
    }

    #[test]
    fn browser_navigation_state() {
        let mut b = BrowserState::root();
        let clean = b.prepare_navigation("/etc/config", true);
        assert_eq!(clean, "/etc/config");
        assert!(b.loading);
        b.apply_listing(&clean, Err("denied".into()));
        assert!(b.error.is_some());
        assert!(!b.loading);
        assert_eq!(b.path, "/");
        assert_eq!(b.back_stack.len(), 1);
        b.apply_listing(&clean, Ok(vec![]));
        assert_eq!(b.path, "/etc/config");
        assert_eq!(b.go_back(), "/");
        b.path = "/etc/config".into();
        assert_eq!(b.go_back(), "/etc");
    }

    #[test]
    fn selection_mode_tracks_paths() {
        let mut b = BrowserState::root();
        b.toggle_selection("/a");
        b.toggle_selection("/b");
        assert!(b.selection_mode);
        assert_eq!(b.selected_paths.len(), 2);
        b.toggle_selection("/a");
        assert_eq!(b.selected_paths, vec!["/b".to_string()]);
        b.toggle_selection("/b");
        assert!(!b.selection_mode);
    }
}
