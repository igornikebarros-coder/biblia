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
    val label get() = ref.label
    val shortLabel get() = Books.byId(ref.book).abbr + " ${ref.chapter}:${ref.from}" + if (ref.to != ref.from) "-${ref.to}" else ""
}

object Daily {
    private var refs: List<Ref>? = null
    private fun refs(ctx: Context): List<Ref> = refs ?: ctx.assets.open("versiculos_diarios.txt").bufferedReader().readLines()
        .mapNotNull { Ref.parse(it) }.also { refs = it }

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
     * Versículo curto o bastante para caber no widget da tela de bloqueio (~90 caracteres).
     * Se o versículo do dia for longo, usa o mais próximo na lista; só recorta com "…" se não houver outro.
     */
    fun todayForLock(ctx: Context, maxChars: Int = 90, date: java.time.LocalDate = java.time.LocalDate.now()): DailyVerse {
        val today = today(ctx, date)
        if (today.text.length <= maxChars) return today
        val list = refs(ctx)
        val idx = (date.dayOfYear - 1) % list.size
        val tr = prefs(ctx).getString("translation", "livre") ?: "livre"
        val db = BibleDb.get(ctx, tr)
        for (d in 1 until list.size) {
            for (sign in intArrayOf(-1, 1)) {
                val r = list[Math.floorMod(idx + sign * d, list.size)]
                val text = db.ref(r).joinToString(" ") { it.text }
                if (text.length in 1..maxChars) return DailyVerse(r, text)
            }
        }
        return DailyVerse(today.ref, TextFit.excerpt(today.text, maxChars))
    }

    // ---------- Notificação diária ----------
    private const val CHANNEL = "versiculo_dia"
    private const val WORK = "versiculo_dia"

    fun schedule(ctx: Context) {
        val p = prefs(ctx)
        val wm = WorkManager.getInstance(ctx)
        if (!p.getBoolean("daily", false)) { wm.cancelUniqueWork(WORK); return }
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
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cross)
            .setContentTitle("Versículo do dia · ${v.label}")
            .setContentText(v.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(v.text))
            .setContentIntent(openIntent(ctx, v.ref, 100))
            .setAutoCancel(true)
            .setColor(0xFF1E4FA8.toInt())
            .build()
        try { NotificationManagerCompat.from(ctx).notify(1, n) } catch (_: SecurityException) {}
    }
}

class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        Daily.notify(applicationContext)
        runCatching { Widgets.updateAll(applicationContext) }
        Daily.schedule(applicationContext)
        return Result.success()
    }
}
