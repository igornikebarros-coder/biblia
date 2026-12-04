package com.igor.biblia.data

data class Book(val id: Int, val code: String, val name: String, val abbr: String, val enName: String, val enAbbr: String, val chapters: Int) {
    val oldTestament get() = id <= 39
    fun title(en: Boolean) = if (en) enName else name
    fun short(en: Boolean) = if (en) enAbbr else abbr
}

object Books {
    private val raw = listOf(
        "GEN|Gênesis|Gn|Genesis|Gen|50", "EXO|Êxodo|Êx|Exodus|Exod|40", "LEV|Levítico|Lv|Leviticus|Lev|27",
        "NUM|Números|Nm|Numbers|Num|36", "DEU|Deuteronômio|Dt|Deuteronomy|Deut|34",
        "JOS|Josué|Js|Joshua|Josh|24", "JDG|Juízes|Jz|Judges|Judg|21", "RUT|Rute|Rt|Ruth|Ruth|4",
        "1SA|1 Samuel|1Sm|1 Samuel|1Sam|31", "2SA|2 Samuel|2Sm|2 Samuel|2Sam|24",
        "1KI|1 Reis|1Rs|1 Kings|1Kgs|22", "2KI|2 Reis|2Rs|2 Kings|2Kgs|25",
        "1CH|1 Crônicas|1Cr|1 Chronicles|1Chr|29", "2CH|2 Crônicas|2Cr|2 Chronicles|2Chr|36",
        "EZR|Esdras|Ed|Ezra|Ezra|10", "NEH|Neemias|Ne|Nehemiah|Neh|13", "EST|Ester|Et|Esther|Esth|10",
        "JOB|Jó|Jó|Job|Job|42", "PSA|Salmos|Sl|Psalms|Ps|150", "PRO|Provérbios|Pv|Proverbs|Prov|31",
        "ECC|Eclesiastes|Ec|Ecclesiastes|Eccl|12", "SOL|Cânticos|Ct|Song of Solomon|Song|8",
        "ISA|Isaías|Is|Isaiah|Isa|66", "JER|Jeremias|Jr|Jeremiah|Jer|52", "LAM|Lamentações|Lm|Lamentations|Lam|5",
        "EZE|Ezequiel|Ez|Ezekiel|Ezek|48", "DAN|Daniel|Dn|Daniel|Dan|12", "HOS|Oseias|Os|Hosea|Hos|14",
        "JOE|Joel|Jl|Joel|Joel|3", "AMO|Amós|Am|Amos|Amos|9", "OBA|Obadias|Ob|Obadiah|Obad|1",
        "JON|Jonas|Jn|Jonah|Jonah|4", "MIC|Miqueias|Mq|Micah|Mic|7", "NAH|Naum|Na|Nahum|Nah|3",
        "HAB|Habacuque|Hc|Habakkuk|Hab|3", "ZEP|Sofonias|Sf|Zephaniah|Zeph|3", "HAG|Ageu|Ag|Haggai|Hag|2",
        "ZEC|Zacarias|Zc|Zechariah|Zech|14", "MAL|Malaquias|Ml|Malachi|Mal|4",
        "MAT|Mateus|Mt|Matthew|Matt|28", "MAR|Marcos|Mc|Mark|Mark|16", "LUK|Lucas|Lc|Luke|Luke|24",
        "JOH|João|Jo|John|John|21", "ACT|Atos|At|Acts|Acts|28", "ROM|Romanos|Rm|Romans|Rom|16",
        "1CO|1 Coríntios|1Co|1 Corinthians|1Cor|16", "2CO|2 Coríntios|2Co|2 Corinthians|2Cor|13",
        "GAL|Gálatas|Gl|Galatians|Gal|6", "EPH|Efésios|Ef|Ephesians|Eph|6", "PHI|Filipenses|Fp|Philippians|Phil|4",
        "COL|Colossenses|Cl|Colossians|Col|4", "1TH|1 Tessalonicenses|1Ts|1 Thessalonians|1Thess|5",
        "2TH|2 Tessalonicenses|2Ts|2 Thessalonians|2Thess|3", "1TI|1 Timóteo|1Tm|1 Timothy|1Tim|6",
        "2TI|2 Timóteo|2Tm|2 Timothy|2Tim|4", "TIT|Tito|Tt|Titus|Titus|3", "PHM|Filemom|Fm|Philemon|Phlm|1",
        "HEB|Hebreus|Hb|Hebrews|Heb|13", "JAM|Tiago|Tg|James|Jas|5",
        "1PE|1 Pedro|1Pe|1 Peter|1Pet|5", "2PE|2 Pedro|2Pe|2 Peter|2Pet|3",
        "1JO|1 João|1Jo|1 John|1John|5", "2JO|2 João|2Jo|2 John|2John|1", "3JO|3 João|3Jo|3 John|3John|1",
        "JUD|Judas|Jd|Jude|Jude|1", "REV|Apocalipse|Ap|Revelation|Rev|22"
    )
    val all: List<Book> = raw.mapIndexed { i, s ->
        val p = s.split("|")
        Book(i + 1, p[0], p[1], p[2], p[3], p[4], p[5].toInt())
    }
    fun byId(id: Int): Book = all[(id - 1).coerceIn(0, 65)]
    fun byCode(code: String): Book? = all.firstOrNull { it.code == code }

    fun verseId(book: Int, chapter: Int, verse: Int) = book * 1_000_000 + chapter * 1000 + verse
    fun bookOf(id: Int) = id / 1_000_000
    fun chapterOf(id: Int) = (id / 1000) % 1000
    fun verseOf(id: Int) = id % 1000
    fun label(id: Int, en: Boolean = false) = "${byId(bookOf(id)).title(en)} ${chapterOf(id)}:${verseOf(id)}"
}

/** Referência como "JOH 3:16" ou "GEN 12:1-3". */
data class Ref(val book: Int, val chapter: Int, val from: Int, val to: Int) {
    fun label(en: Boolean = false): String =
        Books.byId(book).title(en) + " $chapter:$from" + if (to != from) "-$to" else ""
    val label: String get() = label(false)
    fun shortLabel(en: Boolean = false): String =
        Books.byId(book).short(en) + " $chapter:$from" + if (to != from) "-$to" else ""
    companion object {
        private val rx = Regex("""^(\w+) (\d+):(\d+)(?:-(\d+))?$""")
        fun parse(s: String): Ref? {
            val m = rx.matchEntire(s.trim()) ?: return null
            val b = Books.byCode(m.groupValues[1]) ?: return null
            val from = m.groupValues[3].toInt()
            return Ref(b.id, m.groupValues[2].toInt(), from, m.groupValues[4].toIntOrNull() ?: from)
        }
    }
}
