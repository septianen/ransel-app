package app.ransel.feature.itinerary

import app.ransel.ui.tour.tourTarget
import app.ransel.ui.RefreshOnReturn
import app.ransel.content.getString
import app.ransel.content.stringResource
import app.ransel.ui.components.SectionHeader
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ransel.shared.domain.Slot
import app.ransel.shared.domain.endsNextDay
import app.ransel.shared.domain.reorder
import app.ransel.shared.dto.ItineraryItemDto
import app.ransel.shared.dto.TripDto
import app.ransel.ui.category.itineraryLabel
import org.koin.compose.koinInject
import app.ransel.ui.category.tileColor
import app.ransel.shared.model.Category
import app.ransel.feature.itinerary.map.unlocatedCount
import app.ransel.feature.itinerary.map.miniMapSupported
import app.ransel.feature.itinerary.map.storedMiniMapOpen
import app.ransel.feature.itinerary.map.mapPinsOf
import app.ransel.feature.itinerary.map.firstUnlocated
import app.ransel.feature.itinerary.map.isMiniMapOpen
import app.ransel.feature.itinerary.map.isMiniMapTwoFingerHintShown
import app.ransel.feature.itinerary.map.PinBadge
import app.ransel.feature.itinerary.map.MiniMapSection
import app.ransel.feature.itinerary.map.MapPin
import app.ransel.feature.itinerary.map.MINI_MAP_OPEN_KEY
import app.ransel.feature.itinerary.map.MINI_MAP_TWO_FINGER_HINT_KEY
import app.ransel.data.repository.PreferencesRepository
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.layout.offset
import app.ransel.ui.components.CategoryIcon
import app.ransel.ui.components.ConfirmDialog
import app.ransel.ui.components.dashedBorder
import app.ransel.ui.format.DateFormatter
import app.ransel.ui.format.formatDurationApprox
import app.ransel.ui.format.formatDurationShort
import app.ransel.ui.format.formatTime
import app.ransel.ui.format.rememberDateFormatter
import app.ransel.ui.format.durationMinutes
import app.ransel.ui.symbols.Symbol
import app.ransel.ui.components.IconFab
import app.ransel.ui.symbols.Symbols
import app.ransel.feature.itinerary.map.MapLineStyle
import app.ransel.feature.itinerary.map.MapSegment
import app.ransel.feature.itinerary.map.TransferRow
import app.ransel.feature.itinerary.travel.AddLocationPrompt
import app.ransel.feature.itinerary.travel.RouteTodayChip
import app.ransel.feature.itinerary.travel.TravelCapsule
import app.ransel.feature.itinerary.travel.TravelCapsuleModel
import app.ransel.feature.itinerary.travel.TravelSheet
import app.ransel.feature.itinerary.travel.legSymbol
import app.ransel.feature.itinerary.travel.travelGapText
import app.ransel.feature.itinerary.travel.travelMinutesText
import app.ransel.shared.domain.LegDisplay
import app.ransel.shared.domain.LegKind
import app.ransel.shared.domain.dayCities
import app.ransel.shared.domain.dayLegs
import app.ransel.shared.domain.daySegments
import app.ransel.shared.domain.dayRoutePoints
import app.ransel.shared.domain.dayStops
import app.ransel.shared.domain.legBetween
import app.ransel.shared.domain.mapsDayRouteOpen
import app.ransel.shared.domain.defaultDayCity
import app.ransel.shared.domain.effectiveMainTravelMode
import app.ransel.shared.domain.hasCoordinates
import app.ransel.shared.domain.intercityTransfers
import app.ransel.shared.domain.mapsMode
import app.ransel.shared.domain.stopsInCity
import app.ransel.shared.model.MainTravelMode
import app.ransel.ui.theme.IrisMotion
import app.ransel.ui.theme.IrisShape
import app.ransel.ui.theme.IrisTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import ransel.composeapp.generated.resources.Res
import ransel.composeapp.generated.resources.action_cancel
import ransel.composeapp.generated.resources.activity_delete_body
import ransel.composeapp.generated.resources.activity_delete_confirm
import ransel.composeapp.generated.resources.activity_delete_title
import ransel.composeapp.generated.resources.itinerary_auto_button
import ransel.composeapp.generated.resources.itinerary_auto_title
import ransel.composeapp.generated.resources.itinerary_auto_body
import ransel.composeapp.generated.resources.itinerary_auto_left
import ransel.composeapp.generated.resources.itinerary_auto_none
import ransel.composeapp.generated.resources.itinerary_auto_confirm
import ransel.composeapp.generated.resources.itinerary_auto_done
import ransel.composeapp.generated.resources.itinerary_auto_done_left
import ransel.composeapp.generated.resources.action_undo
import ransel.composeapp.generated.resources.route_today_truncated
import ransel.composeapp.generated.resources.travel_saved
import ransel.composeapp.generated.resources.ic_itinerary_empty
import ransel.composeapp.generated.resources.itinerary_add_activity
import ransel.composeapp.generated.resources.itinerary_add_idea
import ransel.composeapp.generated.resources.itinerary_undated_empty
import ransel.composeapp.generated.resources.itinerary_undated_hint
import app.ransel.shared.dto.PollDto
import app.ransel.ui.components.DatePollCard
import app.ransel.ui.preview.IrisPreview
import org.jetbrains.compose.ui.tooling.preview.Preview
import ransel.composeapp.generated.resources.itinerary_explore_ai
import ransel.composeapp.generated.resources.itinerary_day_chip
import ransel.composeapp.generated.resources.itinerary_day_heading
import ransel.composeapp.generated.resources.itinerary_drag_hint
import ransel.composeapp.generated.resources.itinerary_drag_start
import ransel.composeapp.generated.resources.itinerary_empty_body
import ransel.composeapp.generated.resources.itinerary_empty_title
import ransel.composeapp.generated.resources.itinerary_schedule
import ransel.composeapp.generated.resources.itinerary_unscheduled
import ransel.composeapp.generated.resources.itinerary_until_next_day
import ransel.composeapp.generated.resources.itinerary_unscheduled_see_all
import ransel.composeapp.generated.resources.list_and
import ransel.composeapp.generated.resources.reorder_body
import ransel.composeapp.generated.resources.reorder_confirm
import ransel.composeapp.generated.resources.reorder_dont_ask
import ransel.composeapp.generated.resources.reorder_done
import ransel.composeapp.generated.resources.reorder_moved
import ransel.composeapp.generated.resources.reorder_title
import ransel.composeapp.generated.resources.map_intercity
import ransel.composeapp.generated.resources.map_intercity_no_time
import ransel.composeapp.generated.resources.reorder_unchanged
import ransel.composeapp.generated.resources.travel_until
import ransel.composeapp.generated.resources.activity_detail_edit_cd
import ransel.composeapp.generated.resources.activity_detail_open_cd
import androidx.compose.ui.semantics.Role

