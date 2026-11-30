package app.ransel.feature

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.ransel.feature.itinerary.UnscheduledRow
import app.ransel.shared.dto.ItineraryItemDto
import app.ransel.shared.model.Category
import app.ransel.ui.theme.IrisTheme
import app.ransel.ui.theme.ThemeMode
import kotlin.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en")
class ItineraryItemTapUiTest {
    @get:Rule val rule = createComposeRule()

    private val item = ItineraryItemDto(
        id = "i1",
        tripId = "t1",
        title = "Museum Angkut",
        category = Category.ATTRACTION,
        sortOrder = 1.0,
        createdAt = Instant.parse("2026-11-30T00:00:00Z"),
        updatedAt = Instant.parse("2026-11-30T00:00:00Z"),
    )

    @Test
    fun editorInfoIconOpensDetailsWithoutTheCardEdit() {
        var card: String? = null
        var info: String? = null
        rule.setContent {
            IrisTheme(ThemeMode.LIGHT) {
                UnscheduledRow(
                    item = item,
                    onOpen = { card = "card" },
                    onSchedule = {},
                    onOpenDetail = { info = "info" },
                    canEdit = true,
                )
            }
        }

        rule.onNodeWithContentDescription("View activity details").performClick()
        assertEquals("info", info)
        assertNull(card)
    }

    @Test
    fun editorCardOpensTheForm() {
        var card: String? = null
        var info: String? = null
        rule.setContent {
            IrisTheme(ThemeMode.LIGHT) {
                UnscheduledRow(
                    item = item,
                    onOpen = { card = "card" },
                    onSchedule = {},
                    onOpenDetail = { info = "info" },
                    canEdit = true,
                )
            }
        }

        rule.onNodeWithText("Museum Angkut").performClick()
        assertEquals("card", card)
        assertNull(info)
    }

    @Test
    fun viewerCardOpensDetails() {
        var card: String? = null
        var info: String? = null
        rule.setContent {
            IrisTheme(ThemeMode.LIGHT) {
                UnscheduledRow(
                    item = item,
                    onOpen = { card = "card" },
                    onSchedule = null,
                    onOpenDetail = { info = "info" },
                    canEdit = false,
                )
            }
        }

        rule.onNodeWithText("Museum Angkut").performClick()
        assertEquals("card", card)
        assertNull(info)
        rule.onAllNodesWithContentDescription("View activity details").assertCountEquals(1)
        rule.onNodeWithContentDescription("View activity details").performClick()
        assertEquals("info", info)
        assertEquals("card", card)
    }
}
