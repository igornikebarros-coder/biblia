package com.igor.biblia.data

data class Book(val id: Int, val code: String, val name: String, val abbr: String, val chapters: Int) {
    val oldTestament get() = id <= 39
}

object Books {
    private val raw = listOf(
        "GEN|Gênesis|Gn|50", "EXO|Êxodo|Êx|40", "LEV|Levítico|Lv|27", "NUM|Números|Nm|36", "DEU|Deuteronômio|Dt|34",
        "JOS|Josué|Js|24", "JDG|Juízes|Jz|21", "RUT|Rute|Rt|4", "1SA|1 Samuel|1Sm|31", "2SA|2 Samuel|2Sm|24",
        "1KI|1 Reis|1Rs|22", "2KI|2 Reis|2Rs|25", "1CH|1 Crônicas|1Cr|29", "2CH|2 Crônicas|2Cr|36", "EZR|Esdras|Ed|10",
        "NEH|Neemias|Ne|13", "EST|Ester|Et|10", "JOB|Jó|Jó|42", "PSA|Salmos|Sl|150", "PRO|Provérbios|Pv|31",
        "ECC|Eclesiastes|Ec|12", "SOL|Cânticos|Ct|8", "ISA|Isaías|Is|66", "JER|Jeremias|Jr|52", "LAM|Lamentações|Lm|5",
        "EZE|Ezequiel|Ez|48", "DAN|Daniel|Dn|12", "HOS|Oseias|Os|14", "JOE|Joel|Jl|3", "AMO|Amós|Am|9",
        "OBA|Obadias|Ob|1", "JON|Jonas|Jn|4", "MIC|Miqueias|Mq|7", "NAH|Naum|Na|3", "HAB|Habacuque|Hc|3",
        "ZEP|Sofonias|Sf|3", "HAG|Ageu|Ag|2", "ZEC|Zacarias|Zc|14", "MAL|Malaquias|Ml|4",
        "MAT|Mateus|Mt|28", "MAR|Marcos|Mc|16", "LUK|Lucas|Lc|24", "JOH|João|Jo|21", "ACT|Atos|At|28",
        "ROM|Romanos|Rm|16", "1CO|1 Coríntios|1Co|16", "2CO|2 Coríntios|2Co|13", "GAL|Gálatas|Gl|6", "EPH|Efésios|Ef|6",
        "PHI|Filipenses|Fp|4", "COL|Colossenses|Cl|4", "1TH|1 Tessalonicenses|1Ts|5", "2TH|2 Tessalonicenses|2Ts|3", "1TI|1 Timóteo|1Tm|6",
        "2TI|2 Timóteo|2Tm|4", "TIT|Tito|Tt|3", "PHM|Filemom|Fm|1", "HEB|Hebreus|Hb|13", "JAM|Tiago|Tg|5",
        "1PE|1 Pedro|1Pe|5", "2PE|2 Pedro|2Pe|3", "1JO|1 João|1Jo|5", "2JO|2 João|2Jo|1", "3JO|3 João|3Jo|1",
        "JUD|Judas|Jd|1", "REV|Apocalipse|Ap|22"
    )
    val all: List<Book> = raw.mapIndexed { i, s -> val p = s.split("|"); Book(i + 1, p[0], p[1], p[2], p[3].toInt()) }
    fun byId(id: Int): Book = all[(id - 1).coerceIn(0, 65)]
    fun byCode(code: String): Book? = all.firstOrNull { it.code == code }

    fun verseId(book: Int, chapter: Int, verse: Int) = book * 1_000_000 + chapter * 1000 + verse
    fun bookOf(id: Int) = id / 1_000_000
    fun chapterOf(id: Int) = (id / 1000) % 1000
    fun verseOf(id: Int) = id % 1000
    fun label(id: Int) = "${byId(bookOf(id)).name} ${chapterOf(id)}:${verseOf(id)}"
}

/** Referência como "JOH 3:16" ou "GEN 12:1-3". */
data class Ref(val book: Int, val chapter: Int, val from: Int, val to: Int) {
    val label: String get() = Books.byId(book).name + " $chapter:$from" + if (to != from) "-$to" else ""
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
