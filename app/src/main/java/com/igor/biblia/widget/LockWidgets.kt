package com.igor.biblia.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.LocaleSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.SizeF
import android.widget.RemoteViews
import com.igor.biblia.R
import java.util.Locale
import com.igor.biblia.data.Daily
import com.igor.biblia.data.Hyphenator
import com.igor.biblia.data.PlanStats
import com.igor.biblia.data.TextFit
import com.igor.biblia.data.Translations
import com.igor.biblia.data.UserDb

/**
 * Widgets da tela de bloqueio/AOD do One UI 7+. Só existem os tamanhos que o seletor do teclado
 * aceita: 1x1 (tiny) e 2x1 (small). Todos monocromáticos — o sistema desenha o fundo.
 */
abstract class LockProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle?) =
        update(context, manager, intArrayOf(id))

    abstract fun update(context: Context, manager: AppWidgetManager, ids: IntArray)

    protected fun isEnglish(context: Context) =
        Translations.byId(Daily.prefs(context).getString("translation", "livre") ?: "livre").english

    protected inline fun <T> withUserDb(context: Context, block: (UserDb) -> T): T {
        val db = UserDb(context.applicationContext)
        try { return block(db) } finally { runCatching { db.close() } }
    }


    /** Título menor/mais claro + corpo; o AutoSize do TextView ajusta o conjunto. */
    protected fun twoLine(label: String, main: String): CharSequence {
        val full = "$label\n${Hyphenator.pt(main)}"
        val sp = SpannableString(full)
        sp.setSpan(RelativeSizeSpan(0.75f), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(ForegroundColorSpan(0xB3FFFFFF.toInt()), 0, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(LocaleSpan(Locale.forLanguageTag("pt-BR")), 0, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sp
    }


    protected fun justify(rv: RemoteViews, id: Int = R.id.lock_text) {
        rv.setInt(id, "setJustificationMode", 1 /* INTER_WORD */)
        rv.setInt(id, "setHyphenationFrequency", 2 /* FULL */)
        rv.setInt(id, "setBreakStrategy", 1 /* HIGH_QUALITY */)
    }

    protected fun cellSize(options: Bundle?, fallbackW: Float, fallbackH: Float): Pair<Float, Float> {
        val sizes: List<SizeF>? = if (options == null) null else if (Build.VERSION.SDK_INT >= 33) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            @Suppress("DEPRECATION")
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
        if (!sizes.isNullOrEmpty()) return sizes.minOf { it.width } to sizes.minOf { it.height }
        val w = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val h = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        return (if (w > 0) w.toFloat() else fallbackW) to (if (h > 0) h.toFloat() else fallbackH)
    }
}

/** 1x1: cruz + referência do versículo escolhido. */
class LockVerse1x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = Daily.forLock(context)
        val ref = v.shortLabel(isEnglish(context))
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_1x1)
            rv.setTextViewText(R.id.lock_ref, ref)
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.openIntent(context, v.ref, 101))
            manager.updateAppWidget(id, rv)
        }
    }
}

