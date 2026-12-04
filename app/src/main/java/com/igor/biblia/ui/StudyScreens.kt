package com.igor.biblia.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.data.BibleDb
import com.igor.biblia.data.Books
import com.igor.biblia.data.Ref
import com.igor.biblia.openReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(vm: AppViewModel, nav: NavHostController) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var q by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { TopAppBar(title = { Text("Estudo", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Personagens") }, icon = { Icon(Icons.Outlined.Groups, null) })
                Tab(tab == 1, { tab = 1 }, text = { Text("Livros") }, icon = { Icon(Icons.Outlined.LibraryBooks, null) })
                Tab(tab == 2, { tab = 2 }, text = { Text("Ferramentas") }, icon = { Icon(Icons.Outlined.AutoAwesome, null) })
            }
            AnimatedContent(tab, transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) { dir * it / 5 } + fadeIn()) togetherWith (slideOutHorizontally { -dir * it / 5 } + fadeOut())
            }, label = "studyTab") { tab ->
            Column {
            if (tab == 0) {
                OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 4.dp), singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Buscar personagem") }, shape = RoundedCornerShape(28.dp))
                val list = vm.study.characters.withIndex().filter { q.isBlank() || BibleDb.plain(it.value.name + " " + it.value.title).contains(BibleDb.plain(q)) }
                LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(list, key = { it.index }) { (i, c) ->
                        val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ElevatedCard(onClick = { nav.navigate("personagem/$i") }, interactionSource = src, modifier = Modifier.fillMaxWidth().pressScale(src).animateItem()) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    SuggestionChip(onClick = {}, label = { Text(c.testament) })
                                }
                                Text(c.title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                Text(c.summary, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else if (tab == 1) {
                LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp)) {
                    item { SectionTitle("Antigo Testamento") }
                    items(Books.all.filter { it.oldTestament }, key = { it.id }) { b -> BookRow(vm, nav, b.id) }
                    item { SectionTitle("Novo Testamento") }
                    items(Books.all.filter { !it.oldTestament }, key = { it.id }) { b -> BookRow(vm, nav, b.id) }
                }
            } else ToolGrid(nav)
            }
            }
        }
    }
}

@Composable
private fun BookRow(vm: AppViewModel, nav: NavHostController, id: Int) {
    val b = Books.byId(id); val i = vm.study.intro(id)
    val en = vm.translation.collectAsState().value.english
    ListItem(headlineContent = { Text(b.title(en), fontWeight = FontWeight.Medium) }, supportingContent = { Text(i?.theme ?: "", maxLines = 1) },
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("livro/$id") },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background))
}

@Composable
private fun RefCard(vm: AppViewModel, nav: NavHostController, refStr: String) {
    val r = remember(refStr) { Ref.parse(refStr) } ?: return
    var text by remember(refStr) { mutableStateOf("") }
    LaunchedEffect(refStr) { text = withContext(Dispatchers.IO) { vm.bible.ref(r).joinToString(" ") { if (r.to != r.from) "${it.verse} ${it.text}" else it.text } } }
    Surface(onClick = { nav.openReader(r.book, r.chapter, r.from) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(r.label(vm.translation.collectAsState().value.english), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text("“$text”", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterScreen(vm: AppViewModel, nav: NavHostController, index: Int) {
    val c = vm.study.characters.getOrNull(index) ?: return
    var deep by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = { TopAppBar(title = { Text(c.name) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(c.name, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
            Text(c.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            SectionTitle("Quem foi")
            Text(c.summary, style = MaterialTheme.typography.bodyLarge)
            SectionTitle("Onde aparece")
            Text(c.appears, style = MaterialTheme.typography.bodyMedium)
            SectionTitle("Versículos-chave")
            c.verses.forEach { RefCard(vm, nav, it) }
            SectionTitle("Estudo aprofundado")
            if (!deep) FilledTonalButton({ deep = true }) { Icon(Icons.Outlined.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Gerar estudo com IA") }
            else AiBlock(key = "pers${c.name}", load = { vm.explainCharacter(c.name) }, regenerable = false)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookIntroScreen(vm: AppViewModel, nav: NavHostController, bookId: Int) {
    val b = Books.byId(bookId); val i = vm.study.intro(bookId)
    val en = vm.translation.collectAsState().value.english
    Scaffold(topBar = { TopAppBar(title = { Text(b.title(en)) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(b.title(en), style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
            Text(if (b.oldTestament) "Antigo Testamento · ${b.chapters} capítulos" else "Novo Testamento · ${b.chapters} capítulos",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (i != null) {
                SectionTitle("Tema"); Text(i.theme, style = MaterialTheme.typography.titleMedium)
                SectionTitle("Autor e data"); Text("${i.author}\n${i.date}", style = MaterialTheme.typography.bodyMedium)
                SectionTitle("Resumo"); Text(i.summary, style = MaterialTheme.typography.bodyLarge)
                SectionTitle("Versículo-chave"); RefCard(vm, nav, i.key)
            }
            Spacer(Modifier.height(16.dp))
            Button({ nav.openReader(bookId, 1) }, Modifier.fillMaxWidth()) { Text("Começar a ler ${b.title(en)}") }
            SectionTitle("Capítulos")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..b.chapters).forEach { ch ->
                    Surface(onClick = { nav.openReader(bookId, ch) }, shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(48.dp)) { Box(contentAlignment = Alignment.Center) { Text("$ch") } }
                }
            }
        }
    }
}
