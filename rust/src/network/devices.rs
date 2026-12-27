use crate::models::{fmt_bytes, DeviceInfo};

pub const DEVICES_COMMAND: &str = "echo '@@L@@'; cat /tmp/dhcp.leases 2>/dev/null; echo '@@B@@'; iptables -S FORWARD 2>/dev/null | grep -i DROP || true";

pub fn parse_devices(output: &str) -> Vec<DeviceInfo> {
    let mut parts = output.splitn(2, "@@B@@");
    let first = parts.next().unwrap_or("");
    let leases = first.replace("@@L@@", "");
    let leases = leases.trim();
    let blocked = parts.next().unwrap_or("").to_ascii_lowercase();
    let mut list = Vec::new();
    for line in leases.lines() {
        let f: Vec<&str> = line.split_whitespace().collect();
        if f.len() < 4 {
            continue;
        }
        let expiry_epoch = f[0].parse::<i64>().unwrap_or(0);
        let mac = f[1].to_ascii_lowercase();
        let name = if f[3] == "*" { "Unknown".to_string() } else { f[3].to_string() };
        list.push(DeviceInfo {
            name,
            ip: f[2].to_string(),
            blocked: blocked.contains(&mac),
            mac,
            expiry_epoch,
        });
    }
    list
}

pub fn filter_devices(
    devices: &[DeviceInfo],
    query: &str,
    sort_idx: usize,
    blocked_only: bool,
) -> Vec<DeviceInfo> {
    let q = query.trim().to_ascii_lowercase();
    let mut base: Vec<DeviceInfo> = devices
        .iter()
        .filter(|d| {
            let q_match = q.is_empty()
                || d.name.to_ascii_lowercase().contains(&q)
                || d.ip.to_ascii_lowercase().contains(&q)
                || d.mac.to_ascii_lowercase().contains(&q);
            let b_match = !blocked_only || d.blocked;
            q_match && b_match
        })
        .cloned()
        .collect();
    match sort_idx {
        0 => base.sort_by(|a, b| a.name.to_ascii_lowercase().cmp(&b.name.to_ascii_lowercase())),
        1 => base.sort_by(|a, b| a.ip.cmp(&b.ip)),
        _ => base.sort_by(|a, b| b.blocked.cmp(&a.blocked)),
    }
    base
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DeviceIcon {
    Phone,
    Computer,
    Tv,
    Router,
    Other,
}

pub fn device_icon_for(name: &str) -> DeviceIcon {
    let n = name.to_ascii_lowercase();
    if ["iphone", "android", "pixel", "galaxy", "redmi", "oneplus", "phone"]
        .iter()
        .any(|k| n.contains(k))
    {
        DeviceIcon::Phone
    } else if ["desktop", "laptop", "mac", "pc", "linux"].iter().any(|k| n.contains(k)) {
        DeviceIcon::Computer
    } else if ["tv", "roku", "chromecast", "fire"].iter().any(|k| n.contains(k)) {
        DeviceIcon::Tv
    } else if ["router", "ap", "mesh"].iter().any(|k| n.contains(k)) {
        DeviceIcon::Router
    } else {
        DeviceIcon::Other
    }
}

pub fn sanitize_mac(mac: &str) -> String {
    mac.chars().filter(|c| c.is_ascii_hexdigit() || *c == ':').collect()
}

pub fn block_mac_command(mac: &str, currently_blocked: bool) -> String {
    let mac = sanitize_mac(mac);
    if currently_blocked {
        format!("iptables -D FORWARD -m mac --mac-source {mac} -j DROP 2>&1 || true")
    } else {
        format!("iptables -I FORWARD 1 -m mac --mac-source {mac} -j DROP 2>&1")
    }
}

pub const SPEED_RATES: [(&str, &str); 5] = [
    ("Unlimited", "0"),
    ("1 Mbps", "125kb/s"),
    ("5 Mbps", "625kb/s"),
    ("10 Mbps", "1250kb/s"),
    ("25 Mbps", "3125kb/s"),
];

pub fn speed_limit_command(raw_ip: &str, rate: &str) -> String {
    let ip: String = raw_ip.chars().filter(|c| c.is_ascii_digit() || *c == '.').collect();
    let name = ip.replace('.', "_");
    let chain = format!(
        "iptables -D FORWARD -d {ip} -m hashlimit --hashlimit-name jidu_{name} --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; iptables -D FORWARD -d {ip} -j DROP 2>/dev/null || true; "
    );
    if rate == "0" {
        format!("{chain}echo cleared")
    } else {
        format!(
            "{chain}iptables -I FORWARD 1 -d {ip} -j DROP && iptables -I FORWARD 1 -d {ip} -m hashlimit --hashlimit-name jidu_{name} --hashlimit-above {rate} --hashlimit-mode dstip -j ACCEPT 2>&1"
        )
    }
}

pub fn device_subtitle(d: &DeviceInfo) -> String {
    format!("{} • {}", d.ip, d.mac)
}

pub fn expiry_label(epoch: i64) -> String {
    if epoch <= 0 {
        "Active DHCP lease".to_string()
    } else {
        format!("Lease expires {}", fmt_bytes(epoch as u64))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const SAMPLE: &str = "@@L@@\n1700000000 aa:bb:cc:dd:ee:01 192.168.31.100 iPhone *\n1700000100 aa:bb:cc:dd:ee:02 192.168.31.101 * *\n@@B@@\n-A FORWARD -m mac --mac-source aa:bb:cc:dd:ee:02 -j DROP\n";

    #[test]
    fn parses_leases_and_block_state() {
        let devs = parse_devices(SAMPLE);
        assert_eq!(devs.len(), 2);
        assert_eq!(devs[0].name, "iPhone");
        assert!(!devs[0].blocked);
        assert_eq!(devs[1].name, "Unknown");
        assert!(devs[1].blocked);
        assert_eq!(devs[0].expiry_epoch, 1700000000);
    }

    #[test]
    fn filters_and_sorts() {
        let devs = parse_devices(SAMPLE);
        let blocked = filter_devices(&devs, "", 0, true);
        assert_eq!(blocked.len(), 1);
        assert_eq!(blocked[0].ip, "192.168.31.101");
        let phone = filter_devices(&devs, "iphone", 0, false);
        assert_eq!(phone.len(), 1);
        let by_ip = filter_devices(&devs, "", 1, false);
        assert_eq!(by_ip[0].ip, "192.168.31.100");
        let by_status = filter_devices(&devs, "", 2, false);
        assert!(by_status[0].blocked);
    }

    #[test]
    fn block_commands_match_original() {
        assert_eq!(
            block_mac_command("AA:BB:CC:DD:EE:02; rm", false),
            "iptables -I FORWARD 1 -m mac --mac-source AA:BB:CC:DD:EE:02 -j DROP 2>&1"
        );
        assert!(block_mac_command("aa:bb:cc:dd:ee:01", true).starts_with("iptables -D FORWARD"));
    }

    #[test]
    fn speed_limit_commands() {
        let unlim = speed_limit_command("192.168.31.50", "0");
        assert!(unlim.ends_with("echo cleared"));
        assert!(unlim.contains("jidu_192_168_31_50"));
        let capped = speed_limit_command("192.168.31.50", "125kb/s");
        assert!(capped.contains("--hashlimit-above 125kb/s"));
        assert!(capped.contains("iptables -I FORWARD 1 -d 192.168.31.50 -j DROP &&"));
        assert!(capped.ends_with("2>&1"));
    }

    #[test]
    fn device_icons() {
        assert_eq!(device_icon_for("Pixel 9"), DeviceIcon::Phone);
        assert_eq!(device_icon_for("My Laptop"), DeviceIcon::Computer);
        assert_eq!(device_icon_for("Living Room TV"), DeviceIcon::Tv);
        assert_eq!(device_icon_for("Office Mesh"), DeviceIcon::Router);
        assert_eq!(device_icon_for("ESP32"), DeviceIcon::Other);
    }
}
