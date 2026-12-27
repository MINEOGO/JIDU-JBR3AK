use super::super::action::{Action, FieldId};
use super::super::draw::*;
use super::super::icons::{self, Icon};
use super::super::state::{FrameCtx, ScrollId, UiState};
use super::super::widgets;
use super::{empty_state, error_banner, jidu_section_card, segmented, shimmer, PAD};
use crate::app::AppState;
use crate::models::NetSection;
use crate::network::devices::{device_icon_for, filter_devices, DeviceIcon};
use crate::network::firewall::filter_rules;

pub fn draw(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx) {
    let vp = Rect::new(0.0, ctx.content_top, ui.vw, (ctx.content_bottom - ctx.content_top).max(1.0));
    let full = Rect::new(0.0, 0.0, ui.vw, ui.vh);
    let off = uis.scroll_off(ScrollId::Network) + uis.overscroll_bottom;
    let mut total_h = 0.0f32;
    ui.with_hit_clip(vp, |ui| {
        ui.with_clip(full, |ui| {
            ui.translate_y = -off;
        let x = PAD;
        let w = ui.vw - PAD * 2.0;
        let mut y = vp.y + 4.0 + uis.pull_offset * 0.55;
        let n = uis.anim_dev_count.round() as usize;
        let labels = [format!("Devices ({n})"), "Firewall".to_string(), "Diagnostics".to_string()];
        let refs: Vec<&str> = labels.iter().map(|s| s.as_str()).collect();
        segmented(
            ui,
            Rect::new(x, y, w, 40.0),
            &refs,
            st.net_section as usize,
            uis.seg_net_pos,
            Action::NetSection,
        );
        y += 40.0 + 12.0;
        match st.net_section {
            NetSection::Devices => y = devices_tab(ui, st, uis, ctx, vp, off, x, y, w),
            NetSection::Firewall => y = firewall_tab(ui, st, uis, ctx, vp, off, x, y, w),
            NetSection::Diagnostics => y = diagnostics_tab(ui, st, uis, ctx, x, y, w),
        }
        total_h = y - vp.y + 10.0;
        });
    });
    ui.translate_y = 0.0;
    ctx.record_scroll(ScrollId::Network, total_h, vp.h);
}

