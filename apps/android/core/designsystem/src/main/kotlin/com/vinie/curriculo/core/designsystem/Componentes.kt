package com.vinie.curriculo.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RoomService
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Ícones citados nos JSON da base (editor.json, presets.json) pelo nome do Material Icons. */
fun icone(nome: String?): ImageVector = when (nome) {
    "Person" -> Icons.Outlined.Person
    "Flag" -> Icons.Outlined.Flag
    "Notes" -> Icons.AutoMirrored.Outlined.Notes
    "Work" -> Icons.Outlined.Work
    "School" -> Icons.Outlined.School
    "Psychology" -> Icons.Outlined.Psychology
    "Translate" -> Icons.Outlined.Translate
    "Code" -> Icons.Outlined.Code
    "Verified" -> Icons.Outlined.Verified
    "VolunteerActivism" -> Icons.Outlined.VolunteerActivism
    "Badge" -> Icons.Outlined.Badge
    "BusinessCenter" -> Icons.Outlined.BusinessCenter
    "TrendingUp" -> Icons.Outlined.TrendingUp
    "MedicalServices" -> Icons.Outlined.MedicalServices
    "Engineering" -> Icons.Outlined.Engineering
    "RoomService" -> Icons.Outlined.RoomService
    "LocalShipping" -> Icons.Outlined.LocalShipping
    "Palette" -> Icons.Outlined.Palette
    else -> Icons.Outlined.Description
}

/** Cor da nota ATS: verde ≥ 85, âmbar ≥ 60, vermelho abaixo. */
fun corNota(nota: Int): Color = when {
    nota >= 85 -> Color(0xFF2E7D32)
    nota >= 60 -> Color(0xFFB26A00)
    else -> Color(0xFFC62828)
}

@Composable
fun SeloNota(nota: Int, modifier: Modifier = Modifier) {
    Surface(modifier.size(44.dp), shape = CircleShape, color = corNota(nota).copy(alpha = .14f)) {
        Box(contentAlignment = Alignment.Center) {
            Text("$nota", color = corNota(nota), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun EstadoVazio(icone: ImageVector, titulo: String, texto: String, modifier: Modifier = Modifier, acao: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        androidx.compose.material3.Icon(icone, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(16.dp))
        Text(titulo, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.size(8.dp))
        Text(texto, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(24.dp))
        acao()
    }
}

/** Faixa de aviso do perfil do país (campo desaconselhado ou esperado). */
@Composable
fun Aviso(texto: String, modifier: Modifier = Modifier, forte: Boolean = false) {
    Row(modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.Top) {
        Text(if (forte) "⚠" else "ℹ", color = if (forte) Color(0xFFB26A00) else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
