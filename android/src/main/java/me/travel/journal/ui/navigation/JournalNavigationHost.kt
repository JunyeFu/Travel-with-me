package me.travel.journal.ui.navigation

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException
import me.travel.journal.*
import me.travel.journal.data.AmapSdkConsent
import me.travel.journal.data.ConversationRunState
import me.travel.journal.data.MutationResult
import me.travel.journal.data.MutationStatus
import me.travel.journal.ui.components.*
import me.travel.journal.ui.explore.history.ConversationHistoryScreen
import me.travel.journal.ui.explore.chat.*
import me.travel.journal.agent.*
import me.travel.journal.application.ArtifactRef
import me.travel.journal.ui.export.ArtifactPage
import me.travel.journal.ui.export.ExistingArtifactPreviewPage
import me.travel.journal.ui.export.invalidateArtifactEntry
import me.travel.journal.ui.dayplan.DayPlanPage
import me.travel.journal.ui.dayplan.DayPlanPageKind
import me.travel.journal.ui.dayplan.DayPlanOverviewHost
import me.travel.journal.ui.assessment.AssessmentResultPage
import me.travel.journal.ui.assessment.AssessmentSummary
import me.travel.journal.application.DayPlanService
import me.travel.journal.application.MediaTarget
import me.travel.journal.application.MediaApplyResult
import me.travel.journal.ui.media.MediaPage
import me.travel.journal.ui.media.MediaPreviewLabels
import me.travel.journal.ui.itinerary.*
import me.travel.journal.ui.settings.*
import me.travel.journal.ui.map.MapPage
import me.travel.journal.ui.map.revokeAmapSdkAuthorization
import me.travel.journal.ui.map.sdkPrivacy
import me.travel.journal.ui.map.AmapSdkView
import me.travel.journal.ui.map.DefaultNavigationPage
import me.travel.journal.ui.map.SingleHandoffPage
import me.travel.journal.ui.dayroute.DayRoutePage
import me.travel.journal.ui.dayjourney.DayJourneyPage
import me.travel.journal.application.MapSelection
import me.travel.journal.data.Provider
import me.travel.journal.ui.library.LibraryPage
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import me.travel.journal.ui.library.GuideState
import me.travel.journal.ui.library.LibraryActionRow
import me.travel.journal.ui.library.LibraryIcons
import me.travel.journal.ui.library.TripDeletion
import me.travel.journal.ui.theme.LocalDisplayPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private fun JournalScreen.libraryStage(): LibraryStage? = when (this) {
    JournalScreen.NewTrip -> LibraryStage.new_trip
    JournalScreen.Guide -> LibraryStage.import_trip
    JournalScreen.LibraryImportSource -> LibraryStage.import_source
    JournalScreen.LibraryManageTrips -> LibraryStage.manage_trips
    else -> null
}

private val JournalScreen.usesArtifactEntry get() = this == JournalScreen.Share || this == JournalScreen.AgentExportPreview
private val JournalScreen.isAgentPreview get() = this == JournalScreen.AgentPreview || this == JournalScreen.AgentExportPreview

