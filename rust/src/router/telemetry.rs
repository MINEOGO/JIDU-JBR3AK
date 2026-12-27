use crate::models::{fmt_bytes, TelemetrySample};

pub const TELEMETRY_COMMAND: &str = "echo '@@C@@'; head -n 1 /proc/stat; echo '@@M@@'; grep -E '^(MemTotal|MemAvailable|MemFree|Buffers|Cached):' /proc/meminfo; echo '@@N@@'; cat /proc/net/dev; echo '@@U@@'; uptime; echo '@@L@@'; cat /proc/loadavg; echo '@@D@@'; df -h";

#[derive(Debug, Clone, Default, PartialEq)]
pub struct TelemetryUpdate {
    pub cpu_text: Option<String>,
    pub cpu_raw: Option<f32>,
    pub ram_text: Option<String>,
    pub ram_pct: Option<i32>,
    pub ram_used_label: Option<String>,
    pub ram_total_label: Option<String>,
    pub dl_text: Option<String>,
    pub dl_raw_kb: Option<f32>,
    pub ul_text: Option<String>,
    pub ul_raw_kb: Option<f32>,
    pub uptime_text: Option<String>,
    pub load_text: Option<String>,
    pub disk_text: Option<String>,
    pub disk_avail_text: Option<String>,
    pub disk_pct: Option<i32>,
    pub disk_details: Option<String>,
    pub stamp: String,
    pub new_cpu_sample: bool,
    pub new_ram_sample: bool,
    pub new_dl_sample: bool,
    pub new_ul_sample: bool,
}

impl TelemetryUpdate {
    pub fn cpu_sample(&self) -> Option<TelemetrySample> {
        self.new_cpu_sample.then(|| TelemetrySample {
            value: self.cpu_raw.unwrap_or(0.0) / 100.0,
            time_label: self.stamp.clone(),
        })
    }
    pub fn ram_sample(&self) -> Option<TelemetrySample> {
        self.new_ram_sample.then(|| TelemetrySample {
            value: self.ram_pct.unwrap_or(0) as f32 / 100.0,
            time_label: self.stamp.clone(),
        })
    }
    pub fn dl_sample(&self) -> Option<TelemetrySample> {
        self.new_dl_sample.then(|| TelemetrySample {
            value: (self.dl_raw_kb.unwrap_or(0.0) / 4096.0).clamp(0.03, 1.0),
            time_label: self.stamp.clone(),
        })
    }
    pub fn ul_sample(&self) -> Option<TelemetrySample> {
        self.new_ul_sample.then(|| TelemetrySample {
            value: (self.ul_raw_kb.unwrap_or(0.0) / 2048.0).clamp(0.03, 1.0),
            time_label: self.stamp.clone(),
        })
    }
}

#[derive(Debug, Clone, Default)]
pub struct TelemetryAccum {
    prev_cpu_total: u64,
    prev_cpu_idle: u64,
    prev_rx: u64,
    prev_tx: u64,
    prev_net_ms: u64,
}

pub fn sections(output: &str) -> Vec<(String, String)> {
    let parts: Vec<&str> = output.split("@@").collect();
    let mut out = Vec::new();
    let mut i = 1;
    while i + 1 < parts.len() {
        out.push((parts[i].trim().to_string(), parts[i + 1].trim().to_string()));
        i += 2;
    }
    out
}

fn parse_cpu(v: &str, stamp: &str, u: &mut TelemetryUpdate, acc: &mut TelemetryAccum) {
    let p: Vec<&str> = v.split_whitespace().collect();
    if p.len() < 5 {
        return;
    }
    let user: u64 = p[1].parse().unwrap_or(0);
    let nice: u64 = p[2].parse().unwrap_or(0);
    let sys: u64 = p[3].parse().unwrap_or(0);
    let idle: u64 = p[4].parse().unwrap_or(0);
    let total = user + nice + sys + idle;
    if acc.prev_cpu_total > 0 && total > acc.prev_cpu_total {
        let d_total = (total - acc.prev_cpu_total) as f32;
        let d_idle = idle.saturating_sub(acc.prev_cpu_idle) as f32;
        let pct = (((total - acc.prev_cpu_total) as f32 - d_idle) * 100.0 / d_total).clamp(0.0, 100.0);
        u.cpu_raw = Some(pct);
        u.cpu_text = Some(format!("{pct:.1}%"));
        u.stamp = stamp.to_string();
        u.new_cpu_sample = true;
    }
    acc.prev_cpu_total = total;
    acc.prev_cpu_idle = idle;
}

