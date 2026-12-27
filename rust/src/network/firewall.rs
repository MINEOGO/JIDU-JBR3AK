pub const LOAD_FW_COMMAND: &str = "echo '@@F@@'; iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true; echo '@@R@@'; iptables -t nat -S PREROUTING 2>/dev/null | grep DNAT || true";

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct FirewallView {
    pub filter_rules: Vec<String>,
    pub nat_rules: Vec<String>,
}

pub fn parse_firewall(output: &str) -> FirewallView {
    let mut parts = output.splitn(2, "@@R@@");
    let first = parts.next().unwrap_or("").replace("@@F@@", "");
    let filter_rules = first
        .lines()
        .map(|l| l.trim().to_string())
        .filter(|l| !l.is_empty())
        .collect();
    let nat_rules = parts
        .next()
        .unwrap_or("")
        .lines()
        .map(|l| l.trim().to_string())
        .filter(|l| !l.is_empty())
        .collect();
    FirewallView {
        filter_rules,
        nat_rules,
    }
}

pub fn filter_rules<'a>(rules: &'a [String], query: &str) -> Vec<&'a String> {
    let q = query.trim().to_ascii_lowercase();
    rules
        .iter()
        .filter(|r| q.is_empty() || r.to_ascii_lowercase().contains(&q))
        .collect()
}

pub fn delete_rule_command(is_nat: bool, rule: &str) -> Option<String> {
    let rest = rule.strip_prefix("-A ")?;
    if rest.contains('\n') || rest.contains('\r') {
        return None;
    }
    Some(if is_nat {
        format!("iptables -t nat -D {rest}")
    } else {
        format!("iptables -D {rest}")
    })
}

pub fn sanitize_ipv4_input(raw: &str) -> String {
    raw.chars().filter(|c| c.is_ascii_digit() || *c == '.' || *c == '/').collect()
}

pub fn block_ip_command(ip_raw: &str, port_raw: &str) -> Option<String> {
    let ip = sanitize_ipv4_input(ip_raw);
    if ip.is_empty() {
        return None;
    }
    let port: String = port_raw.chars().filter(|c| c.is_ascii_digit()).collect();
    if port.is_empty() {
        Some(format!("iptables -I FORWARD 1 -d {ip} -j DROP 2>&1"))
    } else {
        Some(format!(
            "iptables -I FORWARD 1 -d {ip} -p tcp --dport {port} -j DROP 2>&1"
        ))
    }
}

