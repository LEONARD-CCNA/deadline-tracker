package io.github.leonardccna.deadlines.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * A calm ink-blue base so the colours that carry meaning stand out: each unit's own colour, amber for today and
 * red for late. Unit colours are distinct in both themes and are always shown next to the unit code, never alone.
 */
private val Ink = Color(0xFF1D2340)
private val Paper = Color(0xFFF6F7FA)

private val Light = lightColorScheme(
    primary = Color(0xFF2E3A8C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Ink,
    secondaryContainer = Color(0xFFE4E7F2),
    onSecondaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE6E8F0),
    onSurfaceVariant = Color(0xFF4A4F66),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF9096AE),
    outlineVariant = Color(0xFFD5D8E4),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFBAC3FF),
    onPrimary = Color(0xFF16205E),
    primaryContainer = Color(0xFF2E3A8C),
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondaryContainer = Color(0xFF2A2F45),
    onSecondaryContainer = Color(0xFFE1E3F1),
    background = Color(0xFF11131C),
    onBackground = Color(0xFFE3E4EE),
    surface = Color(0xFF11131C),
    onSurface = Color(0xFFE3E4EE),
    surfaceVariant = Color(0xFF2A2D3C),
    onSurfaceVariant = Color(0xFFC3C6D8),
    surfaceContainer = Color(0xFF1A1D29),
    surfaceContainerHigh = Color(0xFF222534),
    outline = Color(0xFF8D91A6),
    outlineVariant = Color(0xFF3A3E50),
    error = Color(0xFFF2B8B5),
)

/** Unit colours, by [io.github.leonardccna.deadlines.model.CourseUnit.colour]. */
private val UnitLight = listOf(0xFF2E6BD6, 0xFFE0702E, 0xFF14967E, 0xFFB0398F, 0xFF7A5BD1, 0xFF9C7A12).map { Color(it) }
private val UnitDark = listOf(0xFF7FA8F2, 0xFFF2A06E, 0xFF5CCDB4, 0xFFE07FC4, 0xFFB4A0F2, 0xFFD9B954).map { Color(it) }

object Urgency {
    val late = Color(0xFFC62828)
    val lateDark = Color(0xFFFF8A80)
    val today = Color(0xFFB26A00)
    val todayDark = Color(0xFFFFC266)
}

/** Follows the theme in use rather than the system setting, so previews and screenshots in either theme are right. */
@Composable
private fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun unitColour(index: Int?): Color {
    if (index == null) return MaterialTheme.colorScheme.outline
    val palette = if (isDark()) UnitDark else UnitLight
    return palette[index.mod(palette.size)]
}

@Composable
fun lateColour(): Color = if (isDark()) Urgency.lateDark else Urgency.late

@Composable
fun todayColour(): Color = if (isDark()) Urgency.todayDark else Urgency.today

@Composable
fun DeadlinesTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