fn parse_mem(v: &str, stamp: &str, u: &mut TelemetryUpdate) {
    let mut total = 0u64;
    let mut avail = 0u64;
    let mut free = 0u64;
    let mut buffers = 0u64;
    let mut cached = 0u64;
    for ln in v.lines() {
        let kb: u64 = ln
            .split_whitespace()
            .nth(1)
            .and_then(|s| s.parse().ok())
            .unwrap_or(0);
        let t = ln.trim_start();
        if t.starts_with("MemTotal:") {
            total = kb;
        } else if t.starts_with("MemAvailable:") {
            avail = kb;
        } else if t.starts_with("MemFree:") {
            free = kb;
        } else if t.starts_with("Buffers:") {
            buffers = kb;
        } else if t.starts_with("Cached:") {
            cached = kb;
        }
    }
    if total > 0 {
        let used_kb = total.saturating_sub(if avail > 0 { avail } else { free + buffers + cached });
        let used_b = used_kb * 1024;
        let total_b = total * 1024;
        let pct = ((used_b * 100) / total_b).min(100) as i32;
        u.ram_pct = Some(pct);
        u.ram_used_label = Some(fmt_bytes(used_b));
        u.ram_total_label = Some(fmt_bytes(total_b));
        u.ram_text = Some(format!("{} ({}%)", fmt_bytes(used_b), pct));
        u.stamp = stamp.to_string();
        u.new_ram_sample = true;
    }
}

fn parse_net(v: &str, now_ms: u64, stamp: &str, u: &mut TelemetryUpdate, acc: &mut TelemetryAccum) {
    let mut rx = 0u64;
    let mut tx = 0u64;
    for ln in v.lines() {
        if ln.contains(':') && !ln.trim().starts_with("lo:") {
            if let Some((_, rest)) = ln.split_once(':') {
                let cols: Vec<&str> = rest.split_whitespace().collect();
                if cols.len() >= 9 {
                    rx += cols[0].parse::<u64>().unwrap_or(0);
                    tx += cols[8].parse::<u64>().unwrap_or(0);
                }
            }
        }
    }
    if acc.prev_net_ms > 0 && now_ms > acc.prev_net_ms {
        let dt = ((now_ms - acc.prev_net_ms) as f32 / 1000.0).max(0.2);
        let rx_speed = rx.saturating_sub(acc.prev_rx) as f32 / 1024.0 / dt;
        let tx_speed = tx.saturating_sub(acc.prev_tx) as f32 / 1024.0 / dt;
        u.dl_raw_kb = Some(rx_speed);
        u.ul_raw_kb = Some(tx_speed);
        u.dl_text = Some(format!("{}/s", fmt_bytes((rx_speed * 1024.0) as u64)));
        u.ul_text = Some(format!("{}/s", fmt_bytes((tx_speed * 1024.0) as u64)));
        u.stamp = stamp.to_string();
        u.new_dl_sample = true;
        u.new_ul_sample = true;
    }
    acc.prev_rx = rx;
    acc.prev_tx = tx;
    acc.prev_net_ms = now_ms;
}

fn parse_uptime(v: &str, u: &mut TelemetryUpdate) {
    let up = match v.find("up ") {
        Some(i) => &v[i + 3..],
        None => v,
    };
    let end = up
        .find(",  load")
        .or_else(|| up.find(", load"))
        .or_else(|| up.find(", user"))
        .unwrap_or(up.len());
    let up = up[..end].trim().trim_end_matches(',').trim();
    u.uptime_text = Some(up.to_string());
}

fn parse_load(v: &str, u: &mut TelemetryUpdate) {
    let first = v.split_whitespace().next().unwrap_or(v);
    u.load_text = Some(first.to_string());
}

fn parse_disk(v: &str, u: &mut TelemetryUpdate) {
    let lines: Vec<&str> = v.lines().collect();
    u.disk_details = Some(lines.iter().take(6).copied().collect::<Vec<_>>().join("\n"));
    let root_line = lines
        .iter()
        .find(|l| l.trim().ends_with(" /"))
        .copied()
        .or_else(|| lines.get(1).copied());
    if let Some(line) = root_line {
        let p: Vec<&str> = line.split_whitespace().collect();
        if p.len() >= 5 {
            u.disk_text = Some(format!("{} / {}", p[2], p[1]));
            u.disk_avail_text = Some(format!("{} free", p[3]));
            u.disk_pct = Some(p[4].trim_end_matches('%').parse().unwrap_or(0));
        }
    }
}

