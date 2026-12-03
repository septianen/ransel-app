package app.ransel.feature

import app.ransel.data.auth.SessionManager
import app.ransel.data.auth.StoredSession
import app.ransel.data.auth.TokenStore
import app.ransel.data.credit.CreditsStore
import app.ransel.data.fake.InMemoryExpenseRepository
import app.ransel.data.fake.InMemoryPreferencesRepository
import app.ransel.data.fake.InMemoryStore
import app.ransel.data.remote.RanselApi
import app.ransel.data.remote.createApiHttpClient
import app.ransel.feature.expenses.ExpensesViewModel
import app.ransel.feature.expenses.MoneyEvent
import app.ransel.feature.expenses.PersonShare
import app.ransel.shared.dto.ExpenseItemDto
import app.ransel.feature.expenses.ItemSplit
import app.ransel.feature.expenses.amountSavedWithReceiptLines
import app.ransel.feature.expenses.receipt.ReceiptFormState
import app.ransel.feature.expenses.receipt.includedPb1Phrase
import app.ransel.feature.expenses.receipt.ReceiptImage
import app.ransel.feature.expenses.receipt.ReceiptStep
import app.ransel.feature.expenses.receipt.ReceiptViewModel
import app.ransel.shared.api.ErrorCode
import app.ransel.shared.model.Role
import app.ransel.shared.domain.memberIdFor
import app.ransel.shared.dto.AuthSessionDto
import app.ransel.shared.dto.TripMemberDto
import app.ransel.shared.dto.CreditCostsDto
import app.ransel.shared.dto.CreditsDto
import app.ransel.shared.dto.MeDto
import app.ransel.shared.dto.ReceiptDraftDto
import app.ransel.shared.dto.ReceiptLineDto
import app.ransel.shared.dto.TransferDto
import app.ransel.shared.dto.TripDto
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import app.ransel.stopTestMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private const val TRIP = "t1"
private const val ME = "u1"
private val ME_MEMBER = memberIdFor(TRIP, ME)
private val json = headersOf(HttpHeaders.ContentType, "application/json")

private val trip = TripDto(
    id = TRIP, ownerId = ME, title = "Bali 4 hari", destination = "Bali",
    startDate = LocalDate(2026, 11, 20), endDate = LocalDate(2026, 11, 23), baseCurrency = "IDR",
    createdAt = Instant.parse("2026-10-01T00:00:00Z"), updatedAt = Instant.parse("2026-10-01T00:00:00Z"),
)

private suspend fun signedIn(): SessionManager {
    val store = object : TokenStore {
        var saved: StoredSession? = null
        override suspend fun read() = saved
        override suspend fun write(session: StoredSession) { saved = session }
        override suspend fun clear() { saved = null }
    }
    return SessionManager(store) { error("not used") }.also {
        it.start(AuthSessionDto("access", Instant.parse("2099-01-01T00:00:00Z"), "refresh", MeDto(ME, "ayu@contoh.id", "Ayu")))
    }
}

private suspend fun eventually(check: () -> Boolean) = withContext(Dispatchers.Default) {
    withTimeout(5_000) { while (!check()) delay(10) }
}

private val membersJson = """{"data":[
    {"tripId":"$TRIP","memberId":"$ME_MEMBER","userId":"$ME","displayName":"Ayu","role":"OWNER","joinedAt":"2026-10-01T00:00:00Z"},
    {"tripId":"$TRIP","memberId":"m-dinda","userId":"u2","displayName":"Dinda","role":"EDITOR","joinedAt":"2026-10-02T00:00:00Z"}]}"""

private const val CREDITS = """{"balance":10,"dailyFreeLeft":3,"dailyFreeLimit":3,"resetsAt":"2026-10-27T17:00:00Z","costs":{"search":3,"nextBatch":1,"placeDetail":0,"receipt":1}}"""

@OptIn(ExperimentalCoroutinesApi::class)
class GroupMoneyViewModelTest {
    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    /** Every ViewModel made here; their loads are cancelled before Main goes away, so nothing leaks into later tests. */
    private val made = mutableListOf<ExpensesViewModel>()

    @AfterTest fun tearDown() {
        made.forEach { it.viewModelScope.cancel() }
        stopTestMain()
    }

    private val log = MutableStateFlow<List<Pair<String, String>>>(emptyList())

