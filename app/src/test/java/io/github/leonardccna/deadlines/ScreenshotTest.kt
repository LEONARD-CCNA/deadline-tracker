package io.github.leonardccna.deadlines

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.leonardccna.deadlines.model.Kind
import io.github.leonardccna.deadlines.ui.DeadlinesTheme
import io.github.leonardccna.deadlines.ui.EditForm
import io.github.leonardccna.deadlines.ui.EditScreen
import io.github.leonardccna.deadlines.ui.HomeScreen
import io.github.leonardccna.deadlines.ui.homeState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime

/**
 * Renders the screens with the sample week for the README. `./gradlew recordRoborazziDebug` writes them to
 * docs/screenshots; a plain test run only checks that they render.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun home(dark: Boolean) {
        compose.setContent {
            DeadlinesTheme(dark = dark) {
                HomeScreen(
                    state = homeState(SAMPLE_DEADLINES, SAMPLE_UNITS, NOW, ZONE),
                    remindersOff = false,
                    onAdd = {},
                    onOpen = {},
                    onToggleDone = { _, _ -> },
                    onTurnOnReminders = {},
                )
            }
        }
    }

    @Test
    fun homeLight() {
        home(dark = false)
        compose.onRoot().captureRoboImage("../docs/screenshots/home.png")
    }

    @Test
    fun homeDark() {
        home(dark = true)
        compose.onRoot().captureRoboImage("../docs/screenshots/home-dark.png")
    }

    @Test
    fun edit() {
        compose.setContent {
            DeadlinesTheme(dark = false) {
                EditScreen(
                    form = EditForm(
                        id = 3,
                        title = "CAT 2",
                        unitId = 1,
                        kind = Kind.CAT,
                        date = LocalDate.of(2026, 12, 21),
                        time = LocalTime.of(9, 0),
                        weight = "15",
                        notes = "Chapters 4 to 6: test design and coverage.",
                    ),
                    units = SAMPLE_UNITS,
                    onEdit = {},
                    onSave = {},
                    onBack = {},
                    onDelete = {},
                    onAddUnit = { _, _ -> null },
                )
            }
        }
        compose.onRoot().captureRoboImage("../docs/screenshots/edit.png")
    }

    @Test
    fun empty() {
        compose.setContent {
            DeadlinesTheme(dark = false) {
                HomeScreen(
                    state = homeState(emptyList(), emptyList(), NOW, ZONE),
                    remindersOff = false,
                    onAdd = {},
                    onOpen = {},
                    onToggleDone = { _, _ -> },
                    onTurnOnReminders = {},
                )
            }
        }
        compose.onRoot().captureRoboImage("../docs/screenshots/empty.png")
    }
}
