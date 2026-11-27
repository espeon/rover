package vg.nat.rover

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.text.BreakIterator
import java.util.Locale

internal fun applyTextCase(value: String, letterCase: String, locale: Locale): String = when (letterCase) {
    "lower" -> value.lowercase(locale)
    "upper" -> value.uppercase(locale)
    "title" -> {
        val lower = value.lowercase(locale)
        val iterator = BreakIterator.getWordInstance(locale).apply { setText(lower) }
        buildString {
            var start = iterator.first()
            var end = iterator.next()
            while (end != BreakIterator.DONE) {
                val word = lower.substring(start, end)
                append(if (word.firstOrNull()?.isLetter() == true) word.replaceFirstChar { it.titlecase(locale) } else word)
                start = end
                end = iterator.next()
            }
        }
    }
    else -> value
}

@Composable
internal fun roverTextStyle(spec: TextSpec, color: Color, align: TextAlign = TextAlign.Unspecified): TextStyle {
    val app = LocalContext.current.applicationContext as RoverApplication
    val file = spec.font?.let(app.assets::resolve)
    val version = if (file?.isFile == true) file.lastModified() else 0L
    val family = remember(spec.font, version) { app.assets.loadFont(spec.font) }
    return TextStyle(color = color, fontFamily = family, fontSize = spec.sizeSp.sp, fontWeight = FontWeight(spec.weight),
        fontStyle = if (spec.italic) FontStyle.Italic else FontStyle.Normal, letterSpacing = spec.letterSpacingEm.em, textAlign = align)
}
