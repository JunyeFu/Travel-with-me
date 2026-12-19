package me.travel.journal.ui.navigation

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import me.travel.journal.application.DayLegKey
import me.travel.journal.objects
import me.travel.journal.ui.components.WarmRootDestination
import org.json.JSONObject
import java.util.UUID
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.DetailOrigin

/** null is aggregate viewing; empty is unscheduled; a nonempty value is a concrete day ID. */
data class RootSelection(val tripId: String? = null, val dayId: String? = null, val eventId: String? = null,
    val conversationId: String? = null)

enum class JournalScreen(val pageId: String, val needsDay: Boolean = false) {
    Tools("tools"), EventEdit("E04"), EventMap("M02"), Assessment("T05"), Days("manage-days"), NewTrip("A_NEW"),
    TripSettings("A_SETTINGS"), DeleteTrip("delete-trip"), Guide("A_IMPORT"), Services("K10"),
    Share("A_SHARE"), Import("import-core"), History("A_HISTORY"), AssessmentResult("A_RESULT", true),
    DayBoundaries("A_DAY", true), DayArrange("S05", true), DayTransport("A_TRANSPORT", true),
    Itinerary("D_SHOW"), Media("X11"), AssistantSettings("P09"), RenameTrip("A_TEXT"), TripManagement("trip-management"), DefaultNavigation("A_DEFAULTNAV"), ExploreHandoff("C07"),
    DayRoute("A_NAV"), SingleHandoff("A_HANDOFF"), DayJourney("A_DAYNAV"),
    AgentPreview("agent-preview"), AgentExportPreview("A_EXPORT"), DisplaySettings("A_DISPLAY"), ConnectionTest("A_TEST"),
    LibraryImportSource("A_IMPORT_SOURCE"), LibraryManageTrips("A_TRIP_MANAGE")
}

data class JournalRoute(val entryId: Int, val screen: JournalScreen, val sourceRoute: String,
    val sourceRoot: WarmRootDestination, val tripId: String?, val dayId: String?, val eventId: String? = null,
    val conversationId: String? = null, val mediaSessionId: String? = null, val provider: String? = null,
    val returnActivity: ActivityRef? = null, val libraryEntryId: String? = null, val libraryDraftId: String? = null,
    val handoffDestination: String? = null, val handoffMode: String? = null, val libraryConversationId: String? = null,
    val transportLeg: DayLegKey? = null) {
    val isLibrarySettings get() = screen == JournalScreen.TripSettings && sourceRoute == "L06" &&
        sourceRoot == WarmRootDestination.library && dayId == null
}

class JournalNavigation {
    var root by mutableStateOf(WarmRootDestination.trip)
        private set
    var selections by mutableStateOf(WarmRootDestination.entries.associateWith { RootSelection() })
        private set
    var stack by mutableStateOf(emptyList<JournalRoute>())
        private set
    private var nextEntry = 0
    private var instanceId = UUID.randomUUID().toString()
    val selection get() = selections.getValue(root)
    val current get() = stack.lastOrNull()
    fun entryKey(route: JournalRoute): String = "$instanceId:${route.entryId}"
    fun rootEntryKey(destination: WarmRootDestination): String = "$instanceId:root:${destination.name}"

    fun selectRoot(destination: WarmRootDestination) { root = destination }
    fun syncMapTabFromTrip(tripId: String, dayId: String?) {
        if (selections.getValue(WarmRootDestination.map).tripId != tripId) {
            selectMapDay(tripId, dayId)
        }
    }
    fun select(context: RootSelection, destination: WarmRootDestination = root) {
        selections = selections + (destination to context)
    }
    fun selectDay(dayId: String?) { select(selection.copy(dayId = dayId, eventId = null)) }
    fun selectItineraryDay(tripId: String, dayId: String?) {
        val itinerary = selections.getValue(WarmRootDestination.trip)
        if (itinerary.tripId == tripId && itinerary.dayId == dayId) return
        select(itinerary.copy(tripId = tripId, dayId = dayId, eventId = null), WarmRootDestination.trip)
        selectMapDay(tripId, dayId)
    }
    fun selectMapDay(tripId: String, dayId: String?) {
        val map = selections.getValue(WarmRootDestination.map)
        if (map.tripId == tripId && map.dayId == dayId) return
        select(map.copy(tripId = tripId, dayId = dayId, eventId = null), WarmRootDestination.map)
    }
    fun selectRouteDay(dayId: String?) { stack = stack.dropLast(1) + current!!.copy(dayId = dayId, eventId = null, transportLeg = null) }
    fun selectRouteConversation(conversationId: String) {
        stack = stack.dropLast(1) + current!!.copy(conversationId = conversationId)
    }
    fun selectRouteMap(entryId: Int, dayId: String?, eventId: String?) {
        stack = stack.map { if (it.entryId == entryId) it.copy(dayId = dayId, eventId = eventId) else it }
    }
    fun replacePlan(screen: JournalScreen, tripId: String, dayId: String?) {
        stack = stack.dropLast(1) + current!!.copy(screen = screen, tripId = tripId, dayId = dayId, eventId = null, transportLeg = null)
    }
    fun replaceRemovedDay(tripId: String, removedDayId: String, remainingDayId: String) {
        stack = stack.map { route ->
            if (route.tripId == tripId && route.dayId == removedDayId && route.eventId == null)
                route.copy(dayId = remainingDayId, transportLeg = null)
            else route
        }
        selections = selections.mapValues { (_, selected) ->
            if (selected.tripId == tripId && selected.dayId == removedDayId)
                selected.copy(dayId = remainingDayId, eventId = null)
            else selected
        }
    }

