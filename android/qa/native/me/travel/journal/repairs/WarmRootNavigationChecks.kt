package me.travel.journal.repairs

import android.content.Context
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.os.Parcel
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.runBlocking
import me.travel.journal.EventDraft
import me.travel.journal.JournalApplication
import me.travel.journal.JournalDrafts
import me.travel.journal.MainActivity
import me.travel.journal.parse
import me.travel.journal.export
import me.travel.journal.objects
import me.travel.journal.uid
import me.travel.journal.application.BackupPhase
import me.travel.journal.application.DayLegKey
import me.travel.journal.application.DayPlanKey
import me.travel.journal.data.ConversationContext
import me.travel.journal.ui.dayplan.DayPlanDraftModel
import me.travel.journal.ui.explore.chat.ExploreViewModel
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import me.travel.journal.obj
import me.travel.journal.ui.components.WarmRootDestination
import me.travel.journal.ui.navigation.*
import me.travel.journal.ui.itinerary.ActivityRef
import me.travel.journal.ui.itinerary.DetailOrigin
import org.json.JSONArray
import org.json.JSONObject

/** Navigation and draft serialization checks; actual root clicks/scroll/rotation remain UI checks. */
object WarmRootNavigationChecks {
    @JvmStatic fun run(context: Context): JSONArray {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        fun parcel(state: Bundle): Bundle {
            val data = Parcel.obtain()
            try {
                data.writeBundle(state); data.setDataPosition(0)
                return data.readBundle(context.classLoader)!!
            } finally { data.recycle() }
        }
        val event = obj("id" to "event-a", "title" to "原活动", "note" to "原备注", "locationId" to "place-a")
        val trip = obj("id" to "trip-a", "locations" to obj("place-a" to obj("name" to "原地点")),
            "days" to JSONArray().put(obj("id" to "day-a", "events" to JSONArray().put(event)))
                .put(obj("id" to "day-b", "events" to JSONArray())), "unscheduled" to JSONArray())
        val other = obj("id" to "trip-b", "days" to JSONArray().put(obj("id" to "other-day", "events" to JSONArray())), "unscheduled" to JSONArray())
        val workspace = obj("activeTripId" to "trip-a", "trips" to JSONArray().put(trip).put(other))
        val navigation = JournalNavigation()
        navigation.reconcile(workspace)
        check("U02-default-context", navigation.root == WarmRootDestination.trip && navigation.selection == RootSelection("trip-a", "day-a"))
        navigation.select(RootSelection("trip-b", "other-day"), WarmRootDestination.map)
        navigation.select(RootSelection("trip-a", null, conversationId = "conversation-a"), WarmRootDestination.explore)
        navigation.select(RootSelection("trip-b", null), WarmRootDestination.library)
        navigation.selectDay(null)
        val restored = JournalNavigation.restore(parcel(navigation.save()))
        check("U02-four-root-selection-roundtrip", restored.selections == navigation.selections && restored.selection.dayId == null)
        val daySync = JournalNavigation().apply { reconcile(workspace) }
        val mapRoot = WarmRootDestination.map
        val tripRoot = WarmRootDestination.trip
        val mapPoint = RootSelection("trip-a", "day-a", "event-a")
        daySync.select(mapPoint, mapRoot)
        daySync.selectItineraryDay("trip-a", "day-b")
        val moved = daySync.selections.getValue(mapRoot) == RootSelection("trip-a", "day-b")
        daySync.selectRoot(mapRoot)
        daySync.select(mapPoint)
        daySync.selectRoot(tripRoot)
        daySync.selectItineraryDay("trip-a", "day-b")
        daySync.syncMapTabFromTrip("trip-a", "day-b")
        daySync.selectRoot(mapRoot)
        val ordinaryReturn = daySync.selection == mapPoint
        daySync.selectRoot(tripRoot)
        daySync.selectItineraryDay("trip-a", "day-a")
        daySync.selectMapDay("trip-a", "day-a")
        check("U02-h01-changed-day-sync-keeps-same-map-point", moved && ordinaryReturn &&
            daySync.selections.getValue(mapRoot) == mapPoint)
        daySync.selectItineraryDay("trip-a", null)
        val allOnMap = daySync.selections.getValue(mapRoot) == RootSelection("trip-a", null)
        daySync.selectItineraryDay("trip-a", "")
        val unscheduled = JournalNavigation.restore(parcel(daySync.save())).apply { reconcile(workspace) }
        check("U02-h01-map-all-and-unscheduled-stay-distinct", allOnMap &&
            unscheduled.selections.getValue(mapRoot) == RootSelection("trip-a", "") && unscheduled.selection.dayId == "")
        val tripSwitch = JournalNavigation().apply { reconcile(workspace) }
        tripSwitch.select(mapPoint, mapRoot)
        tripSwitch.select(RootSelection("trip-b", "other-day"), tripRoot)
        tripSwitch.syncMapTabFromTrip("trip-b", "other-day")
        tripSwitch.selectRoot(mapRoot)
        val restoredMapTab = JournalNavigation.restore(parcel(tripSwitch.save()))
        check("U02-map-tab-follows-a-different-itinerary-trip", restoredMapTab.root == mapRoot &&
            restoredMapTab.selection == RootSelection("trip-b", "other-day") &&
            restoredMapTab.selections.getValue(tripRoot) == RootSelection("trip-b", "other-day"))
        val afterDeletion = JSONObject(workspace.toString()).apply {
            getJSONArray("trips").getJSONObject(0).getJSONArray("days")
                .getJSONObject(0).put("events", JSONArray())
        }
        val deletedPoint = JournalNavigation().apply {
            reconcile(workspace)
            select(mapPoint, mapRoot)
            reconcile(afterDeletion)
            syncMapTabFromTrip("trip-a", "day-b")
            selectRoot(mapRoot)
        }
        check("U02-map-tab-keeps-day-and-drops-deleted-point", deletedPoint.selection == RootSelection("trip-a", "day-a"))
        restored.selectRoot(WarmRootDestination.map)
        restored.open(JournalScreen.Tools)
        restored.open(JournalScreen.Services)
        check("U02-nested-source", restored.stack[0].sourceRoute == "M02" && restored.current?.sourceRoute == "tools" &&
            restored.current?.sourceRoot == WarmRootDestination.map && restored.current?.tripId == "trip-b")
        val nested = JournalNavigation.restore(parcel(restored.save()))
        nested.pop()
        check("U02-parent-return-roundtrip", nested.current?.screen == JournalScreen.Tools && nested.root == WarmRootDestination.map)
        nested.pop()
        check("U02-return-root-context", nested.current == null && nested.selection == RootSelection("trip-b", "other-day"))
        nested.selectRoot(WarmRootDestination.explore)
        nested.open(JournalScreen.Services)
        check("U02-conversation-id-not-trip-name", nested.current?.conversationId == "conversation-a" && nested.current?.sourceRoute == "C07")

        val libraryChat = JournalNavigation().apply {
            selectRoot(WarmRootDestination.library)
            open(JournalScreen.ExploreHandoff, conversationId = "import-conversation", sourceRoute = "A_ADJUST",
                libraryEntryId = rootEntryKey(WarmRootDestination.library), libraryDraftId = "test-draft",
                libraryConversationId = "import-conversation")
            selectRouteConversation("other-conversation")
        }
        val returnedChat = JournalNavigation.restore(parcel(libraryChat.save())).pop()
        check("UI-71-library-return-binding-survives-history-and-parcel", returnedChat?.conversationId == "other-conversation" &&
            returnedChat.libraryConversationId == "import-conversation" && returnedChat.libraryDraftId == "test-draft" &&
            returnedChat.libraryEntryId == libraryChat.rootEntryKey(WarmRootDestination.library))

        val history = JournalNavigation()
        history.reconcile(workspace)
        history.selectRoot(WarmRootDestination.explore)
        history.select(history.selection.copy(conversationId = "conversation-a"))
        history.open(JournalScreen.History, conversationId = "conversation-a")
        val restoredHistory = JournalNavigation.restore(parcel(history.save()))
        restoredHistory.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        val historyId = restoredHistory.current?.conversationId
        val historySource = restoredHistory.current?.sourceRoute
        restoredHistory.pop()
        check("U02-history-independent-of-trip", historyId == "conversation-a" && historySource == "C07" &&
            restoredHistory.root == WarmRootDestination.explore && restoredHistory.selection.conversationId == "conversation-a")
        val agentPages = JournalNavigation().apply {
            reconcile(workspace); selectRoot(WarmRootDestination.explore)
            open(JournalScreen.AgentPreview, null, null, conversationId = "conversation-a", sourceRoute = "C07")
            open(JournalScreen.DisplaySettings, null, null, conversationId = "conversation-a", sourceRoute = "C07")
            open(JournalScreen.ConnectionTest, null, null, conversationId = "conversation-a", sourceRoute = "C07", provider = "DeepSeek")
        }
        val reopenedAgentPages = JournalNavigation.restore(parcel(agentPages.save())).apply {
            reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        }
        val testOwner = reopenedAgentPages.pop()
        val displayOwner = reopenedAgentPages.pop()
        val previewOwner = reopenedAgentPages.pop()
        check("U02-agent-pages-original-caller", testOwner?.provider == "DeepSeek" &&
            displayOwner?.screen == JournalScreen.DisplaySettings && previewOwner?.screen == JournalScreen.AgentPreview &&
            listOfNotNull(testOwner, displayOwner, previewOwner).all { it.conversationId == "conversation-a" && it.sourceRoute == "C07" && it.tripId == null } &&
            reopenedAgentPages.root == WarmRootDestination.explore && reopenedAgentPages.stack.isEmpty())
        val importChat = JournalNavigation().apply {
            reconcile(workspace); selectRoot(WarmRootDestination.library)
            open(JournalScreen.Guide, null, null, conversationId = null, sourceRoute = "L06")
        }
        val importEntry = importChat.current!!
        val importOwner = importChat.entryKey(importEntry)
        importChat.open(JournalScreen.ExploreHandoff, null, null, conversationId = null, sourceRoute = "A_IMPORT",
            libraryEntryId = importOwner, libraryDraftId = "actual-private-draft")
        val handoffEntry = importChat.current!!.entryId
        importChat.open(JournalScreen.History, null, null, conversationId = "previous-conversation", sourceRoute = "C07")
        importChat.pop(); importChat.selectRouteConversation("chosen-conversation")
        val restoredImportChat = JournalNavigation.restore(parcel(importChat.save()))
        val chatCaller = restoredImportChat.current!!
        restoredImportChat.pop()
        check("U02-import-history-chat-return", chatCaller.entryId == handoffEntry && chatCaller.conversationId == "chosen-conversation" &&
            chatCaller.libraryEntryId == importOwner && chatCaller.libraryDraftId == "actual-private-draft" && chatCaller.sourceRoute == "A_IMPORT" &&
            restoredImportChat.current?.entryId == importEntry.entryId && restoredImportChat.current?.screen == JournalScreen.Guide &&
            restoredImportChat.root == WarmRootDestination.library)
        val media = JournalNavigation().apply {
            reconcile(workspace); selectRoot(WarmRootDestination.library)
            open(JournalScreen.TripSettings, "trip-b", "other-day")
            open(JournalScreen.Media, "trip-b", "other-day", mediaSessionId = "session-b")
        }
        val mediaRestored = JournalNavigation.restore(parcel(media.save()))
        val mediaEntry = mediaRestored.pop()!!
        check("U02-media-session-source-return", mediaEntry.mediaSessionId == "session-b" && mediaEntry.tripId == "trip-b" &&
            mediaEntry.dayId == "other-day" && mediaEntry.sourceRoute == "A_SETTINGS" &&
            mediaRestored.current?.screen == JournalScreen.TripSettings && mediaRestored.root == WarmRootDestination.library)
        val libraryDraft = JournalNavigation().apply {
            selectRoot(WarmRootDestination.library); open(JournalScreen.Guide, tripId = null, dayId = null)
            val owner = entryKey(current!!)
            open(JournalScreen.Media, tripId = null, dayId = null, mediaSessionId = "draft-photo",
                libraryEntryId = owner, libraryDraftId = "draft-b")
        }
        val libraryReturn = JournalNavigation.restore(parcel(libraryDraft.save()))
        libraryReturn.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        val draftPhoto = libraryReturn.pop()!!
        check("U02-library-draft-media-return", draftPhoto.libraryDraftId == "draft-b" &&
            draftPhoto.libraryEntryId == libraryReturn.entryKey(libraryReturn.current!!) && libraryReturn.current?.screen == JournalScreen.Guide &&
            libraryReturn.rootEntryKey(WarmRootDestination.library) == libraryDraft.rootEntryKey(WarmRootDestination.library) &&
            libraryReturn.rootEntryKey(WarmRootDestination.library) != JournalNavigation().rootEntryKey(WarmRootDestination.library))
        val librarySettings = JournalNavigation().apply { reconcile(workspace); selectRoot(WarmRootDestination.library) }
        val libraryOwner = librarySettings.rootEntryKey(WarmRootDestination.library)
        librarySettings.open(JournalScreen.TripSettings, "trip-a", null, sourceRoute = "L06", libraryEntryId = libraryOwner)
        val librarySettingsEntry = librarySettings.current!!.entryId
        librarySettings.open(JournalScreen.LibraryImportSource, null, null, sourceRoute = "A_SETTINGS_LIBRARY",
            libraryEntryId = libraryOwner, libraryDraftId = "draft-b")
        val settingsReturn = JournalNavigation.restore(parcel(librarySettings.save())).apply { reconcile(workspace) }
        val importSource = settingsReturn.pop()
        check("U02-library-settings-import-return", importSource?.screen == JournalScreen.LibraryImportSource &&
            importSource.sourceRoute == "A_SETTINGS_LIBRARY" && importSource.libraryEntryId == libraryOwner && importSource.libraryDraftId == "draft-b" &&
            settingsReturn.current?.entryId == librarySettingsEntry && settingsReturn.current?.sourceRoute == "L06" && settingsReturn.current?.tripId == "trip-a")
        settingsReturn.open(JournalScreen.LibraryManageTrips, null, null, sourceRoute = "A_SETTINGS_LIBRARY", libraryEntryId = libraryOwner)
        settingsReturn.reconcile(obj("activeTripId" to "trip-b", "trips" to JSONArray().put(other)))
        val managementSurvivesDelete = settingsReturn.current?.screen == JournalScreen.LibraryManageTrips &&
            settingsReturn.stack.first().tripId == "trip-b"
        settingsReturn.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        val management = settingsReturn.pop()
        val emptySettings = settingsReturn.pop()
        check("U02-library-settings-manage-delete-return", managementSurvivesDelete && management?.screen == JournalScreen.LibraryManageTrips &&
            emptySettings?.entryId == librarySettingsEntry && emptySettings.tripId == null && emptySettings.libraryEntryId == libraryOwner &&
            settingsReturn.current == null && settingsReturn.root == WarmRootDestination.library)
        val itinerary = JournalNavigation().apply {
            reconcile(workspace); selectRoot(WarmRootDestination.map)
            open(JournalScreen.Itinerary, "trip-a", "day-a", "event-a")
            open(JournalScreen.EventMap, "trip-a", "day-a", "event-a", sourceRoute = "D_SHOW",
                returnActivity = ActivityRef("trip-a", "day-a", "event-a", DetailOrigin.M02))
        }
        val itineraryRestored = JournalNavigation.restore(parcel(itinerary.save()))
        val itineraryMap = itineraryRestored.pop()!!
        val movedWorkspace = JSONObject(workspace.toString())
        val movedDays = movedWorkspace.getJSONArray("trips").getJSONObject(0).getJSONArray("days")
        movedDays.getJSONObject(1).getJSONArray("events").put(movedDays.getJSONObject(0).getJSONArray("events").remove(0))
        itineraryRestored.reconcile(movedWorkspace)
        check("U02-itinerary-map-detail-return", itineraryMap.sourceRoute == "D_SHOW" && itineraryMap.returnActivity == ActivityRef("trip-a", "day-a", "event-a", DetailOrigin.M02) &&
            itineraryRestored.current?.sourceRoute == "M02" && itineraryRestored.current?.eventId == "event-a" &&
            itineraryRestored.current?.tripId == "trip-a" && itineraryRestored.current?.dayId == "day-b")
        val providerRoute = JournalNavigation().apply { selectRoot(WarmRootDestination.map)
            open(JournalScreen.Services, tripId = null, dayId = null, provider = "AMapSdk") }
        val providerRestored = JournalNavigation.restore(parcel(providerRoute.save()))
        providerRestored.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        check("U02-services-provider-roundtrip", providerRestored.current?.provider == "AMapSdk" &&
            providerRestored.current?.sourceRoute == "M02" && providerRestored.current?.tripId == null)
        val dayRoute = JournalNavigation().apply {
            reconcile(workspace); select(RootSelection("trip-b", "other-day"), WarmRootDestination.map); selectRoot(WarmRootDestination.map)
            open(JournalScreen.EventMap, "trip-b", "other-day")
            open(JournalScreen.DayRoute, "trip-b", "other-day")
        }
        val panelId = dayRoute.current!!.entryId
        dayRoute.open(JournalScreen.DayArrange, "trip-b", "other-day")
        val arrangeSource = dayRoute.current?.sourceRoute
        dayRoute.pop()
        dayRoute.open(JournalScreen.SingleHandoff, "trip-b", "other-day", handoffDestination = "终点乙", handoffMode = "walking")
        val restoredDayRoute = JournalNavigation.restore(parcel(dayRoute.save()))
        val missingApp = restoredDayRoute.pop()!!
        val samePanel = restoredDayRoute.current
        restoredDayRoute.pop()
        check("U02-day-route-panel-return", arrangeSource == "A_NAV" && samePanel?.entryId == panelId &&
            samePanel.sourceRoute == "M02" && samePanel.tripId == "trip-b" && samePanel.dayId == "other-day" &&
            missingApp.handoffDestination == "终点乙" && missingApp.handoffMode == "walking" &&
            restoredDayRoute.current?.screen == JournalScreen.EventMap && restoredDayRoute.selection == RootSelection("trip-b", "other-day"))
        val allRoute = JournalNavigation().apply {
            reconcile(workspace); selectRoot(WarmRootDestination.map); selectDay(null); open(JournalScreen.DayRoute)
        }
        val restoredAllRoute = JournalNavigation.restore(parcel(allRoute.save()))
        restoredAllRoute.reconcile(workspace)
        check("U02-day-route-all-keeps-null", restoredAllRoute.current?.screen == JournalScreen.DayRoute &&
            restoredAllRoute.current?.dayId == null && restoredAllRoute.selection.dayId == null)
        val journeyNavigation = JournalNavigation().apply {
            reconcile(workspace); select(RootSelection("trip-b", "other-day"), WarmRootDestination.map); selectRoot(WarmRootDestination.map)
            open(JournalScreen.DayRoute, "trip-b", "other-day")
            open(JournalScreen.DayJourney, "trip-b", "other-day", sourceRoute = "M02")
        }
        val journeyEntry = journeyNavigation.current!!.entryId
        journeyNavigation.open(JournalScreen.DayArrange, "trip-b", "other-day")
        val journeyArrangeSource = journeyNavigation.current?.sourceRoute
        journeyNavigation.pop()
        journeyNavigation.open(JournalScreen.SingleHandoff, "trip-b", "other-day", handoffDestination = "当前站乙", handoffMode = "riding")
        val restoredJourney = JournalNavigation.restore(parcel(journeyNavigation.save()))
        restoredJourney.pop()
        val sameJourney = restoredJourney.current
        restoredJourney.pop()
        check("U02-day-journey-return-context", journeyArrangeSource == "A_DAYNAV" && sameJourney?.entryId == journeyEntry &&
            sameJourney.tripId == "trip-b" && sameJourney.dayId == "other-day" && sameJourney.sourceRoute == "M02" &&
            restoredJourney.current?.screen == JournalScreen.DayRoute && restoredJourney.selection == RootSelection("trip-b", "other-day"))

        val emptyExport = JournalNavigation()
        emptyExport.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        emptyExport.selectRoot(WarmRootDestination.library)
        emptyExport.open(JournalScreen.Tools)
        emptyExport.open(JournalScreen.Share)
        val exportRoute = JournalNavigation.restore(parcel(emptyExport.save()))
        exportRoute.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        val globalExport = exportRoute.current
        exportRoute.pop()
        check("U02-empty-workspace-export-return", globalExport?.screen == JournalScreen.Share && globalExport.tripId == null &&
            globalExport.dayId == null && globalExport.sourceRoute == "tools" && exportRoute.current?.screen == JournalScreen.Tools &&
            exportRoute.root == WarmRootDestination.library)
        val sameExport = JournalNavigation.restore(parcel(emptyExport.save()))
        val newExport = JournalNavigation().apply { open(JournalScreen.Tools); open(JournalScreen.Share) }
        check("U02-artifact-entry-recreation-isolation", emptyExport.entryKey(emptyExport.current!!) == sameExport.entryKey(sameExport.current!!) &&
            emptyExport.current?.entryId == newExport.current?.entryId && emptyExport.entryKey(emptyExport.current!!) != newExport.entryKey(newExport.current!!))

        val aggregate = JournalNavigation()
        aggregate.reconcile(workspace); aggregate.selectDay(null)
        val resultRejected = !aggregate.open(JournalScreen.AssessmentResult)
        val allOverview = aggregate.open(JournalScreen.Assessment)
        aggregate.pop()
        check("U02-all-cannot-evaluate", resultRejected && allOverview && aggregate.stack.isEmpty() && aggregate.selection.dayId == null)
        aggregate.selectDay("")
        check("U02-unscheduled-cannot-evaluate", !aggregate.open(JournalScreen.AssessmentResult) && !aggregate.open(JournalScreen.Assessment) &&
            aggregate.stack.isEmpty() && aggregate.selection.dayId == "")
        aggregate.selectDay("day-b")
        check("U02-concrete-assessment-id", aggregate.open(JournalScreen.AssessmentResult) && aggregate.current?.dayId == "day-b")
        val resultEntry = aggregate.current
        val recoveryLeg = DayLegKey("start", "first-activity")
        aggregate.open(JournalScreen.DayTransport, "trip-a", "day-b", transportLeg = recoveryLeg)
        val recovery = JournalNavigation.restore(parcel(aggregate.save())).apply { reconcile(workspace) }
        val recoveredTransport = recovery.pop()
        check("UI-93-recovery-keeps-exact-leg-and-result-caller", recoveredTransport?.screen == JournalScreen.DayTransport &&
            recoveredTransport.transportLeg == recoveryLeg && recoveredTransport.sourceRoute == "A_RESULT" &&
            recoveredTransport.tripId == "trip-a" && recoveredTransport.dayId == "day-b" && recovery.current == resultEntry)
        val overview = JournalNavigation().apply { reconcile(workspace); selectDay(null); open(JournalScreen.Assessment) }
        val overviewId = overview.current!!.entryId
        overview.selectRouteDay("day-b")
        overview.open(JournalScreen.AssessmentResult, "trip-a", "day-b")
        val resultSource = overview.current?.sourceRoute
        val overviewReturn = JournalNavigation.restore(parcel(overview.save())).apply { pop() }
        overviewReturn.open(JournalScreen.DayBoundaries, "trip-a", "day-b")
        val boundarySource = overviewReturn.current?.sourceRoute
        overviewReturn.pop()
        overviewReturn.replacePlan(JournalScreen.DayArrange, "trip-a", "day-b")
        val arrangeKeepsHost = overviewReturn.current?.entryId == overviewId && overviewReturn.stack.size == 1
        overviewReturn.replacePlan(JournalScreen.Assessment, "trip-a", "day-b")
        overviewReturn.open(JournalScreen.AssessmentResult, "trip-a", "day-b")
        val arrangedResultSource = overviewReturn.current?.sourceRoute
        overviewReturn.pop()
        val concreteReturn = overviewReturn.current?.entryId == overviewId && overviewReturn.current?.dayId == "day-b"
        overviewReturn.replacePlan(JournalScreen.DayTransport, "trip-a", "day-b")
        overviewReturn.replacePlan(JournalScreen.Assessment, "trip-a", null)
        val selectedAll = JournalNavigation.restore(parcel(overviewReturn.save())).apply { reconcile(workspace) }
        check("U02-overview-result-day-return", resultSource == "T05" && boundarySource == "T05" &&
            arrangeKeepsHost && arrangedResultSource == "T05" && concreteReturn &&
            selectedAll.current?.entryId == overviewId && selectedAll.current?.screen == JournalScreen.Assessment && selectedAll.current?.dayId == null &&
            selectedAll.selection.dayId == null && selectedAll.stack.size == 1)

        val removedEvent = JournalNavigation()
        removedEvent.reconcile(workspace)
        removedEvent.open(JournalScreen.EventEdit, "trip-a", "day-a", "event-a")
        removedEvent.open(JournalScreen.EventMap, "trip-a", "day-a", "event-a")
        val childMap = JournalNavigation.restore(parcel(removedEvent.save()))
        val mapSource = childMap.current?.sourceRoute
        childMap.pop()
        check("U02-child-map-return-context", mapSource == "E04" && childMap.current?.screen == JournalScreen.EventEdit &&
            childMap.current?.tripId == "trip-a" && childMap.current?.dayId == "day-a" && childMap.current?.eventId == "event-a")
        removedEvent.pop()
        val withoutEvent = JSONObject(workspace.toString())
        withoutEvent.getJSONArray("trips").getJSONObject(0).getJSONArray("days").getJSONObject(0).put("events", JSONArray())
        removedEvent.reconcile(withoutEvent)
        check("U02-deleted-event-closes-target", removedEvent.stack.isEmpty() && removedEvent.selection.tripId == "trip-a")
        val withoutDay = JSONObject(workspace.toString())
        withoutDay.getJSONArray("trips").getJSONObject(0).getJSONArray("days").remove(1)
        aggregate.reconcile(withoutDay)
        check("U02-deleted-day-valid-context", aggregate.stack.isEmpty() && aggregate.selection.dayId == "day-a")
        nested.reconcile(obj("activeTripId" to JSONObject.NULL, "trips" to JSONArray()))
        check("U02-empty-workspace-valid-context", nested.selections.values.all { it.tripId == null } &&
            nested.selection.conversationId == "conversation-a" &&
            nested.stack.all { it.screen == JournalScreen.Services })

        val draft = EventDraft(trip, event, "day-a")
        draft.note = "草稿备注"; draft.destinationDayId = "day-b"
        draft.selected = obj("id" to "selected-place", "name" to "选择结果")
        val reopened = EventDraft.restore(parcel(draft.snapshot()))
        event.put("title", "另一个入口改名")
        val patch = reopened.fields(null, null, null)
        check("U02-event-draft-roundtrip-patch", reopened.note == "草稿备注" && reopened.destinationDayId == "day-b" &&
            reopened.sourceDayId == "day-a" && reopened.selected?.getString("id") == "selected-place" &&
            reopened.originalLocation?.getString("name") == "原地点" && patch.getString("note") == "草稿备注" && !patch.has("title"))
        val drafts = JournalDrafts(SavedStateHandle())
        drafts.edit(trip, null, "day-a").note = "第一天的新活动草稿"
        check("U02-new-event-day-isolation", drafts.edit(trip, null, "day-b").let { it.sourceDayId == "day-b" && it.note.isEmpty() })
        return results
    }

