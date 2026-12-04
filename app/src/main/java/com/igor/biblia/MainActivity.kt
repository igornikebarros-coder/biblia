package com.igor.biblia

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.igor.biblia.ui.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

data class Tab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

val tabs = listOf(
    Tab("Bíblia", Icons.AutoMirrored.Outlined.MenuBook, Icons.AutoMirrored.Filled.MenuBook),
    Tab("Buscar", Icons.Outlined.Search, Icons.Filled.Search),
    Tab("Estudo", Icons.Outlined.School, Icons.Filled.School),
    Tab("Assistente", Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome),
    Tab("Mais", Icons.Outlined.Menu, Icons.Filled.Menu),
)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()
    /** Versículo pedido por notificação/widget: (livro, capítulo, versículo). */
    private val pendingOpen = MutableStateFlow<Triple<Int, Int, Int>?>(null)
    private val pendingRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
        setContent {
            val mode by vm.theme.collectAsState()
            val accent by vm.accent.collectAsState()
            val dark = isDark(mode, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val t = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(t) else SystemBarStyle.light(t, t)
                )
            }
            BibliaTheme(mode, accent) { App(vm, pendingOpen, pendingRoute) }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    private fun handle(i: Intent?) {
        when (i?.action) {
            "com.igor.biblia.ABRIR_VERSICULO" -> {
                val b = i.getIntExtra("book", 0); val c = i.getIntExtra("chapter", 0)
                if (b in 1..66 && c > 0) pendingOpen.value = Triple(b, c, i.getIntExtra("verse", 0))
            }
            "com.igor.biblia.ABRIR_PLANOS" -> pendingRoute.value = "planos"
            "com.igor.biblia.ABRIR_ROTA" -> i.getStringExtra("route")?.takeIf { it.matches(Regex("[a-z]+(/[A-Za-z0-9_]+)?")) }?.let { pendingRoute.value = it }
        }
    }
}

fun NavHostController.openReader(book: Int, chapter: Int, verse: Int = 0) = navigate("ler/$book/$chapter?v=$verse")

private val springOffset = spring<IntOffset>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)

@Composable
fun App(vm: AppViewModel, pendingOpen: MutableStateFlow<Triple<Int, Int, Int>?>, pendingRoute: MutableStateFlow<String?> = MutableStateFlow(null)) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val msg by vm.message.collectAsState()
    LaunchedEffect(msg) { msg?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); vm.message.value = null } }
    val open by pendingOpen.collectAsState()
    LaunchedEffect(open) { open?.let { (b, c, v) -> nav.openReader(b, c, v); pendingOpen.value = null } }
    val route by pendingRoute.collectAsState()
    LaunchedEffect(route) { route?.let { nav.navigate(it); pendingRoute.value = null } }

    NavHost(nav, startDestination = "home",
        enterTransition = { slideInHorizontally(springOffset) { it / 4 } + fadeIn(tween(220)) },
        exitTransition = { slideOutHorizontally(springOffset) { -it / 8 } + fadeOut(tween(160)) },
        popEnterTransition = { slideInHorizontally(springOffset) { -it / 8 } + fadeIn(tween(220)) },
        popExitTransition = { slideOutHorizontally(springOffset) { it / 4 } + fadeOut(tween(160)) }
    ) {
        composable("home") { Home(vm, nav) }
        composable("capitulos/{b}", listOf(navArgument("b") { type = NavType.IntType })) {
            ChaptersScreen(vm, nav, it.arguments!!.getInt("b"))
        }
        composable("ler/{b}/{c}?v={v}", listOf(
            navArgument("b") { type = NavType.IntType }, navArgument("c") { type = NavType.IntType },
            navArgument("v") { type = NavType.IntType; defaultValue = 0 })) {
            val a = it.arguments!!
            ReaderScreen(vm, nav, a.getInt("b"), a.getInt("c"), a.getInt("v"))
        }
        composable("personagem/{i}", listOf(navArgument("i") { type = NavType.IntType })) {
            CharacterScreen(vm, nav, it.arguments!!.getInt("i"))
        }
        composable("livro/{b}", listOf(navArgument("b") { type = NavType.IntType })) {
            BookIntroScreen(vm, nav, it.arguments!!.getInt("b"))
        }
        composable("anotacoes") { AnnotationsScreen(vm, nav) }
        composable("ajustes") { SettingsScreen(vm, nav) }
        composable("sobre") { AboutScreen(nav) }
        composable("planos") { PlansScreen(vm, nav) }
        composable("plano/{id}", listOf(navArgument("id") { type = NavType.StringType })) {
            PlanDetailScreen(vm, nav, it.arguments!!.getString("id")!!)
        }
        composable("quiz") { QuizScreen(vm, nav) }
        composable("mapas") { MapsScreen(vm, nav) }
        composable("oracoes") { PrayerScreen(vm, nav) }
        composable("comparar/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            CompareScreen(vm, nav, it.arguments!!.getInt("id"))
        }
        composable("imagem/{id}", listOf(navArgument("id") { type = NavType.IntType })) {
            VerseImageScreen(vm, nav, it.arguments!!.getInt("id"))
        }
        composable("dicionario") { DictionaryScreen(vm, nav) }
        composable("devocional") { DevotionalScreen(vm, nav) }
        composable("bloqueio") { LockVersePickerScreen(vm, nav) }
    }
}

/** Abas principais num HorizontalPager (deslizar entre abas) sincronizado com a barra inferior. */
@Composable
fun Home(vm: AppViewModel, nav: NavHostController) {
    val pager = rememberPagerState { tabs.size }
    val scope = rememberCoroutineScope()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    val sel = pager.currentPage == i
                    NavigationBarItem(selected = sel, onClick = { scope.launch { pager.animateScrollToPage(i, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) } },
                        icon = {
                            Crossfade(sel, label = "icon") { s -> Icon(if (s) t.selectedIcon else t.icon, null) }
                        }, label = { Text(t.label) })
                }
            }
        }
    ) { pad ->
        HorizontalPager(pager, Modifier.padding(bottom = pad.calculateBottomPadding()).consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding())),
            beyondViewportPageCount = 1, key = { it }) { page ->
            when (page) {
                0 -> BooksScreen(vm, nav)
                1 -> SearchScreen(vm, nav)
                2 -> StudyScreen(vm, nav)
                3 -> AssistantScreen(vm)
                else -> MoreScreen(vm, nav)
            }
        }
    }
}
