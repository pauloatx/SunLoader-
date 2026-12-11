use thiserror::Error;

pub type Result<T> = std::result::Result<T, Error>;

#[derive(Debug, Error)]
pub enum Error {
    #[error("Link inválido. Use um link de música ou playlist do Suno.")]
    InvalidUrl,
    #[error("Falha de rede: {0}")]
    Http(#[from] reqwest::Error),
    #[error("Falha ao gravar arquivo: {0}")]
    Io(#[from] std::io::Error),
    #[error("Falha ao criar o ZIP: {0}")]
    Zip(#[from] zip::result::ZipError),
    #[error("Resposta inesperada do Suno.")]
    BadResponse,
    #[error("Download cancelado.")]
    Cancelled,
    #[error("Nenhuma música pôde ser baixada.")]
    NothingDownloaded,
}
