package me.travel.journal.application

import me.travel.journal.data.*
import me.travel.journal.modes
import me.travel.journal.platform.*
import me.travel.journal.uid

enum class DayJourneyAvailability { NotStarted, Active, Stale, OtherDay, Missing, Unreadable, Completed, Ended }
data class DayJourneyView(val journey: DayJourney?, val route: DayRoutePreview?, val availability: DayJourneyAvailability, val message: String) {
    val preparationIssue: String? get() = route?.formalInput?.let(::dayJourneyPreparationIssue)
}
data class DayJourneyLeg(val journeyId: String, val tripId: String, val dayId: String, val destination: NavigationStop,
    val mode: String, val transitPreference: String, val prepared: PreparedNavigation)

private fun dayJourneyPreparationIssue(input: NavigationInput): String? {
    val stops = input.orderedStops
    val missingEndpoints = stops.size < 2 || stops.first().locationId.isEmpty() || stops.last().locationId.isEmpty()
    val missingModes = input.legs.size != stops.size - 1 || input.legs.any { it.mode !in modes }
    return when {
        missingEndpoints && missingModes -> "请先设置当天起点、终点及各段交通方式。"
        missingEndpoints -> "请先设置当天的起点和终点。"
        missingModes -> "请先补齐与当前站序对应的每段交通方式。"
        stops.any { it.stopId.isEmpty() } || stops.map { it.stopId }.distinct().size != stops.size ->
            "路线节点标识重复，无法区分当前站，请重新安排。"
        else -> null
    }
}

