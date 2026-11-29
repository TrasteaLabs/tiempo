package com.trastealabs.tiempo.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Escribe [text] en [file] sin dejarlo a medias: primero en `<nombre>.tmp`, que se lleva al disco (`sync`), y luego se
 * renombra encima (017, H7). Sin el `sync` (024), un apagón justo después del renombrado podía dejar el fichero vacío:
 * el renombrado llega al disco antes que el contenido.
 *
 * En Windows (las pruebas en el PC) el renombrado falla con `AccessDeniedException` mientras otro hilo tiene el destino
 * abierto para leerlo; dura milisegundos, así que se reintenta unas veces antes de rendirse. En Android no pasa nunca.
 */
internal object AtomicFile {
    private const val ATTEMPTS = 20
    private const val WAIT_MS = 10L

    fun write(file: File, text: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        try {
            FileOutputStream(tmp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            move(tmp, file)
        } catch (e: IOException) {
            tmp.delete()
            throw e
        }
    }

    private fun move(from: File, to: File) {
        var attempt = 1
        while (true) {
            try {
                Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                return
            } catch (e: AccessDeniedException) {
                if (attempt++ >= ATTEMPTS) throw e
                Thread.sleep(WAIT_MS)
            }
        }
    }
}