/** 2x1: versículo COMPLETO. AutoSize 7–13sp, texto justificado; só pagina se nem 7sp couber. */
class LockVerse2x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = Daily.forLock(context)
        val ref = v.shortLabel(isEnglish(context))
        ids.forEach { id ->
            // O tamanho real da letra fica a cargo do AutoSize do TextView (limites reais da pílula).
            // Só paginamos se uma estimativa generosa disser que nem com 7sp o texto inteiro cabe.
            val (w, h) = cellSize(manager.getAppWidgetOptions(id), 154f, 68f)
            val textW = (minOf(w, 154f) - 44f).coerceAtLeast(80f)
            val textH = (minOf(h, 70f) - 16f).coerceAtLeast(28f)
            val fit = TextFit.fitFull(
                v.text, ref, textW, textH,
                startSp = 14f, minSp = 7f,
                fontScale = context.resources.configuration.fontScale,
                lineMult = 1.15f, charWidth = 0.48f,
            )
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_2x1)
            rv.removeAllViews(R.id.lock_flipper)
            fit.pages.forEachIndexed { i, page ->
                val pv = RemoteViews(context.packageName, R.layout.widget_lock_page)
                val suf = fit.suffixes[i]
                val body = page.removeSuffix(suf)
                pv.setTextViewText(R.id.lock_text, style(Hyphenator.pt(body) + suf, suf))
                justify(pv)
                rv.addView(R.id.lock_flipper, pv)
            }
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.openIntent(context, v.ref, 102))
            manager.updateAppWidget(id, rv)
        }
    }

    private fun style(full: String, suffix: String): CharSequence {
        if (!full.endsWith(suffix) || suffix.isEmpty()) {
            val sp = SpannableString(full)
            sp.setSpan(LocaleSpan(Locale.forLanguageTag("pt-BR")), 0, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            return sp
        }
        val start = full.length - suffix.length
        val sp = SpannableString(full)
        sp.setSpan(RelativeSizeSpan(0.85f), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(StyleSpan(Typeface.NORMAL), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(ForegroundColorSpan(0x8AFFFFFF.toInt()), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(LocaleSpan(Locale.forLanguageTag("pt-BR")), 0, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sp
    }
}

/** 1x1: anel de progresso do plano atual + sequência. */
class LockPlan1x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val (act, streak) = withUserDb(context) { PlanStats.active(context, it) to PlanStats.streak(it) }
        val pct = act?.let { (it.done * 100f / it.plan.days).coerceIn(0f, 100f) } ?: 0f
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_plan1x1)
            rv.setImageViewBitmap(R.id.lock_ring, ring(pct / 100f))
            rv.setTextViewText(R.id.lock_pct, if (act == null) "—" else "${pct.toInt()}%")
            rv.setTextViewText(R.id.lock_streak, streak.toString())
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.routeIntent(context, act?.let { "plano/${it.plan.id}" } ?: "planos", 301))
            manager.updateAppWidget(id, rv)
        }
    }

    private fun ring(frac: Float): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val stroke = 13f
        val rect = RectF(stroke, stroke, size - stroke, size - stroke)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        p.color = 0x55FFFFFF
        c.drawArc(rect, 0f, 360f, false, p)
        if (frac > 0.005f) { p.color = 0xFFFFFFFF.toInt(); c.drawArc(rect, -90f, 360f * frac, false, p) }
        return bmp
    }
}

/** 1x1: chama + dias seguidos lendo. */
class LockStreak1x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val streak = withUserDb(context) { PlanStats.streak(it) }
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_streak1x1)
            rv.setTextViewText(R.id.lock_num, streak.toString())
            rv.setTextViewText(R.id.lock_unit, if (streak == 1) "dia" else "dias")
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.routeIntent(context, "planos", 302))
            manager.updateAppWidget(id, rv)
        }
    }
}

/** 2x1: leitura de hoje do plano atual (ex.: "Gn 1–3"). */
class LockPlanToday2x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val en = isEnglish(context)
        val act = withUserDb(context) { PlanStats.active(context, it) }
        val label: String
        val main: String
        if (act == null) {
            label = "Plano de leitura"; main = "Escolher um plano"
        } else if (act.doneToday) {
            label = "${act.plan.name} · Dia ${act.day}"; main = "Leitura de hoje feita"
        } else {
            label = "${act.plan.name} · Dia ${act.day}"
            main = act.plan.readings.firstOrNull { it.day == act.day }?.let { PlanStats.readingLabel(it, en) } ?: "Abrir plano"
        }
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_plantoday2x1)
            rv.setTextViewText(R.id.lock_text, twoLine(label, main))
            justify(rv)
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.routeIntent(context, act?.let { "plano/${it.plan.id}" } ?: "planos", 303))
            manager.updateAppWidget(id, rv)
        }
    }
}

/** 2x1: próximo pedido de oração em aberto. */
class LockPrayer2x1 : LockProvider() {
    override fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val open = withUserDb(context) { db -> db.prayers().filter { !it.answered } }
        val label = if (open.isEmpty()) "Oração" else "Oração · ${open.size} em aberto"
        val main = open.firstOrNull()?.text?.trim()?.replace(Regex("\\s+"), " ") ?: "Toque para adicionar um pedido"
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, R.layout.widget_lock_prayer2x1)
            rv.setTextViewText(R.id.lock_text, twoLine(label, main))
            justify(rv)
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.routeIntent(context, "oracoes", 304))
            manager.updateAppWidget(id, rv)
        }
    }
}

object LockWidgets {
    fun updateAll(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        fun ids(c: Class<*>) = m.getAppWidgetIds(ComponentName(ctx, c))
        runCatching { LockVerse1x1().update(ctx, m, ids(LockVerse1x1::class.java)) }
        runCatching { LockVerse2x1().update(ctx, m, ids(LockVerse2x1::class.java)) }
        runCatching { LockPlan1x1().update(ctx, m, ids(LockPlan1x1::class.java)) }
        runCatching { LockStreak1x1().update(ctx, m, ids(LockStreak1x1::class.java)) }
        runCatching { LockPlanToday2x1().update(ctx, m, ids(LockPlanToday2x1::class.java)) }
        runCatching { LockPrayer2x1().update(ctx, m, ids(LockPrayer2x1::class.java)) }
    }
}
