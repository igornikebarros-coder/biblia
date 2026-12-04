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
