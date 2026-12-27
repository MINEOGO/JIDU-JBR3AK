use crate::models::VerifyInfo;
use russh::client::{self, Handle};
use russh::ChannelMsg;
use std::sync::Arc;
use std::time::{Duration, Instant};

pub const SSH_PORT: u16 = 22;
pub const CONNECT_TIMEOUT: Duration = Duration::from_secs(8);
pub const EXEC_TIMEOUT: Duration = Duration::from_secs(6);

#[derive(Debug, Clone)]
pub enum SshError {
    Connect(String),
    Auth(String),
    Io(String),
    Timeout(&'static str),
    Protocol(String),
}

impl SshError {
    pub fn message(&self) -> String {
        match self {
            SshError::Connect(m) => format!("ssh connect failed: {m}"),
            SshError::Auth(m) => format!("ssh auth failed: {m}"),
            SshError::Io(m) => format!("ssh io error: {m}"),
            SshError::Timeout(what) => format!("ssh timeout during {what}"),
            SshError::Protocol(m) => format!("ssh protocol error: {m}"),
        }
    }

    pub fn is_auth(&self) -> bool {
        match self {
            SshError::Auth(_) => true,
            _ => crate::models::is_auth_err(&self.message()),
        }
    }
}

impl std::fmt::Display for SshError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.message())
    }
}

impl std::error::Error for SshError {}

struct AcceptAnyKey;

impl client::Handler for AcceptAnyKey {
    type Error = russh::Error;

    async fn check_server_key(
        &mut self,
        _server_public_key: &russh::keys::ssh_key::PublicKey,
    ) -> Result<bool, Self::Error> {
        Ok(true)
    }
}

#[derive(Debug, Clone)]
pub struct SshClient {
    pub host: String,
    pub port: u16,
    pub user: String,
    pub password: String,
}

impl SshClient {
    pub fn new(host: impl Into<String>, password: impl Into<String>) -> Self {
        Self {
            host: host.into(),
            port: SSH_PORT,
            user: "root".to_string(),
            password: password.into(),
        }
    }

    pub fn with_port(mut self, port: u16) -> Self {
        self.port = port;
        self
    }

    async fn authenticate(&self, handle: &mut Handle<AcceptAnyKey>) -> Result<(), SshError> {
        if self.password.is_empty() {
            if let Ok(res) = tokio::time::timeout(CONNECT_TIMEOUT, handle.authenticate_none(self.user.clone())).await {
                if let Ok(r) = res {
                    if r.success() {
                        return Ok(());
                    }
                }
            }
        }
        let pw_res = tokio::time::timeout(
            CONNECT_TIMEOUT,
            handle.authenticate_password(self.user.clone(), self.password.clone()),
        )
        .await
        .map_err(|_| SshError::Timeout("auth"))?
        .map_err(|e| SshError::Auth(e.to_string()))?;
        if pw_res.success() {
            return Ok(());
        }
        if let Ok(Ok(mut ki)) = tokio::time::timeout(
            CONNECT_TIMEOUT,
            handle.authenticate_keyboard_interactive_start(self.user.clone(), None),
        )
        .await
        {
            for _ in 0..4 {
                match ki {
                    russh::client::KeyboardInteractiveAuthResponse::Success => return Ok(()),
                    russh::client::KeyboardInteractiveAuthResponse::InfoRequest { prompts, .. } => {
                        let answers = vec![self.password.clone(); prompts.len()];
                        match tokio::time::timeout(
                            CONNECT_TIMEOUT,
                            handle.authenticate_keyboard_interactive_respond(answers),
                        )
                        .await
                        {
                            Ok(Ok(next)) => ki = next,
                            _ => break,
                        }
                    }
                    russh::client::KeyboardInteractiveAuthResponse::Failure { .. } => break,
                }
            }
        }
        Err(SshError::Auth("password rejected".to_string()))
    }

    pub async fn exec(&self, command: &str) -> Result<String, SshError> {
        let started = Instant::now();
        let config = Arc::new(client::Config {
            inactivity_timeout: Some(Duration::from_secs(30)),
            nodelay: true,
            ..Default::default()
        });
        let addr = (self.host.as_str(), self.port);
        let mut handle: Handle<AcceptAnyKey> =
            tokio::time::timeout(CONNECT_TIMEOUT, client::connect(config, addr, AcceptAnyKey))
                .await
                .map_err(|_| SshError::Timeout("connect"))?
                .map_err(|e| SshError::Connect(e.to_string()))?;

        self.authenticate(&mut handle).await?;

        let mut channel = handle
            .channel_open_session()
            .await
            .map_err(|e| SshError::Protocol(e.to_string()))?;
        channel
            .exec(true, command.as_bytes().to_vec())
            .await
            .map_err(|e| SshError::Protocol(e.to_string()))?;

        let remaining = EXEC_TIMEOUT.saturating_sub(started.elapsed());
        let mut output: Vec<u8> = Vec::new();
        let deadline = tokio::time::Instant::now() + remaining.max(Duration::from_millis(250));
        loop {
            let msg = tokio::time::timeout_at(deadline, channel.wait()).await;
            match msg {
                Err(_) => {
                    let _ = handle.disconnect(russh::Disconnect::ByApplication, "", "en").await;
                    if output.is_empty() {
                        return Err(SshError::Timeout("exec"));
                    }
                    break;
                }
                Ok(None) => break,
                Ok(Some(ChannelMsg::Data { data })) => output.extend_from_slice(&data),
                Ok(Some(ChannelMsg::ExtendedData { data, .. })) => {
                    output.extend_from_slice(&data)
                }
                Ok(Some(ChannelMsg::Eof)) | Ok(Some(ChannelMsg::Close)) => break,
                Ok(Some(_)) => {}
            }
        }
        let _ = handle.disconnect(russh::Disconnect::ByApplication, "", "en").await;
        Ok(String::from_utf8_lossy(&output).into_owned())
    }

    pub async fn verify_root(&self) -> Result<(VerifyInfo, String), SshError> {
        let started = Instant::now();
        let raw = self
            .exec("id -u; echo '::'; cat /tmp/sysinfo/model 2>/dev/null || uname -m")
            .await?;
        let rtt_ms = started.elapsed().as_millis().max(1) as u64;
        let trimmed = raw.trim();
        let mut parts = trimmed.splitn(2, "::");
        let uid = parts.next().unwrap_or("").trim().to_string();
        let model = parts
            .next()
            .unwrap_or("")
            .trim()
            .replace("Qualcomm Technologies, Inc. ", "")
            .replace("Qualcomm Technologies ", "");
        let model = if model.is_empty() {
            "JIDU Router".to_string()
        } else {
            model
        };
        Ok((VerifyInfo { uid, model, rtt_ms }, raw))
    }
}

pub async fn port_open(host: &str, port: u16, timeout: Duration) -> bool {
    match tokio::time::timeout(timeout, tokio::net::TcpStream::connect((host, port))).await {
        Ok(Ok(stream)) => {
            drop(stream);
            true
        }
        _ => false,
    }
}

pub async fn ssh_port_open(host: &str) -> bool {
    port_open(host, SSH_PORT, Duration::from_millis(1200)).await
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn timeout_errors_are_labelled() {
        let e = SshError::Timeout("connect");
        assert!(e.message().contains("timeout"));
        assert!(!e.is_auth());
        assert!(SshError::Auth("password rejected".into()).is_auth());
    }

    #[tokio::test]
    async fn closed_local_port_reports_closed() {
        assert!(!port_open("127.0.0.1", 1, Duration::from_millis(150)).await);
    }
}
