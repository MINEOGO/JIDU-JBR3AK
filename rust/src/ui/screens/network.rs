use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets::{self, BtnKind};
use super::{card_title, empty_state, error_banner, segmented, shimmer};
use super::PAD;
use crate::app::AppState;
use crate::models::NetSection;
use crate::network::devices::{device_icon_for, filter_devices, DeviceIcon};
use crate::network::diagnostics::DIAG_TOOLS;
use crate::network::firewall::filter_rules;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let off = uis.scroll_off(ScrollId::Network);
    let mut total_h = 0.0f32;
    ui.with_clip(vp, |ui| {
        ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 8.0;
        let n = st.devices.len();
        let labels = [format!("Devices ({n})"), "Firewall".to_string(), "Diagnostics".to_string()];
        let refs: Vec<&str> = labels.iter().map(|s| s.as_str()).collect();
        segmented(ui, Rect::new(x, y, w, 40.0), &refs, st.net_section as usize, Action::NetSection);
        y += 40.0 + 12.0;
        match st.net_section {
            NetSection::Devices => y = devices_tab(ui, st, uis, ctx, x, y, w),
            NetSection::Firewall => y = firewall_tab(ui, st, uis, ctx, x, y, w),
            NetSection::Diagnostics => y = diagnostics_tab(ui, st, uis, ctx, x, y, w),
        }
        total_h = y - vp.y + 12.0;
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Network, total_h, vp.h);
}

