package me.travel.journal.repairs

import android.app.Instrumentation
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import me.travel.journal.*
import me.travel.journal.application.*
import me.travel.journal.data.*
import me.travel.journal.services.*
import me.travel.journal.ui.settings.*
import me.travel.journal.ui.theme.WarmTheme
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/** Private real stores, synthetic credentials/provider responses. No user keys or external network. */
object WarmSettingsChecks {
    private class Fixture(val root: File, val preferences: PreferencesStore, val http: OkHttpClient) {
        val assets = AssetStore(root)
        val profiles = ProfileStore(root, assets)
        val profileActions = ProfileActions(profiles)
        val presentation = PresentationStore(root, assets)
        val credentials = CredentialStore(root)
        val trip = trip("设置合成行程", "北京")
        val tripId = trip.getString("id")
        val dayId = trip.getJSONArray("days").getJSONObject(0).getString("id")
        val core = export(obj("trips" to JSONArray().put(trip), "activeTripId" to tripId))
        val store = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { core }
        val workspace = WorkspaceActions(store, presentation)
        val media = MediaActions(root, assets, workspace, presentation, profiles)
        val handle = SavedStateHandle()
        val owners = ViewModelStore()
        val model = makeModel(preferences, handle).also { owners.put("main", it) }
        fun makeModel(preferences: PreferencesStore, saved: SavedStateHandle = SavedStateHandle()) =
            SettingsViewModel(saved, profileActions, preferences, credentials, DeepSeekClient(credentials, http),
                AmapClient({ credentials.withCredential(Provider.AMapWeb) { it } }, http), media, workspace)
        val source get() = SettingsSource("qa-settings-origin", tripId, dayId, "qa-conversation")
    }
    private suspend fun await(condition: () -> Boolean) = withTimeout(5_000) { while (!condition()) delay(20) }

