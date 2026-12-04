package com.igor.biblia.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import com.igor.biblia.data.Translations
import kotlinx.coroutines.launch
import com.igor.biblia.openReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BooksScreen(vm: AppViewModel, nav: NavHostController) {
    var testament by rememberSaveable { mutableIntStateOf(0) }
    val lastBook by vm.lastBook.collectAsState()
    val lastChapter by vm.lastChapter.collectAsState()
    val tr by vm.translation.collectAsState()
    val user by vm.user.collectAsState()
    val en = tr.english
    Scaffold(topBar = { TopAppBar(title = { Text("Bíblia Sagrada", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp)) {
            item { GreetingHeader(firstName = firstNameOf(user?.displayName)) }
            item {
                val b = if (lastBook > 0) Books.byId(lastBook) else null
                val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Card(
                    onClick = { if (b != null) nav.openReader(b.id, lastChapter) else nav.openReader(1, 1) }, interactionSource = src,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth().pressScale(src)
                ) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (b != null) "Continuar lendo" else "Comece a ler", style = MaterialTheme.typography.labelLarge)
                            Text(if (b != null) "${b.title(en)} $lastChapter" else if (en) "Genesis 1" else "Gênesis 1", style = MaterialTheme.typography.headlineSmall,
                                fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
                Spacer(Modifier.height(10.dp))
                val ctx = LocalContext.current
                var daily by remember { mutableStateOf<com.igor.biblia.data.DailyVerse?>(null) }
                LaunchedEffect(tr.id) { daily = withContext(Dispatchers.IO) { com.igor.biblia.data.Daily.today(ctx) } }
                AnimatedVisibility(daily != null, enter = fadeIn() + expandVertically(spring(dampingRatio = 0.8f))) {
                    val d = daily ?: return@AnimatedVisibility
                    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    OutlinedCard(onClick = { nav.openReader(d.ref.book, d.ref.chapter, d.ref.from) }, interactionSource = src, modifier = Modifier.fillMaxWidth().pressScale(src)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("✝  Versículo do dia", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text("“${d.text}”", style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Serif)
                            Text(d.label(en), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        }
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
                    headlineContent = { Text(b.title(en), fontWeight = FontWeight.Medium) },
                    supportingContent = { Text(vm.study.intro(b.id)?.theme ?: "", maxLines = 1, style = MaterialTheme.typography.bodySmall) },
                    leadingContent = {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Text(b.short(en), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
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
    val en by vm.translation.collectAsState()
    val english = en.english
    Scaffold(topBar = {
        TopAppBar(title = { Text(b.title(english)) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            actions = { TextButton({ nav.navigate("livro/$bookId") }) { Icon(Icons.Outlined.Info, null); Spacer(Modifier.width(4.dp)); Text("Introdução") } })
    }) { pad ->
        LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items((1..b.chapters).toList()) { c ->
                val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Surface(onClick = { nav.openReader(bookId, c) }, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    interactionSource = src, modifier = Modifier.aspectRatio(1f).pressScale(src, 0.9f)) {
                    Box(contentAlignment = Alignment.Center) { Text("$c", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}

private val allChapters: List<Pair<Int, Int>> by lazy { Books.all.flatMap { b -> (1..b.chapters).map { b.id to it } } }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ReaderScreen(vm: AppViewModel, nav: NavHostController, startBook: Int, startChapter: Int, focusVerse: Int) {
    val ctx = LocalContext.current
    val startIndex = remember { allChapters.indexOf(startBook to startChapter).coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startIndex) { allChapters.size }
    val scope = rememberCoroutineScope()
    val (bookId, chapter) = allChapters[pager.currentPage]
    val b = Books.byId(bookId)
    val ann by vm.annotations.collectAsState()
    val font by vm.fontSize.collectAsState()
    val tr by vm.translation.collectAsState()
    var selected by remember { mutableStateOf(setOf<Int>()) }
    LaunchedEffect(pager.settledPage) {
        val (sb, sc) = allChapters[pager.settledPage]
        vm.setLastRead(sb, sc)
        if (pager.settledPage != startIndex || focusVerse == 0) selected = emptySet()
    }
    LaunchedEffect(Unit) { if (focusVerse > 0) selected = setOf(Books.verseId(startBook, startChapter, focusVerse)) }
    var showExplainChapter by remember { mutableStateOf(false) }
    var showExplainVerses by remember { mutableStateOf<List<Int>?>(null) }
    var noteFor by remember { mutableStateOf<Int?>(null) }
    var fontMenu by remember { mutableStateOf(false) }
    var trMenu by remember { mutableStateOf(false) }
    var dictVerse by remember { mutableStateOf<Verse?>(null) }
    val ttsRunning by vm.ttsRunning.collectAsState()
    val speakingId by vm.ttsVerseId.collectAsState()
    val sleepLeft by vm.sleepLeft.collectAsState()
    fun go(delta: Int) = scope.launch { pager.animateScrollToPage((pager.currentPage + delta).coerceIn(0, allChapters.size - 1), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) }
    val selText = {
        val vs = vm.bible.verses(selected.sorted())
        vs.joinToString(" ") { "${it.verse} ${it.text}" } + "\n— ${b.title(tr.english)} $chapter:" + vs.joinToString(",") { "${it.verse}" } + " (${tr.name})"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    AnimatedContent("${b.title(tr.english)} $chapter", transitionSpec = { (fadeIn(tween(180)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(120)) }, label = "title") { t ->
                        Text(t, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.clickable { nav.navigate("capitulos/$bookId") })
                    }
                },
                navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
                actions = {
                    Box {
                        TextButton({ trMenu = true }) { Text(tr.short, style = MaterialTheme.typography.labelLarge) }
                        DropdownMenu(trMenu, { trMenu = false }) {
                            Translations.all.forEach { t ->
                                DropdownMenuItem(text = { Text(t.name) }, onClick = { vm.setTranslation(t); trMenu = false },
                                    trailingIcon = { if (t.id == tr.id) Icon(Icons.Filled.Check, null) })
                            }
                        }
                    }
                    IconButton({ showExplainChapter = true }) { Icon(Icons.Outlined.Lightbulb, "Entender o capítulo") }
                    Box {
                        IconButton({ fontMenu = true }) { Icon(Icons.Outlined.FormatSize, "Tamanho da letra") }
                        DropdownMenu(fontMenu, { fontMenu = false }) {
                            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton({ vm.setFont(font - 1) }) { Text("A−", fontSize = 15.sp) }
                                Text("${font.toInt()}", Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium)
                                IconButton({ vm.setFont(font + 1) }) { Text("A+", fontSize = 20.sp) }
                            }
                            DropdownMenuItem(text = { Text("Mais opções de leitura") }, leadingIcon = { Icon(Icons.Outlined.Tune, null) },
                                onClick = { fontMenu = false; nav.navigate("ajustes") })
                        }
                    }
                })
        },
        bottomBar = {
            AnimatedContent(selected.isNotEmpty(), transitionSpec = {
                (slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut())
            }, label = "bottom") { hasSel ->
                if (hasSel) {
                    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Column(Modifier.navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                HighlightColors.forEachIndexed { i, c ->
                                    Box(Modifier.size(30.dp).bounceClick { vm.setColor(selected, i + 1); selected = emptySet() }.clip(CircleShape).background(c))
                                }
                                Box(Modifier.size(30.dp).bounceClick { vm.setColor(selected, 0); selected = emptySet() }.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center) { Icon(Icons.Outlined.FormatColorReset, "Remover destaque", Modifier.size(18.dp)) }
                                Spacer(Modifier.weight(1f))
                                AnimatedContent(selected.size, label = "count") { n -> Text("$n sel.", style = MaterialTheme.typography.labelMedium) }
                                IconButton({ selected = emptySet() }, Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Limpar seleção") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                val allFav = selected.all { ann[it]?.fav == true }
                                Action(if (allFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, "Favoritar") { vm.toggleFav(selected); selected = emptySet() }
                                Action(Icons.Outlined.EditNote, "Nota") { noteFor = selected.min() }
                                Action(Icons.Outlined.ContentCopy, "Copiar") { copyText(ctx, selText()); selected = emptySet() }
                                Action(Icons.Outlined.Share, "Enviar") { shareText(ctx, selText()) }
                                Action(Icons.Outlined.AutoAwesome, "Explicar") { showExplainVerses = selected.toList() }
                                if (selected.size == 1) {
                                    Action(Icons.Outlined.Compare, "Comparar") { nav.navigate("comparar/${selected.first()}") }
                                    Action(Icons.Outlined.Image, "Imagem") { nav.navigate("imagem/${selected.first()}") }
                                    Action(Icons.Outlined.Lock, "Bloqueio") { vm.setLockVerse(selected.first()); selected = emptySet() }
                                }
                            }
                        }
                    }
                } else if (ttsRunning || sleepLeft > 0) {
                    ReaderAudioBar(vm, bookId, chapter, selected.firstOrNull()?.let { Books.verseOf(it) } ?: 1)
                } else {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton({ go(-1) }, enabled = pager.currentPage > 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Capítulo anterior") }
                            Spacer(Modifier.weight(1f))
                            AssistChip(onClick = { showExplainChapter = true }, label = { Text("Entender o capítulo") },
                                leadingIcon = { Icon(Icons.Outlined.Lightbulb, null, Modifier.size(18.dp)) })
                            Spacer(Modifier.width(8.dp))
                            FilledTonalIconButton({ vm.playChapter(bookId, chapter) }) { Icon(Icons.Outlined.VolumeUp, "Ouvir capítulo") }
                            Spacer(Modifier.weight(1f))
                            FilledTonalIconButton({ go(1) }, enabled = pager.currentPage < allChapters.size - 1) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Próximo capítulo") }
                        }
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        }
    ) { pad ->
        HorizontalPager(pager, Modifier.padding(pad).fillMaxSize(), beyondViewportPageCount = 1, key = { it }) { page ->
            val (pb, pc) = allChapters[page]
            ChapterPage(vm, pb, pc, if (page == startIndex) focusVerse else 0, ann, selected, speakingId,
                onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
                onNote = { noteFor = it },
                onLong = { dictVerse = it })
        }
    }

    if (showExplainChapter) {
        ModalBottomSheet(onDismissRequest = { showExplainChapter = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp).animateContentSize()) {
                Text("Entender ${b.title(tr.english)} $chapter", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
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
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp).animateContentSize()) {
                val f = ids.min()
                val label = "${Books.byId(Books.bookOf(f)).title(tr.english)} ${Books.chapterOf(f)}:" + ids.sorted().joinToString(",") { "${Books.verseOf(it)}" }
                Text(label, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                AiBlock(key = ids.sorted().joinToString(), load = { vm.explainVerses(ids) }, regenerable = false)
            }
        }
    }
    dictVerse?.let { v -> WordSheet(vm, v, onDismiss = { dictVerse = null }) }
    noteFor?.let { id ->
        var text by remember(id) { mutableStateOf(vm.ann(id).note) }
        AlertDialog(onDismissRequest = { noteFor = null },
            title = { Text("Nota — ${Books.label(id, tr.english)}") },
            text = { OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp), placeholder = { Text("Escreva sua reflexão…") }) },
            confirmButton = { TextButton({ vm.setNote(id, text); noteFor = null; selected = emptySet() }) { Text("Salvar") } },
            dismissButton = { TextButton({ if (vm.ann(id).note.isNotEmpty()) vm.setNote(id, ""); noteFor = null }) { Text(if (vm.ann(id).note.isNotEmpty()) "Apagar" else "Cancelar") } })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterPage(vm: AppViewModel, bookId: Int, chapter: Int, focusVerse: Int, ann: Map<Int, com.igor.biblia.data.VerseMark>, selected: Set<Int>,
                        speakingId: Int?, onToggle: (Int) -> Unit, onNote: (Int) -> Unit, onLong: (Verse) -> Unit) {
    val tr by vm.translation.collectAsState()
    val font by vm.fontSize.collectAsState()
    val family by vm.readingFont.collectAsState()
    val spacing by vm.lineSpacing.collectAsState()
    var verses by remember(bookId, chapter) { mutableStateOf<List<Verse>?>(null) }
    LaunchedEffect(bookId, chapter, tr.id) { verses = withContext(Dispatchers.IO) { vm.bible.chapter(bookId, chapter) } }
    val dark = MaterialTheme.colorScheme.background.let { it.red + it.green + it.blue < 1.2f }
    val listState = rememberLazyListState()
    LaunchedEffect(verses != null, focusVerse) {
        val vs = verses
        if (focusVerse > 0 && vs != null && vs.isNotEmpty()) listState.scrollToItem(vs.indexOfFirst { it.verse == focusVerse }.coerceAtLeast(0) + 1)
    }
    LaunchedEffect(speakingId, verses) {
        val id = speakingId ?: return@LaunchedEffect
        val vs = verses ?: return@LaunchedEffect
        val i = vs.indexOfFirst { it.id == id }
        if (i >= 0) listState.animateScrollToItem(i + 1)
    }
    val vs = verses
    if (vs == null) { Box(Modifier.fillMaxSize()) ; return }
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 32.dp)) {
        item {
            Text("${Books.byId(bookId).title(tr.english)} · Capítulo $chapter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        items(vs, key = { it.id }) { v ->
            val a = ann[v.id]
            val isSel = v.id in selected
            val isTalk = v.id == speakingId
            val target = when {
                isTalk -> MaterialTheme.colorScheme.tertiaryContainer
                isSel -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                a != null && a.color > 0 -> highlight(a.color, dark)
                else -> MaterialTheme.colorScheme.background.copy(alpha = 0f)
            }
            val bg by animateColorAsState(target, tween(260), label = "verseBg")
            val underline by animateFloatAsState(if (isSel) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "sel")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg)
                .combinedClickable(onClick = { onToggle(v.id) }, onLongClick = { onLong(v) }).padding(horizontal = 6.dp, vertical = 4.dp)) {
                Text(buildAnnotatedString {
                    withStyle(SpanStyle(fontSize = 0.62.em, baselineShift = BaselineShift.Superscript, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append("${v.verse} ") }
                    append(v.text)
                    if (a?.fav == true) withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("  ★") }
                }, fontSize = font.sp, lineHeight = (font * spacing).sp, fontFamily = family.family)
                Box(Modifier.padding(top = 2.dp).height(2.dp).fillMaxWidth(underline).clip(RoundedCornerShape(1.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f * underline)))
                AnimatedVisibility(!a?.note.isNullOrBlank()) {
                    Row(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { onNote(v.id) }.padding(8.dp)) {
                        Icon(Icons.Outlined.StickyNote2, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp)); Text(a?.note ?: "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Text("${tr.name} — ${tr.license.substringBefore(". Fonte")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Action(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.bounceClick(onClick).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, label); Text(label, style = MaterialTheme.typography.labelSmall)
    }
}
