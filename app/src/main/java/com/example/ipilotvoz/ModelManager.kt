package com.example.ipilotvoz

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/** Baixa (uma única vez) e instala o modelo de voz offline em português do Vosk. */
object ModelManager {
    const val NAME = "vosk-model-small-pt-0.3"
    private const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-pt-0.3.zip"
    @Volatile var downloading = false

    fun dir(c: Context) = File(c.filesDir, NAME)
    fun installed(c: Context) = File(dir(c), ".ok").exists()

    fun download(ctx: Context, progress: (String) -> Unit, done: (Boolean, String?) -> Unit) {
        if (downloading) return
        downloading = true
        val app = ctx.applicationContext
        val h = Handler(Looper.getMainLooper())
        Thread {
            try {
                val zip = File(app.cacheDir, "model.zip")
                val conn = URL(MODEL_URL).openConnection() as HttpURLConnection
                conn.connectTimeout = 15000; conn.readTimeout = 30000
                if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong
                conn.inputStream.use { inp ->
                    FileOutputStream(zip).use { out ->
                        val buf = ByteArray(64 * 1024); var read = 0L; var last = -1
                        while (true) {
                            val n = inp.read(buf); if (n < 0) break
                            out.write(buf, 0, n); read += n
                            val pct = if (total > 0) (read * 100 / total).toInt() else -1
                            if (pct != last) { last = pct
                                h.post { progress(if (pct >= 0) "Baixando… $pct%" else "Baixando… ${read / 1048576} MB") } }
                        }
                    }
                }
                h.post { progress("Extraindo…") }
                val tmp = File(app.filesDir, "model_tmp"); tmp.deleteRecursively(); tmp.mkdirs()
                ZipInputStream(FileInputStream(zip)).use { zin ->
                    var e = zin.nextEntry
                    while (e != null) {
                        val f = File(tmp, e.name)
                        if (!f.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) throw SecurityException("zip inválido")
                        if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); FileOutputStream(f).use { zin.copyTo(it) } }
                        e = zin.nextEntry
                    }
                }
                zip.delete()
                val src = tmp.listFiles()?.firstOrNull { it.isDirectory } ?: throw IllegalStateException("modelo vazio")
                dir(app).deleteRecursively()
                if (!src.renameTo(dir(app))) throw IllegalStateException("falha ao mover o modelo")
                tmp.deleteRecursively()
                File(dir(app), ".ok").writeText("ok")
                downloading = false
                h.post { done(true, null) }
            } catch (e: Exception) {
                downloading = false
                h.post { done(false, e.message ?: e.toString()) }
            }
        }.start()
    }
}
