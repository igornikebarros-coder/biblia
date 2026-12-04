package com.igor.biblia

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import com.igor.biblia.ui.Accent
import com.igor.biblia.ui.BibliaTheme
import com.igor.biblia.ui.GreetingHeader
import com.igor.biblia.ui.SettingsScreen
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import androidx.work.Configuration
import androidx.work.WorkManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import java.io.File
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class UiPreviewTest {
    private val out = File("/workspace/biblia_previews").also { it.mkdirs() }
    private val docs = File("/workspace/biblia/docs").also { it.mkdirs() }

    private fun ensureFirebase(app: Application) {
        if (FirebaseApp.getApps(app).isEmpty()) {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1:android:1")
                    .setApiKey("test")
                    .setProjectId("test")
                    .build(),
            )
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun HomeTop(name: String?) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column {
                TopAppBar(title = { Text("Bíblia Sagrada", fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold) })
                Column(Modifier.padding(PaddingValues(16.dp, 4.dp, 16.dp, 24.dp))) {
                    GreetingHeader(firstName = name, now = LocalDateTime.of(2026, 12, 4, 9, 0), animated = false)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Continuar lendo", style = MaterialTheme.typography.labelLarge)
                                Text("Gênesis 1", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun capture(activity: ComponentActivity, wDp: Int, hDp: Int, file: File) {
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val d = activity.resources.displayMetrics.density
        val w = (wDp * d).toInt()
        val h = (hDp * d).toInt()
        val view = activity.findViewById<View>(android.R.id.content) ?: activity.window.decorView
        view.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, w, h)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        check(file.length() > 1000) { "screenshot vazia: $file" }
    }

    private fun activity(): ActivityController<ComponentActivity> =
        Robolectric.buildActivity(ComponentActivity::class.java).setup()

    @Test
    fun greetingPreview() {
        val c = activity()
        val a = c.get()
        a.setContent { BibliaTheme(ThemeMode.CLARO, Accent.CLASSICO) { HomeTop("Igor") } }
        c.resume()
        val f = File(out, "13_greeting.png")
        capture(a, 411, 280, f)
        f.copyTo(File(docs, "13_greeting.png"), overwrite = true)
    }

    @Test
    fun settingsPreview() {
        val app = application()
        ensureFirebase(app)
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(app, Configuration.Builder().setExecutor(java.util.concurrent.Executors.newSingleThreadExecutor()).build())
        }
        val vm = AppViewModel(app)
        val c = activity()
        val a = c.get()
        a.setContent {
            BibliaTheme(ThemeMode.CLARO, Accent.CLASSICO) {
                SettingsScreen(vm, rememberNavController())
            }
        }
        c.resume()
        val f = File(out, "14_settings.png")
        capture(a, 411, 3400, f)
        f.copyTo(File(docs, "14_settings.png"), overwrite = true)
    }

    private fun application(): Application =
        androidx.test.core.app.ApplicationProvider.getApplicationContext()
}