fn devices_tab(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, mut y: f32, w: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let top_h = 14.0 + 36.0 + 10.0 + 42.0 + 10.0 + 34.0 + 14.0;
    ui.card(Rect::new(x, y, w, top_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    ui.rect(Rect::new(cx, cy, 36.0, 36.0), 10.0, with_alpha(FIBER_BLUE, 0.16));
    icons::draw(ui, Icon::Network, cx + 8.0, cy + 8.0, 20.0, FIBER_BLUE);
    ui.ellipsized("Connected Devices", cx + 46.0, cy - 1.0, cw - 46.0 - 106.0, 15.0, INK_PRIMARY);
    ui.ellipsized("DHCP leases • iptables FORWARD DROP", cx + 46.0, cy + 19.0, cw - 46.0 - 106.0, 11.0, INK_MUTED);
    let scan_r = Rect::new(cx + cw - 100.0, cy + 1.0, 100.0, 34.0);
    widgets::button(ui, scan_r, if st.loading_devices { "Scanning" } else { "Scan" }, Action::ScanDevices, BtnKind::Blue, !st.loading_devices);
    cy += 36.0 + 10.0;
    widgets::field(ui, Rect::new(cx, cy, cw, 42.0), &st.device_query, "Search hostname, IP, or MAC…", uis.is_open(FieldId::DeviceSearch), FieldId::DeviceSearch, false, false, uis.blink_on);
    cy += 42.0 + 10.0;
    let sorts = ["Name", "IP", "Status"];
    let sorts_label = format!("Sort: {}", sorts[st.device_sort_idx.min(2)]);
    let sw = text_width(&sorts_label, 12.0) + 26.0;
    widgets::pill(ui, cx, cy, 32.0, &sorts_label, false, Action::DevicesSort(st.device_sort_idx + 1));
    let bx = cx + sw + 6.0;
    let cbox = Rect::new(bx, cy + 7.0, 18.0, 18.0);
    ui.rect(cbox, 5.0, if st.device_filter_blocked { FIBER_BLUE } else { SURFACE2 });
    if st.device_filter_blocked {
        icons::draw(ui, Icon::Check, bx + 2.0, cy + 9.0, 14.0, WHITE);
    }
    ui.stroke(cbox, 5.0, if st.device_filter_blocked { FIBER_BLUE } else { BORDER_STRONG }, 0.9);
    ui.text("Blocked Only", bx + 26.0, cy + 8.0, 12.0, INK_MUTED);
    ui.hit(Action::ToggleBlockedOnly, Rect::new(bx - 4.0, cy - 2.0, 112.0, 32.0));
    y += top_h + 8.0;

    let filtered = filter_devices(&st.devices, &st.device_query, st.device_sort_idx, st.device_filter_blocked);
    if st.loading_devices && st.devices.is_empty() {
        let r = Rect::new(x, y, w, 210.0);
        ui.card(r);
        for i in 0..4 {
            shimmer(ui, Rect::new(x + 14.0, y + 14.0 + i as f32 * 46.0, w - 28.0, 36.0), ctx.time * 1.5 + i as f32 * 0.1);
        }
        return y + 210.0;
    }
    if st.devices.is_empty() {
        let r = Rect::new(x, y, w, 214.0);
        ui.card(r);
        let h = empty_state(ui, x, y, w, Icon::Network, "No devices matched", "Tap scan to query /tmp/dhcp.leases.", Some(("Scan Devices", Action::ScanDevices)));
        return y + h.max(214.0);
    }
    if filtered.is_empty() {
        let r = Rect::new(x, y, w, 190.0);
        ui.card(r);
        let h = empty_state(ui, x, y, w, Icon::Search, "No devices matched", "Try clearing search or filter.", None);
        return y + h.max(190.0);
    }
    for d in &filtered {
        let expanded = uis.expanded_devices.contains(&d.mac);
        let row_h = 70.0 + if expanded { 124.0 } else { 0.0 };
        let r = Rect::new(x, y, w, row_h);
        ui.rect(r, 16.0, SURFACE1);
        ui.stroke(r, 16.0, BORDER_HAIR, 0.8);
        let icon = match device_icon_for(&d.name) {
            DeviceIcon::Phone => Icon::Device,
            DeviceIcon::Computer => Icon::Cpu,
            DeviceIcon::Tv => Icon::Gauge,
            DeviceIcon::Router => Icon::Network,
            DeviceIcon::Other => Icon::Device,
        };
        ui.rect(Rect::new(x + 13.0, y + 15.0, 40.0, 40.0), 11.0, SURFACE2);
        ui.stroke(Rect::new(x + 13.0, y + 15.0, 40.0, 40.0), 11.0, BORDER_HAIR, 0.8);
        icons::draw(ui, icon, x + 23.0, y + 25.0, 20.0, if d.blocked { SYSTEM_RED } else { SIGNAL_CYAN });
        ui.ellipsized(&d.name, x + 63.0, y + 14.0, w - 63.0 - 106.0, 14.0, INK_PRIMARY);
        ui.ellipsized(&format!("{} • {}", d.ip, d.mac), x + 63.0, y + 35.0, w - 63.0 - 106.0, 11.0, INK_MUTED);
        let bw = if d.blocked { 72.0 } else { 64.0 };
        widgets::badge(ui, x + w - 14.0 - bw, y + 18.0, if d.blocked { "BLOCKED" } else { "ONLINE" }, if d.blocked { SYSTEM_RED } else { ROOT_GREEN }, true);
        icons::draw(ui, if expanded { Icon::ChevronDown } else { Icon::ChevronRight }, x + w - 22.0 - 14.0, y + 44.0, 14.0, INK_DIM);
        ui.hit_long(Action::DeviceExpand(d.mac.clone()), Action::DeviceDetails(d.mac.clone()), Rect::new(x, y, w, 70.0));
        if expanded {
            let dy = y + 70.0;
            ui.rect(Rect::new(x + 14.0, dy, w - 28.0, 1.0), 0.0, BORDER_HAIR);
            let hist = st.device_history.get(&d.mac).cloned().unwrap_or_else(|| "Active DHCP lease".to_string());
            ui.ellipsized(&hist, x + 16.0, dy + 10.0, w - 32.0, 11.0, INK_MUTED);
            let btn_y = dy + 34.0;
            let gap = 8.0;
            let bw2 = (w - 28.0 - gap * 2.0) / 3.0;
            let b1 = Rect::new(x + 14.0, btn_y, bw2, 36.0);
            widgets::button(ui, b1, if d.blocked { "Unblock" } else { "Block" }, Action::DeviceBlock(d.mac.clone()), if d.blocked { BtnKind::Blue } else { BtnKind::Danger }, true);
            let b2 = Rect::new(x + 14.0 + bw2 + gap, btn_y, bw2, 36.0);
            widgets::button(ui, b2, "Limit", Action::DeviceLimit(d.mac.clone()), BtnKind::Surface, true);
            let b3 = Rect::new(x + 14.0 + (bw2 + gap) * 2.0, btn_y, bw2, 36.0);
            widgets::button(ui, b3, "Details", Action::DeviceDetails(d.mac.clone()), BtnKind::Surface, true);
            let hist2 = "Blocking writes a FORWARD DROP rule matched on MAC.";
            ui.ellipsized(hist2, x + 16.0, btn_y + 46.0, w - 32.0, 10.0, INK_DIM);
        }
        y += row_h + 8.0;
    }
    let _ = (card_title, empty_state, error_banner);
    y
}

fn fw_tile(ui: &mut Ui, r: Rect, icon: Icon, label: &str, tint: u32, action: Action) {
    ui.rect(r, 12.0, SURFACE2);
    ui.stroke(r, 12.0, BORDER_HAIR, 0.8);
    icons::draw(ui, icon, r.x + (r.w - 20.0) * 0.5, r.y + 10.0, 20.0, tint);
    let lines = wrap_text(label, 11.0, r.w - 12.0);
    let start_y = r.y + if lines.len() > 1 { 34.0 } else { 41.0 };
    let mut ly = start_y;
    for l in lines {
        let ell = ellipsize(&l, 11.0, r.w - 10.0);
        ui.text_c(&ell, r.x + r.w * 0.5, ly, 11.0, INK_PRIMARY);
        ly += 14.0;
    }
    ui.hit(action, r);
}

fn firewall_tab(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let filter = filter_rules(&st.fw_rules, &st.fw_query);
    let nat = filter_rules(&st.redir_rules, &st.fw_query);
    let err_h = if let Some(e) = &st.fw_error {
        wrap_text(e, 12.0, cw - 110.0).len() as f32 * 16.0 + 26.0
    } else {
        0.0
    };
    let list_empty = filter.is_empty() && nat.is_empty();
    let show_loading = st.loading_fw && st.fw_rules.is_empty() && st.redir_rules.is_empty();
    let rows_h = if show_loading { 0.0 } else { (filter.len() + nat.len()) as f32 * 44.0 };
    let sections_h = if show_loading {
        96.0
    } else if list_empty {
        112.0
    } else {
        20.0 + 8.0 + filter.len().max(1) as f32 * 44.0 + 12.0 + 20.0 + 8.0 + nat.len().max(1) as f32 * 44.0
    };
    let card_h = 14.0 + 36.0 + 10.0 + 72.0 + 10.0 + 42.0 + 10.0 + err_h + sections_h + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    let sub = format!("{} filter • {} NAT redirect", st.fw_rules.len(), st.redir_rules.len());
    card_title(ui, cx, cy, cw, Icon::Shield, "Firewall & Traffic Redirect", &sub, SYSTEM_RED, 0.0);
    cy += 36.0 + 10.0;
    let tile_w = (cw - 16.0) / 3.0;
    fw_tile(ui, Rect::new(cx, cy, tile_w, 72.0), Icon::Block, "Block IP", SYSTEM_RED, Action::OpenBlockIp);
    fw_tile(ui, Rect::new(cx + tile_w + 8.0, cy, tile_w, 72.0), Icon::Redirect, "Forward", FIBER_BLUE, Action::OpenForward);
    fw_tile(ui, Rect::new(cx + (tile_w + 8.0) * 2.0, cy, tile_w, 72.0), Icon::Globe, "HTTP / HTTPS Traffic Redirect", SIGNAL_CYAN, Action::OpenRedirect);
    cy += 72.0 + 10.0;
    widgets::field(ui, Rect::new(cx, cy, cw, 42.0), &st.fw_query, "Filter rules (IP, port, MAC)…", uis.is_open(FieldId::FwFilter), FieldId::FwFilter, false, false, uis.blink_on);
    cy += 42.0 + 10.0;
    let _ = rows_h;
    if let Some(err) = &st.fw_error {
        let h = error_banner(ui, Rect::new(cx, cy, cw, 40.0), err, "Retry", Action::FwReload);
        cy += h + 10.0;
    }
    if show_loading {
        for i in 0..3 {
            shimmer(ui, Rect::new(cx, cy + i as f32 * 30.0, cw, 22.0), ctx.time * 1.5 + i as f32 * 0.12);
        }
        return y + card_h;
    }
    if list_empty {
        let h = empty_state(ui, cx, cy, cw, Icon::Shield, "No matching rules", "Add a block, port forward, or redirect rule above.", None);
        let _ = h;
        return y + card_h;
    }
    ui.text("FILTER DROP/REJECT", cx, cy, 10.0, INK_DIM);
    cy += 20.0;
    if filter.is_empty() {
        ui.rect(Rect::new(cx, cy, cw, 36.0), 10.0, CONSOLE);
        ui.text("No matching filter rules", cx + 10.0, cy + 11.0, 11.0, INK_DIM);
        cy += 44.0;
    } else {
        for rule in &filter {
            cy = rule_row(ui, cx, cy, cw, rule, false);
        }
    }
    cy += 12.0;
    ui.text("NAT PREROUTING DNAT", cx, cy, 10.0, INK_DIM);
    cy += 20.0;
    if nat.is_empty() {
        ui.rect(Rect::new(cx, cy, cw, 36.0), 10.0, CONSOLE);
        ui.text("No matching NAT redirects", cx + 10.0, cy + 11.0, 11.0, INK_DIM);
    } else {
        for rule in &nat {
            cy = rule_row(ui, cx, cy, cw, rule, true);
        }
    }
    y + card_h
}

fn rule_row(ui: &mut Ui, x: f32, y: f32, w: f32, rule: &str, is_nat: bool) -> f32 {
    let r = Rect::new(x, y, w, 38.0);
    ui.rect(r, 10.0, CONSOLE);
    ui.stroke(r, 10.0, BORDER_HAIR, 0.7);
    let can_del = rule.starts_with("-A ");
    ui.ellipsized(rule, r.x + 10.0, r.y + 11.0, r.w - if can_del { 48.0 } else { 20.0 }, 11.0, 0xFFC7D2E5);
    if can_del {
        let dr = Rect::new(r.right() - 36.0, r.y + 3.0, 32.0, 32.0);
        icons::draw(ui, Icon::Trash, dr.x + 8.0, dr.y + 8.0, 16.0, SYSTEM_RED);
        ui.hit(Action::DeleteRule(is_nat, rule.to_string()), dr);
    }
    y + 44.0
}

fn diagnostics_tab(ui: &mut Ui, st: &AppState, uis: &UiState, _ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let inner = 14.0;
    let cw = w - inner * 2.0;
    let hist_rows = if uis.show_diag_history { st.diag_history.len() } else { 0 };
    let card_h = 14.0 + 36.0 + 10.0 + 20.0 + 42.0 + 10.0 + 42.0 + 12.0 + 200.0 + 10.0 + 36.0
        + if uis.show_diag_history { 8.0 + hist_rows as f32 * 48.0 + 8.0 } else { 0.0 }
        + 14.0;
    ui.card(Rect::new(x, y, w, card_h));
    let cx = x + inner;
    let mut cy = y + 14.0;
    let sub = if let Some(tool) = &st.active_diag_tool {
        format!("Running {tool}…")
    } else if st.last_diag_ok.is_some() {
        format!("Last run in {}ms", st.last_diag_ms)
    } else {
        "ICMP, Traceroute & DNS".to_string()
    };
    ui.rect(Rect::new(cx, cy, 36.0, 36.0), 10.0, with_alpha(SIGNAL_CYAN, 0.16));
    icons::draw(ui, Icon::Scan, cx + 8.0, cy + 8.0, 20.0, SIGNAL_CYAN);
    ui.ellipsized("Network Diagnostics", cx + 46.0, cy - 1.0, cw - 46.0 - 104.0, 15.0, INK_PRIMARY);
    ui.ellipsized(&sub, cx + 46.0, cy + 19.0, cw - 46.0 - 104.0, 11.0, INK_MUTED);
    if let Some(ok) = st.last_diag_ok {
        if st.active_diag_tool.is_none() {
            let label = if ok { format!("OK • {}ms", st.last_diag_ms) } else { "FAILED".to_string() };
            let bw = text_width(&label, 10.0) + 20.0;
            widgets::badge(ui, cx + cw - bw, cy + 8.0, &label, if ok { ROOT_GREEN } else { SYSTEM_RED }, true);
        }
    }
    cy += 36.0 + 10.0;
    super::label(ui, "Target Host or IP", cx, cy, INK_MUTED);
    cy += 20.0;
    widgets::field(ui, Rect::new(cx, cy, cw, 42.0), &st.net_host, "1.1.1.1", uis.is_open(FieldId::NetHost), FieldId::NetHost, true, false, uis.blink_on);
    cy += 42.0 + 10.0;
    let tools = ["Ping", "Trace", "DNS"];
    let bw = (cw - 16.0) / 3.0;
    let running = st.active_diag_tool.is_some();
    for (i, t) in tools.iter().enumerate() {
        let r = Rect::new(cx + (bw + 8.0) * i as f32, cy, bw, 42.0);
        let active = st.active_diag_tool.as_deref() == Some(*t);
        widgets::button(ui, r, if active { "Running…" } else { t }, Action::DiagRun(i), if i == 0 { BtnKind::Blue } else { BtnKind::Surface }, !running);
    }
    cy += 42.0 + 12.0;
    let out_r = Rect::new(cx, cy, cw, 200.0);
    ui.rect(out_r, 12.0, CONSOLE);
    ui.stroke(out_r, 12.0, BORDER_HAIR, 0.8);
    let inner_r = out_r.inset(12.0, 10.0);
    ui.with_clip(inner_r, |ui| {
        let fs = 11.0;
        let lh = 15.5;
        let lines = wrap_text(&st.net_out, fs, inner_r.w);
        let total = lines.len() as f32 * lh;
        let max_scroll = (total - inner_r.h).max(0.0);
        let ly = inner_r.y - max_scroll;
        for (i, line) in lines.iter().enumerate() {
            let y = ly + i as f32 * lh;
            if y + lh >= inner_r.y - 1.0 && y <= inner_r.bottom() + 1.0 {
                let low = line.to_lowercase();
                let col = if low.contains("rtt") || low.contains("ttl=") || low.contains("received") && !low.contains("0%") && !low.contains("100%") { 0xFFA7F3D0 } else if low.contains("address") || low.contains("unreachable") || low.contains("timeout") && low.contains("100%") { SYSTEM_RED } else { 0xFFC7D2E5 };
                ui.text(line, inner_r.x, y, fs, col);
            }
        }
    });
    let copy_r = Rect::new(out_r.right() - 40.0, out_r.y + 8.0, 32.0, 32.0);
    ui.rect(copy_r, 9.0, with_alpha(SURFACE2, 0.9));
    ui.stroke(copy_r, 9.0, BORDER_HAIR, 0.8);
    icons::draw(ui, Icon::Copy, copy_r.x + 8.0, copy_r.y + 8.0, 16.0, INK_PRIMARY);
    ui.hit(Action::DiagCopy, copy_r);
    cy += 200.0 + 10.0;
    let hdr = Rect::new(cx, cy, cw, 36.0);
    ui.rect(hdr, 10.0, SURFACE2);
    ui.stroke(hdr, 10.0, BORDER_HAIR, 0.8);
    ui.text("Diagnostic History", hdr.x + 12.0, hdr.y + 10.0, 12.0, INK_PRIMARY);
    let cnt = format!("{}", st.diag_history.len());
    ui.text_r(&cnt, hdr.right() - 32.0, hdr.y + 10.0, 11.0, INK_MUTED);
    icons::draw(ui, if uis.show_diag_history { Icon::ChevronDown } else { Icon::ChevronRight }, hdr.right() - 24.0, hdr.y + 10.0, 16.0, INK_MUTED);
    ui.hit(Action::ToggleDiagHistory, hdr);
    cy += 36.0;
    if uis.show_diag_history {
        cy += 8.0;
        if st.diag_history.is_empty() {
            ui.text("No diagnostics run yet.", cx + 4.0, cy + 6.0, 11.0, INK_DIM);
        } else {
            for (i, entry) in st.diag_history.iter().enumerate() {
                let r = Rect::new(cx, cy, cw, 42.0);
                ui.rect(r, 10.0, SURFACE2);
                ui.stroke(r, 10.0, BORDER_HAIR, 0.7);
                let dot = if entry.ok { ROOT_GREEN } else { SYSTEM_RED };
                ui.circle(r.x + 14.0, r.y + 21.0, 4.0, dot);
                ui.ellipsized(&format!("{} • {}", entry.tool, entry.target), r.x + 26.0, r.y + 7.0, r.w - 96.0, 12.0, INK_PRIMARY);
                ui.ellipsized(&entry.time, r.x + 26.0, r.y + 23.0, r.w - 96.0, 10.0, INK_DIM);
                ui.text_r(&format!("{}ms", entry.duration_ms), r.right() - 10.0, r.y + 13.0, 11.0, dot);
                ui.hit(Action::DiagSelect(i), r);
                cy += 48.0;
            }
        }
    }
    let _ = (DIAG_TOOLS, BtnKind::Surface);
    y + card_h
}