pub fn port_forward_command(ext_port: &str, internal_ip: &str, internal_port: &str) -> Option<String> {
    if ext_port.trim().is_empty() || internal_ip.trim().is_empty() || internal_port.trim().is_empty() {
        return None;
    }
    Some(format!(
        "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='{ext_port}' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='{internal_ip}' && uci set firewall.@redirect[-1].dest_port='{internal_port}' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1"
    ))
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct RedirectTarget {
    pub host: String,
    pub port: String,
}

pub fn parse_redirect_target(raw: &str, source_port: &str) -> RedirectTarget {
    let raw = raw.trim();
    if let Some(rest) = raw.strip_prefix("http://").or_else(|| raw.strip_prefix("https://")) {
        let is_https = raw.starts_with("https://");
        let after_scheme = rest;
        let (authority, _) = after_scheme.split_once('/').unwrap_or((after_scheme, ""));
        if let Some((h, p)) = authority.rsplit_once(':') {
            if p.chars().all(|c| c.is_ascii_digit()) && !p.is_empty() {

                if !h.contains(':') {
                    return RedirectTarget {
                        host: h.to_string(),
                        port: p.to_string(),
                    };
                }
            }
        }
        return RedirectTarget {
            host: authority.to_string(),
            port: if is_https { "443".to_string() } else { "80".to_string() },
        };
    }
    if let Some((h, p)) = raw.rsplit_once(':') {
        if !h.contains(':') && !p.is_empty() && p.chars().all(|c| c.is_ascii_digit()) {
            return RedirectTarget {
                host: h.to_string(),
                port: p.to_string(),
            };
        }
    }
    RedirectTarget {
        host: raw.to_string(),
        port: source_port.to_string(),
    }
}

pub fn safe_selector(raw: &str) -> String {
    raw.chars().filter(|c| c.is_ascii_digit() || *c == '.').collect()
}

pub fn redirect_command(src_raw: &str, src_port: &str, dest_ip: &str, dest_port: &str) -> String {
    let src = src_raw.trim();
    let selector = if src.eq_ignore_ascii_case("ALL") {
        "-i br-lan".to_string()
    } else {
        format!("-s {}", safe_selector(src))
    };
    format!(
        "iptables -t nat -I PREROUTING 1 {selector} -p tcp --dport {src_port} -j DNAT --to-destination {dest_ip}:{dest_port} 2>&1; iptables -t nat -C POSTROUTING -d {dest_ip} -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -d {dest_ip} -j MASQUERADE 2>&1"
    )
}

pub fn nslookup_command(host: &str) -> String {
    let safe: String = host.chars().filter(|c| c.is_ascii_alphanumeric() || *c == '.' || *c == '-').collect();
    format!("nslookup '{safe}' 2>/dev/null | grep -oE '([0-9]{{1,3}}\\.){{3}}[0-9]{{1,3}}' | tail -n 1")
}

pub fn is_ipv4(s: &str) -> bool {
    let parts: Vec<&str> = s.split('.').collect();
    parts.len() == 4
        && parts
            .iter()
            .all(|p| !p.is_empty() && p.len() <= 3 && p.parse::<u16>().map(|n| n <= 255).unwrap_or(false))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_filter_and_nat_sections() {
        let out = "@@F@@\n-A FORWARD -d 192.168.31.50/32 -j DROP\n-A FORWARD -j REJECT\n@@R@@\n-A PREROUTING -i br-lan -p tcp --dport 80 -j DNAT --to-destination 1.2.3.4:8080\n";
        let fw = parse_firewall(out);
        assert_eq!(fw.filter_rules.len(), 2);
        assert_eq!(fw.nat_rules.len(), 1);
        assert!(fw.nat_rules[0].contains("DNAT"));
        assert_eq!(filter_rules(&fw.filter_rules, "REJECT").len(), 1);
    }

    #[test]
    fn delete_only_accepts_append_rules() {
        assert_eq!(
            delete_rule_command(false, "-A FORWARD -d 1.2.3.4 -j DROP").unwrap(),
            "iptables -D FORWARD -d 1.2.3.4 -j DROP"
        );
        assert_eq!(
            delete_rule_command(true, "-A PREROUTING -j DNAT").unwrap(),
            "iptables -t nat -D PREROUTING -j DNAT"
        );
        assert!(delete_rule_command(false, "-P FORWARD DROP").is_none());
        assert!(delete_rule_command(false, "-A FORWARD x\nrm -rf /").is_none());
    }

    #[test]
    fn block_ip_variants() {
        assert_eq!(
            block_ip_command("192.168.31.50", "").unwrap(),
            "iptables -I FORWARD 1 -d 192.168.31.50 -j DROP 2>&1"
        );
        assert_eq!(
            block_ip_command("192.168.31.50", "443").unwrap(),
            "iptables -I FORWARD 1 -d 192.168.31.50 -p tcp --dport 443 -j DROP 2>&1"
        );
        assert!(block_ip_command("", "80").is_none());
    }

    #[test]
    fn port_forward_requires_all_fields() {
        assert!(port_forward_command("8080", "192.168.1.2", "80").unwrap().contains("src_dport='8080'"));
        assert!(port_forward_command("", "192.168.1.2", "80").is_none());
    }

    #[test]
    fn redirect_target_parsing() {
        assert_eq!(
            parse_redirect_target("https://example.com", "80"),
            RedirectTarget { host: "example.com".into(), port: "443".into() }
        );
        assert_eq!(
            parse_redirect_target("http://example.com:8080/x", "80"),
            RedirectTarget { host: "example.com".into(), port: "8080".into() }
        );
        assert_eq!(
            parse_redirect_target("10.0.0.5:9000", "80"),
            RedirectTarget { host: "10.0.0.5".into(), port: "9000".into() }
        );
        assert_eq!(
            parse_redirect_target("example.com", "53"),
            RedirectTarget { host: "example.com".into(), port: "53".into() }
        );
    }

    #[test]
    fn redirect_commands_for_all_and_device() {
        let all = redirect_command("ALL", "80", "1.2.3.4", "8080");
        assert!(all.starts_with("iptables -t nat -I PREROUTING 1 -i br-lan -p tcp --dport 80 -j DNAT --to-destination 1.2.3.4:8080 2>&1; "));
        assert!(all.ends_with("iptables -t nat -A POSTROUTING -d 1.2.3.4 -j MASQUERADE 2>&1"));
        let dev = redirect_command("192.168.31.50;drop", "53", "9.9.9.9", "53");
        assert!(dev.contains("-s 192.168.31.50 -p tcp"));
    }

    #[test]
    fn ipv4_detection() {
        assert!(is_ipv4("192.168.31.1"));
        assert!(!is_ipv4("999.1.1.1"));
        assert!(!is_ipv4("example.com"));
    }
}
