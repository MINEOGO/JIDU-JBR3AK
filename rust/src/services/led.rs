use crate::models::{led_command_for, quantize_argb, Argb};
use crate::ssh::{SshClient, SshError};

#[derive(Debug, Clone)]
pub enum LedOutcome {
    Ok { command: String, output: String },
    Failed { command: String, message: String },
}

impl LedOutcome {
    pub fn lines(&self) -> Vec<String> {
        match self {
            LedOutcome::Ok { command, output } => {
                let mut v = vec![format!("[led] {command}")];
                if output.is_empty() {
                    v.push("[led] ok".to_string());
                } else {
                    v.push(format!("[led] {}", output.trim()));
                }
                v
            }
            LedOutcome::Failed { command, message } => {
                vec![format!("[led] {command}"), format!("[led] failed :: {message}")]
            }
        }
    }

    pub fn ok(&self) -> bool {
        matches!(self, LedOutcome::Ok { .. })
    }
}

pub async fn apply_led_color(client: &SshClient, argb: Argb) -> LedOutcome {
    let command = led_command_for(argb);
    match client.exec(&command).await {
        Ok(output) => LedOutcome::Ok { command, output },
        Err(e) => LedOutcome::Failed {
            command,
            message: e.message(),
        },
    }
}

pub fn quantized_led(argb: Argb) -> Argb {
    quantize_argb(argb)
}

pub async fn exec_raw(client: &SshClient, command: &str) -> Result<String, SshError> {
    client.exec(command).await
}