fn devices_tab(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, vp: Rect, off: f32, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let filtered = filter_devices(&st.devices, &st.device_query, st.device_sort_idx, st.device_filter_blocked);
    let mut dev_ts = Vec::with_capacity(filtered.len());
    let mut total_dev_h = 0.0f32;
    for (idx, d) in filtered.iter().enumerate() {
        if idx > 0 {
            total_dev_h += gap;
        }
        let exp = uis.expanded_devices.contains(&d.mac);
        let exp_t = ctx.anim(uis, format!("dev:{}", d.mac), exp).clamp(0.0, 1.0);
        dev_ts.push(exp_t);
        total_dev_h += 64.0 + 70.0 * exp_t;
    }
    let list_h = if st.loading_devices && st.devices.is_empty() {
        56.0 + 12.0 + 56.0
    } else if filtered.is_empty() {
        186.0
    } else {
        total_dev_h
    };
    let card_h = pad + 36.0 + gap + 44.0 + gap + 36.0 + gap + list_h + pad;

    jidu_section_card(ui, uis, 2, 0, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        let active_n = st.devices.iter().filter(|d| !d.blocked).count();
        let blocked_n = st.devices.iter().filter(|d| d.blocked).count();
        ui.text_sb("Connected Devices", cx, cy + 1.0, 14.0, INK_PRIMARY);
        ui.ellipsized(&format!("{active_n} active • {blocked_n} blocked"), cx, cy + 20.0, cw - 46.0, 11.0, INK_MUTED);
        widgets::jidu_icon_button(ui, uis, cx + cw - 36.0, cy, Icon::Refresh, FIBER_BLUE, st.loading_devices, false, true, Action::ScanDevices);
        cy += 36.0 + gap;

        widgets::jidu_field(ui, uis, Rect::new(cx, cy, cw, 44.0), &st.device_query, "Search hostname, IP, or MAC…", FieldId::DeviceSearch, false, true);
        cy += 44.0 + gap;

        let sorts = ["Name", "IP", "Status"];
        let sort_lbl = format!("Sort: {}", sorts[st.device_sort_idx.min(2)]);
        let sw_est = widgets::jidu_pill_width(&sort_lbl, true);
        let bw_est = widgets::jidu_pill_width("Blocked Only", true);
        let pills_clip = Rect::new(cx, cy, cw, 36.0);
        ctx.record_horiz("net_pills", pills_clip, sw_est + 6.0 + bw_est);
        let poff = uis.horiz_off("net_pills");
        ui.with_clip(pills_clip, |ui| {
            let px = cx - poff;
            let sw = widgets::jidu_pill_button(ui, uis, px, cy, &sort_lbl, Some(Icon::Sort), FIBER_BLUE, false, false, false, true, Action::DevicesSort(st.device_sort_idx + 1));
            widgets::jidu_pill_button(
                ui,
                uis,
                px + sw + 6.0,
                cy,
                "Blocked Only",
                Some(Icon::Block),
                if st.device_filter_blocked { SYSTEM_RED } else { INK_MUTED },
                st.device_filter_blocked,
                false,
                false,
                true,
                Action::ToggleBlockedOnly,
            );
        });
        cy += 36.0 + gap;

        if st.loading_devices && st.devices.is_empty() {
            shimmer(ui, Rect::new(cx, cy, cw, 56.0), ctx.time);
            shimmer(ui, Rect::new(cx, cy + 68.0, cw, 56.0), ctx.time + 0.14);
            return;
        }
        if filtered.is_empty() {
            let sub = if st.devices.is_empty() {
                "Tap scan to query /tmp/dhcp.leases."
            } else {
                "Try clearing search or filter."
            };
            empty_state(ui, uis, cx, cy, cw, Icon::Device, "No devices matched", sub, Some(("Scan Devices", Action::ScanDevices)));
            return;
        }
        for (idx, d) in filtered.iter().enumerate() {
            if idx > 0 {
                cy += gap;
            }
            let exp_t = dev_ts[idx];
            let row_h = 64.0 + 70.0 * exp_t;
            let r = Rect::new(cx, cy, cw, row_h);
            if r.bottom() - off >= vp.y - 24.0 && r.y - off <= vp.bottom() + 24.0 {
            widgets::interactive_row_card_t(
                ui,
                uis,
                r,
                exp_t,
                FIBER_BLUE,
                SURFACE2,
                Action::DeviceExpand(d.mac.clone()),
                Some(Action::DeviceDetails(d.mac.clone())),
                |ui, ir| {
                    let ico = match device_icon_for(&d.name) {
                        DeviceIcon::Phone => Icon::Phone,
                        DeviceIcon::Computer => Icon::Computer,
                        DeviceIcon::Tv => Icon::Tv,
                        DeviceIcon::Router => Icon::Router,
                        DeviceIcon::Other => Icon::Device,
                    };
                    let icon_box = Rect::new(ir.x, ir.y + 3.0, 34.0, 34.0);
                    ui.rect(icon_box, 9.0, SURFACE3);
                    icons::draw(ui, ico, icon_box.x + 8.0, icon_box.y + 8.0, 18.0, if d.blocked { SYSTEM_RED } else { SIGNAL_CYAN });

                    let b_col = if d.blocked { SYSTEM_RED } else { ROOT_GREEN };
                    let b_lbl = if d.blocked { "BLOCKED" } else { "ONLINE" };
                    let bw = text_width(b_lbl, 10.0) + 16.0 + if !d.blocked { 18.0 } else { 0.0 };
                    let bw = bw.max(38.0);
                    ui.ellipsized_w(&d.name, ir.x + 44.0, ir.y + 1.0, ir.w - 44.0 - bw - 8.0, 14.0, INK_PRIMARY, 1, false);
                    ui.ellipsized_w(&format!("{} • {}", d.ip, d.mac), ir.x + 44.0, ir.y + 21.0, ir.w - 44.0 - bw - 8.0, 11.0, INK_MUTED, 0, true);
                    widgets::jidu_status_badge(ui, ir.right() - bw, ir.y + 9.0, b_lbl, b_col, !d.blocked, ctx.time);

                    if exp_t > 0.01 {
                        let dy = ir.y + 48.0;
                        let ext_h = (ir.bottom() - dy).max(0.0);
                        ui.with_clip(Rect::new(ir.x, dy, ir.w, ext_h), |ui| {
                            ui.with_alpha(exp_t, |ui| {
                                ui.rect(Rect::new(ir.x, dy, ir.w, 0.7), 0.0, BORDER_HAIR);
                                let hist = st.device_history.get(&d.mac).map(|s| s.as_str()).unwrap_or("Active DHCP lease");
                                ui.ellipsized(hist, ir.x, dy + 8.0, ir.w, 11.0, INK_MUTED);
                                let by = dy + 29.0;
                                let bg = 6.0;
                                let pw = (ir.w - bg * 2.0) / 3.0;
                                widgets::jidu_pill_rect(
                                    ui,
                                    uis,
                                    Rect::new(ir.x, by, pw, 36.0),
                                    if d.blocked { "Unblock" } else { "Block" },
                                    Some(Icon::Block),
                                    if d.blocked { FIBER_BLUE } else { SYSTEM_RED },
                                    true,
                                    false,
                                    false,
                                    true,
                                    Action::DeviceBlock(d.mac.clone()),
                                );
                                widgets::jidu_pill_rect(
                                    ui,
                                    uis,
                                    Rect::new(ir.x + pw + bg, by, pw, 36.0),
                                    "Limit",
                                    Some(Icon::Gauge),
                                    WARM_AMBER,
                                    false,
                                    false,
                                    false,
                                    true,
                                    Action::DeviceLimit(d.mac.clone()),
                                );
                                widgets::jidu_pill_rect(
                                    ui,
                                    uis,
                                    Rect::new(ir.x + (pw + bg) * 2.0, by, pw, 36.0),
                                    "Details",
                                    Some(Icon::Info),
                                    SIGNAL_CYAN,
                                    false,
                                    false,
                                    false,
                                    true,
                                    Action::DeviceDetails(d.mac.clone()),
                                );
                            });
                        });
                    }
                },
            );
            }
            cy += row_h;
        }
    })
}