    fun open(screen: JournalScreen, tripId: String? = selection.tripId, dayId: String? = selection.dayId,
        eventId: String? = null, conversationId: String? = selection.conversationId, mediaSessionId: String? = null,
        sourceRoute: String = current?.screen?.pageId ?: rootPage(root), provider: String? = null, returnActivity: ActivityRef? = null,
        libraryEntryId: String? = null, libraryDraftId: String? = null, handoffDestination: String? = null, handoffMode: String? = null,
        libraryConversationId: String? = null, transportLeg: DayLegKey? = null): Boolean {
        if ((screen.needsDay && dayId.isNullOrEmpty()) || (screen == JournalScreen.Assessment && dayId == "")) return false
        stack = stack + JournalRoute(nextEntry++, screen, sourceRoute, root, tripId, dayId, eventId, conversationId, mediaSessionId, provider, returnActivity, libraryEntryId, libraryDraftId,
            handoffDestination, handoffMode, libraryConversationId, transportLeg)
        return true
    }
    fun pop(): JournalRoute? {
        val route = current ?: return null
        stack = stack.dropLast(1)
        root = route.sourceRoot
        return route
    }

    /** Reconcile only entity references; no workspace data is retained in the navigation state. */
    fun reconcile(workspace: JSONObject): Boolean {
        val trips = objects(workspace.getJSONArray("trips"))
        val currentTrip = trips.find { it.getString("id") == workspace.optString("activeTripId") }
        val active = currentTrip ?: trips.firstOrNull()
        val beforeSelections = selections
        selections = selections.mapValues { (_, context) ->
            val trip = trips.find { it.getString("id") == context.tripId }
            if (trip == null) context.copy(tripId = active?.getString("id"),
                dayId = active?.getJSONArray("days")?.optJSONObject(0)?.getString("id"), eventId = null)
            else {
                val days = objects(trip.getJSONArray("days"))
                val day = context.dayId
                val validDay = if (!day.isNullOrEmpty() && days.none { it.getString("id") == day })
                    days.firstOrNull()?.getString("id") ?: "" else day
                val eventExists = context.eventId == null ||
                    (days.flatMap { objects(it.getJSONArray("events")) } + objects(trip.getJSONArray("unscheduled")))
                        .any { it.getString("id") == context.eventId }
                context.copy(dayId = validDay, eventId = context.eventId.takeIf { eventExists })
            }
        }
        val beforeStack = stack
        stack = stack.map { route ->
            if (route.isLibrarySettings) route.copy(tripId = currentTrip?.getString("id"))
            else if (route.screen != JournalScreen.Itinerary || route.eventId == null) route else {
                val trip = trips.find { it.getString("id") == route.tripId }
                val actualDay = trip?.getJSONArray("days")?.let(::objects)?.find { day ->
                    objects(day.getJSONArray("events")).any { it.getString("id") == route.eventId }
                }?.getString("id") ?: "".takeIf { trip?.getJSONArray("unscheduled")?.let(::objects)?.any { it.getString("id") == route.eventId } == true }
                if (actualDay == null) route else route.copy(dayId = actualDay)
            }
        }.takeWhile { route ->
            val trip = trips.find { it.getString("id") == route.tripId }
            when {
                route.isLibrarySettings -> true
                route.screen in listOf(JournalScreen.NewTrip, JournalScreen.Guide, JournalScreen.Services, JournalScreen.Import,
                    JournalScreen.Tools, JournalScreen.History, JournalScreen.AssistantSettings, JournalScreen.DefaultNavigation, JournalScreen.ExploreHandoff,
                    JournalScreen.AgentPreview, JournalScreen.AgentExportPreview, JournalScreen.DisplaySettings, JournalScreen.ConnectionTest,
                    JournalScreen.LibraryImportSource, JournalScreen.LibraryManageTrips) -> true
                route.screen == JournalScreen.Share && route.tripId == null -> true
                route.screen == JournalScreen.Media && route.tripId == null -> true
                route.screen == JournalScreen.EventMap && route.tripId == null -> true
                trip == null -> false
                route.eventId != null -> {
                    val day = objects(trip.getJSONArray("days")).find { it.getString("id") == route.dayId }
                    val events = if (route.dayId == "") trip.getJSONArray("unscheduled") else day?.getJSONArray("events")
                    events != null && objects(events).any { it.getString("id") == route.eventId }
                }
                !route.dayId.isNullOrEmpty() -> objects(trip.getJSONArray("days")).any { it.getString("id") == route.dayId }
                route.screen == JournalScreen.DayArrange && route.dayId == null -> true
                else -> !route.screen.needsDay && !(route.screen == JournalScreen.Assessment && route.dayId == "")
            }
        }
        return beforeSelections != selections || beforeStack != stack
    }

