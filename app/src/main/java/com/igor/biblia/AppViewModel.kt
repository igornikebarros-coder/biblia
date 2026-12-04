package com.igor.biblia

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.igor.biblia.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

enum class ThemeMode(val label: String) { SISTEMA("Sistema"), CLARO("Claro"), ESCURO("Escuro"), AMOLED("AMOLED") }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val study = StudyContent(app)
    private val userDb = UserDb(app)
    private val prefs = app.getSharedPreferences("biblia", Context.MODE_PRIVATE)
    private val auth = FirebaseAuth.getInstance()
    private val fs by lazy { FirebaseFirestore.getInstance() }

    val theme = MutableStateFlow(runCatching { ThemeMode.valueOf(prefs.getString("theme", "SISTEMA")!!) }.getOrDefault(ThemeMode.SISTEMA))
    val fontSize = MutableStateFlow(prefs.getFloat("font", 18f))
    val translation = MutableStateFlow(Translations.byId(prefs.getString("translation", "livre") ?: "livre"))
    val bible: BibleDb get() = BibleDb.get(getApplication(), translation.value.id)
    val accent = MutableStateFlow(com.igor.biblia.ui.Accent.byName(prefs.getString("accent", null)))
    val readingFont = MutableStateFlow(com.igor.biblia.ui.ReadingFont.byName(prefs.getString("readingFont", null)))
    val lineSpacing = MutableStateFlow(prefs.getFloat("lineSpacing", 1.55f))
    val dailyEnabled = MutableStateFlow(prefs.getBoolean("daily", false))
    val dailyTime = MutableStateFlow(prefs.getInt("dailyHour", 8) to prefs.getInt("dailyMinute", 0))
    val widgetTranslucent = MutableStateFlow(prefs.getBoolean("widgetTranslucent", false))
    val lastBook = MutableStateFlow(prefs.getInt("lastBook", 0))
    val lastChapter = MutableStateFlow(prefs.getInt("lastChapter", 1))

    private val _ann = MutableStateFlow<Map<Int, VerseMark>>(emptyMap())
    val annotations: StateFlow<Map<Int, VerseMark>> = _ann

    val user = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val message = MutableStateFlow<String?>(null)
    val syncing = MutableStateFlow(false)

    val chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    val chatBusy = MutableStateFlow(false)

    init {
        viewModelScope.launch(Dispatchers.IO) { reloadAnn() }
        Daily.schedule(app)
        auth.addAuthStateListener { a ->
            user.value = a.currentUser
            if (a.currentUser != null) sync()
        }
    }

    private fun reloadAnn() { _ann.value = userDb.all().associateBy { it.verseId } }

    // ---------- Preferências ----------
    fun setTheme(t: ThemeMode) { theme.value = t; prefs.edit().putString("theme", t.name).apply() }
    fun setTranslation(t: Translation) {
        translation.value = t; prefs.edit().putString("translation", t.id).apply(); refreshWidgets()
    }
    fun setAccent(a: com.igor.biblia.ui.Accent) { accent.value = a; prefs.edit().putString("accent", a.name).apply(); refreshWidgets() }
    fun setReadingFont(f: com.igor.biblia.ui.ReadingFont) { readingFont.value = f; prefs.edit().putString("readingFont", f.name).apply() }
    fun setLineSpacing(v: Float) { val x = v.coerceIn(1.2f, 2.2f); lineSpacing.value = x; prefs.edit().putFloat("lineSpacing", x).apply() }
    fun setDaily(on: Boolean) {
        dailyEnabled.value = on; prefs.edit().putBoolean("daily", on).apply(); Daily.schedule(getApplication())
    }
    fun setDailyTime(h: Int, m: Int) {
        dailyTime.value = h to m; prefs.edit().putInt("dailyHour", h).putInt("dailyMinute", m).apply(); Daily.schedule(getApplication())
    }
    fun setWidgetTranslucent(on: Boolean) { widgetTranslucent.value = on; prefs.edit().putBoolean("widgetTranslucent", on).apply(); refreshWidgets() }
    fun refreshWidgets() = viewModelScope.launch(Dispatchers.IO) { runCatching { com.igor.biblia.widget.Widgets.updateAll(getApplication()) } }
    fun testNotification() = Daily.notify(getApplication())

    fun setFont(s: Float) { val v = s.coerceIn(13f, 32f); fontSize.value = v; prefs.edit().putFloat("font", v).apply() }
    fun setLastRead(book: Int, chapter: Int) {
        lastBook.value = book; lastChapter.value = chapter
        prefs.edit().putInt("lastBook", book).putInt("lastChapter", chapter).apply()
    }

    // ---------- Anotações ----------
    fun ann(id: Int): VerseMark = _ann.value[id] ?: VerseMark(id, false, 0, "", 0)

    fun update(ids: Collection<Int>, change: (VerseMark) -> VerseMark) = viewModelScope.launch(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val changed = ids.map { change(ann(it)).copy(updated = now) }
        changed.forEach { userDb.put(it.copy(deleted = it.isEmpty)) }
        reloadAnn()
        push()
    }

    fun toggleFav(ids: Collection<Int>) {
        val makeFav = ids.any { !ann(it).fav }
        update(ids) { it.copy(fav = makeFav) }
    }
    fun setColor(ids: Collection<Int>, color: Int) = update(ids) { it.copy(color = color) }
    fun setNote(id: Int, note: String) = update(listOf(id)) { it.copy(note = note.trim()) }

    // ---------- Login Google + sincronização ----------
    fun signInWithGoogle(activity: Activity) = viewModelScope.launch {
        try {
            val webClientId = activity.getString(R.string.default_web_client_id)
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
                .build()
            val cred = CredentialManager.create(activity).getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val g = GoogleIdTokenCredential.createFrom(cred.data)
                auth.signInWithCredential(GoogleAuthProvider.getCredential(g.idToken, null)).await()
                message.value = "Conectado. Suas anotações serão sincronizadas."
            } else message.value = "Não foi possível entrar com o Google."
        } catch (e: GetCredentialCancellationException) {
        } catch (e: NoCredentialException) {
            message.value = "Nenhuma conta Google encontrada no aparelho."
        } catch (e: Exception) {
            message.value = "Falha no login: ${e.message ?: "erro desconhecido"}"
        }
    }

    fun logout() { auth.signOut(); message.value = "Você saiu. Suas anotações continuam salvas neste aparelho." }

    private fun col(uid: String) = fs.collection("users").document(uid).collection("biblia")

    fun sync() = viewModelScope.launch(Dispatchers.IO) {
        val uid = auth.currentUser?.uid ?: return@launch
        syncing.value = true
        try {
            val snap = col(uid).get().await()
            for (d in snap.documents) {
                val id = d.id.toIntOrNull() ?: continue
                val remote = VerseMark(id, d.getBoolean("fav") ?: false, (d.getLong("color") ?: 0).toInt(), d.getString("note") ?: "",
                    d.getLong("updated") ?: 0, d.getBoolean("deleted") ?: false)
                val local = userDb.get(id)
                if (local == null || remote.updated > local.updated) userDb.put(remote, dirty = false)
            }
            reloadAnn()
            pushNow(uid)
        } catch (e: Exception) {
            message.value = "Não foi possível sincronizar agora."
        } finally { syncing.value = false }
    }

    private fun push() { val uid = auth.currentUser?.uid ?: return; viewModelScope.launch(Dispatchers.IO) { runCatching { pushNow(uid) } } }

    private suspend fun pushNow(uid: String) {
        val dirty = userDb.dirty()
        if (dirty.isEmpty()) return
        dirty.chunked(400).forEach { chunk ->
            val batch = fs.batch()
            chunk.forEach { a ->
                batch.set(col(uid).document(a.verseId.toString()), mapOf(
                    "fav" to a.fav, "color" to a.color, "note" to a.note, "updated" to a.updated, "deleted" to (a.deleted || a.isEmpty)))
            }
            batch.commit().await()
            userDb.markClean(chunk.map { it.verseId })
        }
    }

    // ---------- IA ----------
    fun cachedExplanation(key: String) = userDb.explanation(key)

    suspend fun explainChapter(book: Int, chapter: Int, force: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        val key = "cap:$book:$chapter"
        if (!force) userDb.explanation(key)?.let { return@withContext Result.success(it) }
        val text = bible.chapter(book, chapter).joinToString("\n") { "${it.verse} ${it.text}" }
        BibleAi.explainChapter(Books.byId(book).name, chapter, text).onSuccess { userDb.saveExplanation(key, it) }
    }

    suspend fun explainVerses(ids: List<Int>): Result<String> = withContext(Dispatchers.IO) {
        val sorted = ids.sorted()
        val key = "vs:" + sorted.joinToString(",")
        userDb.explanation(key)?.let { return@withContext Result.success(it) }
        val vs = bible.verses(sorted)
        if (vs.isEmpty()) return@withContext Result.failure(IllegalStateException("Nada selecionado."))
        val f = vs.first()
        val label = Books.byId(f.book).name + " ${f.chapter}:" + vs.joinToString(",") { "${it.verse}" }
        val ctx = bible.chapter(f.book, f.chapter).joinToString(" ") { "${it.verse} ${it.text}" }
        BibleAi.explainVerses(label, vs.joinToString(" ") { "${it.verse} ${it.text}" }, ctx).onSuccess { userDb.saveExplanation(key, it) }
    }

    suspend fun explainCharacter(name: String): Result<String> = withContext(Dispatchers.IO) {
        val key = "pers:$name"
        userDb.explanation(key)?.let { return@withContext Result.success(it) }
        BibleAi.explainCharacter(name).onSuccess { userDb.saveExplanation(key, it) }
    }

    fun sendChat(text: String) {
        val q = text.trim(); if (q.isEmpty() || chatBusy.value) return
        val history = chat.value
        chat.value = history + ChatMsg(true, q)
        chatBusy.value = true
        viewModelScope.launch {
            val r = BibleAi.ask(history, q)
            chat.value = chat.value + ChatMsg(false, r.getOrElse { "⚠️ " + (it.message ?: "Erro") })
            chatBusy.value = false
        }
    }
    fun clearChat() { chat.value = emptyList() }
}