@Composable
fun JournalNavigationHost(ctx: ComponentActivity, model: JournalModel, drafts: JournalDrafts,
    openBackup: () -> Unit, coreImportRequested: Boolean, importPickerOpened: () -> Unit,
    artifactEntryChanged: (String?) -> Unit, mediaSessionChanged: (String?) -> Unit,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult, workspaceBusy: Boolean,
    openAgentBackup: (AgentSystemRequest) -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    Box(Modifier.fillMaxSize()) {
        JournalNavigationContent(ctx, model, drafts, openBackup, coreImportRequested, importPickerOpened,
            artifactEntryChanged, mediaSessionChanged, replaceCore, workspaceBusy, openAgentBackup, snackbar)
        SnackbarHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).systemBarsPadding())
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun JournalNavigationContent(ctx: ComponentActivity, model: JournalModel, drafts: JournalDrafts,
    openBackup: () -> Unit, coreImportRequested: Boolean, importPickerOpened: () -> Unit,
    artifactEntryChanged: (String?) -> Unit, mediaSessionChanged: (String?) -> Unit,
    replaceCore: suspend (JSONObject, Boolean) -> MutationResult, workspaceBusy: Boolean,
    openAgentBackup: (AgentSystemRequest) -> Unit, rootSnackbar: SnackbarHostState) {
    val store = model.workspace
    val actions = model.actions
    val raw by store.raw.collectAsStateWithLifecycle()
    val archive by model.conversations.state.collectAsStateWithLifecycle()
    val draftRequests by model.agent.systemRequests.collectAsStateWithLifecycle()
    val workspace = remember(raw) {
        try { parse(raw) } catch (_: JSONException) { null } catch (_: IllegalArgumentException) { null }
    }
    if (workspace == null) {
        RecoveryPage(ctx, store, raw, openBackup, coreImportRequested, importPickerOpened, replaceCore)
        return
    }
    val navigation = rememberSaveable(saver = JournalNavigation.saver) { JournalNavigation() }
    val scope = rememberCoroutineScope()
    val storedSdkConsent by model.preferences.amapSdkConsent.collectAsStateWithLifecycle<AmapSdkConsent?>(initialValue = null)
    var savingSdkConsent by remember { mutableStateOf(false) }
    val sdkConsentBusy = savingSdkConsent || storedSdkConsent == null
    val sdkConsent = if (sdkConsentBusy) AmapSdkConsent.Unanswered else storedSdkConsent ?: AmapSdkConsent.Unanswered
    fun saveSdkConsent(choice: AmapSdkConsent, onSaved: () -> Unit = {}) {
        if (choice == AmapSdkConsent.Granted && !model.appPrivacy.allowsNetwork()) return
        val previous = storedSdkConsent ?: return
        if (savingSdkConsent) return
        if (previous == choice) {
            onSaved()
            return
        }
        savingSdkConsent = true
        scope.launch {
            val result = try {
                model.preferences.setAmapSdkConsent(choice).also { saved ->
                    if (saved.accepted) {
                        if (previous == AmapSdkConsent.Granted && choice == AmapSdkConsent.Declined && model.amapSdk.hasStarted) {
                            revokeAmapSdkAuthorization(ctx.applicationContext)
                        }
                        snapshotFlow { storedSdkConsent }.first { it == choice }
                    }
                }
            } finally {
                savingSdkConsent = false
            }
            if (result.accepted) onSaved() else rootSnackbar.showSnackbar(result.message)
        }
    }
    val replacement = model.replacements
    val roots = rememberSaveableStateHolder()
    val pages = rememberSaveableStateHolder()
    val itinerary = remember(ctx) {
        ViewModelProvider(ctx, ItineraryViewModel.factory(actions, model.presentation, model.amap))[ItineraryViewModel::class.java]
    }
    val agentItinerary = remember(ctx) {
        ViewModelProvider(ctx, ItineraryViewModel.factory(actions, model.presentation, model.amap))[JOURNAL_AGENT_ITINERARY_KEY, ItineraryViewModel::class.java]
    }
    val settings = remember(ctx) { ViewModelProvider(ctx, SettingsViewModel.factory(model.profileActions, model.preferences,
        model.credentials, model.deepSeek, model.amap, model.media, actions))[SettingsViewModel::class.java] }
    val library = remember(ctx) { ViewModelProvider(ctx)[ImportViewModel::class.java] }
    val explore = remember(ctx) { ViewModelProvider(ctx)["warm-explore-chat", ExploreViewModel::class.java] }
    val agentHost = remember(ctx) { ViewModelProvider(ctx)["warm-explore-native", JournalAgentHostModel::class.java] }
    var exploreImeVisible by remember { mutableStateOf(false) }
    val modelSelection: Flow<String?> = remember(model.preferences) { model.preferences.deepSeekModelId }
    val preferredModel by modelSelection.collectAsStateWithLifecycle(initialValue = null)
    var mediaOpening by remember { mutableStateOf(false) }
    var pendingLibraryReturn by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
    var message by rememberSaveable { mutableStateOf("") }
    var importUri by rememberSaveable { mutableStateOf<String?>(null) }
    var importPickerEntry by rememberSaveable { mutableStateOf<String?>(null) }
    var importPickerOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var incoming by remember { mutableStateOf<JSONObject?>(null) }
    fun report(result: MutationResult): Boolean {
        message = when (result.status) {
            MutationStatus.applied -> result.message.ifBlank { "已保存到本机" }
            MutationStatus.unchanged -> "没有更改"
            MutationStatus.missing_entity -> "原内容已移除，请重新选择"
            else -> result.message.ifBlank { "输入无效，草稿已保留" }
        }
        return result.accepted
    }
    fun itineraryOwner() = if (navigation.stack.any { it.sourceRoute == "C07" }) agentItinerary else itinerary
    fun isChatHandoff(route: JournalRoute?) = route?.screen == JournalScreen.ExploreHandoff && route.conversationId != null
    fun finishConnection(entryKey: String, provider: Provider, outcome: AgentConnectionOutcome) {
        replacement.finishHandoff(model, entryKey, AgentHandoffReceipt.ConnectionTestFinished(provider, outcome))
    }
    fun connectionOutcome(test: ServiceTest, leaving: Boolean = false): AgentConnectionOutcome? = when (test.phase) {
        TestPhase.Idle, TestPhase.Running -> if (leaving) AgentConnectionOutcome.cancelled else null
        TestPhase.Ready -> if (test.provider == Provider.AMapSdk) AgentConnectionOutcome.authorized else AgentConnectionOutcome.connected
        TestPhase.Cancelled -> AgentConnectionOutcome.cancelled
        TestPhase.NotConfigured -> AgentConnectionOutcome.notConfigured
        TestPhase.NeedsInput -> AgentConnectionOutcome.needsInput
        TestPhase.Failed -> AgentConnectionOutcome.failed
    }
    fun coreHandoffEntry(route: JournalRoute?): String? = route?.takeIf { it.screen == JournalScreen.Tools }
        ?.let(navigation::entryKey)?.takeIf { replacement.handoff(it)?.kind == AgentSystemKind.workspace }
    fun releaseArtifactEntry(route: JournalRoute) {
        val entryKey = navigation.entryKey(route)
        if (route.screen.usesArtifactEntry) invalidateArtifactEntry(ctx, entryKey)
        if (route.screen.isAgentPreview && agentHost.preview?.first == entryKey) agentHost.preview = null
    }
    fun returnLibraryDraft(owner: String, draftId: String, conversationId: String) {
        val returned = model.toolRegistry.libraryDraft(conversationId, draftId) ?: return
        val adopted = store.snapshot()?.getJSONArray("trips")?.let(::objects)?.any { it.optString("id") == draftId } == true
        val coverSaved = returned.coverAssetId == null || model.presentation.cover(draftId) == returned.coverAssetId
        library.returnFromConversation(owner, draftId, returned.draft, returned.coverAssetId, adopted, coverSaved)
    }
    fun close() {
        if (workspaceBusy) return
        navigation.pop()?.let { route ->
            when (route.screen) {
                JournalScreen.ConnectionTest -> {
                    val entryKey = navigation.entryKey(route)
                    finishConnection(entryKey, Provider.valueOf(requireNotNull(route.provider)), AgentConnectionOutcome.cancelled)
                    replacement.releaseHandoff(entryKey)
                }
                JournalScreen.Tools -> coreHandoffEntry(route)?.let {
                    replacement.finishWorkspaceHandoff(model, it, AgentWorkspaceOutcome.cancelled)
                    replacement.releaseHandoff(it)
                }
                JournalScreen.Import -> {
                    coreHandoffEntry(navigation.current)?.let { replacement.finishWorkspaceHandoff(model, it, AgentWorkspaceOutcome.cancelled) }
                    incoming = null
                    importUri = null
                }
                else -> Unit
            }
            route.returnActivity?.let(itineraryOwner()::openDetail)
            releaseArtifactEntry(route)
            pages.removeState(route.entryId)
            if (route.screen == JournalScreen.EventEdit) drafts.clear()
            if (route.screen == JournalScreen.AgentPreview) explore.leavePresentation()
            if (route.screen == JournalScreen.ExploreHandoff) route.libraryEntryId?.let { owner ->
                val draftId = route.libraryDraftId
                val conversationId = route.libraryConversationId
                if (draftId != null && conversationId != null) {
                    pendingLibraryReturn = arrayListOf(owner, draftId, conversationId)
                }
                library.finishHandoff(owner)
            }
        }
    }
    LaunchedEffect(raw) {
        val previous = navigation.stack
        val hadContext = navigation.selection.tripId != null || previous.isNotEmpty()
        if (navigation.reconcile(workspace) && hadContext) message = "原内容已变更，已返回有效位置"
        previous.filter { old -> navigation.stack.none { it.entryId == old.entryId } }.forEach {
            if (it.returnActivity != null && navigation.current?.screen == JournalScreen.Itinerary) itineraryOwner().openDetail(it.returnActivity)
            releaseArtifactEntry(it)
            it.mediaSessionId?.let { id ->
                val ended = withContext(Dispatchers.IO) { model.media.invalidateSession(id) }
                if (!ended.result.accepted) scope.launch { rootSnackbar.showSnackbar(ended.result.message) }
            }
            pages.removeState(it.entryId)
            if (it.screen == JournalScreen.EventEdit) drafts.clear()
        }
    }
    val artifactKey = navigation.stack.lastOrNull { it.screen.usesArtifactEntry }?.let(navigation::entryKey)
    val mediaId = navigation.stack.lastOrNull { it.screen == JournalScreen.Media }?.mediaSessionId ?: settings.mediaId
        ?: explore.state.host?.takeIf { it.effectId == agentHost.nativeEffectId }?.sessionId
    SideEffect { artifactEntryChanged(artifactKey); mediaSessionChanged(mediaId) }
    val trips = objects(workspace.getJSONArray("trips"))
    val trip = trips.find { it.getString("id") == navigation.selection.tripId }
        ?: trips.find { it.getString("id") == workspace.optString("activeTripId") } ?: trips.firstOrNull()
    val days = trip?.getJSONArray("days")?.let(::objects).orEmpty()
    fun switchRoot(destination: WarmRootDestination) {
        if (workspaceBusy) return
        if (navigation.root == WarmRootDestination.library && destination != navigation.root) {
            if (library.state.busy && library.state.guideState != GuideState.receiving) return
            library.leave(navigation.rootEntryKey(WarmRootDestination.library))
        }
        navigation.selectRoot(destination); message = ""
    }
    fun detail(tripId: String, dayId: String, eventId: String, origin: DetailOrigin) {
        itineraryOwner().openDetail(ActivityRef(tripId, dayId, eventId, origin))
        navigation.open(JournalScreen.Itinerary, tripId, dayId, eventId)
    }
    @Composable fun itineraryContent(tripId: String, dayId: String?, bottomBar: @Composable () -> Unit = {}) {
        val itinerary = itineraryOwner()
        ItineraryHost(itinerary, tripId, dayId, onDaySelected = { selectedDay ->
            if (navigation.current?.screen == JournalScreen.Itinerary) navigation.selectRouteDay(selectedDay)
            else navigation.selectItineraryDay(tripId, selectedDay)
        },
            onReturn = { origin ->
                if (navigation.current?.screen == JournalScreen.Itinerary) close()
                else navigation.selectRoot(if (origin == DetailOrigin.M02) WarmRootDestination.map else WarmRootDestination.trip)
            },
            onMap = { actualTrip, actualDay, actualEvent ->
                if (actualEvent != null) navigation.open(JournalScreen.EventMap, actualTrip, actualDay, actualEvent,
                    sourceRoute = itinerary.page.name, returnActivity = itinerary.target!!.copy(dayId = actualDay!!))
                else if (navigation.current?.screen == JournalScreen.Itinerary) {
                    navigation.open(JournalScreen.EventMap, actualTrip, actualDay, sourceRoute = itinerary.page.name)
                } else {
                    navigation.selectMapDay(actualTrip, actualDay)
                    navigation.selectRoot(WarmRootDestination.map)
                }
            },
            onSettings = { actualTrip -> navigation.open(JournalScreen.TripSettings, actualTrip, dayId, sourceRoute = itinerary.page.name) },
            onAssessment = { actualTrip, actualDay -> navigation.open(JournalScreen.Assessment, actualTrip, actualDay, sourceRoute = itinerary.page.name) },
            onTransport = { ref -> navigation.open(JournalScreen.DayTransport, ref.tripId, ref.dayId, ref.eventId, sourceRoute = itinerary.page.name) },
            onAssistant = { actualTrip, actualDay, anchor ->
                if (!workspaceBusy) {
                    if (navigation.current?.screen == JournalScreen.Itinerary)
                        while (navigation.current != null && !isChatHandoff(navigation.current)) close()
                    val context = navigation.selections.getValue(WarmRootDestination.explore)
                    navigation.select(context.copy(tripId = actualTrip, dayId = actualDay, eventId = anchor), WarmRootDestination.explore)
                    if (!isChatHandoff(navigation.current)) navigation.selectRoot(WarmRootDestination.explore)
                }
            }, modifier = Modifier.fillMaxSize(), bottomBar = bottomBar,
            mapContent = { content, modifier ->
                if (sdkConsent == AmapSdkConsent.Granted) {
                    val revisions by model.credentials.revisions.collectAsStateWithLifecycle()
                    AmapSdkView(model.amapSdk, revisions.getValue(Provider.AMapSdk),
                        sdkConsent.sdkPrivacy(),
                        content, modifier, onState = {}, onPickEvent = {}, interactive = false)
                }
            })
    }
    @Composable fun mapContent(tripId: String?, dayId: String?, eventId: String?, childRoute: JournalRoute?) {
        val child = childRoute != null
        if (tripId == null) {
            WarmFormPage("地图", Modifier.fillMaxSize(), onBack = if (child) ({ close() }) else null) { Text("还没有可查看的行程") }
        }
        else MapPage(ctx, model.navigationActions, model.amapSdk, model.credentials, MapSelection(tripId, dayId, eventId),
            onSelectionChange = { selection ->
                if (childRoute != null) navigation.selectRouteMap(childRoute.entryId, selection.dayId, selection.eventId)
                else navigation.select(RootSelection(selection.tripId, selection.dayId, selection.eventId), WarmRootDestination.map)
            }, onDetail = { ref -> detail(ref.tripId, ref.dayId, ref.eventId, ref.detailOrigin) },
            onCompleteCoordinates = { ref ->
                detail(ref.tripId, ref.dayId, ref.eventId, ref.detailOrigin)
                itineraryOwner().let { it.editCurrent(); it.openSearch() }
            },
            onSettings = { actualTrip -> navigation.open(JournalScreen.TripSettings, actualTrip, dayId) },
            onRoutes = { actualTrip, actualDay -> navigation.open(JournalScreen.DayRoute, actualTrip, actualDay, sourceRoute = "M02") },
            onConfigureServices = { navigation.open(JournalScreen.Services, provider = Provider.AMapSdk.name) },
            modifier = Modifier.fillMaxSize().systemBarsPadding(),
            sourceRoute = childRoute?.sourceRoute ?: "M02", onBack = if (child) ({ close() }) else null,
            bottomBar = { if (!child) WarmRootBar(navigation.root, ::switchRoot) },
            sdkConsent = sdkConsent,
            sdkConsentBusy = sdkConsentBusy,
            onSdkPrivacyDecision = { choice -> saveSdkConsent(choice) }, amap = model.amap)
    }
    @Composable fun dayRoutePanel(route: JournalRoute) {
        pages.SaveableStateProvider(route.entryId) {
            ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), dragHandle = null) {
                DayRoutePage(model.dayRouteActions, route.tripId!!, route.dayId, route.sourceRoute, ::close,
                    onArrange = { actualTrip, actualDay -> navigation.open(JournalScreen.DayArrange, actualTrip, actualDay) },
                    onAppUnavailable = { destination, mode -> navigation.open(JournalScreen.SingleHandoff, route.tripId, route.dayId,
                        handoffDestination = destination, handoffMode = mode) },
                    onDayNavigation = { actualTrip, actualDay, source -> navigation.open(JournalScreen.DayJourney, actualTrip, actualDay, sourceRoute = source) })
            }
        }
    }
    fun returnJourneyToMap(route: JournalRoute, actualTrip: String, actualDay: String?) {
        if (workspaceBusy || navigation.current?.entryId != route.entryId) return
        close()
        if (navigation.current?.screen == JournalScreen.DayRoute) close()
        val mapRoute = navigation.current?.takeIf { it.screen == JournalScreen.EventMap }
        if (mapRoute != null) navigation.selectRouteMap(mapRoute.entryId, actualDay, mapRoute.eventId.takeIf { mapRoute.dayId == actualDay })
        else {
            val context = navigation.selections.getValue(WarmRootDestination.map)
            navigation.select(context.copy(tripId = actualTrip, dayId = actualDay,
                eventId = context.eventId.takeIf { context.tripId == actualTrip && context.dayId == actualDay }), WarmRootDestination.map)
            navigation.selectRoot(WarmRootDestination.map)
        }
    }
    val chatFocus = LocalFocusManager.current
    fun openAgentTarget(target: AgentCardTarget, conversationId: String?, previewSource: String? = null) {
        if (workspaceBusy) return
        when (target.action) {
            "open-map" -> if (target.tripId != null) navigation.open(JournalScreen.EventMap, target.tripId, target.dayId,
                target.eventId, conversationId, sourceRoute = "C07") else explore.message("原行程已不存在")
            "open-trip" -> if (target.tripId != null) {
                agentItinerary.dismissMissing()
                navigation.open(JournalScreen.Itinerary, target.tripId, target.dayId, target.eventId, conversationId, sourceRoute = "C07")
            } else explore.message("原行程已不存在")
            "open-day" -> if (target.tripId == null || !navigation.open(JournalScreen.Assessment, target.tripId,
                target.dayId, conversationId = conversationId, sourceRoute = "R08")) explore.message("原评估目标已失效")
            "preview-artifact", "preview-trip-draft", "save-artifact" -> {
                val png = target.artifact?.mimeType == "image/png"
                if (png) chatFocus.clearFocus(force = true)
                val screen = if (png) JournalScreen.AgentExportPreview else JournalScreen.AgentPreview
                val source = if (png) previewSource ?: "R08" else "C07"
                navigation.open(screen, target.tripId, target.dayId, target.eventId, conversationId, sourceRoute = source)
                agentHost.preview = navigation.entryKey(navigation.current!!) to target
            }
        }
    }
    fun agentHandoff(request: AgentSystemRequest) {
        val args = JSONObject(request.payloadJson)
        val actualTrip = args.optString("tripId").takeIf(String::isNotEmpty)
        val actualDay = if (args.has("dayId") && !args.isNull("dayId")) args.getString("dayId") else null
        val actualEvent = args.optString("eventId").takeIf(String::isNotEmpty)
        when (request.kind) {
            AgentSystemKind.workspace -> when (request.workspaceOperation()) {
                AgentWorkspaceOperation.importJson, AgentWorkspaceOperation.restoreCore -> {
                    message = ""
                    navigation.open(JournalScreen.Tools, null, null, conversationId = request.conversationId, sourceRoute = request.sourceRoute)
                    replacement.bindHandoff(navigation.entryKey(requireNotNull(navigation.current)), request)
                }
                AgentWorkspaceOperation.fullRestore, AgentWorkspaceOperation.recoverFull -> openAgentBackup(request)
            }
            AgentSystemKind.connectionTest -> {
                navigation.open(JournalScreen.ConnectionTest, actualTrip, actualDay,
                    conversationId = request.conversationId, provider = args.getString("provider"), sourceRoute = request.sourceRoute)
                replacement.bindHandoff(navigation.entryKey(requireNotNull(navigation.current)), request)
            }
            AgentSystemKind.page -> when (args.getString("action")) {
                "map" -> openAgentTarget(AgentCardTarget("open-map", actualTrip, actualDay, actualEvent), request.conversationId)
                "trip", "day" -> openAgentTarget(AgentCardTarget("open-trip", actualTrip, actualDay, actualEvent), request.conversationId)
                "conversations" -> navigation.open(JournalScreen.History, conversationId = request.conversationId, sourceRoute = request.sourceRoute)
                "display" -> navigation.open(JournalScreen.DisplaySettings, actualTrip, actualDay, conversationId = request.conversationId, sourceRoute = request.sourceRoute)
                "artifactPreview" -> openAgentTarget(AgentCardTarget("preview-artifact", null, null, null,
                    ArtifactRef(args.getString("localId"), args.getString("contentUri"), args.getString("mimeType"), args.getString("displayName"))),
                    request.conversationId, previewSource = request.sourceRoute)
            }
            else -> error("Not a page handoff")
        }
    }
    LaunchedEffect(agentHost.handoff, workspaceBusy) {
        val request = agentHost.handoff
        if (request != null && !workspaceBusy) {
            val entryKey = agentHost.handoffEntryKey
            agentHost.handoff = null
            agentHost.handoffEntryKey = null
            val currentKey = navigation.current?.let(navigation::entryKey)
            if ((entryKey == null && navigation.root == WarmRootDestination.explore && navigation.current == null) ||
                (entryKey != null && entryKey == currentKey && isChatHandoff(navigation.current))) agentHandoff(request)
            else explore.message("原页面已离开，请从会话中的原结果打开")
        }
    }
    @Composable fun exploreContent(caller: JournalRoute? = null) {
        val keyboard = LocalSoftwareKeyboardController.current
        BackHandler(exploreImeVisible) {
            keyboard?.hide()
            chatFocus.clearFocus()
        }
        DisposableEffect(explore) { onDispose { explore.leavePresentation() } }
        ExploreChatPage(explore, model.conversationActions, model.agent, model.toolRegistry, model.profiles,
            model.preferences, model.media, model.assets, model.workspace, model.dayPlanService,
            onHistory = { if (!workspaceBusy) navigation.open(JournalScreen.History, null, null,
                conversationId = explore.state.conversationId, sourceRoute = "C07") },
            onSettings = { if (!workspaceBusy) navigation.open(JournalScreen.AssistantSettings, null, null,
                conversationId = explore.state.conversationId, sourceRoute = "C07") },
            onCardTarget = { target -> openAgentTarget(target, explore.state.conversationId) },
            onNativeRequest = { request ->
                val currentKey = navigation.current?.let(navigation::entryKey)
                val callerKey = caller?.let(navigation::entryKey)
                if (explore.state.host == request && !workspaceBusy && currentKey == callerKey) {
                    agentHost.nativeEntryKey = callerKey
                    agentHost.nativeEffectId = request.effectId
                    agentHost.photoAttachment = if (request.kind == AgentSystemKind.photo && request.payloadJson == "{}" &&
                        explore.state.sheet == ExploreSheet.attachments)
                        PhotoAttachmentEntry(callerKey ?: navigation.rootEntryKey(WarmRootDestination.explore),
                            request.conversationId, request.effectId) else null
                }
            }, onImeVisible = { exploreImeVisible = it }, workspaceBusy = workspaceBusy,
            modifier = Modifier.fillMaxSize().systemBarsPadding(), onBack = if (caller == null) null else ({ close() }))
    }
    fun startLibraryPhoto(entryId: String, draftId: String?, actualTripId: String?) {
        if (mediaOpening) return
        mediaOpening = true
        scope.launch {
            try {
                if (draftId == null && !library.prepareHandoff(entryId, library.state.stage)) return@launch
                val target = if (draftId == null) MediaTarget.TripCover(actualTripId!!) else MediaTarget.DraftCover(draftId)
                val session = withContext(Dispatchers.IO) { model.media.beginPhotoSelection(target, if (draftId == null) "L06" else "A_ADJUST") }
                if (library.isEntry(entryId) && library.state.handoffPending) navigation.open(JournalScreen.Media, actualTripId, null,
                    mediaSessionId = session.request.id, libraryEntryId = entryId, libraryDraftId = draftId)
                else {
                    val ended = withContext(Dispatchers.IO) { model.media.invalidateSession(session.request.id) }
                    if (!ended.result.accepted) rootSnackbar.showSnackbar(ended.result.message)
                }
            } catch (_: IOException) { library.finishHandoff(entryId); library.message("照片流程无法打开，原图片已保留") }
            finally { mediaOpening = false }
        }
    }
    @Composable fun libraryContent(entryId: String, sourceRoute: String, initialStage: LibraryStage, child: Boolean) {
        if (preferredModel == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
            return
        }
        val returned = pendingLibraryReturn?.takeIf { it.first() == entryId }
        val returnedConversation = archive?.conversations?.firstOrNull { it.id == returned?.get(2) }
        val runningDraftEdit = returnedConversation?.runs?.any {
            it.state == ConversationRunState.receiving || it.state == ConversationRunState.executing_tool
        } == true
        val admittingEdit = explore.state.busy && explore.state.conversationId == returned?.get(2)
        val readyToReturn = library.isEntry(entryId) && !library.state.busy && !runningDraftEdit && !admittingEdit
        LaunchedEffect(returned, readyToReturn) {
            if (readyToReturn && returned != null) {
                returnLibraryDraft(entryId, returned[1], returned[2])
                pendingLibraryReturn = null
            }
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LibraryPage(library, model.imports, model.deepSeek, model.amap, model.assets, entryId, sourceRoute,
                    onBack = { if (child) close() else switchRoot(WarmRootDestination.trip) },
                    onOpenTrip = openLibraryTrip@{ actualId ->
                        if (workspaceBusy) return@openLibraryTrip
                        library.leave(entryId)
                        while (navigation.current != null) close()
                        val actualTrip = store.snapshot()?.getJSONArray("trips")?.let(::objects)?.find { it.getString("id") == actualId }
                        val previous = navigation.selections.getValue(WarmRootDestination.trip)
                        val day = if (previous.tripId == actualId) previous.dayId else actualTrip?.getJSONArray("days")?.optJSONObject(0)?.getString("id")
                        navigation.select(RootSelection(actualId, day), WarmRootDestination.trip)
                        navigation.selectRoot(WarmRootDestination.trip)
                    },
                    onSettings = {
                        val activeTripId = workspace.optString("activeTripId")
                        val currentTripId = trips.firstOrNull { it.getString("id") == activeTripId }?.getString("id")
                        navigation.open(JournalScreen.TripSettings, tripId = currentTripId, dayId = null, sourceRoute = "L06",
                            libraryEntryId = entryId)
                    },
                    onServiceSettings = { provider -> navigation.open(JournalScreen.Services, sourceRoute = "A_IMPORT", provider = provider.name) },
                    onShare = { id -> navigation.open(JournalScreen.Share, id, null, sourceRoute = "L06") },
                    onTripCover = { id -> startLibraryPhoto(entryId, null, id) },
                    onDraftCover = { owner, draft -> startLibraryPhoto(owner, draft, null) },
                    onExplore = { owner, _, draftId, moreRest, preferredTripId ->
                        val source = if (draftId == null) "A_IMPORT" else "A_ADJUST"
                        val snapshot = library.draft()?.takeIf { it.optString("id") == draftId }
                        val state = library.state
                        val sourceEntry = navigation.current?.entryId
                        val sourceRoot = navigation.root
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                model.toolRegistry.openLibraryConversation(source, snapshot, state.draftCoverAssetId,
                                    moreRest, preferredTripId, if (snapshot == null) state.guide else state.draftGuide ?: state.guide, state.exampleDraft)
                            }
                            if (navigation.current?.entryId == sourceEntry && navigation.root == sourceRoot &&
                                library.isEntry(owner) && library.state.handoffPending) {
                                if (result.accepted && result.entityId != null) {
                                    navigation.open(JournalScreen.ExploreHandoff, tripId = preferredTripId, dayId = null,
                                        conversationId = result.entityId, sourceRoute = source, libraryEntryId = owner,
                                        libraryDraftId = draftId, libraryConversationId = result.entityId)
                                } else {
                                    library.finishHandoff(owner)
                                    library.message(result.message.ifBlank { "会话未打开，导入草稿已保留" })
                                }
                            }
                        }
                    },
                    onFullBackup = openBackup, initialStage = initialStage, modelId = preferredModel!!,
                    modifier = Modifier.fillMaxSize().systemBarsPadding(), replaceCore = replaceCore, returningDraft = returned != null)
            }
            if (!child && library.state.stage == LibraryStage.library) WarmRootBar(navigation.root, ::switchRoot)
        }
    }
    fun importFailure(entryKey: String? = null) {
        message = "导入文件无法读取，原工作区未替换"
        entryKey?.let { replacement.finishWorkspaceHandoff(model, it, AgentWorkspaceOutcome.failed) }
    }
    val sendFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(export(workspace)) }
            message = "已导出工作区 JSON"
        } catch (_: IOException) { message = "导出失败，原工作区未变更" }
          catch (_: SecurityException) { message = "无法写入所选位置" }
    }
    fun importFileOwner(): String = navigation.current?.let(navigation::entryKey) ?: navigation.rootEntryKey(navigation.root)
    val readFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val owner = importPickerOwner ?: return@rememberLauncherForActivityResult
        val entryKey = importPickerEntry
        importPickerOwner = null
        importPickerEntry = null
        if (owner != importFileOwner()) return@rememberLauncherForActivityResult
        if (entryKey != null && entryKey != coreHandoffEntry(navigation.current)) return@rememberLauncherForActivityResult
        if (uri == null) {
            entryKey?.let { replacement.finishWorkspaceHandoff(model, it, AgentWorkspaceOutcome.cancelled) }
        } else try {
            val input = ctx.contentResolver.openInputStream(uri) ?: throw IOException("所选文件无法读取")
            val candidate = input.bufferedReader().use { parse(it.readText()) }
            ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            message = ""
            incoming = candidate; importUri = uri.toString()
            navigation.open(JournalScreen.Import)
        } catch (_: IOException) { importFailure(entryKey) }
          catch (_: SecurityException) { importFailure(entryKey) }
          catch (_: JSONException) { importFailure(entryKey) }
          catch (_: IllegalArgumentException) { importFailure(entryKey) }
    }
    fun pickCoreFile(entryKey: String? = null) {
        if (importPickerOwner != null) return
        importPickerOwner = importFileOwner()
        importPickerEntry = entryKey
        try {
            readFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            importPickerOwner = null
            importPickerEntry = null
            importFailure(entryKey)
        }
    }
    fun previewCoreRecovery(entryKey: String? = null) {
        try {
            incoming = AtomicFile(store.restoreFile).openRead().bufferedReader().use { parse(it.readText()) }
            importUri = Uri.fromFile(store.restoreFile).toString()
            message = ""
            navigation.open(JournalScreen.Import)
        } catch (_: IOException) { importFailure(entryKey) }
          catch (_: JSONException) { importFailure(entryKey) }
          catch (_: IllegalArgumentException) { importFailure(entryKey) }
    }
    LaunchedEffect(coreImportRequested, workspaceBusy) {
        if (coreImportRequested && !workspaceBusy) {
            importPickerOpened()
            pickCoreFile()
        }
    }
    // Reopen only the selected input for its confirmation page; never relaunch the picker or commit.
    LaunchedEffect(importUri) {
        val entryKey = coreHandoffEntry(navigation.stack.dropLast(1).lastOrNull())
        if (incoming == null && importUri != null) try {
            val input = ctx.contentResolver.openInputStream(Uri.parse(importUri)) ?: throw IOException("所选文件无法读取")
            incoming = input.bufferedReader().use { parse(it.readText()) }
        } catch (_: IOException) { importFailure(entryKey) }
          catch (_: SecurityException) { importFailure(entryKey) }
          catch (_: JSONException) { importFailure(entryKey) }
          catch (_: IllegalArgumentException) { importFailure(entryKey) }
    }
    BackHandler(navigation.current == null && navigation.root != WarmRootDestination.trip) {
        switchRoot(WarmRootDestination.trip)
    }
    BackHandler(navigation.current?.screen in listOf(JournalScreen.EventMap, JournalScreen.ExploreHandoff)) { close() }
    val handoffOwner = navigation.current?.takeIf { it.screen.libraryStage() == null }?.let { route ->
        route.libraryEntryId ?: navigation.rootEntryKey(WarmRootDestination.library).takeIf { route.isLibrarySettings }
    }
    LaunchedEffect(handoffOwner, preferredModel) {
        if (handoffOwner != null && preferredModel != null && !library.isEntry(handoffOwner)) {
            val owner = navigation.stack.lastOrNull {
                it.screen.libraryStage() != null && (it.libraryEntryId ?: navigation.entryKey(it)) == handoffOwner
            }
            if (owner != null || handoffOwner == navigation.rootEntryKey(WarmRootDestination.library))
                library.bind(model.imports, model.deepSeek, model.amap, handoffOwner, owner?.sourceRoute ?: "L06",
                    owner?.screen?.libraryStage() ?: LibraryStage.library,
                    modelId = preferredModel!!)
        }
    }
    if (handoffOwner != null && (preferredModel == null || !library.isEntry(handoffOwner) || library.state.busy)) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val attachmentToRestore = agentHost.photoAttachment.takeIf { agentHost.nativeEffectId == null && !workspaceBusy && archive != null }
    if (attachmentToRestore != null) {
        val caller = navigation.current
        val sourceKey = when {
            caller == null && navigation.root == WarmRootDestination.explore -> navigation.rootEntryKey(WarmRootDestination.explore)
            caller != null && isChatHandoff(caller) -> navigation.entryKey(caller)
            else -> null
        }
        LaunchedEffect(attachmentToRestore, sourceKey, archive?.currentId) {
            val request = model.agent.systemRequests.value.firstOrNull { it.effectId == attachmentToRestore.effectId &&
                it.conversationId == archive?.currentId && it.conversationId == attachmentToRestore.conversationId }
            if (sourceKey == attachmentToRestore.sourceKey && request != null) {
                explore.bind(model.conversationActions, model.agent, model.toolRegistry, model.media)
                snapshotFlow { explore.state.ready }.first { it }
                if (explore.restorePhotoAttachment(request)) {
                    agentHost.nativeEntryKey = caller?.let(navigation::entryKey)
                    agentHost.nativeEffectId = request.effectId
                    return@LaunchedEffect
                }
            }
            agentHost.photoAttachment = null
        }
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val nativeRequest = explore.state.host?.takeIf { it.effectId == agentHost.nativeEffectId }
    if (nativeRequest != null && agentHost.nativeEntryKey == navigation.current?.let(navigation::entryKey) &&
        (navigation.current == null || isChatHandoff(navigation.current) || navigation.current?.screen == JournalScreen.AgentPreview)) {
        fun closeNative() {
            if (agentHost.nativeEffectId == nativeRequest.effectId) {
                agentHost.nativeEntryKey = null; agentHost.nativeEffectId = null
                agentHost.photoAttachment = null
            }
        }
        BackHandler {
            if (!workspaceBusy && !explore.state.nativeReceiptPending) scope.launch {
                if (model.replacements.state.value.busy || explore.state.nativeReceiptPending) return@launch
                val result = when {
                    nativeRequest.kind == AgentSystemKind.guide -> explore.cancelGuide(nativeRequest, preferredModel.orEmpty())
                    nativeRequest.kind == AgentSystemKind.photo && explore.state.mediaClosePending ->
                        explore.completeHost(nativeRequest, preferredModel.orEmpty(), AgentNativeResult.Completed)
                    else -> explore.cancelHost(nativeRequest)
                }
                if (result.accepted) closeNative() else explore.message(result.message)
            }
        }
        key(nativeRequest.effectId) {
            ExploreNativeHost(ctx, explore, nativeRequest, model.toolRegistry, model.media, model.deepSeek, preferredModel.orEmpty(), workspaceBusy,
                onClose = ::closeNative, assets = model.assets, externalHost = { request, receipt, claimIO, stop ->
                    JournalAgentNativeHost(ctx, model, agentHost, request, receipt, claimIO, stop, ::closeNative,
                        onSettings = { provider -> navigation.open(JournalScreen.Services, null, null,
                            conversationId = request.conversationId, sourceRoute = request.sourceRoute, provider = provider.name) })
                })
        }
        return
    }
    val settingsRoute = navigation.current?.takeIf { it.screen in listOf(JournalScreen.Services, JournalScreen.TripSettings,
        JournalScreen.AssistantSettings, JournalScreen.DisplaySettings, JournalScreen.ConnectionTest) }
    if (settingsRoute?.screen == JournalScreen.Services && settingsRoute.sourceRoute == "A_IMPORT" &&
        settingsRoute.provider == Provider.DeepSeek.name) {
        ServiceSettings(ctx, model.credentials, ::close, Provider.DeepSeek)
        return
    }
    if (settingsRoute != null) {
        pages.SaveableStateProvider(settingsRoute.entryId) {
        val entryKey = navigation.entryKey(settingsRoute)
        val settingsKey = when {
            settingsRoute.isLibrarySettings -> "$entryKey:${settingsRoute.tripId.orEmpty()}"
            settingsRoute.screen == JournalScreen.TripSettings ->
                "$entryKey:${settingsRoute.dayId?.let { "day:$it" } ?: "all"}"
            else -> entryKey
        }
        var ready by remember(settingsKey) { mutableStateOf(false) }
        var providerApplied by rememberSaveable(entryKey) { mutableStateOf(false) }
        LaunchedEffect(settingsKey) {
            settings.open(SettingsSource(settingsRoute.sourceRoute, settingsRoute.tripId, settingsRoute.dayId, settingsRoute.conversationId),
                when (settingsRoute.screen) { JournalScreen.TripSettings -> SettingsEntry.Trip; JournalScreen.Services -> SettingsEntry.Services; else -> SettingsEntry.Assistant }, settingsKey)
            if (!providerApplied) {
                when (settingsRoute.screen) {
                    JournalScreen.DisplaySettings -> settings.openDisplay()
                    JournalScreen.ConnectionTest -> settings.openTest(Provider.valueOf(settingsRoute.provider!!))
                    else -> settingsRoute.provider?.let { settings.openKey(Provider.valueOf(it)) }
                }
                providerApplied = true
            }
            ready = true
        }
        if (ready) Box(Modifier.fillMaxSize()) {
            fun openLibraryStage(screen: JournalScreen, stage: LibraryStage) {
                val owner = settingsRoute.libraryEntryId ?: navigation.rootEntryKey(WarmRootDestination.library)
                if (workspaceBusy || navigation.current?.entryId != settingsRoute.entryId || !library.isEntry(owner) ||
                    library.state.busy || library.state.handoffPending) return
                library.enter(stage)
                navigation.open(screen, tripId = null, dayId = null, sourceRoute = "A_SETTINGS_LIBRARY", libraryEntryId = owner,
                    libraryDraftId = library.draft()?.getString("id"))
            }
            val testProvider = settingsRoute.provider?.takeIf { settingsRoute.screen == JournalScreen.ConnectionTest }?.let(Provider::valueOf)
            val test = settings.test
            LaunchedEffect(entryKey, test, settings.page) {
                val testPage = if (testProvider == Provider.AMapSdk) SettingsPage.A_SDK else SettingsPage.A_TEST
                if (testProvider == test.provider && settings.page == testPage) {
                    connectionOutcome(test)?.let { finishConnection(entryKey, test.provider, it) }
                }
            }
            SettingsHost(ctx, settings, model.assets, onReturn = { close() },
                onRenameTrip = { source -> navigation.open(JournalScreen.RenameTrip, source.tripId, source.dayId, sourceRoute = "A_SETTINGS") },
                onManageTrip = { source -> navigation.open(JournalScreen.TripManagement, source.tripId, source.dayId, sourceRoute = "A_SETTINGS") },
                onDaySettings = { source ->
                    if (source.dayId == "") scope.launch { rootSnackbar.showSnackbar("请先选择具体日期，再设置当天安排") }
                    else navigation.open(if (source.dayId == null) JournalScreen.Assessment else JournalScreen.DayBoundaries,
                        source.tripId, source.dayId, sourceRoute = "A_SETTINGS")
                },
                onShare = { source -> navigation.open(JournalScreen.Share, source.tripId, source.dayId, sourceRoute = "A_SETTINGS") },
                onNavigationSettings = { _ -> navigation.open(JournalScreen.DefaultNavigation, sourceRoute = "P09") },
                onOpenMap = { source ->
                    if (!savingSdkConsent && storedSdkConsent != null) {
                        navigation.open(JournalScreen.EventMap, source.tripId ?: navigation.selections.getValue(WarmRootDestination.map).tripId,
                            source.dayId, sourceRoute = "A_SDK")
                    }
                }, modifier = Modifier.fillMaxSize().systemBarsPadding(),
                sdkSession = model.amapSdk, sdkConsent = sdkConsent, sdkConsentBusy = sdkConsentBusy, saveSdkConsent = ::saveSdkConsent,
                onLeaveTest = { leaving ->
                    if (leaving.provider == testProvider) connectionOutcome(leaving, leaving = true)?.let {
                        finishConnection(entryKey, leaving.provider, it)
                    }
                },
                onLibraryImport = if (settingsRoute.isLibrarySettings) {
                    { openLibraryStage(JournalScreen.LibraryImportSource, LibraryStage.import_source) }
                } else null,
                onLibraryManage = if (settingsRoute.isLibrarySettings) {
                    { openLibraryStage(JournalScreen.LibraryManageTrips, LibraryStage.manage_trips) }
                } else null)
        }
        }
        return
    }
    val handoffRoute = navigation.current?.takeIf { it.screen == JournalScreen.SingleHandoff }
    if (handoffRoute != null) {
        pages.SaveableStateProvider(handoffRoute.entryId) {
            SingleHandoffPage(handoffRoute.handoffDestination!!, handoffRoute.handoffMode!!, ::close,
                onReturnMap = {
                    close()
                    val journey = navigation.current?.takeIf { it.screen == JournalScreen.DayJourney }
                    if (journey != null) returnJourneyToMap(journey, journey.tripId!!, journey.dayId)
                    else if (navigation.current?.screen == JournalScreen.DayRoute) close()
                },
                modifier = Modifier.fillMaxSize().systemBarsPadding())
        }
        return
    }
    val journeyRoute = navigation.current?.takeIf { it.screen == JournalScreen.DayJourney }
    if (journeyRoute != null) {
        pages.SaveableStateProvider(journeyRoute.entryId) {
            DayJourneyPage(model.dayJourneyActions, journeyRoute.tripId!!, journeyRoute.dayId, ::close,
                onMap = { actualTrip, actualDay -> returnJourneyToMap(journeyRoute, actualTrip, actualDay) },
                onArrange = { actualTrip, actualDay -> navigation.open(JournalScreen.DayArrange, actualTrip, actualDay) },
                onAppUnavailable = { destination, mode -> navigation.open(JournalScreen.SingleHandoff, journeyRoute.tripId, journeyRoute.dayId,
                    handoffDestination = destination, handoffMode = mode) }, modifier = Modifier.fillMaxSize().systemBarsPadding())
        }
        return
    }
    val dayRoute = navigation.current?.takeIf { it.screen == JournalScreen.DayRoute }
    val mapRoute = navigation.current?.takeIf { it.screen == JournalScreen.EventMap }
        ?: if (dayRoute != null) navigation.stack.dropLast(1).lastOrNull()?.takeIf { it.screen == JournalScreen.EventMap } else null
    if (mapRoute != null) {
        Box(Modifier.fillMaxSize()) {
            pages.SaveableStateProvider(mapRoute.entryId) { mapContent(mapRoute.tripId, mapRoute.dayId, mapRoute.eventId, mapRoute) }
            if (dayRoute != null) dayRoutePanel(dayRoute)
        }
        return
    }
    if (navigation.current?.screen == JournalScreen.DefaultNavigation) {
        DefaultNavigationPage(model.preferences, ::close, Modifier.fillMaxSize().systemBarsPadding())
        return
    }
    val libraryRoute = navigation.current
    val libraryStage = libraryRoute?.screen?.libraryStage()
    if (libraryRoute != null && libraryStage != null) {
        pages.SaveableStateProvider(libraryRoute.entryId) {
            libraryContent(libraryRoute.libraryEntryId ?: navigation.entryKey(libraryRoute), libraryRoute.sourceRoute, libraryStage, true)
        }
        return
    }
    val exportPreview = navigation.current?.takeIf { it.screen == JournalScreen.AgentExportPreview }
    val exportTarget = exportPreview?.let { route ->
        agentHost.preview?.takeIf { it.first == navigation.entryKey(route) && archive?.currentId == route.conversationId }
            ?.second
    }
    val exportArtifact = exportTarget?.artifact
    if (exportPreview != null && exportArtifact != null) {
        // Keep the same chat composition and list state under the preview's modal window.
        pages.SaveableStateProvider(exportPreview.entryId) {
            val owner = exportPreview.conversationId
            val cardId = exportTarget.artifactCardId
            val runId = exportTarget.artifactRunId
            ExistingArtifactPreviewPage(ctx, navigation.entryKey(exportPreview), exportArtifact, ::close,
                saveOnOpen = exportTarget.action == "save-artifact",
                recordSave = if (owner != null && cardId != null && runId != null) ({ destination ->
                    model.conversationActions.recordArtifactSave(owner, cardId, runId, exportArtifact.localId, destination)
                }) else null)
        }
    }
    val chatRoute = if (exportArtifact != null) navigation.stack.getOrNull(navigation.stack.lastIndex - 1) else navigation.current
    val handoff = chatRoute?.takeIf { it.screen == JournalScreen.ExploreHandoff }
    if (handoff != null) {
        if (isChatHandoff(handoff)) {
            pages.SaveableStateProvider(handoff.entryId) { exploreContent(handoff) }
        } else {
            WarmFormPage("探索", onBack = ::close) {
                Text("请从导入页面重新打开会话")
                WarmActionButton("返回导入", ::close)
            }
        }
        return
    }
    val mediaRoute = navigation.current?.takeIf { it.screen == JournalScreen.Media }
    if (mediaRoute != null) {
        pages.SaveableStateProvider(mediaRoute.entryId) {
            var closeError by rememberSaveable { mutableStateOf("") }
            suspend fun finishPhoto() {
                val ended = withContext(Dispatchers.IO) { model.media.invalidateSession(mediaRoute.mediaSessionId!!) }
                if (navigation.current?.entryId != mediaRoute.entryId) return
                if (ended.durable) {
                    mediaRoute.libraryEntryId?.let(library::finishHandoff)
                    close()
                    if (!ended.result.accepted) rootSnackbar.showSnackbar(ended.result.message)
                } else closeError = ended.result.message
            }
            Column(Modifier.fillMaxSize()) {
            if (closeError.isNotEmpty()) {
                Text(closeError, Modifier.fillMaxWidth().systemBarsPadding().padding(16.dp), color = MaterialTheme.colorScheme.error)
                Action("重试关闭") { scope.launch { finishPhoto() } }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
            MediaPage(ctx, model.media, mediaRoute.mediaSessionId!!, labels = { request ->
                val target = request.target
                val cover = when (target) {
                    is MediaTarget.TripCover -> trips.find { it.getString("id") == target.tripId }
                    is MediaTarget.DraftCover -> if (target.draftId == mediaRoute.libraryDraftId &&
                        mediaRoute.libraryEntryId?.let(library::isEntry) == true) {
                        library.draft()?.takeIf { it.optString("id") == target.draftId }
                    } else null
                    else -> null
                }
                if (cover == null) MediaPreviewLabels("") else {
                    MediaPreviewLabels(cover.title(), tripCoverSubtitle(cover),
                        assessmentLabel = "时间评估".takeIf { target is MediaTarget.TripCover })
                }
            }, onCancelled = { request ->
                if (navigation.current?.entryId == mediaRoute.entryId && (request == null || request.id == mediaRoute.mediaSessionId)) {
                    scope.launch { finishPhoto() }
                }
            }, onFinished = { result ->
                val request = when (result) {
                    is MediaApplyResult.Applied -> result.request
                    is MediaApplyResult.Prepared -> result.request
                    is MediaApplyResult.Rejected -> null
                }
                if (request?.id == mediaRoute.mediaSessionId && navigation.current?.entryId == mediaRoute.entryId) {
                    scope.launch {
                        if (result is MediaApplyResult.Prepared) {
                            val target = result.request.target as? MediaTarget.DraftCover
                            val owner = mediaRoute.libraryEntryId
                            val draft = mediaRoute.libraryDraftId
                            if (owner == null || draft == null || target?.draftId != draft || !library.isEntry(owner) || library.draft()?.optString("id") != draft) {
                                closeError = "原导入草稿已变更，请返回导入页面"
                                return@launch
                            }
                            library.acceptDraftCover(owner, draft, result.assetId)
                            if (!library.flushDraft()) { closeError = "草稿暂时无法保存，请重试使用图片"; return@launch }
                            if (navigation.current?.entryId != mediaRoute.entryId || !library.isEntry(owner) ||
                                library.draft()?.optString("id") != draft || library.state.draftCoverAssetId != result.assetId) return@launch
                        }
                        finishPhoto()
                    }
                }
            })
            }
            }
        }
        return
    }
    val itineraryRoute = navigation.current?.takeIf { it.screen == JournalScreen.Itinerary }
    if (itineraryRoute != null) {
        BackHandler(itineraryOwner().page == ItineraryPage.H01) { close() }
        pages.SaveableStateProvider(itineraryRoute.entryId) { itineraryContent(itineraryRoute.tripId!!, itineraryRoute.dayId) }
        return
    }
    val agentPreview = navigation.current?.takeIf { exportArtifact == null && it.screen.isAgentPreview }
    if (agentPreview != null) {
        val entryKey = navigation.entryKey(agentPreview)
        val target = agentHost.preview?.takeIf { it.first == entryKey }?.second
        BackHandler { close() }
        pages.SaveableStateProvider(agentPreview.entryId) {
            when {
                agentPreview.screen == JournalScreen.AgentExportPreview ->
                    WarmFormPage("预览已结束", onBack = ::close) { Text("请返回会话，再次打开原结果") }
                target?.artifact != null -> JournalAgentArtifactPreview(ctx, target.artifact, ::close)
                target?.draftCardId != null -> {
                    val conversation = archive?.conversations?.firstOrNull { it.id == agentPreview.conversationId }
                    val card = conversation?.cards?.firstOrNull { it.id == target.draftCardId }
                    if (card == null) WarmFormPage("调整草稿", onBack = ::close) { Text("原草稿已不存在") }
                    else {
                        val draftId = JSONObject(requireNotNull(target.draftJson)).getString("id")
                        val imported = ToolRegistry.librarySource(conversation)
                        val example = imported?.optBoolean("exampleDraft") == true && imported.optString("draftId") == draftId
                        val latest = model.toolRegistry.resolveCardAction(card, "preview-trip-draft")
                        val request = draftRequests.firstOrNull { pending ->
                            pending.conversationId == agentPreview.conversationId &&
                                pending.kind in setOf(AgentSystemKind.photo, AgentSystemKind.confirmation) &&
                                JSONObject(pending.payloadJson).optString("draftId") == draftId && model.agent.isPending(pending)
                        }
                        ExploreDraftPage(card, latest, explore, model.assets, example, request, onRequest = { pending ->
                            if (!workspaceBusy) scope.launch {
                                if (explore.beginHost(pending, preferredModel.orEmpty()) && navigation.current?.entryId == agentPreview.entryId) {
                                    agentHost.nativeEntryKey = entryKey
                                    agentHost.nativeEffectId = pending.effectId
                                }
                            }
                        }, onBack = ::close)
                    }
                }
                else -> WarmFormPage("预览已结束", onBack = ::close) { Text("请返回会话，再次打开原结果") }
            }
        }
        return
    }
    val historyRoute = navigation.current?.takeIf { it.screen == JournalScreen.History }
    if (historyRoute != null) {
        pages.SaveableStateProvider(historyRoute.entryId) {
            ConversationHistoryScreen(model.conversationActions, ::close, onOpenConversation = { actualId ->
                if (workspaceBusy) return@ConversationHistoryScreen
                close()
                val caller = navigation.current?.takeIf { it.screen == JournalScreen.ExploreHandoff }
                if (caller != null) navigation.selectRouteConversation(actualId)
                val context = navigation.selections.getValue(WarmRootDestination.explore)
                navigation.select(context.copy(conversationId = actualId), WarmRootDestination.explore)
                if (caller == null) navigation.selectRoot(WarmRootDestination.explore)
            }, modifier = Modifier.fillMaxSize().systemBarsPadding())
        }
        return
    }
    val nameRoute = navigation.current?.takeIf { it.screen == JournalScreen.RenameTrip }
    if (nameRoute != null) {
        BackHandler { close() }
        val namedTrip = trips.find { it.getString("id") == nameRoute.tripId }
        pages.SaveableStateProvider(nameRoute.entryId) {
            if (namedTrip == null) {
                WarmFormPage("编辑名称", onBack = ::close) { Text("行程已移除") }
            } else {
                val initialName = rememberSaveable { namedTrip.title() }
                var name by rememberSaveable { mutableStateOf(initialName) }
                var nameError by rememberSaveable { mutableStateOf("") }
                WarmNamePage("行程名称", name, { name = it; nameError = "" }, onDone = {
                    if (name == initialName) close() else {
                        val result = actions.updateTrip(namedTrip.getString("id"), title = name)
                        if (result.accepted) close() else nameError = result.message.ifBlank { "名称未保存" }
                    }
                }, onBack = ::close)
            }
        }
        return
    }
    val planRoute = navigation.current?.takeIf { it.screen in listOf(JournalScreen.Assessment,
        JournalScreen.DayBoundaries, JournalScreen.DayArrange, JournalScreen.DayTransport) }
    if (planRoute != null) {
        pages.SaveableStateProvider(planRoute.entryId) {
            val planTripId = requireNotNull(planRoute.tripId)
            val extensions by model.presentation.raw.collectAsStateWithLifecycle()
            val cover = remember(extensions, planTripId) {
                model.presentation.cover(planTripId)?.let(model.assets::file)
            }
            fun openOverviewChild(screen: JournalScreen) {
                if (workspaceBusy || navigation.current?.entryId != planRoute.entryId) return
                navigation.replacePlan(JournalScreen.Assessment, planTripId, planRoute.dayId)
                navigation.open(screen, planTripId, planRoute.dayId, sourceRoute = JournalScreen.Assessment.pageId)
            }
            fun selectOverviewRoot(destination: WarmRootDestination) {
                if (workspaceBusy || navigation.current?.entryId != planRoute.entryId) return
                while (navigation.current != null) close()
                when (destination) {
                    WarmRootDestination.trip -> {
                        navigation.select(RootSelection(planTripId, planRoute.dayId), destination)
                        if (itinerary.page != ItineraryPage.H01) itinerary.dismissMissing()
                    }
                    WarmRootDestination.map -> navigation.syncMapTabFromTrip(planTripId, planRoute.dayId)
                    else -> Unit
                }
                switchRoot(destination)
            }
            val overviewHost = DayPlanOverviewHost(
                cover = cover,
                onMap = { openOverviewChild(JournalScreen.EventMap) },
                onSettings = { openOverviewChild(JournalScreen.TripSettings) },
                onSchedule = { selectOverviewRoot(WarmRootDestination.trip) },
                onSelectRoot = ::selectOverviewRoot,
            )
            DayPlanPage(ctx, model.dayPlanActions, model.amap, planTripId, planRoute.dayId, planRoute.sourceRoute,
                onBack = { if (navigation.current?.entryId == planRoute.entryId) close() },
                onSelectDay = { selectedDay -> navigation.replacePlan(JournalScreen.Assessment, planTripId, selectedDay) },
                onAssess = { tripId, dayId, _ ->
                    navigation.replacePlan(JournalScreen.Assessment, tripId, dayId)
                    navigation.open(JournalScreen.AssessmentResult, tripId, dayId)
                },
                onViewEvent = { tripId, dayId, eventId ->
                    detail(tripId, dayId, eventId, DetailOrigin.H01)
                },
                onConfigureMap = { navigation.open(JournalScreen.Services) },
                assessmentContent = { tripId, dayId -> DayAssessmentContent(model.dayPlanService, tripId, dayId) },
                entry = when (planRoute.screen) {
                    JournalScreen.DayBoundaries -> DayPlanPageKind.boundaries
                    JournalScreen.DayArrange -> DayPlanPageKind.stay
                    JournalScreen.DayTransport -> DayPlanPageKind.transport
                    else -> DayPlanPageKind.overview
                }, focusFromEventId = planRoute.eventId.takeIf { planRoute.screen == JournalScreen.DayTransport },
                focusTransportLeg = planRoute.transportLeg,
                overviewHost = overviewHost,
                onSelectStayDay = { selectedDay -> navigation.replacePlan(JournalScreen.DayArrange, planTripId, selectedDay) })
        }
        return
    }
    val resultRoute = navigation.current?.takeIf { it.screen == JournalScreen.AssessmentResult }
    if (resultRoute != null) {
        pages.SaveableStateProvider(resultRoute.entryId) {
            AssessmentResultPage(model.dayPlanService, resultRoute.tripId!!, resultRoute.dayId, ::close,
                onViewSchedule = { tripId, dayId ->
                    while (navigation.current != null) close()
                    if (report(actions.selectTrip(tripId))) {
                        navigation.select(RootSelection(tripId, dayId), WarmRootDestination.trip)
                        navigation.selectRoot(WarmRootDestination.trip)
                    }
                },
                onOverview = { tripId, dayId ->
                    if (!workspaceBusy && navigation.current?.entryId == resultRoute.entryId) {
                        close()
                        val current = navigation.current
                        if (current?.screen != JournalScreen.Assessment || current.tripId != tripId || current.dayId != dayId)
                            navigation.open(JournalScreen.Assessment, tripId, dayId)
                    }
                },
                onEditDay = { tripId, dayId -> close(); navigation.open(JournalScreen.DayBoundaries, tripId, dayId) },
                onArrange = { tripId, dayId -> close(); navigation.replacePlan(JournalScreen.DayArrange, tripId, dayId) },
                onUpdateTransport = { tripId, dayId, leg ->
                    if (!workspaceBusy && navigation.current?.entryId == resultRoute.entryId)
                        navigation.open(JournalScreen.DayTransport, tripId, dayId, transportLeg = leg)
                },
                modifier = Modifier.systemBarsPadding())
        }
        return
    }
    val libraryShare = navigation.current?.takeIf { it.screen == JournalScreen.Share && it.sourceRoute == "L06" }
    if (libraryShare != null) {
        pages.SaveableStateProvider(libraryShare.entryId) {
            ArtifactPage(ctx, model.artifacts, navigation.entryKey(libraryShare), libraryShare.tripId, libraryShare.dayId, ::close)
        }
        return
    }
    val display = LocalDisplayPreferences.current
    Column(Modifier.fillMaxSize().background(paper)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            roots.SaveableStateProvider(navigation.root.name) {
                if (navigation.root == WarmRootDestination.trip && trip != null) {
                    itineraryContent(trip.getString("id"), navigation.selection.dayId,
                        bottomBar = {
                            WarmRootBar(navigation.root, onSelect = { destination ->
                                if (destination == WarmRootDestination.map && !workspaceBusy) {
                                    navigation.syncMapTabFromTrip(trip.getString("id"), navigation.selection.dayId)
                                }
                                switchRoot(destination)
                            })
                        })
                } else if (navigation.root == WarmRootDestination.map && trip != null) {
                    mapContent(trip.getString("id"), navigation.selection.dayId, navigation.selection.eventId, null)
                } else if (navigation.root == WarmRootDestination.library) {
                    libraryContent(navigation.rootEntryKey(WarmRootDestination.library), "L06", LibraryStage.library, false)
                } else if (navigation.root == WarmRootDestination.explore) {
                    exploreContent()
                } else Column(Modifier.fillMaxSize().padding(horizontal = display.horizontalGapDp.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(display.verticalGapDp.dp)) {
                    Heading(when (navigation.root) {
                        WarmRootDestination.trip, WarmRootDestination.map -> trip?.title() ?: navigation.root.label
                        else -> navigation.root.label
                    })
                    if (trip != null && navigation.root in listOf(WarmRootDestination.trip, WarmRootDestination.map)) {
                        Text(trip.optString("city") + " · ${days.size} 天", style = MaterialTheme.typography.bodySmall)
                        Strip {
                            FilterChip(navigation.selection.dayId == null, { navigation.selectDay(null) }, label = { Text("全部") })
                            days.forEachIndexed { index, day ->
                                FilterChip(navigation.selection.dayId == day.getString("id"), { navigation.selectDay(day.getString("id")) },
                                    label = { Text("Day ${index + 1}") })
                            }
                            FilterChip(navigation.selection.dayId == "", { navigation.selectDay("") }, label = { Text("未排期") })
                        }
                    }
                    if (message.isNotEmpty()) Text(message, color = clay, style = MaterialTheme.typography.bodySmall)
                    Strip {
                        Action("工具") { navigation.open(JournalScreen.Tools) }
                        if (trip != null) Action("行程设置") { navigation.open(JournalScreen.TripSettings) }
                    }
                    when (navigation.root) {
                        WarmRootDestination.trip -> {
                            Text("还没有行程")
                            Action("新建行程") { navigation.open(JournalScreen.NewTrip) }
                            Action("导入行程") { navigation.open(JournalScreen.Guide) }
                            Action("备份与恢复") { openBackup() }
                        }
                        WarmRootDestination.map -> Text("还没有可查看的行程")
                        WarmRootDestination.explore -> Unit // ExploreChatPage owns its complete page above.
                        WarmRootDestination.library -> Unit // The real LibraryPage is composed above.
                    }
                }
            }
        }
        if ((navigation.root == WarmRootDestination.explore && !exploreImeVisible) || (navigation.root in listOf(WarmRootDestination.trip, WarmRootDestination.map) && trip == null))
            WarmRootBar(navigation.root, ::switchRoot)
    }
    if (exportArtifact != null) return
    val activeRoute = navigation.current ?: return
    val deletionRoute = activeRoute.takeIf { it.screen == JournalScreen.DeleteTrip }
    val managementRoute = deletionRoute?.let { deletion ->
        navigation.stack.getOrNull(navigation.stack.lastIndex - 1)?.takeIf {
            it.screen == JournalScreen.TripManagement && it.tripId == deletion.tripId
        }
    }
    val route = managementRoute ?: activeRoute
    if (route.screen == JournalScreen.DayRoute) { dayRoutePanel(route); return }
    val target = trips.find { it.getString("id") == route.tripId }
    val targetDays = target?.getJSONArray("days")?.let(::objects).orEmpty()
    val targetDay = targetDays.find { it.getString("id") == route.dayId }
    pages.SaveableStateProvider(route.entryId) {
        fun finish(result: MutationResult): MutationResult { if (report(result)) close(); return result }
        when (route.screen) {
            JournalScreen.History, JournalScreen.Assessment, JournalScreen.AssessmentResult,
            JournalScreen.DayBoundaries, JournalScreen.DayArrange, JournalScreen.DayTransport,
            JournalScreen.Itinerary, JournalScreen.Media, JournalScreen.EventMap, JournalScreen.Services,
            JournalScreen.TripSettings, JournalScreen.AssistantSettings, JournalScreen.DefaultNavigation,
            JournalScreen.NewTrip, JournalScreen.Guide, JournalScreen.LibraryImportSource, JournalScreen.LibraryManageTrips, JournalScreen.ExploreHandoff,
            JournalScreen.DayRoute, JournalScreen.SingleHandoff, JournalScreen.DayJourney, JournalScreen.AgentPreview, JournalScreen.AgentExportPreview,
            JournalScreen.DisplaySettings, JournalScreen.ConnectionTest, JournalScreen.RenameTrip -> Unit // Own their complete page above.
            JournalScreen.EventEdit -> if (target != null && (route.dayId == "" || targetDay != null)) {
                val events = targetDay?.getJSONArray("events") ?: target.getJSONArray("unscheduled")
                val event = objects(events).find { it.getString("id") == route.eventId }
                if (route.eventId == null || event != null) EventEditor(ctx, target, targetDays,
                    if (targetDay == null) targetDays.size else targetDays.indexOf(targetDay), events, event,
                    drafts.edit(target, event, route.dayId!!), ::close,
                    showMap = { navigation.open(JournalScreen.EventMap, route.tripId, route.dayId, route.eventId) },
                    move = { delta -> finish(actions.shiftEvent(route.tripId!!, route.dayId!!, route.eventId.orEmpty(), delta)) },
                    remove = { finish(actions.removeEvent(route.tripId!!, route.dayId!!, route.eventId.orEmpty())) },
                    save = { finish(actions.saveEvent(route.tripId!!, it)) })
            }
            JournalScreen.TripManagement, JournalScreen.Days -> {
                val editingDays = route.screen == JournalScreen.Days
                val initialCity = rememberSaveable { target?.optString("city").orEmpty() }
                var name by rememberSaveable { mutableStateOf("") }
                var city by rememberSaveable { mutableStateOf(initialCity) }
                BackHandler(enabled = deletionRoute == null) { close() }
                WarmFormPage(if (editingDays) "管理日期" else "管理当前行程", onBack = ::close, centerTitle = true) {
                    if (message.isNotEmpty()) Text(message, color = clay)
                    if (target != null) WarmCard {
                        Text(target.title(), style = MaterialTheme.typography.titleSmall)
                        val subtitle = if (editingDays) {
                            when (route.dayId) {
                                null -> "全部"
                                "" -> "未排期"
                                else -> "Day ${targetDays.indexOf(targetDay) + 1}"
                            }
                        } else "${target.optString("city")} · ${targetDays.size}天"
                        Text(subtitle, style = MaterialTheme.typography.bodySmall)
                    }

                    if (editingDays && target != null) {
                        Field(name, "日期名称") { name = it }
                        val targetId = target.getString("id")
                        WarmActionButton("添加一天", {
                            val result = actions.addDay(targetId, name)
                            if (report(result)) {
                                val selection = navigation.selections.getValue(route.sourceRoot)
                                navigation.select(selection.copy(dayId = requireNotNull(result.entityId), eventId = null), route.sourceRoot)
                                close()
                            }
                        }, Modifier.fillMaxWidth(), enabled = !workspaceBusy && name.isNotBlank())
                        if (targetDay != null) {
                            val dayId = targetDay.getString("id")
                            LibraryActionRow("重命名当天", WarmIcons.edit,
                                { finish(actions.updateDay(targetId, dayId, name)) },
                                enabled = !workspaceBusy && name.isNotBlank(), showChevron = true)
                            if (targetDays.size > 1) LibraryActionRow("移除当天，地点转入未排期", WarmIcons.trash,
                                {
                                    if (report(actions.removeDay(targetId, dayId))) {
                                        val remaining = targetDays.first { it.getString("id") != dayId }.getString("id")
                                        navigation.replaceRemovedDay(targetId, dayId, remaining)
                                        close()
                                    }
                                },
                                enabled = !workspaceBusy, showChevron = true)
                        }
                    }
                    if (!editingDays && target != null) {
                        WarmInput(city, { city = it }, "城市")
                        LibraryActionRow("保存城市", WarmIcons.check, {
                            finish(actions.updateTrip(target.getString("id"), city = city.takeIf { it != initialCity }))
                        }, enabled = !workspaceBusy, showChevron = true)
                        LibraryActionRow("修改封面", LibraryIcons.photo, {
                            if (!mediaOpening) {
                                mediaOpening = true
                                scope.launch {
                                    try {
                                        val session = withContext(Dispatchers.IO) { model.media.beginPhotoSelection(MediaTarget.TripCover(target.getString("id")), route.screen.pageId) }
                                        if (navigation.current?.entryId == route.entryId)
                                            navigation.open(JournalScreen.Media, target.getString("id"), route.dayId, mediaSessionId = session.request.id)
                                        else {
                                            val ended = withContext(Dispatchers.IO) { model.media.invalidateSession(session.request.id) }
                                            if (!ended.result.accepted) rootSnackbar.showSnackbar(ended.result.message)
                                        }
                                    } catch (_: IOException) { message = "照片流程无法打开，原封面已保留" }
                                    finally { mediaOpening = false }
                                }
                            }
                        }, enabled = !workspaceBusy && !mediaOpening, showChevron = true)
                        if (route.dayId != "") LibraryActionRow("时间安排", WarmIcons.clock,
                            { navigation.open(JournalScreen.Assessment, route.tripId, route.dayId) },
                            enabled = !workspaceBusy, showChevron = true)
                        LibraryActionRow("管理日期", WarmIcons.trip,
                            { navigation.open(JournalScreen.Days, route.tripId, route.dayId) },
                            enabled = !workspaceBusy, showChevron = true)
                        LibraryActionRow("工具", WarmIcons.settings,
                            { navigation.open(JournalScreen.Tools, route.tripId, route.dayId) },
                            enabled = !workspaceBusy, showChevron = true)
                        LibraryActionRow("导出与分享", LibraryIcons.share,
                            { navigation.open(JournalScreen.Share, route.tripId, route.dayId) },
                            enabled = !workspaceBusy, showChevron = true)
                        LibraryActionRow("删除这条路线", WarmIcons.trash,
                            { navigation.open(JournalScreen.DeleteTrip, route.tripId, route.dayId) },
                            enabled = !workspaceBusy, showChevron = true)
                    }
                }
            }
            JournalScreen.DeleteTrip -> Unit
            JournalScreen.Share -> ArtifactPage(ctx, model.artifacts, navigation.entryKey(route), route.tripId, route.dayId, ::close)
            JournalScreen.Import -> DialogPage("替换当前工作区？", ::close) {
                val entryKey = coreHandoffEntry(navigation.stack.dropLast(1).lastOrNull())
                if (message.isNotEmpty()) Text(message, color = clay)
                incoming?.let { candidate ->
                    objects(candidate.getJSONArray("trips")).forEach { Text(it.title() + " · ${it.getJSONArray("days").length()} 天") }
                    if (workspaceBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Action("保存恢复点并导入") {
                        if (!workspaceBusy) {
                            scope.launch {
                                try {
                                    val replaced = if (entryKey == null) replaceCore(candidate, true)
                                    else replacement.replaceCore(model, candidate, true, entryKey)
                                    if (report(replaced)) { incoming = null; importUri = null }
                                } catch (_: IOException) { message = "导入无法完成，请重试" }
                            }
                        }
                    }
                }
            }
            JournalScreen.Tools -> {
                val entryKey = coreHandoffEntry(route)
                val request = entryKey?.let(replacement::handoff)
                val managedTrip = route.sourceRoute == JournalScreen.TripManagement.pageId
                if (request != null) DialogPage("行程工具", ::close) {
                    if (message.isNotEmpty()) Text(message, color = clay)
                    when (request.workspaceOperation()) {
                        AgentWorkspaceOperation.importJson -> Action("导入工作区 JSON") { pickCoreFile(entryKey) }
                        AgentWorkspaceOperation.restoreCore -> {
                            if (store.restoreFile.exists()) Action("恢复上次导入前的工作区") { previewCoreRecovery(entryKey) }
                            else {
                                Text("没有可用的核心恢复点。")
                                LaunchedEffect(entryKey) { replacement.finishWorkspaceHandoff(model, requireNotNull(entryKey), AgentWorkspaceOutcome.failed) }
                            }
                        }
                        else -> error("Not a core workspace handoff")
                    }
                } else {
                    @Composable
                    fun tool(label: String, icon: ImageVector, action: () -> Unit) {
                        if (managedTrip) LibraryActionRow(label, icon, action, enabled = !workspaceBusy, showChevron = true)
                        else Action(label, action)
                    }
                    val toolsContent: @Composable ColumnScope.() -> Unit = {
                        if (!managedTrip) tool("服务配置", WarmIcons.settings) { navigation.open(JournalScreen.Services) }
                        tool("新建路线", WarmIcons.plus) { navigation.open(JournalScreen.NewTrip) }
                        if (managedTrip) tool("AI 攻略", WarmIcons.explore) { navigation.open(JournalScreen.Guide) }
                        tool("导出与分享", LibraryIcons.share) {
                            if (managedTrip) navigation.open(JournalScreen.Share, route.tripId, route.dayId)
                            else navigation.open(JournalScreen.Share)
                        }
                        if (target != null) tool("修改路线", WarmIcons.edit) {
                            if (managedTrip) navigation.open(JournalScreen.TripSettings, route.tripId, route.dayId)
                            else navigation.open(JournalScreen.TripSettings)
                        }
                        if (managedTrip) tool("服务配置", WarmIcons.settings) { navigation.open(JournalScreen.Services) }
                        else tool("AI 攻略", WarmIcons.explore) { navigation.open(JournalScreen.Guide) }
                        tool("备份与恢复", LibraryIcons.restore) { openBackup() }
                        tool("导入工作区 JSON", LibraryIcons.file) { pickCoreFile() }
                        tool("导出工作区 JSON", LibraryIcons.download) { sendFile.launch("随行手账.json") }
                        tool("系统分享 JSON", LibraryIcons.share) {
                            val file = File(ctx.cacheDir, "shared/随行手账.json")
                            file.parentFile!!.mkdirs()
                            try {
                                writeAtomic(file, export(workspace))
                                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
                                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json")
                                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "分享可编辑行程"))
                            } catch (_: IOException) { message = "分享失败，请重试" }
                        }
                        if (store.restoreFile.exists()) tool("恢复上次导入前的工作区", LibraryIcons.restore) { previewCoreRecovery() }
                    }
                    if (managedTrip) {
                        BackHandler { close() }
                        WarmFormPage("行程工具", onBack = ::close, centerTitle = true, content = toolsContent)
                    } else DialogPage("行程工具", ::close, body = toolsContent)
                }
            }
        }
    }
    if (deletionRoute != null && target != null) {
        TripDeletion(target.title(), onCancel = ::close, onDelete = {
            if (report(actions.deleteTrip(target.getString("id")))) {
                close()
                if (managementRoute != null) close()
            }
        }, enabled = !workspaceBusy)
    }
}

@Composable
private fun DayAssessmentContent(service: DayPlanService, tripId: String, dayId: String?) {
    val current by service.changes.collectAsStateWithLifecycle()
    if (dayId == null) {
        val summary = remember(current, tripId) { service.evaluateTrip(tripId) }
        val days = objects(summary.getJSONArray("days"))
        if (days.isEmpty()) Text("暂无可评估的日期")
        days.forEach { day ->
            Text(day.getString("dayTitle"), style = MaterialTheme.typography.titleSmall)
            Text(if (!day.getBoolean("latest")) "评估待更新"
                else day.getString("summary"), style = MaterialTheme.typography.bodySmall)
        }
    } else {
        val assessment = remember(current, tripId, dayId) { service.evaluateDay(tripId, dayId) }
        AssessmentSummary(assessment)
    }
}
