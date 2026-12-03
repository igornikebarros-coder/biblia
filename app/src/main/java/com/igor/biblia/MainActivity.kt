package com.igor.biblia

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.igor.biblia.ui.*

data class Tab(val route: String, val label: String, val icon: ImageVector)

val tabs = listOf(
    Tab("biblia", "Bíblia", Icons.AutoMirrored.Outlined.MenuBook),
    Tab("buscar", "Buscar", Icons.Outlined.Search),
    Tab("estudo", "Estudo", Icons.Outlined.School),
    Tab("assistente", "Assistente", Icons.Outlined.AutoAwesome),
    Tab("mais", "Mais", Icons.Outlined.Menu),
)

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val mode by vm.theme.collectAsState()
            val dark = isDark(mode, isSystemInDarkTheme())
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                )
            }
            BibliaTheme(mode) { App(vm) }
        }
    }
}

fun NavHostController.openReader(book: Int, chapter: Int, verse: Int = 0) = navigate("ler/$book/$chapter?v=$verse")

@Composable
fun App(vm: AppViewModel) {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val msg by vm.message.collectAsState()
    LaunchedEffect(msg) { msg?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show(); vm.message.value = null } }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (tabs.any { it.route == route }) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(selected = route == t.route, onClick = {
                        nav.navigate(t.route) { popUpTo("biblia") { saveState = true }; launchSingleTop = true; restoreState = true }
                    }, icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = "biblia", modifier = Modifier.padding(bottom = pad.calculateBottomPadding()).consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding()))) {
            composable("biblia") { BooksScreen(vm, nav) }
            composable("buscar") { SearchScreen(vm, nav) }
            composable("estudo") { StudyScreen(vm, nav) }
            composable("assistente") { AssistantScreen(vm) }
            composable("mais") { MoreScreen(vm, nav) }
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
            composable("sobre") { AboutScreen(nav) }
        }
    }
}
