use crate::models::FileEntry;
use regex::Regex;
use std::sync::OnceLock;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FileIcon {
    Folder,
    Code,
    Settings,
    Description,
    File,
}

pub fn file_icon_for(entry: &FileEntry) -> FileIcon {
    if entry.is_dir {
        return FileIcon::Folder;
    }
    let n = entry.name.to_ascii_lowercase();
    if n.ends_with(".sh") || n.ends_with(".lua") || n.ends_with(".py") || n.ends_with(".json") {
        FileIcon::Code
    } else if n.ends_with(".conf") || n.ends_with(".cfg") || n.ends_with(".ini") {
        FileIcon::Settings
    } else if n.ends_with(".log") || n.ends_with(".txt") || n.ends_with(".md") {
        FileIcon::Description
    } else {
        FileIcon::File
    }
}

pub fn shell_quote(s: &str) -> String {
    s.replace('\'', "'\\''")
}

fn ls_regex() -> &'static Regex {
    static RE: OnceLock<Regex> = OnceLock::new();
    RE.get_or_init(|| {
        Regex::new(r"^([dl\-][rwxstST\-]{9}\S*)\s+\d+\s+(\S+)\s+(\S+)\s+(\d+)\s+(\S+\s+\d+\s+\S+)\s+(.+)$")
            .expect("static ls regex")
    })
}

pub fn parse_ls(output: &str, clean_path: &str) -> Result<Vec<FileEntry>, String> {
    let lines: Vec<&str> = output.lines().collect();
    let failed = lines.iter().any(|l| {
        l.contains("Permission denied") || l.contains("No such file") || l.contains("Not a directory")
    }) && lines.len() <= 2;
    if failed {
        return Err(output.trim().to_string());
    }
    let re = ls_regex();
    let mut parsed = Vec::new();
    for ln in lines {
        let tr = ln.trim_end();
        if tr.is_empty() || tr.starts_with("total ") {
            continue;
        }
        let Some(caps) = re.captures(tr) else {
            continue;
        };
        let perms = caps[1].to_string();
        let owner = format!("{}:{}", &caps[2], &caps[3]);
        let size = caps[4].parse::<u64>().unwrap_or(0);
        let modified = caps[5].trim().to_string();
        let mut raw_name = caps[6].trim().to_string();
        let is_dir = perms.starts_with('d') || raw_name.ends_with('/');
        if let Some(idx) = raw_name.find(" -> ") {
            raw_name.truncate(idx);
        }
        raw_name = raw_name.trim_end_matches('/').to_string();
        if raw_name.is_empty() || raw_name == "." || raw_name == ".." {
            continue;
        }
        let full = if clean_path == "/" {
            format!("/{raw_name}")
        } else {
            format!("{clean_path}/{raw_name}")
        };
        parsed.push(FileEntry {
            name: raw_name,
            path: full,
            is_dir,
            size_bytes: size,
            perms,
            owner,
            modified,
        });
    }
    Ok(parsed)
}

pub fn visible_entries(entries: &[FileEntry], search: &str, sort_idx: usize) -> Vec<FileEntry> {
    let q = search.trim().to_ascii_lowercase();
    let mut base: Vec<FileEntry> = entries
        .iter()
        .filter(|e| q.is_empty() || e.name.to_ascii_lowercase().contains(&q))
        .cloned()
        .collect();
    match sort_idx {
        0 => base.sort_by(|a, b| {
            b.is_dir
                .cmp(&a.is_dir)
                .then_with(|| a.name.to_ascii_lowercase().cmp(&b.name.to_ascii_lowercase()))
        }),
        1 => base.sort_by(|a, b| {
            b.is_dir
                .cmp(&a.is_dir)
                .then_with(|| b.size_bytes.cmp(&a.size_bytes))
        }),
        _ => base.sort_by(|a, b| a.name.to_ascii_lowercase().cmp(&b.name.to_ascii_lowercase())),
    }
    base
}

pub fn parent_path(path: &str) -> String {
    match path.rfind('/') {
        Some(0) | None => "/".to_string(),
        Some(i) => path[..i].to_string(),
    }
}

pub fn breadcrumbs(path: &str) -> Vec<(String, String)> {
    let mut out = Vec::new();
    let mut acc = String::new();
    for seg in path.trim_start_matches('/').split('/').filter(|s| !s.is_empty()) {
        acc.push('/');
        acc.push_str(seg);
        out.push((seg.to_string(), acc.clone()));
    }
    out
}