/** Itinerary tab of a trip: day chips, the day's timeline (drag to reorder), Unscheduled box, FAB. */
@Composable
fun ItineraryTab(
    trip: TripDto,
    onAddActivity: (dayDate: String?) -> Unit,
    onOpenActivity: (itemId: String) -> Unit,
    onEditActivity: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    onExplore: (() -> Unit)? = null,
    /** This trip has an unfinished swipe session: the "Cari inspirasi dengan AI" entry shows its dot (PRD v0.8). */
    explorePending: Boolean = false,
    /** Opens a poll (the DATE poll card of a trip without dates); null hides the card. */
    onOpenPoll: ((pollId: String) -> Unit)? = null,
    /** "Isi lokasi" on the day's mini map: the activity's form with the place picker open; null hides the buttons. */
    onFillLocation: ((itemId: String) -> Unit)? = null,
    // the days come from the trip's dates: new dates (a decided DATE poll, Edit trip) make a new ViewModel
    viewModel: ItineraryViewModel = koinViewModel(key = "itinerary-${trip.id}-${trip.startDate}-${trip.endDate}") { parametersOf(trip) },
) {
    // the date poll card: votes cast on the poll screen show when coming back
    RefreshOnReturn { if (trip.startDate == null || trip.endDate == null) viewModel.loadDatePoll() }
    val state by viewModel.state.collectAsState()
    // Viewers see the plan but cannot change it (PRD "Roles"); the server refuses their writes anyway.
    val canEdit = trip.myRole.atLeast(app.ransel.shared.model.Role.EDITOR)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(Res.string.action_undo)

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            snackbar.currentSnackbarData?.dismiss()
            when (event) {
                is ItineraryEvent.Reordered -> {
                    val result = snackbar.showSnackbar(
                        message = getString(Res.string.reorder_done, event.dayNumber),
                        actionLabel = undoLabel,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoReorder(event.day, event.restore)
                }
                is ItineraryEvent.AutoScheduled -> {
                    val result = snackbar.showSnackbar(
                        message = if (event.leftOver == 0) {
                            getString(Res.string.itinerary_auto_done, event.count)
                        } else {
                            getString(Res.string.itinerary_auto_done_left, event.count, event.leftOver)
                        },
                        actionLabel = undoLabel,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoAutoSchedule(event.restore)
                }
                is ItineraryEvent.MovedToDay -> {
                    val result = snackbar.showSnackbar(
                        message = getString(Res.string.reorder_moved, event.dayNumber),
                        actionLabel = undoLabel,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.restore(event.restore)
                }
            }
        }
    }

    Box(modifier.fillMaxSize()) {
        run {
            ItineraryContent(
                state = state,
                onSelectDay = viewModel::selectDay,
                onReorder = viewModel::onReorder,
                onMoveToDay = viewModel::moveToDay,
                onAddActivity = { onAddActivity(state.selectedDay?.toString()) },
                onOpenActivity = onOpenActivity,
                onEditActivity = onEditActivity,
                canEdit = canEdit,
                mainMode = trip.effectiveMainTravelMode(),
                ownVehicle = app.ransel.shared.domain.isOwnVehicle(trip.departureMode),
                destination = trip.destination,
                onExplore = if (canEdit) onExplore else null,
                explorePending = explorePending,
                viewModel = viewModel,
                onOpenPoll = onOpenPoll,
                onFillLocation = onFillLocation,
                snackbar = snackbar,
            )
        }
        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
            snackbar = { data ->
                app.ransel.ui.components.UndoSnackbar(
                    message = data.visuals.message,
                    actionLabel = data.visuals.actionLabel,
                    onAction = { data.performAction() },
                )
            },
        )
    }

    state.pendingReorder?.let { request ->
        ReorderDialog(
            request = request,
            onConfirm = viewModel::confirmReorder,
            onDismiss = viewModel::cancelReorder,
        )
    }
}