    /** Opt-in chain: the real Library seed and all following clicks share one live Instrumentation. */
    @JvmStatic fun runLibraryUi(instrumentation: Instrumentation): JSONArray = runBlocking {
        val ui = RootUi(instrumentation)
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        val results = JSONArray()
        var evidence: File? = null
        try {
            val seed = WarmExploreChecks.prepareLibraryUi(instrumentation)
            kotlin.check((0 until seed.length()).all { seed.getJSONObject(it).getBoolean("passed") })
            evidence = File(seed.getJSONObject(seed.length() - 1).getString("evidenceDirectory"))
            val activity = requireNotNull(monitor.lastActivity) as ComponentActivity
            val graph = (instrumentation.targetContext.applicationContext as JournalApplication).journalModel
            val library = ui.main { ViewModelProvider(activity)[ImportViewModel::class.java] }
            val before = ui.main { library.state }
            val core = graph.workspace.raw.value
            val originalDraft = requireNotNull(before.draftJson)
            ui.tap("继续对话")
            ui.tap("会话历史")
            val previousId = graph.conversations.state.value?.currentId
            ui.tap("新建会话")
            ui.await { graph.conversations.state.value?.currentId != previousId && ui.visible("输入消息") }
            val id = requireNotNull(graph.conversations.state.value?.currentId)
            val explore = ui.main { ViewModelProvider(activity)["warm-explore-chat", ExploreViewModel::class.java] }
            ui.await { ui.main { explore.state.conversationId == id && explore.state.ready } }
            results.put(obj("id" to "U02-ui-import-history-opens-actual-chat", "passed" to
                (graph.conversations.state.value!!.conversations.first { it.id == id }.target == null &&
                    graph.conversations.state.value!!.conversations.first { it.id == id }.runs.isEmpty()), "conversationId" to id))
            ui.setInput("QA_U02_HANDOFF_INPUT")
            ui.await { ui.main { explore.state.input == "QA_U02_HANDOFF_INPUT" } }
            ui.tap("工作目标")
            ui.tap("全局任务")
            val targetClick = ui.tap("应用") {
                graph.conversations.state.value?.conversations?.firstOrNull { it.id == id }?.target == ConversationContext.Global
            }
            ui.tap("添加内容")
            ui.tap("照片")
            ui.await { graph.agent.systemRequests.value.any { it.conversationId == id } }
            ui.tap("选择照片")
            ui.tap("从系统选择照片")
            ui.await {
                val pkg = instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString().orEmpty()
                pkg.contains("providers.media") || pkg.contains("documentsui")
            }
            ui.back()
            ui.await { ui.visible("输入消息") && graph.agent.systemRequests.value.none { it.conversationId == id } }
            results.put(obj("id" to "U02-ui-import-chat-native-cancel-returns-caller", "passed" to
                ui.main { explore.state.conversationId == id && explore.state.input == "QA_U02_HANDOFF_INPUT" && explore.state.host == null },
                "targetApplyClick" to targetClick))
            ui.tap("返回")
            ui.await { ui.main { library.state.stage == LibraryStage.adjust && !library.state.handoffPending } }
            ui.reveal("草稿封面验收输入")
            results.put(obj("id" to "U02-ui-chat-back-original-import-draft", "passed" to ui.main {
                library.state.entryId == before.entryId && library.state.sourceRoute == before.sourceRoute &&
                    library.state.draftJson == originalDraft && library.state.guide == before.guide && ui.visible("草稿封面验收输入")
            }, "entryId" to before.entryId, "draftId" to JSONObject(originalDraft).getString("id")))
            results.put(obj("id" to "U02-ui-handoff-keeps-formal-core", "passed" to (graph.workspace.raw.value == core)))
            results
        } finally {
            instrumentation.removeMonitor(monitor)
            evidence?.let { directory ->
                File(directory, "root-library-ui-results.json").writeText(results.toString(2), Charsets.UTF_8)
                File(directory, "root-library-ui-last-click.json").writeText(ui.lastClick.toString(2), Charsets.UTF_8)
            }
        }
    }

