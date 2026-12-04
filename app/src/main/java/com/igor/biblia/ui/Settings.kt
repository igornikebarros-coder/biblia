package com.igor.biblia.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.igor.biblia.AppViewModel
import com.igor.biblia.ThemeMode
import com.igor.biblia.data.Daily
import com.igor.biblia.data.DailyVerse
import com.igor.biblia.data.Translations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsSection(title: String, description: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(
        Modifier.fillMaxWidth().padding(top = 14.dp).animateContentSize(),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(40.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavHostController) {
    val ctx = LocalContext.current
    val theme by vm.theme.collectAsState()
    val accent by vm.accent.collectAsState()
    val tr by vm.translation.collectAsState()
    val rf by vm.readingFont.collectAsState()
    val font by vm.fontSize.collectAsState()
    val spacing by vm.lineSpacing.collectAsState()
    val daily by vm.dailyEnabled.collectAsState()
    val time by vm.dailyTime.collectAsState()
    val translucent by vm.widgetTranslucent.collectAsState()
    val lockMode by vm.lockMode.collectAsState()
    val lockId by vm.lockVerseId.collectAsState()
    val user by vm.user.collectAsState()
    val syncing by vm.syncing.collectAsState()
    var lockPreview by remember { mutableStateOf<DailyVerse?>(null) }
    LaunchedEffect(lockMode, lockId, tr.id) {
        lockPreview = withContext(Dispatchers.IO) { Daily.forLock(ctx) }
    }
    var timeDialog by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.setDaily(ok)
        if (!ok) vm.message.value = "Sem permissão de notificação. Ative em Configurações › Aplicativos › Bíblia Estudo › Notificações."
    }
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }

    Scaffold(topBar = { TopAppBar(title = { Text("Ajustes") }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp)) {

            SettingsSection("Aparência", "Tema, cores, fonte e tamanho da letra, com prévia ao vivo.", Icons.Outlined.Palette) {
                Text("Tema", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { t ->
                        FilterChip(theme == t, { vm.setTheme(t) }, label = { Text(t.label) })
                    }
                }
                Text("Sépia é o modo noturno de leitura: fundo creme e letras em tom de papel.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                Text("Cor de destaque", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Accent.entries.forEach { a ->
                        val sel = a == accent
                        val s by animateFloatAsState(if (sel) 1.08f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "acc")
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(72.dp)) {
                            Box(Modifier.size(48.dp).scale(s).bounceClick { vm.setAccent(a) }.clip(CircleShape)
                                .background(if (a == Accent.DINAMICO) Brush.sweepGradient(listOf(Color(0xFF6750A4), Color(0xFF00696B), Color(0xFFB0306A), Color(0xFF8A6A00), Color(0xFF6750A4))) else Brush.linearGradient(listOf(a.seed, a.light)))
                                .border(if (sel) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                                contentAlignment = Alignment.Center) {
                                androidx.compose.animation.AnimatedVisibility(sel, enter = scaleIn(spring(dampingRatio = 0.5f)) + fadeIn(), exit = scaleOut() + fadeOut()) {
                                    Icon(Icons.Filled.Check, null, tint = Color.White)
                                }
                            }
                            Text(a.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                if (accent == Accent.DINAMICO && Build.VERSION.SDK_INT < 31)
                    Text("Material You precisa do Android 12 ou mais novo; usando o tema clássico.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                Text("Fonte de leitura", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingFont.entries.forEach { f ->
                        FilterChip(f == rf, { vm.setReadingFont(f) }, label = { Text(f.label, fontFamily = f.family) },
                            leadingIcon = { androidx.compose.animation.AnimatedVisibility(f == rf) { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)) } })
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Tamanho da letra: ${font.toInt()}", style = MaterialTheme.typography.bodyMedium)
                Slider(font, { vm.setFont(it) }, valueRange = 13f..32f, steps = 18)
                Text("Espaçamento entre linhas: ${"%.1f".format(spacing)}×", style = MaterialTheme.typography.bodyMedium)
                Slider(spacing, { vm.setLineSpacing(it) }, valueRange = 1.2f..2.2f, steps = 9)
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().animateContentSize()) {
                    Text("No princípio criou Deus os céus e a terra. E a terra estava desordenada e vazia, e as trevas estavam sobre a face do abismo.",
                        Modifier.padding(16.dp), fontFamily = rf.family, fontSize = font.sp, lineHeight = (font * spacing).sp)
                }
            }

            SettingsSection("Leitura", "Tradução padrão da Bíblia. O modo Sépia, em Aparência, é o tema de leitura noturna.", Icons.Outlined.MenuBook) {
                Translations.all.forEach { t ->
                    val sel = t.id == tr.id
                    val bg by animateColorAsState(if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer, label = "tr")
                    Surface(onClick = { vm.setTranslation(t) }, shape = RoundedCornerShape(16.dp), color = bg, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(sel, { vm.setTranslation(t) })
                            Column(Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.titleSmall)
                                Text(t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(t.short, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            SettingsSection("Notificações", "Versículo do dia no horário que você escolher.", Icons.Outlined.NotificationsActive) {
                ListItem(
                    headlineContent = { Text("Notificação diária") },
                    supportingContent = { Text("Todos os dias às %02d:%02d".format(time.first, time.second)) },
                    leadingContent = { Icon(Icons.Outlined.NotificationsActive, null) },
                    trailingContent = {
                        Switch(daily, { on ->
                            if (on && Build.VERSION.SDK_INT >= 33 && !Daily.canNotify(ctx)) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else vm.setDaily(on)
                        })
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                )
                AnimatedVisibility(daily) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        OutlinedButton({ timeDialog = true }) { Icon(Icons.Outlined.Schedule, null); Spacer(Modifier.width(6.dp)); Text("Mudar horário") }
                        TextButton({ vm.testNotification() }) { Text("Testar agora") }
                    }
                }
            }

            SettingsSection("Widgets de bloqueio", "Versículo na tela de bloqueio do One UI (1x1 ou 2x1).", Icons.Outlined.Lock) {
                Text("Versículo da tela de bloqueio", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(lockMode == Daily.LOCK_AUTO, { vm.setLockMode(Daily.LOCK_AUTO) }, label = { Text("Automático") })
                    FilterChip(lockMode == Daily.LOCK_DAILY, { vm.setLockMode(Daily.LOCK_DAILY) }, label = { Text("Versículo do dia") })
                    FilterChip(lockMode == Daily.LOCK_FIXED, { vm.setLockMode(Daily.LOCK_FIXED) }, label = { Text("Fixo") })
                }
                Text(
                    when (lockMode) {
                        Daily.LOCK_DAILY -> "Usa o mesmo versículo do dia do app e da notificação."
                        Daily.LOCK_FIXED -> "Um versículo escolhido por você, até trocar."
                        else -> "Um versículo curto diferente a cada dia, da lista curada."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                )
                lockPreview?.let { v ->
                    val long = v.text.length > Daily.LOCK_PAGE_WARN
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("“${v.text}”", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Serif)
                            Text(v.label(tr.english), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
                            if (long) Text("Versículo longo: aparece completo, em páginas que se alternam", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                if (lockMode == Daily.LOCK_FIXED || lockMode == Daily.LOCK_AUTO) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton({ nav.navigate("bloqueio") }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Lock, null); Spacer(Modifier.width(8.dp)); Text(if (lockMode == Daily.LOCK_FIXED) "Escolher versículo" else "Ver lista curta / escolher um fixo")
                    }
                }
                Text("Tela de bloqueio (One UI 7 ou mais novo): toque e segure a tela de bloqueio › Widgets › Bíblia Estudo (1x1 ou 2x1). O sistema desenha o fundo e a cor.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                TextButton({
                    runCatching { ctx.startActivity(Intent("android.settings.LOCK_SCREEN_SETTINGS")) }
                        .onFailure { runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } }
                }) { Text("Abrir ajustes da tela de bloqueio") }
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Text("Widgets da tela inicial", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                ListItem(
                    headlineContent = { Text("Fundo translúcido") },
                    supportingContent = { Text("Deixa o papel de parede aparecer atrás do widget da tela inicial") },
                    leadingContent = { Icon(Icons.Outlined.Widgets, null) },
                    trailingContent = { Switch(translucent, { vm.setWidgetTranslucent(it) }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
                Text("Tela inicial: toque e segure um espaço vazio › Widgets › Bíblia Estudo (pequeno 2x2, médio 4x2 ou grande 4x4).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            SettingsSection("Conta", "Entre com o Google para sincronizar favoritos, notas e orações.", Icons.Outlined.AccountCircle) {
                if (user == null) {
                    Text("A leitura funciona sem login. Com a conta, seus dados vão para a nuvem e você usa em outros aparelhos.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    val activity = ctx as? Activity
                    Button({ if (activity != null) vm.signInWithGoogle(activity) }, Modifier.fillMaxWidth(), enabled = activity != null) {
                        Text("G", fontWeight = FontWeight.Bold); Spacer(Modifier.width(10.dp)); Text("Entrar com Google")
                    }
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

            SettingsSection("Sobre", "Versão $version · licenças das traduções e créditos.", Icons.Outlined.Info) {
                Text("Bíblia Estudo", style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                Text("Versão $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Translations.all.forEach { t ->
                    Text(t.name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
                    Text(t.license, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton({ nav.navigate("sobre") }, Modifier.padding(top = 4.dp)) { Text("Ver créditos completos") }
                TextButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/igornikebarros-coder/biblia"))) }) { Text("Código no GitHub") }
            }
        }
    }
    if (timeDialog) {
        val st = rememberTimePickerState(time.first, time.second, is24Hour = true)
        AlertDialog(onDismissRequest = { timeDialog = false }, title = { Text("Horário da notificação") },
            text = { TimePicker(st) },
            confirmButton = { TextButton({ vm.setDailyTime(st.hour, st.minute); timeDialog = false }) { Text("Salvar") } },
            dismissButton = { TextButton({ timeDialog = false }) { Text("Cancelar") } })
    }
}
