package app.ransel.feature.expenses

import app.ransel.content.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ransel.feature.currency.CurrencySheet
import app.ransel.feature.currency.currencySymbol
import app.ransel.shared.domain.convertPayers
import app.ransel.shared.domain.currencyDecimals
import app.ransel.shared.domain.splitEqually
import app.ransel.shared.dto.ExpensePayerDto
import app.ransel.shared.dto.ExpenseSplitDto
import app.ransel.shared.dto.TripMemberDto
import app.ransel.shared.dto.ExpenseDto
import app.ransel.shared.dto.ExpenseInput
import app.ransel.shared.domain.itemsRawTotal
import app.ransel.shared.domain.itemsTotal
import app.ransel.shared.dto.ExpenseItemDto
import app.ransel.shared.dto.TripDto
import app.ransel.data.remote.ApiResult
import app.ransel.data.remote.RanselApi
import app.ransel.feature.trip.zone
import app.ransel.shared.domain.convertMinor
import app.ransel.shared.domain.isOverseas
import app.ransel.shared.model.Category
import app.ransel.shared.model.FxSource
import app.ransel.ui.category.expenseCategoryChoices
import app.ransel.ui.format.formatMoney
import org.koin.compose.koinInject
import app.ransel.shared.model.PaymentMethod
import app.ransel.ui.category.expenseLabel
import app.ransel.ui.category.expenseSymbol
import app.ransel.ui.category.label
import app.ransel.ui.category.symbol
import app.ransel.ui.components.AdaptiveFormScreen
import app.ransel.ui.components.IrisTextField
import app.ransel.ui.components.UndoSnackbar
import app.ransel.ui.format.amountToInput
import app.ransel.ui.format.parseAmountMinor
import app.ransel.ui.format.FX_RATE_INPUT_DECIMALS
import app.ransel.ui.format.fxRateFromInput
import app.ransel.ui.format.fxRateToInput
import app.ransel.ui.format.sanitizeAmountInput
import app.ransel.ui.format.rememberDateFormatter
import app.ransel.ui.symbols.Symbol
import app.ransel.ui.symbols.Symbols
import app.ransel.ui.theme.IrisShape
import app.ransel.feature.tripform.ThousandsVisualTransformation
import app.ransel.util.newId
import app.ransel.util.now
import app.ransel.util.today
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import ransel.composeapp.generated.resources.Res
import ransel.composeapp.generated.resources.expense_rate_daily
import ransel.composeapp.generated.resources.expense_rate_own
import ransel.composeapp.generated.resources.expense_estimate_banner
import ransel.composeapp.generated.resources.expense_estimate_save
import ransel.composeapp.generated.resources.expense_amount_per_item
import ransel.composeapp.generated.resources.expense_receipt_items
import ransel.composeapp.generated.resources.expense_save_changes
import ransel.composeapp.generated.resources.receipt_edit_hint
import ransel.composeapp.generated.resources.shared_you
import ransel.composeapp.generated.resources.receipt_per_item
import ransel.composeapp.generated.resources.action_cancel
import ransel.composeapp.generated.resources.action_undo
import ransel.composeapp.generated.resources.action_ok
import ransel.composeapp.generated.resources.action_save
import ransel.composeapp.generated.resources.currency_sheet_title
import ransel.composeapp.generated.resources.expense_amount
import ransel.composeapp.generated.resources.receipt_total_negative
import ransel.composeapp.generated.resources.receipt_total_zero
import ransel.composeapp.generated.resources.expense_change_currency
import ransel.composeapp.generated.resources.expense_date
import ransel.composeapp.generated.resources.expense_delete
import ransel.composeapp.generated.resources.expense_error_amount
import ransel.composeapp.generated.resources.expense_error_rate
import ransel.composeapp.generated.resources.expense_note
import ransel.composeapp.generated.resources.expense_paid_with
import ransel.composeapp.generated.resources.expense_rate
import ransel.composeapp.generated.resources.expense_rate_hint
import ransel.composeapp.generated.resources.expense_sheet_edit_title
import ransel.composeapp.generated.resources.expense_sheet_subtitle_day
import ransel.composeapp.generated.resources.activity_category
import ransel.composeapp.generated.resources.expenses_record
import ransel.composeapp.generated.resources.itinerary_close
import ransel.composeapp.generated.resources.itinerary_day_chip
import app.ransel.ui.components.calendar.RanselDatePickerDialog
import ransel.composeapp.generated.resources.expense_delete_with_photo_body
import ransel.composeapp.generated.resources.expense_delete_with_photo_title
import ransel.composeapp.generated.resources.receipt_photo_unreadable
import ransel.composeapp.generated.resources.receipt_photo_default_title
import app.ransel.ui.components.ConfirmDialog
import app.ransel.platform.deviceFiles
import app.ransel.feature.expenses.receipt.ReceiptPhotoUi
import app.ransel.feature.expenses.receipt.ReceiptPhotoSection
import app.ransel.feature.expenses.receipt.ReceiptImage
import app.ransel.feature.expenses.receipt.ReceiptAttachment
import app.ransel.feature.documents.viewer.DocumentPhotoSource
import app.ransel.data.repository.PendingReceipt

