#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct DiagTool {
    pub label: &'static str,
    pub base: &'static str,
}

pub const DIAG_TOOLS: [DiagTool; 3] = [
    DiagTool { label: "Ping", base: "ping -c 4" },
    DiagTool { label: "Trace", base: "traceroute -m 12" },
    DiagTool { label: "DNS", base: "nslookup" },
];

pub fn sanitize_target(raw: &str) -> String {
    let cleaned: String = raw
        .chars()
        .filter(|c| c.is_ascii_alphanumeric() || matches!(c, '.' | ':' | '_' | '-'))
        .collect();
    if cleaned.is_empty() {
        "1.1.1.1".to_string()
    } else {
        cleaned
    }
}

pub fn diagnostic_command(base: &str, raw_target: &str) -> String {
    let host = sanitize_target(raw_target);
    format!("{base} '{host}' 2>&1")
}

pub fn diagnostic_ok(output: &str) -> bool {
    let l = output.to_ascii_lowercase();
    !(l.contains("bad address") || l.contains("100% packet loss") || l.contains("unreachable"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn commands_are_sanitised_and_quoted() {
        assert_eq!(diagnostic_command("ping -c 4", "1.1.1.1"), "ping -c 4 '1.1.1.1' 2>&1");
        assert_eq!(diagnostic_command("nslookup", "a; reboot"), "nslookup 'areboot' 2>&1");
        assert_eq!(diagnostic_command("nslookup", ""), "nslookup '1.1.1.1' 2>&1");
        assert_eq!(sanitize_target("2001:db8::1"), "2001:db8::1");
    }

    #[test]
    fn ok_detection_matches_original() {
        assert!(diagnostic_ok("4 packets transmitted, 4 received, 0% packet loss"));
        assert!(!diagnostic_ok("ping: bad address 'nope'"));
        assert!(!diagnostic_ok("4 packets transmitted, 0 received, 100% packet loss"));
        assert!(!diagnostic_ok("Network is unreachable"));
    }
}
