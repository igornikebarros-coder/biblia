package com.igor.biblia.data

/**
 * Insere hífens suaves (U+00AD) em palavras longas, com silabação simples do português.
 * O TextView quebra nesses pontos e mostra o hífen visível no fim da linha.
 * Usado nos widgets de bloqueio, caso o RemoteViews ignore hyphenationFrequency/textLocale.
 */
object Hyphenator {
    const val SHY = '\u00AD'
    private const val MIN_SIDE = 3
    private const val MIN_WORD = 8

    private val vowels = "aeiouáéíóúâêôãõàüäëïöüy".toSet()
    private val digraphs = setOf("ch", "lh", "nh", "rr", "ss", "qu", "gu")
    private val clusters = setOf(
        "bl", "br", "cl", "cr", "dl", "dr", "fl", "fr", "gl", "gr", "pl", "pr", "tl", "tr", "vl", "vr",
    )
    private val diphthongs = setOf(
        "ai", "ei", "éi", "oi", "ói", "ui", "au", "eu", "éu", "ou",
        "ãe", "ãi", "ão", "õe", "iu",
    )
    private val wordRe = Regex("\\p{L}+(?:-\\p{L}+)*|[^\\p{L}]+")

    /** Devolve o texto com hífens suaves; idempotente. */
    fun pt(text: String): String {
        val raw = text.replace(SHY.toString(), "")
        return wordRe.replace(raw) { m ->
            val tok = m.value
            if (tok.first().isLetter()) hyphenateCompound(tok) else tok
        }
    }

    private fun hyphenateCompound(tok: String): String =
        tok.split('-').joinToString("-") { part ->
            if (part.length < MIN_WORD) part else insert(part)
        }

    private fun insert(word: String): String {
        val n = word.length
        val pts = breaks(word.lowercase()).filter { it in MIN_SIDE..(n - MIN_SIDE) }
        if (pts.isEmpty()) return word
        val out = StringBuilder(n + pts.size)
        var i = 0
        for (p in pts) {
            out.append(word, i, p)
            out.append(SHY)
            i = p
        }
        out.append(word, i, n)
        return out.toString()
    }

    /** Índices (no texto) onde a sílaba seguinte começa. */
    internal fun breaks(w: String): List<Int> {
        val n = w.length
        val brk = ArrayList<Int>()
        var i = 1
        while (i < n) {
            val a = w[i - 1]
            val b = w[i]
            if (isVowel(a, w, i - 1) && isVowel(b, w, i)) {
                if (!isDiphthong(w, i - 1)) brk += i
                i++
                continue
            }
            if (isVowel(a, w, i - 1) && !isVowel(b, w, i)) {
                if (i + 1 < n && isVowel(w[i + 1], w, i + 1)) {
                    brk += i // V-CV
                    i++
                    continue
                }
                if (i + 1 < n && !isVowel(w[i + 1], w, i + 1)) {
                    if (isCluster(w, i)) brk += i // V-CCV
                    else {
                        brk += i + 1 // VC-C
                        i += 2
                        continue
                    }
                    i++
                    continue
                }
            }
            i++
        }
        return brk
    }

    private fun isVowel(c: Char, w: String, idx: Int): Boolean {
        val ch = c.lowercaseChar()
        if (ch == 'u' && idx > 0) {
            val prev = w[idx - 1].lowercaseChar()
            val next = if (idx + 1 < w.length) w[idx + 1].lowercaseChar() else 0.toChar()
            if ((prev == 'q' || prev == 'g') && next in "eéiíê") return false
        }
        return ch in vowels
    }

    private fun isDiphthong(w: String, start: Int): Boolean {
        if (start + 1 >= w.length) return false
        return w.substring(start, start + 2) in diphthongs
    }

    private fun isCluster(w: String, start: Int): Boolean {
        if (start + 1 >= w.length) return false
        val p = w.substring(start, start + 2)
        return p in digraphs || p in clusters
    }
}
