package me.travel.journal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import me.travel.journal.data.AppPrivacy
import me.travel.journal.data.AppPrivacyChoice
import me.travel.journal.ui.map.revokeAmapSdkAuthorization
import okhttp3.OkHttpClient
import java.io.File
import me.travel.journal.data.WorkspaceStore
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.PreferencesStore
import me.travel.journal.data.AssetStore
import me.travel.journal.data.PresentationStore
import me.travel.journal.data.ProfileStore
import me.travel.journal.data.ConversationStore
import me.travel.journal.data.DayJourneyStore
import me.travel.journal.data.Provider
import me.travel.journal.application.WorkspaceActions
import me.travel.journal.application.BackupActions
import me.travel.journal.application.ConversationActions
import me.travel.journal.application.ArtifactActions
import me.travel.journal.application.DayPlanService
import me.travel.journal.application.DayPlanActions
import me.travel.journal.application.MediaActions
import me.travel.journal.application.ImportActions
import me.travel.journal.application.ProfileActions
import me.travel.journal.application.NavigationActions
import me.travel.journal.application.DayRouteActions
import me.travel.journal.application.DayJourneyActions
import me.travel.journal.agent.AgentRunner
import me.travel.journal.agent.ToolRegistry
import me.travel.journal.services.AmapClient
import me.travel.journal.services.DeepSeekClient
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.navigation.WorkspaceReplacementModel

class JournalModel(app: Application) : AndroidViewModel(app) {
    val credentials = CredentialStore(app.filesDir)
    val preferences = PreferencesStore(app)
    val appPrivacy = AppPrivacy(app, preferences, viewModelScope)
    private val providerHttp = OkHttpClient.Builder().addInterceptor { chain ->
        if (!appPrivacy.allowsNetwork()) throw IOException("仅离线使用")
        chain.proceed(chain.request())
    }.build()
    val assets = AssetStore(app.filesDir)
    val presentation = PresentationStore(app.filesDir, assets)
    val profiles = ProfileStore(app.filesDir, assets)
    val workspace = WorkspaceStore(File(app.filesDir, "workspace.json"), File(app.filesDir, "restore.json")) {
        app.assets.open("beijing.json").bufferedReader().use { it.readText() }
    }
    val actions = WorkspaceActions(workspace, presentation)
    val backup = BackupActions(app.filesDir, workspace, presentation)
    val conversations = ConversationStore(app.filesDir)
    val conversationActions = ConversationActions(conversations, workspace)
    val artifacts = ArtifactActions(app, workspace, presentation)
    val dayPlanService = DayPlanService(workspace)
    val amap = AmapClient(webKey = { credentials.withCredential(Provider.AMapWeb) { it } },
        client = providerHttp, networkAllowed = appPrivacy::allowsNetwork)
    val dayPlanActions = DayPlanActions(workspace)
    val media = MediaActions(app.filesDir, assets, actions, presentation, profiles)
    val imports = ImportActions(actions)
    val deepSeek = DeepSeekClient(credentials, providerHttp.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false).build(),
        networkAllowed = appPrivacy::allowsNetwork)
    val profileActions = ProfileActions(profiles)
    val navigationActions = NavigationActions(workspace, preferences)
    val amapSdk = AmapSdkSession(appPrivacy::allowsNetwork) { credentials.withCredential(Provider.AMapSdk) { it } }

    suspend fun saveAppPrivacy(choice: AppPrivacyChoice) = appPrivacy.save(choice).also { result ->
        if (result.accepted && choice == AppPrivacyChoice.Offline) {
            appPrivacy.mode.first { !it.allowsNetwork }
            providerHttp.dispatcher.cancelAll()
            if (amapSdk.hasStarted) revokeAmapSdkAuthorization(getApplication<Application>())
        }
    }
    val replacements = WorkspaceReplacementModel()
    val dayRouteActions = DayRouteActions(workspace)
    val dayJourneyStore = DayJourneyStore(app.filesDir)
    val dayJourneyActions = DayJourneyActions(workspace, dayRouteActions, dayJourneyStore)
    val toolRegistry = ToolRegistry(actions, presentation, conversationActions, dayPlanActions, dayPlanService,
        imports, artifacts, media, profileActions, preferences, credentials, navigationActions, dayRouteActions, dayJourneyActions)
    val agent = AgentRunner(conversationActions, actions, dayPlanService, media, credentials, deepSeek, registry = toolRegistry)
}
