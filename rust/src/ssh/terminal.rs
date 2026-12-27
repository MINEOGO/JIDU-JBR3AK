
pub const OUTPUT_CAP: usize = 24_000;
pub const HISTORY_CAP: usize = 20;
pub const SUGGESTION_CAP: usize = 5;

pub const KNOWN_COMMANDS: &[&str] = &[
    "uname -a",
    "uptime",
    "free -m",
    "df -h",
    "ps",
    "ls -la /etc/config",
    "logread | tail -n 40",
    "dmesg | tail -n 40",
    "uci show wireless",
    "uci show network",
    "iptables -S FORWARD",
    "iptables -t nat -S PREROUTING",
    "cat /tmp/dhcp.leases",
    "cat /proc/net/dev",
    "/etc/init.d/idu-ssh status",
    "/etc/init.d/dnsmasq restart",
];

pub const QUICK_CHIPS: &[&str] = &[
    "uname -a",
    "uptime",
    "free -m",
    "df -h",
    "ps",
    "ls /etc",
    "logread | tail -n 30",
];

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LineKind {
    Prompt,
    Error,
    Warn,
    Ok,
    Normal,
}

pub fn classify_line(line: &str) -> LineKind {
    let trim = line.trim_start();
    if trim.starts_with("$ ") {
        LineKind::Prompt
    } else if trim.starts_with("[err]")
        || line.to_ascii_lowercase().contains("error")
        || line.to_ascii_lowercase().contains("failed")
    {
        LineKind::Error
    } else if line.to_ascii_lowercase().contains("warn") {
        LineKind::Warn
    } else if trim == "(ok)" || trim == "ok" {
        LineKind::Ok
    } else {
        LineKind::Normal
    }
}

pub fn append_output(current: &str, addition: &str) -> String {
    let mut next = String::with_capacity(current.len() + addition.len());
    next.push_str(current);
    next.push_str(addition);
    cap_output(next)
}

pub fn cap_output(mut s: String) -> String {
    if s.len() <= OUTPUT_CAP {
        return s;
    }
    let mut cut = s.len() - OUTPUT_CAP;
    while cut < s.len() && !s.is_char_boundary(cut) {
        cut += 1;
    }
    s = s[cut..].to_string();
    s
}

pub fn transcript_with_command(current: &str, command: &str) -> String {
    append_output(current, &format!("\n$ {command}\n"))
}

#[derive(Debug, Clone, Default)]
pub struct TerminalState {
    pub output: String,
    pub input: String,
    pub running: bool,
    pub cancel_flag: bool,
    pub last_duration_ms: u64,
    pub expanded: bool,
    pub font_size_sp: i32,
    pub theme_idx: usize,
    pub search_query: String,
    pub history: Vec<String>,
    pub show_history: bool,
    pub show_style: bool,
    pub show_search: bool,
}

impl TerminalState {
    pub fn fresh() -> Self {
        Self {
            output: "SSH session ready.\n".to_string(),
            font_size_sp: 12,
            ..Default::default()
        }
    }

    pub fn visible_history(&self) -> impl Iterator<Item = &String> {
        self.history.iter()
    }

    pub fn record_history(&mut self, command: &str) {
        if self.history.first().map(|s| s.as_str()) != Some(command) {
            self.history.insert(0, command.to_string());
            self.history.truncate(HISTORY_CAP);
        }
    }

    pub fn suggestions(&self) -> Vec<&'static str> {
        let q = self.input.trim().to_ascii_lowercase();
        if q.is_empty() {
            return Vec::new();
        }
        KNOWN_COMMANDS
            .iter()
            .filter(|c| {
                let lc = c.to_ascii_lowercase();
                lc.starts_with(&q) || lc.contains(&q)
            })
            .take(SUGGESTION_CAP)
            .copied()
            .collect()
    }

    pub fn reset(&mut self) {
        self.output = "SSH session ready.\n".to_string();
    }

    pub fn begin_command(&mut self, raw: &str) -> Option<String> {
        let c = raw.trim().to_string();
        if c.is_empty() || self.running {
            return None;
        }
        self.input.clear();
        self.record_history(&c);
        self.cancel_flag = false;
        self.running = true;
        self.output = transcript_with_command(&self.output, &c);
        Some(c)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn line_classification_precedence() {
        assert_eq!(classify_line("$ ls"), LineKind::Prompt);
        assert_eq!(classify_line("[err] nope"), LineKind::Error);
        assert_eq!(classify_line("Warning: low memory"), LineKind::Warn);
        assert_eq!(classify_line("ok"), LineKind::Ok);
        assert_eq!(classify_line("(ok)"), LineKind::Ok);
        assert_eq!(classify_line("hello"), LineKind::Normal);

        assert_eq!(classify_line("warning: operation failed"), LineKind::Error);

        assert_eq!(classify_line("$ cat missing-error.log"), LineKind::Prompt);
    }

    #[test]
    fn output_is_capped_on_char_boundary() {
        let big = "é".repeat(30_000);
        let capped = cap_output(big);
        assert!(capped.len() <= OUTPUT_CAP + 2);
        assert!(capped.len() <= OUTPUT_CAP || !capped.is_char_boundary(0) == false);
        let _ = capped.chars().count();
    }

    #[test]
    fn history_dedupes_recent_and_caps() {
        let mut t = TerminalState::fresh();
        for i in 0..30 {
            t.record_history(&format!("cmd{i}"));
        }
        assert_eq!(t.history.len(), HISTORY_CAP);
        assert_eq!(t.history[0], "cmd29");
        t.record_history("cmd29");
        assert_eq!(t.history.len(), HISTORY_CAP);
    }

    #[test]
    fn suggestions_filter_and_limit() {
        let mut t = TerminalState::fresh();
        t.input = "ip".into();
        let s = t.suggestions();
        assert!(!s.is_empty());
        assert!(s.len() <= SUGGESTION_CAP);
        assert!(s.iter().all(|c| c.to_ascii_lowercase().contains("ip")));
    }

    #[test]
    fn begin_command_appends_prompt_and_history() {
        let mut t = TerminalState::fresh();
        let cmd = t.begin_command("  uptime  ").unwrap();
        assert_eq!(cmd, "uptime");
        assert!(t.running);
        assert!(t.output.ends_with("$ uptime\n"));
        assert!(t.begin_command("df -h").is_none());
    }
}
