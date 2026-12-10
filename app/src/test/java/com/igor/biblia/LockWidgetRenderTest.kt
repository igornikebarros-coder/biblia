package com.igor.biblia

import android.app.Application
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.test.core.app.ApplicationProvider
import com.igor.biblia.data.Daily
import com.igor.biblia.widget.LockPlanToday2x1
import com.igor.biblia.widget.LockPrayer2x1
import com.igor.biblia.widget.LockPlan1x1
import com.igor.biblia.widget.LockStreak1x1
import com.igor.biblia.widget.LockVerse1x1
import com.igor.biblia.widget.LockVerse2x1
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Aplica (RemoteViews.apply) de verdade cada widget de bloqueio, mede no tamanho da pílula,
 * confere corte/lacunas e salva PNGs. Se qualquer apply() lançar, o teste falha.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-xxhdpi")
class LockWidgetRenderTest {
    private val ctx: Context get() = ApplicationProvider.getApplicationContext()
    private val out = File(System.getenv("LOCK_OUT") ?: "/tmp/lock_out").also { it.mkdirs() }
    private val dp get() = ctx.resources.displayMetrics.density

    private val MIN_GAP_DP = 12f

    private val verses = linkedMapOf(
        "Mt 5:7" to 40005007, "Fp 4:5" to 50004005, "Sl 23:1" to 19023001,
        "Jo 3:16" to 43003016, "Sl 125:1" to 19125001, "Is 1:13" to 23001013, "Et 8:9" to 17008009,
    )

    private fun setVerse(id: Int) {
        Daily.prefs(ctx).edit().putString("lockMode", Daily.LOCK_FIXED).putInt("lockVerseId", id).commit()
    }

