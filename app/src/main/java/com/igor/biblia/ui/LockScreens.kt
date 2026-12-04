package com.igor.biblia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.data.Books
import com.igor.biblia.data.Daily
import com.igor.biblia.data.Verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockVersePickerScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val tr by vm.translation.collectAsState()
    val en = tr.english
    val ann by vm.annotations.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var bookId by rememberSaveable { mutableIntStateOf(0) }
    var chapter by rememberSaveable { mutableIntStateOf(0) }

    fun pick(id: Int) { vm.setLockVerse(id); nav.popBackStack() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Versículo da tela de bloqueio", maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold) },
            navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0; bookId = 0; chapter = 0 }, text = { Text("Bíblia") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Favoritos") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Lista curta") })
            }
            when (tab) {
                0 -> when {
                    bookId == 0 -> LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp)) {
                        item { SectionTitle("Antigo Testamento") }
                        items(Books.all.filter { it.oldTestament }, key = { it.id }) { b ->
                            ListItem(headlineContent = { Text(b.title(en)) },
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { bookId = b.id },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background))
                        }
                        item { SectionTitle("Novo Testamento") }
                        items(Books.all.filter { !it.oldTestament }, key = { it.id }) { b ->
                            ListItem(headlineContent = { Text(b.title(en)) },
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { bookId = b.id },
                                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background))
                        }
                    }
                    chapter == 0 -> {
                        val b = Books.byId(bookId)
                        Column {
                            TextButton({ bookId = 0 }) { Text("‹ ${b.title(en)}") }
                            LazyVerticalGrid(GridCells.Adaptive(56.dp), contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items((1..b.chapters).toList()) { c ->
                                    Surface(onClick = { chapter = c }, shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.aspectRatio(1f)) {
                                        BoxCenter(c)
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val b = Books.byId(bookId)
                        var verses by remember(bookId, chapter, tr.id) { mutableStateOf<List<Verse>>(emptyList()) }
                        LaunchedEffect(bookId, chapter, tr.id) {
                            verses = withContext(Dispatchers.IO) { vm.bible.chapter(bookId, chapter) }
                        }
                        Column {
                            TextButton({ chapter = 0 }) { Text("‹ ${b.title(en)} $chapter") }
                            VersePickList(verses, en, onPick = { pick(it) })
                        }
                    }
                }
                1 -> {
                    val favIds = ann.values.filter { it.fav }.map { it.verseId }.sorted()
                    var verses by remember(favIds, tr.id) { mutableStateOf<List<Verse>>(emptyList()) }
                    LaunchedEffect(favIds, tr.id) {
                        verses = withContext(Dispatchers.IO) { vm.bible.verses(favIds) }
                    }
                    if (favIds.isEmpty()) Text("Nenhum favorito ainda. Marque um versículo com a estrela na leitura.",
                        Modifier.padding(20.dp), style = MaterialTheme.typography.bodyMedium)
                    else VersePickList(verses, en, onPick = { pick(it) })
                }
                else -> {
                    val refs = remember { Daily.curatedShortRefs(ctx) }
                    var verses by remember(tr.id) { mutableStateOf<List<Verse>>(emptyList()) }
                    LaunchedEffect(tr.id) {
                        verses = withContext(Dispatchers.IO) {
                            val ids = refs.map { Books.verseId(it.book, it.chapter, it.from) }
                            vm.bible.verses(ids)
                        }
                    }
                    VersePickList(verses, en, onPick = { pick(it) })
                }
            }
        }
    }
}

@Composable
private fun BoxCenter(c: Int) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Text("$c", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun VersePickList(verses: List<Verse>, en: Boolean, onPick: (Int) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(verses, key = { it.id }) { v ->
            val long = v.text.length > Daily.LOCK_PAGE_WARN
            ElevatedCard(onClick = { onPick(v.id) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(Books.label(v.id, en), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(v.text, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Serif, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    if (long) Text("Versículo longo: aparece completo, em páginas que se alternam", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
