package com.igor.biblia.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import java.io.File
import java.text.Normalizer

data class Verse(val id: Int, val book: Int, val chapter: Int, val verse: Int, val text: String)

data class Translation(val id: String, val name: String, val short: String, val asset: String, val description: String, val license: String, val url: String, val english: Boolean = false)

object Translations {
    val all = listOf(
        Translation("livre", "Bíblia Livre", "BLIVRE", "biblia.db",
            "Revisão moderna da Almeida (1819, Textus Receptus) em português do Brasil.",
            "© 2018 Diego Santos, Mario Sérgio e Marco Teles. Licença Creative Commons Atribuição 3.0 Brasil (CC BY 3.0 BR). Fonte: eBible.org (porbr2018).",
            "https://ebible.org/porbr2018/"),
        Translation("a1911", "Almeida 1911", "ALM1911", "biblia_a1911.db",
            "Reimpressão de 1911 da tradução de João Ferreira de Almeida, com a ortografia original da época.",
            "Texto em domínio público. Arquivo digital: módulo PorAlmeida1911 da CrossWire Bible Society (distribuído sob GPL), a partir de manuscript4u.",
            "https://crosswire.org/sword/modules/ModInfo.jsp?modName=PorAlmeida1911"),
        Translation("bpm", "Bíblia Portuguesa Mundial", "BPM", "biblia_bpm.db",
            "Tradução em linguagem atual (dialeto brasileiro), ainda em revisão pelos tradutores. Só os 66 livros canônicos foram incluídos.",
            "Domínio público. Fonte: eBible.org (porbrbsl).",
            "https://ebible.org/porbrbsl/"),
        Translation("nbv", "Nova Bíblia Viva (Biblica Open)", "NBV", "biblia_nbv.db",
            "Paráfrase em linguagem simples e contemporânea.",
            "Biblica® Open Nova Bíblia Viva™ © 2007, 2010 Biblica, Inc. Licença Creative Commons Atribuição-CompartilhaIgual 4.0 (CC BY-SA 4.0). “Biblica” é marca registrada de Biblica, Inc., usada com permissão. A obra original está disponível gratuitamente em www.biblica.com e open.bible. Fonte: eBible.org (poronbv); texto sem alterações.",
            "https://ebible.org/poronbv/"),
        Translation("kjv", "King James Version (1769)", "KJV", "biblia_kjv.db",
            "Authorized Version in English, standardized 1769 text (66 canonical books). Book names appear in English while this translation is selected.",
            "Public domain outside the United Kingdom. Text: King James (Authorized) Version, 1769, courtesy of CrossWire Bible Society and eBible.org (eng-kjv2006). In the UK, printing is restricted by royal letters patent; this has no effect outside the UK.",
            "https://ebible.org/eng-kjv2006/", english = true),
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
}

/** Texto bíblico: bancos SQLite pré-empacotados em assets (somente leitura), um por tradução. */
class BibleDb(private val ctx: Context, val translation: Translation = Translations.all[0]) {
    private val db: SQLiteDatabase by lazy { open() }

    private fun open(): SQLiteDatabase {
        val base = translation.asset.removeSuffix(".db")
        val f = File(ctx.noBackupFilesDir, "${base}_v$ASSET_VERSION.db")
        if (!f.exists()) {
            ctx.noBackupFilesDir.listFiles()?.filter { it.name.startsWith("${base}_v") }?.forEach { it.delete() }
            val tmp = File(f.path + ".tmp")
            ctx.assets.open(translation.asset).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(f)
        }
        return SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private fun read(sql: String, args: Array<String>): List<Verse> =
        db.rawQuery(sql, args).use { c ->
            val out = ArrayList<Verse>(c.count)
            while (c.moveToNext()) out += Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getString(4))
            out
        }

    fun chapter(book: Int, chapter: Int): List<Verse> =
        read("SELECT id,book,chapter,verse,text FROM verses WHERE book=? AND chapter=? ORDER BY verse", arrayOf("$book", "$chapter"))

    fun verses(ids: Collection<Int>): List<Verse> {
        if (ids.isEmpty()) return emptyList()
        return ids.chunked(500).flatMap { chunk ->
            read("SELECT id,book,chapter,verse,text FROM verses WHERE id IN (${chunk.joinToString(",")}) ORDER BY id", emptyArray())
        }
    }

    fun ref(r: Ref): List<Verse> =
        read("SELECT id,book,chapter,verse,text FROM verses WHERE book=? AND chapter=? AND verse BETWEEN ? AND ? ORDER BY verse",
            arrayOf("${r.book}", "${r.chapter}", "${r.from}", "${r.to}"))

    /** Busca sem acentos; todas as palavras precisam aparecer. testament: 0 = todos, 1 = AT, 2 = NT. */
    fun search(query: String, testament: Int = 0, limit: Int = 300): List<Verse> {
        val words = plain(query).split(Regex("\\s+")).filter { it.length >= 2 }.take(6)
        if (words.isEmpty()) return emptyList()
        val where = StringBuilder(words.joinToString(" AND ") { "plain LIKE ?" })
        if (testament == 1) where.append(" AND book<=39") else if (testament == 2) where.append(" AND book>=40")
        return read("SELECT id,book,chapter,verse,text FROM verses WHERE $where ORDER BY id LIMIT $limit",
            words.map { "%$it%" }.toTypedArray())
    }

