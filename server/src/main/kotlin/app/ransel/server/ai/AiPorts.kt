package app.ransel.server.ai

import app.ransel.shared.dto.OpeningHoursLine
import app.ransel.shared.model.Category
import app.ransel.shared.model.Interest
import app.ransel.shared.model.PriceLevel
import app.ransel.shared.model.TravelStyle
import kotlinx.serialization.Serializable

/*
 * The two outside services behind Explore AI, as interfaces: the pipeline (RecommendationService) is built and
 * tested against fakes, and the real HTTP clients only have to honour these shapes.
 */

/** What the LLM is asked for. */
data class LlmQuery(
    val destination: String,
    val days: Int,
    /** First day of the trip, as `YYYY-MM-DD`: the prompt names the month so seasonal places fit. */
    val startDate: String,
    val priceLevel: PriceLevel,
    /** Local price edges for this destination and month; null = unknown, the prompt then has no numbers. */
    val priceGuide: PriceGuide?,
    val interests: List<Interest>,
    /** Destination interests the user ticked ("Sakura", "Diving"). */
    val extraInterests: List<String>,
    val style: TravelStyle,
    val notes: String?,
    /** Names the user liked / skipped in this trip, as a taste signal. */
    val liked: List<String>,
    val skipped: List<String>,
    /** The trip's picked destination point (V19); biases the Places lookups, never part of the prompt. */
    val center: Pair<Double, Double>? = null,
    val count: Int,
    /** Poll search (Jelajah): every suggestion is of this category, e.g. LODGING for a stay poll. */
    val onlyCategory: Category? = null,
    /** Poll search: a budget in words ("up to about 50 USD per night"); the model treats it as a wish, not a filter. */
    val budget: String? = null,
    /**
     * How the group gets around at the destination (plan explore-trip-one-tap): the trip's local transport, else its main
     * travel mode. Shapes how spread out the places may be. Null = unknown, no prompt line.
     */
    val transport: TripTransport? = null,
)

/** The trip's way of getting around, for the prompt. */
enum class TripTransport { MOTORCYCLE, CAR, RIDE_HAILING, PUBLIC_TRANSPORT, TAXI }

/** Local transport first (the creator's own answer for the destination); "Belum tahu" falls back to the main mode. */
fun tripTransport(
    local: app.ransel.shared.model.LocalTransport?,
    main: app.ransel.shared.model.MainTravelMode?,
): TripTransport? = when (local) {
    app.ransel.shared.model.LocalTransport.RENT_MOTORCYCLE -> TripTransport.MOTORCYCLE
    app.ransel.shared.model.LocalTransport.RENT_CAR -> TripTransport.CAR
    app.ransel.shared.model.LocalTransport.RIDE_HAILING -> TripTransport.RIDE_HAILING
    app.ransel.shared.model.LocalTransport.PUBLIC_TRANSPORT -> TripTransport.PUBLIC_TRANSPORT
    app.ransel.shared.model.LocalTransport.TAXI -> TripTransport.TAXI
    app.ransel.shared.model.LocalTransport.UNKNOWN, null -> when (main) {
        app.ransel.shared.model.MainTravelMode.MOTORCYCLE -> TripTransport.MOTORCYCLE
        app.ransel.shared.model.MainTravelMode.CAR -> TripTransport.CAR
        app.ransel.shared.model.MainTravelMode.PUBLIC_TRANSPORT -> TripTransport.PUBLIC_TRANSPORT
        null -> null
    }
}

/** One suggestion from the LLM. Nothing here is trusted until a place with that name is found. */
@Serializable
data class LlmCandidate(
    val name: String,
    val category: Category = Category.ATTRACTION,
    val reason: String = "",
    val priceLevel: Int? = null,
    /** Typical cost per person in USD (a meal, a ticket); null for free places. The price filter compares it with [PriceGuide]. */
    val costUsd: Double? = null,
    val suggestedDurationMin: Int? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    // Detail text, written in the same call (docs/specs/voting-spec.md "Place detail"). Missing or unsure = null/empty.
    val about: String? = null,
    val highlights: List<String> = emptyList(),
    val openingHours: List<OpeningHoursLine> = emptyList(),
    val bestTime: String? = null,
)

/** Detail text of one place asked on its own (the itinerary reopened a place whose cached text expired). */
@Serializable
data class LlmPlaceText(
    val about: String? = null,
    val highlights: List<String> = emptyList(),
    val openingHours: List<OpeningHoursLine> = emptyList(),
    val bestTime: String? = null,
    val costUsd: Double? = null,
)

/** Spend per person in USD at the edge between `$` and `$$` ([lowMaxUsd]) and between `$$` and `$$$` ([midMaxUsd]). */
data class PriceGuide(val lowMaxUsd: Double, val midMaxUsd: Double)

/** Destination interests for the Explore form plus a price guide, as asked from the LLM. */
data class InterestSuggestions(
    val interests: List<String>,
    /** Typical spend per person per day (USD) at the edge between `$` and `$$`. */
    val lowMaxUsd: Double,
    /** Same, between `$$` and `$$$`. */
    val midMaxUsd: Double,
)