    /** Real App restore UI, the existing Backup IO hook, and an actual Activity rotation; no production hooks. */
    @JvmStatic fun runReplacementUi(instrumentation: Instrumentation): JSONArray {
        val ui = RootUi(instrumentation)
        val context = instrumentation.targetContext
        val application = context.applicationContext as JournalApplication
        ui.await { application.startupRecovery.value?.ready == true }
        val graph = application.journalModel
        kotlin.check(graph.backup.phase.value == BackupPhase.idle && graph.agent.systemRequests.value.isEmpty())
        val evidence = File(context.filesDir, "qa-u02-replacement-ui-${uid()}").apply { kotlin.check(mkdirs()) }
        // Preserve only affected user-data files. Credentials, preferences, profiles and source media are untouched.
        listOf("workspace.json", "restore.json", "presentation.json", "day-journey.json", "full-backup/restore-point.zip").forEach { name ->
            val source = File(context.filesDir, name)
            if (source.isFile) File(evidence, "original/$name").also { it.parentFile!!.mkdirs(); source.copyTo(it) }
        }
        val before = context.assets.open("beijing.json").bufferedReader().use { parse(it.readText()) }
        val trip = before.getJSONArray("trips").getJSONObject(0)
        val day = trip.getJSONArray("days").getJSONObject(0)
        val secondDay = trip.getJSONArray("days").getJSONObject(1)
        val sourceEvents = objects(secondDay.getJSONArray("events"))
        repeat(10) { index ->
            day.getJSONArray("events").put(JSONObject(sourceEvents[index % sourceEvents.size].toString()).apply {
                put("id", uid()); put("title", "QA滚动活动${index + 1} · ${getString("title")}")
            })
        }
        trip.put("days", JSONArray().put(day).put(secondDay)); trip.put("title", "QA_U02_BEFORE")
        before.put("trips", JSONArray().put(trip)); before.put("activeTripId", trip.getString("id"))
        val event = day.getJSONArray("events").getJSONObject(0)
        event.put("title", "QA_U02_EVENT_BEFORE")
        val after = JSONObject(before.toString())
        after.getJSONArray("trips").getJSONObject(0).put("title", "QA_U02_AFTER")
            .getJSONArray("days").getJSONObject(0).getJSONArray("events").getJSONObject(0).put("title", "QA_U02_EVENT_AFTER")
        kotlin.check(graph.actions.replaceWorkspace(after, false).accepted)
        val archive = File(evidence, "synthetic-after.zip")
        archive.outputStream().use(graph.backup::exportFullBackup)
        kotlin.check(graph.actions.replaceWorkspace(before, false).accepted)
        val baseline = graph.workspace.raw.value
        File(evidence, "baseline-core.json").writeText(baseline, Charsets.UTF_8)
        val point = File(context.filesDir, "full-backup/restore-point.zip").apply { parentFile!!.mkdirs() }
        fun installPoint() { archive.copyTo(point, overwrite = true) }
        installPoint()
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        val release = CountDownLatch(1)
        val writes = AtomicInteger()
        val results = JSONArray()
        var currentActivity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as ComponentActivity
        val originalOrientation = currentActivity.requestedOrientation
        val plan = ui.main { ViewModelProvider(currentActivity)[DayPlanDraftModel::class.java] }
        fun openPortal() {
            ui.tap("行程库")
            val library = ui.main { ViewModelProvider(currentActivity)[ImportViewModel::class.java] }
            ui.await { ui.main { library.state.entryId.isNotBlank() && !library.state.busy } }
            when (ui.main { library.state.stage }) {
                LibraryStage.library -> ui.tap("导入行程")
                LibraryStage.adjust -> ui.tap("返回")
                LibraryStage.import_trip -> Unit
                else -> error("Unexpected Library stage in replacement UI")
            }
            ui.tap("完整备份与恢复")
            ui.tap("查看上次恢复前的数据")
            ui.reveal("QA_U02_AFTER")
        }
        fun verifyDirty(): Boolean {
            ui.tap("行程")
            ui.tap("时间评估")
            ui.reveal("有未保存的安排")
            val dirty = ui.main { plan.hasEdits() }
            kotlin.check(dirty)
            ui.tap("返回")
            return dirty
        }
        try {
            ui.reveal("QA_U02_BEFORE")
            ui.tap("时间评估")
            ui.await { ui.main { plan.snapshot?.key == DayPlanKey(trip.getString("id"), day.getString("id")) } }
            ui.main { plan.visit(event.getString("id"), "min", "77") }
            ui.reveal("有未保存的安排")
            ui.tap("返回")
            openPortal(); ui.tap("取消"); ui.tap("返回")
            ui.await { !graph.replacements.state.value.busy }
            val cancelKeptDraft = verifyDirty()
            results.put(obj("id" to "U02-ui-restore-cancel-keeps-source", "passed" to (graph.workspace.raw.value == baseline && cancelKeptDraft)))

            graph.backup.afterCoreWriteForCheck = { writes.incrementAndGet(); throw IOException("controlled U02 restore failure") }
            openPortal(); ui.tap("确认替换")
            ui.await { graph.backup.phase.value == BackupPhase.idle && graph.backup.result.value?.restored == false }
            graph.backup.afterCoreWriteForCheck = null
            ui.tap("返回"); ui.await { !graph.replacements.state.value.busy }
            val failureKeptDraft = verifyDirty()
            val failedCore = graph.workspace.raw.value
            File(evidence, "failure-core.json").writeText(failedCore, Charsets.UTF_8)
            // Compare the original envelopes directly: parse() can normalize activeTripId.
            val beforeEnvelope = JSONObject(baseline)
            val afterEnvelope = JSONObject(failedCore)
            val beforeExportedAt = beforeEnvelope.getString("exportedAt")
            val afterExportedAt = afterEnvelope.getString("exportedAt")
            val failureKeptWorkspace = beforeEnvelope.getJSONObject("workspace").toString() ==
                afterEnvelope.getJSONObject("workspace").toString()
            beforeEnvelope.remove("exportedAt"); afterEnvelope.remove("exportedAt")
            val failureKeptData = beforeEnvelope.toString() == afterEnvelope.toString()
            results.put(obj("id" to "U02-ui-restore-failure-keeps-source", "passed" to
                (writes.get() == 1 && failureKeptData && failureKeptDraft),
                "coreWrites" to writes.get(), "rawEqual" to (failedCore == baseline),
                "workspaceEqual" to failureKeptWorkspace, "dirty" to failureKeptDraft,
                "envelopeEqualExceptExportedAt" to failureKeptData,
                "beforeExportedAt" to beforeExportedAt, "afterExportedAt" to afterExportedAt))

            ui.tap("时间评估")
            ui.await { ui.main { plan.snapshot?.key == DayPlanKey(trip.getString("id"), day.getString("id")) } }
            ui.main { plan.visit(event.getString("id"), "min", "78") }
            ui.reveal("有未保存的安排")
            val dirtyBeforeSuccess = ui.main { plan.hasEdits() }
            kotlin.check(dirtyBeforeSuccess)
            ui.tap("返回")
            installPoint(); writes.set(0)
            val entered = CountDownLatch(1)
            graph.backup.afterCoreWriteForCheck = {
                writes.incrementAndGet(); entered.countDown()
                if (!release.await(20, TimeUnit.SECONDS)) throw IOException("U02 rotation did not release restore IO")
            }
            val completion = graph.replacements.state.value.completionId
            openPortal(); ui.tap("确认替换")
            kotlin.check(entered.await(8, TimeUnit.SECONDS)) { "Actual restore did not reach core-write hook" }
            val old = currentActivity
            val rotation = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
            try {
                ui.main { old.requestedOrientation = if (old.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
                    ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
                currentActivity = requireNotNull(rotation.waitForActivityWithTimeout(6_000)) as ComponentActivity
                kotlin.check(currentActivity !== old && currentActivity.application === application)
            } finally { instrumentation.removeMonitor(rotation) }
            ui.reveal("正在恢复")
            ui.screenshot(File(evidence, "during-io-rotation.png"))
            release.countDown()
            ui.await { graph.backup.phase.value == BackupPhase.idle && graph.backup.result.value?.restored == true }
            graph.backup.afterCoreWriteForCheck = null
            ui.tap("返回行程")
            ui.await { !graph.replacements.state.value.busy && graph.replacements.state.value.completionId == completion + 1 }
            currentActivity = (monitor.lastActivity as? ComponentActivity) ?: currentActivity
            ui.reveal("QA_U02_AFTER")
            val currentPlan = ui.main { ViewModelProvider(currentActivity)[DayPlanDraftModel::class.java] }
            ui.tap("时间评估")
            ui.await { ui.main { currentPlan.snapshot?.key == DayPlanKey(trip.getString("id"), day.getString("id")) } }
            results.put(obj("id" to "U02-ui-same-id-restore-rotation-clears-old-ui-once", "passed" to
                (dirtyBeforeSuccess && writes.get() == 1 && ui.main { !currentPlan.hasEdits() } && !ui.visible("有未保存的安排") &&
                    graph.workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("title") == "QA_U02_AFTER"),
                "completionDelta" to (graph.replacements.state.value.completionId - completion), "coreWrites" to writes.get(),
                "dirtyBeforeSuccess" to dirtyBeforeSuccess, "dirtyAfterSuccess" to ui.main { currentPlan.hasEdits() },
                "tripId" to trip.getString("id"), "firstDayId" to day.getString("id"),
                "secondDayId" to secondDay.getString("id"), "firstDayEventCount" to day.getJSONArray("events").length(),
                "evidenceDirectory" to evidence.absolutePath, "syntheticOnly" to true))
            return results
        } finally {
            release.countDown(); graph.backup.afterCoreWriteForCheck = null
            ui.main { currentActivity.requestedOrientation = originalOrientation }
            instrumentation.removeMonitor(monitor)
            File(evidence, "results.json").writeText(results.toString(2), Charsets.UTF_8)
        }
    }

    private class RootUi(val instrumentation: Instrumentation) {
        private val packageName = instrumentation.targetContext.packageName
        var lastClick = JSONObject(); private set
        fun <T> main(action: () -> T): T = AtomicReference<T>().also { value -> instrumentation.runOnMainSync { value.set(action()) } }.get()
        fun nodes(): List<AccessibilityNodeInfo> {
            val root = instrumentation.uiAutomation.rootInActiveWindow ?: return emptyList()
            if (root.packageName?.toString() != packageName) return emptyList()
            val values = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) { if (node.refresh()) { values += node; for (i in 0 until node.childCount) node.getChild(i)?.let(::visit) } }
            visit(root); return values
        }
        fun visible(label: String) = nodes().any { it.isVisibleToUser && (it.text?.toString() == label || it.contentDescription?.toString() == label || it.hintText?.toString() == label) }
        fun await(condition: () -> Boolean) {
            val deadline = SystemClock.uptimeMillis() + 10_000
            while (!condition()) {
                kotlin.check(SystemClock.uptimeMillis() < deadline) { "Root UI state not reached; visible=" + nodes().filter { it.isVisibleToUser }.mapNotNull { it.text?.toString() }.joinToString(" | ").take(1200) }
                SystemClock.sleep(30)
            }
        }
        fun reveal(label: String): AccessibilityNodeInfo {
            repeat(14) {
                val target = nodes().firstOrNull { it.text?.toString() == label || it.contentDescription?.toString() == label || it.hintText?.toString() == label }
                if (target != null) {
                    target.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                    if (target.refresh() && target.isVisibleToUser) return target
                }
                nodes().filter { it.isScrollable && !it.isEditable && it.isVisibleToUser }.maxByOrNull {
                    val box = Rect().also(it::getBoundsInScreen); box.width().toLong() * box.height()
                }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                instrumentation.waitForIdleSync(); SystemClock.sleep(80)
            }
            error("Root UI control not visible: $label")
        }
        fun tap(label: String, postcondition: (() -> Boolean)? = null): JSONObject {
            reveal(label)
            lastClick = obj("label" to label)
            var node: AccessibilityNodeInfo? = null
            await {
                var candidate = nodes().firstOrNull { it.isVisibleToUser &&
                    (it.text?.toString() == label || it.contentDescription?.toString() == label || it.hintText?.toString() == label) }
                while (candidate != null && !candidate.isClickable) candidate = candidate.parent
                node = candidate
                candidate?.let {
                    lastClick.put("enabled", it.isEnabled).put("clickable", it.isClickable)
                        .put("actions", JSONArray(it.actionList.map { action -> action.id }))
                        .put("bounds", Rect().also(it::getBoundsInScreen).toShortString())
                }
                candidate != null && candidate.refresh() && candidate.isEnabled && candidate.isVisibleToUser
            }
            val dispatched = requireNotNull(node).performAction(AccessibilityNodeInfo.ACTION_CLICK)
            lastClick.put("dispatched", dispatched)
            instrumentation.waitForIdleSync()
            if (postcondition != null) { await(postcondition); lastClick.put("postconditionVerified", true) }
            else kotlin.check(dispatched) { "Root UI click failed: $lastClick" }
            return lastClick
        }
        fun setInput(value: String) {
            val input = nodes().first { it.isVisibleToUser && it.isEditable && it.isEnabled }
            kotlin.check(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
            }))
            instrumentation.waitForIdleSync()
        }
        fun back() { instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK); instrumentation.waitForIdleSync() }
        fun screenshot(file: File) { instrumentation.uiAutomation.takeScreenshot()?.let { image -> file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }; image.recycle() } }
    }
}