fn firewall_tab(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, vp: Rect, off: f32, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let filter = filter_rules(&st.fw_rules, &st.fw_query);
    let nat = filter_rules(&st.redir_rules, &st.fw_query);

    let tip_t = uis.anim_https_tip.clamp(0.0, 1.0);
    let tip_txt = "HTTPS (443) redirects trigger a browser TLS warning unless the destination serves a trusted certificate.";
    let tip_h = (wrap_text(tip_txt, 11.0, cw - 20.0).len() as f32 * 15.0 + 20.0 + gap) * tip_t;
    let err_t = ctx.anim(uis, "err_fw", st.fw_error.is_some()).clamp(0.0, 1.0);
    let err_raw_h = if let Some(err) = &st.fw_error {
        let tw = cw - 38.0 - 88.0;
        let lines = wrap_text(err, 12.0, tw.max(60.0)).len();
        (lines as f32 * 16.0 + 20.0).max(46.0) + gap
    } else {
        0.0
    };
    let err_h = err_raw_h * err_t;
    let show_loading = st.loading_fw && filter.is_empty() && nat.is_empty();
    let mut fw_meta: Vec<(f32, Vec<String>, f32)> = Vec::with_capacity(filter.len() + nat.len());
    let mut total_rules_h = 0.0f32;
    for (n, (is_nat, rule)) in filter.iter().map(|r| (false, r)).chain(nat.iter().map(|r| (true, r))).enumerate() {
        if n > 0 {
            total_rules_h += gap;
        }
        let exp = uis.expanded_fw_rule.as_deref() == Some(rule.as_str());
        let exp_t = ctx.anim(uis, format!("fw:{}:{}", is_nat as u8, rule), exp).clamp(0.0, 1.0);
        let wrapped: Vec<String> = wrap_text(rule, 11.0, cw - 68.0).into_iter().take(4).collect();
        let full_h = (40.0 + wrapped.len().max(1) as f32 * 14.5).max(58.0);
        let rh = 58.0 + (full_h - 58.0) * exp_t;
        fw_meta.push((exp_t, wrapped, rh));
        total_rules_h += rh;
    }
    let list_h = if show_loading {
        44.0 + 12.0 + 44.0
    } else if filter.is_empty() && nat.is_empty() {
        136.0
    } else {
        total_rules_h
    };
    let card_h = pad + 36.0 + gap + 48.0 + gap + 48.0 + gap + tip_h + 44.0 + gap + err_h + list_h + pad;

    jidu_section_card(ui, uis, 2, 0, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Firewall & Traffic Redirect", cx, cy + 1.0, 14.0, INK_PRIMARY);
        ui.ellipsized(&format!("{} filter • {} NAT redirect", st.fw_rules.len(), st.redir_rules.len()), cx, cy + 20.0, cw - 86.0, 11.0, INK_MUTED);
        widgets::jidu_icon_button(ui, uis, cx + cw - 78.0, cy, Icon::Info, WARM_AMBER, false, false, true, Action::ToggleHttpsTooltip);
        widgets::jidu_icon_button(ui, uis, cx + cw - 36.0, cy, Icon::Refresh, FIBER_BLUE, st.loading_fw, false, true, Action::FwReload);
        cy += 36.0 + gap;

        let tw = (cw - 8.0) * 0.5;
        widgets::jidu_action_tile(ui, uis, Rect::new(cx, cy, tw, 48.0), Icon::Block, "Block IP", SYSTEM_RED, true, false, None, true, Action::OpenBlockIp);
        widgets::jidu_action_tile(ui, uis, Rect::new(cx + tw + 8.0, cy, tw, 48.0), Icon::Redirect, "Forward", FIBER_BLUE, false, false, None, true, Action::OpenForward);
        cy += 48.0 + gap;
        widgets::jidu_action_tile(ui, uis, Rect::new(cx, cy, cw, 48.0), Icon::Plus, "Add HTTP / HTTPS Traffic Redirect", WARM_AMBER, false, false, None, true, Action::OpenRedirect);
        cy += 48.0 + gap;

        if tip_t > 0.01 {
            let lines = wrap_text(tip_txt, 11.0, cw - 20.0);
            let th = lines.len() as f32 * 15.0 + 20.0;
            ui.with_clip(Rect::new(cx, cy, cw, th * tip_t), |ui| {
                ui.with_alpha(tip_t, |ui| {
                    let tr = Rect::new(cx, cy, cw, th);
                    ui.rect(tr, 10.0, with_alpha(WARM_AMBER, 0.14));
                    ui.stroke(tr, 10.0, with_alpha(WARM_AMBER, 0.35), 0.8);
                    let mut ty = tr.y + 10.0;
                    for l in &lines {
                        ui.text(l, tr.x + 10.0, ty, 11.0, WARM_AMBER);
                        ty += 15.0;
                    }
                });
            });
            cy += tip_h;
        }

        widgets::jidu_field(ui, uis, Rect::new(cx, cy, cw, 44.0), &st.fw_query, "Filter rules (IP, port, MAC)…", FieldId::FwFilter, false, true);
        cy += 44.0 + gap;

        if let Some(err) = &st.fw_error {
            if err_t > 0.01 {
                ui.with_clip(Rect::new(cx, cy, cw, err_h), |ui| {
                    ui.with_alpha(err_t, |ui| {
                        error_banner(ui, uis, Rect::new(cx, cy, cw, 46.0), err, "Retry", Action::FwReload);
                    });
                });
                cy += err_h;
            }
        }
        if show_loading {
            shimmer(ui, Rect::new(cx, cy, cw, 44.0), ctx.time);
            shimmer(ui, Rect::new(cx, cy + 56.0, cw, 44.0), ctx.time + 0.14);
            return;
        }
        if filter.is_empty() && nat.is_empty() {
            empty_state(ui, uis, cx, cy, cw, Icon::Shield, "No matching rules", "Add a block, port forward, or redirect rule above.", None);
            return;
        }

        for (idx, (is_nat, rule)) in filter.iter().map(|r| (false, r)).chain(nat.iter().map(|r| (true, r))).enumerate() {
            if idx > 0 {
                cy += gap;
            }
            let (exp_t, wrapped, rh) = &fw_meta[idx];
            let exp_t = *exp_t;
            let rh = *rh;
            let r = Rect::new(cx, cy, cw, rh);
            let can_del = rule.starts_with("-A ");
            if r.bottom() - off >= vp.y - 24.0 && r.y - off <= vp.bottom() + 24.0 {
            widgets::interactive_row_card_t(ui, uis, r, exp_t, FIBER_BLUE, SURFACE2, Action::FwExpandRule((*rule).clone()), None, |ui, ir| {
                let eyebrow = if is_nat { "NAT PREROUTING DNAT" } else { "FILTER DROP/REJECT" };
                let ec = if is_nat { SIGNAL_CYAN } else { SYSTEM_RED };
                ui.text_b(eyebrow, ir.x, ir.y, 10.0, ec);
                if exp_t > 0.05 {
                    ui.with_clip(Rect::new(ir.x, ir.y + 16.0, ir.w - 36.0, (ir.bottom() - (ir.y + 16.0)).max(0.0)), |ui| {
                        let mut ly = ir.y + 16.0;
                        for l in wrapped {
                            ui.text_mono(l, ir.x, ly, 11.0, INK_PRIMARY);
                            ly += 14.5;
                        }
                    });
                } else {
                    let single = ellipsize_styled(rule, 11.0, cw - 68.0, true);
                    ui.text_mono(&single, ir.x, ir.y + 16.0, 11.0, INK_PRIMARY);
                }
                if can_del {
                    widgets::jidu_icon_button(
                        ui,
                        uis,
                        ir.right() - 36.0,
                        ir.y + (ir.h - 36.0) * 0.5,
                        Icon::Trash,
                        if is_nat { WARM_AMBER } else { SYSTEM_RED },
                        false,
                        false,
                        true,
                        Action::DeleteRule(is_nat, (*rule).clone()),
                    );
                }
            });
            }
            cy += rh;
        }
    })
}