    private fun api(claimStatus: HttpStatusCode = HttpStatusCode.Created) = RanselApi(
        createApiHttpClient(
            MockEngine { request ->
                val path = request.url.encodedPath
                log.update { it + (request.method.value + " " + path to request.body.toByteArray().decodeToString()) }
                when {
                    path.endsWith("/members") -> respond(membersJson, HttpStatusCode.OK, json)
                    path.endsWith("/balances") -> respond(
                        """{"data":{"baseCurrency":"IDR","members":[],"transfers":[{"fromMemberId":"$ME_MEMBER","toMemberId":"m-dinda","amountMinor":300000}]}}""",
                        HttpStatusCode.OK, json,
                    )
                    path.endsWith("/settlements") -> respond("""{"data":[]}""", HttpStatusCode.OK, json)
                    path.endsWith("/settlements/claim") ->
                        if (claimStatus == HttpStatusCode.Created) respond(
                            """{"data":{"id":"s1","tripId":"$TRIP","fromMemberId":"$ME_MEMBER","toMemberId":"m-dinda","amountMinor":300000,"settledAt":"2026-10-26T00:00:00Z","status":"CLAIMED_PAID","createdAt":"2026-10-26T00:00:00Z","updatedAt":"2026-10-26T00:00:00Z"}}""",
                            HttpStatusCode.Created, json,
                        ) else respond("""{"error":{"code":"VALIDATION_FAILED","message":"x"}}""", claimStatus, json)
                    path.endsWith("/pay-info") -> respond(
                        """{"data":{"toMemberId":"m-dinda","displayName":"Dinda","amountMinor":300000,"currency":"IDR","methods":[{"id":"p1","kind":"BANK","provider":"BCA","accountNumber":"1234567890","holderName":"Dinda","isPrimary":true,"createdAt":"2026-10-20T00:00:00Z","updatedAt":"2026-10-20T00:00:00Z"}]}}""",
                        HttpStatusCode.OK, json,
                    )
                    else -> respond("", HttpStatusCode.NoContent)
                }
            },
        ),
        origin = "http://api.test",
    )

    private suspend fun vm(api: RanselApi) =
        ExpensesViewModel(trip, InMemoryExpenseRepository(InMemoryStore()), api, signedIn(), InMemoryPreferencesRepository()).also { made += it }

    private val transfer = TransferDto(ME_MEMBER, "m-dinda", 300_000)

    private fun moneyLoaded() = log.value.any { it.first.endsWith("/settlements") }

    @Test
    fun aSharedTripLoadsItsSettlementsAndNoKitty() = runTest {
        vm(api())
        eventually { moneyLoaded() }
        assertTrue(log.value.none { "kitty" in it.first }, "the kitty is gone")
    }

    @Test
    fun payingOpensTheReceiversInfoAndClaimingClosesIt() = runTest {
        val vm = vm(api())
        eventually { moneyLoaded() }
        vm.openPayTo(transfer)
        eventually { vm.money.value.payTo?.loading == false }
        assertEquals(listOf("BCA"), vm.money.value.payTo?.info?.methods?.map { it.provider })

        vm.claim(transfer)
        assertEquals(MoneyEvent.Claimed, vm.events.first())
        eventually { vm.money.value.payTo == null && !vm.money.value.busy }
        val post = log.value.single { it.first == "POST /api/v1/trips/$TRIP/settlements/claim" }.second
        assertTrue("\"toMemberId\":\"m-dinda\"" in post && "\"amountMinor\":300000" in post, post)
    }

    @Test
    fun aRefusedClaimSaysWhyAndKeepsTheSheet() = runTest {
        val vm = vm(api(claimStatus = HttpStatusCode.UnprocessableEntity))
        eventually { moneyLoaded() }
        vm.openPayTo(transfer)
        vm.claim(transfer)
        assertEquals(MoneyEvent.Failed(ErrorCode.VALIDATION_FAILED), vm.events.first())
        assertNotNull(vm.money.value.payTo)
    }

