package com.sunloader.core

fun interface ProgressListener {
    fun onProgress(done: Int, total: Int, name: String)
}

object NativeBridge {
    init { System.loadLibrary("sunloader_core") }

    /** Bloqueante: chame fora da main thread. Retorna o caminho do arquivo gerado. */
    @JvmStatic
    external fun download(url: String, outDir: String, listener: ProgressListener): String

    /** Interrompe o download em andamento (thread-safe). */
    @JvmStatic
    external fun cancel()
}