interface LlmClient {
    /** Stored next to cached results. */
    val modelName: String

    /** Returns the parsed suggestions. Throws on transport errors or unparseable output (the caller retries once). */
    suspend fun suggest(query: LlmQuery): List<LlmCandidate>

    /** Short call for the Explore form. [language] is `id` or `en`; [month] is `YYYY-MM`. Throws on failure. */
    suspend fun suggestInterests(destination: String, month: String, language: String): InterestSuggestions

    /** Detail text for one known place (name and address come from Google or our cache). Default: not supported. */
    suspend fun describe(name: String, address: String?): LlmPlaceText =
        throw UnsupportedOperationException("describe is not supported")

    /** Explore Inspirasi: the next interview question plus what the model read so far. Throws on failure. */
    suspend fun inspirationQuestion(input: InspirationQuestionInput): LlmInspirationQuestion =
        throw UnsupportedOperationException("inspirationQuestion is not supported")

    /** Explore Inspirasi: activity type + region cards (or one refreshed card). Throws on failure. */
    suspend fun inspirationCards(input: InspirationCardsInput): LlmInspirationCards =
        throw UnsupportedOperationException("inspirationCards is not supported")

    /** Reads a receipt photo. Throws on transport errors or unparseable output. Default: not supported. */
    suspend fun readReceipt(image: ByteArray, mimeType: String): LlmReceipt =
        throw UnsupportedOperationException("readReceipt is not supported")
}

/** What the model read from a receipt; amounts in major units of [currency] as printed. [total] null = not readable. */
@kotlinx.serialization.Serializable
data class LlmReceipt(
    val placeName: String? = null,
    /** yyyy-MM-dd */
    val date: String? = null,
    val currency: String? = null,
    val items: List<LlmReceiptLine> = emptyList(),
    val tax: Double? = null,
    /** Printed rate on a tax line, such as "10%". Not an amount. */
    val taxRate: String? = null,
    val service: Double? = null,
    /** Money taken off, as a positive number. Not an item line. */
    val discount: Double? = null,
    /** Printed Promo / discount label when the model (or a folded line) named it. */
    val discountName: String? = null,
    val total: Double? = null,
)

@kotlinx.serialization.Serializable
data class LlmReceiptLine(
    val name: String = "",
    val quantity: Int? = null,
    /** The line total, quantity already included. */
    val amount: Double? = null,
)

data class PlaceDetails(
    val placeId: String,
    val lat: Double,
    val lng: Double,
    val address: String?,
    /** Author credit of the first photo; only filled when asked for. */
    val photoAttribution: String? = null,
)

/** Image bytes of a place photo, as Google serves them. */
class PlacePhoto(val bytes: ByteArray, val contentType: String)

/** Google refused the photo request for quota or permission reasons (429/403); the proxy answers 404 and counts it. */
class PlacesQuotaException(status: Int) : RuntimeException("Places photo HTTP $status")

interface PlacesClient {
    /** Text Search (IDs Only: free). Null = no such place, which drops the candidate. */
    suspend fun findPlaceId(name: String, destination: String): String?

    /** Like [findPlaceId], biased to [center] (the trip's picked destination) when there is one. */
    suspend fun findPlaceIdNear(name: String, destination: String, center: Pair<Double, Double>?): String? =
        findPlaceId(name, destination)

    /**
     * Place Details with a minimal field mask, Essentials tier only (no rating or price: those are Enterprise).
     * [withPhotoCredit] adds the photo author, which is for the cards the user actually sees.
     */
    suspend fun details(placeId: String, withPhotoCredit: Boolean): PlaceDetails?

    /** First photo of the place, null if it has none. Throws [PlacesQuotaException] when Google rejects for quota. */
    suspend fun photo(placeId: String): PlacePhoto?
}

/** A validated suggestion as kept in `recommendation_cache`. No photo: it is fetched when shown. */
@Serializable
data class CachedPlace(
    val placeId: String,
    val name: String,
    val category: Category,
    val reason: String,
    val priceLevel: Int? = null,
    /** The LLM's cost estimate in USD per person, kept so the price filter can run on cached entries. */
    val costUsd: Double? = null,
    val suggestedDurationMin: Int,
    val lat: Double,
    val lng: Double,
    val address: String? = null,
    val about: String? = null,
    val highlights: List<String> = emptyList(),
    val openingHours: List<OpeningHoursLine> = emptyList(),
    val bestTime: String? = null,
)

/** What `place_detail_cache` keeps per place, so the itinerary can open it again later. */
@Serializable
data class CachedDetail(
    val name: String,
    val address: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val about: String? = null,
    val highlights: List<String> = emptyList(),
    val openingHours: List<OpeningHoursLine> = emptyList(),
    val bestTime: String? = null,
    val costUsd: Double? = null,
)

/** [placeSearch] null = destination search falls back to the built-in region list. */
class AiServices(val llm: LlmClient, val places: PlacesClient, val placeSearch: PlaceSearch? = null)