pub fn parse_telemetry(
    output: &str,
    now_ms: u64,
    stamp: &str,
    acc: &mut TelemetryAccum,
) -> TelemetryUpdate {
    let mut u = TelemetryUpdate {
        stamp: stamp.to_string(),
        ..Default::default()
    };
    for (key, value) in sections(output) {
        match key.as_str() {
            "C" => parse_cpu(&value, stamp, &mut u, acc),
            "M" => parse_mem(&value, stamp, &mut u),
            "N" => parse_net(&value, now_ms, stamp, &mut u, acc),
            "U" => parse_uptime(&value, &mut u),
            "L" => parse_load(&value, &mut u),
            "D" => parse_disk(&value, &mut u),
            _ => {}
        }
    }
    u
}

#[cfg(test)]
mod tests {
    use super::*;

    const SAMPLE: &str = "@@C@@\ncpu  100 0 50 850 0 0 0 0 0 0\n@@M@@\nMemTotal:       1024000 kB\nMemAvailable:    512000 kB\nMemFree:         100000 kB\nBuffers:          10000 kB\nCached:          200000 kB\n@@N@@\nInter-|   Receive\n face |bytes packets errs drop fifo frame compressed multicast|bytes packets errs drop fifo colls carrier compressed\n    lo: 999 0 0 0 0 0 0 0 999 0 0 0 0 0 0 0\n  eth0: 102400 10 0 0 0 0 0 0 51200 5 0 0 0 0 0 0\n@@U@@\n 12:00:00 up 3 days, 2:11, load average: 0.12, 0.10, 0.05\n@@L@@\n0.12 0.10 0.05 1/100 1234\n@@D@@\nFilesystem      Size  Used Avail Use% Mounted on\n/dev/root        60M   20M   40M  33% /\ntmpfs           256M     0  256M   0% /tmp\n";

    #[test]
    fn parses_all_sections() {
        let mut acc = TelemetryAccum::default();
        let u = parse_telemetry(SAMPLE, 1_000_000, "12:00:00", &mut acc);

        assert!(u.cpu_raw.is_none());
        assert_eq!(u.ram_pct, Some(50));
        assert_eq!(u.ram_used_label.as_deref(), Some("500.0 MB"));
        assert_eq!(u.ram_total_label.as_deref(), Some("1000.0 MB"));
        assert!(u.dl_raw_kb.is_none());
        assert_eq!(u.uptime_text.as_deref(), Some("3 days, 2:11"));
        assert_eq!(u.load_text.as_deref(), Some("0.12"));
        assert_eq!(u.disk_text.as_deref(), Some("20M / 60M"));
        assert_eq!(u.disk_avail_text.as_deref(), Some("40M free"));
        assert_eq!(u.disk_pct, Some(33));
        assert!(u.disk_details.as_ref().unwrap().contains("/dev/root"));
    }

    #[test]
    fn second_sample_produces_cpu_and_network_deltas() {
        let mut acc = TelemetryAccum::default();
        parse_telemetry(SAMPLE, 1_000_000, "12:00:00", &mut acc);
        let second = SAMPLE
            .replace("cpu  100 0 50 850", "cpu  150 0 60 890")
            .replace("102400 10", "307200 10")
            .replace("51200 5", "153600 5");
        let u = parse_telemetry(&second, 1_001_000, "12:00:01", &mut acc);

        let cpu = u.cpu_raw.unwrap();
        assert!((cpu - 60.0).abs() < 0.01, "cpu={cpu}");
        assert_eq!(u.cpu_text.as_deref(), Some("60.0%"));

        assert!((u.dl_raw_kb.unwrap() - 200.0).abs() < 0.01);
        assert_eq!(u.dl_text.as_deref(), Some("200.0 KB/s"));
        assert!((u.ul_raw_kb.unwrap() - 100.0).abs() < 0.01);
        assert_eq!(u.ul_text.as_deref(), Some("100.0 KB/s"));
        assert!(u.new_cpu_sample && u.new_ram_sample && u.new_dl_sample && u.new_ul_sample);
        assert!((u.dl_sample().unwrap().value - 200.0 / 4096.0).abs() < 0.001);
    }

    #[test]
    fn sections_align_with_keys() {
        let s = sections("@@A@@x@@B@@y");
        assert_eq!(s, vec![("A".into(), "x".into()), ("B".into(), "y".into())]);
    }
}