@Composable
private fun ItineraryContent(
    state: ItineraryUiState,
    onSelectDay: (LocalDate) -> Unit,
    onReorder: (LocalDate, Int, Int) -> Unit,
    onMoveToDay: (String, LocalDate) -> Unit,
    onAddActivity: () -> Unit,
    onOpenActivity: (String) -> Unit,
    onEditActivity: (String) -> Unit,
    canEdit: Boolean,
    mainMode: MainTravelMode,
    ownVehicle: Boolean,
    destination: String,
    onExplore: (() -> Unit)?,
    explorePending: Boolean,
    viewModel: ItineraryViewModel,
    onOpenPoll: ((String) -> Unit)? = null,
    onFillLocation: ((String) -> Unit)? = null,
    snackbar: SnackbarHostState,
) {
    fun openItem(id: String, tap: ItineraryItemTap) {
        when (itineraryItemDestination(canEdit, tap)) {
            ItineraryItemDestination.Detail -> onOpenActivity(id)
            ItineraryItemDestination.Edit -> onEditActivity(id)
        }
    }
    if (state.undated) {
        // no days yet: the date poll, a line about it and the ideas; the + adds an unscheduled idea
        Box(Modifier.fillMaxSize()) {
            UndatedItineraryContent(
                unscheduled = state.unscheduled,
                datePoll = state.datePoll?.takeIf { onOpenPoll != null },
                datePollMine = state.datePoll?.createdByMemberId?.let { it == viewModel.myMemberId } == true,
                onOpenPoll = { id -> onOpenPoll?.invoke(id) },
                onOpenItem = { openItem(it.id, ItineraryItemTap.Card) },
                onOpenDetail = { openItem(it.id, ItineraryItemTap.Info) },
                canEdit = canEdit,
            )
            if (canEdit) {
                IconFab(
                    Symbols.add,
                    label = stringResource(Res.string.itinerary_add_idea),
                    onClick = onAddActivity,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
        return
    }
    val dates = rememberDateFormatter()
    val drag = remember { DayDragState() }
    val listScroll = rememberScrollState()
    val density = LocalDensity.current
    // while a card is held the rows close up to this room between them (the travel capsules are invisible then)
    drag.compactSpacingPx = with(density) { HeldRowSpacing.toPx() }
    val edgeZonePx = with(density) { EdgeZoneDp.dp.toPx() }
    val maxEdgeScrollPxPerSec = with(density) { MaxEdgeScrollDpPerSec.dp.toPx() }
    var showUnscheduled by rememberSaveable { mutableStateOf(false) }
    var scheduleItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var autoPlan by remember { mutableStateOf<AutoPlan?>(null) }
    var showAuto by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val day = state.selectedDay
    val items = state.selectedItems

    // the day's mini map: pins numbered among the activities that have a place; the pin tapped is highlighted in the list
    val scope = rememberCoroutineScope()
    val prefs: PreferencesRepository = koinInject()
    // closed until the user opens it: nothing of the map is built before that
    var mapOpen by remember { mutableStateOf(false) }
    var twoFingerHintShown by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        mapOpen = isMiniMapOpen(prefs.getString(MINI_MAP_OPEN_KEY))
        twoFingerHintShown = isMiniMapTwoFingerHintShown(prefs.getString(MINI_MAP_TWO_FINGER_HINT_KEY))
    }
    var selectedPinId by rememberSaveable(day) { mutableStateOf<String?>(null) }
    val rowRequesters = remember(day) { mutableMapOf<String, BringIntoViewRequester>() }
    val pinColors = Category.entries.associateWith { category ->
        val accent = category.tileColor()
        // white on the accent, dark on a light one (the yellow shopping pin)
        accent.toArgb() to (if (accent.luminance() > 0.45f) Color.Black else Color.White).toArgb()
    }
    val pins = mapPinsOf(items) { pinColors.getValue(it) }
    val pinsById = pins.associateBy { it.itemId }
    val selectedPin = selectedPinId?.takeIf { it in pinsById }
    val firstMissing = firstUnlocated(items)
    // the capsules between the day's activities (spec "Perjalanan antar tempat V1"); the sheet is looked up again on every
    // change, so a new main mode shows in it at once
    val overrides = state.travelModeOverrides
    val legs = remember(items, mainMode, overrides) { dayLegs(items, mainMode, overrides) }
    var openLeg by rememberSaveable { mutableStateOf<String?>(null) }
    val routeStops = remember(items) { dayStops(items) }
    val uriHandler = LocalUriHandler.current
    /** Mini map (strip, collapsed bar, fullscreen) and, off Android, the day heading chip. */
    fun openDayRoute() {
        val open = mapsDayRouteOpen(dayRoutePoints(items), mainMode.mapsMode()) ?: return
        runCatching { uriHandler.openUri(open.url) }
        if (open.truncated) {
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                snackbar.showSnackbar(getString(Res.string.route_today_truncated))
            }
        }
    }
    // a day in two or more cities: chips pick the city the map shows (default the trip's destination); pin numbers stay the day's
    val cities = remember(routeStops) { dayCities(routeStops) }
    var pickedCity by rememberSaveable(day) { mutableStateOf<String?>(null) }
    val selectedCity = if (cities.size >= 2) {
        pickedCity?.takeIf { c -> cities.any { it.name == c } } ?: defaultDayCity(cities, destination)
    } else {
        null
    }
    val mapStops = if (selectedCity != null) stopsInCity(routeStops, selectedCity) else routeStops
    val shownIds = mapStops.map { it.id }.toSet()
    val shownPins = pins.filter { it.itemId in shownIds }
    // the straight lines between pins, with a time pill on the ones that have an estimate
    val segments = daySegments(mapStops, mainMode, overrides).map { segment ->
        MapSegment(
            segment.from.lat!!, segment.from.lng!!, segment.to.lat!!, segment.to.lng!!,
            walking = segment.leg.kind == LegKind.WALK,
            label = segment.leg.minutes?.let { "±" + travelMinutesText(it) },
            symbol = legSymbol(segment.leg.kind),
        )
    }
    val lineScheme = MaterialTheme.colorScheme
    val lineStyle = MapLineStyle(
        line = lineScheme.primary.copy(alpha = 0.85f).toArgb(),
        pillFill = lineScheme.surface.toArgb(),
        pillBorder = lineScheme.outlineVariant.toArgb(),
        pillText = lineScheme.onSurface.toArgb(),
    )
    val transfers = if (cities.size >= 2) {
        intercityTransfers(items).map { t ->
            val start = t.item.startTime
            val end = t.item.endTime
            val minutes = durationMinutes(start, end)
            TransferRow(
                t.item.id,
                if (start != null && end != null && minutes != null) {
                    stringResource(Res.string.map_intercity, t.fromCity, t.toCity, formatTime(start), formatTime(end), travelGapText(minutes))
                } else {
                    stringResource(Res.string.map_intercity_no_time, t.fromCity, t.toCity)
                },
            )
        }
    } else {
        emptyList()
    }

    LaunchedEffect(day) {
        drag.finish()
        drag.clearRowBounds()
        viewModel.endDrag()
    }

    val autoScrolling = drag.showChrome
    LaunchedEffect(autoScrolling) {
        if (!autoScrolling) return@LaunchedEffect
        var lastFrame = 0L
        while (drag.showChrome) {
            val frame = withFrameNanos { it }
            if (!drag.showChrome) break
            if (lastFrame != 0L) {
                val dt = (frame - lastFrame).coerceAtMost(32_000_000L) / 1_000_000_000f
                val fingerY = drag.fingerY()
                val box = drag.viewport
                if (fingerY != null && box.height > 0f) {
                    val velocity = edgeScrollVelocityPxPerSec(
                        fingerY, box.top, box.bottom, edgeZonePx, maxEdgeScrollPxPerSec,
                    )
                    if (velocity != 0f) {
                        drag.onListScrolled(listScroll.dispatchRawDelta(velocity * dt))
                    }
                }
            }
            lastFrame = frame
        }
    }

    val from = if (drag.isDragging) drag.fromIndex() else -1
    val hovered = drag.hoveredChip
    val target = if (from >= 0 && hovered == null) drag.targetIndex().coerceIn(0, items.lastIndex.coerceAtLeast(0)) else from
    val preview = if (from >= 0 && hovered == null && target != from) {
        reorder(items.map { Slot(it.id, it.startTime, it.endTime) }, from, target).associateBy { it.id }
    } else {
        null
    }
    val hintAlpha by animateFloatAsState(
        targetValue = if (drag.showChrome) 1f else 0f,
        animationSpec = tween(IrisMotion.Short4),
        label = "drag-hint",
    )

    fun finishDrag() {
        // Read everything from the live drag state: this function may be called from a gesture that
        // started before the latest recomposition.
        if (drag.settling) return
        val dragged = drag.draggingId ?: return
        val chip = drag.hoveredChip
        val fromIndex = drag.fromIndex()
        val destination = if (fromIndex >= 0 && chip == null) drag.targetIndex() else -1
        drag.beginSettle()
        scope.launch {
            val token = drag.settleToken
            delay(IrisMotion.Short4.toLong())
            if (drag.settleToken != token) return@launch
            drag.finish()
            viewModel.endDrag()
            if (day == null) return@launch
            when {
                chip != null -> state.days.getOrNull(chip)?.let { if (it != day) onMoveToDay(dragged, it) }
                destination >= 0 && destination != fromIndex -> onReorder(day, fromIndex, destination)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        DayChips(state, dates, drag, onSelectDay)
        Box(
            Modifier
                .weight(1f)
                .onGloballyPositioned { drag.viewport = it.boundsInRoot() },
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(listScroll, enabled = !drag.blocksScroll)
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (state.unscheduled.isNotEmpty()) {
                    UnscheduledBox(
                        items = state.unscheduled,
                        onSeeAll = { showUnscheduled = true },
                        onOpen = { openItem(it.id, ItineraryItemTap.Card) },
                        onOpenDetail = { openItem(it.id, ItineraryItemTap.Info) },
                        canEdit = canEdit,
                        onSchedule = if (canEdit) ({ scheduleItemId = it.id }) else null,
                        onAutoSchedule = if (canEdit && state.unscheduled.size >= 2) {
                            {
                                autoPlan = viewModel.previewAutoSchedule()
                                showAuto = true
                            }
                        } else {
                            null
                        },
                    )
                }
                if (day != null && miniMapSupported) {
                    MiniMapSection(
                        pins = shownPins,
                        unlocated = unlocatedCount(items),
                        selectedId = selectedPin,
                        collapsed = !mapOpen,
                        dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
                        onToggleCollapsed = {
                            mapOpen = !mapOpen
                            scope.launch { prefs.putString(MINI_MAP_OPEN_KEY, storedMiniMapOpen(mapOpen)) }
                        },
                        onPinClick = { id ->
                            selectedPinId = id
                            scope.launch { rowRequesters[id]?.bringIntoView() }
                        },
                        onFillLocation = if (canEdit && onFillLocation != null && firstMissing != null) {
                            { onFillLocation(firstMissing.id) }
                        } else {
                            null
                        },
                        segments = segments,
                        lineStyle = lineStyle,
                        cities = cities,
                        selectedCity = selectedCity,
                        onSelectCity = { pickedCity = it },
                        transfers = transfers,
                        onOpenTransfer = { id -> scope.launch { rowRequesters[id]?.bringIntoView() } },
                        twoFingerHintShown = twoFingerHintShown,
                        onTwoFingerHintShown = {
                            twoFingerHintShown = true
                            scope.launch { prefs.putString(MINI_MAP_TWO_FINGER_HINT_KEY, "1") }
                        },
                        onOpenInMaps = if (routeStops.size >= 2) ::openDayRoute else null,
                    )
                }
                if (day != null) {
                    DaySection(
                        heading = stringResource(
                            Res.string.itinerary_day_heading, state.selectedIndex + 1, dates.fullWeekdayDayMonth(day),
                        ),
                        items = items,
                        drag = drag,
                        previewSlots = preview,
                        target = target,
                        from = from,
                        onFinish = ::finishDrag,
                        onBeginDrag = viewModel::beginDrag,
                        onEndDrag = viewModel::endDrag,
                        flashingIds = state.flashingIds,
                        onOpen = { openItem(it, ItineraryItemTap.Card) },
                        onOpenDetail = { openItem(it, ItineraryItemTap.Info) },
                        canEdit = canEdit,
                        onExplore = onExplore,
                        explorePending = explorePending,
                        emptyTitle = stringResource(Res.string.itinerary_empty_title, state.selectedIndex + 1),
                        legs = legs,
                        onOpenLeg = { from, to -> openLeg = "$from|$to" },
                        onFillLocation = onFillLocation,
                        onOpenRoute = if (!miniMapSupported && routeStops.size >= 2) ::openDayRoute else null,
                        pinsById = pinsById,
                        selectedPinId = selectedPin,
                        rowRequesters = rowRequesters,
                    )
                }
            }
            if (drag.isDragging) {
                DragHint(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .zIndex(2f)
                        .graphicsLayer { alpha = hintAlpha },
                )
            }
            if (canEdit && !drag.isDragging) {
                IconFab(
                    Symbols.add,
                    label = stringResource(Res.string.itinerary_add_activity),
                    onClick = onAddActivity,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }

    val plan = autoPlan
    if (showAuto && plan != null) {
        AutoScheduleDialog(
            plan = plan,
            running = state.autoScheduling,
            onConfirm = viewModel::runAutoSchedule,
            onDismiss = { if (!state.autoScheduling) showAuto = false },
        )
        // done: the dialog closes by itself once the places have left the box
        LaunchedEffect(state.unscheduled.size, state.autoScheduling) {
            if (!state.autoScheduling && state.unscheduled.size < plan.count + plan.leftOver) showAuto = false
        }
    }
    if (showUnscheduled) {
        UnscheduledPlacesScreen(
            items = state.unscheduled,
            onDismiss = { showUnscheduled = false },
            // the form is another screen: close the list first, or it would stay on top of it
            onOpen = {
                showUnscheduled = false
                openItem(it.id, ItineraryItemTap.Card)
            },
            onOpenDetail = {
                showUnscheduled = false
                openItem(it.id, ItineraryItemTap.Info)
            },
            onSchedule = { scheduleItemId = it.id },
            onAutoSchedule = if (canEdit && state.unscheduled.size >= 2) {
                {
                    autoPlan = viewModel.previewAutoSchedule()
                    showAuto = true
                }
            } else {
                null
            },
            canEdit = canEdit,
        )
    }
    val toSchedule = state.unscheduled.firstOrNull { it.id == scheduleItemId }
    if (toSchedule != null) {
        SchedulePlaceSheet(
            item = toSchedule,
            state = state,
            preview = { d -> viewModel.previewSchedule(toSchedule, d) },
            onSchedule = { d, start, end ->
                viewModel.schedule(toSchedule, d, start, end)
                scheduleItemId = null
            },
            onDelete = { confirmDeleteId = toSchedule.id },
            onDismiss = { scheduleItemId = null },
        )
    }
    openLeg?.let { key ->
        val (fromId, toId) = key.split("|").let { it[0] to it.getOrElse(1) { "" } }
        val index = items.indexOfFirst { it.id == fromId }
        val shown = legs.getOrNull(index) as? LegDisplay.Leg
        if (shown != null && items.getOrNull(index + 1)?.id == toId) {
            val from = items[index]
            val to = items[index + 1]
            val auto = (legBetween(from, to, mainMode) as? LegDisplay.Leg)?.leg?.kind ?: shown.leg.kind
            TravelSheet(
                model = TravelCapsuleModel(from, to, shown.leg, shown.warning),
                mainMode = mainMode,
                autoKind = auto,
                savedKind = overrides[from.id to to.id],
                canChangeMainMode = canEdit,
                canSave = canEdit,
                ownVehicle = ownVehicle,
                onSave = { kind ->
                    val ok = viewModel.saveLegMode(from.id, to.id, kind)
                    if (ok) {
                        openLeg = null
                        snackbar.currentSnackbarData?.dismiss()
                        snackbar.showSnackbar(getString(Res.string.travel_saved))
                    }
                    ok
                },
                // the sheet stays open and shows its own "Urungkan" snackbar
                onChangeMainMode = viewModel::changeMainMode,
                onDismiss = { openLeg = null },
            )
        } else {
            // the two activities are no longer side by side (reordered or edited behind the sheet)
            openLeg = null
        }
    }
    state.unscheduled.firstOrNull { it.id == confirmDeleteId }?.let { doomed ->
        ConfirmDialog(
            title = stringResource(Res.string.activity_delete_title, doomed.title),
            body = stringResource(Res.string.activity_delete_body),
            confirmLabel = stringResource(Res.string.activity_delete_confirm),
            dismissLabel = stringResource(Res.string.action_cancel),
            onConfirm = {
                viewModel.deleteItem(doomed.id)
                confirmDeleteId = null
                scheduleItemId = null
            },
            onDismiss = { confirmDeleteId = null },
            destructive = true,
            symbol = Symbols.delete,
        )
    }
}

// ── Day chips ────────────────────────────────────────────────────────────────

@Composable
private fun DayChips(
    state: ItineraryUiState,
    dates: DateFormatter,
    drag: DayDragState,
    onSelectDay: (LocalDate) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .tourTarget(app.ransel.ui.tour.TourTarget.ITINERARY_DAYS, cornerRadius = 0.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.days.forEachIndexed { index, date ->
            val selected = date == state.selectedDay
            val drop = drag.hoveredChip == index
            val container = if (selected || drop) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
            val borderColor = if (selected || drop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            val content = if (selected || drop) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            Column(
                Modifier
                    .height(56.dp)
                    .clip(IrisShape.lg)
                    .background(container)
                    .border(BorderStroke(if (drop) 2.dp else 1.dp, borderColor), IrisShape.lg)
                    .clickable { onSelectDay(date) }
                    .padding(horizontal = 16.dp)
                    .onGloballyPositioned { drag.chipBounds[index] = it.boundsInRoot() },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(Res.string.itinerary_day_chip, index + 1),
                    style = MaterialTheme.typography.labelLarge,
                    color = content,
                )
                Text(dates.dayMonth(date), style = MaterialTheme.typography.bodySmall, color = content)
            }
        }
    }
}

@Composable
private fun DragHint(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(IrisShape.md)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(Symbols.swipeVertical, size = 18.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(Res.string.itinerary_drag_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ── A day's timeline ─────────────────────────────────────────────────────────

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DaySection(
    heading: String,
    items: List<ItineraryItemDto>,
    drag: DayDragState,
    previewSlots: Map<String, Slot>?,
    target: Int,
    from: Int,
    onFinish: () -> Unit,
    onBeginDrag: () -> Unit,
    onEndDrag: () -> Unit,
    flashingIds: Set<String>,
    onOpen: (String) -> Unit,
    onOpenDetail: (String) -> Unit,
    canEdit: Boolean,
    onExplore: (() -> Unit)?,
    explorePending: Boolean,
    emptyTitle: String,
    legs: List<LegDisplay>,
    onOpenLeg: (fromId: String, toId: String) -> Unit,
    onFillLocation: ((String) -> Unit)?,
    onOpenRoute: (() -> Unit)?,
    pinsById: Map<String, MapPin>,
    selectedPinId: String?,
    rowRequesters: MutableMap<String, BringIntoViewRequester>,
) {
    val finish by rememberUpdatedState(onFinish)
    val beginDrag by rememberUpdatedState(onBeginDrag)
    val endDrag by rememberUpdatedState(onEndDrag)
    val itemIds by rememberUpdatedState(items.map { it.id })
    val containerRoot = remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier
            .onGloballyPositioned { containerRoot.value = it.positionInRoot() }
            .pointerInput(canEdit) {
                if (!canEdit) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val rootPos = containerRoot.value + down.position
                    val hit = itemIds.firstOrNull { drag.rowBounds[it]?.contains(rootPos) == true }
                        ?: return@awaitEachGesture
                    val bounds = drag.rowBounds.getValue(hit)
                    // only a long press anywhere on the row starts a drag, so scrolling past a row never moves it
                    if (awaitLongPressOrCancellation(down.id) == null) return@awaitEachGesture
                    try {
                        drag.start(hit, rootPos - bounds.topLeft, itemIds)
                        beginDrag()
                        val completed = drag(down.id) { change ->
                            change.consume()
                            drag.dragTo(containerRoot.value + change.position)
                        }
                        if (completed) finish() else {
                            drag.finish()
                            endDrag()
                        }
                    } finally {
                        if (drag.isDragging && !drag.settling) {
                            drag.finish()
                            endDrag()
                        }
                    }
                }
            },
    ) {
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(heading)
            if (onOpenRoute != null) RouteTodayChip(onOpenRoute)
        }
        if (items.isEmpty()) {
            EmptyDay(title = emptyTitle, onExplore = onExplore, explorePending = explorePending)
            return@Column
        }
        items.forEachIndexed { index, item ->
            val isDragging = item.id == drag.draggingId
            val shift = when {
                from < 0 || isDragging || drag.hoveredChip != null -> 0
                from < index && index <= target -> -1
                target <= index && index < from -> 1
                else -> 0
            }
            val slot = drag.draggingId?.let { drag.slotHeight(it) } ?: 0f
            val animatedShift by animateFloatAsState(shift * slot, label = "row-shift")
            // the travel capsules keep their room (the layout does not move), so the rows are closed up with a translation
            // around the held card instead, which stays where it is under the finger
            val closeUp by animateFloatAsState(
                targetValue = if (drag.isDragging && !isDragging) drag.compaction(item.id) else 0f,
                label = "row-close-up",
            )
            var lastDelta by remember(item.id) { mutableFloatStateOf(0f) }
            SideEffect { if (isDragging && !drag.settling) lastDelta = drag.deltaY }
            val settleY by animateFloatAsState(
                targetValue = if (isDragging && drag.settling) 0f else lastDelta,
                animationSpec = tween(if (isDragging && drag.settling) IrisMotion.Short4 else 0),
                label = "drag-settle",
            )
            val previewSlot = previewSlots?.get(item.id)
            val gap = legs.getOrNull(index)
            val showGap = gap is LegDisplay.Leg || (gap is LegDisplay.AddLocationPrompt && canEdit)
            TimelineRow(
                item = item,
                isLast = index == items.lastIndex,
                capsuleFollows = showGap,
                untilTime = (gap as? LegDisplay.Leg)?.takeIf { it.warning != null }?.let { item.endTime },
                shownStart = previewSlot?.start ?: item.startTime,
                shownEnd = previewSlot?.end ?: item.endTime,
                dragging = isDragging,
                flashing = item.id in flashingIds,
                showDuration = drag.isDragging,
                translationY = when {
                    isDragging && drag.settling -> settleY
                    isDragging -> drag.deltaY
                    else -> animatedShift + closeUp
                },
                drag = drag,
                onClick = { onOpen(item.id) },
                onOpenDetail = { onOpenDetail(item.id) },
                canEdit = canEdit,
                pin = pinsById[item.id],
                // a "–" badge on the rest only when the day has some pins (spec), in every state of the map
                showPinBadge = pinsById.isNotEmpty() && miniMapSupported,
                selected = item.id == selectedPinId,
                requester = remember(item.id) { rowRequesters.getOrPut(item.id) { BringIntoViewRequester() } },
            )
            val next = items.getOrNull(index + 1)
            if (!showGap && !drag.isDragging) drag.gapHeightAfter.remove(item.id)
            if (showGap && next != null) {
                // Capsules fade while a card is held and keep their room in the layout; the rows around them close up
                // with a translation (see closeUp). They shift with the row above, except the dragged row's own gap.
                TravelGap(
                    hidden = drag.isDragging,
                    translationY = if (isDragging) 0f else animatedShift,
                    onHeight = { height -> if (!drag.isDragging) drag.gapHeightAfter[item.id] = height },
                ) {
                    when (gap) {
                        is LegDisplay.Leg -> TravelCapsule(
                            TravelCapsuleModel(item, next, gap.leg, gap.warning),
                            onClick = { onOpenLeg(item.id, next.id) },
                        )
                        is LegDisplay.AddLocationPrompt -> if (onFillLocation != null) {
                            // the form of the activity that has no place yet, with the place picker open
                            AddLocationPrompt(onClick = { onFillLocation((if (!item.hasCoordinates()) item else next).id) })
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}

/**
 * The row between two activities that holds the capsule: the timeline's rail runs through it, the capsule sits in the title column.
 * [hidden] (a card is being dragged) makes the capsule invisible but keeps its room in the layout; the rows close up around it.
 */
@Composable
internal fun TravelGap(
    hidden: Boolean = false,
    translationY: Float = 0f,
    onHeight: ((Float) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val alpha by animateFloatAsState(if (hidden) 0f else 1f, label = "travel-gap-alpha")
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                this.translationY = translationY
                this.alpha = alpha
            }
            .onGloballyPositioned { coords -> onHeight?.invoke(coords.size.height.toFloat()) },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.width(44.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        }
        // under the tile (40 dp) and its gap, like the activity's title
        Box(
            Modifier
                .weight(1f)
                .padding(start = 52.dp, top = IrisTheme.spacing.s8, bottom = IrisTheme.spacing.s12)
        ) { content() }
    }
}

/** Room between two rows while a card is held; at rest a row has 16 dp under it, or a travel capsule. */
private val HeldRowSpacing = 16.dp

/** How far the held card's border sits outside the row, so the content has room inside it (about 8 dp and 6 dp). */
private val HeldCardInsetX = 8.dp
private val HeldCardInsetY = 6.dp

@Composable
private fun TimelineRow(
    item: ItineraryItemDto,
    isLast: Boolean,
    capsuleFollows: Boolean,
    untilTime: kotlinx.datetime.LocalTime?,
    shownStart: kotlinx.datetime.LocalTime?,
    shownEnd: kotlinx.datetime.LocalTime?,
    dragging: Boolean,
    flashing: Boolean,
    showDuration: Boolean,
    translationY: Float,
    drag: DayDragState,
    onClick: () -> Unit,
    onOpenDetail: () -> Unit,
    canEdit: Boolean,
    pin: MapPin?,
    showPinBadge: Boolean,
    selected: Boolean,
    requester: BringIntoViewRequester,
) {
    val primary = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
    val chromeAlpha by animateFloatAsState(
        targetValue = if (dragging && drag.showChrome) 1f else 0f,
        animationSpec = tween(IrisMotion.Short4),
        label = "drag-chrome",
    )
    val timeColor by animateColorAsState(
        targetValue = when {
            dragging || flashing || (drag.isDragging && shownStart != item.startTime) -> primary
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(IrisMotion.Short4),
        label = "time-flash",
    )
    val timelineLineAlpha by animateFloatAsState(
        targetValue = if (drag.isDragging) 0f else 1f,
        label = "timeline-line",
    )
    val minutes = durationMinutes(shownStart, shownEnd) ?: item.durationMin
    val label = stringResource(item.category.itineraryLabel)
    val untilLabel = untilTime?.let { stringResource(Res.string.travel_until, formatTime(it)) }
    // the place line, left out when it only repeats the title ("Museum D'Topeng Kingdom" twice)
    val place = item.placeName?.takeIf { it.isNotBlank() && !repeatsTitle(it, item.title) }
    val baseSubtitle = when {
        dragging && shownStart != null && minutes != null ->
            stringResource(Res.string.itinerary_drag_start, formatTime(shownStart), formatDurationShort(minutes))
        showDuration && minutes != null -> "$label · ${formatDurationShort(minutes)}"
        endsNextDay(shownStart, shownEnd) -> {
            val what = place ?: label
            what + " · " + stringResource(Res.string.itinerary_until_next_day, formatTime(shownEnd!!))
        }
        // only "sampai 12:00" when the place would just repeat the title
        place == null && untilLabel != null && !dragging -> null
        else -> place ?: label
    }
    // an activity before a tight capsule says when it ends ("Kuliner · sampai 14.15")
    val subtitle = if (untilLabel != null && !dragging) listOfNotNull(baseSubtitle, untilLabel).joinToString(" · ") else baseSubtitle.orEmpty()

    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .bringIntoViewRequester(requester)
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { this.translationY = translationY }
            .onGloballyPositioned { if (!drag.isDragging) drag.rowBounds[item.id] = it.boundsInRoot() },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Time column: start time and the line to the next activity.
        Column(Modifier.width(44.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = shownStart?.let { formatTime(it) }.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    color = timeColor,
                )
            }
            if (!isLast) {
                Box(
                    Modifier
                        .width(2.dp)
                        .weight(1f)
                        .graphicsLayer { alpha = timelineLineAlpha }
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Row(
            Modifier
                .weight(1f)
                .padding(bottom = if (isLast || capsuleFollows) 0.dp else 16.dp)
                .then(
                    if (selected && !dragging) {
                        // the row of the pin that was tapped on the map
                        Modifier.clip(IrisShape.lg).background(MaterialTheme.colorScheme.primaryContainer).padding(horizontal = 6.dp, vertical = 4.dp)
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (dragging) {
                        // The card and its border are drawn outside the row's bounds by [HeldCardInsetX] and
                        // [HeldCardInsetY], so the content has room inside the border while the row keeps its size
                        // (padding here used to grow the row and the drop slot).
                        Modifier.drawBehind {
                            val insetX = HeldCardInsetX.toPx()
                            val insetY = HeldCardInsetY.toPx()
                            val card = Size(size.width + 2 * insetX, size.height + 2 * insetY)
                            val outline = IrisShape.lg.createOutline(card, layoutDirection, this)
                            translate(left = -insetX, top = -insetY) {
                                drawOutline(outline, color = surfaceColor)
                                drawOutline(outline, color = primary.copy(alpha = chromeAlpha), style = Stroke(width = 2.dp.toPx()))
                            }
                        }
                    } else {
                        Modifier.clickable(
                            onClickLabel = if (canEdit) stringResource(Res.string.activity_detail_edit_cd) else null,
                            onClick = onClick,
                        )
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box {
                CategoryIcon(item.category)
                if (showPinBadge) PinBadge(pin, Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (dragging) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            app.ransel.ui.components.PendingMarker(item.id)
            if (!dragging) ActivityDetailButton(onClick = onOpenDetail)
            // No handle: a long press anywhere on the row drags it. Gestures are detected by the container in
            // DaySection (this row moves while dragging).
        }
    }
}

@Composable
private fun EmptyDay(title: String, onExplore: (() -> Unit)?, explorePending: Boolean = false) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(Res.drawable.ic_itinerary_empty), contentDescription = null, modifier = Modifier.size(180.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            stringResource(Res.string.itinerary_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onExplore != null) {
            androidx.compose.material3.TextButton(onClick = onExplore, modifier = Modifier.heightIn(min = 48.dp)) {
                Symbol(Symbols.autoAwesome, filled = true, tint = MaterialTheme.colorScheme.tertiary)
                Text(
                    stringResource(Res.string.itinerary_explore_ai),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp),
                )
                if (explorePending) app.ransel.ui.components.SessionPendingDot(Modifier.padding(start = 6.dp))
            }
        }
    }
}

// ── Activity details entry ───────────────────────────────────────────────────

/**
 * Info ("i") on an itinerary card: opens Activity details. Nested [clickable] so the tap does not
 * also fire the card (edit for editors). 48 dp target; tertiary tint like the AI sparkle.
 */
@Composable
internal fun ActivityDetailButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        // the AI colour, like the sparkle next to the category and the AI cards elsewhere
        Symbol(
            Symbols.info,
            contentDescription = stringResource(Res.string.activity_detail_open_cd),
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }
}

// ── Unscheduled box ──────────────────────────────────────────────────────────

@Composable
private fun UnscheduledBox(
    items: List<ItineraryItemDto>,
    onSeeAll: (() -> Unit)?,
    onOpen: ((ItineraryItemDto) -> Unit)?,
    onOpenDetail: ((ItineraryItemDto) -> Unit)?,
    canEdit: Boolean,
    onSchedule: ((ItineraryItemDto) -> Unit)?,
    onAutoSchedule: (() -> Unit)? = null,
    /** How many rows show; the rest are behind "Lihat semua". */
    limit: Int = 2,
    /** Shown when [items] is empty. */
    emptyText: String? = null,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(IrisShape.lg)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .dashedBorder(MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.itinerary_unscheduled), style = MaterialTheme.typography.titleSmall)
            Box(
                Modifier
                    .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${items.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            Box(Modifier.weight(1f))
            if (onSeeAll != null) {
                Text(
                    stringResource(Res.string.itinerary_unscheduled_see_all),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.heightIn(min = 32.dp).clickable(onClick = onSeeAll).padding(vertical = 6.dp),
                )
            }
        }
        if (items.isEmpty() && emptyText != null) {
            Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.take(limit).forEach { item ->
            UnscheduledRow(
                item,
                onOpen = onOpen?.let { open -> { open(item) } },
                onSchedule = onSchedule?.let { schedule -> { schedule(item) } },
                onOpenDetail = onOpenDetail?.let { open -> { open(item) } },
                canEdit = canEdit,
            )
        }
        if (onAutoSchedule != null) {
            OutlinedButton(onClick = onAutoSchedule, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Symbol(Symbols.schedule, size = 20.dp)
                Text(stringResource(Res.string.itinerary_auto_button), Modifier.padding(start = 8.dp))
            }
        }
    }
}

/**
 * Itinerary of a trip without dates (design ItineraryPolling): the open DATE poll, "Hari-hari trip muncul setelah tanggal
 * ditetapkan…", and every idea in "Belum dijadwalkan". No day chips, no scheduling.
 */
@Composable
internal fun UndatedItineraryContent(
    unscheduled: List<ItineraryItemDto>,
    datePoll: PollDto?,
    datePollMine: Boolean,
    onOpenPoll: (pollId: String) -> Unit,
    onOpenItem: ((ItineraryItemDto) -> Unit)?,
    onOpenDetail: ((ItineraryItemDto) -> Unit)? = null,
    canEdit: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (datePoll != null) {
            DatePollCard(poll = datePoll, mine = datePollMine, onOpen = { onOpenPoll(datePoll.id) })
        }
        Text(
            stringResource(Res.string.itinerary_undated_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        UnscheduledBox(
            items = unscheduled,
            onSeeAll = null,
            onOpen = onOpenItem,
            onOpenDetail = onOpenDetail,
            canEdit = canEdit,
            onSchedule = null,
            limit = Int.MAX_VALUE,
            emptyText = stringResource(Res.string.itinerary_undated_empty),
        )
    }
}

@Preview
@Composable
private fun UndatedItineraryPreview() = IrisPreview {
    val stamp = kotlin.time.Instant.parse("2026-10-28T10:00:00Z")
    fun idea(id: String, title: String, category: app.ransel.shared.model.Category) = ItineraryItemDto(
        id = id, tripId = "t", title = title, category = category, sortOrder = id.toDouble(), createdAt = stamp, updatedAt = stamp,
    )
    UndatedItineraryContent(
        unscheduled = listOf(
            idea("1", "Air Terjun Tegenungan", app.ransel.shared.model.Category.ATTRACTION),
            idea("2", "Seafood Pantai Jimbaran", app.ransel.shared.model.Category.FOOD),
        ),
        datePoll = PollDto(
            id = "p", tripId = "t", kind = app.ransel.shared.model.PollKind.DATE, question = "Kapan berangkat?",
            createdByMemberId = "m1", createdByName = "Septian", createdAt = stamp,
            closesAt = kotlin.time.Instant.parse("2026-10-30T10:00:00Z"), status = app.ransel.shared.model.PollStatus.OPEN,
            votedMemberIds = listOf("a", "b", "c"), memberCount = 5,
        ),
        datePollMine = false,
        onOpenPoll = {},
        onOpenItem = {},
    )
}

@Preview
@Composable
private fun UndatedItineraryEmptyPreview() = IrisPreview {
    UndatedItineraryContent(unscheduled = emptyList(), datePoll = null, datePollMine = false, onOpenPoll = {}, onOpenItem = null)
}

/** "Jadwalkan otomatis?": says where the places would go, then saves them and shows progress until done. */
@Composable
internal fun AutoScheduleDialog(plan: AutoPlan, running: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val days = plan.dayNumbers
    val dayText = if (days.size > 1 && days.last() - days.first() == days.size - 1) "${days.first()}–${days.last()}" else days.joinToString(", ")
    val none = plan.count == 0
    ConfirmDialog(
        title = stringResource(Res.string.itinerary_auto_title),
        body = if (none) stringResource(Res.string.itinerary_auto_none) else stringResource(Res.string.itinerary_auto_body, plan.count, dayText),
        confirmLabel = stringResource(Res.string.itinerary_auto_confirm),
        dismissLabel = stringResource(Res.string.action_cancel),
        confirmLoading = running,
        confirmEnabled = !none,
        onConfirm = { if (!none && !running) onConfirm() },
        onDismiss = onDismiss,
        symbol = Symbols.schedule,
        extra = {
            if (plan.leftOver > 0 && !none) {
                Text(
                    stringResource(Res.string.itinerary_auto_left, plan.leftOver),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
internal fun UnscheduledRow(
    item: ItineraryItemDto,
    onOpen: (() -> Unit)?,
    onSchedule: (() -> Unit)?,
    onOpenDetail: (() -> Unit)? = null,
    canEdit: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(IrisShape.md)
            .then(
                if (onOpen != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = if (canEdit) stringResource(Res.string.activity_detail_edit_cd) else null,
                        onClick = onOpen,
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIcon(item.category)
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val ai = item.source == app.ransel.shared.model.ItemSource.AI
                Symbol(
                    if (ai) Symbols.autoAwesome else Symbols.edit,
                    size = 14.dp,
                    filled = ai,
                    tint = if (ai) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val label = stringResource(item.category.itineraryLabel)
                Text(
                    item.durationMin?.let { "$label · ${formatDurationApprox(it)}" } ?: label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (onSchedule != null) {
            // icon only (owner, 27 Oct 2026): the title needs the room; the label is for screen readers
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onSchedule),
                contentAlignment = Alignment.Center,
            ) {
                Symbol(Symbols.eventAvailable, contentDescription = stringResource(Res.string.itinerary_schedule), tint = MaterialTheme.colorScheme.primary)
            }
        }
        // last, at the right edge (owner, 27 Oct 2026)
        if (onOpenDetail != null) ActivityDetailButton(onClick = onOpenDetail)
    }
}

// ── Reorder confirmation ─────────────────────────────────────────────────────

@Composable
private fun ReorderDialog(
    request: PendingReorder,
    onConfirm: (dontAskAgain: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var dontAsk by remember { mutableStateOf(false) }
    ConfirmDialog(
        title = stringResource(Res.string.reorder_title),
        body = stringResource(
            Res.string.reorder_body,
            request.dayNumber,
            request.packedFrom?.let { formatTime(it) }.orEmpty(),
        ),
        confirmLabel = stringResource(Res.string.reorder_confirm),
        dismissLabel = stringResource(Res.string.action_cancel),
        onConfirm = { onConfirm(dontAsk) },
        onDismiss = onDismiss,
        symbol = Symbols.schedule,
        extra = {
            request.changes.forEach { change ->
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CategoryIcon(change.item.category)
                    Text(
                        change.item.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    change.oldStart?.let {
                        Text(
                            formatTime(it),
                            style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.LineThrough),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Symbol(Symbols.arrowForward, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    change.newStart?.let {
                        Text(
                            formatTime(it),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            if (request.unchangedTitles.isNotEmpty()) {
                Text(
                    stringResource(Res.string.reorder_unchanged, joinNames(request.unchangedTitles)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                Modifier.fillMaxWidth().clickable { dontAsk = !dontAsk },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = dontAsk,
                    onCheckedChange = { dontAsk = it },
                    colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                )
                Text(stringResource(Res.string.reorder_dont_ask), style = MaterialTheme.typography.bodyMedium)
            }
        },
    )
}

@Composable
private fun joinNames(names: List<String>): String {
    if (names.size <= 1) return names.firstOrNull().orEmpty()
    val and = stringResource(Res.string.list_and)
    return names.dropLast(1).joinToString(", ") + " $and " + names.last()
}
