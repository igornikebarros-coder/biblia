package com.igor.biblia.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.ThemeMode
import com.igor.biblia.data.BibleDb
import com.igor.biblia.data.Books
import com.igor.biblia.data.Verse
import com.igor.biblia.openReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ---------------- Buscar ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(vm: AppViewModel, nav: NavHostController) {
    val en = vm.translation.collectAsState().value.english
    var q by rememberSaveable { mutableStateOf("") }
    var testament by rememberSaveable { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<Verse>?>(null) }
    val focus = LocalFocusManager.current
    LaunchedEffect(q, testament) {
        if (q.trim().length < 3) { results = null; return@LaunchedEffect }
        delay(350)
        results = withContext(Dispatchers.IO) { vm.bible.search(q, testament) }
    }
    val words = remember(q) { BibleDb.plain(q).split(Regex("\\s+")).filter { it.length >= 2 } }
    Scaffold(topBar = { TopAppBar(title = { Text("Buscar", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                placeholder = { Text("Palavras ou frase (ex.: amor paciente)") }, leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Filled.Close, "Limpar") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                shape = RoundedCornerShape(28.dp))
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Toda a Bíblia", "AT", "NT").forEachIndexed { i, l -> FilterChip(testament == i, { testament = i }, label = { Text(l) }) }
            }
            val r = results
            when {
                r == null -> Text("Digite pelo menos 3 letras. A busca ignora acentos.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                r.isEmpty() -> Text("Nenhum versículo encontrado.", Modifier.padding(16.dp))
                else -> {
                    Text(if (r.size >= 300) "Mostrando os primeiros 300 resultados" else "${r.size} resultado(s)", Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(r, key = { it.id }) { v ->
                            Surface(onClick = { nav.openReader(v.book, v.chapter, v.verse) }, shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("${Books.byId(v.book).title(en)} ${v.chapter}:${v.verse}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(highlightWords(v.text, words, MaterialTheme.colorScheme.primary), style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Serif)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun highlightWords(text: String, words: List<String>, color: androidx.compose.ui.graphics.Color) = buildAnnotatedString {
    val plain = BibleDb.plain(text)
    val marks = BooleanArray(text.length)
    if (plain.length == text.length) words.forEach { w -> var i = plain.indexOf(w); while (i >= 0) { for (k in i until i + w.length) marks[k] = true; i = plain.indexOf(w, i + 1) } }
    var i = 0
    while (i < text.length) {
        val m = marks[i]; var j = i; while (j < text.length && marks[j] == m) j++
        if (m) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color)) { append(text.substring(i, j)) } else append(text.substring(i, j))
        i = j
    }
}

// ---------------- Assistente ----------------
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(vm: AppViewModel) {
    val msgs by vm.chat.collectAsState()
    val busy by vm.chatBusy.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(msgs.size, busy) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size + if (busy) 1 else 0) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Assistente", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
            actions = { if (msgs.isNotEmpty()) IconButton({ vm.clearChat() }) { Icon(Icons.Outlined.DeleteSweep, "Nova conversa") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    if (msgs.isEmpty()) Column {
                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        Text("Pergunte sobre a Bíblia", style = MaterialTheme.typography.headlineSmall, fontFamily = FontFamily.Serif)
                        Text("Contexto de passagens, personagens, temas, história e significado das palavras.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("O que a Bíblia diz sobre ansiedade?", "Quem foi o rei Davi?", "Explique a parábola do filho pródigo",
                                "Qual a diferença entre os 4 evangelhos?", "O que significa graça?", "Monte um plano de leitura de 30 dias")
                                .forEach { s -> SuggestionChip(onClick = { vm.sendChat(s) }, label = { Text(s) }) }
                        }
                    }
                }
                items(msgs.size) { i ->
                    val m = msgs[i]
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(shape = RoundedCornerShape(18.dp),
                            color = if (m.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.widthIn(max = 320.dp)) {
                            if (m.fromUser) Text(m.text, Modifier.padding(12.dp)) else AiText(m.text, Modifier.padding(12.dp))
                        }
                    }
                }
                if (busy) item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Text("Pensando…")
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Escreva sua pergunta") }, maxLines = 4, shape = RoundedCornerShape(24.dp))
                Spacer(Modifier.width(8.dp))
                FilledIconButton({ vm.sendChat(input); input = "" }, enabled = input.isNotBlank() && !busy) { Icon(Icons.AutoMirrored.Filled.Send, "Enviar") }
            }
            Text("Respostas geradas por IA podem conter erros. Confira na Bíblia.", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------- Mais ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(vm: AppViewModel, nav: NavHostController) {
    val user by vm.user.collectAsState()
    val syncing by vm.syncing.collectAsState()
    val ann by vm.annotations.collectAsState()
    val activity = LocalContext.current as Activity
    Scaffold(topBar = { TopAppBar(title = { Text("Mais", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    if (user == null) {
                        Text("Conta", style = MaterialTheme.typography.titleMedium)
                        Text("Entre com o Google para salvar favoritos, destaques, notas e pedidos de oração na nuvem e usar em outros aparelhos. A leitura funciona sem login.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        Button({ vm.signInWithGoogle(activity) }, Modifier.fillMaxWidth()) { Text("G", fontWeight = FontWeight.Bold); Spacer(Modifier.width(10.dp)); Text("Entrar com Google") }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                Text((user!!.displayName ?: user!!.email ?: "?").take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(user!!.displayName ?: "Conectado", style = MaterialTheme.typography.titleMedium)
                                Text(user!!.email ?: "", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row {
                            TextButton({ vm.sync() }, enabled = !syncing) { Icon(Icons.Outlined.Sync, null); Spacer(Modifier.width(6.dp)); Text(if (syncing) "Sincronizando…" else "Sincronizar") }
                            Spacer(Modifier.weight(1f))
                            TextButton({ vm.logout() }) { Icon(Icons.AutoMirrored.Outlined.Logout, null); Spacer(Modifier.width(6.dp)); Text("Sair") }
                        }
                    }
                }
            }
            SectionTitle("Leitura e oração")
            ListItem(headlineContent = { Text("Planos de leitura") }, supportingContent = { Text("Bíblia em 1 ano, NT em 90 dias, Salmos e Provérbios") },
                leadingContent = { Icon(Icons.Outlined.AutoStories, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("planos") })
            ListItem(headlineContent = { Text("Diário de oração") }, supportingContent = { Text("Pedidos, respostas e sincronização na conta") },
                leadingContent = { Icon(Icons.Outlined.VolunteerActivism, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("oracoes") })
            ListItem(headlineContent = { Text("Devocional do dia") }, supportingContent = { Text("Reflexão e oração sobre o versículo de hoje") },
                leadingContent = { Icon(Icons.Outlined.AutoAwesome, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("devocional") })
            SectionTitle("Minhas anotações")
            val favs = ann.values.count { it.fav }; val notes = ann.values.count { it.note.isNotBlank() }; val hls = ann.values.count { it.color > 0 }
            ListItem(headlineContent = { Text("Favoritos, destaques e notas") }, supportingContent = { Text("$favs favoritos · $hls destaques · $notes notas") },
                leadingContent = { Icon(Icons.Outlined.Bookmarks, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("anotacoes") })
            SectionTitle("Personalizar")
            ListItem(headlineContent = { Text("Ajustes") }, supportingContent = { Text("Tema, cores, tradução, fonte, versículo do dia e widgets") },
                leadingContent = { Icon(Icons.Outlined.Palette, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("ajustes") })
            SectionTitle("Aplicativo")
            ListItem(headlineContent = { Text("Sobre e créditos") }, supportingContent = { Text("Tradução, licença e versão") },
                leadingContent = { Icon(Icons.Outlined.Info, null) }, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("sobre") })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsScreen(vm: AppViewModel, nav: NavHostController) {
    val en = vm.translation.collectAsState().value.english
    val ann by vm.annotations.collectAsState()
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val ids = ann.values.filter { when (filter) { 1 -> it.fav; 2 -> it.color > 0; 3 -> it.note.isNotBlank(); else -> true } }.map { it.verseId }.sorted()
    var verses by remember { mutableStateOf<Map<Int, Verse>>(emptyMap()) }
    LaunchedEffect(ann) { verses = withContext(Dispatchers.IO) { vm.bible.verses(ann.keys).associateBy { it.id } } }
    val dark = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1.2f }
    Scaffold(topBar = { TopAppBar(title = { Text("Anotações") }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Todas", "Favoritos", "Destaques", "Notas").forEachIndexed { i, l -> FilterChip(filter == i, { filter = i }, label = { Text(l) }) }
            }
            if (ids.isEmpty()) Text("Nada por aqui ainda. No leitor, toque em um versículo para favoritar, destacar ou anotar.", Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ids, key = { it }) { id ->
                    val a = ann[id]!!; val v = verses[id]
                    Surface(onClick = { nav.openReader(Books.bookOf(id), Books.chapterOf(id), Books.verseOf(id)) }, shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(Books.label(id, en), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                                if (a.color > 0) Box(Modifier.size(14.dp).clip(CircleShape).background(HighlightColors[a.color - 1]))
                                if (a.fav) Icon(Icons.Filled.Bookmark, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(v?.text ?: "", fontFamily = FontFamily.Serif, style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.background(highlight(a.color, dark)))
                            if (a.note.isNotBlank()) Text("📝 ${a.note}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    fun open(url: String) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    Scaffold(topBar = { TopAppBar(title = { Text("Sobre") }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Bíblia Estudo", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
            Text("Versão $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
            SectionTitle("Traduções da Bíblia")
            com.igor.biblia.data.Translations.all.forEach { t ->
                Text(t.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                Text(t.description, style = MaterialTheme.typography.bodySmall)
                Text(t.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton({ open(t.url) }, contentPadding = PaddingValues(0.dp)) { Text(t.url, style = MaterialTheme.typography.labelSmall) }
            }
            Text("Os textos foram convertidos para banco de dados sem alterações de conteúdo (apenas espaços). Na Bíblia Livre, colchetes indicam palavras acrescentadas pelos tradutores. Licenças: creativecommons.org/licenses/by/3.0/br e creativecommons.org/licenses/by-sa/4.0.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            SectionTitle("Fontes")
            Text("Literata, Lora, Merriweather, Lexend e Atkinson Hyperlegible — SIL Open Font License 1.1 (Google Fonts).", style = MaterialTheme.typography.bodySmall)
            SectionTitle("Conteúdo de estudo")
            Text("As introduções dos livros e os perfis de personagens foram escritos para este app. As explicações de capítulos, versículos e o Assistente usam IA (Google Gemini via Firebase AI Logic) e ficam guardadas no aparelho depois de geradas. Textos gerados por IA podem conter erros: confira sempre com a Bíblia.",
                style = MaterialTheme.typography.bodyMedium)
            SectionTitle("Privacidade")
            Text("Sem login, tudo fica só no aparelho. Com login Google, seus favoritos, destaques e notas são guardados na sua conta (Firebase) e só você tem acesso.",
                style = MaterialTheme.typography.bodyMedium)
            SectionTitle("Código")
            TextButton({ open("https://github.com/igornikebarros-coder/biblia") }) { Text("github.com/igornikebarros-coder/biblia") }
        }
    }
}