    companion object {
        const val ASSET_VERSION = 2
        private val cache = HashMap<String, BibleDb>()
        fun get(ctx: Context, id: String): BibleDb = synchronized(cache) { cache.getOrPut(id) { BibleDb(ctx.applicationContext, Translations.byId(id)) } }
        fun plain(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
    }
}

/** Anotações do usuário (favorito, destaque, nota) + cache de explicações da IA. */
data class VerseMark(val verseId: Int, val fav: Boolean, val color: Int, val note: String, val updated: Long, val deleted: Boolean = false) {
    val isEmpty get() = !fav && color == 0 && note.isBlank()
}

class UserDb(ctx: Context) : SQLiteOpenHelper(ctx, "usuario.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE ann (verse_id INTEGER PRIMARY KEY, fav INTEGER NOT NULL DEFAULT 0, color INTEGER NOT NULL DEFAULT 0, note TEXT NOT NULL DEFAULT '', updated INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, dirty INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE TABLE explain (key TEXT PRIMARY KEY, text TEXT NOT NULL, created INTEGER NOT NULL)")
        onUpgrade(db, 1, 2)
    }
    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) {
            db.execSQL("CREATE TABLE IF NOT EXISTS plan_day (plan TEXT NOT NULL, day INTEGER NOT NULL, done INTEGER NOT NULL DEFAULT 1, at INTEGER NOT NULL, PRIMARY KEY(plan, day))")
            db.execSQL("CREATE TABLE IF NOT EXISTS plan_meta (plan TEXT PRIMARY KEY, started INTEGER NOT NULL, reminder INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE IF NOT EXISTS prayer (id TEXT PRIMARY KEY, text TEXT NOT NULL, created INTEGER NOT NULL, answered INTEGER NOT NULL DEFAULT 0, answered_at INTEGER NOT NULL DEFAULT 0, updated INTEGER NOT NULL, deleted INTEGER NOT NULL DEFAULT 0, dirty INTEGER NOT NULL DEFAULT 1)")
            db.execSQL("CREATE TABLE IF NOT EXISTS quiz_score (id INTEGER PRIMARY KEY AUTOINCREMENT, cat TEXT NOT NULL, correct INTEGER NOT NULL, total INTEGER NOT NULL, at INTEGER NOT NULL)")
        }
    }

    private fun cursorToAnn(c: android.database.Cursor) =
        VerseMark(c.getInt(0), c.getInt(1) == 1, c.getInt(2), c.getString(3), c.getLong(4), c.getInt(5) == 1)

    fun all(includeDeleted: Boolean = false): List<VerseMark> =
        readableDatabase.rawQuery("SELECT verse_id,fav,color,note,updated,deleted FROM ann" + if (includeDeleted) "" else " WHERE deleted=0", null).use { c ->
            val out = ArrayList<VerseMark>(); while (c.moveToNext()) out += cursorToAnn(c); out
        }

    fun dirty(): List<VerseMark> =
        readableDatabase.rawQuery("SELECT verse_id,fav,color,note,updated,deleted FROM ann WHERE dirty=1", null).use { c ->
            val out = ArrayList<VerseMark>(); while (c.moveToNext()) out += cursorToAnn(c); out
        }

    fun get(id: Int): VerseMark? =
        readableDatabase.rawQuery("SELECT verse_id,fav,color,note,updated,deleted FROM ann WHERE verse_id=?", arrayOf("$id")).use { c ->
            if (c.moveToFirst()) cursorToAnn(c) else null
        }

    fun put(a: VerseMark, dirty: Boolean = true) {
        val v = ContentValues().apply {
            put("verse_id", a.verseId); put("fav", if (a.fav) 1 else 0); put("color", a.color); put("note", a.note)
            put("updated", a.updated); put("deleted", if (a.deleted || a.isEmpty) 1 else 0); put("dirty", if (dirty) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("ann", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun markClean(ids: Collection<Int>) {
        if (ids.isEmpty()) return
        writableDatabase.execSQL("UPDATE ann SET dirty=0 WHERE verse_id IN (${ids.joinToString(",")})")
    }

    fun markAllDirty() = writableDatabase.execSQL("UPDATE ann SET dirty=1")

    fun explanation(key: String): String? =
        readableDatabase.rawQuery("SELECT text FROM explain WHERE key=?", arrayOf(key)).use { if (it.moveToFirst()) it.getString(0) else null }

    fun saveExplanation(key: String, text: String) {
        writableDatabase.insertWithOnConflict("explain", null, ContentValues().apply {
            put("key", key); put("text", text); put("created", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteExplanation(key: String) = writableDatabase.delete("explain", "key=?", arrayOf(key))

    fun planDone(plan: String): Set<Int> =
        readableDatabase.rawQuery("SELECT day FROM plan_day WHERE plan=? AND done=1", arrayOf(plan)).use { c ->
            val s = HashSet<Int>(); while (c.moveToNext()) s += c.getInt(0); s
        }
    fun setPlanDay(plan: String, day: Int, done: Boolean) {
        if (!done) writableDatabase.delete("plan_day", "plan=? AND day=?", arrayOf(plan, "$day"))
        else writableDatabase.insertWithOnConflict("plan_day", null, ContentValues().apply {
            put("plan", plan); put("day", day); put("done", 1); put("at", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun planStart(plan: String): Long? =
        readableDatabase.rawQuery("SELECT started FROM plan_meta WHERE plan=?", arrayOf(plan)).use { if (it.moveToFirst()) it.getLong(0) else null }
    fun setPlanStart(plan: String, started: Long) {
        writableDatabase.insertWithOnConflict("plan_meta", null, ContentValues().apply {
            put("plan", plan); put("started", started); put("reminder", 0)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        writableDatabase.execSQL("UPDATE plan_meta SET started=? WHERE plan=? AND started=0", arrayOf<Any>(started, plan))
    }
    fun completionDays(): List<Long> =
        readableDatabase.rawQuery("SELECT DISTINCT at FROM plan_day WHERE done=1 ORDER BY at", null).use { c ->
            val out = ArrayList<Long>(); while (c.moveToNext()) out += c.getLong(0); out
        }

    fun prayers(): List<Prayer> =
        readableDatabase.rawQuery("SELECT id,text,created,answered,answered_at,updated,deleted FROM prayer WHERE deleted=0 ORDER BY answered ASC, created DESC", null).use { c ->
            val out = ArrayList<Prayer>(); while (c.moveToNext()) out += Prayer(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3)==1, c.getLong(4), c.getLong(5), c.getInt(6)==1); out
        }
    fun dirtyPrayers(): List<Prayer> =
        readableDatabase.rawQuery("SELECT id,text,created,answered,answered_at,updated,deleted FROM prayer WHERE dirty=1", null).use { c ->
            val out = ArrayList<Prayer>(); while (c.moveToNext()) out += Prayer(c.getString(0), c.getString(1), c.getLong(2), c.getInt(3)==1, c.getLong(4), c.getLong(5), c.getInt(6)==1); out
        }
    fun putPrayer(p: Prayer, dirty: Boolean = true) {
        writableDatabase.insertWithOnConflict("prayer", null, ContentValues().apply {
            put("id", p.id); put("text", p.text); put("created", p.created); put("answered", if (p.answered) 1 else 0)
            put("answered_at", p.answeredAt); put("updated", p.updated); put("deleted", if (p.deleted) 1 else 0); put("dirty", if (dirty) 1 else 0)
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun markPrayersClean(ids: Collection<String>) {
        if (ids.isEmpty()) return
        writableDatabase.execSQL("UPDATE prayer SET dirty=0 WHERE id IN (${ids.joinToString(",") { "'$it'" }})")
    }

    fun addQuizScore(cat: String, correct: Int, total: Int) {
        writableDatabase.insert("quiz_score", null, ContentValues().apply {
            put("cat", cat); put("correct", correct); put("total", total); put("at", System.currentTimeMillis())
        })
    }
    fun quizBest(cat: String): Pair<Int, Int>? =
        readableDatabase.rawQuery("SELECT correct,total FROM quiz_score WHERE cat=? ORDER BY (correct*1.0/total) DESC, correct DESC LIMIT 1", arrayOf(cat)).use {
            if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else null
        }
}

data class Prayer(val id: String, val text: String, val created: Long, val answered: Boolean, val answeredAt: Long, val updated: Long, val deleted: Boolean = false)

data class BookIntro(val author: String, val date: String, val theme: String, val summary: String, val key: String)
data class Character(val name: String, val title: String, val testament: String, val summary: String, val appears: String, val verses: List<String>)

/** Conteúdo de estudo embutido (assets/livros.json e assets/personagens.json). */
class StudyContent(ctx: Context) {
    val intros: List<BookIntro> by lazy {
        val a = JSONArray(ctx.assets.open("livros.json").bufferedReader().readText())
        (0 until a.length()).map { i -> a.getJSONObject(i).let { BookIntro(it.getString("autor"), it.getString("data"), it.getString("tema"), it.getString("resumo"), it.getString("chave")) } }
    }
    val characters: List<Character> by lazy {
        val a = JSONArray(ctx.assets.open("personagens.json").bufferedReader().readText())
        (0 until a.length()).map { i ->
            a.getJSONObject(i).let { o ->
                val vs = o.getJSONArray("versos")
                Character(o.getString("nome"), o.getString("titulo"), o.getString("t"), o.getString("resumo"), o.getString("aparece"), (0 until vs.length()).map { vs.getString(it) })
            }
        }
    }
    fun intro(book: Int): BookIntro? = intros.getOrNull(book - 1)
}
