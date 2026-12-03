package com.igor.biblia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.data.Books
import com.igor.biblia.data.Verse
import com.igor.biblia.openReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BooksScreen(vm: AppViewModel, nav: NavHostController) {
    var testament by rememberSaveable { mutableIntStateOf(0) }
    val lastBook by vm.lastBook.collectAsState()
    val lastChapter by vm.lastChapter.collectAsState()
    Scaffold(topBar = { TopAppBar(title = { Text("Bíblia Sagrada", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp)) {
            item {
                val b = if (lastBook > 0) Books.byId(lastBook) else null
                Card(
                    onClick = { if (b != null) nav.openReader(b.id, lastChapter) else nav.openReader(1, 1) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (b != null) "Continuar lendo" else "Comece a ler", style = MaterialTheme.typography.labelLarge)
                            Text(if (b != null) "${b.name} $lastChapter" else "Gênesis 1", style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
                Spacer(Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Antigo Testamento", "Novo Testamento").forEachIndexed { i, l ->
                        SegmentedButton(selected = testament == i, onClick = { testament = i }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(l, maxLines = 1) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            items(Books.all.filter { it.oldTestament == (testament == 0) }, key = { it.id }) { b ->
                ListItem(
                    headlineContent = { Text(b.name, fontWeight = FontWeight.Medium) },
                    supportingContent = { Text(vm.study.intro(b.id)?.theme ?: "", maxLines = 1, style = MaterialTheme.typography.bodySmall) },
                    leadingContent = {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Text(b.abbr, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    },
                    trailingContent = { Text("${b.chapters} cap.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { nav.navigate("capitulos/${b.id}") },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersScreen(vm: AppViewModel, nav: NavHostController, bookId: Int) {
    val b = Books.byId(bookId)
    Scaffold(topBar = {
        TopAppBar(title = { Text(b.name) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            actions = { TextButton({ nav.navigate("livro/$bookId") }) { Icon(Icons.Outlined.Info, null); Spacer(Modifier.width(4.dp)); Text("Introdução") } })
    }) { pad ->
        LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items((1..b.chapters).toList()) { c ->
                Surface(onClick = { nav.openReader(bookId, c) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.aspectRatio(1f)) {
                    Box(contentAlignment = Alignment.Center) { Text("$c", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(vm: AppViewModel, nav: NavHostController, bookId: Int, chapter: Int, focusVerse: Int) {
    val b = Books.byId(bookId)
    val ctx = LocalContext.current
    var verses by remember(bookId, chapter) { mutableStateOf<List<Verse>>(emptyList()) }
    LaunchedEffect(bookId, chapter) {
        verses = withContext(Dispatchers.IO) { vm.bible.chapter(bookId, chapter) }
        vm.setLastRead(bookId, chapter)
    }
    val ann by vm.annotations.collectAsState()
    val font by vm.fontSize.collectAsState()
    val dark = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1.2f }
    var selected by remember(bookId, chapter) { mutableStateOf(setOf<Int>()) }
    var showExplainChapter by remember { mutableStateOf(false) }
    var showExplainVerses by remember { mutableStateOf<List<Int>?>(null) }
    var noteFor by remember { mutableStateOf<Int?>(null) }
    var fontMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(verses, focusVerse) {
        if (focusVerse > 0 && verses.isNotEmpty()) { listState.scrollToItem((focusVerse - 1).coerceAtMost(verses.size - 1) + 1); selected = setOf(Books.verseId(bookId, chapter, focusVerse)) }
    }
    fun go(c: Int) {
        val (nb, nc) = when {
            c < 1 -> if (bookId > 1) (bookId - 1) to Books.byId(bookId - 1).chapters else return
            c > b.chapters -> if (bookId < 66) (bookId + 1) to 1 else return
            else -> bookId to c
        }
        nav.navigate("ler/$nb/$nc?v=0") { popUpTo("ler/{b}/{c}?v={v}") { inclusive = true } }
    }
    val selText = { verses.filter { it.id in selected }.let { vs -> vs.joinToString(" ") { "${it.verse} ${it.text}" } + "\n— ${b.name} $chapter:" + vs.joinToString(",") { "${it.verse}" } + " (Bíblia Livre)" } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${b.name} $chapter", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { nav.navigate("capitulos/$bookId") }) },
                navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    IconButton({ showExplainChapter = true }) { Icon(Icons.Outlined.Lightbulb, "Entender o capítulo") }
                    Box {
                        IconButton({ fontMenu = true }) { Icon(Icons.Outlined.FormatSize, "Tamanho da letra") }
                        DropdownMenu(fontMenu, { fontMenu = false }) {
                            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ vm.setFont(font - 1) }) { Text("A−", fontSize = 15.sp) }
                                Text("${font.toInt()}", Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium)
                                IconButton({ vm.setFont(font + 1) }) { Text("A+", fontSize = 20.sp) }
                            }
                        }
                    }
                })
        },
        bottomBar = {
            if (selected.isNotEmpty()) {
                Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            HighlightColors.forEachIndexed { i, c ->
                                Box(Modifier.size(30.dp).clip(CircleShape).background(c).clickable { vm.setColor(selected, i + 1); selected = emptySet() })
                            }
                            Box(Modifier.size(30.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable { vm.setColor(selected, 0); selected = emptySet() },
                                contentAlignment = Alignment.Center) { Icon(Icons.Outlined.FormatColorReset, "Remover destaque", Modifier.size(18.dp)) }
                            Spacer(Modifier.weight(1f))
                            Text("${selected.size} sel.", style = MaterialTheme.typography.labelMedium)
                            IconButton({ selected = emptySet() }, Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Limpar seleção") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            val allFav = selected.all { ann[it]?.fav == true }
                            Action(if (allFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, "Favoritar") { vm.toggleFav(selected); selected = emptySet() }
                            Action(Icons.Outlined.EditNote, "Nota") { noteFor = selected.min() }
                            Action(Icons.Outlined.ContentCopy, "Copiar") { copyText(ctx, selText()); selected = emptySet() }
                            Action(Icons.Outlined.Share, "Enviar") { shareText(ctx, selText()) }
                            Action(Icons.Outlined.AutoAwesome, "Explicar") { showExplainVerses = selected.toList() }
                        }
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton({ go(chapter - 1) }, enabled = !(bookId == 1 && chapter == 1)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Capítulo anterior") }
                    Spacer(Modifier.weight(1f))
                    AssistChip(onClick = { showExplainChapter = true }, label = { Text("Entender o capítulo") }, leadingIcon = { Icon(Icons.Outlined.Lightbulb, null, Modifier.size(18.dp)) })
                    Spacer(Modifier.weight(1f))
                    FilledTonalIconButton({ go(chapter + 1) }, enabled = !(bookId == 66 && chapter == b.chapters)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo capítulo") }
                }
            }
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), state = listState, contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 32.dp)) {
            item {
                Text("Capítulo $chapter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            items(verses, key = { it.id }) { v ->
                val a = ann[v.id]
                val isSel = v.id in selected
                val bg = when { isSel -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f); a != null -> highlight(a.color, dark); else -> androidx.compose.ui.graphics.Color.Transparent }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg)
                    .clickable { selected = if (isSel) selected - v.id else selected + v.id }.padding(horizontal = 6.dp, vertical = 4.dp)) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = 0.62.em, baselineShift = BaselineShift.Superscript, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append("${v.verse} ") }
                        append(v.text)
                        if (a?.fav == true) withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("  ★") }
                    }, fontSize = font.sp, lineHeight = (font * 1.55f).sp, fontFamily = FontFamily.Serif,
                        textDecoration = if (isSel) androidx.compose.ui.text.style.TextDecoration.Underline else null)
                    if (!a?.note.isNullOrBlank()) {
                        Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { noteFor = v.id }.padding(8.dp)) {
                            Icon(Icons.Outlined.StickyNote2, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp)); Text(a!!.note, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                Text("Bíblia Livre — CC BY 3.0 BR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showExplainChapter) {
        ModalBottomSheet(onDismissRequest = { showExplainChapter = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                Text("Entender ${b.name} $chapter", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                vm.study.intro(bookId)?.let { i ->
                    SectionTitle("Sobre o livro")
                    Text(i.theme, fontWeight = FontWeight.Medium)
                    Text("Autor: ${i.author} · ${i.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SectionTitle("Explicação do capítulo")
                AiBlock(key = "cap$bookId:$chapter", load = { force -> vm.explainChapter(bookId, chapter, force) })
            }
        }
    }
    showExplainVerses?.let { ids ->
        ModalBottomSheet(onDismissRequest = { showExplainVerses = null }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
                val label = "${b.name} $chapter:" + ids.sorted().joinToString(",") { "${Books.verseOf(it)}" }
                Text(label, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                AiBlock(key = ids.sorted().joinToString(), load = { vm.explainVerses(ids) }, regenerable = false)
            }
        }
    }
    noteFor?.let { id ->
        var text by remember(id) { mutableStateOf(vm.ann(id).note) }
        AlertDialog(onDismissRequest = { noteFor = null },
            title = { Text("Nota — ${Books.label(id)}") },
            text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), placeholder = { Text("Escreva sua reflexão…") }) },
            confirmButton = { TextButton({ vm.setNote(id, text); noteFor = null; selected = emptySet() }) { Text("Salvar") } },
            dismissButton = { TextButton({ if (vm.ann(id).note.isNotEmpty()) vm.setNote(id, ""); noteFor = null }) { Text(if (vm.ann(id).note.isNotEmpty()) "Apagar" else "Cancelar") } })
    }
}

@Composable
private fun Action(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label); Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