fn diagnostics_tab(ui: &mut Ui, st: &AppState, uis: &UiState, ctx: &mut FrameCtx, x: f32, y: f32, w: f32) -> f32 {
    let pad = 14.0;
    let gap = 12.0;
    let cw = w - pad * 2.0;
    let running = st.active_diag_tool.is_some();
    let run_t = ctx.anim(uis, "diag_shim", running).clamp(0.0, 1.0);
    let copied = ctx.time < uis.diag_copy_ack_until;
    let copy_chk = ctx.check_progress(uis, "diag_copy", copied);
    let run_h = (3.0 + gap) * run_t;
    let card_h = pad + 36.0 + gap + 66.0 + gap + 36.0 + gap + run_h + 200.0 + pad;

    let mut next_y = jidu_section_card(ui, uis, 2, 0, x, y, w, card_h, |ui, cy0| {
        let cx = x + pad;
        let mut cy = cy0 + pad;
        ui.text_sb("Network Diagnostics", cx, cy + 1.0, 14.0, INK_PRIMARY);
        let sub = if let Some(tool) = &st.active_diag_tool {
            format!("Running {tool}…")
        } else if st.last_diag_ms > 0 {
            format!("Last run in {}ms", st.last_diag_ms)
        } else {
            "ICMP, Traceroute & DNS".to_string()
        };
        let badge_w = if st.last_diag_ok.is_some() { 84.0 } else { 0.0 };
        ui.ellipsized(&sub, cx, cy + 20.0, cw - badge_w - 48.0, 11.0, INK_MUTED);
        if let Some(ok) = st.last_diag_ok {
            let lbl = if ok { format!("OK • {}ms", st.last_diag_ms) } else { "FAILED".to_string() };
            let bw = text_width(&lbl, 10.0) + 16.0;
            widgets::jidu_status_badge(ui, cx + cw - 42.0 - bw, cy + 7.0, &lbl, if ok { ROOT_GREEN } else { SYSTEM_RED }, false, ctx.time);
        }
        widgets::jidu_icon_button_p(ui, uis, cx + cw - 36.0, cy, Icon::Copy, INK_MUTED, false, copied, copy_chk, true, Action::DiagCopy);
        cy += 36.0 + gap;

        ui.text("Target Host or IP", cx, cy, 12.0, INK_MUTED);
        widgets::jidu_field(ui, uis, Rect::new(cx, cy + 22.0, cw, 44.0), &st.net_host, "1.1.1.1", FieldId::NetHost, false, false);
        cy += 66.0 + gap;

        let tools = [("Ping", Icon::Scan), ("Trace", Icon::Redirect), ("DNS", Icon::Dns)];
        let pw = (cw - 16.0) / 3.0;
        for (i, (lbl, ico)) in tools.iter().enumerate() {
            let busy = st.active_diag_tool.as_deref() == Some(*lbl);
            widgets::jidu_pill_rect(
                ui,
                uis,
                Rect::new(cx + (pw + 8.0) * i as f32, cy, pw, 36.0),
                lbl,
                Some(*ico),
                FIBER_BLUE,
                true,
                busy,
                false,
                !running,
                Action::DiagRun(i),
            );
        }
        cy += 36.0 + gap;

        if run_t > 0.01 {
            ui.with_alpha(run_t, |ui| {
                shimmer(ui, Rect::new(cx, cy, cw, 3.0 * run_t), ctx.time * 1.4);
            });
            cy += run_h;
        }

        let out_r = Rect::new(cx, cy, cw, 200.0);
        ui.rect(out_r, 12.0, CONSOLE);
        ui.stroke(out_r, 12.0, BORDER_HAIR, 0.8);
        let ir = out_r.inset(11.0, 11.0);
        ui.with_clip(ir, |ui| {
            let lines = wrap_text(&st.net_out, 11.0, ir.w);
            let lh = 15.0;
            let total = lines.len() as f32 * lh;
            let off = (total - ir.h).max(0.0);
            let mut ly = ir.y - off;
            for line in &lines {
                if ly + lh >= ir.y && ly <= ir.bottom() {
                    ui.text_mono(line, ir.x, ly, 11.0, 0xFFBAE6FD);
                }
                ly += lh;
            }
        });
    });

    if !st.diag_history.is_empty() {
        next_y += gap;
        let mut diag_meta: Vec<(f32, Vec<String>, f32)> = Vec::with_capacity(st.diag_history.len());
        let mut list_h = 0.0f32;
        for (idx, entry) in st.diag_history.iter().enumerate() {
            if idx > 0 {
                list_h += gap;
            }
            let exp = uis.expanded_diag_idx == Some(idx);
            let exp_t = ctx.anim(uis, format!("diag:{idx}"), exp).clamp(0.0, 1.0);
            let out_lines: Vec<String> = wrap_text(&entry.output, 10.0, cw - 24.0).into_iter().take(6).collect();
            let full_out = if out_lines.is_empty() { 0.0 } else { out_lines.len() as f32 * 14.0 + 8.0 };
            let rh = 46.0 + full_out * exp_t;
            diag_meta.push((exp_t, out_lines, rh));
            list_h += rh;
        }
        let dh_t = uis.anim_diag_hist.clamp(0.0, 1.0);
        let h_card = pad + 26.0 + (gap + list_h) * dh_t + pad;
        next_y = jidu_section_card(ui, uis, 2, 1, x, next_y, w, h_card, |ui, cy0| {
            let cx = x + pad;
            let mut cy = cy0 + pad;
            ui.text_sb("Diagnostic History", cx, cy + 2.0, 14.0, INK_PRIMARY);
            icons::draw_rot(
                ui,
                Icon::ChevronDown,
                cx + cw - 20.0,
                cy + 2.0,
                20.0,
                INK_MUTED,
                -std::f32::consts::FRAC_PI_2 * (1.0 - dh_t),
            );
            ui.hit(Action::ToggleDiagHistory, Rect::new(cx, cy - 4.0, cw, 30.0));
            if dh_t <= 0.01 {
                return;
            }
            cy += 26.0;
            ui.with_clip(Rect::new(cx, cy, cw, (gap + list_h) * dh_t), |ui| {
                ui.with_alpha(dh_t, |ui| {
                    cy += gap;
                    for (idx, entry) in st.diag_history.iter().enumerate() {
                        if idx > 0 {
                            cy += gap;
                        }
                        let (exp_t, out_lines, rh) = &diag_meta[idx];
                        let exp_t = *exp_t;
                        let rh = *rh;
                        let r = Rect::new(cx, cy, cw, rh);
                        widgets::interactive_row_card_t(ui, uis, r, exp_t, FIBER_BLUE, SURFACE2, Action::DiagExpand(idx), None, |ui, ir| {
                            let lbl = format!("{}ms", entry.duration_ms);
                            let bw = text_width(&lbl, 10.0) + 16.0;
                            ui.ellipsized_w(&format!("{} • {}", entry.tool, entry.target), ir.x, ir.y + 3.0, ir.w - bw - 8.0, 12.0, INK_PRIMARY, 1, false);
                            widgets::jidu_status_badge(ui, ir.right() - bw, ir.y, &lbl, if entry.ok { ROOT_GREEN } else { SYSTEM_RED }, false, ctx.time);
                            if exp_t > 0.01 && !out_lines.is_empty() {
                                let oy = ir.y + 30.0;
                                ui.with_clip(Rect::new(ir.x, oy, ir.w, (ir.bottom() - oy).max(0.0)), |ui| {
                                    ui.with_alpha(exp_t, |ui| {
                                        let mut ly = oy;
                                        for l in out_lines {
                                            ui.text_mono(l, ir.x, ly, 10.0, INK_MUTED);
                                            ly += 14.0;
                                        }
                                    });
                                });
                            }
                        });
                        cy += rh;
                    }
                });
            });
        });
    }
    next_y
}
