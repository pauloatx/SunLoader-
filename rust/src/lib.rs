//! SunLoader core — ponte JNI fina; toda a lógica fica em módulos testáveis.
mod download;
mod error;
mod suno;

use jni::objects::{JClass, JObject, JString, JValue};
use jni::sys::jstring;
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::Path;

fn run(env: &mut JNIEnv, url: &JString, dir: &JString, listener: &JObject) -> Result<String, String> {
    let url: String = env.get_string(url).map_err(|e| e.to_string())?.into();
    let dir: String = env.get_string(dir).map_err(|e| e.to_string())?.into();

    let mut notify = |done: usize, total: usize, name: &str| {
        if let Ok(n) = env.new_string(name) {
            let _ = env.call_method(
                listener,
                "onProgress",
                "(IILjava/lang/String;)V",
                &[JValue::Int(done as i32), JValue::Int(total as i32), JValue::Object(&n)],
            );
        }
    };
    let path = download::run(&url, Path::new(&dir), &mut notify).map_err(|e| e.to_string())?;
    Ok(path.to_string_lossy().into_owned())
}

#[no_mangle]
pub extern "system" fn Java_com_sunloader_core_NativeBridge_download(
    mut env: JNIEnv,
    _class: JClass,
    url: JString,
    out_dir: JString,
    listener: JObject,
) -> jstring {
    let result = catch_unwind(AssertUnwindSafe(|| run(&mut env, &url, &out_dir, &listener)))
        .unwrap_or_else(|_| Err("Erro interno inesperado.".into()));
    match result {
        Ok(path) => env.new_string(path).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut()),
        Err(msg) => {
            let _ = env.throw_new("java/lang/RuntimeException", msg);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_sunloader_core_NativeBridge_cancel(_env: JNIEnv, _class: JClass) {
    download::cancel();
}

#[cfg(test)]
mod tests {
    use crate::suno::{parse, Target};

    #[test]
    fn parses_song_and_playlist() {
        let id = "123e4567-e89b-12d3-a456-426614174000";
        assert!(matches!(parse(&format!("https://suno.com/song/{id}")), Ok(Target::Song(_))));
        assert!(matches!(parse(&format!("https://suno.com/playlist/{id}?x=1")), Ok(Target::Playlist(_))));
        assert!(parse("http://evil.com/song/x").is_err());
        assert!(parse(&format!("https://suno.com.evil.com/song/{id}")).is_err());
        assert!(parse(&format!("https://suno.com@evil.com/song/{id}")).is_err());
    }

    #[test]
    fn parses_short_and_shared_text() {
        assert!(matches!(parse("https://suno.com/s/AbC123xyz"), Ok(Target::Short(_))));
        let id = "123e4567-e89b-12d3-a456-426614174000";
        let shared = format!("Ouça minha música https://suno.com/song/{id} no Suno!");
        assert!(matches!(parse(&shared), Ok(Target::Song(_))));
    }
}
