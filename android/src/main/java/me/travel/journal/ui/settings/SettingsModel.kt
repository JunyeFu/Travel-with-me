package me.travel.journal.ui.settings

import android.content.Context
import android.os.Bundle
import com.amap.api.services.core.AMapException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.obj
import me.travel.journal.objects
import me.travel.journal.services.*
import me.travel.journal.services.deepseek.*
import me.travel.journal.ui.map.AmapPrivacyConsent
import me.travel.journal.ui.map.AmapSdkAuthorization
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.map.AmapSdkState
import me.travel.journal.ui.map.verifyAmapSdkKey
import org.json.JSONArray

enum class SettingsPage { P09, K10, A_SETTINGS, A_DISPLAY, A_AVATAR, A_NAME, A_KEY, A_MODEL, A_TEST, A_SDK }
enum class SettingsEntry { Assistant, Trip, Services }
data class SettingsSource(val route: String, val tripId: String? = null, val dayId: String? = null,
    val conversationId: String? = null, val runId: String? = null)
data class NameDraft(val original: String?, val value: String)
enum class TestPhase { Idle, Running, NotConfigured, NeedsInput, Ready, Cancelled, Failed }
data class ServiceTest(val provider: Provider, val phase: TestPhase, val message: String, val modelId: String? = null,
    val resultDetail: String? = null)

fun providerLabel(provider: Provider) = when (provider) {
    Provider.DeepSeek -> "DeepSeek"; Provider.AMapWeb -> "高德 Web 服务"; Provider.AMapSdk -> "高德 Android 地图"
}
fun roleLabel(role: ProfileRole) = if (role == ProfileRole.assistant) "助手" else "我"

private fun sdkTestResult(result: AmapSdkAuthorization): ServiceTest {
    fun status(phase: TestPhase, message: String) = ServiceTest(Provider.AMapSdk, phase, message)
    return when (result) {
        AmapSdkAuthorization.TimedOut -> status(TestPhase.Failed, "Android SDK Key 验证超时，请检查网络后重试。")
        is AmapSdkAuthorization.Unavailable -> when (result.state) {
            AmapSdkState.NotConfigured, AmapSdkState.RequiresConfiguration -> status(TestPhase.NotConfigured, "请填写可用的 Android SDK Key。")
            AmapSdkState.PrivacyRequired -> status(TestPhase.NeedsInput, "请先确认高德地图隐私说明。")
            AmapSdkState.Offline -> status(TestPhase.NeedsInput, "仅离线使用，高德 SDK 验证已暂停。")
            AmapSdkState.RestartRequired -> status(TestPhase.Failed, "Android SDK Key 已更换，请重启应用后验证。")
            else -> status(TestPhase.Failed, "无法发起 Android SDK Key 验证。")
        }
        is AmapSdkAuthorization.Response -> if (result.code == AMapException.CODE_AMAP_SUCCESS) {
            status(TestPhase.Ready, "Android SDK Key 鉴权通过（1000）。可打开地图查看出图。")
        } else {
            val detail = when (result.code) {
                AMapException.CODE_AMAP_INVALID_USER_KEY -> "Key 无效或已过期，请重新填写。"
                AMapException.CODE_AMAP_INVALID_USER_SCODE -> "请核对控制台绑定的包名和签名 SHA-1。"
                AMapException.CODE_AMAP_USERKEY_PLAT_NOMATCH -> "请填写绑定 Android 平台的 Key。"
                AMapException.CODE_AMAP_SERVICE_NOT_AVAILBALE, AMapException.CODE_AMAP_INSUFFICIENT_PRIVILEGES -> "请核对 Android SDK 服务权限。"
                AMapException.CODE_AMAP_CLIENT_NETWORK_EXCEPTION, AMapException.CODE_AMAP_CLIENT_SOCKET_TIMEOUT_EXCEPTION,
                AMapException.CODE_AMAP_ENGINE_CONNECT_TIMEOUT, AMapException.CODE_AMAP_ENGINE_RETURN_TIMEOUT -> "请检查网络后重试。"
                else -> "请检查 Android SDK 服务配置后重试。"
            }
            status(TestPhase.Failed, "Android SDK Key 验证失败（${result.code}）。$detail")
        }
    }
}

