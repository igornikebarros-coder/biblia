package com.igor.biblia.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.color.ColorProvider
import androidx.glance.layout.*
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.igor.biblia.R
import com.igor.biblia.data.Daily
import com.igor.biblia.data.Translations
import com.igor.biblia.data.DailyVerse
import com.igor.biblia.data.TextFit
import com.igor.biblia.ui.Accent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Widgets “Versículo do dia” no estilo One UI: 2x2, 4x2 e 4x4, cantos arredondados, cor de destaque e opção translúcida. */
abstract class VerseWidget(private val kind: Int) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val v = withContext(Dispatchers.IO) { Daily.today(context) }
        val p = Daily.prefs(context)
        val accent = Accent.byName(p.getString("accent", null))
        val translucent = p.getBoolean("widgetTranslucent", false)
        val english = Translations.byId(p.getString("translation", "livre") ?: "livre").english
        val intent = android.content.Intent(context, com.igor.biblia.MainActivity::class.java).apply {
            action = "com.igor.biblia.ABRIR_VERSICULO"
            putExtra("book", v.ref.book); putExtra("chapter", v.ref.chapter); putExtra("verse", v.ref.from)
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fontScale = context.resources.configuration.fontScale
        provideContent { Body(v, accent, translucent, kind, intent, fontScale, english) }
    }

    @Composable
    private fun Body(v: DailyVerse, accent: Accent, translucent: Boolean, kind: Int, intent: android.content.Intent, fontScale: Float, english: Boolean) {
        val a = if (translucent) 0.62f else 1f
        val bg = ColorProvider(day = Color(0xFFFFFFFF).copy(alpha = a), night = Color(0xFF1C1C1E).copy(alpha = a))
        val fg = ColorProvider(day = Color(0xFF16181D), night = Color(0xFFF2F2F5))
        val sub = ColorProvider(day = Color(0xFF5E6168), night = Color(0xFFB4B6BD))
        val acc = ColorProvider(day = accent.seed, night = accent.light)
        val size = LocalSize.current
        val minW = when (kind) { 0 -> 110f; 1 -> 250f; else -> 250f }
        val minH = when (kind) { 0 -> 110f; 1 -> 110f; else -> 250f }
        val width = size.width.value.coerceAtLeast(minW)
        val height = size.height.value.coerceAtLeast(minH)
        val startSp = when (kind) { 0 -> 13f; 1 -> 15f; else -> 19f }
        val padH = 32f
        val chrome = 14f * 2 + 22f + (if (kind == 2) 14f else 6f) + 16f
        val display = "“${v.text}”"
        val fit = TextFit.layout(display, width - padH, (height - chrome).coerceAtLeast(24f), startSp, minSp = 9.5f, fontScale = fontScale)
        Column(
            GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(bg).padding(horizontal = 16.dp, vertical = 14.dp)
                .clickable(actionStartActivity(intent))
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
                Text("✝", style = TextStyle(color = acc, fontSize = 13.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.width(6.dp))
                Text(if (kind == 0) "Hoje" else "Versículo do dia", style = TextStyle(color = acc, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.height(if (kind == 2) 14.dp else 6.dp))
            Text(fit.text, maxLines = fit.maxLines, modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = fg, fontSize = fit.sizeSp.sp, fontStyle = if (kind == 2) FontStyle.Italic else FontStyle.Normal))
            Text(if (kind == 0) v.shortLabel(english) else v.label(english), maxLines = 1,
                style = TextStyle(color = sub, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        }
    }
}

class SmallVerseWidget : VerseWidget(0)
class MediumVerseWidget : VerseWidget(1)
class LargeVerseWidget : VerseWidget(2)

class SmallVerseReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SmallVerseWidget() }
class MediumVerseReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumVerseWidget() }
class LargeVerseReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = LargeVerseWidget() }

/** Widgets da tela de bloqueio/AOD do One UI 7+ (1x1 e 2x1, monocromáticos — o fundo é desenhado pelo sistema). */
open class LockVerseProvider(private val wide: Boolean) : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: android.os.Bundle?) =
        update(context, manager, intArrayOf(id))

    fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val v = Daily.forLock(context)
        val en = Translations.byId(Daily.prefs(context).getString("translation", "livre") ?: "livre").english
        val ref = v.shortLabel(en)
        ids.forEach { id ->
            val rv = RemoteViews(context.packageName, if (wide) R.layout.widget_lock_2x1 else R.layout.widget_lock_1x1)
            if (wide) {
                // O One UI recorta/inseta a pílula mais do que o tamanho informado.
                // Assumimos no máximo 150dp de largura, descontamos o padding (14+14)
                // e ainda 15% de folga na quebra de linha. Texto alinhado ao início.
                val (w, h) = cellSize(manager.getAppWidgetOptions(id), 150f, 64f)
                val assumedW = minOf(w, 150f)
                val assumedH = minOf(h, 70f)
                val textW = ((assumedW - 28f) * 0.85f).coerceAtLeast(72f)
                val textH = (assumedH - 18f).coerceAtLeast(28f)
                val suffix = " — $ref"
                val fit = TextFit.layoutWithSuffix(
                    v.text, suffix, textW, textH,
                    startSp = 13f, minSp = 11f,
                    fontScale = context.resources.configuration.fontScale,
                    lineMult = 1.1f, charWidth = 0.52f, maxLinesCap = 3,
                )
                rv.setTextViewText(R.id.lock_text, styleLockText(fit.text, suffix, fit.sizeSp))
                rv.setTextViewTextSize(R.id.lock_text, TypedValue.COMPLEX_UNIT_SP, fit.sizeSp)
                rv.setInt(R.id.lock_text, "setMaxLines", fit.maxLines.coerceAtMost(3))
            } else {
                rv.setTextViewText(R.id.lock_ref, ref)
            }
            rv.setOnClickPendingIntent(R.id.lock_root, Daily.openIntent(context, v.ref, if (wide) 102 else 101))
            manager.updateAppWidget(id, rv)
        }
    }


    private fun styleLockText(full: String, suffix: String, verseSp: Float): CharSequence {
        if (!full.endsWith(suffix) || suffix.isEmpty()) return full
        val start = full.length - suffix.length
        val sp = SpannableString(full)
        val refSp = (verseSp * 0.85f).coerceAtLeast(9f)
        sp.setSpan(AbsoluteSizeSpan(refSp.toInt(), true), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(StyleSpan(Typeface.NORMAL), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(ForegroundColorSpan(0x8AFFFFFF.toInt()), start, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sp
    }

    private fun cellSize(options: Bundle?, fallbackW: Float, fallbackH: Float): Pair<Float, Float> {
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
class LockVerse1x1 : LockVerseProvider(false)
class LockVerse2x1 : LockVerseProvider(true)

object Widgets {
    suspend fun updateAll(ctx: Context) {
        SmallVerseWidget().updateAll(ctx); MediumVerseWidget().updateAll(ctx); LargeVerseWidget().updateAll(ctx)
        val m = AppWidgetManager.getInstance(ctx)
        LockVerse1x1().update(ctx, m, m.getAppWidgetIds(ComponentName(ctx, LockVerse1x1::class.java)))
        LockVerse2x1().update(ctx, m, m.getAppWidgetIds(ComponentName(ctx, LockVerse2x1::class.java)))
    }
}
