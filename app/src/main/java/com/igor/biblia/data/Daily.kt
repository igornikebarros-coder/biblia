package com.igor.biblia.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.igor.biblia.MainActivity
import com.igor.biblia.R
import com.igor.biblia.widget.Widgets
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class DailyVerse(val ref: Ref, val text: String) {
    fun label(en: Boolean = false) = ref.label(en)
    fun shortLabel(en: Boolean = false) = ref.shortLabel(en)
    val label get() = label(false)
    val shortLabel get() = shortLabel(false)
}

object Daily {
    private var refs: List<Ref>? = null
    private var shortRefs: List<Ref>? = null
    private fun refs(ctx: Context): List<Ref> = refs ?: ctx.assets.open("versiculos_diarios.txt").bufferedReader().readLines()
        .mapNotNull { Ref.parse(it) }.also { refs = it }
    private fun shortRefs(ctx: Context): List<Ref> = shortRefs ?: ctx.assets.open("versiculos_curtos.txt").bufferedReader().readLines()
        .mapNotNull { Ref.parse(it) }.also { shortRefs = it }
    fun curatedShortRefs(ctx: Context) = shortRefs(ctx)

    const val LOCK_AUTO = "auto"
    const val LOCK_DAILY = "daily"
    const val LOCK_FIXED = "fixed"
    const val LOCK_SOFT_MAX = 70
    const val LOCK_PAGE_WARN = 105

    fun prefs(ctx: Context) = ctx.getSharedPreferences("biblia", Context.MODE_PRIVATE)

    /** Versículo do dia: muda à meia-noite, mesmo versículo em todo o app, widgets e notificação. */
    fun today(ctx: Context, date: LocalDate = LocalDate.now()): DailyVerse {
        val list = refs(ctx)
        val r = list[(date.dayOfYear - 1) % list.size]
        val tr = prefs(ctx).getString("translation", "livre") ?: "livre"
        val text = BibleDb.get(ctx, tr).ref(r).joinToString(" ") { it.text }
        return DailyVerse(r, text)
    }

    /**
     * Versículo curto o bastante para o widget da tela de bloqueio (~70 caracteres, 2–3 linhas).
     * Se o versículo do dia já for curto na tradução escolhida, ele é usado; senão escolhe
     * da lista curada [versiculos_curtos.txt], verificando o comprimento nessa tradução.
     */
    fun todayForLock(ctx: Context, maxChars: Int = LOCK_SOFT_MAX, date: java.time.LocalDate = java.time.LocalDate.now()): DailyVerse {
        val today = today(ctx, date)
        if (today.text.length in 1..maxChars) return today
        val tr = prefs(ctx).getString("translation", "livre") ?: "livre"
        val db = BibleDb.get(ctx, tr)
        val list = shortRefs(ctx)
        if (list.isNotEmpty()) {
            val idx = Math.floorMod(date.dayOfYear - 1, list.size)
            for (d in list.indices) {
                val r = list[(idx + d) % list.size]
                val text = db.ref(r).joinToString(" ") { it.text }
                if (text.length in 1..maxChars) return DailyVerse(r, text)
            }
        }
        return DailyVerse(today.ref, TextFit.excerpt(today.text, maxChars))
    }

    /** Versiculo que os widgets de bloqueio devem mostrar, conforme o modo em Ajustes. */
    fun forLock(ctx: Context): DailyVerse {
        val p = prefs(ctx)
        val tr = p.getString("translation", "livre") ?: "livre"
        val db = BibleDb.get(ctx, tr)
        when (p.getString("lockMode", LOCK_AUTO)) {
            LOCK_DAILY -> return today(ctx)
            LOCK_FIXED -> {
                val id = p.getInt("lockVerseId", 0)
                if (id > 0) {
                    val v = db.verses(listOf(id)).firstOrNull()
                    if (v != null) return DailyVerse(Ref(v.book, v.chapter, v.verse, v.verse), v.text)
                }
            }
        }
        return todayForLock(ctx)
    }

    // ---------- Notificação diária ----------
    private const val CHANNEL = "versiculo_dia"
    private const val WORK = "versiculo_dia"

    fun schedule(ctx: Context) {
        val p = prefs(ctx)
        val wm = WorkManager.getInstance(ctx)
        if (!p.getBoolean("daily", false) && !p.getBoolean("planReminder", false)) { wm.cancelUniqueWork(WORK); return }
        val time = LocalTime.of(p.getInt("dailyHour", 8), p.getInt("dailyMinute", 0))
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now.plusSeconds(30))) next = next.plusDays(1)
        val req = OneTimeWorkRequestBuilder<DailyWorker>()
            .setInitialDelay(Duration.between(now, next))
            .build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }

    fun canNotify(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun routeIntent(ctx: Context, route: String, requestCode: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            action = "com.igor.biblia.ABRIR_ROTA"
            putExtra("route", route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(ctx, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun openIntent(ctx: Context, r: Ref, requestCode: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            action = "com.igor.biblia.ABRIR_VERSICULO"
            putExtra("book", r.book); putExtra("chapter", r.chapter); putExtra("verse", r.from)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(ctx, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun notify(ctx: Context) {
        if (!canNotify(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Versículo do dia", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Um versículo bíblico por dia"
        })
        val v = today(ctx)
        val en = Translations.byId(prefs(ctx).getString("translation", "livre") ?: "livre").english
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cross)
            .setContentTitle("Versículo do dia · ${v.label(en)}")
            .setContentText(v.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(v.text))
            .setContentIntent(openIntent(ctx, v.ref, 100))
            .setAutoCancel(true)
            .setColor(0xFF1E4FA8.toInt())
            .build()
        try { NotificationManagerCompat.from(ctx).notify(1, n) } catch (_: SecurityException) {}
    }

    fun notifyPlans(ctx: Context) {
        if (!canNotify(ctx) || !prefs(ctx).getBoolean("planReminder", false)) return
        val db = UserDb(ctx)
        val bits = ArrayList<String>()
        for (p in Catalog.plans(ctx)) {
            val start = db.planStart(p.id) ?: continue
            val day = (java.time.LocalDate.now().toEpochDay() - start + 1).toInt().coerceIn(1, p.days)
            if (day !in db.planDone(p.id)) bits += "${p.name}: dia $day"
        }
        if (bits.isEmpty()) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Versículo do dia", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Um versículo bíblico por dia"
        })
        val i = Intent(ctx, com.igor.biblia.MainActivity::class.java).apply {
            action = "com.igor.biblia.ABRIR_PLANOS"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(ctx, 200, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val text = bits.joinToString(" · ")
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cross)
            .setContentTitle("Plano de leitura")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setColor(0xFF1E4FA8.toInt())
            .build()
        try { NotificationManagerCompat.from(ctx).notify(2, n) } catch (_: SecurityException) {}
    }
}

class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val p = Daily.prefs(applicationContext)
        if (p.getBoolean("daily", false)) Daily.notify(applicationContext)
        Daily.notifyPlans(applicationContext)
        runCatching { Widgets.updateAll(applicationContext) }
        Daily.schedule(applicationContext)
        return Result.success()
    }
}
