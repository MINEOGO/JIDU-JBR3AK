#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ActionIcon {
    Restart,
    Dns,
    Archive,
    Terminal,
    Memory,
    Power,
    Lock,
    Key,
}

#[derive(Debug, Clone, Copy)]
pub struct ServiceOp {
    pub label: &'static str,
    pub icon: ActionIcon,
    pub color: u32,
    pub command: &'static str,
    pub danger: bool,
}

pub const COLOR_FIBER_BLUE: u32 = 0xFF2F81F7;
pub const COLOR_SIGNAL_CYAN: u32 = 0xFF38BDF8;
pub const COLOR_ROOT_GREEN: u32 = 0xFF22C55E;
pub const COLOR_WARM_AMBER: u32 = 0xFFF59E0B;
pub const COLOR_SYSTEM_RED: u32 = 0xFFEF4444;
pub const COLOR_INDIGO: u32 = 0xFF6366F1;
pub const COLOR_SLATE: u32 = 0xFF4B5563;

pub const SERVICE_OPS: [ServiceOp; 6] = [
    ServiceOp {
        label: "Restart SSH",
        icon: ActionIcon::Restart,
        color: COLOR_FIBER_BLUE,
        command: "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1",
        danger: false,
    },
    ServiceOp {
        label: "Restart DNS",
        icon: ActionIcon::Dns,
        color: COLOR_SIGNAL_CYAN,
        command: "/etc/init.d/dnsmasq restart 2>&1 && echo ok",
        danger: false,
    },
    ServiceOp {
        label: "Backup /etc",
        icon: ActionIcon::Archive,
        color: COLOR_WARM_AMBER,
        command: "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz",
        danger: false,
    },
    ServiceOp {
        label: "System Log",
        icon: ActionIcon::Terminal,
        color: COLOR_ROOT_GREEN,
        command: "logread 2>/dev/null | tail -n 60",
        danger: false,
    },
    ServiceOp {
        label: "Kernel Log",
        icon: ActionIcon::Memory,
        color: COLOR_INDIGO,
        command: "dmesg | tail -n 50",
        danger: false,
    },
    ServiceOp {
        label: "Reboot Router",
        icon: ActionIcon::Power,
        color: COLOR_SYSTEM_RED,
        command: "reboot",
        danger: true,
    },
];

pub const BOOT_SSH_ENABLE_COMMAND: &str = "if [ ! -x /etc/init.d/idu-ssh ]; then cat > /etc/init.d/idu-ssh <<'INIT'\n#!/bin/sh /etc/rc.common\nSTART=99\nSTOP=01\nstart() { passwd -d root >/dev/null 2>&1; (dropbear -B -R -p 0.0.0.0:22 || dropbear -R -p 0.0.0.0:22) >/dev/null 2>&1; return 0; }\nstop() { killall dropbear >/dev/null 2>&1; return 0; }\nreload() { start; }\nINIT\nchmod +x /etc/init.d/idu-ssh; fi; ln -sf ../init.d/idu-ssh /etc/rc.d/S99idu-ssh; ln -sf ../init.d/idu-ssh /etc/rc.d/K01idu-ssh; echo ON";

pub const BOOT_SSH_DISABLE_COMMAND: &str =
    "rm -f /etc/rc.d/S99idu-ssh /etc/rc.d/K01idu-ssh; echo OFF";

pub const BOOT_SSH_CHECK_COMMAND: &str =
    "[ -e /etc/rc.d/S99idu-ssh ] && echo ON || echo OFF";

pub fn boot_ssh_command(enable: bool) -> &'static str {
    if enable {
        BOOT_SSH_ENABLE_COMMAND
    } else {
        BOOT_SSH_DISABLE_COMMAND
    }
}

pub fn root_password_command(password: &str) -> String {
    let safe = password.replace('\'', "'\\''");
    format!("printf '%s\\n%s\\n' '{safe}' '{safe}' | passwd root 2>&1")
}

pub fn boot_state_from_output(output: &str) -> bool {
    let t = output.trim();
    t == "ON" || t.ends_with("ON")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn service_table_matches_original() {
        assert_eq!(SERVICE_OPS.len(), 6);
        assert_eq!(SERVICE_OPS[0].label, "Restart SSH");
        assert_eq!(SERVICE_OPS[2].command, "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz");
        assert!(SERVICE_OPS[5].danger);
        assert_eq!(SERVICE_OPS[5].command, "reboot");
    }

    #[test]
    fn boot_ssh_commands() {
        assert!(boot_ssh_command(true).contains("/etc/init.d/idu-ssh"));
        assert!(boot_ssh_command(true).ends_with("echo ON"));
        assert_eq!(boot_ssh_command(false), "rm -f /etc/rc.d/S99idu-ssh /etc/rc.d/K01idu-ssh; echo OFF");
        assert!(boot_state_from_output("ON\n"));
        assert!(boot_state_from_output("... ON"));
        assert!(!boot_state_from_output("OFF"));
    }

    #[test]
    fn root_password_quotes_single_quotes() {
        let cmd = root_password_command("it's");
        assert!(cmd.contains("'it'\\''s'"));
        assert!(cmd.starts_with("printf '%s\\n%s\\n'"));
    }
}
