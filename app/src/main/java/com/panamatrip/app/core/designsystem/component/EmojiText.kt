package com.panamatrip.app.core.designsystem.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow

/**
 * Familia de emojis activa: `null` = emoji nativo del sistema. La provee la
 * raíz de la app según la preferencia de Configuración (Sistema vs. Noto
 * 3D); si la fuente remota no está disponible, queda null y todo cae al
 * emoji del teléfono sin efectos visibles.
 */
val LocalEmojiFontFamily = staticCompositionLocalOf<FontFamily?> { null }

/** Texto pensado para glifos de emoji (símbolos de colecciones, sellos). */
@Composable
fun EmojiText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE,
) {
    val emojiFamily = LocalEmojiFontFamily.current
    Text(
        text = text,
        modifier = modifier,
        style = if (emojiFamily != null) style.copy(fontFamily = emojiFamily) else style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
