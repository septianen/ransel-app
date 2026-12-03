package app.ransel.shared.dto

import app.ransel.shared.model.PaymentMethodKind
import app.ransel.shared.serialization.Timestamp
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/* Group money (PRD "Getting paid", "Receipt photo"): payment info and receipts. */

/** Account → Info pembayaran. Only the owner and members who owe them money ever see it. */
@Serializable
data class PaymentMethodDto(
    val id: String,
    val kind: PaymentMethodKind,
    /** Bank or wallet name as typed, e.g. "BCA", "GoPay". */
    val provider: String,
    val accountNumber: String,
    val holderName: String,
    val isPrimary: Boolean = false,
    val createdAt: Timestamp,
    val updatedAt: Timestamp,
)

/**
 * POST / PATCH /me/payment-methods. Validation (domain.validatePaymentMethod): provider 1–40, accountNumber 4–40 digits,
 * spaces or dashes (an e-wallet uses the phone number), holderName 1–80. At most 10 per account (422 `id = TOO_MANY`).
 * Setting isPrimary clears it on the others.
 */
@Serializable
data class PaymentMethodInput(
    val kind: PaymentMethodKind,
    val provider: String,
    val accountNumber: String,
    val holderName: String,
    val isPrimary: Boolean = false,
)

/** GET pay-info ("Bayar ke <name>"). [amountMinor] = the open transfer between the two members in [currency]. */
@Serializable
data class PayInfoDto(
    val toMemberId: String,
    val displayName: String,
    val amountMinor: Long,
    val currency: String,
    /** Empty for a member without an account or one who saved no payment info. Primary first. */
    val methods: List<PaymentMethodDto> = emptyList(),
)

/**
 * POST /receipts/parse: what Gemini read from the photo. Nothing here is stored on the expense; the app fills the form
 * and the user checks it before saving. Amounts are in [currency] minor units. [items] + [taxMinor] + [serviceMinor]
 * − [discountMinor] may differ from [totalMinor] (the printed total) when the reading is off. The app saves the sum of
 * the lines the user keeps, including a Promo line for [discountMinor], and does not store [totalMinor]. On the scan
 * screen a difference is only a warning and never blocks Save; it is not shown when the expense is opened again. One
 * credit per photo that returned a total. Editing the expense later does not call this endpoint and does not spend a
 * credit.
 */
@Serializable
data class ReceiptDraftDto(
    val placeName: String? = null,
    val spentOn: LocalDate? = null,
    /** ISO code the receipt is in; the trip's base currency when the receipt does not say. */
    val currency: String,
    val items: List<ReceiptLineDto> = emptyList(),
    val taxMinor: Long = 0,
    val serviceMinor: Long = 0,
    /**
     * Money taken off, as a positive amount (how much was subtracted). 0 when the receipt has no Promo, or when the
     * items already equal the printed total (included tax is not a discount line).
     */
    val discountMinor: Long = 0,
    /** Printed Promo / discount label ("Promo", "Diskon"). Null when there was none or only the amount was read. */
    val discountName: String? = null,
    val totalMinor: Long,
    /** The wallet after the charge. */
    val credits: CreditsDto,
    /**
     * Printed included-tax rate, such as "10%", when the receipt said one. Null when it did not.
     * Not an amount. The app shows "10%" when this is null.
     */
    val includedTaxRate: String? = null,
)

@Serializable
data class ReceiptLineDto(
    val name: String,
    /** As printed ("x2"); null when not printed. [amountMinor] is already the line total. */
    val quantity: Int? = null,
    val amountMinor: Long,
)

/**
 * GET /fx/rate?from=JPY&to=IDR&date=2026-12-06: 1 [from] = [rate] [to], from the ECB reference rates crossed through EUR.
 * [date] is the day the rate is from: the latest on or before the asked day ([stale] = it is earlier, e.g. a weekend).
 */
@Serializable
data class FxRateDto(
    val from: String,
    val to: String,
    /** Decimal as a string, like `ExpenseDto.fxRateToBase`. */
    val rate: String,
    val date: LocalDate,
    val stale: Boolean = false,
    val source: String = "ECB",
)