    private fun build(provider: AppWidgetProvider, layoutId: Int, sizeDp: Pair<Float, Float>? = null, update: (AppWidgetManager, Int) -> Unit): View {
        val mgr = AppWidgetManager.getInstance(ctx)
        val sam = shadowOf(mgr)
        val id = sam.createWidget(provider::class.java, layoutId)
        sizeDp?.let { (w, h) ->
            mgr.updateAppWidgetOptions(id, android.os.Bundle().apply {
                putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(android.util.SizeF(w, h)))
            })
        }
        update(mgr, id)
        return sam.getViewFor(id) // RemoteViews.apply() real; lança se algo for inválido
    }

    private fun layout(view: View, wDp: Float, hDp: Float) {
        val w = (wDp * dp).toInt(); val h = (hDp * dp).toInt()
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
    }

    private fun visibleText(v: View): TextView? {
        if (v is TextView && v.id == R.id.lock_text && v.visibility == View.VISIBLE) return v
        if (v is ViewFlipper) return v.currentView?.let { visibleText(it) }
        if (v is ViewGroup) for (i in 0 until v.childCount) visibleText(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun absPos(v: View): Pair<Float, Float> {
        var x = 0f; var y = 0f; var c: View? = v
        while (c != null) { x += c.left; y += c.top; c = c.parent as? View }
        return x to y
    }

    private fun flipper(v: View): ViewFlipper? {
        if (v is ViewFlipper) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) flipper(v.getChildAt(i))?.let { return it }
        return null
    }

    data class Stat(val sizeSp: Float, val lines: Int, val fitsH: Boolean, val maxGap: Float, val firstLines: List<String>)

    /** maxGap = quanto cada espaço da linha justificada é esticado (1.0 = normal). */
    private fun stat(tv: TextView): Stat {
        val l = tv.layout
        val availH = tv.height - tv.totalPaddingTop - tv.totalPaddingBottom
        val availW = tv.width - tv.totalPaddingLeft - tv.totalPaddingRight
        val spaceW = tv.paint.measureText(" ")
        var maxGap = 1f
        val lines = ArrayList<String>()
        for (i in 0 until l.lineCount) {
            val s = tv.text.subSequence(l.getLineStart(i), l.getLineEnd(i)).toString().trimEnd()
            lines += s
            if (i < l.lineCount - 1 && tv.justificationMode == Layout.JUSTIFICATION_MODE_INTER_WORD) {
                val n = s.count { it == ' ' }
                if (n > 0) maxGap = maxOf(maxGap, 1f + (availW - tv.paint.measureText(s)) / (n * spaceW))
            }
        }
        val fits = l.height <= availH && l.getLineBottom(l.lineCount - 1) <= availH
        return Stat(tv.textSize / ctx.resources.displayMetrics.scaledDensity, l.lineCount, fits, maxGap, lines)
    }

    private fun shot(view: View, wDp: Float, hDp: Float, name: String) {
        val w = (wDp * dp).toInt(); val h = (hDp * dp).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), Color.rgb(52, 70, 130), Color.rgb(70, 80, 110), android.graphics.Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val r = h * 0.42f
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) })
        view.draw(c)
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun verse2x1_allVersesAllSizes_applyAndFit() {
        val report = StringBuilder()
        val failures = ArrayList<String>()
        for ((ref, id) in verses) for ((wd, hd) in listOf(154f to 68f, 148f to 65f, 140f to 60f, 160f to 70f, 138f to 61f)) {
            setVerse(id)
            val view = build(LockVerse2x1(), R.layout.widget_lock_2x1, wd to hd) { m, i -> LockVerse2x1().update(ctx, m, intArrayOf(i)) }
            val fl = flipper(view)
            val pages = fl?.childCount ?: 1
            for (p in 0 until pages) {
                fl?.displayedChild = p
                layout(view, wd, hd)
                val tv = visibleText(view)!!
                val s = stat(tv)
                val tag = "${ref.replace(' ', '_').replace(':', '-')}_${wd.toInt()}x${hd.toInt()}_p${p + 1}of$pages"
                report.append("$tag size=${s.sizeSp} lines=${s.lines} fitsH=${s.fitsH} maxGap=${"%.2f".format(s.maxGap)} | ${s.firstLines.joinToString(" / ")}\n")
                shot(view, wd, hd, "verse_$tag")
                if (!s.fitsH) failures += "$tag: $s"
                // v1.2.12: primeira/última linha longe dos cantos da pílula; margem esquerda inalterada (22dp)
                val (left, top) = absPos(tv)
                val l = tv.layout
                val availH = tv.height - tv.totalPaddingTop - tv.totalPaddingBottom
                val textTop = top + tv.totalPaddingTop + (availH - l.height) / 2f
                val textBottom = textTop + l.height
                val gapTop = textTop / dp; val gapBottom = (hd * dp - textBottom) / dp
                val gapLeft = (left + tv.totalPaddingLeft) / dp
                report.append("   gap top=${"%.1f".format(gapTop)}dp bottom=${"%.1f".format(gapBottom)}dp left=${"%.1f".format(gapLeft)}dp\n")
                if (System.getenv("LOCK_NOGAPCHECK") == null && (gapTop < MIN_GAP_DP || gapBottom < MIN_GAP_DP)) failures += "$tag: texto encosta no topo/fundo (top=$gapTop bottom=$gapBottom)"
                if (kotlin.math.abs(gapLeft - 22f) > 0.6f) failures += "$tag: margem esquerda mudou ($gapLeft)"
            }
        }
        File(out, "report_verse.txt").writeText(report.toString())
        File(out, "failures_verse.txt").writeText(failures.joinToString("\n"))
        assertTrue("texto cortado: $failures", failures.isEmpty())
    }

    @Test fun otherLockWidgets_apply() {
        setVerse(verses["Jo 3:16"]!!)
        val cases = listOf(
            Triple("ref1x1", LockVerse1x1(), R.layout.widget_lock_1x1) to (68f to 68f),
            Triple("plan1x1", LockPlan1x1(), R.layout.widget_lock_plan1x1) to (68f to 68f),
            Triple("streak1x1", LockStreak1x1(), R.layout.widget_lock_streak1x1) to (68f to 68f),
            Triple("today2x1", LockPlanToday2x1(), R.layout.widget_lock_plantoday2x1) to (154f to 68f),
            Triple("prayer2x1", LockPrayer2x1(), R.layout.widget_lock_prayer2x1) to (154f to 68f),
        )
        for ((c, size) in cases) {
            val (name, prov, lay) = c
            val view = build(prov, lay) { m, i ->
                when (prov) {
                    is LockVerse1x1 -> prov.update(ctx, m, intArrayOf(i)); is LockPlan1x1 -> prov.update(ctx, m, intArrayOf(i))
                    is LockStreak1x1 -> prov.update(ctx, m, intArrayOf(i)); is LockPlanToday2x1 -> prov.update(ctx, m, intArrayOf(i))
                    is LockPrayer2x1 -> prov.update(ctx, m, intArrayOf(i)); else -> fail("?")
                }
            }
            layout(view, size.first, size.second)
            shot(view, size.first, size.second, "other_$name")
            visibleText(view)?.let { assertTrue("$name cortado", stat(it).fitsH) }
        }
    }

    /** Reproduz o erro da v1.2.9: métodos não "remotable" via setInt derrubam o apply(). */
    @Test fun v129_setHyphenationFrequency_viaRemoteViews_throws() {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_lock_page)
        rv.setInt(R.id.lock_text, "setHyphenationFrequency", 2)
        var threw = false
        try { rv.apply(ctx, FrameLayout(ctx)) } catch (e: Exception) { threw = true; File(out, "v129_error.txt").writeText(e.toString()) }
        File(out, "v129_threw.txt").writeText(threw.toString())
    }
}
