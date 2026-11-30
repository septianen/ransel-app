package app.ransel.feature

import app.ransel.feature.itinerary.ItineraryItemDestination
import app.ransel.feature.itinerary.ItineraryItemTap
import app.ransel.feature.itinerary.itineraryItemDestination
import kotlin.test.Test
import kotlin.test.assertEquals

/** Card vs info-icon routing on itinerary list items (scheduled and unscheduled share this). */
class ItineraryItemTapTest {
    @Test
    fun editorCardOpensTheFormAndInfoOpensDetails() {
        assertEquals(ItineraryItemDestination.Edit, itineraryItemDestination(canEdit = true, tap = ItineraryItemTap.Card))
        assertEquals(ItineraryItemDestination.Detail, itineraryItemDestination(canEdit = true, tap = ItineraryItemTap.Info))
    }

    @Test
    fun viewerNeverOpensTheForm() {
        assertEquals(ItineraryItemDestination.Detail, itineraryItemDestination(canEdit = false, tap = ItineraryItemTap.Card))
        assertEquals(ItineraryItemDestination.Detail, itineraryItemDestination(canEdit = false, tap = ItineraryItemTap.Info))
    }
}
