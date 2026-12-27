use super::connection::{code_of, ok, str_of, RouterClient, RouterError};
use serde_json::{json, Value};

pub fn split_token(tok: &str) -> (String, Option<String>) {
    match tok.split_once('-') {
        Some((token, cookie)) => (token.to_string(), Some(cookie.to_string())),
        None => (tok.to_string(), None),
    }
}

impl RouterClient {

    pub async fn connect(&mut self) -> Result<(), RouterError> {
        self.call("preLogin", None).await?;
        let login = self
            .call(
                "login",
                Some(json!({"username": "admin", "password": self.pass})),
            )
            .await?;
        let code = code_of(&login);
        let mut post: Option<Value> = None;

        if ok(&login) {
            let tok = login
                .get("results")
                .map(|r| str_of(r, "token"))
                .unwrap_or_default();
            if tok.contains('-') {
                let (token, cookie) = split_token(&tok);
                self.token = Some(token);
                if let Some(c) = cookie {
                    self.cookie = Some(c);
                }
            } else if !tok.is_empty() {
                self.token = Some(tok);
            }
        } else if code == "ERR_LOGIN_DUPLICATE_ADMIN" {
            (self.sink)("  [auth] taking over sitting admin session");
            let held = login.get("results").cloned().unwrap_or(Value::Null);
            let held_tok = str_of(&held, "token");
            let logged_id = str_of(&held, "loggedId");
            if held_tok.is_empty() || logged_id.is_empty() {
                return Err(RouterError::Login(format!("admin session held: {code}")));
            }
            let (token, cookie) = split_token(&held_tok);
            self.token = Some(token);
            if let Some(c) = cookie {
                self.cookie = Some(c);
            }
            let auth_header = format!("Bearer {}", self.token.clone().unwrap_or_default());
            post = Some(
                self.call(
                    "postLogin",
                    Some(json!({"loggedId": logged_id, "authHeader": auth_header})),
                )
                .await?,
            );
        } else {
            let msg = str_of(&login, "message");
            return Err(RouterError::Login(format!("login failed: {code} {msg}")));
        }

        if self.token.as_deref().unwrap_or("").is_empty() {
            return Err(RouterError::Login("login gave no session token".into()));
        }

        let post = match post {
            Some(p) => p,
            None => self.call("postLogin", None).await?,
        };
        let post_code = code_of(&post);
        if post_code == "ERR_POSTLOGIN_FACTORY_RESET" {
            return Err(RouterError::Login("factory wizard not completed".into()));
        }
        if !ok(&post) {
            return Err(RouterError::Login(format!("postLogin failed: {post_code}")));
        }
        (self.sink)("  [auth] session ready");
        Ok(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn splits_token_cookie_pair() {
        assert_eq!(
            split_token("abc123-def456-ghi"),
            ("abc123".to_string(), Some("def456-ghi".to_string()))
        );
        assert_eq!(split_token("abc123"), ("abc123".to_string(), None));
        assert_eq!(split_token(""), ("".to_string(), None));
    }
}
