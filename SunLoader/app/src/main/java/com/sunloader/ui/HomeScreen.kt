package com.sunloader.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sunloader.core.Phase
import com.sunloader.UiState

@Composable
fun HomeScreen(state: UiState, onUrl: (String) -> Unit, onCancel: () -> Unit, onDownload: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp).fillMaxSize(),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("SunLoader", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            Text(
                "Cole o link de uma música ou playlist do Suno.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f),
                modifier = Modifier.padding(top = 4.dp, bottom = 28.dp),
            )

            OutlinedTextField(
                value = state.url,
                onValueChange = onUrl,
                enabled = !state.busy,
                singleLine = true,
                label = { Text("Link do Suno (música, playlist ou curto)") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = onDownload,
                enabled = state.url.isNotBlank() && !state.busy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(top = 0.dp),
            ) {
                Text(if (state.busy) "Baixando…" else "Baixar MP3", fontWeight = FontWeight.SemiBold)
            }

            AnimatedVisibility(state.busy) {
                TextButton(onClick = onCancel, modifier = Modifier.padding(top = 8.dp)) { Text("Cancelar") }
            }

            AnimatedContent(
                targetState = state.phase,
                contentKey = { it::class },
                transitionSpec = { (fadeIn(tween(250)) + slideInVertically { it / 4 }) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.padding(top = 28.dp).fillMaxWidth(),
                label = "phase",
            ) { phase -> PhaseCard(phase) }
        }
    }
}

@Composable
private fun PhaseCard(phase: Phase) = when (phase) {
    Phase.Idle -> Spacer(Modifier.height(1.dp))
    is Phase.Working -> {
        val target = if (phase.total > 0) phase.done / phase.total.toFloat() else 0f
        val progress by animateFloatAsState(target, tween(400), label = "progress")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (phase.total > 1) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(8.dp), strokeCap = androidx.compose.ui.graphics.StrokeCap.Round)
            else LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp), strokeCap = androidx.compose.ui.graphics.StrokeCap.Round)
            Text(
                if (phase.total > 1) "${phase.done}/${phase.total} · ${phase.name}" else phase.name.ifEmpty { "Preparando…" },
                maxLines = 1, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    is Phase.Done -> StatusRow(Icons.Filled.CheckCircle, "Salvo em ${phase.where}", MaterialTheme.colorScheme.primary)
    is Phase.Failed -> StatusRow(Icons.Filled.Warning, phase.message, MaterialTheme.colorScheme.error)
}

@Composable
private fun StatusRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: androidx.compose.ui.graphics.Color) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = tint)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
