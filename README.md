# SunLoader

Baixa músicas (MP3) e playlists (ZIP) do Suno. Aceita links de música, playlist e curtos (`suno.com/s/...`). O download roda em serviço em primeiro plano (notificação com progresso e botão Cancelar) e continua com a tela apagada.

**Kotlin + Jetpack Compose** (UI) · **Rust** (rede, download, ZIP via JNI) · `minSdk 21` (Android 5.0+) · `targetSdk 35`

## Compilação automática via GitHub Actions

O projeto já inclui as bibliotecas nativas compiladas (`libsunloader_core.so` para `arm64-v8a`, `armeabi-v7a` e `x86_64`) e o workflow configurado em `.github/workflows/build-apk.yml`.

1. Extraia o conteúdo deste pacote na **raiz** do seu repositório GitHub (de forma que `.github/`, `app/`, `rust/` e `build.gradle.kts` fiquem no diretório principal).
2. Faça `git push` para a branch `main` ou `master` (ou acesse **Actions > Build Android APK > Run workflow**).
   - O workflow também oferece a opção `rebuild_rust` (`true`/`false`) caso você altere o código em `rust/` e queira recompilar as `.so` na nuvem.
3. Ao concluir, baixe o artefato **`SunLoader-debug`** (pronto para instalar direto no Android) ou **`SunLoader-release`**.

## Estrutura do Projeto
- `.github/workflows/build-apk.yml` — Pipeline CI para gerar os APKs Debug e Release
- `rust/` — Core em Rust (`suno.rs`, `download.rs`, `lib.rs`, `error.rs`)
- `app/` — Aplicativo Android (Jetpack Compose, `DownloadService`, `NativeBridge`, `jniLibs/`)
