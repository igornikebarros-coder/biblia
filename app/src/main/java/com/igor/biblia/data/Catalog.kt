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
