package com.example.ipilotvoz

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : Activity() {
    private val BG = 0xFFF2F4F8.toInt()
    private val CARD = Color.WHITE
    private val INK = 0xFF1B1F2A.toInt()
    private val MUTED = 0xFF6B7280.toInt()
    private val PRIMARY = 0xFF1E6FEB.toInt()
    private val GREEN = 0xFF16A34A.toInt()
    private val RED = 0xFFE5484D.toInt()

    private lateinit var content: LinearLayout
    private lateinit var startBtn: Button
    private lateinit var modelBtn: Button
    private lateinit var tStatus: TextView
    private lateinit var tLast: TextView
    private lateinit var tModel: TextView
    private lateinit var tMic: TextView
    private lateinit var tAcc: TextView
    private lateinit var tPkg: TextView
    private lateinit var swProp: Switch
    private lateinit var swAnchor: Switch
    private lateinit var fDeg: EditText
    private lateinit var fDot: EditText
    private lateinit var fDx: EditText
    private lateinit var fDy: EditText
    private val calib = mutableMapOf<Btn, Pair<EditText, EditText>>()
    private var syncing = false
    private var progressText: String? = null

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    /** Aceita vírgula ou ponto decimal (no Android em português o teclado/format usa vírgula). */
    private fun String.num() = trim().replace(',', '.').toFloatOrNull()
    private fun fmt(v: Float) = String.format(Locale.US, "%.1f", v)

    private fun rounded(color: Int, r: Int = 14, stroke: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(r).toFloat(); setColor(color); if (stroke != 0) setStroke(dp(1), stroke)
    }

    private fun label(t: String, size: Float = 15f, color: Int = INK, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun LinearLayout.put(v: View, top: Int = 8) {
        addView(v, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }

    private fun card(title: String, sub: String? = null): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(CARD, 20)
            elevation = dp(2).toFloat(); setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        c.addView(label(title, 17f, INK, true))
        if (sub != null) c.addView(label(sub, 13f, MUTED).apply { setPadding(0, dp(2), 0, dp(4)) })
        content.addView(c, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        return c
    }

    private fun paint(b: Button, color: Int, filled: Boolean) {
        b.setTextColor(if (filled) Color.WHITE else color)
        val base = rounded(if (filled) color else Color.TRANSPARENT, 14, if (filled) 0 else color)
        b.background = RippleDrawable(ColorStateList.valueOf(0x33000000), base, null)
    }

    private fun button(t: String, filled: Boolean = true, small: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; textSize = if (small) 14f else 15f; typeface = Typeface.DEFAULT_BOLD
        stateListAnimator = null; minimumHeight = dp(if (small) 40 else 48); minHeight = dp(if (small) 40 else 48)
        minimumWidth = 0; minWidth = 0
        paint(this, PRIMARY, filled); setOnClickListener { onClick() }
    }

    private fun field(v: String, num: Boolean = true, signed: Boolean = false) = EditText(this).apply {
        setText(v); textSize = 15f; setTextColor(INK); setSingleLine()
        background = rounded(0xFFF6F7FB.toInt(), 12, 0xFFD5DAE3.toInt())
        setPadding(dp(14), dp(10), dp(14), dp(10))
        if (num) inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or
            (if (signed) InputType.TYPE_NUMBER_FLAG_SIGNED else 0)
    }

    private fun sw(t: String, on: Boolean, l: (Boolean) -> Unit) = Switch(this).apply {
        text = t; textSize = 15f; setTextColor(INK); setPadding(0, dp(8), 0, dp(8))
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(st, intArrayOf(PRIMARY, 0xFFF3F4F6.toInt()))
        trackTintList = ColorStateList(st, intArrayOf(0x661E6FEB, 0xFFCBD1DB.toInt()))
        isChecked = on
        setOnCheckedChangeListener { _, v -> l(v) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(24), dp(16), dp(24)) }
        content.addView(label("i-Pilot Voz", 30f, INK, true))
        content.addView(label("Controle por voz do motor Minn Kota", 14f, MUTED).apply { setPadding(0, dp(2), 0, dp(18)) })

        // Escuta
        val c1 = card("Escuta por voz")
        tStatus = label("", 20f, INK, true); c1.put(tStatus, 6)
        tLast = label("", 13f, MUTED); c1.put(tLast, 2)
        startBtn = button("Iniciar escuta") { toggleListening() }; c1.put(startBtn, 14)
        c1.put(label("Diga: \"piloto, aumentar velocidade\" • \"piloto, diminuir velocidade\" • \"piloto, âncora\" • " +
            "\"piloto, direita 10\" • \"piloto, esquerda 25 graus\" • \"piloto, ligar hélice\" • \"piloto, desligar hélice\"", 12f, MUTED), 12)

        // Modelo offline
        val c0 = card("Reconhecimento de voz offline", "Sem bips e sem internet depois de baixar o modelo em português (~31 MB, uma vez).")
        tModel = label("", 14f, INK); c0.put(tModel, 6)
        modelBtn = button("Baixar modelo de voz", false) { downloadModel() }; c0.put(modelBtn, 12)

        // Estado do motor
        val c2 = card("Estado do motor", "Informe o estado real para o app não inverter ligado/desligado.")
        swProp = sw("Hélice ligada", false) { v -> if (!syncing) { State.propOn = v; State.changed() } }
        swAnchor = sw("Âncora ativa", false) { v -> if (!syncing) { State.anchorOn = v; State.changed() } }
        c2.put(swProp, 4); c2.put(swAnchor, 0)

        // Permissões
        val c3 = card("Permissões")
        tMic = label("", 14f, INK); tAcc = label("", 14f, INK)
        c3.put(tMic, 6); c3.put(tAcc, 4)
        c3.put(button("Permitir microfone e notificações", false) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS"), 1)
        }, 12)
        c3.put(button("Ativar acessibilidade", false) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, 8)

        // Ajustes
        val c4 = card("Ajustes", "Mudanças em palavra \"piloto\" e vocabulário valem ao reiniciar a escuta.")
        c4.put(sw("Exigir a palavra \"piloto\" antes do comando", Cfg.wake(this)) { Cfg.setWake(this, it) }, 4)
        c4.put(sw("Vocabulário restrito (só reconhece os comandos; melhor com ruído)", Cfg.strict(this)) { Cfg.setStrict(this, it) }, 0)
        c4.put(sw("Tocar no botão âncora ao desativá-la (desligue se o i-Pilot já desativa sozinho)", Cfg.tapAnchorOff(this)) { Cfg.setTapAnchorOff(this, it) }, 0)
        c4.put(label("Graus por toque na seta do i-Pilot", 13f, MUTED), 12)
        fDeg = field(Cfg.degPerTap(this).toString()); c4.put(fDeg, 4)
        c4.put(label("Segundos do ponto verde na tela", 13f, MUTED), 12)
        fDot = field(Cfg.dotSec(this).toString()); c4.put(fDot, 4)
        c4.put(label("Ajuste fino do ponto verde — horizontal (px; negativo = esquerda)", 13f, MUTED), 12)
        fDx = field(Cfg.dotDx(this).toString(), signed = true); c4.put(fDx, 4)
        c4.put(label("Ajuste fino do ponto verde — vertical (px; negativo = sobe)", 13f, MUTED), 12)
        fDy = field(Cfg.dotDy(this).toString(), signed = true); c4.put(fDy, 4)
        c4.put(label("App controlado (Minn Kota)", 13f, MUTED), 12)
        tPkg = label("", 13f, INK); c4.put(tPkg, 4)
        c4.put(button("Escolher app Minn Kota", false) { pickApp() }, 8)

        // Calibração
        val c5 = card("Calibração dos botões",
            "Posição em % da tela (X, Y). Use as setas para mover 0,5% por toque (salva na hora). \"Testar\" toca 5 s depois: troque para o i-Pilot e veja o ponto verde.")
        Btn.values().forEach { bt ->
            val (x, y) = Cfg.pos(this, bt)
            val ex = field(fmt(x * 100)); val ey = field(fmt(y * 100))
            calib[bt] = ex to ey
            c5.put(label(bt.label, 14f, INK, true), 14)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(ex, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
            row.addView(ey, LinearLayout.LayoutParams(0, -2, 1f))
            c5.put(row, 4)
            val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun nb(t: String, dx: Float, dy: Float) = row2.addView(button(t, false, true) { nudge(bt, dx, dy) },
                LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(6) })
            nb("◀", -0.5f, 0f); nb("▶", 0.5f, 0f); nb("▲", 0f, -0.5f); nb("▼", 0f, 0.5f)
            row2.addView(button("Testar", true, true) {
                save()
                Toast.makeText(this, "Troque para o i-Pilot (5 s)", Toast.LENGTH_SHORT).show()
                Handler(Looper.getMainLooper()).postDelayed({ IPilotAccessibilityService.instance?.repeatTap(bt, 1) }, 5000)
            }, LinearLayout.LayoutParams(0, -2, 1.8f))
            c5.put(row2, 6)
        }

        content.addView(button("Salvar configurações") { save(true) }, LinearLayout.LayoutParams(-1, -2))
        setContentView(ScrollView(this).apply { setBackgroundColor(BG); isFillViewport = true; addView(content) })
    }

    private fun nudge(bt: Btn, dx: Float, dy: Float) {
        val e = calib[bt] ?: return
        val cur = Cfg.pos(this, bt)
        val x = ((e.first.text.toString().num() ?: (cur.first * 100)) + dx).coerceIn(0f, 100f)
        val y = ((e.second.text.toString().num() ?: (cur.second * 100)) + dy).coerceIn(0f, 100f)
        e.first.setText(fmt(x)); e.second.setText(fmt(y))
        Cfg.setPos(this, bt, x / 100f, y / 100f)
    }

    private fun save(showResult: Boolean = false) {
        val bad = mutableListOf<String>()
        fDeg.text.toString().trim().toIntOrNull()?.let { Cfg.setDegPerTap(this, it) } ?: bad.add("graus por toque")
        fDot.text.toString().trim().toIntOrNull()?.let { Cfg.setDotSec(this, it) } ?: bad.add("segundos do ponto")
        val dx = fDx.text.toString().num()?.toInt(); val dy = fDy.text.toString().num()?.toInt()
        if (dx != null && dy != null) Cfg.setDotOffset(this, dx, dy) else bad.add("ajuste fino do ponto")
        calib.forEach { (bt, e) ->
            val x = e.first.text.toString().num(); val y = e.second.text.toString().num()
            if (x != null && y != null) Cfg.setPos(this, bt, x.coerceIn(0f, 100f) / 100f, y.coerceIn(0f, 100f) / 100f)
            else bad.add(bt.label)
        }
        if (showResult) Toast.makeText(this,
            if (bad.isEmpty()) "Configurações salvas" else "Valor inválido em: ${bad.joinToString(", ")}", Toast.LENGTH_LONG).show()
    }

    private fun appLabel(pkg: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    private fun pickApp() {
        val pm = packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
            .distinctBy { it.second }
            .sortedWith(compareBy({ n -> !(n.first.lowercase().let { it.contains("minn") || it.contains("pilot") }) }, { it.first.lowercase() }))
        android.app.AlertDialog.Builder(this).setTitle("Escolha o app Minn Kota")
            .setItems(apps.map { "${it.first}\n${it.second}" }.toTypedArray()) { _, w -> Cfg.setTarget(this, apps[w].second); refresh() }
            .setNeutralButton("Não verificar") { _, _ -> Cfg.setTarget(this, "-"); refresh() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun downloadModel() {
        if (ModelManager.downloading) return
        modelBtn.isEnabled = false
        ModelManager.download(this, { p -> progressText = p; refresh() }) { ok, err ->
            progressText = if (ok) null else "Falha no download: $err"
            modelBtn.isEnabled = true; refresh()
        }
    }

    private fun toggleListening() {
        if (State.listening) { stopService(Intent(this, VoiceService::class.java)); return }
        if (!ModelManager.installed(this)) {
            Toast.makeText(this, "Baixe o modelo de voz primeiro", Toast.LENGTH_LONG).show(); return
        }
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS"), 1)
            return
        }
        if (IPilotAccessibilityService.instance == null)
            Toast.makeText(this, "Ative a acessibilidade antes de usar", Toast.LENGTH_LONG).show()
        save()
        ContextCompat.startForegroundService(this, Intent(this, VoiceService::class.java))
    }

    private fun refresh() {
        tStatus.text = if (State.listening) "● Ouvindo" else "Parado"
        tStatus.setTextColor(if (State.listening) GREEN else MUTED)
        tLast.text = "Último comando: ${State.last}"
        startBtn.text = if (State.listening) "Parar escuta" else "Iniciar escuta"
        paint(startBtn, if (State.listening) RED else PRIMARY, true)
        val inst = ModelManager.installed(this)
        tModel.text = progressText ?: if (inst) "● Modelo de voz instalado" else "● Modelo de voz não instalado"
        tModel.setTextColor(if (progressText != null) INK else if (inst) GREEN else RED)
        modelBtn.visibility = if (inst) View.GONE else View.VISIBLE
        syncing = true
        swProp.isChecked = State.propOn == true
        swProp.text = if (State.propOn == null) "Hélice ligada (estado desconhecido)" else "Hélice ligada"
        swAnchor.isChecked = State.anchorOn
        syncing = false
        val micOk = checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        tMic.text = if (micOk) "● Microfone: permitido" else "● Microfone: sem permissão"
        tMic.setTextColor(if (micOk) GREEN else RED)
        val accOk = IPilotAccessibilityService.instance != null
        tAcc.text = if (accOk) "● Acessibilidade: ativa" else "● Acessibilidade: desativada"
        tAcc.setTextColor(if (accOk) GREEN else RED)
        val t = Cfg.target(this)
        val tl = when {
            t == "-" -> "não verificar"
            t.isEmpty() -> "não encontrado (sem verificação)"
            else -> "${appLabel(t)} ($t)"
        }
        tPkg.text = "App controlado: $tl\nÚltimo app detectado: ${State.lastPkg.ifEmpty { "—" }}"
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) { refresh() }
    override fun onResume() { super.onResume(); Cfg.effectiveTarget(this); State.listener = { refresh() }; refresh() }
    override fun onPause() { save(); State.listener = null; super.onPause() }
}
