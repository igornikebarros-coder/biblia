package com.igor.biblia.data

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

data class ChatMsg(val fromUser: Boolean, val text: String)

/** Assistente bíblico com Firebase AI Logic (Gemini Developer API), mesmo padrão do app Link. */
object BibleAi {
    private val MODELS = listOf("gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-2.5-flash")
    private const val SYSTEM = """Você é um assistente de estudo bíblico dentro do app "Bíblia Estudo".
Responda sempre em português do Brasil, com linguagem clara e acolhedora, sem ser prolixo.
Baseie-se no texto bíblico e cite referências (ex.: João 3:16). Explique contexto histórico, cultural e literário quando ajudar.
Quando houver interpretações diferentes entre tradições cristãs, apresente-as com respeito e equilíbrio, sem atacar nenhuma.
Se a pergunta não tiver relação com a Bíblia, fé cristã ou história bíblica, responda brevemente e traga a conversa de volta ao estudo.
Não invente versículos. Use no máximo formatação simples: parágrafos curtos, listas com "• " e títulos curtos em linhas próprias. Não use markdown com asteriscos ou #."""

    private val models = HashMap<String, GenerativeModel>()
    private fun model(name: String): GenerativeModel = synchronized(models) {
        models.getOrPut(name) {
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = name,
                systemInstruction = content { text(SYSTEM) }
            )
        }
    }

    private fun clean(t: String) = t.replace("**", "").replace(Regex("(?m)^#+\\s*"), "").replace(Regex("(?m)^\\s*[*-]\\s+"), "• ").trim()

    private suspend fun run(block: suspend (GenerativeModel) -> String?): Result<String> = withContext(Dispatchers.IO) {
        var last: Throwable? = null
        for (name in MODELS) {
            try {
                val t = withTimeout(45_000) { block(model(name)) }
                if (!t.isNullOrBlank()) return@withContext Result.success(clean(t))
            } catch (e: TimeoutCancellationException) { last = e } catch (e: CancellationException) { throw e } catch (e: Exception) { last = e }
        }
        val msg = last?.message.orEmpty()
        Result.failure(IllegalStateException(when {
            last is TimeoutCancellationException -> "A IA demorou demais para responder. Tente de novo."
            "429" in msg || "quota" in msg.lowercase() -> "O limite gratuito da IA foi atingido. Tente mais tarde."
            "PERMISSION_DENIED" in msg || "has not been used" in msg || "403" in msg -> "A IA ainda não está habilitada para este app no Firebase."
            "Unable to resolve host" in msg || "network" in msg.lowercase() -> "Sem conexão com a internet."
            else -> "Não foi possível falar com a IA agora."
        }))
    }

    suspend fun ask(history: List<ChatMsg>, question: String): Result<String> = run { m ->
        val chat = m.startChat(history.takeLast(16).map { h -> content(role = if (h.fromUser) "user" else "model") { text(h.text) } })
        chat.sendMessage(question).text
    }

    suspend fun explainChapter(bookName: String, chapter: Int, text: String): Result<String> = run { m ->
        m.generateContent("""Explique o capítulo $bookName $chapter para quem está estudando a Bíblia.
Organize assim, com estes títulos em linhas próprias:
Resumo
Contexto
Estrutura do capítulo (blocos de versículos com uma frase cada)
Personagens e lugares
Lições e aplicação
Versículos-chave
Seja fiel ao texto. Texto do capítulo (Bíblia Livre):
${text.take(14000)}""").text
    }

    suspend fun explainVerses(label: String, text: String, chapterContext: String): Result<String> = run { m ->
        m.generateContent("""Explique $label de forma clara: significado, contexto no capítulo, palavras importantes no original (hebraico/grego) quando for útil, referências cruzadas e aplicação prática. Seja objetivo (até ~250 palavras).
Texto: $text
Contexto do capítulo: ${chapterContext.take(6000)}""").text
    }

    suspend fun explainCharacter(name: String): Result<String> = run { m ->
        m.generateContent("Faça um estudo mais aprofundado sobre o personagem bíblico $name: contexto histórico, principais acontecimentos em ordem, traços de caráter, falhas e virtudes, lições, e onde aparece na Bíblia (com referências). Até ~400 palavras.").text
    }

    suspend fun devote(label: String, text: String): Result<String> = run { m ->
        m.generateContent("""Escreva um devocional breve (até 250 palavras) em português do Brasil sobre $label.
Texto: $text
Organize com estes títulos em linhas próprias:
Reflexão
Para pensar
Oração
A oração deve ser em primeira pessoa, simples e evangélica. Seja fiel ao texto, sem inventar doutrinas.""").text
    }

    suspend fun define(word: String, verseLabel: String, verseText: String): Result<String> = run { m ->
        m.generateContent("""Explique o sentido da palavra ou expressão "$word" no contexto bíblico, em português do Brasil (até 180 palavras).
Se for hebraico ou grego relevante, cite o termo original e o significado. Dê 1 ou 2 referências cruzadas.
Versículo: $verseLabel — $verseText
Não invente citações.""").text
    }
}
