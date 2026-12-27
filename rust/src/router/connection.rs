use crate::models::normalize_base_url;
use serde_json::{json, Value};
use std::sync::Arc;
use std::time::Duration;

pub type LineSink = Arc<dyn Fn(&str) + Send + Sync>;

#[derive(Debug, Clone)]
pub enum RouterError {
    BadUrl(String),
    Http(String),
    Protocol(String),
    Login(String),
    Json(String),
}

impl RouterError {
    pub fn message(&self) -> String {
        match self {
            RouterError::BadUrl(m) => m.clone(),
            RouterError::Http(m) => m.clone(),
            RouterError::Protocol(m) => m.clone(),
            RouterError::Login(m) => m.clone(),
            RouterError::Json(m) => m.clone(),
        }
    }
}

impl std::fmt::Display for RouterError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.write_str(&self.message())
    }
}

impl std::error::Error for RouterError {}

#[derive(Clone)]
pub struct RouterClient {
    pub base: String,
    pub host: String,
    pub pass: String,
    pub token: Option<String>,
    pub cookie: Option<String>,
    http: reqwest::Client,
    pub sink: LineSink,
}

impl std::fmt::Debug for RouterClient {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("RouterClient")
            .field("base", &self.base)
            .field("host", &self.host)
            .field("has_token", &self.token.is_some())
            .field("has_cookie", &self.cookie.is_some())
            .finish()
    }
}

impl RouterClient {
    pub fn new(base: &str, pass: &str, sink: LineSink) -> Result<Self, RouterError> {
        let base = normalize_base_url(base).map_err(RouterError::BadUrl)?;
        let url = reqwest::Url::parse(&base).map_err(|_| RouterError::BadUrl("bad router url".into()))?;
        let host = url
            .host_str()
            .filter(|h| !h.is_empty())
            .ok_or_else(|| RouterError::BadUrl("bad router url".into()))?
            .to_string();
        let pass = if pass.is_empty() { "Jiocentrum".to_string() } else { pass.to_string() };

        let http = reqwest::Client::builder()
            .danger_accept_invalid_certs(true)
            .danger_accept_invalid_hostnames(true)
            .connect_timeout(Duration::from_millis(9000))
            .timeout(Duration::from_millis(16000))
            .no_proxy()
            .build()
            .map_err(|e| RouterError::Http(e.to_string()))?;
        Ok(Self {
            base,
            host,
            pass,
            token: None,
            cookie: None,
            http,
            sink,
        })
    }

    fn emit(&self, line: &str) {
        (self.sink)(line);
    }

    pub async fn call(&mut self, method: &str, params: Option<Value>) -> Result<Value, RouterError> {
        let mut req = self.http.post(format!("{}/WCGI", self.base));
        req = req
            .header("Content-Type", "application/json")
            .header("Connection", "close");
        match &self.token {
            Some(t) if !t.is_empty() => {
                req = req.header("Authorization", format!("Bearer {t}"));
            }
            None => self.emit("  [auth] bearer not set yet"),
            _ => {}
        }
        if let Some(c) = &self.cookie {
            if !c.is_empty() {
                req = req.header("Cookie", format!("sysauth={c}"));
            }
        }
        let id = format!("{:08x}", rand::random::<u32>());
        let body = json!({
            "id": id,
            "method": method,
            "params": params.unwrap_or_else(|| json!({})),
        });
        let resp = req
            .body(body.to_string())
            .send()
            .await
            .map_err(|e| RouterError::Http(format!("{method}: {e}")))?;
        let set_cookie = resp
            .headers()
            .get(reqwest::header::SET_COOKIE)
            .and_then(|v| v.to_str().ok())
            .map(|s| s.to_string());
        let text = resp.text().await.map_err(|e| RouterError::Http(e.to_string()))?;
        if let Some(raw) = set_cookie {
            if let Some(start) = raw.find("sysauth=") {
                let rest = &raw[start + 8..];
                let end = rest.find(';').unwrap_or(rest.len());
                let val = rest[..end].to_string();
                if !val.is_empty() {
                    self.cookie = Some(val);
                }
            }
        }
        if text.trim().is_empty() {
            return Err(RouterError::Protocol(format!("{method} returned an empty reply")));
        }
        let cut: String = text.chars().take(240).collect();
        self.emit(&format!("  << {method} :: {cut}"));
        serde_json::from_str(&text).map_err(|e| RouterError::Json(format!("{method}: {e}")))
    }
}

pub fn ok(r: &Value) -> bool {
    if r.get("status").and_then(|v| v.as_str()) == Some("OK") {
        return true;
    }
    r.get("code")
        .and_then(|v| v.as_str())
        .map(|c| c.starts_with("OK_"))
        .unwrap_or(false)
}

pub fn code_of(r: &Value) -> String {
    r.get("code").and_then(|v| v.as_str()).unwrap_or("").to_string()
}

pub fn str_of(r: &Value, key: &str) -> String {
    match r.get(key) {
        Some(Value::String(s)) => s.clone(),
        Some(Value::Number(n)) => n.to_string(),
        Some(Value::Bool(b)) => b.to_string(),
        _ => String::new(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;

    #[test]
    fn ok_matches_original_rules() {
        assert!(ok(&json!({"status": "OK"})));
        assert!(ok(&json!({"code": "OK_LOGIN"})));
        assert!(!ok(&json!({"status": "ERR", "code": "ERR_LOGIN"})));
        assert!(!ok(&json!({})));
    }

    #[test]
    fn client_normalises_base_url() {
        let sink: LineSink = Arc::new(|_| {});
        let c = RouterClient::new("192.168.31.1/", "pw", sink).unwrap();
        assert_eq!(c.base, "https://192.168.31.1");
        assert_eq!(c.host, "192.168.31.1");
        assert_eq!(c.pass, "pw");
        let d = RouterClient::new("", "", Arc::new(|_| {})).unwrap();
        assert_eq!(d.pass, "Jiocentrum");
    }

    #[tokio::test]
    async fn call_against_closed_port_is_an_error() {
        let sink: LineSink = Arc::new(|_| {});
        let mut c = RouterClient::new("127.0.0.1:1", "pw", sink).unwrap();

        let res = tokio::time::timeout(std::time::Duration::from_secs(12), c.call("preLogin", None)).await;
        assert!(matches!(res, Ok(Err(_)) | Err(_)));
    }
}