    fun save(): Bundle = Bundle().apply {
        putString("instanceId", instanceId)
        putString("root", root.name)
        putInt("nextEntry", nextEntry)
        putBundle("selections", Bundle().apply {
            selections.forEach { (destination, context) -> putBundle(destination.name, context.bundle()) }
        })
        putParcelableArrayList("stack", ArrayList(stack.map { route -> route.context().bundle().apply {
            putInt("entryId", route.entryId); putString("screen", route.screen.name)
            putString("sourceRoute", route.sourceRoute); putString("sourceRoot", route.sourceRoot.name)
            putString("mediaSessionId", route.mediaSessionId)
            putString("provider", route.provider)
            putString("libraryEntryId", route.libraryEntryId); putString("libraryDraftId", route.libraryDraftId)
            putString("libraryConversationId", route.libraryConversationId)
            putString("handoffDestination", route.handoffDestination); putString("handoffMode", route.handoffMode)
            route.transportLeg?.let { leg -> putBundle("transportLeg", Bundle().apply {
                putString("from", leg.from); putString("to", leg.to)
            }) }
            route.returnActivity?.let { ref -> putBundle("returnActivity", Bundle().apply {
                putString("trip", ref.tripId); putString("day", ref.dayId); putString("event", ref.eventId); putString("origin", ref.detailOrigin.name)
            }) }
        } }))
    }

    companion object {
        fun rootPage(root: WarmRootDestination): String = when (root) {
            WarmRootDestination.trip -> "H01"; WarmRootDestination.map -> "M02"
            WarmRootDestination.explore -> "C07"; WarmRootDestination.library -> "L06"
        }
        fun restore(bundle: Bundle) = JournalNavigation().apply {
            bundle.getString("instanceId")?.let { instanceId = it }
            root = WarmRootDestination.valueOf(bundle.getString("root")!!)
            nextEntry = bundle.getInt("nextEntry")
            selections = WarmRootDestination.entries.associateWith { destination ->
                bundle.getBundle("selections")!!.getBundle(destination.name)!!.context()
            }
            @Suppress("DEPRECATION")
            val routes = bundle.getParcelableArrayList<Bundle>("stack")!!
            stack = routes.map { state ->
                val context = state.context()
                JournalRoute(state.getInt("entryId"), JournalScreen.valueOf(state.getString("screen")!!),
                    state.getString("sourceRoute")!!, WarmRootDestination.valueOf(state.getString("sourceRoot")!!),
                    context.tripId, context.dayId, context.eventId, context.conversationId, state.getString("mediaSessionId"), state.getString("provider"),
                    state.getBundle("returnActivity")?.let { ActivityRef(it.getString("trip")!!, it.getString("day")!!, it.getString("event")!!,
                        DetailOrigin.valueOf(it.getString("origin")!!)) }, state.getString("libraryEntryId"), state.getString("libraryDraftId"),
                    state.getString("handoffDestination"), state.getString("handoffMode"), state.getString("libraryConversationId"),
                    state.getBundle("transportLeg")?.let { DayLegKey(it.getString("from")!!, it.getString("to")!!) })
            }
        }
        val saver = Saver<JournalNavigation, Bundle>(save = { it.save() }, restore = ::restore)
    }
}

private fun JournalRoute.context() = RootSelection(tripId, dayId, eventId, conversationId)
private fun RootSelection.bundle() = Bundle().apply {
    putString("tripId", tripId); putString("dayId", dayId); putString("eventId", eventId)
    putString("conversationId", conversationId)
}
private fun Bundle.context() = RootSelection(getString("tripId"), getString("dayId"), getString("eventId"), getString("conversationId"))