/** Record (existing == null) or edit an expense (design "Catat pengeluaran"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseSheet(
    trip: TripDto,
    existing: ExpenseDto?,
    onSave: (ExpenseInput, ReceiptAttachment?) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    /** Trip members (empty = solo: no paid-by / split section). */
    members: List<TripMemberDto> = emptyList(),
    myMemberId: String? = null,
    api: RanselApi = koinInject(),
    /** Phones only: the "Foto struk" section shows (the web has no queue for the photo yet). */
    receiptsSupported: Boolean = false,
    /** The photo of this expense that is still on the phone (waiting, failed, storage full), if any. */
    queuedReceipt: PendingReceipt? = null,
    onRetryReceipt: () -> Unit = {},
    onDiscardReceipt: () -> Unit = {},
    onManageDocuments: (() -> Unit)? = null,
) {
    val tz = remember(trip.timeZone) { trip.zone() }
    val dates = rememberDateFormatter()
    val defaultDate = remember {
        // today inside the trip, else its first day; a trip without dates just takes today
        today().takeIf { it.inTrip(trip) } ?: trip.startDate ?: today()
    }
    val existingLocal = remember(existing) { existing?.spentAt?.toLocalDateTime(tz) }

    // abroad a new expense starts in the local currency (PRD "Overseas trips")
    var currency by remember {
        mutableStateOf(existing?.currency ?: trip.localCurrency?.takeIf { isOverseas(trip.countryCode) } ?: trip.baseCurrency)
    }
    var amountText by remember { mutableStateOf(existing?.let { amountToInput(it.amountMinor, it.currency) }.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: Category.FOOD) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var date by remember { mutableStateOf(existingLocal?.date ?: defaultDate) }
    // a new expense starts on e-wallet, the usual way to pay (owner, 1 Nov 2026)
    var method by remember { mutableStateOf(existing?.paymentMethod ?: PaymentMethod.E_WALLET) }
    var rateText by remember { mutableStateOf(existing?.fxRateToBase?.let(::fxRateToInput).orEmpty()) }
    var fxSource by remember { mutableStateOf(existing?.fxSource) }
    var fxDate by remember { mutableStateOf(existing?.fxDate) }
    var dailyRate by remember { mutableStateOf<app.ransel.shared.dto.FxRateDto?>(null) }
    // a typed rate stays; otherwise the day's reference rate fills it (signed in and online only)
    var showRateField by remember { mutableStateOf(existing?.fxSource == FxSource.MANUAL) }
    var showErrors by remember { mutableStateOf(false) }
    var pickCurrency by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var methodMenu by remember { mutableStateOf(false) }

    val shared = members.size > 1
    val split = remember(members) { if (shared) SplitState(members, myMemberId, existing, currency) else null }
    // Receipt lines can be edited when the member list is here, or when the expense was never shared (a solo trip).
    // Members not loaded (offline) keep the old read-only lines, so a save cannot drop who shared them.
    val linesEditable = existing != null && existing.items.isNotEmpty() && (
        members.size > 1 || (existing.splits.isEmpty() && !existing.itemsSplit)
        )
    val itemSplit = remember(members, linesEditable) {
        val items = existing?.items
        if (!linesEditable || items.isNullOrEmpty()) null
        else ItemSplit.of(items, members.map { it.memberId })
    }
    // Receipt lines decide the amount in every split mode. The field cannot be typed apart from them.
    var perItem by remember(itemSplit) { mutableStateOf(existing?.itemsSplit == true && itemSplit != null && members.size > 1) }
    if (itemSplit != null && perItem && !itemSplit.hasItemLine()) perItem = false

    val foreign = !currency.equals(trip.baseCurrency, ignoreCase = true)
    androidx.compose.runtime.LaunchedEffect(currency, date, foreign) {
        if (!foreign || fxSource == FxSource.MANUAL) return@LaunchedEffect
        when (val r = api.fxRate(currency, trip.baseCurrency, date)) {
            is ApiResult.Success -> {
                dailyRate = r.value
                rateText = fxRateToInput(r.value.rate)
                fxSource = FxSource.DAILY
                fxDate = r.value.date
            }
            // offline or signed out: the rate is typed by hand
            is ApiResult.Failure -> if (rateText.isBlank()) showRateField = true
        }
    }
    // The amount is the lines in every split mode, including a line the user just fixed. No second scan, no credit.
    val lineSum = itemSplit?.let { itemsTotal(it.lines) }
    val lineRawSum = itemSplit?.let { itemsRawTotal(it.lines) }
    val typedAmount = parseAmountMinor(amountText, currency)
    val amountMinor = if (itemSplit != null && lineSum != null) {
        amountSavedWithReceiptLines(lineSum, typedAmount, perItem)
    } else {
        typedAmount
    }
    // "," starts the decimals, as in the amount field; the field shows the thousands, so "16.250" is never typed
    val storedRate = fxRateFromInput(rateText)
    val rate = storedRate?.toDouble()
    val amountError = showErrors && (amountMinor == null || amountMinor <= 0)
    val rateError = showErrors && foreign && rate == null

    fun canSave(amountMinor: Long?): Boolean = when {
        itemSplit != null && !itemSplit.linesReady() -> false
        amountMinor == null || amountMinor <= 0 -> false
        perItem -> split!!.payersValid(amountMinor, currency) && itemSplit!!.isValid(amountMinor)
        else -> split == null || split.isValid(amountMinor, currency)
    }

    var pickedPhoto by remember { mutableStateOf<ReceiptImage?>(null) }
    var photoUnreadable by remember { mutableStateOf(false) }
    val receiptTitle = stringResource(Res.string.receipt_photo_default_title, dates.dayMonth(date))
    var confirmDelete by remember { mutableStateOf(false) }
    val photoSource = remember(trip.id) { DocumentPhotoSource(trip.id, api, deviceFiles()) }

    fun save() {
        if (itemSplit != null && !itemSplit.commitEdit()) return
        val amount = if (itemSplit != null) {
            amountSavedWithReceiptLines(itemsTotal(itemSplit.lines), amountMinor, perItem)
        } else {
            amountMinor
        }
        if (amount == null || amount <= 0 || (foreign && rate == null)) {
            showErrors = true
            return
        }
        if (!canSave(amount)) return
        // receipt lines stay while the amount does; with "Per item" the server derives the splits from them, otherwise
        // they are only shown (no members)
        val itemsSplit = when {
            perItem -> true
            itemSplit != null -> false
            else -> existing?.itemsSplit ?: true
        }
        val keptItems = when {
            perItem -> itemSplit!!.items()
            itemSplit != null -> itemSplit.items().map { it.copy(memberIds = emptyList()) }
            else -> existing?.items?.takeIf { it.isNotEmpty() && existing.amountMinor == amount }.orEmpty()
                .map { if (itemsSplit) it else it.copy(memberIds = emptyList()) }
        }
        // Members not loaded (offline) while editing a shared expense: keep who paid and re-split the old people.
        val keptSplits = when {
            split != null || existing == null || existing.splits.isEmpty() -> null
            existing.amountMinor == amount -> existing.splits
            else -> splitEqually(amount, existing.splits.map { it.memberId }, existing.paidByMemberId)
                .map { (id, share) -> ExpenseSplitDto(id, share) }
        }
        // Same for who paid: keep the old payers, scaled when the amount changed.
        val keptPayers = when {
            split != null || existing == null || existing.payers.isEmpty() -> null
            existing.amountMinor == amount -> existing.payers
            else -> convertPayers(existing.payers.map { it.memberId to it.amountMinor }, existing.amountMinor, amount)
                .map { (id, paid) -> ExpensePayerDto(id, paid) }
        }
        val time = existingLocal?.time ?: now().toLocalDateTime(tz).time
        onSave(
            ExpenseInput(
                id = existing?.id ?: newId(),
                amountMinor = amount,
                currency = currency,
                fxRateToBase = if (foreign) storedRate else null,
                fxSource = if (foreign) fxSource ?: FxSource.MANUAL else null,
                fxDate = if (foreign && fxSource == FxSource.DAILY) fxDate else null,
                category = category,
                paymentMethod = method,
                note = note.trim().ifEmpty { null },
                spentAt = LocalDate(date.year, date.month, date.day).let {
                    kotlinx.datetime.LocalDateTime(it, LocalTime(time.hour, time.minute)).toInstant(tz)
                },
                paidByMemberId = keptPayers?.firstOrNull()?.memberId ?: split?.paidBy ?: existing?.paidByMemberId,
                payers = split?.toPayers(amount, currency) ?: keptPayers.orEmpty(),
                splits = when {
                    perItem -> itemSplit!!.shares(split!!.paidBy).filterValues { it > 0 }.map { (id, share) -> ExpenseSplitDto(id, share) }
                    else -> split?.toSplits(amount, currency) ?: keptSplits.orEmpty()
                },
                // saving an estimate records the real payment
                isEstimate = false,
                items = keptItems,
                itemsSplit = itemsSplit,
            ),
            pickedPhoto?.let { ReceiptAttachment(it, receiptTitle) },
        )
    }

    // what the form started with, to ask "Buang perubahan?" only when something changed
    val initial = remember { listOf(currency, amountText, category, note, date, method, rateText, perItem, itemSplit?.snapshot()) to split?.snapshot() }
    val dirty = initial != (listOf(currency, amountText, category, note, date, method, rateText, perItem, itemSplit?.snapshot()) to split?.snapshot()) || pickedPhoto != null
    val dayNumber = trip.startDate?.daysUntil(date)?.plus(1) ?: 0
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undo = stringResource(Res.string.action_undo)
    val saveLabel = when {
        existing?.isEstimate == true -> Res.string.expense_estimate_save
        existing?.items?.isNotEmpty() == true -> Res.string.expense_save_changes
        else -> Res.string.action_save
    }

    AdaptiveFormScreen(
        title = stringResource(if (existing == null) Res.string.expenses_record else Res.string.expense_sheet_edit_title),
        subtitle = if (date.inTrip(trip)) {
            stringResource(Res.string.expense_sheet_subtitle_day, trip.title, dayNumber)
        } else {
            trip.title
        },
        onDismiss = onDismiss,
        confirmDiscard = dirty,
        overlay = {
            SnackbarHost(snackbar) { data ->
                UndoSnackbar(data.visuals.message, actionLabel = data.visuals.actionLabel, onAction = { data.performAction() })
            }
        },
        footer = {
            Button(
                onClick = ::save,
                enabled = when {
                    itemSplit?.linesReady() == false -> false
                    amountMinor == null || amountMinor <= 0 -> false
                    perItem -> canSave(amountMinor)
                    else -> split == null || split.isValid(amountMinor, currency)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(saveLabel), style = MaterialTheme.typography.titleMedium)
            }
            if (onDelete != null) {
                TextButton(
                    onClick = { if (existing?.receiptDocumentId != null || queuedReceipt != null) confirmDelete = true else onDelete() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Symbol(Symbols.delete, tint = MaterialTheme.colorScheme.error)
                    Text(
                        stringResource(Res.string.expense_delete),
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    ) {
        IrisTextField(
            label = stringResource(Res.string.expense_amount),
            value = if (itemSplit != null && amountMinor != null) amountToInput(amountMinor, currency) else amountText,
            onValueChange = { if (itemSplit == null) amountText = sanitizeAmountInput(it, currencyDecimals(currency)) },
            visualTransformation = ThousandsVisualTransformation,
            prefix = currencySymbol(currency),
            placeholder = "0",
            error = when {
                itemSplit != null && lineRawSum != null && lineRawSum < 0L && itemSplit.linesReady() ->
                    stringResource(Res.string.receipt_total_negative)
                itemSplit != null && lineSum != null && lineSum == 0L && itemSplit.linesReady() ->
                    stringResource(Res.string.receipt_total_zero)
                amountError -> stringResource(Res.string.expense_error_amount)
                else -> null
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (currencyDecimals(currency) == 0) KeyboardType.Number else KeyboardType.Decimal,
            ),
            readOnly = itemSplit != null,
            trailing = {
                Row(
                    Modifier
                        .clip(IrisShape.sm)
                        .clickable(enabled = !perItem, role = Role.Button) { pickCurrency = true }
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(currency, style = MaterialTheme.typography.labelLarge)
                    Symbol(
                        Symbols.expandMore,
                        size = 20.dp,
                        contentDescription = stringResource(Res.string.expense_change_currency),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
        if (itemSplit != null) {
            Text(stringResource(Res.string.expense_amount_per_item), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (foreign && rate != null && amountMinor != null) {
            val inBase = convertMinor(amountMinor, currency, trip.baseCurrency, storedRate)
            Text("≈ " + formatMoney(inBase, trip.baseCurrency), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        if (foreign && !showRateField && fxSource == FxSource.DAILY && rate != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        Res.string.expense_rate_daily, currency, formatMoney(kotlin.math.round(rate).toLong(), trip.baseCurrency),
                        fxDate?.let { dates.dayMonthYear(it) }.orEmpty(),
                    ),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { showRateField = true }) { Text(stringResource(Res.string.expense_rate_own)) }
            }
        }
        if (foreign && showRateField) {
            IrisTextField(
                label = stringResource(Res.string.expense_rate, trip.baseCurrency),
                value = rateText,
                onValueChange = {
                    rateText = sanitizeAmountInput(it, FX_RATE_INPUT_DECIMALS)
                    fxSource = FxSource.MANUAL
                    fxDate = null
                },
                visualTransformation = ThousandsVisualTransformation,
                prefix = currencySymbol(trip.baseCurrency),
                placeholder = stringResource(Res.string.expense_rate_hint, currency, trip.baseCurrency),
                error = if (rateError) stringResource(Res.string.expense_error_rate) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.activity_category), style = MaterialTheme.typography.labelLarge)
            expenseCategoryChoices(category).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { option ->
                        val selected = option == category
                        Row(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .border(
                                    BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    CircleShape,
                                )
                                .clickable(role = Role.RadioButton) { category = option }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        ) {
                            Symbol(
                                option.expenseSymbol, size = 18.dp, filled = selected,
                                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                stringResource(option.expenseLabel),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // date and payment method come before the note: they are picked, the note is typed last
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.expense_date), style = MaterialTheme.typography.labelLarge)
                PickerButton(Symbols.calendarMonth, dates.weekdayDayMonth(date), onClick = { pickDate = true })
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.expense_paid_with), style = MaterialTheme.typography.labelLarge)
                Box {
                    PickerButton(
                        method.symbol,
                        stringResource(method.label),
                        trailingChevron = true,
                        onClick = { methodMenu = true },
                    )
                    DropdownMenu(expanded = methodMenu, onDismissRequest = { methodMenu = false }) {
                        PaymentMethod.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(stringResource(option.label)) },
                                leadingIcon = { Symbol(option.symbol) },
                                onClick = {
                                    method = option
                                    methodMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }

        IrisTextField(
            label = stringResource(Res.string.expense_note),
            value = note,
            onValueChange = { note = it },
        )

        if (receiptsSupported) {
            val photoState = when {
                pickedPhoto != null -> ReceiptPhotoUi.Picked(pickedPhoto!!)
                queuedReceipt != null -> ReceiptPhotoUi.Queued(queuedReceipt)
                existing?.receiptDocumentId != null -> ReceiptPhotoUi.Saved(existing.receiptDocumentId!!)
                else -> ReceiptPhotoUi.None
            }
            ReceiptPhotoSection(
                state = photoState,
                title = existing?.note?.takeIf { it.isNotBlank() } ?: receiptTitle,
                source = photoSource,
                onPick = { pickedPhoto = it; photoUnreadable = false },
                onUnreadable = { photoUnreadable = true },
                onRetry = onRetryReceipt,
                onDiscardQueued = onDiscardReceipt,
                onManageDocuments = onManageDocuments,
            )
            if (photoUnreadable) {
                Text(stringResource(Res.string.receipt_photo_unreadable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        if (confirmDelete) {
            ConfirmDialog(
                title = stringResource(Res.string.expense_delete_with_photo_title),
                body = stringResource(Res.string.expense_delete_with_photo_body),
                confirmLabel = stringResource(Res.string.expense_delete),
                dismissLabel = stringResource(Res.string.action_cancel),
                onConfirm = { confirmDelete = false; onDelete?.invoke() },
                onDismiss = { confirmDelete = false },
                destructive = true,
                symbol = Symbols.delete,
            )
        }

        if (existing?.isEstimate == true) {
            Row(
                Modifier.fillMaxWidth().clip(IrisShape.md).background(MaterialTheme.colorScheme.tertiaryContainer).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Symbol(Symbols.info, size = 18.dp, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(
                    stringResource(Res.string.expense_estimate_banner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }

        // the receipt's lines, also when the split was "Bagi rata" or "Atur nominal" (owner, 30 Oct 2026).
        // The printed total is not stored, so this screen never warns about a mismatch.
        if (itemSplit != null) {
            Text(
                stringResource(Res.string.receipt_edit_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ItemSplitLines(itemSplit, currency, members, picking = perItem && split != null) { message, undoDelete ->
                scope.launch {
                    val result = snackbar.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) undoDelete()
                }
            }
            if (split != null) {
                SplitSection(
                    split, amountMinor, currency, myMemberId,
                    perItemLabel = if (itemSplit.hasItemLine()) stringResource(Res.string.receipt_per_item) else null,
                    perItem = perItem,
                    onPerItemChange = { on ->
                        if (!on && lineSum != null) amountText = amountToInput(lineSum, currency)
                        perItem = on
                        // back to "Per item": the amount is the lines' sum again
                        if (on) {
                            currency = existing!!.currency
                            amountText = amountToInput(itemsTotal(itemSplit.lines), existing.currency)
                        }
                    },
                )
            }
            if (perItem && split != null) {
                val you = stringResource(Res.string.shared_you)
                val total = amountMinor ?: 0L
                ItemSplitSummary(
                    itemSplit.perPerson(split.paidBy, total, members.map { it.memberId }),
                    currency, members,
                ) { id -> members.firstOrNull { it.memberId == id }?.displayName?.let { if (id == myMemberId) "$it ($you)" else it } ?: "?" }
            }
        } else {
            val receiptLines = existing?.items?.takeIf { it.isNotEmpty() && existing.amountMinor == amountMinor }.orEmpty()
            if (receiptLines.isNotEmpty()) ReceiptLines(receiptLines, existing!!.currency, split?.members.orEmpty())
            if (split != null) SplitSection(split, amountMinor, currency, myMemberId)
        }
    }

    if (pickCurrency) {
        CurrencySheet(
            title = stringResource(Res.string.currency_sheet_title),
            subtitle = null,
            selected = currency,
            onSelect = {
                currency = it
                amountText = sanitizeAmountInput(amountText, currencyDecimals(it))
                pickCurrency = false
            },
            onDismiss = { pickCurrency = false },
        )
    }
    if (pickDate) {
        RanselDatePickerDialog(
            initial = date,
            onConfirm = { date = it; pickDate = false },
            onDismiss = { pickDate = false },
        )
    }
}

/** "Item dari struk": each line and its amount; with a "Per item" split, who shares it. */
@Composable
private fun ReceiptLines(items: List<ExpenseItemDto>, currency: String, members: List<TripMemberDto>) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(Res.string.expense_receipt_items), style = MaterialTheme.typography.labelLarge)
        Column(
            Modifier.fillMaxWidth().clip(IrisShape.md).border(1.dp, scheme.outlineVariant, IrisShape.md).padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            items.forEach { item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(formatMoney(item.amountMinor, currency), style = MaterialTheme.typography.titleSmall)
                    }
                    if (item.memberIds.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            item.memberIds.forEach { id ->
                                app.ransel.ui.components.MemberAvatar(members.firstOrNull { it.memberId == id }?.displayName ?: "?", id, size = 20.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerButton(
    symbol: String,
    text: String,
    onClick: () -> Unit,
    trailingChevron: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline), IrisShape.md)
            .clip(IrisShape.md)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Symbol(symbol, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1)
        if (trailingChevron) Symbol(Symbols.expandMore, size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** True when the day is one of the trip's days (never for a trip without dates). */
private fun LocalDate.inTrip(trip: TripDto): Boolean {
    val start = trip.startDate ?: return false
    val end = trip.endDate ?: return false
    return this in start..end
}