/** IDs and non-secret drafts only. Credential input stays inside the secure form's composition. */
class SettingsViewModel(
    private val saved: SavedStateHandle,
    val profiles: ProfileActions,
    val preferences: PreferencesStore,
    val credentials: CredentialStore,
    private val deepSeek: DeepSeekClient,
    private val amap: AmapClient,
    val media: MediaActions,
    val workspace: WorkspaceActions,
) : ViewModel() {
    val profileState = profiles.store.raw
    val display = preferences.display.stateIn(viewModelScope, SharingStarted.Eagerly, DisplayPreferences())
    val modelId = preferences.deepSeekModelId.stateIn(viewModelScope, SharingStarted.Eagerly, "")
    val navigationMode = preferences.navigationMode.stateIn(viewModelScope, SharingStarted.Eagerly, "driving")
    val bubbleColors = preferences.chatBubbleColors.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    var userBubbleBlue by mutableStateOf<Boolean?>(null); private set
    var assistantBubbleGreen by mutableStateOf<Boolean?>(null); private set
    var source by mutableStateOf(SettingsSource("")); private set
    var page by mutableStateOf(SettingsPage.P09); private set
    var names by mutableStateOf(emptyMap<ProfileRole, NameDraft>()); private set
    var displayDraft by mutableStateOf<DisplayPreferences?>(null); private set
    var modelDraft by mutableStateOf(""); private set
    var keyProvider by mutableStateOf<Provider?>(Provider.DeepSeek); private set
    var avatarRole by mutableStateOf(ProfileRole.assistant); private set
    var mediaId by mutableStateOf<String?>(null); private set
    var test by mutableStateOf(ServiceTest(Provider.DeepSeek, TestPhase.Idle, "尚未测试")); private set
    var webQuery by mutableStateOf(""); private set
    var message by mutableStateOf(""); private set
    var invalidNames by mutableStateOf(emptySet<ProfileRole>()); private set
    var busy by mutableStateOf(false); private set
    private var profileReturn: SettingsPage? = null
    private var serviceReturn: SettingsPage? = SettingsPage.P09
    private var displayReturn = SettingsPage.P09
    private var keyReturn = SettingsPage.K10
    private var modelReturn = SettingsPage.K10
    private var sdkReturn = SettingsPage.K10
    private var nameSnapshot = emptyMap<ProfileRole, NameDraft>()
    private var testJob: Job? = null
    private var testedRevision: Int? = null
    private var entryToken: String? = null

    init {
        saved.get<Bundle>("settings")?.let(::restore)
        syncNames()
        viewModelScope.launch { profileState.collect { syncNames(); rememberState() } }
        viewModelScope.launch {
            credentials.revisions.collect { revisions ->
                if (testedRevision != null && revisions.getValue(test.provider) != testedRevision)
                    cancelTest("服务凭据已变更，请重新测试")
            }
        }
        viewModelScope.launch {
            preferences.deepSeekModelId.distinctUntilChanged().collect { id ->
                if (testedRevision != null && test.provider == Provider.DeepSeek && test.modelId != id)
                    cancelTest("模型ID已变更，请重新测试")
            }
        }
    }
    fun trip() = source.tripId?.let { id -> workspace.store.snapshot()?.getJSONArray("trips")?.let(::objects)
        ?.find { it.getString("id") == id } }
    private fun freshNames() = ProfileRole.entries.associateWith { role ->
        val name = profiles.store.profile(role)?.getString("name")
        NameDraft(name, name.orEmpty())
    }
    private fun syncNames() {
        val latest = freshNames()
        names = latest.mapValues { (role, current) -> names[role]?.takeIf {
            it.value != it.original.orEmpty() && it.value != current.value
        } ?: current }
    }
    fun open(context: SettingsSource, entry: SettingsEntry, entryKey: String? = null) {
        if (busy) return
        if (entryKey != null && entryKey == entryToken) return
        entryToken = entryKey
        cancelTest(); source = context; names = freshNames(); displayDraft = null; mediaId = null
        userBubbleBlue = null; assistantBubbleGreen = null
        profileReturn = null; serviceReturn = if (entry == SettingsEntry.Services) null else SettingsPage.P09
        page = when (entry) { SettingsEntry.Assistant -> SettingsPage.P09; SettingsEntry.Trip -> SettingsPage.A_SETTINGS; SettingsEntry.Services -> SettingsPage.K10 }
        message = ""; invalidNames = emptySet(); rememberState()
    }
    fun openAssistant() { if (busy) return; profileReturn = page; page = SettingsPage.P09; names = freshNames(); message = ""; invalidNames = emptySet(); rememberState() }
    fun updateName(role: ProfileRole, value: String) {
        if (value.isNotBlank()) invalidNames = invalidNames - role
        names = names + (role to names.getValue(role).copy(value = value)); message = ""; rememberState()
    }
    fun openNames() { if (busy) return; nameSnapshot = names.toMap(); page = SettingsPage.A_NAME; message = ""; invalidNames = emptySet(); rememberState() }
    fun chooseUserBubble(blue: Boolean) {
        if (busy) return
        userBubbleBlue = blue; message = ""; rememberState()
    }
    fun chooseAssistantBubble(green: Boolean) {
        if (busy) return
        assistantBubbleGreen = green; message = ""; rememberState()
    }
    fun resetBubbleColors() {
        if (busy) return
        userBubbleBlue = false; assistantBubbleGreen = false; message = ""; rememberState()
    }
    suspend fun saveNames(): MutationResult = saveProfileSettings(includeBubbleColors = false)
    suspend fun saveAssistantSettings(): MutationResult = saveProfileSettings(includeBubbleColors = true)

    private suspend fun saveProfileSettings(includeBubbleColors: Boolean): MutationResult {
        if (busy) return MutationResult(MutationStatus.unchanged)
        val changes = names.filterValues { it.value != it.original.orEmpty() }
        invalidNames = changes.filterValues { it.value.isBlank() }.keys
        if (invalidNames.isNotEmpty()) return MutationResult(MutationStatus.invalid_input)
        busy = true
        try {
            val result = withContext(Dispatchers.IO) { profiles.updateNames(changes.mapValues { it.value.value }) }
            if (!result.accepted) { message = result.message; rememberState(); return result }
            val committed = changes.mapValues { (_, draft) -> NameDraft(draft.value, draft.value) }
            names = names + committed
            nameSnapshot = nameSnapshot + committed
            val bubbles = if (includeBubbleColors) preferences.saveChatBubbleColors(userBubbleBlue, assistantBubbleGreen)
                else MutationResult(MutationStatus.unchanged)
            if (!bubbles.accepted) {
                message = bubbles.message; rememberState(); return bubbles
            }
            message = ""; if (page == SettingsPage.A_NAME) page = SettingsPage.P09
            rememberState()
            return MutationResult(if (changes.isEmpty() && bubbles.status == MutationStatus.unchanged) MutationStatus.unchanged else MutationStatus.applied)
        } finally { busy = false }
    }
    fun openAvatar(role: ProfileRole) { if (busy) return; avatarRole = role; page = SettingsPage.A_AVATAR; message = ""; rememberState() }
    suspend fun beginAvatar(role: ProfileRole): String? {
        val draftName = names.getValue(role).value
        if (profiles.store.profile(role) == null && draftName.isBlank()) { message = "请先填写${roleLabel(role)}的名字"; return null }
        return beginMedia(MediaTarget.Avatar(role, draftName.takeIf(String::isNotBlank)))
    }
    suspend fun beginCover(): String? {
        val trip = trip() ?: run { message = "原行程已不存在"; return null }
        return beginMedia(MediaTarget.TripCover(trip.getString("id")))
    }
    private suspend fun beginMedia(target: MediaTarget): String? {
        if (busy) return null
        busy = true
        return try {
            val owner = source.conversationId?.let { conversation -> source.runId?.let { MediaOwner(conversation, it) } }
            val session = withContext(Dispatchers.IO) { media.beginPhotoSelection(target, source.route, owner) }
            mediaId = session.request.id; rememberState(); session.request.id
        } catch (_: IOException) { message = "照片流程无法保存，原图片未更改"; null }
        finally { busy = false }
    }
    fun mediaFinished(requestId: String) {
        if (requestId != mediaId) return
        mediaId = null; message = ""; syncNames(); rememberState()
    }
    fun openServices() { if (busy) return; serviceReturn = page; page = SettingsPage.K10; message = ""; rememberState() }
    fun openKey(provider: Provider) { if (busy) return; keyReturn = page; keyProvider = provider; page = SettingsPage.A_KEY; message = ""; rememberState() }
    fun openCredentialOverview() { if (busy) return; keyReturn = page; keyProvider = null; page = SettingsPage.A_KEY; message = ""; rememberState() }
    fun openSdk() { if (busy) return; sdkReturn = page; page = SettingsPage.A_SDK; message = ""; rememberState() }
    suspend fun openModel() {
        if (busy) return
        busy = true
        try { modelReturn = page; modelDraft = preferences.deepSeekModelId.first(); page = SettingsPage.A_MODEL; message = ""; rememberState() }
        finally { busy = false }
    }
    fun updateModel(value: String) { modelDraft = value; message = ""; rememberState() }
    suspend fun saveModel(): MutationResult {
        if (busy) return MutationResult(MutationStatus.unchanged)
        busy = true; cancelTest("模型设置已更改，请重新测试")
        try {
            val result = preferences.setDeepSeekModelId(modelDraft)
            message = result.message; if (result.accepted) page = modelReturn
            rememberState(); return result
        } finally { busy = false }
    }
    suspend fun openDisplay() {
        if (busy) return
        busy = true
        try {
            displayReturn = page; displayDraft = preferences.display.first().copy()
            page = SettingsPage.A_DISPLAY; message = ""; rememberState()
        } finally { busy = false }
    }
    fun updateDisplay(change: (DisplayPreferences) -> DisplayPreferences) { displayDraft = displayDraft?.let(change); message = ""; rememberState() }
    fun resetDisplay() { displayDraft = DisplayPreferences(); message = ""; rememberState() }
    suspend fun applyDisplay(): MutationResult {
        val draft = displayDraft ?: return MutationResult(MutationStatus.unchanged)
        if (busy) return MutationResult(MutationStatus.unchanged)
        busy = true
        try {
            val result = preferences.applyDisplayPreferences(draft)
            message = result.message
            if (result.accepted) { displayDraft = null; page = displayReturn }
            rememberState(); return result
        } finally { busy = false }
    }
    fun openTest(provider: Provider) {
        if (busy) return
        cancelTest(); test = ServiceTest(provider, TestPhase.Idle, "尚未测试")
        page = SettingsPage.A_TEST; message = ""; rememberState()
    }
    fun updateWebQuery(value: String) { webQuery = value; rememberState() }
    internal fun testPrerequisite(credential: CredentialState?, selectedModel: String): ServiceTest? {
        val provider = test.provider
        return when {
            credential != CredentialState.Configured ->
                ServiceTest(provider, TestPhase.NotConfigured, "${providerLabel(provider)}未配置或无法读取，请先填写凭据")
            provider == Provider.DeepSeek && selectedModel.isBlank() ->
                ServiceTest(provider, TestPhase.NeedsInput, "选择 DeepSeek 模型后回到这里，再手动发起测试。")
            provider == Provider.AMapWeb && webQuery.isBlank() ->
                ServiceTest(provider, TestPhase.NeedsInput, "请输入用于实际地点联想的查询词")
            else -> null
        }
    }
    fun runTest() {
        cancelTest()
        val provider = test.provider
        if (provider == Provider.AMapSdk) {
            test = ServiceTest(provider, TestPhase.Idle, "尚未验证 Android SDK Key")
            openSdk()
            return
        }
        val selectedModel = modelId.value
        testPrerequisite(credentials.states.value[provider], selectedModel)?.let { test = it; return }
        val query = webQuery
        val revision = credentials.revisions.value.getValue(provider)
        testedRevision = revision
        test = ServiceTest(provider, TestPhase.Running, "正在测试${providerLabel(provider)}", selectedModel.takeIf { provider == Provider.DeepSeek })
        testJob = viewModelScope.launch {
            fun current() = page == SettingsPage.A_TEST && test.provider == provider && credentials.revisions.value.getValue(provider) == revision
            if (provider == Provider.DeepSeek) {
                deepSeek.stream(DeepSeekRequest(selectedModel, JSONArray().put(obj("role" to "user", "content" to "请只回复 OK"))))
                    .collect { event ->
                        ensureActive()
                        if (current() && test.modelId == selectedModel) when (event) {
                            DeepSeekEvent.NotConfigured -> test = ServiceTest(provider, TestPhase.NotConfigured, "DeepSeek未配置", selectedModel)
                            is DeepSeekEvent.Failed -> test = ServiceTest(provider, TestPhase.Failed, "DeepSeek ${event.kind}：${event.reason}", selectedModel)
                            is DeepSeekEvent.Completed -> {
                                val detail = event.model.takeIf(String::isNotBlank)?.let { "返回型号：$it" }
                                test = ServiceTest(provider, TestPhase.Ready, "DeepSeek连接成功，完整响应已接收" +
                                    (detail?.let { "，$it" } ?: ""), selectedModel, resultDetail = detail)
                            }
                            else -> Unit
                        }
                    }
            } else {
                val result = amap.suggestPlaces(AmapPlaceInput(query))
                ensureActive()
                if (current()) test = when (result) {
                    is AmapResult.Ready -> {
                        val detail = "返回 ${result.value.size} 个候选"
                        ServiceTest(provider, TestPhase.Ready, "高德Web连接成功，$detail", resultDetail = detail)
                    }
                    AmapResult.NotConfigured -> ServiceTest(provider, TestPhase.NotConfigured, "高德Web未配置")
                    AmapResult.Cancelled -> ServiceTest(provider, TestPhase.Cancelled, "高德Web查询已取消")
                    is AmapResult.Failed -> ServiceTest(provider, TestPhase.Failed, "高德Web ${result.code.orEmpty()}：${result.reason}")
                    is AmapResult.NeedsInput -> ServiceTest(provider, TestPhase.NeedsInput, result.fields.joinToString("、"))
                    is AmapResult.Unsupported -> ServiceTest(provider, TestPhase.Failed, "高德Web：${result.reason}")
                    AmapResult.Pending -> ServiceTest(provider, TestPhase.Running, "高德Web查询中")
                }
            }
        }
    }
    fun runSdkTest(context: Context, session: AmapSdkSession, privacy: AmapPrivacyConsent) {
        if (page != SettingsPage.A_SDK || test.phase == TestPhase.Running) return
        val provider = Provider.AMapSdk
        val revision = credentials.revisions.value.getValue(provider)
        testedRevision = revision
        test = ServiceTest(provider, TestPhase.Running, "正在验证 Android SDK Key")
        testJob = viewModelScope.launch {
            val result = verifyAmapSdkKey(context.applicationContext, session, revision, privacy)
            ensureActive()
            if (page == SettingsPage.A_SDK && credentials.revisions.value.getValue(provider) == revision) {
                test = sdkTestResult(result)
            }
        }
    }

    fun cancelTest(reason: String = "测试已取消") {
        testJob?.cancel(); testJob = null; testedRevision = null
        if (test.phase != TestPhase.Idle) test = test.copy(phase = TestPhase.Cancelled, message = reason)
    }
    fun back(): SettingsSource? {
        if (busy) return null
        when (page) {
            SettingsPage.A_DISPLAY -> { displayDraft = null; page = displayReturn }
            SettingsPage.A_NAME -> { names = nameSnapshot; syncNames(); page = SettingsPage.P09 }
            SettingsPage.A_AVATAR -> page = SettingsPage.P09
            SettingsPage.A_KEY -> page = keyReturn
            SettingsPage.A_MODEL -> page = modelReturn
            SettingsPage.A_SDK -> {
                if (test.provider == Provider.AMapSdk && test.phase == TestPhase.Running) cancelTest()
                page = sdkReturn
            }
            SettingsPage.A_TEST -> { cancelTest(); page = SettingsPage.K10 }
            SettingsPage.K10 -> { val parent = serviceReturn; if (parent == null) return source else page = parent }
            SettingsPage.P09 -> {
                names = freshNames()
                userBubbleBlue = null; assistantBubbleGreen = null
                val parent = profileReturn
                if (parent == null) { rememberState(); return source }
                page = parent
            }
            SettingsPage.A_SETTINGS -> return source
        }
        message = ""; invalidNames = emptySet(); rememberState(); return null
    }
    private fun rememberState() {
        saved["settings"] = Bundle().apply {
            putString("page", page.name); putString("route", source.route); putString("trip", source.tripId); putString("day", source.dayId)
            putString("entryToken", entryToken)
            putString("conversation", source.conversationId); putString("run", source.runId)
            putString("profileReturn", profileReturn?.name); putString("serviceReturn", serviceReturn?.name); putString("displayReturn", displayReturn.name)
            putString("keyReturn", keyReturn.name); putString("modelReturn", modelReturn.name); putString("sdkReturn", sdkReturn.name)
            putString("provider", keyProvider?.name); putString("avatarRole", avatarRole.name); putString("media", mediaId)
            putString("model", modelDraft); putString("query", webQuery); putString("testProvider", test.provider.name)
            fun putNames(key: String, values: Map<ProfileRole, NameDraft>) { putBundle(key, Bundle().apply {
                values.forEach { (role, draft) -> putBundle(role.name, Bundle().apply { putString("original", draft.original); putString("value", draft.value) }) }
            }) }
            putNames("names", names); putNames("nameSnapshot", nameSnapshot)
            userBubbleBlue?.let { putBoolean("userBubbleBlue", it) }
            assistantBubbleGreen?.let { putBoolean("assistantBubbleGreen", it) }
            displayDraft?.let { draft -> putBundle("display", Bundle().apply {
                putFloat("font", draft.fontScale); putFloat("width", draft.cardWidthRatio); putString("density", draft.cardDensity.name)
                putInt("horizontal", draft.horizontalGapDp); putInt("vertical", draft.verticalGapDp)
            }) }
        }
    }
    private fun restore(state: Bundle) {
        page = SettingsPage.valueOf(state.getString("page")!!)
        entryToken = state.getString("entryToken")
        source = SettingsSource(state.getString("route")!!, state.getString("trip"), state.getString("day"), state.getString("conversation"), state.getString("run"))
        profileReturn = state.getString("profileReturn")?.let(SettingsPage::valueOf); serviceReturn = state.getString("serviceReturn")?.let(SettingsPage::valueOf)
        displayReturn = SettingsPage.valueOf(state.getString("displayReturn")!!)
        keyReturn = SettingsPage.valueOf(state.getString("keyReturn")!!); modelReturn = SettingsPage.valueOf(state.getString("modelReturn")!!); sdkReturn = SettingsPage.valueOf(state.getString("sdkReturn")!!)
        keyProvider = state.getString("provider")?.let(Provider::valueOf); avatarRole = ProfileRole.valueOf(state.getString("avatarRole")!!); mediaId = state.getString("media")
        modelDraft = state.getString("model")!!; webQuery = state.getString("query")!!
        test = ServiceTest(Provider.valueOf(state.getString("testProvider")!!), TestPhase.Idle, "请明确开始测试")
        fun readNames(key: String): Map<ProfileRole, NameDraft> = state.getBundle(key)!!.let { bundle ->
            ProfileRole.entries.mapNotNull { role -> bundle.getBundle(role.name)?.let { role to NameDraft(it.getString("original"), it.getString("value")!!) } }.toMap()
        }
        names = readNames("names"); nameSnapshot = readNames("nameSnapshot")
        userBubbleBlue = state.getBoolean("userBubbleBlue").takeIf { state.containsKey("userBubbleBlue") }
        assistantBubbleGreen = state.getBoolean("assistantBubbleGreen").takeIf { state.containsKey("assistantBubbleGreen") }
        displayDraft = state.getBundle("display")?.let { DisplayPreferences(it.getFloat("font"), it.getFloat("width"), CardDensity.valueOf(it.getString("density")!!),
            it.getInt("horizontal"), it.getInt("vertical")) }
    }
    companion object {
        fun factory(profiles: ProfileActions, preferences: PreferencesStore, credentials: CredentialStore,
            deepSeek: DeepSeekClient, amap: AmapClient, media: MediaActions, workspace: WorkspaceActions) = viewModelFactory {
            initializer { SettingsViewModel(createSavedStateHandle(), profiles, preferences, credentials, deepSeek, amap, media, workspace) }
        }
    }
}