    /** Repeat this UI entry at OS 100% / 200%, using an in-process response for manual testing. */
    @JvmStatic fun runUi(instrumentation: Instrumentation): JSONArray {
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val originalFlags = automation.serviceInfo.flags
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        val job = SupervisorJob()
        val root = File(context.filesDir, "qa-settings/ui-${uid()}").apply { mkdirs() }
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(root, "display.preferences_pb") })
        val networkCalls = AtomicInteger()
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            networkCalls.incrementAndGet()
            val body = when (chain.request().url.host) {
                "api.deepseek.com" -> {
                    val stream = "data: {\"model\":\"fixture-model\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"OK\"},\"finish_reason\":null}]}\n\n" +
                        "data: {\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n"
                    stream.toResponseBody("text/event-stream".toMediaType())
                }
                "restapi.amap.com" -> """{"status":"1","tips":[]}""".toResponseBody("application/json".toMediaType())
                else -> error("Unexpected service in settings UI fixture")
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("synthetic")
                .body(body).build()
        }.build()
        fun <T> main(action: () -> T): T = AtomicReference<T>().also { result -> instrumentation.runOnMainSync { result.set(action()) } }.get()
        val f = main { Fixture(root, preferences, http).also { it.model.open(it.source, SettingsEntry.Assistant) } }
        val model = f.model
        val returned = AtomicReference<SettingsSource?>()
        val openedMap = AtomicReference<SettingsSource?>()
        var sdkLookupMissing by mutableStateOf(false)
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as ComponentActivity
        val missingBindingContext = main {
            object : ComponentActivity() {
                override fun getPackageName() = "me.travel.journal.qa.missing"
                override fun getPackageManager() = context.packageManager
            }
        }
        val scale = context.resources.configuration.fontScale
        val evidence = File(context.filesDir, "qa-settings/ui").apply { mkdirs() }
        val results = JSONArray()
        val pages = linkedSetOf(SettingsPage.P09.name)
        val renderedPage = AtomicReference<SettingsPage?>()
        var complete = false
        var lastTarget = ""
        var lastShot = "profiles"
        var lookupFailure: JSONObject? = null
        var lastScroll: JSONObject? = null
        var lastTap: JSONObject? = null
        fun waitFor(deadline: Long = SystemClock.uptimeMillis() + 5_000, condition: () -> Boolean) {
            while (true) {
                kotlin.check(SystemClock.uptimeMillis() < deadline) { "Settings UI did not reach state" }
                if (condition()) {
                    kotlin.check(SystemClock.uptimeMillis() < deadline) { "Settings UI did not reach state" }
                    return
                }
                SystemClock.sleep(25)
            }
        }
        fun nodes(): List<AccessibilityNodeInfo> {
            val found = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh()) return
                found.add(node); for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
            }
            automation.windows.mapNotNull { it.root }.filter { it.packageName?.toString() == context.packageName }
                .forEach { if (it.refresh()) visit(it) }
            return found
        }
        fun bounds(node: AccessibilityNodeInfo) = Rect().also(node::getBoundsInScreen)
        fun matches(node: AccessibilityNodeInfo, text: String) =
            node.text?.toString() == text || node.contentDescription?.toString() == text || node.hintText?.toString() == text
        fun find(text: String) = nodes().firstOrNull { matches(it, text) && it.refresh() && it.isVisibleToUser && matches(it, text) }
        fun revealSignatureError() {
            waitFor {
                if (find("无法读取签名证书") != null) return@waitFor true
                nodes().firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                instrumentation.waitForIdleSync()
                false
            }
        }
        fun tap(node: AccessibilityNodeInfo, expectedBox: Rect? = null): Rect {
            kotlin.check(node.refresh())
            val box = bounds(node); val start = SystemClock.uptimeMillis()
            kotlin.check(expectedBox == null || expectedBox == box) { "Settings target moved before tap" }
            if (expectedBox == null) lastTap = obj("target" to lastTarget, "bounds" to box.toShortString(), "raw" to true)
            var accepted = true
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, box.exactCenterX(), box.exactCenterY(), 0)
                event.source = InputDevice.SOURCE_TOUCHSCREEN
                accepted = automation.injectInputEvent(event, true) && accepted; event.recycle()
                if (action == MotionEvent.ACTION_DOWN) SystemClock.sleep(40)
            }
            lastTap?.put("injected", accepted)
            instrumentation.waitForIdleSync()
            val refreshed = node.refresh()
            lastTap?.put("afterRefresh", refreshed)?.put("focusedAfter", refreshed && node.isFocused)
                ?.put("boundsAfter", if (refreshed) bounds(node).toShortString() else JSONObject.NULL)
            kotlin.check(accepted) { "Settings native input injection rejected" }
            return box
        }
        fun currentControl(text: String, editable: Boolean = false): AccessibilityNodeInfo? {
            var node = find(text)
            while (node != null) {
                if (!node.refresh()) return null
                if (if (editable) node.isEditable else node.isClickable) return node
                node = node.parent
            }
            return null
        }
        fun reveal(text: String, editable: Boolean = false): AccessibilityNodeInfo {
            lastTarget = text
            repeat(16) {
                currentControl(text, editable)?.let { return it }
                nodes().firstOrNull { it.text?.toString() == text || it.contentDescription?.toString() == text || it.hintText?.toString() == text }
                    ?.takeIf { it.refresh() }?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
                instrumentation.waitForIdleSync()
                currentControl(text, editable)?.let { return it }
                nodes().firstOrNull { it.isScrollable && it.refresh() }?.let { scroll ->
                    lastScroll = obj("bounds" to bounds(scroll).toShortString(), "forwardAccepted" to scroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))
                }
                instrumentation.waitForIdleSync()
            }
            val current = nodes()
            lookupFailure = obj("target" to text, "page" to model.page.name, "renderedPage" to renderedPage.get()?.name,
                "busy" to model.busy, "lastScroll" to lastScroll, "nodeCount" to current.size,
                "nodes" to JSONArray(current.filter { node -> node.isEditable || node.isScrollable ||
                    node.text?.toString()?.contains(text) == true || node.contentDescription?.toString()?.contains(text) == true ||
                    node.hintText?.toString()?.contains(text) == true }.map { node ->
                    obj("class" to node.className?.toString(), "editable" to node.isEditable, "password" to node.isPassword,
                        "focused" to node.isFocused, "visible" to node.isVisibleToUser, "clickable" to node.isClickable,
                        "scrollable" to node.isScrollable, "bounds" to bounds(node).toShortString(), "exactTarget" to matches(node, text),
                        "textContainsTarget" to (!node.isPassword && node.text?.toString()?.contains(text) == true),
                        "hintContainsTarget" to (node.hintText?.toString()?.contains(text) == true),
                        "actions" to JSONArray(node.actionList.map { it.id }))
                }), "window" to main {
                    val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
                    obj("imeVisible" to insets?.isVisible(WindowInsetsCompat.Type.ime()),
                        "imeBottomPx" to insets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom,
                        "visibleFrame" to Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame).toShortString())
                })
            File(evidence, "system$scale-results.json").writeText(obj("checks" to results, "complete" to false, "lookupFailure" to lookupFailure).toString(2))
            error("Settings control not visible: $text")
        }
        fun ime() = main { ViewCompat.getRootWindowInsets(activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true }
        fun visibleFrame() = main { Rect().also(activity.window.decorView::getWindowVisibleDisplayFrame) }
        fun viewport(node: AccessibilityNodeInfo): Rect? {
            val frame = visibleFrame()
            var parent = node.parent
            while (parent != null) {
                if (!parent.refresh()) return null
                if (parent.isScrollable && parent.actionList.any { it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN.id ||
                    it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP.id }) {
                    val box = bounds(parent)
                    return box.takeIf { it.intersect(frame) }
                }
                parent = parent.parent
            }
            return frame
        }
        fun readyTap(node: AccessibilityNodeInfo, deadline: Long): Rect {
            val shown = node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SHOW_ON_SCREEN.id)
            val frames = AtomicInteger()
            fun nextFrame() { main { activity.window.decorView.postOnAnimation { frames.incrementAndGet() } } }
            var sampled = 0
            var previous: Pair<Rect, Rect>? = null
            var ready: Rect? = null
            var stableSince = 0L
            val dp = context.resources.displayMetrics.density
            nextFrame()
            waitFor(deadline) {
                val frame = frames.get()
                if (frame == sampled) false else {
                    sampled = frame
                    val fresh = node.refresh()
                    val box = if (fresh) bounds(node) else Rect()
                    val view = if (fresh) viewport(node) else null
                    val valid = fresh && node.isVisibleToUser && view?.contains(box) == true &&
                        box.width() >= 48 * dp - 1 && box.height() >= 48 * dp - 1
                    val geometry = view?.let { box to it }
                    val now = SystemClock.uptimeMillis()
                    if (!valid || geometry != previous) stableSince = now
                    val stable = valid && now - stableSince >= 150
                    lastTap = obj("target" to lastTarget, "bounds" to box.toShortString(), "viewport" to view?.toShortString(),
                        "shown" to shown, "stable" to stable, "frame" to frame, "imeVisible" to ime())
                    previous = if (valid) geometry else null
                    if (stable) ready = box else nextFrame()
                    stable
                }
            }
            kotlin.check(SystemClock.uptimeMillis() < deadline) { "Settings tap preparation exceeded action deadline" }
            return tap(node, checkNotNull(ready))
        }
        fun page(value: SettingsPage, deadline: Long = SystemClock.uptimeMillis() + 5_000) {
            waitFor(deadline) { main { model.page == value } && renderedPage.get() == value }; pages.add(value.name)
        }
        fun click(text: String, expectedPage: SettingsPage? = null): Rect {
            val deadline = SystemClock.uptimeMillis() + 5_000
            val box = readyTap(reveal(text), deadline)
            expectedPage?.let { page(it, deadline) }
            return box
        }
        fun input(label: String, value: String, password: Boolean = false) {
            val deadline = SystemClock.uptimeMillis() + 5_000
            val node = if (password) {
                waitFor(deadline) { nodes().any { it.isVisibleToUser && it.isEditable && it.isPassword } }
                nodes().single { it.isVisibleToUser && it.isEditable && it.isPassword }
            } else reveal(label, editable = true)
            readyTap(node, deadline)
            fun focusedEditor() = if (password) nodes().firstOrNull {
                it.isVisibleToUser && it.isEditable && it.isFocused && it.isPassword
            } else node.takeIf { it.refresh() && it.isVisibleToUser && it.isEditable && it.isFocused }
            waitFor(deadline) { focusedEditor() != null && ime() }
            kotlin.check(checkNotNull(focusedEditor()).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
            }))
            instrumentation.waitForIdleSync()
        }
        fun hideIme() { if (ime()) { instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK); instrumentation.waitForIdleSync() } }
        fun check(id: String, passed: Boolean) {
            pages.add(main { model.page.name })
            results.put(obj("id" to "U03-ui-system$scale-$id", "passed" to passed))
            File(evidence, "system$scale-results.json").writeText(obj("checks" to results, "pages" to JSONArray(pages.toList())).toString(2))
            kotlin.check(passed) { "Settings UI failed: $id" }
        }
        fun screenshot(name: String) { lastShot = name; checkNotNull(automation.takeScreenshot()).let { bitmap ->
            File(evidence, "system$scale-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
        } }
        try {
            main { activity.setContent {
                val display by model.display.collectAsStateWithLifecycle()
                val renderingPage = model.page
                WarmTheme(display, reduceMotion = true) {
                    val bindingContext = if (sdkLookupMissing && renderingPage == SettingsPage.A_SDK) missingBindingContext else activity
                    SettingsHost(bindingContext, model, f.assets, { returned.set(it) }, {}, {}, {}, {}, { openedMap.set(it) }, Modifier.fillMaxSize())
                    SideEffect { renderedPage.set(renderingPage) }
                }
            } }
            waitFor { renderedPage.get() == SettingsPage.P09 && find("助手设置") != null }
            screenshot("profiles")
            val assistant = "中文助手 English ".repeat(8)
            input("助手的名字", assistant); input("我的名字", "用户独立名字 User")
            waitFor(condition = ::ime)
            check("real-ime-arbitrary-two-names", ime() && model.names[ProfileRole.assistant]?.value == assistant && model.names[ProfileRole.user]?.value == "用户独立名字 User")
            hideIme()
            check("ime-back-keeps-the-profile-draft", returned.get() == null && main { model.names[ProfileRole.assistant]?.value == assistant &&
                model.names[ProfileRole.user]?.value == "用户独立名字 User" })
            click("保存设置")
            waitFor { returned.get() != null }
            check("profile-save-source", returned.get() == f.source && f.profiles.profile(ProfileRole.assistant)?.getString("name") == assistant &&
                f.profiles.profile(ProfileRole.user)?.getString("name") == "用户独立名字 User")
            click("名字设置", SettingsPage.A_NAME)
            input("助手名字", "取消的名字"); hideIme(); click("返回", SettingsPage.P09)
            check("name-cancel", model.names[ProfileRole.assistant]?.value == assistant)
            click("更换我的头像", SettingsPage.A_AVATAR)
            check("avatar-target-selection-state", model.avatarRole == ProfileRole.user && model.mediaId == null)
            click("返回", SettingsPage.P09)
            click("模型与地图服务", SettingsPage.K10)
            click("模型ID", SettingsPage.A_MODEL)
            input("DeepSeek模型ID", "explicit-ui-model-id"); click("保存模型ID", SettingsPage.K10); hideIme()
            check("model-id-persists-independently", runBlocking { preferences.deepSeekModelId.first() } == "explicit-ui-model-id")
            click("模型ID", SettingsPage.A_MODEL)
            click("不选择模型", SettingsPage.K10)
            check("model-clear-returns-and-persists", runBlocking { preferences.deepSeekModelId.first() }.isEmpty())
            click("模型ID", SettingsPage.A_MODEL)
            input("DeepSeek模型ID", "explicit-ui-model-id"); click("保存模型ID", SettingsPage.K10); hideIme()
            click("测试DeepSeek", SettingsPage.A_TEST)
            check("test-page-no-auto-network", networkCalls.get() == 0 && model.test.phase == TestPhase.Idle)
            waitFor { find("连接前需配置凭据") != null }
            check("unconfigured-is-not-connected", find("开始测试") == null && networkCalls.get() == 0)
            val secureBeforeKey = main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }
            click("配置此服务", SettingsPage.A_KEY)
            waitFor { find("API Key") != null }
            input("API Key", "synthetic-ui-cancelled-secret", password = true)
            check("secure-password-native-input", main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 } &&
                nodes().any { it.isEditable && it.isPassword })
            // Never screenshot the credential page or dump its accessibility text.
            click("取消输入", SettingsPage.A_TEST); hideIme()
            waitFor { main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 } == secureBeforeKey }
            check("key-cancel-keeps-unconfigured", f.credentials.states.value[Provider.DeepSeek] == CredentialState.NotConfigured &&
                main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 } == secureBeforeKey)
            click("返回", SettingsPage.K10)
            click("绑定信息与地图验证", SettingsPage.A_SDK)
            val binding = InstalledBinding.read(context)
            check("actual-installed-binding", binding.packageName == context.packageName && binding.sha1.isNotEmpty())
            click("打开地图验证")
            check("map-verification-callback-source", openedMap.get() == f.source && networkCalls.get() == 0)
            main { sdkLookupMissing = true }
            revealSignatureError()
            click("复制包名")
            waitFor { find("已复制包名") != null }
            val signatureLabel = nodes().firstOrNull { matches(it, "复制 SHA-1") }
            check("sdk-unreadable-disables-only-certificate-copy",
                signatureLabel != null && generateSequence(signatureLabel) { it.parent }.any { !it.isEnabled })
            screenshot("sdk-signature-missing")
            click("配置Android SDK Key", SettingsPage.A_KEY)
            click("取消输入", SettingsPage.A_SDK)
            revealSignatureError()
            openedMap.set(null)
            click("打开地图验证")
            check("sdk-unreadable-keeps-map-and-settings-routes", openedMap.get() == f.source)
            click("返回服务配置", SettingsPage.K10)
            main { sdkLookupMissing = false }
            val expectedCredentials = mutableMapOf<Provider, String>()
            fun verifyCredentials() = Provider.entries.all { provider ->
                f.credentials.withCredential(provider) { it } == expectedCredentials[provider]
            }
            fun openCredential(provider: Provider) {
                val label = when (provider) {
                    Provider.DeepSeek -> "API Key"
                    Provider.AMapWeb -> "Web 服务 Key"
                    Provider.AMapSdk -> "Android SDK Key"
                }
                val status = if (provider in expectedCredentials) "已配置 · 编辑" else "未配置 · 填写"
                click("$label，$status", SettingsPage.A_KEY)
            }
            fun saveCredential(provider: Provider, value: String) {
                openCredential(provider)
                input("API Key", value, password = true)
                hideIme()
                click("保存凭据", SettingsPage.K10)
                expectedCredentials[provider] = value
                check("key-save-${provider.name}-${value.substringAfterLast('-')}", verifyCredentials())
            }
            Provider.entries.forEach { provider -> saveCredential(provider, "fixture-${provider.name}-initial") }
            waitFor { find("使用你自己的 API Key") != null }
            screenshot("services")
            click("测试DeepSeek", SettingsPage.A_TEST)
            check("configured-test-still-waits-for-explicit-start", networkCalls.get() == 0)
            click("开始测试")
            waitFor { find("连接成功") != null }
            check("test-success-shows-only-after-a-response", main { model.test.phase == TestPhase.Ready } &&
                networkCalls.get() == 1 && find("返回型号：fixture-model") != null)
            screenshot("connection-ready")
            click("完成", SettingsPage.K10)
            click("测试地图服务", SettingsPage.A_TEST)
            waitFor { find("请输入用于实际地点联想的查询词") != null }
            check("map-test-needs-query-and-manual-start", networkCalls.get() == 1)
            input("地点查询词", "天坛"); hideIme()
            click("开始测试")
            waitFor { find("连接成功") != null }
            check("map-test-result-shows-the-actual-count", main { model.test.phase == TestPhase.Ready } &&
                networkCalls.get() == 2 && find("返回 0 个候选") != null)
            screenshot("map-connection-ready")
            click("完成", SettingsPage.K10)
            Provider.entries.forEach { provider ->
                saveCredential(provider, "fixture-${provider.name}-replacement")
                openCredential(provider)
                click("清除${providerLabel(provider)}凭据")
                if (provider == Provider.DeepSeek) {
                    click("取消清除")
                    check("key-clear-cancel-preserves-every-provider", verifyCredentials())
                    click("清除${providerLabel(provider)}凭据")
                }
                click("确认清除")
                waitFor { f.credentials.states.value[provider] == CredentialState.NotConfigured }
                expectedCredentials.remove(provider)
                check("key-clear-isolated-${provider.name}", verifyCredentials())
                click("取消输入", SettingsPage.K10)
            }
            click("管理或重置服务凭据", SettingsPage.A_KEY)
            waitFor { find("服务凭据") != null }
            check("credential-overview-is-protected",
                main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 } && model.keyProvider == null)
            Provider.entries.forEach { provider ->
                val editLabel = "填写或替换${providerLabel(provider)}"
                val value = "fixture-overview-${provider.name}"
                click(editLabel)
                input("API Key", "${value}-discarded", password = true)
                hideIme()
                if (provider == Provider.DeepSeek) {
                    waitFor { find("保存凭据") != null && !ime() }
                    check("credential-keyboard-back-keeps-editor", model.page == SettingsPage.A_KEY && verifyCredentials())
                    instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                } else {
                    click("取消输入")
                }
                waitFor { currentControl("保存凭据") == null }
                check("overview-cancel-keeps-all-credentials-${provider.name}", model.page == SettingsPage.A_KEY && verifyCredentials())
                click(editLabel)
                input("API Key", value, password = true)
                hideIme()
                click("保存凭据")
                expectedCredentials[provider] = value
                waitFor { currentControl("保存凭据") == null && verifyCredentials() }
                check("overview-save-returns-to-overview-${provider.name}", model.page == SettingsPage.A_KEY && model.keyProvider == null)
            }
            click("重置全部服务凭据")
            click("取消重置")
            check("overview-reset-cancel-preserves-all", verifyCredentials() && model.page == SettingsPage.A_KEY)
            click("重置全部服务凭据")
            click("确认重置全部")
            expectedCredentials.clear()
            waitFor { verifyCredentials() && find("确认重置全部") == null }
            check("overview-explicit-reset-clears-only-credentials",
                model.page == SettingsPage.A_KEY && model.keyProvider == null &&
                    runBlocking { preferences.deepSeekModelId.first() } == "explicit-ui-model-id")
            click("返回", SettingsPage.K10)
            waitFor { main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 } == secureBeforeKey }
            check("overview-returns-to-the-original-service-page",
                model.source == f.source && verifyCredentials())
            check("key-changes-did-not-start-network", networkCalls.get() == 2)
            click("完成配置", SettingsPage.P09)
            click("显示与排版", SettingsPage.A_DISPLAY)
            waitFor { currentControl("文字大小：更大") != null }
            screenshot("display-default")
            click("文字大小：更大"); click("卡片宽度：88%")
            click("卡片高度：宽松"); click("横向间距：宽松"); click("纵向间距：标准")
            check("five-segment-groups-update-independent-drafts", main {
                model.displayDraft == DisplayPreferences(fontScale = 1.3f, cardWidthRatio = .88f,
                    cardDensity = CardDensity.roomy, horizontalGapDp = 16, verticalGapDp = 12)
            })
            screenshot("display-preview")
            check("preview-does-not-write", runBlocking { preferences.display.first() } == DisplayPreferences())
            click("重置"); check("reset-is-draft-only", model.displayDraft == DisplayPreferences() && runBlocking { preferences.display.first() } == DisplayPreferences())
            waitFor {
                if (currentControl("文字大小：较大") != null) return@waitFor true
                nodes().firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                instrumentation.waitForIdleSync()
                false
            }
            click("文字大小：较大"); click("应用设置", SettingsPage.P09)
            check("display-applies", runBlocking { preferences.display.first() }.fontScale == 1.15f)
            main { model.open(f.source.copy(route = "qa-trip-origin"), SettingsEntry.Trip) }
            page(SettingsPage.A_SETTINGS); screenshot("trip-settings")
            click("显示与排版", SettingsPage.A_DISPLAY)
            check("trip-entry-copies-shared-preferences", model.displayDraft?.fontScale == 1.15f)
            click("文字大小：更大")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            page(SettingsPage.A_SETTINGS)
            check("display-back-discards", runBlocking { preferences.display.first() }.fontScale == 1.15f)
            check("ten-states-observed", SettingsPage.entries.all { it.name in pages })
            complete = true
        } finally {
            File(evidence, "system$scale-results.json").writeText(obj("checks" to results, "pages" to JSONArray(pages.toList()),
                "complete" to complete, "page" to model.page.name, "renderedPage" to renderedPage.get()?.name,
                "lastTarget" to lastTarget, "lookupFailure" to lookupFailure, "lastTap" to lastTap).toString(2))
            if (!complete && model.page != SettingsPage.A_KEY && main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE == 0 }) {
                automation.takeScreenshot()?.let { bitmap -> File(evidence, "system$scale-$lastShot.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }; bitmap.recycle() }
            }
            main { activity.finish(); f.owners.clear() }
            runBlocking { job.cancelAndJoin() }
            automation.serviceInfo = automation.serviceInfo.apply { flags = originalFlags }
        }
        return results
    }

    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to "U03-$id", "passed" to passed)) }
        val root = File(context.filesDir, "qa-settings/${uid()}").apply { mkdirs() }
        val dataJob = SupervisorJob()
        val dataScope = CoroutineScope(Dispatchers.IO + dataJob)
        val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = dataScope) { File(root, "display.preferences_pb") })
        val calls = AtomicInteger(); val status = AtomicInteger(200); val hold = AtomicInteger()
        val started = CountDownLatch(1); val release = CountDownLatch(1)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            calls.incrementAndGet()
            val deepSeek = chain.request().url.host == "api.deepseek.com"
            if (deepSeek && hold.get() == 1) { started.countDown(); if (!release.await(5, TimeUnit.SECONDS)) throw IOException("synthetic gate timed out") }
            val stream = "data: {\"model\":\"provider-revision-name\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"OK\"},\"finish_reason\":null}]}\n\n" +
                "data: {\"model\":\"provider-revision-name\",\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}\n\ndata: [DONE]\n\n"
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status.get()).message("synthetic")
                .body((if (deepSeek) stream else """{"status":"1","tips":[]}""")
                    .toResponseBody((if (deepSeek) "text/event-stream" else "application/json").toMediaType())).build()
        }.build()
        val f = withContext(Dispatchers.Main) { Fixture(root, preferences, http).also { it.model.open(it.source, SettingsEntry.Assistant) } }
        val model = f.model
        try {
            check("bubble-legacy-defaults", preferences.chatBubbleColors.first() == ChatBubbleColors())
            val noAvatar = f.profiles.update(ProfileRole.user, "未设置头像", null)
            val renamedNoAvatar = f.profileActions.updateUserProfile("无头像也能保存名字")
            check("profile-json-null-avatar-rename", noAvatar.accepted && renamedNoAvatar.accepted &&
                f.profiles.profile(ProfileRole.user).profileAvatarAssetId() == null)
            withContext(Dispatchers.Main) { model.chooseUserBubble(true) }
            check("bubble-choice-is-preview-only", model.userBubbleBlue == true && preferences.chatBubbleColors.first() == ChatBubbleColors())
            preferences.saveChatBubbleColors(null, true)
            val bubbleSave = withContext(Dispatchers.Main) { model.saveAssistantSettings() }
            check("bubble-draft-preserves-other-role", bubbleSave.accepted &&
                preferences.chatBubbleColors.first() == ChatBubbleColors(userBlue = true, assistantGreen = true))
            withContext(Dispatchers.Main) { model.resetBubbleColors(); model.back() }
            check("bubble-cancel-reset-keeps-formal", model.userBubbleBlue == null && model.assistantBubbleGreen == null &&
                preferences.chatBubbleColors.first() == ChatBubbleColors(userBlue = true, assistantGreen = true))
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant); model.resetBubbleColors() }
            val restoredBubbles = withContext(Dispatchers.Main) {
                f.makeModel(preferences, SavedStateHandle(mapOf("settings" to Bundle(f.handle.get<Bundle>("settings")!!))))
                    .also { f.owners.put("bubble-restored", it) }
            }
            val resetBubbleSave = withContext(Dispatchers.Main) { restoredBubbles.saveAssistantSettings() }
            check("bubble-reset-draft-restores-and-saves", restoredBubbles.userBubbleBlue == false &&
                restoredBubbles.assistantBubbleGreen == false && resetBubbleSave.accepted &&
                preferences.chatBubbleColors.first() == ChatBubbleColors())
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant) }
            val image = File(root, "avatar.png")
            Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(80, 130, 140)); image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle()
            }
            val avatar = image.inputStream().use(f.assets::prepare)
            f.profiles.update(ProfileRole.assistant, "助手原名", avatar)
            f.profiles.update(ProfileRole.user, "用户原名", avatar)
            await { model.names[ProfileRole.assistant]?.value == "助手原名" }
            val coreBefore = f.store.raw.value
            val long = "任意中文 English 名字。".repeat(30)
            withContext(Dispatchers.Main) { model.updateName(ProfileRole.assistant, long); model.saveNames() }
            check("role-name-isolation-and-avatar", f.profiles.profile(ProfileRole.assistant)?.getString("name") == long &&
                f.profiles.profile(ProfileRole.assistant)?.getString("avatarAssetId") == avatar && f.profiles.profile(ProfileRole.user)?.getString("name") == "用户原名" && f.store.raw.value == coreBefore)
            val newAvatar = image.inputStream().use(f.assets::prepare)
            f.profiles.update(ProfileRole.assistant, long, newAvatar)
            f.profileActions.updateAgentProfile("改名保留最新头像")
            check("rename-keeps-latest-media", f.profiles.profile(ProfileRole.assistant)?.getString("avatarAssetId") == newAvatar)
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant); model.openNames(); model.updateName(ProfileRole.user, "未保存用户名字"); model.back() }
            check("name-cancel-keeps-original", model.names[ProfileRole.user]?.value == "用户原名" && f.profiles.profile(ProfileRole.user)?.getString("name") == "用户原名")
            val profileBefore = f.profiles.raw.value
            val rejected = withContext(Dispatchers.Main) {
                model.updateName(ProfileRole.user, "旧P09用户草稿"); model.openNames()
                model.updateName(ProfileRole.user, "本次实际保存的用户名字"); model.updateName(ProfileRole.assistant, "")
                model.saveNames()
            }
            check("invalid-role-keeps-both-profiles-and-drafts", !rejected.accepted && f.profiles.raw.value == profileBefore &&
                model.invalidNames == setOf(ProfileRole.assistant) &&
                model.names[ProfileRole.user]?.value == "本次实际保存的用户名字" && model.names[ProfileRole.assistant]?.value == "")
            val accepted = withContext(Dispatchers.Main) {
                model.updateName(ProfileRole.assistant, "本次实际保存的助手名字")
                model.saveNames()
            }
            val reopened = ProfileStore(root, f.assets)
            check("both-names-persist-together-with-their-avatars", accepted.accepted &&
                reopened.profile(ProfileRole.user)?.getString("name") == "本次实际保存的用户名字" &&
                reopened.profile(ProfileRole.user).profileAvatarAssetId() == avatar &&
                reopened.profile(ProfileRole.assistant)?.getString("name") == "本次实际保存的助手名字" &&
                reopened.profile(ProfileRole.assistant).profileAvatarAssetId() == newAvatar)
            f.profileActions.updateNames(mapOf(ProfileRole.user to "用户原名", ProfileRole.assistant to "改名保留最新头像"))
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant) }

            val mediaId = withContext(Dispatchers.Main) { model.openAvatar(ProfileRole.user); model.beginAvatar(ProfileRole.user) }!!
            check("avatar-fixed-role-source", f.media.current(mediaId)?.request?.let { it.target == MediaTarget.Avatar(ProfileRole.user, "用户原名") && it.sourceRoute == f.source.route } == true)
            f.media.cancel(mediaId)
            withContext(Dispatchers.Main) { model.mediaFinished(mediaId) }
            check("avatar-cancel-keeps-old", f.profiles.profile(ProfileRole.user)?.getString("avatarAssetId") == avatar)
            val applyId = withContext(Dispatchers.Main) { model.beginAvatar(ProfileRole.user) }!!
            f.media.markPickerLaunched(applyId)
            kotlin.check(f.media.acceptPickedPhoto(applyId, context.contentResolver, Uri.fromFile(image)).accepted)
            f.profileActions.updateUserProfile("头像应用时的最新名字")
            kotlin.check(f.media.previewCrop(applyId).accepted)
            val applied = f.media.applyCrop(applyId)
            withContext(Dispatchers.Main) { model.mediaFinished(applyId) }
            check("avatar-apply-keeps-latest-name-and-other-role", applied is MediaApplyResult.Applied &&
                f.profiles.profile(ProfileRole.user)?.getString("name") == "头像应用时的最新名字" && f.profiles.profile(ProfileRole.assistant)?.getString("avatarAssetId") == newAvatar)

            preferences.setNavigationMode("walking"); preferences.setDeepSeekModelId("explicit-settings-model")
            await { model.modelId.value == "explicit-settings-model" }
            val expected = DisplayPreferences(1.3f, .88f, CardDensity.roomy, 16, 12)
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant); model.openDisplay(); model.updateDisplay { expected } }
            val observer = async(start = CoroutineStart.UNDISPATCHED) { preferences.display.take(2).toList() }
            val displayResult = withContext(Dispatchers.Main) { model.applyDisplay() }
            val emissions = withTimeout(5_000) { observer.await() }
            check("display-apply-one-atomic-emission", displayResult.accepted && emissions == listOf(DisplayPreferences(), expected) && model.page == SettingsPage.P09)
            withContext(Dispatchers.Main) { model.open(f.source.copy(route = "qa-trip-settings"), SettingsEntry.Trip, "same-settings-entry"); model.openDisplay() }
            check("second-entry-copies-official", model.displayDraft == expected)
            withContext(Dispatchers.Main) { model.resetDisplay(); model.back(); model.openDisplay() }
            check("display-reset-cancel-reopen", model.displayDraft == expected && preferences.display.first() == expected &&
                preferences.navigationMode.first() == "walking" && preferences.deepSeekModelId.first() == "explicit-settings-model")
            val restored = withContext(Dispatchers.Main) { f.makeModel(preferences, SavedStateHandle(mapOf("settings" to Bundle(f.handle.get<Bundle>("settings")!!))))
                .also { f.owners.put("restored", it); it.open(it.source, SettingsEntry.Trip, "same-settings-entry") } }
            check("draft-source-restore", restored.page == SettingsPage.A_DISPLAY && restored.displayDraft == expected && restored.source.route == "qa-trip-settings")

            withContext(Dispatchers.Main) { model.back(); model.openServices(); model.openTest(Provider.DeepSeek) }
            check("opening-test-never-requests", calls.get() == 0)
            val childReturns = withContext(Dispatchers.Main) {
                model.openKey(Provider.DeepSeek); model.back()
                val keyToTest = model.page == SettingsPage.A_TEST
                model.openModel(); model.back()
                val modelToTest = model.page == SettingsPage.A_TEST
                model.back(); model.openSdk(); model.openKey(Provider.AMapSdk); model.back()
                val keyToSdk = model.page == SettingsPage.A_SDK
                model.back(); model.openTest(Provider.DeepSeek)
                keyToTest && modelToTest && keyToSdk
            }
            check("key-model-sdk-return-actual-caller", childReturns && calls.get() == 0)
            withContext(Dispatchers.Main) { model.runTest() }
            check("no-key-is-unconfigured", model.test.phase == TestPhase.NotConfigured && calls.get() == 0)
            f.credentials.writeCredential(Provider.DeepSeek, "synthetic-u03-deepseek")
            preferences.setDeepSeekModelId(""); await { model.modelId.value.isEmpty() }
            withContext(Dispatchers.Main) { model.runTest() }
            check("no-model-is-not-success", model.test.phase == TestPhase.NeedsInput && calls.get() == 0)
            preferences.setDeepSeekModelId("explicit-settings-model"); await { model.modelId.value == "explicit-settings-model" }
            withContext(Dispatchers.Main) { model.runTest() }
            await { model.test.phase == TestPhase.Ready }
            check("deepseek-complete-response-only", model.test.provider == Provider.DeepSeek && model.test.modelId == "explicit-settings-model" && calls.get() == 1)
            status.set(401)
            withContext(Dispatchers.Main) { model.runTest() }
            await { model.test.phase == TestPhase.Failed }
            check("deepseek-auth-failure-keeps-source", model.test.provider == Provider.DeepSeek && model.test.message.contains("Authentication") && !model.test.message.contains("synthetic-u03"))
            status.set(200)
            f.credentials.writeCredential(Provider.AMapWeb, "synthetic-u03-web")
            val beforeWeb = calls.get()
            withContext(Dispatchers.Main) { model.openTest(Provider.AMapWeb); model.runTest() }
            check("web-empty-query-never-fakes-ready", model.test.phase == TestPhase.NeedsInput && calls.get() == beforeWeb)
            withContext(Dispatchers.Main) { model.updateWebQuery("明确查询词"); model.runTest() }
            await { model.test.phase == TestPhase.Ready }
            check("web-real-client-response", model.test.provider == Provider.AMapWeb && calls.get() == beforeWeb + 1)
            hold.set(1)
            try {
                withContext(Dispatchers.Main) { model.openTest(Provider.DeepSeek); model.runTest() }
                kotlin.check(withContext(Dispatchers.IO) { started.await(5, TimeUnit.SECONDS) })
                f.credentials.writeCredential(Provider.DeepSeek, "synthetic-u03-replaced")
                await { model.test.phase == TestPhase.Cancelled }
                withContext(Dispatchers.Main) { model.openTest(Provider.AMapWeb); model.runTest() }
                await { model.test.phase == TestPhase.Ready }
            } finally { release.countDown() }
            await { http.dispatcher.runningCallsCount() == 0 }
            check("revision-cancel-late-result-keeps-new-provider", model.test.provider == Provider.AMapWeb && model.test.phase == TestPhase.Ready)

            val blocker = File(root, "blocked-parent").apply { writeText("not a directory") }
            val failingPreferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = dataScope) { File(blocker, "display.preferences_pb") })
            val failing = withContext(Dispatchers.Main) { f.makeModel(failingPreferences).also { f.owners.put("failing", it); it.open(f.source, SettingsEntry.Assistant) } }
            withContext(Dispatchers.Main) { failing.openDisplay(); failing.updateDisplay { expected } }
            val failed = withContext(Dispatchers.Main) { failing.applyDisplay() }
            check("display-io-failure-keeps-draft", failed.status == MutationStatus.save_failed && failing.displayDraft == expected && failing.page == SettingsPage.A_DISPLAY)
            withContext(Dispatchers.Main) { failing.back(); failing.openModel(); failing.updateModel("retained-model-id") }
            val modelFailure = withContext(Dispatchers.Main) { failing.saveModel() }
            check("model-io-failure-keeps-input", modelFailure.status == MutationStatus.save_failed && failing.modelDraft == "retained-model-id" && failing.page == SettingsPage.A_MODEL)
            File(root, "profiles.json.new").mkdirs()
            withContext(Dispatchers.Main) { model.open(f.source, SettingsEntry.Assistant); model.updateName(ProfileRole.user, "失败时的名字") }
            val nameFailure = withContext(Dispatchers.Main) { model.saveNames() }
            check("profile-io-failure-keeps-input-and-avatar", nameFailure.status == MutationStatus.save_failed && model.names[ProfileRole.user]?.value == "失败时的名字" &&
                f.profiles.profile(ProfileRole.user)?.getString("name") == "头像应用时的最新名字")
            val binding = InstalledBinding.read(context)
            check("binding-uses-installed-package-certificate", binding.packageName == context.packageName && binding.sha1.isNotEmpty() && binding.sha1.all { it.matches(Regex("[0-9A-F]{2}(:[0-9A-F]{2}){19}")) })
            File(context.filesDir, "qa-settings-reopen.json").writeText(obj("directory" to root.name, "assistantAvatar" to newAvatar,
                "userAvatar" to f.profiles.profile(ProfileRole.user)!!.getString("avatarAssetId")).toString())
        } finally {
            release.countDown()
            withContext(Dispatchers.Main) { f.owners.clear() }
            dataJob.cancelAndJoin()
        }
        results
    }

    /** Run only after actual app-process restart. Reads synthetic state created by run(). */
    @JvmStatic fun reopen(context: Context): JSONArray = runBlocking {
        val handoff = JSONObject(File(context.filesDir, "qa-settings-reopen.json").readText())
        val root = File(context.filesDir, "qa-settings/${handoff.getString("directory")}")
        val job = SupervisorJob()
        try {
            val preferences = PreferencesStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(root, "display.preferences_pb") })
            val profiles = ProfileStore(root, AssetStore(root))
            JSONArray().put(obj("id" to "U03-reopen-profile-display-model-independent", "passed" to (
                preferences.display.first() == DisplayPreferences(1.3f, .88f, CardDensity.roomy, 16, 12) && preferences.navigationMode.first() == "walking" &&
                preferences.deepSeekModelId.first() == "explicit-settings-model" && profiles.profile(ProfileRole.assistant)?.getString("name") == "改名保留最新头像" &&
                profiles.profile(ProfileRole.user)?.getString("name") == "头像应用时的最新名字" &&
                profiles.profile(ProfileRole.assistant)?.getString("avatarAssetId") == handoff.getString("assistantAvatar") &&
                profiles.profile(ProfileRole.user)?.getString("avatarAssetId") == handoff.getString("userAvatar"))))
        } finally { job.cancelAndJoin() }
    }
}
