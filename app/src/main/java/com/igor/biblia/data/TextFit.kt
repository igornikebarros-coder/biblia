package com.igor.biblia.data

/**
 * Calcula o tamanho da letra e o número de linhas para um texto caber numa área em dp,
 * reduzindo até um mínimo legível (~9,5 sp). Se ainda não couber, recorta numa pausa natural.
 */
object TextFit {
    data class Layout(val text: String, val sizeSp: Float, val maxLines: Int)

    fun layout(
        text: String,
        widthDp: Float,
        heightDp: Float,
        startSp: Float,
        minSp: Float = 9.5f,
        fontScale: Float = 1f,
        lineMult: Float = 1.22f,
        charWidth: Float = 0.54f,
    ): Layout {
        val w = widthDp.coerceAtLeast(24f)
        val h = heightDp.coerceAtLeast(12f)
        val scale = fontScale.coerceIn(0.85f, 1.6f)
        var sp = startSp
        while (sp >= minSp - 0.01f) {
            val visual = sp * scale
            val maxLines = (h / (visual * lineMult)).toInt().coerceAtLeast(1)
            val cpl = (w / (visual * charWidth)).toInt().coerceAtLeast(6)
            if (linesNeeded(text, cpl) <= maxLines) return Layout(text, sp, maxLines)
            sp -= 0.5f
        }
        val visual = minSp * scale
        val maxLines = (h / (visual * lineMult)).toInt().coerceAtLeast(1)
        val cpl = (w / (visual * charWidth)).toInt().coerceAtLeast(6)
        val shown = if (linesNeeded(text, cpl) <= maxLines) text else excerptToLines(text, cpl, maxLines)
        return Layout(shown, minSp, maxLines)
    }

