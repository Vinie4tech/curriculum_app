package com.vinie.curriculo.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.vinie.curriculo.core.model.Textos

/** Textos do idioma do app (shared/i18n), disponíveis em qualquer tela. */
val LocalTextos = staticCompositionLocalOf { Textos.vazio }

@Composable
fun t(chave: String, vararg params: Pair<String, Any?>): String = LocalTextos.current.t(chave, *params)

// Índigo da marca (mesmo do ícone e do AccentColor do iOS). Sem cores dinâmicas: a identidade é a mesma em todo aparelho.
private val Claro = lightColorScheme(
    primary = Color(0xFF4338CA), onPrimary = Color.White, primaryContainer = Color(0xFFE0E7FF), onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF5B5D72), onSecondary = Color.White, secondaryContainer = Color(0xFFE3E1F9), onSecondaryContainer = Color(0xFF181A2C),
    tertiary = Color(0xFF15803D), onTertiary = Color.White, tertiaryContainer = Color(0xFFDCFCE7), onTertiaryContainer = Color(0xFF052E16),
    background = Color(0xFFFBF8FF), surface = Color(0xFFFBF8FF), surfaceVariant = Color(0xFFE4E1EC),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F2FB), surfaceContainer = Color(0xFFEFECF6),
    surfaceContainerHigh = Color(0xFFE9E7F0), surfaceContainerHighest = Color(0xFFE3E1EA),
)
private val Escuro = darkColorScheme(
    primary = Color(0xFFC0C1FF), onPrimary = Color(0xFF1E1B6B), primaryContainer = Color(0xFF3730A3), onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFC4C5DD), onSecondary = Color(0xFF2D2F42), secondaryContainer = Color(0xFF434659), onSecondaryContainer = Color(0xFFE0E1F9),
    tertiary = Color(0xFF86EFAC), onTertiary = Color(0xFF052E16), tertiaryContainer = Color(0xFF166534), onTertiaryContainer = Color(0xFFDCFCE7),
    background = Color(0xFF131318), surface = Color(0xFF131318),
)

/** escuro: null segue o sistema. */
@Composable
fun CurriculoTema(textos: Textos, escuro: Boolean? = null, conteudo: @Composable () -> Unit) {
    val cores = if (escuro ?: isSystemInDarkTheme()) Escuro else Claro
    CompositionLocalProvider(
        LocalTextos provides textos,
        LocalLayoutDirection provides if (textos.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(colorScheme = cores, content = conteudo)
    }
}
