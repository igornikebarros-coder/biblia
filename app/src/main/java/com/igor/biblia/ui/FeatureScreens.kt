package com.igor.biblia.ui

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.data.*
import com.igor.biblia.openReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val plans = remember { Catalog.plans(ctx) }
    val reminder by vm.planReminder.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    val streak = remember(tick) { vm.streak() }
    Scaffold(topBar = { TopAppBar(title = { Text("Planos de leitura", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 24.dp)) {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (streak == 0) "Comece uma sequência" else "$streak ${if (streak == 1) "dia" else "dias"} seguidos",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Marque um dia do plano para manter a sequência.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            ListItem(headlineContent = { Text("Lembrete diário") },
                supportingContent = { Text("Usa o mesmo horário do versículo do dia (Ajustes).") },
                trailingContent = { Switch(reminder, { vm.setPlanReminder(it) }) },
                leadingContent = { Icon(Icons.Outlined.Notifications, null) })
            plans.forEach { p ->
                val done = remember(tick, p.id) { vm.planDone(p.id) }
                val started = remember(tick, p.id) { vm.planStart(p.id) }
                val cur = if (started != null) vm.currentPlanDay(p.id, p.days) else 1
                val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Spacer(Modifier.height(10.dp))
                ElevatedCard(onClick = { nav.navigate("plano/${p.id}") }, interactionSource = src, modifier = Modifier.fillMaxWidth().pressScale(src)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(p.name, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        Text(p.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(progress = { done.size / p.days.toFloat() }, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)))
                        Spacer(Modifier.height(6.dp))
                        Text("${done.size} de ${p.days} dias" + if (started != null) " · hoje é o dia $cur" else " · ainda não iniciado",
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanDetailScreen(vm: AppViewModel, nav: NavHostController, planId: String) {
    val ctx = LocalContext.current
    val plan = remember { Catalog.plans(ctx).firstOrNull { it.id == planId } } ?: return
    val tr by vm.translation.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    val done = remember(tick) { vm.planDone(plan.id) }
    val started = remember(tick) { vm.planStart(plan.id) }
    val cur = if (started != null) vm.currentPlanDay(plan.id, plan.days) else 1
    Scaffold(topBar = { TopAppBar(title = { Text(plan.name, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("${done.size} de ${plan.days} dias concluídos", style = MaterialTheme.typography.bodyMedium)
                if (started == null) {
                    Spacer(Modifier.height(8.dp))
                    Button({ vm.startPlan(plan.id); tick++ }, Modifier.fillMaxWidth()) { Text("Começar hoje") }
                } else {
                    Text("Dia atual: $cur", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            items(plan.readings, key = { it.day }) { d ->
                val isDone = d.day in done
                val isCur = started != null && d.day == cur
                ElevatedCard(Modifier.fillMaxWidth(), colors = CardDefaults.elevatedCardColors(
                    containerColor = when { isCur -> MaterialTheme.colorScheme.primaryContainer; isDone -> MaterialTheme.colorScheme.surfaceContainerHigh; else -> MaterialTheme.colorScheme.surface }
                )) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(isDone, { vm.togglePlanDay(plan.id, d.day, plan.days, it); tick++ })
                        Column(Modifier.weight(1f)) {
                            Text("Dia ${d.day}", fontWeight = FontWeight.SemiBold)
                            Text(d.chapters.joinToString(" · ") { "${Books.byId(it.book).title(tr.english)} ${it.chapter}" },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val first = d.chapters.first()
                        TextButton({ nav.openReader(first.book, first.chapter) }) { Text("Ler") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val all = remember { Catalog.quiz(ctx) }
    val labels = mapOf("historia" to "História", "personagem" to "Personagens", "livro" to "Livros", "versiculo" to "Versículos", "misto" to "Misto")
    var cat by rememberSaveable { mutableStateOf<String?>(null) }
    var questions by remember { mutableStateOf<List<QuizQ>>(emptyList()) }
    var i by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val tr by vm.translation.collectAsState()

    fun start(c: String) {
        cat = c
        val pool = if (c == "misto") all else all.filter { it.cat == c }
        questions = pool.shuffled().take(10)
        i = 0; picked = null; score = 0; finished = false
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Quiz bíblico", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            if (cat == null) {
                Text("Dez perguntas por rodada, com referências verificadas.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                labels.forEach { (id, name) ->
                    val best = vm.quizBest(if (id == "misto") "misto" else id)
                    ElevatedCard(onClick = { start(id) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        ListItem(headlineContent = { Text(name) }, supportingContent = { Text(best?.let { "Melhor: ${it.first}/${it.second}" } ?: "Ainda sem pontuação") },
                            leadingContent = { Icon(Icons.Outlined.Quiz, null) }, colors = ListItemDefaults.colors(containerColor = Color.Transparent))
                    }
                }
            } else if (finished) {
                val total = questions.size
                Text("Sua pontuação", style = MaterialTheme.typography.titleMedium)
                Text("$score de $total", style = MaterialTheme.typography.displaySmall, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Button({ cat = null }, Modifier.fillMaxWidth()) { Text("Outra categoria") }
                TextButton({ start(cat!!) }, Modifier.fillMaxWidth()) { Text("Jogar de novo") }
            } else {
                val q = questions.getOrNull(i) ?: return@Column
                Text("Pergunta ${i + 1} de ${questions.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(8.dp))
                Text(q.question, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                q.options.forEachIndexed { idx, opt ->
                    val correct = idx == q.answer
                    val show = picked != null
                    val bg = when {
                        show && correct -> MaterialTheme.colorScheme.tertiaryContainer
                        show && idx == picked -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    Surface(onClick = { if (picked == null) picked = idx }, enabled = picked == null, shape = RoundedCornerShape(14.dp), color = bg,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(opt, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                AnimatedVisibility(picked != null) {
                    Column {
                        val r = Ref.parse(q.ref)
                        Text("Referência: ${r?.label(tr.english) ?: q.ref}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        if (r != null) TextButton({ nav.openReader(r.book, r.chapter, r.from) }) { Text("Abrir ${r.label(tr.english)}") }
                        Button({
                            if (picked == q.answer) score++
                            if (i + 1 >= questions.size) {
                                val s = score + if (picked == q.answer && i + 1 >= questions.size) 0 else 0
                                // score already incremented above when advancing? careful:
                                val final = score
                                vm.saveQuiz(cat ?: "misto", final, questions.size)
                                finished = true
                            } else { i++; picked = null }
                        }, Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(if (i + 1 >= questions.size) "Ver resultado" else "Próxima") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapsScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val places = remember { Catalog.places(ctx) }
    val events = remember { Catalog.timeline(ctx) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tr by vm.translation.collectAsState()
    Scaffold(topBar = { TopAppBar(title = { Text("Mapas e linha do tempo", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Linha do tempo") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Lugares") })
            }
            if (tab == 0) {
                LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(events) { _, e ->
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(e.whenText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(e.title, style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                                Text(e.summary, style = MaterialTheme.typography.bodyMedium)
                                val r = Ref.parse(e.ref)
                                if (r != null) TextButton({ nav.openReader(r.book, r.chapter, r.from) }) { Text(r.label(tr.english)) }
                            }
                        }
                    }
                }
            } else {
                var selected by remember { mutableStateOf<Place?>(null) }
                Column {
                    PlaceMap(places, selected, { selected = it }, Modifier.fillMaxWidth().height(240.dp).padding(16.dp, 8.dp).clip(RoundedCornerShape(16.dp)))
                    selected?.let { p ->
                        Text("${p.name} · ${p.region}", modifier = Modifier.padding(horizontal = 20.dp), fontWeight = FontWeight.SemiBold)
                        Text(p.summary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        items(places, key = { it.name }) { p ->
                            ListItem(headlineContent = { Text(p.name) }, supportingContent = { Text(p.region) },
                                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable {
                                    selected = p
                                    Ref.parse(p.ref)?.let { nav.openReader(it.book, it.chapter, it.from) } ?: Unit
                                },
                                trailingContent = { TextButton({ selected = p }) { Text("Mapa") } })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceMap(places: List<Place>, selected: Place?, onSelect: (Place) -> Unit, modifier: Modifier) {
    val minLon = 10.0; val maxLon = 48.0; val minLat = 27.0; val maxLat = 43.0
    val bg = MaterialTheme.colorScheme.surfaceContainerHigh
    val dot = MaterialTheme.colorScheme.primary
    val sel = MaterialTheme.colorScheme.tertiary
    Box(modifier.background(bg)) {
        Canvas(Modifier.fillMaxSize().padding(8.dp)) {
            val w = size.width; val h = size.height
            fun x(lon: Double) = ((lon - minLon) / (maxLon - minLon) * w).toFloat()
            fun y(lat: Double) = ((maxLat - lat) / (maxLat - minLat) * h).toFloat()
            // simple coast-ish frame
            drawRect(color = Color(0x22006B5B), style = Stroke(width = 3f))
            places.forEach { p ->
                val c = if (p.name == selected?.name) sel else dot
                drawCircle(c, radius = if (p.name == selected?.name) 10f else 6f, center = Offset(x(p.lon), y(p.lat)))
            }
        }
        Text("Ilustração esquemática do Oriente Próximo (offline, sem mapa pago).",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrayerScreen(vm: AppViewModel, nav: NavHostController) {
    val list by vm.prayers.collectAsState()
    val user by vm.user.collectAsState()
    var draft by remember { mutableStateOf("") }
    var showAnswered by rememberSaveable { mutableStateOf(true) }
    val visible = list.filter { showAnswered || !it.answered }
    Scaffold(topBar = { TopAppBar(title = { Text("Diário de oração", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
            Text(if (user != null) "Sincronizado com a sua conta." else "Os pedidos ficam neste aparelho. Entre com o Google para sincronizar.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth(), placeholder = { Text("Novo pedido de oração…") }, minLines = 2, shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(8.dp))
            Button({ vm.addPrayer(draft); draft = "" }, Modifier.fillMaxWidth(), enabled = draft.isNotBlank()) { Text("Adicionar") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(showAnswered, { showAnswered = !showAnswered }, label = { Text("Mostrar respondidas") })
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                items(visible, key = { it.id }) { p ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(p.text, style = MaterialTheme.typography.bodyLarge)
                            if (p.answered) Text("Respondida", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Row {
                                TextButton({ vm.toggleAnswered(p) }) { Text(if (p.answered) "Desmarcar" else "Marcar como respondida") }
                                TextButton({ vm.deletePrayer(p) }) { Text("Apagar") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(vm: AppViewModel, nav: NavHostController, verseId: Int) {
    val ctx = LocalContext.current
    val tr by vm.translation.collectAsState()
    var rows by remember { mutableStateOf<List<Pair<Translation, Verse>>?>(null) }
    LaunchedEffect(verseId) {
        rows = withContext(Dispatchers.IO) {
            Translations.all.mapNotNull { t ->
                BibleDb.get(ctx, t.id).verses(listOf(verseId)).firstOrNull()?.let { t to it }
            }
        }
    }
    val label = Books.label(verseId, tr.english)
    Scaffold(topBar = { TopAppBar(title = { Text("Comparar · $label", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        val list = rows
        if (list == null) Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        else LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.first.id }) { (t, v) ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(t.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text("“${v.text}”", style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Serif)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VerseImageScreen(vm: AppViewModel, nav: NavHostController, verseId: Int) {
    val ctx = LocalContext.current
    val tr by vm.translation.collectAsState()
    var verse by remember { mutableStateOf<Verse?>(null) }
    LaunchedEffect(verseId, tr.id) { verse = withContext(Dispatchers.IO) { vm.bible.verses(listOf(verseId)).firstOrNull() } }
    val v = verse
    var aspect by rememberSaveable { mutableIntStateOf(0) } // 0=1:1, 1=9:16
    var bg by rememberSaveable { mutableIntStateOf(0) }
    var face by rememberSaveable { mutableIntStateOf(0) }
    val bmp = remember(v, aspect, bg, face, tr.id) {
        val t = v ?: return@remember null
        val w = 1080
        val h = if (aspect == 0) 1080 else 1920
        VerseArt.render(t.text, Books.label(t.id, tr.english), tr.name, w, h, VerseArt.backdrops[bg].colors, VerseArt.faces[face].typeface)
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Imagem do versículo", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            if (bmp != null) {
                Image(bmp.asImageBitmap(), "Prévia", Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).aspectRatio(if (aspect == 0) 1f else 9f / 16f), contentScale = ContentScale.Fit)
            }
            SectionTitle("Proporção")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(aspect == 0, { aspect = 0 }, label = { Text("1:1") })
                FilterChip(aspect == 1, { aspect = 1 }, label = { Text("9:16 (status)") })
            }
            SectionTitle("Fundo")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerseArt.backdrops.forEachIndexed { i, b ->
                    FilterChip(bg == i, { bg = i }, label = { Text(b.name) })
                }
            }
            SectionTitle("Letra")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VerseArt.faces.forEachIndexed { i, f -> FilterChip(face == i, { face = i }, label = { Text(f.name) }) }
            }
            Spacer(Modifier.height(16.dp))
            val ready = bmp
            Button({ if (ready != null) VerseArt.share(ctx, ready) }, Modifier.fillMaxWidth(), enabled = ready != null) { Text("Compartilhar") }
            OutlinedButton({ if (ready != null) VerseArt.save(ctx, ready) }, Modifier.fillMaxWidth(), enabled = ready != null) { Text("Salvar na galeria") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionaryScreen(vm: AppViewModel, nav: NavHostController, initial: String = "") {
    val ctx = LocalContext.current
    val entries = remember { Catalog.glossary(ctx) }
    var q by rememberSaveable { mutableStateOf(initial) }
    var picked by remember { mutableStateOf(if (initial.isNotBlank()) Catalog.lookup(entries, initial) else null) }
    var askAi by remember { mutableStateOf(false) }
    val filtered = remember(q, entries) {
        val p = BibleDb.plain(q)
        if (p.length < 2) entries.take(40) else entries.filter { BibleDb.plain(it.term + " " + it.definition).contains(p) }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("Dicionário bíblico", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(q, { q = it; picked = Catalog.lookup(entries, it); askAi = false }, Modifier.fillMaxWidth().padding(16.dp, 8.dp),
                singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Buscar termo") }, shape = RoundedCornerShape(28.dp))
            if (picked != null) {
                ElevatedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(picked!!.term, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        Text(picked!!.definition, style = MaterialTheme.typography.bodyLarge)
                        val r = Ref.parse(picked!!.ref)
                        if (r != null) TextButton({ nav.openReader(r.book, r.chapter, r.from) }) { Text(r.label) }
                    }
                }
            }
            if (q.length >= 2) {
                TextButton({ askAi = true }, Modifier.padding(horizontal = 8.dp)) { Text(if (picked == null) "Buscar com a IA" else "Complementar com a IA") }
            }
            if (askAi && q.isNotBlank()) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    AiBlock(key = "dic$q", load = { force -> vm.defineWord(q, null, force) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.term }) { e ->
                    ListItem(headlineContent = { Text(e.term) }, supportingContent = { Text(e.definition, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { picked = e; q = e.term; askAi = false })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevotionalScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val tr by vm.translation.collectAsState()
    var daily by remember { mutableStateOf<DailyVerse?>(null) }
    LaunchedEffect(tr.id) { daily = withContext(Dispatchers.IO) { Daily.today(ctx) } }
    val d = daily
    Scaffold(topBar = { TopAppBar(title = { Text("Devocional do dia", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) },
        navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(LocalDate.now().toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (d != null) {
                Text(d.label(tr.english), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Text("“${d.text}”", style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, modifier = Modifier.padding(vertical = 8.dp))
                TextButton({ nav.openReader(d.ref.book, d.ref.chapter, d.ref.from) }) { Text("Ler no contexto") }
                SectionTitle("Reflexão e oração")
                AiBlock(key = "dev${tr.id}${d.ref.book}${d.ref.chapter}${d.ref.from}", load = { force -> vm.devoteToday(force) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordSheet(vm: AppViewModel, verse: Verse, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val entries = remember { Catalog.glossary(ctx) }
    val words = remember(verse.id) { verse.text.split(Regex("[^\\p{L}]+")).map { it.trim() }.filter { it.length >= 3 }.distinctBy { BibleDb.plain(it) } }
    var word by remember { mutableStateOf<String?>(null) }
    val local = word?.let { Catalog.lookup(entries, it) }
    var askAi by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Dicionário", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
            Text("Toque numa palavra para ver o sentido.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                words.forEach { w ->
                    FilterChip(word == w, { word = w; askAi = false }, label = { Text(w) })
                }
            }
            word?.let { w ->
                Spacer(Modifier.height(12.dp))
                if (local != null) {
                    Text(local.term, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(local.definition, style = MaterialTheme.typography.bodyLarge)
                    val r = Ref.parse(local.ref)
                    if (r != null) Text(r.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                } else Text("Este termo não está no glossário offline.", style = MaterialTheme.typography.bodyMedium)
                TextButton({ askAi = true }) { Text(if (local == null) "Explicar com a IA" else "Complementar com a IA") }
                if (askAi) AiBlock(key = "dic$w${verse.id}", load = { force -> vm.defineWord(w, verse, force) })
            }
        }
    }
}

@Composable
fun ReaderAudioBar(vm: AppViewModel, book: Int, chapter: Int, fromVerse: Int = 1) {
    val running by vm.ttsRunning.collectAsState()
    val speed by vm.ttsSpeed.collectAsState()
    val left by vm.sleepLeft.collectAsState()
    var sleepMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton({ vm.toggleTts(book, chapter, fromVerse) }) {
                Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (running) "Pausar" else "Ouvir")
            }
            if (running) TextButton({ vm.stopTts() }) { Text("Parar") }
            Spacer(Modifier.weight(1f))
            listOf(0.8f, 1f, 1.25f, 1.5f).forEach { s ->
                FilterChip(kotlin.math.abs(speed - s) < 0.05f, { vm.setTtsSpeed(s) }, label = { Text("${s}×") }, modifier = Modifier.padding(end = 4.dp))
            }
            Box {
                IconButton({ sleepMenu = true }) { Icon(Icons.Outlined.Timer, "Temporizador") }
                DropdownMenu(sleepMenu, { sleepMenu = false }) {
                    listOf(5, 15, 30, 60).forEach { m ->
                        DropdownMenuItem(text = { Text("$m min") }, onClick = { vm.setSleepMinutes(m); sleepMenu = false })
                    }
                    DropdownMenuItem(text = { Text("Cancelar timer") }, onClick = { vm.setSleepMinutes(0); sleepMenu = false })
                }
            }
        }
        if (left > 0) Text("Dorme em ${left / 60}:${(left % 60).toString().padStart(2, '0')}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolGrid(nav: NavHostController) {
    val tools = listOf(
        Triple("Quiz bíblico", Icons.Outlined.Quiz, "quiz"),
        Triple("Mapas e linha do tempo", Icons.Outlined.Map, "mapas"),
        Triple("Dicionário", Icons.Outlined.MenuBook, "dicionario"),
        Triple("Devocional do dia", Icons.Outlined.AutoAwesome, "devocional"),
    )
    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(tools, key = { it.third }) { (name, icon, route) ->
            ElevatedCard(onClick = { nav.navigate(route) }, modifier = Modifier.fillMaxWidth()) {
                ListItem(headlineContent = { Text(name) }, leadingContent = { Icon(icon, null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent))
            }
        }
    }
}