/** One Model-owned instance. Lock order is workspace -> these actions -> private journey file. */
class DayJourneyActions(
    private val workspaceStore: WorkspaceStore,
    private val routes: DayRouteActions,
    private val store: DayJourneyStore,
) {
    private val lock = Any()
    val workspace = workspaceStore.raw
    val progress = store.state

    fun current(tripId: String, dayId: String?): DayJourneyView = workspaceStore.withSnapshot {
        synchronized(lock) { view(tripId, dayId) }
    }

    /** null replacement ID resumes a matching active queue; restarting/replacing requires the displayed queue ID. */
    fun startDayJourney(tripId: String, dayId: String?, replaceJourneyId: String? = null): MutationResult = workspaceStore.withSnapshot {
        synchronized(lock) {
            val route = routes.prepareDayRoute(tripId, dayId, drivingOverride = false) ?: return@synchronized missing()
            val input = route.formalInput
            dayJourneyPreparationIssue(input)?.let { return@synchronized invalid(it) }
            val previous = store.state.value
            if (replaceJourneyId != null && previous?.id != replaceJourneyId) return@synchronized changed()
            if (previous != null && replaceJourneyId == null) {
                if (previous.tripId == tripId && previous.dayId == dayId && previous.status == JourneyStatus.Active && previous.matchesPlan(input))
                    return@synchronized MutationResult(MutationStatus.unchanged, entityId = previous.id)
                return@synchronized invalid("已有本机导航队列，请明确重新准备后再替换。")
            }
            store.commit(DayJourney(uid(), tripId, route.key.dayId, input))
        }
    }

    /** Read the next destination/current leg only. This does not advance or launch anything. */
    fun nextLeg(tripId: String, dayId: String, journeyId: String, expectedStopId: String): DayJourneyLeg? = workspaceStore.withSnapshot {
        synchronized(lock) {
            val view = view(tripId, dayId)
            val journey = matching(view, journeyId, expectedStopId) ?: return@synchronized null
            val input = view.route!!.formalInput
            val destination = input.orderedStops[journey.targetIndex]
            val leg = input.legs[journey.outcomes.size]
            val prepared = if (leg.transitPreference.isNotEmpty()) PreparedNavigation.Unsupported(
                NavigationLimitation.UnsupportedTransitPreference, NavigationInput(listOf(destination), listOf(leg)))
                else NavigationHandoff.prepareNavigation(destination, leg.mode)
            DayJourneyLeg(journey.id, tripId, dayId, destination, leg.mode, leg.transitPreference, prepared)
        }
    }

    fun markStopVisited(tripId: String, dayId: String, journeyId: String, expectedStopId: String): MutationResult =
        advance(tripId, dayId, journeyId, expectedStopId, JourneyStopOutcome.Visited)

    fun skipStop(tripId: String, dayId: String, journeyId: String, expectedStopId: String): MutationResult =
        advance(tripId, dayId, journeyId, expectedStopId, JourneyStopOutcome.Skipped)

    private fun advance(tripId: String, dayId: String, journeyId: String, expectedStopId: String, outcome: JourneyStopOutcome): MutationResult =
        workspaceStore.withSnapshot {
            synchronized(lock) {
                val current = view(tripId, dayId)
                val journey = matching(current, journeyId, expectedStopId) ?: return@synchronized rejected(current)
                store.commit(journey.advance(expectedStopId, outcome)!!)
            }
        }

    fun endDayJourney(tripId: String, dayId: String, journeyId: String, expectedStopId: String): MutationResult = workspaceStore.withSnapshot {
        synchronized(lock) {
            val current = view(tripId, dayId)
            val journey = current.journey ?: return@synchronized changed()
            if (journey.id != journeyId || journey.tripId != tripId || journey.dayId != dayId) return@synchronized changed()
            if (journey.status != JourneyStatus.Active) return@synchronized MutationResult(MutationStatus.unchanged, entityId = journey.id)
            if (journey.currentStop?.stopId != expectedStopId) return@synchronized changed()
            store.commit(journey.copy(status = JourneyStatus.Ended))
        }
    }

    /** Existing root busy/Agent-stop boundary calls this BEFORE replacement, outside Store locks. Abort if it fails. */
    fun clearForWorkspaceReplacement(): MutationResult = synchronized(lock) { store.commit(null) }

    private fun matching(view: DayJourneyView, journeyId: String, stopId: String): DayJourney? = view.journey?.takeIf {
        view.availability == DayJourneyAvailability.Active && it.id == journeyId && it.currentStop?.stopId == stopId
    }

    private fun view(tripId: String, dayId: String?): DayJourneyView {
        val journey = store.state.value
        val route = routes.prepareDayRoute(tripId, dayId, drivingOverride = false)
        return when {
            route == null -> DayJourneyView(journey, null, DayJourneyAvailability.Missing, "请选择仍存在的具体行程日期。")
            store.readError != null -> DayJourneyView(null, route, DayJourneyAvailability.Unreadable, store.readError!!)
            journey == null -> DayJourneyView(null, route, DayJourneyAvailability.NotStarted, "准备正式路线的逐站队列后开始导航。")
            journey.tripId != tripId || journey.dayId != dayId -> DayJourneyView(journey, route, DayJourneyAvailability.OtherDay, "本机保留着另一天的导航进度，重新准备将替换它。")
            !journey.matchesPlan(route.formalInput) -> DayJourneyView(journey, route, DayJourneyAvailability.Stale, "当天路线已变更，请重新准备队列；旧当前站不会套到新路线。")
            journey.status == JourneyStatus.Completed -> DayJourneyView(journey, route, DayJourneyAvailability.Completed, "当天队列已处理完毕。")
            journey.status == JourneyStatus.Ended -> DayJourneyView(journey, route, DayJourneyAvailability.Ended, "本次导航已结束，已确认的进度保留在本机。")
            else -> DayJourneyView(journey, route, DayJourneyAvailability.Active, "")
        }
    }
    private fun rejected(view: DayJourneyView) = when (view.availability) {
        DayJourneyAvailability.Missing -> missing()
        DayJourneyAvailability.Active -> changed()
        else -> invalid(view.message)
    }
    private fun missing() = MutationResult(MutationStatus.missing_entity, "原行程或日期已不存在，导航未推进。")
    private fun changed() = invalid("当前导航或站点已变化，本次操作未推进。")
    private fun invalid(message: String) = MutationResult(MutationStatus.invalid_input, message)
}