    @Test
    fun theReminderSwitchIsRememberedOnTheDevice() = runTest {
        val prefs = InMemoryPreferencesRepository()
        val vm = ExpensesViewModel(trip, InMemoryExpenseRepository(InMemoryStore()), api(), signedIn(), prefs).also { made += it }
        vm.setIncludePayInfo(false)
        eventually { true }
        assertEquals("false", prefs.getString(ExpensesViewModel.PAY_INFO_IN_REMINDERS))
        val again = ExpensesViewModel(trip, InMemoryExpenseRepository(InMemoryStore()), api(), signedIn(), prefs).also { made += it }
        eventually { !again.money.value.includePayInfo }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptTest {
    @BeforeTest fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @AfterTest fun tearDown() = stopTestMain()

    private val wallet = CreditsDto(10, 3, 3, Instant.parse("2026-10-27T17:00:00Z"), CreditCostsDto(3, 1, 0, 1))

    private val draft = ReceiptDraftDto(
        placeName = "Warung Made", spentOn = LocalDate(2026, 11, 21), currency = "IDR",
        items = listOf(ReceiptLineDto("Nasi campur", 2, 130_000), ReceiptLineDto("Sate lilit", 2, 130_000)),
        taxMinor = 26_000, totalMinor = 286_000, credits = wallet,
    )

    private val receiptMembers = listOf("a", "b").map {
        TripMemberDto(tripId = "t1", memberId = it, displayName = it.uppercase(), role = Role.EDITOR, joinedAt = Instant.parse("2026-10-01T00:00:00Z"))
    }

    @Test
    fun aReceiptForMyselfIsAPersonalExpense() {
        // owner, 27 Oct 2026: the receipt form offers the same "Dibagi ke" as the manual form
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        form.split!!.toggle("b")
        assertTrue(form.canSave)
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals("a", input.paidByMemberId)
        assertTrue(input.splits.isEmpty(), "only the payer takes part: nobody owes anything")
    }

    @Test
    fun aReceiptCanUseSetAmountsAndSeveralPayers() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        val split = form.split!!
        split.useCustom(form.total, "IDR")
        split.shareTexts["a"] = "86000"
        assertFalse(form.canSave, "shares short of the total")
        split.shareTexts["b"] = "200000"
        assertTrue(form.canSave)
        split.togglePayer("b")
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(mapOf("a" to 86_000L, "b" to 200_000L), input.splits.associate { it.memberId to it.shareMinor })
        assertEquals(mapOf("a" to 143_000L, "b" to 143_000L), input.payers.associate { it.memberId to it.amountMinor })
    }

    @Test
    fun editingAPerItemExpenseKeepsWhoLeftOnTheirLines() {
        // "c" left the trip; the tax line has no members and comes last
        val saved = listOf(
            ExpenseItemDto("Nasi campur", 130_000, listOf("a", "c")),
            ExpenseItemDto("Sate lilit", 130_000, listOf("b")),
            ExpenseItemDto("Pajak", 26_000, isTax = true),
        )
        val split = ItemSplit.of(saved, memberIds = listOf("a", "b"))
        assertEquals(2, split.extrasIndex)
        assertEquals(setOf("c"), split.locked)
        assertEquals(listOf("a", "b", "c"), split.peopleOf(0))
        assertEquals(listOf("a", "b"), split.peopleOf(1), "who left is not offered on other lines")
        split.toggle(0, "c")
        assertEquals(setOf("a", "c"), split.sharersOf(0), "what they had stays their debt")
        split.toggle(1, "c")
        assertEquals(setOf("b"), split.sharersOf(1))
        split.toggle(1, "a")
        assertTrue(split.isValid(286_000))
        assertEquals(listOf(listOf("a", "c"), listOf("a", "b"), emptyList()), split.items().map { it.memberIds })
        assertEquals(286_000L, split.shares("a").values.sum())
        assertTrue(split.perPerson("a", 286_000, listOf("a", "b")).any { it.memberId == "c" })
        assertFalse(split.isValid(300_000), "the lines must still make the amount")
        // a later edit keeps who is on each line, including someone who left
        split.setName(1, "Sate ayam")
        split.setAmount(1, 140_000)
        assertEquals(setOf("a", "c"), split.sharersOf(0))
        assertEquals(setOf("a", "b"), split.sharersOf(1))
        assertTrue(split.isValid(296_000))
        assertTrue(split.addLine())
        assertEquals("", split.lines[2].name)
        assertEquals(setOf("a", "b"), split.sharersOf(2), "a new line starts with everyone still on the trip")
        assertFalse("c" in split.sharersOf(2))
        assertEquals(3, split.extrasIndex)
        assertTrue(split.isValid(296_000), "an empty new line is not part of the split yet")
        split.setName(2, "Es teh")
        split.setAmount(2, 10_000)
        assertTrue(split.isValid(306_000))
        assertEquals(306_000L, split.shares("a").values.sum())
        split.delete(1)
        assertEquals("Nasi campur", split.lines[0].name)
        assertEquals(setOf("a", "c"), split.sharersOf(0))
        assertEquals(setOf("a", "b"), split.sharersOf(1))
    }

    @Test
    fun equalSplitNeedsNothingButATotal() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        assertTrue(form.canSave)
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(mapOf("a" to 143_000L, "b" to 143_000L), input.splits.associate { it.memberId to it.shareMinor })
        // the lines are kept to be shown on the expense, without members: they do not decide the split
        assertEquals(listOf("Nasi campur", "Sate lilit", "Pajak"), input.items.map { it.name })
        assertTrue(input.items.all { it.memberIds.isEmpty() })
        assertTrue(input.items.last().isTax)
        assertTrue(input.items.dropLast(1).none { it.isTax })
        assertFalse(input.itemsSplit)
        assertEquals("Warung Made", input.note)
    }

