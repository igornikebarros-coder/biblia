package com.igor.biblia.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PlanChapter(val book: Int, val chapter: Int)
data class PlanDay(val day: Int, val chapters: List<PlanChapter>)
data class ReadingPlan(val id: String, val name: String, val description: String, val days: Int, val readings: List<PlanDay>) {
    fun day(n: Int) = readings.getOrNull(n - 1)
}
data class QuizQ(val question: String, val options: List<String>, val answer: Int, val ref: String, val cat: String)
data class GlossaryEntry(val term: String, val definition: String, val ref: String)
data class Place(val name: String, val summary: String, val lat: Double, val lon: Double, val ref: String, val region: String)
data class TimelineEvent(val whenText: String, val title: String, val summary: String, val ref: String, val year: Int)

object Catalog {
    private fun arr(ctx: Context, file: String) = JSONArray(ctx.assets.open(file).bufferedReader().readText())

    fun plans(ctx: Context): List<ReadingPlan> {
        val a = arr(ctx, "planos.json")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val days = o.getJSONArray("leituras")
            ReadingPlan(o.getString("id"), o.getString("nome"), o.getString("descricao"), o.getInt("dias"),
                (0 until days.length()).map { d ->
                    val x = days.getJSONObject(d)
                    val ch = x.getJSONArray("c")
                    PlanDay(x.getInt("d"), (0 until ch.length()).map { j ->
                        val c = ch.getJSONObject(j); PlanChapter(c.getInt("b"), c.getInt("c"))
                    })
                })
        }
    }

    fun quiz(ctx: Context): List<QuizQ> {
        val a = arr(ctx, "quiz.json")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val opt = o.getJSONArray("o")
            QuizQ(o.getString("q"), (0 until opt.length()).map { opt.getString(it) }, o.getInt("a"), o.getString("r"), o.getString("c"))
        }
    }

    fun glossary(ctx: Context): List<GlossaryEntry> {
        val a = arr(ctx, "dicionario.json")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            GlossaryEntry(o.getString("termo"), o.getString("def"), o.getString("ref"))
        }
    }

    fun lookup(list: List<GlossaryEntry>, word: String): GlossaryEntry? {
        val q = BibleDb.plain(word.trim())
        if (q.length < 2) return null
        list.firstOrNull { BibleDb.plain(it.term).split('/', ' ', ',').any { p -> p.trim() == q } }?.let { return it }
        return list.firstOrNull { BibleDb.plain(it.term).contains(q) || q.contains(BibleDb.plain(it.term).split('/')[0].trim()) }
    }

    fun places(ctx: Context): List<Place> {
        val a = arr(ctx, "lugares.json")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Place(o.getString("nome"), o.getString("resumo"), o.getDouble("lat"), o.getDouble("lon"), o.getString("ref"), o.getString("regiao"))
        }
    }

    fun timeline(ctx: Context): List<TimelineEvent> {
        val a = arr(ctx, "linha_do_tempo.json")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            TimelineEvent(o.getString("quando"), o.getString("titulo"), o.getString("resumo"), o.getString("ref"), o.getInt("ano"))
        }
    }
}

/** Números do plano de leitura para widgets e telas. */
object PlanStats {
    data class Active(val plan: ReadingPlan, val day: Int, val done: Int, val doneToday: Boolean)

    /** Plano iniciado mais recentemente (o "atual"). */
    fun active(ctx: Context, db: UserDb): Active? {
        var best: Pair<ReadingPlan, Long>? = null
        for (p in Catalog.plans(ctx)) {
            val st = db.planStart(p.id) ?: continue
            if (best == null || st > best.second) best = p to st
        }
        val (plan, start) = best ?: return null
        val day = (java.time.LocalDate.now().toEpochDay() - start + 1).toInt().coerceIn(1, plan.days)
        val done = db.planDone(plan.id)
        return Active(plan, day, done.size, day in done)
    }

    fun streak(db: UserDb): Int {
        val zone = java.time.ZoneId.systemDefault()
        val days = db.completionDays().map { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet()
        if (days.isEmpty()) return 0
        var d = java.time.LocalDate.now()
        if (d !in days) d = d.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    /** "Gn 1–3, Mt 1" a partir dos capítulos do dia. */
    fun readingLabel(day: PlanDay, en: Boolean): String {
        val out = ArrayList<String>()
        var i = 0
        val cs = day.chapters
        while (i < cs.size) {
            var j = i
            while (j + 1 < cs.size && cs[j + 1].book == cs[i].book && cs[j + 1].chapter == cs[j].chapter + 1) j++
            val b = Books.byId(cs[i].book).short(en)
            out += if (j == i) "$b ${cs[i].chapter}" else "$b ${cs[i].chapter}–${cs[j].chapter}"
            i = j + 1
        }
        return out.joinToString(", ")
    }
}
