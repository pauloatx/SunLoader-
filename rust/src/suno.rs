//! Acesso ao Suno: interpreta links (inclusive curtos) e lista faixas.
use crate::error::{Error, Result};
use reqwest::blocking::Client;
use reqwest::redirect::Policy;
use serde_json::Value;
use std::time::Duration;

const API: &str = "https://studio-api.prod.suno.com/api";
const MAX_PAGES: u32 = 50;

pub enum Target {
    Song(String),
    Playlist(String),
    /// Link curto `suno.com/s/<código>`; precisa ser resolvido por redirecionamento.
    Short(String),
}

pub struct Track {
    pub id: String,
    pub title: String,
}

/// Só aceita suno.com / suno.ai (e subdomínios); bloqueia `suno.com@evil.com`, portas etc.
fn host_ok(host: &str) -> bool {
    host.chars().all(|c| c.is_ascii_alphanumeric() || c == '.' || c == '-')
        && ["suno.com", "suno.ai"]
            .iter()
            .any(|d| host == *d || host.ends_with(&format!(".{d}")))
}

pub fn client() -> Result<Client> {
    Ok(Client::builder()
        .user_agent("SunLoader/1.0")
        .connect_timeout(Duration::from_secs(15))
        .timeout(Duration::from_secs(120))
        // Redirecionamentos só dentro do domínio do Suno.
        .redirect(Policy::custom(|a| {
            let ok = a.previous().len() < 5 && a.url().scheme() == "https"
                && a.url().host_str().map_or(false, host_ok);
            if ok { a.follow() } else { a.stop() }
        }))
        .build()?)
}

fn valid_uuid(id: &str) -> Option<String> {
    let ok = id.len() == 36
        && id.matches('-').count() == 4
        && id.chars().all(|c| c.is_ascii_hexdigit() || c == '-');
    ok.then(|| id.to_ascii_lowercase())
}

fn valid_code(code: &str) -> Option<String> {
    let ok = (1..=32).contains(&code.len()) && code.chars().all(|c| c.is_ascii_alphanumeric());
    ok.then(|| code.to_owned())
}

/// Aceita o link puro ou um texto compartilhado que contenha o link.
pub fn parse(input: &str) -> Result<Target> {
    let start = input.find("https://").ok_or(Error::InvalidUrl)?;
    let url = input[start..].split_whitespace().next().ok_or(Error::InvalidUrl)?;
    let rest = &url["https://".len()..];
    let (host, path) = rest.split_once('/').ok_or(Error::InvalidUrl)?;
    if !host_ok(host) {
        return Err(Error::InvalidUrl);
    }
    let path = path.split(['?', '#']).next().unwrap_or("");
    let segs: Vec<&str> = path.split('/').collect();
    for w in segs.windows(2) {
        let found = match w[0] {
            "song" => valid_uuid(w[1]).map(Target::Song),
            "playlist" => valid_uuid(w[1]).map(Target::Playlist),
            "s" => valid_code(w[1]).map(Target::Short),
            _ => continue,
        };
        return found.ok_or(Error::InvalidUrl);
    }
    Err(Error::InvalidUrl)
}

/// Resolve links curtos seguindo o redirecionamento até a URL final.
pub fn resolve(c: &Client, input: &str) -> Result<Target> {
    match parse(input)? {
        Target::Short(code) => {
            let resp = c.get(format!("https://suno.com/s/{code}")).send()?.error_for_status()?;
            match parse(resp.url().as_str())? {
                Target::Short(_) => Err(Error::InvalidUrl),
                t => Ok(t),
            }
        }
        t => Ok(t),
    }
}

pub fn audio_url(id: &str) -> String {
    format!("https://cdn1.suno.ai/{id}.mp3")
}

fn get_json(c: &Client, url: &str) -> Result<Value> {
    Ok(c.get(url).send()?.error_for_status()?.json()?)
}

pub fn song(c: &Client, id: &str) -> Track {
    let title = get_json(c, &format!("{API}/clip/{id}"))
        .ok()
        .and_then(|v| v["title"].as_str().map(str::to_owned))
        .filter(|t| !t.trim().is_empty())
        .unwrap_or_else(|| id.to_owned());
    Track { id: id.to_owned(), title }
}

pub fn playlist(c: &Client, id: &str) -> Result<(String, Vec<Track>)> {
    let mut name = String::from("playlist");
    let mut tracks = Vec::new();
    for page in 1..=MAX_PAGES {
        let v = get_json(c, &format!("{API}/playlist/{id}/?page={page}"))?;
        if page == 1 {
            if let Some(n) = v["name"].as_str().filter(|n| !n.trim().is_empty()) {
                name = n.to_owned();
            }
        }
        let clips = v["playlist_clips"].as_array().ok_or(Error::BadResponse)?;
        if clips.is_empty() {
            break;
        }
        for item in clips {
            let clip = &item["clip"];
            if let Some(cid) = clip["id"].as_str().and_then(valid_uuid) {
                let title = clip["title"].as_str().unwrap_or(&cid).to_owned();
                tracks.push(Track { id: cid, title });
            }
        }
    }
    Ok((name, tracks))
}
