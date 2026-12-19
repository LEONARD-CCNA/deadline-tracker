package io.github.leonardccna.deadlines

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.leonardccna.deadlines.data.AppDatabase
import io.github.leonardccna.deadlines.ui.DeadlinesTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The whole app, driven like a student would, on an in-memory database at a fixed time. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel7)
class UiTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = AppDatabase.inMemory(ApplicationProvider.getApplicationContext())
        runBlocking {
            SAMPLE_UNITS.forEach { db.units().insert(it) }
            SAMPLE_DEADLINES.forEach { db.deadlines().insert(it) }
        }
        val container = AppContainer(db, CLOCK, ZONE, FakeReminders())
        compose.setContent { DeadlinesTheme { DeadlinesNav(container) } }
        waitFor("Socket chat lab")
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun waitFor(text: String, substring: Boolean = false) {
        try {
            compose.waitUntil(timeoutMillis = 10_000) {
                compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: ComposeTimeoutException) {
            // Say what was on screen instead, so a failure in CI can be read from the log.
            throw AssertionError("\"$text\" never appeared. On screen:\n" + compose.onRoot().printToString(), e)
        }
    }

    private fun scrollTo(text: String) {
        compose.onNodeWithTag("list").performScrollToNode(hasText(text))
    }

    /** Brings a row of the list into view and taps the node with this tag. */
    private fun tapInList(tag: String) {
        compose.onNodeWithTag("list").performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    private fun save() {
        compose.onNodeWithTag("save").performScrollTo().performClick()
    }

    @Test
    fun theHomeScreenShowsWhatIsDueFirstAndWarnsOfABusyStretch() {
        scrollTo("Overdue (1)")
        compose.onNodeWithText("Overdue (1)").assertExists()
        compose.onNodeWithText("Busy stretch: 3 deadlines from Mon 21 Dec to Wed 23 Dec. Start early.").assertExists()
        scrollTo("Final exam")
        compose.onNodeWithText("Later (2)").assertExists()
    }

    @Test
    fun tickingADeadlineMovesItToDone() {
        tapInList("done-2")
        scrollTo("Done (2)")
        waitFor("Done (2)")
    }

    @Test
    fun aNewDeadlineNeedsANameAndADay() {
        compose.onNodeWithTag("add").performClick()
        save()
        waitFor("Give it a name, like \"CAT 2\" or \"Lab report\".")
        compose.onNodeWithText("Pick the day it's due.").assertExists()
    }

    @Test
    fun editingADeadlineSavesTheChange() {
        tapInList("deadline-3")
        compose.onNodeWithText("Edit deadline").assertExists()
        compose.onNodeWithTag("title").performTextReplacement("CAT 2 (room 4)")
        save()
        waitFor("CAT 2 (room 4)")
    }

    @Test
    fun deletingOffersUndo() {
        tapInList("deadline-6")
        compose.onNodeWithTag("delete").performClick()
        waitFor("Deleted \"Group presentation\"")
        compose.onNodeWithText("Undo").performClick()
        scrollTo("Group presentation")
        waitFor("Group presentation")
    }
}
