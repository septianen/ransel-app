package app.ransel.feature.itinerary

/** Where a tap on an itinerary list card should go. */
enum class ItineraryItemDestination { Detail, Edit }

/** The two tappable parts of a card: the row itself, and the info ("i") icon. */
enum class ItineraryItemTap { Card, Info }

/**
 * Editors tap the card to open the form; the info icon always opens Activity details.
 * Viewers have no form, so both taps open details. Scheduled and unscheduled rows share this.
 */
fun itineraryItemDestination(canEdit: Boolean, tap: ItineraryItemTap): ItineraryItemDestination =
    if (tap == ItineraryItemTap.Info || !canEdit) ItineraryItemDestination.Detail else ItineraryItemDestination.Edit
