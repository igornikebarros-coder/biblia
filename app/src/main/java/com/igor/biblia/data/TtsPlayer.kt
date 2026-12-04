package com.igor.biblia.data

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Leitura em voz alta de um capítulo, versículo a versículo (TextToSpeech do Android). */
class TtsPlayer(private val ctx: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(ctx, this)
    @Volatile private var ready = false
    private var queue: List<Verse> = emptyList()
    private var index = -1
    var speed: Float = 1f
        set(v) { field = v.coerceIn(0.7f, 1.8f); tts?.setSpeechRate(field) }

    var onVerse: (Int?) -> Unit = {}
    var onRunning: (Boolean) -> Unit = {}

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {
                    val i = id?.toIntOrNull() ?: return
                    onVerse(queue.getOrNull(i)?.id)
                }
                override fun onDone(id: String?) {
                    val i = id?.toIntOrNull() ?: return
                    if (i == index) ctx.mainExecutor.execute { playNext() }
                }
                @Deprecated("deprecated") override fun onError(id: String?) { ctx.mainExecutor.execute { stop() } }
            })
        }
    }

    fun play(verses: List<Verse>, english: Boolean, from: Int = 0) {
        if (verses.isEmpty()) return
        queue = verses
        index = from - 1
        val loc = if (english) Locale.US else Locale("pt", "BR")
        tts?.language = if (tts?.isLanguageAvailable(loc) ?: 0 >= TextToSpeech.LANG_AVAILABLE) loc else Locale.getDefault()
        tts?.setSpeechRate(speed)
        onRunning(true)
        playNext()
    }

    private fun playNext() {
        index++
        val v = queue.getOrNull(index)
        if (v == null) { stop(); return }
        val params = Bundle()
        tts?.speak("${v.verse}. ${v.text}", TextToSpeech.QUEUE_FLUSH, params, index.toString())
    }

    fun pause() { tts?.stop(); onRunning(false); onVerse(null) }
    fun resume() {
        if (queue.isEmpty() || index < 0) return
        val v = queue.getOrNull(index) ?: return
        onRunning(true)
        val params = Bundle()
        tts?.speak("${v.verse}. ${v.text}", TextToSpeech.QUEUE_FLUSH, params, index.toString())
    }
    fun stop() { tts?.stop(); index = -1; queue = emptyList(); onRunning(false); onVerse(null) }
    val isSpeaking get() = tts?.isSpeaking == true
    val hasQueue get() = queue.isNotEmpty()
    fun shutdown() { tts?.shutdown(); tts = null }
}
