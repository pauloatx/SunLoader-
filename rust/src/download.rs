//! Download de MP3 (arquivo único) e playlists (ZIP em streaming).
use crate::error::{Error, Result};
use crate::suno::{self, Target, Track};
use reqwest::blocking::Client;
use std::fs::File;
use std::io::{Read, Write};
use std::sync::atomic::{AtomicBool, Ordering};
use std::path::{Path, PathBuf};
use zip::write::SimpleFileOptions;
use zip::{CompressionMethod, ZipWriter};

static CANCEL: AtomicBool = AtomicBool::new(false);

pub fn cancel() {
    CANCEL.store(true, Ordering::SeqCst);
}

pub type Progress<'a> = &'a mut dyn FnMut(usize, usize, &str);

fn sanitize(name: &str) -> String {
    let s: String = name
        .chars()
        .map(|c| if c.is_alphanumeric() || " -_().".contains(c) { c } else { '_' })
        .collect();
    let s: String = s.trim().trim_matches('.').chars().take(80).collect();
    if s.is_empty() { "suno".into() } else { s }
}

fn fetch_mp3(c: &Client, id: &str, out: &mut impl Write) -> Result<()> {
    let mut resp = c.get(suno::audio_url(id)).send()?.error_for_status()?;
    let mut buf = [0u8; 32 * 1024];
    loop {
        if CANCEL.load(Ordering::SeqCst) {
            return Err(Error::Cancelled);
        }
        let n = resp.read(&mut buf)?;
        if n == 0 {
            return Ok(());
        }
        out.write_all(&buf[..n])?;
    }
}

fn download_song(c: &Client, id: &str, dir: &Path, progress: Progress) -> Result<PathBuf> {
    let track = suno::song(c, id);
    progress(0, 1, &track.title);
    let path = dir.join(format!("{}.mp3", sanitize(&track.title)));
    let mut file = File::create(&path)?;
    if let Err(e) = fetch_mp3(c, id, &mut file) {
        drop(file);
        let _ = std::fs::remove_file(&path);
        return Err(e);
    }
    progress(1, 1, &track.title);
    Ok(path)
}

fn download_playlist(c: &Client, id: &str, dir: &Path, progress: Progress) -> Result<PathBuf> {
    let (name, tracks) = suno::playlist(c, id)?;
    let total = tracks.len();
    let path = dir.join(format!("{}.zip", sanitize(&name)));
    let mut zip = ZipWriter::new(File::create(&path)?);
    // MP3 já é comprimido: "Stored" é mais rápido e gasta menos bateria.
    let opts = SimpleFileOptions::default().compression_method(CompressionMethod::Stored);

    let mut saved = 0;
    for (i, Track { id, title }) in tracks.iter().enumerate() {
        progress(i, total, title);
        // Faixa com falha é ignorada; o ZIP continua válido.
        let mut buf = Vec::new();
        match fetch_mp3(c, id, &mut buf) {
            Ok(()) => {}
            Err(Error::Cancelled) => {
                drop(zip);
                let _ = std::fs::remove_file(&path);
                return Err(Error::Cancelled);
            }
            Err(_) => continue,
        }
        zip.start_file(format!("{:02} - {}.mp3", i + 1, sanitize(title)), opts)?;
        zip.write_all(&buf)?;
        saved += 1;
    }
    zip.finish()?;
    progress(total, total, "");
    if saved == 0 {
        let _ = std::fs::remove_file(&path);
        return Err(Error::NothingDownloaded);
    }
    Ok(path)
}

pub fn run(url: &str, dir: &Path, progress: Progress) -> Result<PathBuf> {
    CANCEL.store(false, Ordering::SeqCst);
    let client = suno::client()?;
    let target = suno::resolve(&client, url)?;
    match target {
        Target::Song(id) => download_song(&client, &id, dir, progress),
        Target::Playlist(id) => download_playlist(&client, &id, dir, progress),
        // Inalcançável: suno::resolve() já transforma Short em Song/Playlist
        // (ou erro); o braço existe só para o match ser exaustivo.
        Target::Short(_) => Err(Error::InvalidUrl),
    }
}