pub fn list_command(path: &str) -> String {
    let clean = if path.trim().is_empty() { "/" } else { path };
    format!("ls -lAp '{}' 2>&1", shell_quote(clean))
}

pub fn read_file_command(path: &str) -> String {
    format!("head -c 32768 '{}' 2>&1", shell_quote(path))
}

pub fn save_file_command(path: &str, base64_body: &str) -> String {
    format!("echo '{base64_body}' | base64 -d > '{}' 2>&1", shell_quote(path))
}

pub fn clean_path(path: &str) -> String {
    if path.trim().is_empty() {
        "/".to_string()
    } else {
        path.to_string()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const LS: &str = "total 12\ndrwxr-xr-x    2 root     root          4096 Jan  1 00:00 .\ndrwxr-xr-x    1 root     root          4096 Jan  1 00:00 ..\n-rw-r--r--    1 root     root          1024 Jan  1 00:00 wireless\ndrwxr-xr-x    2 root     root          4096 Jan  1 00:00 firewall\nlrwxrwxrwx    1 root     root            12 Jan  1 00:00 rc.local -> /etc/init.d\n-rw-r--r--    1 root     root            42 Jan  1 00:00 my file.conf\n";

    #[test]
    fn parses_ls_entries_and_skips_dots() {
        let entries = parse_ls(LS, "/etc/config").unwrap();
        assert_eq!(entries.len(), 4);
        assert_eq!(entries[0].name, "wireless");
        assert_eq!(entries[0].path, "/etc/config/wireless");
        assert!(!entries[0].is_dir);
        assert_eq!(entries[0].size_bytes, 1024);
        assert_eq!(entries[0].owner, "root:root");
        assert!(entries[1].is_dir);
        let link = entries.iter().find(|e| e.name == "rc.local").unwrap();
        assert_eq!(link.path, "/etc/config/rc.local");
        let spaced = entries.iter().find(|e| e.name == "my file.conf").unwrap();
        assert_eq!(spaced.size_bytes, 42);
    }

    #[test]
    fn root_path_join_and_errors() {
        let root = parse_ls("-rw-r--r-- 1 root root 5 Jan 1 00:00 a.txt\n", "/").unwrap();
        assert_eq!(root[0].path, "/a.txt");
        let err = parse_ls("ls: /nope: No such file or directory\n", "/nope").unwrap_err();
        assert!(err.contains("No such file"));
    }

    #[test]
    fn sorting_keeps_folders_first() {
        let entries = parse_ls(LS, "/etc/config").unwrap();
        let by_name = visible_entries(&entries, "", 0);
        assert!(by_name[0].is_dir && !by_name[1].is_dir);
        let by_size = visible_entries(&entries, "", 1);
        assert_eq!(by_size[0].name, "firewall");
        let filtered = visible_entries(&entries, "conf", 0);
        assert_eq!(filtered.len(), 1);
        assert_eq!(filtered[0].name, "my file.conf");
    }

    #[test]
    fn paths_and_commands() {
        assert_eq!(parent_path("/etc/config"), "/etc");
        assert_eq!(parent_path("/etc"), "/");
        assert_eq!(parent_path("/"), "/");
        let crumbs = breadcrumbs("/etc/config");
        assert_eq!(crumbs, vec![("etc".into(), "/etc".into()), ("config".into(), "/etc/config".into())]);
        assert_eq!(shell_quote("it's"), "it'\\''s");
        assert_eq!(list_command("/etc/config"), "ls -lAp '/etc/config' 2>&1");
        assert!(read_file_command("/etc/config/it's").ends_with("2>&1"));
        assert!(save_file_command("/tmp/a", "aGk=").contains("echo 'aGk=' | base64 -d > '/tmp/a' 2>&1"));
    }

    #[test]
    fn file_icons() {
        let mk = |name: &str, is_dir: bool| FileEntry {
            name: name.into(), path: format!("/{name}"), is_dir, size_bytes: 0,
            perms: "".into(), owner: "".into(), modified: "".into(),
        };
        assert_eq!(file_icon_for(&mk("etc", true)), FileIcon::Folder);
        assert_eq!(file_icon_for(&mk("x.sh", false)), FileIcon::Code);
        assert_eq!(file_icon_for(&mk("x.conf", false)), FileIcon::Settings);
        assert_eq!(file_icon_for(&mk("x.log", false)), FileIcon::Description);
        assert_eq!(file_icon_for(&mk("x.bin", false)), FileIcon::File);
    }
}
