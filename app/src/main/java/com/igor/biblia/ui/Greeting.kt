package com.igor.biblia.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBR = Locale("pt", "BR")
private val dateFmt = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR)

/** Primeiro nome do perfil (Google), ou null se não houver. */
fun firstNameOf(displayName: String?): String? =
    displayName?.trim()?.split(Regex("\\s+"))?.firstOrNull()?.takeIf { it.isNotBlank() }

/** "Bom dia" (5–11h), "Boa tarde" (12–17h), "Boa noite" (18–4h). */
fun greetingWord(hour: Int): String = when (hour) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}

/** "Bom dia, Igor" com login; "Bom dia!" sem nome. */
fun greetingText(hour: Int, firstName: String? = null): String {
    val word = greetingWord(hour)
    val name = firstNameOf(firstName)
    return if (name != null) "$word, $name" else "$word!"
}

fun dateSubtitle(date: LocalDate = LocalDate.now()): String =
    date.format(dateFmt).replaceFirstChar { if (it.isLowerCase()) it.titlecase(ptBR) else it.toString() }

/**
 * Saudação no topo da tela inicial. Atualiza ao voltar ao app (hora atual).
 * [now] e [firstName] podem ser fixados em prévias/testes.
 */
@Composable
fun GreetingHeader(
    firstName: String? = null,
    now: LocalDateTime? = null,
    animated: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.lifecycle.addObserver(obs)
        onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }
    val time = now ?: remember(tick) { LocalDateTime.now() }
    val title = greetingText(time.hour, firstName)
    val subtitle = dateSubtitle(time.toLocalDate())

    var visible by remember { mutableStateOf(!animated) }
    LaunchedEffect(Unit) { visible = true }

    AnimatedVisibility(
        visible,
        modifier = modifier.fillMaxWidth(),
        enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { -it / 3 },
    ) {
        Column(Modifier.padding(top = 8.dp, bottom = 14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