    @Test
    fun perItemSendsTheLinesAndSpreadsTheTax() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        form.perItem = true
        form.toggle(1, "a") // Sate only for b
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(3, input.items.size)
        assertEquals("Pajak", input.items.last().name)
        assertTrue(input.itemsSplit)
        assertTrue(input.items.last().isTax)
        assertTrue(input.items.last().memberIds.isEmpty())
        // a: 65.000 + 6.500 tax, b: 65.000 + 130.000 + 19.500 tax
        assertEquals(mapOf("a" to 71_500L, "b" to 214_500L), input.splits.associate { it.memberId to it.shareMinor })
    }

    @Test
    fun aMisreadPrintedTotalDoesNotBlockSaveAndTheAmountFollowsTheLines() {
        val form = ReceiptFormState(draft.copy(totalMinor = 300_000), receiptMembers, "a", "Pajak")
        form.perItem = true
        assertEquals(286_000L, form.total)
        assertEquals(-14_000L, form.scannedGap)
        assertTrue(form.canSave, "the printed total is a warning, not a lock")
        val asRead = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(286_000L, asRead.amountMinor)
        assertEquals(286_000L, asRead.splits.sumOf { it.shareMinor })
        assertEquals(286_000L, asRead.items.sumOf { it.amountMinor })
        form.itemSplit.setAmount(0, 144_000) // 144.000 + 130.000 + 26.000 tax = the printed 300.000
        assertEquals(300_000L, form.total)
        assertEquals(0L, form.scannedGap)
        assertTrue(form.canSave)
        val fixed = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(300_000L, fixed.amountMinor)
        assertEquals(300_000L, fixed.splits.sumOf { it.shareMinor })
        form.perItem = false
        assertTrue(form.canSave)
        assertEquals(300_000L, form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null).amountMinor)
    }

    @Test
    fun lineEditsKeepWhoSharesThemAndANewLineIsEveryone() {
        val spent = Instant.parse("2026-11-21T12:00:00Z")
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        form.perItem = true
        form.toggle(0, "b") // nasi only for a
        form.toggle(1, "a") // sate only for b
        form.itemSplit.setName(1, "Sate ayam")
        form.itemSplit.setAmount(1, 100_000)
        assertEquals(setOf("b"), form.sharersOf(1))
        form.itemSplit.delete(0)
        assertEquals(listOf("Sate ayam", "Pajak"), form.lines.map { it.name })
        assertEquals(setOf("b"), form.sharersOf(0))
        assertTrue(form.itemSplit.addLine())
        assertEquals("", form.lines[1].name)
        assertEquals(setOf("a", "b"), form.sharersOf(1))
        assertEquals(setOf("b"), form.sharersOf(0))
        assertTrue(form.canSave, "an empty new line is dropped, not saved")
        assertFalse(form.toInput("e1", spent, null).items.any { it.name.isBlank() })
        form.itemSplit.setAmount(1, 20_000)
        assertFalse(form.canSave, "a price with no name cannot be saved")
        form.itemSplit.setName(1, "Es teh")
        form.itemSplit.setAmount(2, 16_000)
        assertEquals(136_000L, form.total)
        assertTrue(form.canSave)
        val input = form.toInput("e1", spent, null)
        assertEquals(136_000L, input.amountMinor)
        assertEquals(136_000L, input.splits.sumOf { it.shareMinor })
        assertEquals(listOf("b"), input.items[0].memberIds)
        assertEquals(setOf("a", "b"), input.items[1].memberIds.toSet())
        assertTrue(input.items.last().memberIds.isEmpty())
    }

    @Test
    fun editingLinesDoesNotAddIncludedTaxOnTop() {
        val included = ReceiptDraftDto(
            spentOn = LocalDate(2017, 12, 3), currency = "IDR",
            items = listOf(ReceiptLineDto("Cafe latte", 1, 35_000), ReceiptLineDto("Creamcheese walnut bread", 1, 40_000)),
            taxMinor = 6_818, totalMinor = 75_000, credits = wallet,
        )
        val form = ReceiptFormState(included, receiptMembers, "a", "Pajak")
        form.perItem = true
        form.itemSplit.setAmount(0, 30_000)
        assertEquals(-1, form.extrasIndex)
        assertEquals(6_818L, form.includedExtrasMinor)
        assertEquals(70_000L, form.total)
        assertEquals(-5_000L, form.scannedGap)
        assertTrue(form.canSave)
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(listOf("Cafe latte", "Creamcheese walnut bread"), input.items.map { it.name })
        assertEquals(70_000L, input.amountMinor)
        assertEquals(70_000L, input.splits.sumOf { it.shareMinor })
    }

    @Test
    fun aReceiptWithOnlyATotalCannotBeSavedUntilAnItemIsAdded() {
        val only = draft.copy(items = emptyList(), taxMinor = 0, serviceMinor = 0, totalMinor = 50_000)
        val spent = Instant.parse("2026-11-21T12:00:00Z")
        val form = ReceiptFormState(only, receiptMembers, "a", "Pajak")
        assertTrue(form.lines.isEmpty())
        assertEquals(0L, form.total, "the printed total is not the amount")
        assertEquals(-50_000L, form.scannedGap)
        assertFalse(form.canSave)
        assertTrue(form.itemSplit.addLine())
        val blank = form.lines.indexOfFirst { it.name.isBlank() }
        form.itemSplit.beginEdit(blank, ItemSplit.FOCUS_NAME)
        assertTrue(form.itemSplit.commitEdit(), "a fully empty new line is discarded")
        assertTrue(form.lines.none { it.name.isBlank() })
        assertFalse(form.canSave)
        assertTrue(form.itemSplit.addLine())
        form.itemSplit.setName(0, "Nasi goreng")
        assertFalse(form.canSave, "a name with no price is not an item")
        form.itemSplit.setAmount(0, 25_000)
        assertEquals(25_000L, form.total)
        assertTrue(form.canSave)
        assertEquals(25_000L, form.toInput("e1", spent, null).amountMinor)
        form.itemSplit.setName(0, "")
        form.itemSplit.beginEdit(0, ItemSplit.FOCUS_NAME)
        assertFalse(form.itemSplit.commitEdit())
        assertTrue(form.itemSplit.nameError)
        assertFalse(form.canSave)
    }

    @Test
    fun taxOnlyCannotBeSaved() {
        val spent = Instant.parse("2026-11-21T12:00:00Z")
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        assertTrue(form.canSave)
        form.itemSplit.delete(0)
        form.itemSplit.delete(0)
        assertEquals(listOf("Pajak"), form.lines.map { it.name })
        assertTrue(form.total > 0)
        assertFalse(form.canSave, "tax alone is not an item")
        form.perItem = true
        assertFalse(form.canSave)
        assertTrue(form.itemSplit.addLine())
        form.itemSplit.setName(0, "Es teh")
        form.itemSplit.setAmount(0, 8_000)
        assertTrue(form.canSave)
        val input = form.toInput("e1", spent, null)
        assertEquals(8_000L + 26_000L, input.amountMinor)
        assertEquals(input.amountMinor, input.splits.sumOf { it.shareMinor })
        assertEquals(input.amountMinor, input.items.sumOf { it.amountMinor })
        form.perItem = false
        assertTrue(form.canSave)
        form.itemSplit.setName(0, " ")
        assertFalse(form.canSave, "a blank name still blocks Save")
    }

    @Test
    fun aSavedEqualSplitDoesNotTreatTheLastLineAsTax() {
        val saved = listOf(ExpenseItemDto("Nasi goreng", 25_000), ExpenseItemDto("Es teh", 8_000))
        val split = ItemSplit.of(saved, memberIds = listOf("a", "b"))
        assertEquals(-1, split.extrasIndex)
        assertEquals(setOf("a", "b"), split.sharersOf(0))
        assertEquals(setOf("a", "b"), split.sharersOf(1))
        val withTax = ItemSplit.of(saved + ExpenseItemDto("Service charge", 3_300, isTax = true), listOf("a", "b"))
        assertEquals(2, withTax.extrasIndex)
        assertEquals(setOf("a", "b"), withTax.sharersOf(0))
        assertTrue(withTax.sharersOf(2).isEmpty())
        assertTrue(withTax.items().last().isTax)
        assertEquals("Service charge", withTax.items().last().name)
    }

    @Test
    fun aBlankTaxLabelFilledWhenTheStringLoadsDoesNotBlockSave() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "")
        assertEquals("", form.lines.last().name)
        assertTrue(form.itemSplit.items().last().isTax)
        assertFalse(form.canSave, "a blank tax name blocks Save")
        form.applyExtrasLabelIfBlank("Pajak dan layanan")
        assertEquals("Pajak dan layanan", form.lines.last().name)
        assertTrue(form.canSave)
        form.itemSplit.setName(form.extrasIndex, "PB1")
        form.applyExtrasLabelIfBlank("Tax and service")
        assertEquals("PB1", form.lines[form.extrasIndex].name, "a name the user already typed stays")
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertTrue(input.items.last().isTax)
        assertEquals("PB1", input.items.last().name)
    }

    @Test
    fun movingFocusBetweenTheNameAndTheAmountDoesNotCommitTheLine() {
        assertFalse(ItemSplit.shouldCommitLineEdit(armed = true, nameFocused = true, amountFocused = false))
        assertFalse(ItemSplit.shouldCommitLineEdit(armed = true, nameFocused = false, amountFocused = true))
        assertFalse(
            ItemSplit.shouldCommitLineEdit(armed = false, nameFocused = false, amountFocused = false),
            "the row has not been focused yet",
        )
        assertTrue(
            ItemSplit.shouldCommitLineEdit(armed = true, nameFocused = false, amountFocused = false),
            "focus left both fields",
        )
    }

    @Test
    fun anEditedEqualSplitSavesTheLineSumNotTheOldAmount() {
        // QA: Split equally, lines edited to 122_600, the amount field still said 117_600.
        assertEquals(122_600L, amountSavedWithReceiptLines(lineSum = 122_600, typedAmount = 117_600, perItem = false))
        assertEquals(122_600L, amountSavedWithReceiptLines(lineSum = 122_600, typedAmount = 117_600, perItem = true))
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        form.itemSplit.setAmount(0, 152_000) // 152_000 + 130_000 + 26_000 tax
        assertEquals(308_000L, form.total)
        form.perItem = false
        val equal = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(308_000L, equal.amountMinor)
        assertEquals(308_000L, equal.items.sumOf { it.amountMinor })
        assertEquals(308_000L, equal.splits.sumOf { it.shareMinor })
    }

    @Test
    fun aRenamedTaxLineStillBlocksATaxOnlySave() {
        val saved = listOf(
            ExpenseItemDto("Nasi goreng", 35_000, listOf("a", "b")),
            ExpenseItemDto("Pajak PB1", 9_600, isTax = true),
        )
        val split = ItemSplit.of(saved, listOf("a", "b"))
        assertEquals(1, split.extrasIndex)
        split.setName(1, "Service charge")
        split.delete(0)
        assertEquals(listOf("Service charge"), split.lines.map { it.name })
        assertFalse(split.linesReady(), "tax alone cannot be saved, whatever it is called")
        assertTrue(split.items().single().isTax)
        assertEquals("Service charge", split.items().single().name)
    }

    @Test
    fun aZeroPriceUntickedLastLineIsNotTaxOnReopen() {
        val saved = listOf(
            ExpenseItemDto("Nasi goreng", 25_000, listOf("a")),
            ExpenseItemDto("Kerupuk", 0),
        )
        val split = ItemSplit.of(saved, memberIds = listOf("a", "b"))
        assertEquals(-1, split.extrasIndex, "a last line at 0 with nobody on it is not tax")
        assertEquals(setOf("a", "b"), split.sharersOf(1))
        assertTrue(split.linesReady())
        assertFalse(split.items().any { it.isTax })
    }

    @Test
    fun includedPb1NoteUsesTheRateNotTheAmount() {
        assertEquals("10%", includedPb1Phrase(null))
        assertEquals("10%", includedPb1Phrase(""))
        assertEquals("10%", includedPb1Phrase("Rp6.818"))
        assertEquals("10%", includedPb1Phrase("6818"))
        assertEquals("10%", includedPb1Phrase("Incl. Pb1 10%"))
        assertEquals("11%", includedPb1Phrase("11%"))
        val included = ReceiptDraftDto(
            spentOn = LocalDate(2017, 12, 3), currency = "IDR",
            items = listOf(ReceiptLineDto("Cafe latte", 1, 35_000), ReceiptLineDto("Bread", 1, 40_000)),
            taxMinor = 6_818, totalMinor = 75_000, credits = wallet,
        )
        assertEquals("10%", ReceiptFormState(included, receiptMembers, "a", "Pajak").includedTaxPhrase)
        assertEquals(
            "11%",
            ReceiptFormState(included.copy(includedTaxRate = "11%"), receiptMembers, "a", "Pajak").includedTaxPhrase,
        )
        assertEquals(
            "10%",
            ReceiptFormState(included.copy(includedTaxRate = "Rp6.818"), receiptMembers, "a", "Pajak").includedTaxPhrase,
        )
    }

    @Test
    fun taxAlreadyInThePricesIsANoteNotALine() {
        // Tous Les Jours: latte 35.000 for a, bread 40.000 for b, TOTAL 75.000 "Incl. Pb1 10% 6.818"
        val included = ReceiptDraftDto(
            spentOn = LocalDate(2017, 12, 3), currency = "IDR",
            items = listOf(ReceiptLineDto("Cafe latte", 1, 35_000), ReceiptLineDto("Creamcheese walnut bread", 1, 40_000)),
            taxMinor = 6_818, totalMinor = 75_000, credits = wallet,
        )
        val form = ReceiptFormState(included, receiptMembers, "a", "Pajak")
        assertEquals(6_818L, form.includedExtrasMinor)
        assertEquals(-1, form.extrasIndex)
        form.perItem = true
        form.toggle(0, "b") // latte only for a
        form.toggle(1, "a") // bread only for b
        assertEquals(0L, form.scannedGap)
        assertTrue(form.canSave)
        val input = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(mapOf("a" to 35_000L, "b" to 40_000L), input.splits.associate { it.memberId to it.shareMinor })
        assertEquals(listOf(0L, 0L), form.perPerson().map { it.extrasMinor })
    }

    @Test
    fun kopiKenanganPromoSetsAmountAndEqualShares() {
        val kenangan = ReceiptDraftDto(
            placeName = "Kopi Kenangan", currency = "IDR",
            items = listOf(ReceiptLineDto("Kopi", 1, 19_000), ReceiptLineDto("Kopi", 1, 19_000)),
            discountMinor = 19_000, discountName = "Promo", totalMinor = 19_000, credits = wallet,
        )
        val form = ReceiptFormState(kenangan, receiptMembers, "a", "Pajak")
        assertEquals(19_000L, form.total)
        assertEquals(listOf("Kopi", "Kopi", "Promo"), form.lines.map { it.name })
        assertTrue(form.itemSplit.items().last().isDiscount)
        assertEquals(-19_000L, form.itemSplit.items().last().amountMinor)
        assertTrue(form.canSave)
        val equal = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(19_000L, equal.amountMinor)
        assertEquals(mapOf("a" to 9_500L, "b" to 9_500L), equal.splits.associate { it.memberId to it.shareMinor })
        assertEquals(19_000L, equal.items.sumOf { it.amountMinor })
        form.split!!.useCustom(form.total, "IDR")
        form.split.shareTexts["a"] = "9500"
        form.split.shareTexts["b"] = "9500"
        assertTrue(form.canSave)
        val custom = form.toInput("e1", Instant.parse("2026-11-21T12:00:00Z"), null)
        assertEquals(mapOf("a" to 9_500L, "b" to 9_500L), custom.splits.associate { it.memberId to it.shareMinor })
        form.itemSplit.setAmount(2, 38_000)
        assertEquals(0L, form.total)
        assertFalse(form.canSave)
        assertTrue(form.totalIsZero)
        assertFalse(form.totalIsNegative)
        form.itemSplit.setAmount(2, 50_000)
        assertEquals(-50_000L, form.itemSplit.lines[2].amountMinor)
        assertEquals(0L, form.total, "Amount / Total never go below 0")
        assertEquals(-12_000L, app.ransel.shared.domain.itemsRawTotal(form.lines))
        assertFalse(form.canSave)
        assertTrue(form.totalIsNegative)
        assertFalse(form.totalIsZero, "negative total is not the Rp0 copy")
    }

    @Test
    fun kopiKenanganPromoStaysWhenPrintedTotalEqualsTheItems() {
        val pesanan = ReceiptDraftDto(
            placeName = "Kopi Kenangan", currency = "IDR",
            items = listOf(ReceiptLineDto("Kopi", 1, 19_000), ReceiptLineDto("Kopi", 1, 19_000)),
            discountMinor = 19_000, discountName = "Promo", totalMinor = 38_000, credits = wallet,
        )
        val form = ReceiptFormState(pesanan, receiptMembers, "a", "Pajak")
        assertEquals(0L, form.includedExtrasMinor)
        assertEquals(listOf("Kopi", "Kopi", "Promo"), form.lines.map { it.name })
        assertEquals(-19_000L, form.itemSplit.items().last().amountMinor)
        assertEquals(19_000L, form.total)
        assertTrue(form.canSave)
    }

    @Test
    fun anOversizedPromoOnASavedExpenseBlocksSaveWithItsOwnMessage() {
        val saved = listOf(
            ExpenseItemDto("Kopi", 19_000, listOf("a", "b")),
            ExpenseItemDto("Kopi", 19_000, listOf("a", "b")),
            ExpenseItemDto("Promo", -50_000, isDiscount = true),
        )
        val split = ItemSplit.of(saved, memberIds = listOf("a", "b"))
        assertEquals(-12_000L, app.ransel.shared.domain.itemsRawTotal(split.lines))
        assertEquals(0L, app.ransel.shared.domain.itemsTotal(split.lines))
        assertTrue(split.linesReady())
        val form = ReceiptFormState(
            ReceiptDraftDto(
                currency = "IDR",
                items = listOf(ReceiptLineDto("Kopi", 1, 19_000), ReceiptLineDto("Kopi", 1, 19_000)),
                discountMinor = 50_000, discountName = "Promo", totalMinor = 19_000, credits = wallet,
            ),
            receiptMembers, "a", "Pajak",
        )
        assertEquals(-50_000L, form.itemSplit.lines.last().amountMinor)
        assertEquals(0L, form.total)
        assertFalse(form.canSave)
        assertTrue(form.totalIsNegative)
        assertFalse(form.totalIsZero)
        assertTrue(app.ransel.shared.domain.itemsRawTotal(split.lines) < 0L)
    }

    @Test
    fun addDiscountOrFeeChoosesMinusOrPlus() {
        // Two green buttons, not a Diskon/Biaya toggle: each call creates that kind of line.
        val split = ItemSplit.of(
            listOf(ExpenseItemDto("Kopi", 19_000, listOf("a", "b"))),
            memberIds = listOf("a", "b"),
        )
        assertTrue(split.addOrFocusDiscount("Promo"))
        val discountAt = split.discountIndexes.single()
        assertTrue(split.isDiscount(discountAt))
        assertFalse(split.isTax(discountAt))
        split.setAmount(discountAt, 5_000)
        assertEquals(-5_000L, split.lines[discountAt].amountMinor)
        assertTrue(split.addOrFocusFee("PB1"))
        val feeAt = split.taxIndexes.single()
        assertTrue(split.isTax(feeAt))
        assertFalse(split.isDiscount(feeAt))
        split.setAmount(feeAt, 2_000)
        assertEquals(2_000L, split.lines[feeAt].amountMinor)
        assertEquals(1, split.discountIndexes.size)
        assertEquals(1, split.taxIndexes.size)
        assertEquals(16_000L, app.ransel.shared.domain.itemsTotal(split.lines))
    }

    @Test
    fun aNegativeAmountUsesTheMinusSignFromTheMock() {
        assertEquals("\u2212Rp19.000", app.ransel.ui.format.formatMoney(-19_000, "IDR"))
        assertEquals("\u2212Rp1,5 jt", app.ransel.ui.format.formatMoneyCompact(-1_500_000, "IDR", "rb", "jt", "M"))
    }

    @Test
    fun eachPersonsShareShowsTheirPartOfTheTax() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        assertEquals(0L, form.includedExtrasMinor, "286.000 = items + tax: the tax comes on top")
        form.perItem = true
        form.toggle(1, "a") // Sate only for b
        assertEquals(
            listOf(PersonShare("a", 71_500, 6_500), PersonShare("b", 214_500, 19_500)),
            form.perPerson(),
        )
    }

    @Test
    fun theReceiptDateCanBeFixed() {
        val form = ReceiptFormState(draft.copy(spentOn = LocalDate(2017, 12, 3)), receiptMembers, "a", "Pajak")
        assertEquals(LocalDate(2017, 12, 3), form.date, "the date read is kept, also outside the trip")
        form.date = LocalDate(2026, 11, 21)
        assertEquals(LocalDate(2026, 11, 21), form.date)
    }

    @Test
    fun aLineNobodySharesBlocksSaving() {
        val form = ReceiptFormState(draft, receiptMembers, "a", "Pajak")
        form.perItem = true
        form.toggle(0, "a")
        form.toggle(0, "b")
        assertFalse(form.canSave)
    }

    private fun readerApi(status: HttpStatusCode, body: String) = RanselApi(
        createApiHttpClient(
            MockEngine { request ->
                when {
                    request.url.encodedPath.endsWith("/credits") -> respond("""{"data":$CREDITS}""", HttpStatusCode.OK, json)
                    request.method == HttpMethod.Post -> respond(body, status, json)
                    else -> respond("", HttpStatusCode.NoContent)
                }
            },
        ),
        origin = "http://api.test",
    )

    @Test
    fun aReadReceiptBecomesADraftAndUpdatesTheWallet() = runTest {
        val body = """{"data":{"placeName":"Warung Made","currency":"IDR","items":[],"totalMinor":50000,"credits":$CREDITS}}"""
        val store = CreditsStore()
        val vm = ReceiptViewModel(trip, readerApi(HttpStatusCode.OK, body), store)
        vm.read(ReceiptImage(ByteArray(10), "image/jpeg"))
        eventually { vm.step.value is ReceiptStep.Draft }
        assertEquals(50_000L, (vm.step.value as ReceiptStep.Draft).draft.totalMinor)
        assertEquals(1, store.state.value?.costs?.receipt)
    }

    @Test
    fun anUnreadableReceiptSaysSoAndATooLargeOneIsNotSent() = runTest {
        val vm = ReceiptViewModel(
            trip,
            readerApi(HttpStatusCode.UnprocessableEntity, """{"error":{"code":"RECEIPT_UNREADABLE","message":"x"}}"""),
            CreditsStore(),
        )
        vm.read(ReceiptImage(ByteArray(10), "image/jpeg"))
        eventually { vm.step.value is ReceiptStep.Failed }
        assertEquals(ReceiptStep.Failed(ErrorCode.RECEIPT_UNREADABLE), vm.step.value)

        vm.retry()
        vm.read(ReceiptImage(ByteArray(5 * 1024 * 1024 + 1), "image/jpeg"))
        assertEquals(ReceiptStep.Failed(ErrorCode.FILE_TOO_LARGE), vm.step.value)
    }
}
