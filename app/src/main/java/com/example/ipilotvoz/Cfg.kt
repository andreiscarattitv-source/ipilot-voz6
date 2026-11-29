package com.example.ipilotvoz

import android.content.Context
import android.content.Intent

/**
 * Botões do novo app Minn Kota i-Pilot e posição padrão (fração da tela), tirada do print enviado (720x1560).
 * Ajustável na calibração do app.
 */
enum class Btn(val dx: Float, val dy: Float, val label: String) {
    PLUS(0.500f, 0.397f, "Speed + (aumentar)"),
    MINUS(0.500f, 0.603f, "Speed − (diminuir)"),
    LEFT(0.278f, 0.500f, "Left (esquerda)"),
    RIGHT(0.722f, 0.500f, "Right (direita)"),
    PROP(0.500f, 0.500f, "Hélice (centro)"),
    ANCHOR(0.188f, 0.708f, "Spot-Lock (âncora)"),
    AUTOPILOT(0.396f, 0.708f, "AutoPilot (travar rumo)")
}

object Cfg {
    private fun p(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    // chaves "p5" = padrões novos da versão 5 (layout novo do app); ignoram calibrações antigas
    fun pos(c: Context, b: Btn) = p(c).getFloat("p5x_${b.name}", b.dx) to p(c).getFloat("p5y_${b.name}", b.dy)
    fun setPos(c: Context, b: Btn, x: Float, y: Float) =
        p(c).edit().putFloat("p5x_${b.name}", x).putFloat("p5y_${b.name}", y).apply()
    fun degPerTap(c: Context) = p(c).getInt("degTap", 5).coerceAtLeast(1)
    fun setDegPerTap(c: Context, v: Int) = p(c).edit().putInt("degTap", v).apply()
    fun wake(c: Context) = p(c).getBoolean("wake", true)
    fun setWake(c: Context, v: Boolean) = p(c).edit().putBoolean("wake", v).apply()
    fun tapAnchorOff(c: Context) = p(c).getBoolean("anchorOffTap", true)
    fun setTapAnchorOff(c: Context, v: Boolean) = p(c).edit().putBoolean("anchorOffTap", v).apply()
    fun dotSec(c: Context) = p(c).getInt("dotSec", 5).coerceIn(1, 30)
    fun setDotSec(c: Context, v: Int) = p(c).edit().putInt("dotSec", v).apply()
    fun dotDx(c: Context) = p(c).getInt("dotDx", 0)
    fun dotDy(c: Context) = p(c).getInt("dotDy", 0)
    fun setDotOffset(c: Context, dx: Int, dy: Int) = p(c).edit().putInt("dotDx", dx).putInt("dotDy", dy).apply()
    fun strict(c: Context) = p(c).getBoolean("strict", true)
    fun setStrict(c: Context, v: Boolean) = p(c).edit().putBoolean("strict", v).apply()
    /** App controlado: "" = ainda não definido, "-" = não verificar, senão o nome do pacote. */
    fun target(c: Context) = p(c).getString("target5", "")!!
    fun setTarget(c: Context, v: String) = p(c).edit().putString("target5", v).apply()
    fun findMinnKota(c: Context): String? {
        val pm = c.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        fun name(r: android.content.pm.ResolveInfo) = r.loadLabel(pm).toString().lowercase()
        return (apps.firstOrNull { name(it).contains("minn kota") || name(it).contains("minnkota") }
            ?: apps.firstOrNull { name(it).contains("i-pilot") || name(it).contains("ipilot") })?.activityInfo?.packageName
    }
    /** Devolve o app alvo; se ainda não definido, tenta achar o Minn Kota instalado e grava. */
    fun effectiveTarget(c: Context): String {
        var t = target(c)
        if (t.isEmpty()) { t = findMinnKota(c) ?: ""; if (t.isNotEmpty()) setTarget(c, t) }
        return t
    }
    /** Lista vazia = não verifica qual app está em primeiro plano. */
    fun pkgHints(c: Context): List<String> =
        p(c).getString("pkg5", "pilot,minnkota,minkota,johnson,humminbird")!!.lowercase().split(",").map { it.trim() }.filter { it.isNotEmpty() }
    fun setPkgHints(c: Context, v: String) = p(c).edit().putString("pkg5", v).apply()
}
