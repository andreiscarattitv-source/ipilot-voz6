package com.example.ipilotvoz

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.*
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.ServiceCompat
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.LibVosk
import org.vosk.LogLevel
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.util.Locale

/** Escuta contínua e offline (Vosk): não reinicia, portanto não faz os bips do reconhecedor do Android. */
class VoiceService : Service(), RecognitionListener {
    private var model: Model? = null
    private var rec: Recognizer? = null
    private var speech: SpeechService? = null
    private var tts: TextToSpeech? = null
    private val h = Handler(Looper.getMainLooper())
    private var running = false
    private var pending = 0
    private val resume = Runnable { pending = 0; speech?.setPause(false) }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("voz", "Comando de voz", NotificationManager.IMPORTANCE_LOW))
        ServiceCompat.startForeground(this, 1, notif("Carregando reconhecimento de voz..."),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        if (!running) {
            running = true
            State.listening = true; State.changed()
            tts = TextToSpeech(this) { st ->
                if (st == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("pt", "BR")
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(u: String?) {}
                        override fun onDone(u: String?) { h.post { spoken() } }
                        @Deprecated("deprecated") override fun onError(u: String?) { h.post { spoken() } }
                        override fun onStop(u: String?, interrupted: Boolean) { h.post { spoken() } }
                    })
                }
            }
            val wake = Cfg.wake(this); val strict = Cfg.strict(this)
            Thread {
                try {
                    LibVosk.setLogLevel(LogLevel.WARNINGS)
                    val m = Model(ModelManager.dir(this).absolutePath)
                    val r = if (strict) Recognizer(m, 16000.0f, grammar(wake)) else Recognizer(m, 16000.0f)
                    val sp = SpeechService(r, 16000.0f)
                    h.post {
                        if (running) {
                            model = m; rec = r; speech = sp
                            sp.startListening(this)
                            nm.notify(1, notif("Ouvindo... diga \"piloto, direita 10\""))
                        } else { sp.shutdown(); r.close(); m.close() }
                    }
                } catch (e: Exception) {
                    h.post { State.last = "Erro ao iniciar voz: ${e.message}"; State.changed(); stopSelf() }
                }
            }.start()
        }
        return START_STICKY
    }

    private fun notif(text: String) = Notification.Builder(this, "voz")
        .setContentTitle("i-Pilot Voz").setContentText(text)
        .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).build()

    // ---- vocabulário restrito: só frases de comando (melhora muito com barulho de motor/vento)
    private fun words(n: Int): String {
        val tens = mapOf(2 to "vinte", 3 to "trinta", 4 to "quarenta", 5 to "cinquenta", 6 to "sessenta",
            7 to "setenta", 8 to "oitenta", 9 to "noventa")
        fun u(x: Int): String = when (x) {
            5 -> "cinco"
            10 -> "dez"
            15 -> "quinze"
            else -> tens[x / 10] + if (x % 10 == 5) " e cinco" else ""
        }
        return if (n < 100) u(n) else if (n == 100) "cem" else "cento e " + u(n - 100)
    }

    private fun grammar(wake: Boolean): String {
        val base = mutableListOf("aumentar velocidade", "diminuir velocidade", "reduzir velocidade", "âncora",
            "ligar hélice", "desligar hélice", "parar hélice", "ligar motor", "desligar motor", "parar motor", "travar rumo")
        for (n in listOf("um", "dois", "três", "quatro")) { base += "aumentar velocidade $n"; base += "diminuir velocidade $n" }
        for (d in 5..180 step 5) for (side in listOf("direita", "esquerda")) {
            base += "$side ${words(d)}"; base += "$side ${words(d)} graus"
        }
        val prefixes = if (wake) listOf("piloto ") else listOf("piloto ", "")
        val arr = JSONArray()
        for (p in prefixes) for (b in base) arr.put(p + b)
        arr.put("[unk]")
        return arr.toString()
    }

    // ---- resultado do reconhecimento
    private fun handle(hyp: String?) {
        val text = try { JSONObject(hyp ?: return).optString("text") } catch (e: Exception) { return }
        if (text.isBlank()) return
        val cmd = CommandParser.parse(text, Cfg.wake(this)) ?: return
        val msgs = IPilotAccessibilityService.instance?.execute(cmd) ?: listOf("Ative o serviço de acessibilidade")
        State.last = msgs.joinToString(", "); State.changed()
        getSystemService(NotificationManager::class.java).notify(1, notif("\"$text\" → ${State.last}"))
        say(msgs)
    }

    /** Fala o retorno e pausa o microfone enquanto fala, para o app não ouvir a própria voz. */
    private fun say(msgs: List<String>) {
        h.removeCallbacks(resume)
        speech?.setPause(true)
        msgs.forEach { m ->
            pending++
            val r = tts?.speak(m, TextToSpeech.QUEUE_ADD, null, "fb${System.nanoTime()}")
            if (r != TextToSpeech.SUCCESS) pending--
        }
        if (pending <= 0) h.postDelayed(resume, 300) else h.postDelayed(resume, 10000)
    }

    private fun spoken() {
        pending--
        if (pending <= 0) { h.removeCallbacks(resume); h.postDelayed(resume, 500) }
    }

    override fun onResult(hypothesis: String?) { handle(hypothesis) }
    override fun onFinalResult(hypothesis: String?) {}
    override fun onPartialResult(hypothesis: String?) {}
    override fun onError(e: Exception?) { State.last = "Erro de voz: ${e?.message}"; State.changed() }
    override fun onTimeout() {}

    override fun onDestroy() {
        running = false; State.listening = false; State.changed()
        h.removeCallbacksAndMessages(null)
        try { speech?.stop(); speech?.shutdown() } catch (_: Exception) {}
        try { rec?.close(); model?.close() } catch (_: Exception) {}
        tts?.shutdown()
        super.onDestroy()
    }
}
