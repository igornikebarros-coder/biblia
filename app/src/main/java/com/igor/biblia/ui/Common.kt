package com.igor.biblia.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Renderiza o texto da IA: linhas curtas sem pontuação final viram títulos. */
@Composable
fun AiText(text: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val heading = line.length <= 48 && !line.startsWith("•") && line.last() !in ".,;!?”\")" && !line.first().isDigit()
            if (heading) Text(line.trimEnd(':'), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
            else Text(line, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Bloco que carrega uma explicação da IA (com cache) e mostra estado de carregando/erro. */
@Composable
fun AiBlock(key: Any, load: suspend (force: Boolean) -> Result<String>, regenerable: Boolean = true) {
    var state by remember(key) { mutableStateOf<Result<String>?>(null) }
    var loading by remember(key) { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(key) { loading = true; state = load(false); loading = false }
    AnimatedContent(targetState = loading to state, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) using SizeTransform(clip = false) }, label = "ai") { (ld, st) ->
    Column {
    when {
        ld -> Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 16.dp)) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
            Spacer(Modifier.width(12.dp)); Text("Gerando explicação com IA…", style = MaterialTheme.typography.bodyMedium)
        }
        st?.isSuccess == true -> {
            AiText(st!!.getOrThrow())
            if (regenerable) TextButton(onClick = { scope.launch { loading = true; state = load(true); loading = false } }) { Text("Gerar novamente") }
            Text("Gerado por IA (Gemini). Confira sempre com o texto bíblico.", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> Column {
            Text(st?.exceptionOrNull()?.message ?: "Erro", color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { scope.launch { loading = true; state = load(true); loading = false } }) { Text("Tentar de novo") }
        }
    }
    }
    }
}

/** Clique com "mola": encolhe ao pressionar e volta com spring. */
fun Modifier.bounceClick(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), label = "bounce")
    graphicsLayer { scaleX = scale; scaleY = scale }.clickable(src, ripple(bounded = false), onClick = onClick)
}

/** Escala suave para cards com onClick próprio (passe o mesmo interactionSource ao card). */
fun Modifier.pressScale(src: MutableInteractionSource, pressedScale: Float = 0.97f): Modifier = composed {
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), label = "press")
    graphicsLayer { scaleX = scale; scaleY = scale }
}

fun copyText(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Bíblia", text))
    Toast.makeText(ctx, "Copiado", Toast.LENGTH_SHORT).show()
}

fun shareText(ctx: Context, text: String) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Compartilhar"))
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 16.dp, bottom = 6.dp))