    /**
     * Encaixa body + suffix (ex.: " — Gl 4:10") na área, recortando só o corpo se precisar.
     * O sufixo nunca é removido.
     */
    fun layoutWithSuffix(
        body: String,
        suffix: String,
        widthDp: Float,
        heightDp: Float,
        startSp: Float,
        minSp: Float = 11f,
        fontScale: Float = 1f,
        lineMult: Float = 1.12f,
        charWidth: Float = 0.47f,
        maxLinesCap: Int = 3,
    ): Layout {
        val w = widthDp.coerceAtLeast(24f)
        val h = heightDp.coerceAtLeast(12f)
        val scale = fontScale.coerceIn(0.85f, 1.6f)
        fun lines(text: String, sp: Float): Pair<Int, Int> {
            val visual = sp * scale
            val maxLines = (h / (visual * lineMult)).toInt().coerceIn(1, maxLinesCap)
            val cpl = (w / (visual * charWidth)).toInt().coerceAtLeast(6)
            return linesNeeded(text, cpl) to maxLines
        }
        var sp = startSp
        while (sp >= minSp - 0.01f) {
            val (need, maxLines) = lines(body + suffix, sp)
            if (need <= maxLines) return Layout(body + suffix, sp, maxLines)
            sp -= 0.5f
        }
        val visual = minSp * scale
        val maxLines = (h / (visual * lineMult)).toInt().coerceIn(1, maxLinesCap)
        val cpl = (w / (visual * charWidth)).toInt().coerceAtLeast(6)
        if (linesNeeded(body + suffix, cpl) <= maxLines) return Layout(body + suffix, minSp, maxLines)
        var lo = 0
        var hi = body.length
        var best = excerpt(body, (cpl * maxLines - suffix.length).coerceAtLeast(8)) + suffix
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val cand = excerpt(body, mid) + suffix
            if (linesNeeded(cand, cpl) <= maxLines) { best = cand; lo = mid + 1 } else hi = mid - 1
        }
        return Layout(best, minSp, maxLines)
    }


    data class Pages(val pages: List<String>, val suffixes: List<String>, val sizeSp: Float, val maxLines: Int)

    private fun fitsAt(text: String, widthDp: Float, heightDp: Float, sp: Float, scale: Float, lineMult: Float, charWidth: Float): Boolean {
        val visual = sp * scale
        val maxLines = (heightDp / (visual * lineMult)).toInt().coerceAtLeast(1)
        val cpl = (widthDp / (visual * charWidth)).toInt().coerceAtLeast(6)
        return linesNeeded(text, cpl) <= maxLines
    }

    /**
     * Mostra o versículo INTEIRO: primeiro tenta uma página só, reduzindo a letra até [minSp];
     * se não couber, divide em 2, 3… páginas (cada uma com a referência e "i/n") e escolhe a
     * maior letra em que todas cabem. Nunca descarta palavras.
     */
    fun fitFull(
        body: String,
        ref: String,
        widthDp: Float,
        heightDp: Float,
        startSp: Float = 13f,
        minSp: Float = 8.5f,
        fontScale: Float = 1f,
        lineMult: Float = 1.2f,
        charWidth: Float = 0.52f,
        maxPages: Int = 12,
    ): Pages {
        val w = widthDp.coerceAtLeast(24f)
        val h = heightDp.coerceAtLeast(12f)
        val scale = fontScale.coerceIn(0.85f, 1.6f)
        val text = body.trim()
        val single = " — $ref"
        var sp = startSp
        while (sp >= minSp - 0.01f) {
            if (fitsAt(text + single, w, h, sp, scale, lineMult, charWidth)) {
                val lines = (h / (sp * scale * lineMult)).toInt().coerceAtLeast(1)
                return Pages(listOf(text + single), listOf(single), sp, lines)
            }
            sp -= 0.5f
        }
        for (n in 2..maxPages) {
            val chunks = splitPages(text, n)
            if (chunks.size < n) break
            val sufs = chunks.indices.map { " — $ref · ${it + 1}/${chunks.size}" }
            val full = chunks.mapIndexed { i, c -> c + sufs[i] }
            var s2 = startSp
            while (s2 >= minSp - 0.01f) {
                if (full.all { fitsAt(it, w, h, s2, scale, lineMult, charWidth) }) {
                    val lines = (h / (s2 * scale * lineMult)).toInt().coerceAtLeast(1)
                    return Pages(full, sufs, s2, lines)
                }
                s2 -= 0.5f
            }
        }
        val chunks = splitPages(text, maxPages)
        val sufs = chunks.indices.map { " — $ref · ${it + 1}/${chunks.size}" }
        return Pages(chunks.mapIndexed { i, c -> c + sufs[i] }, sufs, minSp, (h / (minSp * scale * lineMult)).toInt().coerceAtLeast(1))
    }

    /** Divide em [n] trechos de tamanho parecido, preferindo cortar depois de pontuação. */
    private fun splitPages(body: String, n: Int): List<String> {
        val words = body.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val pages = n.coerceAtMost(words.size).coerceAtLeast(1)
        if (pages == 1) return listOf(words.joinToString(" "))
        val ends = IntArray(words.size)
        var pos = 0
        words.forEachIndexed { i, wd -> pos += wd.length + (if (i > 0) 1 else 0); ends[i] = pos }
        val total = pos
        val cuts = ArrayList<Int>()
        var prev = -1
        for (k in 1 until pages) {
            val ideal = total.toFloat() * k / pages
            var best = -1
            var bestScore = Float.MAX_VALUE
            for (i in (prev + 1)..(words.size - 1 - (pages - k))) {
                val dist = kotlin.math.abs(ends[i] - ideal)
                val punct = words[i].last() in ",;:.!?”’)\""
                val score = dist - (if (punct) total * 0.08f else 0f)
                if (score < bestScore) { bestScore = score; best = i }
            }
            cuts += best; prev = best
        }
        val out = ArrayList<String>()
        var start = 0
        for (c in cuts) { out += words.subList(start, c + 1).joinToString(" "); start = c + 1 }
        out += words.subList(start, words.size).joinToString(" ")
        return out
    }

    fun excerpt(text: String, maxChars: Int): String {
        if (text.length <= maxChars) return text
        val cut = clauseCut(text, (maxChars - 1).coerceAtLeast(8))
        return if (cut.endsWith("…")) cut else "$cut…"
    }

    private fun linesNeeded(text: String, charsPerLine: Int): Int {
        if (charsPerLine < 4) return 999
        var lines = 1
        var col = 0
        for (word in text.split(Regex("\\s+"))) {
            val n = word.length.coerceAtLeast(1)
            when {
                col == 0 -> col = n
                col + 1 + n <= charsPerLine -> col += 1 + n
                else -> { lines++; col = n % charsPerLine; if (n > charsPerLine) lines += (n - 1) / charsPerLine }
            }
        }
        return lines
    }

    private fun excerptToLines(text: String, charsPerLine: Int, maxLines: Int): String {
        var lo = 0
        var hi = text.length
        var best = ""
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            val cand = excerpt(text, mid)
            if (linesNeeded(cand, charsPerLine) <= maxLines) { best = cand; lo = mid + 1 } else hi = mid - 1
        }
        return best.ifEmpty { excerpt(text, (charsPerLine * maxLines - 1).coerceAtLeast(8)) }
    }

    private fun clauseCut(text: String, max: Int): String {
        if (text.length <= max) return text
        val cut = text.take(max)
        val marks = listOf(". ", "! ", "? ", "; ", ", ", " — ", " – ", " ")
        val at = marks.maxOf { cut.lastIndexOf(it) }
        return if (at >= max * 2 / 5) cut.substring(0, at).trimEnd(' ', ',', ';', '.') else cut.trimEnd()
    }
}
