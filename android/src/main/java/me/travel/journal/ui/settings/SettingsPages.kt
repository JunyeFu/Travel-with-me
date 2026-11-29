package me.travel.journal.ui.settings

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.travel.journal.application.ImportActions
import me.travel.journal.application.MediaApplyResult
import me.travel.journal.application.MediaTarget
import me.travel.journal.data.*
import me.travel.journal.objects
import me.travel.journal.title
import me.travel.journal.ui.components.*
import me.travel.journal.ui.library.LibraryIcons
import me.travel.journal.ui.map.AmapSdkState
import me.travel.journal.ui.map.AmapSdkSession
import me.travel.journal.ui.map.AmapPrivacyExplanation
import me.travel.journal.ui.map.AmapPrivacyPolicy
import me.travel.journal.ui.map.AmapPrivacyPolicyLabel
import me.travel.journal.ui.map.AmapPrivacyTitle
import me.travel.journal.ui.map.sdkPrivacy
import me.travel.journal.ui.media.AssetPhoto
import me.travel.journal.ui.media.MediaPage
import me.travel.journal.ui.media.MediaPreviewLabels
import me.travel.journal.ui.theme.WarmTheme
import me.travel.journal.ui.theme.WarmColors
import me.travel.journal.ui.theme.LocalDisplayPreferences
import me.travel.journal.ui.theme.LocalReduceMotion

data class InstalledBinding(val packageName: String, val sha1: List<String>, val failure: String = "") {
    companion object {
        @Suppress("DEPRECATION")
        fun read(context: Context): InstalledBinding = try {
            val manager = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= 28)
                manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners.orEmpty()
            else manager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty()
            InstalledBinding(context.packageName, signatures.map { signature ->
                MessageDigest.getInstance("SHA-1").digest(signature.toByteArray()).joinToString(":") { "%02X".format(it.toInt() and 255) }
            })
        } catch (_: PackageManager.NameNotFoundException) { InstalledBinding(context.packageName, emptyList(), "当前安装签名无法读取") }
    }
}

/** The root owns external routes; settings owns drafts and the fixed media session ID. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHost(
    ctx: ComponentActivity, model: SettingsViewModel, assets: AssetStore,
    onReturn: (SettingsSource) -> Unit,
    onRenameTrip: (SettingsSource) -> Unit, onDaySettings: (SettingsSource) -> Unit,
    onShare: (SettingsSource) -> Unit, onNavigationSettings: (SettingsSource) -> Unit,
    onOpenMap: (SettingsSource) -> Unit,
    modifier: Modifier = Modifier,
    sdkState: AmapSdkState? = null, sdkCredentialRevision: Int? = null,
    sdkSession: AmapSdkSession? = null, sdkConsent: AmapSdkConsent = AmapSdkConsent.Unanswered,
    sdkConsentBusy: Boolean = false,
    saveSdkConsent: (AmapSdkConsent, () -> Unit) -> Unit = { _, _ -> },
    onLeaveTest: ((ServiceTest) -> Unit)? = null,
    onLibraryImport: (() -> Unit)? = null,
    onLibraryManage: (() -> Unit)? = null,
    onManageTrip: ((SettingsSource) -> Unit)? = null,
) {
    val appPrivacy = LocalAppPrivacyUi.current
    val profiles by model.profileState.collectAsStateWithLifecycle()
    val workspace by model.workspace.store.raw.collectAsStateWithLifecycle()
    val states by model.credentials.states.collectAsStateWithLifecycle()
    val revisions by model.credentials.revisions.collectAsStateWithLifecycle()
    val selectedModel by model.modelId.collectAsStateWithLifecycle()
    val mode by model.navigationMode.collectAsStateWithLifecycle()
    val bubbleColors by model.bubbleColors.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    fun back() {
        if ((model.page == SettingsPage.A_TEST || model.page == SettingsPage.A_SDK) && !model.busy) onLeaveTest?.invoke(model.test)
        model.back()?.let(onReturn)
    }
    val mediaId = model.mediaId
    if (mediaId != null) {
        val previewTrips = remember(workspace) { model.workspace.store.snapshot()?.getJSONArray("trips")?.let(::objects).orEmpty() }
        MediaPage(ctx, model.media, mediaId, labels = { request ->
            when (val target = request.target) {
                is MediaTarget.TripCover -> {
                    val trip = previewTrips.find { it.getString("id") == target.tripId }
                    if (trip == null) MediaPreviewLabels("") else {
                        val dayCount = trip.getJSONArray("days").length()
                        val placeCount = ImportActions.allEvents(trip).size
                        val subtitle = listOf(trip.optString("city"), "${dayCount}天", "${placeCount}个地点")
                            .filter(String::isNotBlank).joinToString(" · ")
                        MediaPreviewLabels(trip.title(), subtitle, assessmentLabel = "时间评估")
                    }
                }
                is MediaTarget.Avatar -> MediaPreviewLabels("${roleLabel(target.role)}的头像", model.names[target.role]?.value.orEmpty())
                else -> MediaPreviewLabels("")
            }
        }, onCancelled = { model.mediaFinished(mediaId) }, onFinished = { result ->
            if (result is MediaApplyResult.Applied) model.mediaFinished(result.request.id)
        })
        return
    }
    val imeVisible = WindowInsets.isImeVisible
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    BackHandler {
        val acceptsKeyboard = when (model.page) {
            SettingsPage.P09, SettingsPage.A_NAME, SettingsPage.A_MODEL, SettingsPage.A_TEST -> true
            else -> false
        }
        if (acceptsKeyboard && (imeVisible ||
                ViewCompat.getRootWindowInsets(ctx.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true)) {
            keyboard?.hide()
            focus.clearFocus()
        } else {
            back()
        }
    }
    if (model.source.route.isEmpty()) {
        WarmFormPage("设置无法打开", modifier, onBack = ::back) { Text("设置来源已失效，请从原页面重新进入") }
        return
    }
    val trip = remember(workspace, model.source.tripId) { model.trip() }
    val profileValues = remember(profiles) { ProfileRole.entries.associateWith { model.profiles.store.profile(it) } }
    fun avatar(role: ProfileRole) = profileValues[role].profileAvatarAssetId()
    when (model.page) {
        SettingsPage.P09 -> WarmFormPage("助手设置", modifier, onBack = ::back, actions = {
            WarmActionButton("保存设置", modifier = Modifier.fillMaxWidth(), enabled = !model.busy, onClick = {
                scope.launch { if (model.saveAssistantSettings().accepted) back() }
            })
        }) {
            if (profiles == null) SettingsFeedback("资料暂时无法读取，原内容已保留")
            ProfileRole.entries.reversed().forEach { role ->
                WarmCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ProfileAvatar(assets, avatar(role), role, Modifier.size(54.dp))
                        Column(Modifier.weight(1f)) {
                            Text(roleLabel(role), style = MaterialTheme.typography.titleSmall)
                            WarmActionButton("更换头像", { model.openAvatar(role) },
                                Modifier.semantics { contentDescription = "更换${roleLabel(role)}的头像" },
                                enabled = !model.busy, style = WarmActionStyle.text)
                        }
                    }
                    val invalidName = role in model.invalidNames
                    WarmInput(model.names.getValue(role).value, { model.updateName(role, it) }, "${roleLabel(role)}的名字",
                        enabled = !model.busy, isError = invalidName, supportingText = "请填写名字".takeIf { invalidName })
                }
            }
            bubbleColors?.let {
                ChatBubbleSettings(it.copy(userBlue = model.userBubbleBlue ?: it.userBlue,
                    assistantGreen = model.assistantBubbleGreen ?: it.assistantGreen), !model.busy,
                    model::chooseUserBubble, model::chooseAssistantBubble, model::resetBubbleColors)
            }
            WarmInfoRow("名字设置", "分别编辑两个身份", onClick = if (model.busy) null else model::openNames)
            WarmInfoRow("模型与地图服务", "DeepSeek · 高德Web · Android地图", onClick = if (model.busy) null else model::openServices)
            WarmInfoRow("高德导航", when (mode) { "walking" -> "步行"; "riding" -> "骑行"; else -> "驾车" }, onClick = if (model.busy) null else ({ onNavigationSettings(model.source) }))
            WarmInfoRow("显示与排版", "文字、卡片与间距", onClick = if (model.busy) null else ({ scope.launch { model.openDisplay() }; Unit }))
            appPrivacy?.let { WarmInfoRow("隐私与授权", if (it.mode.allowsNetwork) "联网功能已启用" else "仅离线使用", onClick = it.open) }
            SettingsFeedback(model.message)
        }
        SettingsPage.A_SETTINGS -> WarmFormPage("行程设置", modifier, onBack = ::back, centerTitle = true, horizontalPadding = 12.dp) {
            val librarySettings = onLibraryImport != null || onLibraryManage != null
            val enabled = !model.busy
            if (trip != null) {
                SettingsGroup {
                    Column(Modifier.heightIn(min = 64.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center) {
                        Text(trip.title(), style = MaterialTheme.typography.titleSmall)
                        Text("${trip.optString("city")} · ${trip.getJSONArray("days").length()}天", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val cover: () -> Unit = { scope.launch { model.beginCover() } }
                val rename = { onRenameTrip(model.source) }
                val day = { onDaySettings(model.source) }
                val share = { onShare(model.source) }
                SettingsGroup {
                    SettingsActionRow("更换封面", LibraryIcons.photo, enabled, cover)
                    HorizontalDivider()
                    SettingsActionRow("行程名称", LibraryIcons.edit, enabled, rename)
                    HorizontalDivider()
                    SettingsActionRow("当天安排", WarmIcons.trip, enabled, day)
                    HorizontalDivider()
                    SettingsActionRow("分享行程", LibraryIcons.share, enabled, share)
                }
                if (onManageTrip != null) {
                    SettingsGroup { SettingsActionRow("管理当前行程", WarmIcons.settings, enabled, { onManageTrip(model.source) }) }
                }
            } else if (!librarySettings) {
                Text("原行程已不存在，请返回来源页面")
            }
            val assistant = model::openAssistant
            val display: () -> Unit = { scope.launch { model.openDisplay() } }
            if (librarySettings || trip != null) {
                Text("探索", style = MaterialTheme.typography.titleSmall)
                SettingsGroup { SettingsActionRow("助手设置", WarmIcons.settings, enabled, assistant) }
                SettingsGroup { SettingsActionRow("显示与排版", WarmIcons.settings, enabled, display) }
            }
            if (librarySettings) {
                Text("行程库", style = MaterialTheme.typography.titleSmall)
                onLibraryImport?.let { action ->
                    SettingsGroup { SettingsActionRow("导入文本或文件", LibraryIcons.file, enabled, action, showChevron = true) }
                }
                onLibraryManage?.let { action ->
                    SettingsGroup { SettingsActionRow("管理行程", WarmIcons.library, enabled, action, showChevron = true) }
                }
            }
            appPrivacy?.let { SettingsGroup { SettingsActionRow("隐私与授权", WarmIcons.settings, enabled, it.open) } }
            SettingsFeedback(model.message)
        }
        SettingsPage.A_NAME -> WarmFormPage("名字", modifier, onBack = ::back, centerTitle = true, topActions = {
            WarmActionButton("保存", { scope.launch { model.saveNames() } }, style = WarmActionStyle.text, enabled = !model.busy)
        }) {
            ProfileRole.entries.reversed().forEach { role ->
                val invalidName = role in model.invalidNames
                WarmInput(model.names.getValue(role).value, { model.updateName(role, it) },
                    if (role == ProfileRole.assistant) "助手名字" else "我的名字",
                    enabled = !model.busy, isError = invalidName, supportingText = "请填写名字".takeIf { invalidName })
            }
            SettingsFeedback(model.message)
        }
        SettingsPage.A_AVATAR -> {
            val role = model.avatarRole
            WarmFormPage("更换头像", modifier, onBack = ::back, centerTitle = true, horizontalPadding = 12.dp, actions = {
                Column(verticalArrangement = Arrangement.spacedBy(LocalDisplayPreferences.current.verticalGapDp.dp)) {
                    ProfileRole.entries.reversed().forEach { target ->
                        WarmActionButton("选择照片设为${if (target == ProfileRole.user) "我的" else "助手"}头像", { scope.launch { model.beginAvatar(target) } },
                            Modifier.fillMaxWidth(), enabled = !model.busy, style = if (target == role) WarmActionStyle.primary else WarmActionStyle.tonal)
                    }
                }
            }) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    ProfileAvatar(assets, avatar(role), role, Modifier.widthIn(max = 256.dp).fillMaxWidth().aspectRatio(1f))
                }
                SettingsFeedback(model.message)
            }
        }
        SettingsPage.K10 -> WarmFormPage("服务配置", modifier, onBack = ::back, horizontalPadding = 12.dp, actions = {
            WarmActionButton("完成配置", ::back, Modifier.fillMaxWidth().heightIn(min = 48.dp))
        }) {
            Text("使用你自己的 API Key", style = MaterialTheme.typography.titleSmall)
            Text("我们不提供 API 服务。凭据仅保存在本机。", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Provider.entries.forEach { provider ->
                val (heading, keyLabel) = when (provider) {
                    Provider.DeepSeek -> "DeepSeek" to "API Key"
                    Provider.AMapWeb -> "高德 · Web 服务" to "Web 服务 Key"
                    Provider.AMapSdk -> "高德 · Android SDK" to "Android SDK Key"
                }
                val status = when (states[provider]) {
                    CredentialState.Configured -> "已配置 · 编辑"
                    CredentialState.RequiresConfiguration -> "无法读取 · 重新填写"
                    else -> "未配置 · 填写"
                }
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(heading, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    WarmInput(status, {}, keyLabel, onOpen = { model.openKey(provider) }, minHeight = 56.dp)
                    when (provider) {
                        Provider.DeepSeek -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton({ scope.launch { model.openModel() } },
                                Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "模型ID" },
                                contentPadding = PaddingValues(horizontal = 10.dp)) {
                                Text(selectedModel.ifBlank { "选择模型" }, Modifier.weight(1f, fill = false),
                                    style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(WarmIcons.chevron, null, Modifier.size(18.dp))
                            }
                            WarmActionButton("测试连接", { model.openTest(provider) },
                                Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = "测试DeepSeek" },
                                style = WarmActionStyle.tonal, horizontalPadding = 10.dp)
                        }
                        Provider.AMapWeb -> WarmActionButton("测试地图服务", { model.openTest(provider) },
                            Modifier.fillMaxWidth().heightIn(min = 48.dp), style = WarmActionStyle.tonal)
                        Provider.AMapSdk -> {
                            WarmActionButton("绑定信息与地图验证", model::openSdk,
                                Modifier.heightIn(min = 48.dp), style = WarmActionStyle.text, horizontalPadding = 0.dp)
                            if (states[provider] == CredentialState.Configured) {
                                Text(sdkText(states[provider], sdkState, sdkCredentialRevision, revisions.getValue(Provider.AMapSdk)),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            WarmActionButton("管理或重置服务凭据", model::openCredentialOverview, style = WarmActionStyle.text)
        }
        SettingsPage.A_KEY -> key(model.keyProvider) { ServiceSettings(ctx, model.credentials, ::back, model.keyProvider) }
        SettingsPage.A_MODEL -> WarmFormPage("模型", modifier, onBack = ::back, centerTitle = true, horizontalPadding = 12.dp, actions = {
            WarmActionButton("保存模型ID", { scope.launch { model.saveModel() } }, Modifier.fillMaxWidth(), enabled = !model.busy)
        }) {
            WarmInput(model.modelDraft, model::updateModel, "DeepSeek模型ID", enabled = !model.busy, singleLine = true)
            OutlinedButton(onClick = {
                model.updateModel("")
                scope.launch { model.saveModel() }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !model.busy,
                shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface)) {
                Text("不选择模型", style = MaterialTheme.typography.labelLarge)
            }
            SettingsFeedback(model.message)
        }
        SettingsPage.A_DISPLAY -> model.displayDraft?.let { draft -> WarmTheme(draft, reduceMotion = LocalReduceMotion.current) {
            val title = "显示与排版"
            val resetLabel = "重置"
            val measure = rememberTextMeasurer()
            val density = LocalDensity.current
            val titleWidth = measure.measure(title, style = MaterialTheme.typography.titleLarge, softWrap = false).size.width
            val resetWidth = measure.measure(resetLabel, style = MaterialTheme.typography.labelLarge, softWrap = false).size.width
            val topBarPadding = 24.dp
            val backButtonWidth = 48.dp
            val buttonPadding = 32.dp
            val reset: @Composable () -> Unit = {
                WarmActionButton(resetLabel, model::resetDisplay, enabled = !model.busy, style = WarmActionStyle.tonal)
            }
            BoxWithConstraints(modifier.fillMaxSize()) {
                val bars = WindowInsets.systemBars
                val direction = androidx.compose.ui.platform.LocalLayoutDirection.current
                val resetFits = with(density) {
                    titleWidth + maxOf(58.dp.roundToPx(), resetWidth + buttonPadding.roundToPx()) +
                        (topBarPadding + backButtonWidth).roundToPx() + bars.getLeft(this, direction) +
                        bars.getRight(this, direction) <= constraints.maxWidth
                }
                WarmFormPage(title, onBack = ::back, horizontalPadding = 12.dp,
                    topActions = { if (resetFits) reset() }, belowTopBar = {
                        if (!resetFits) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.End) { reset() }
                    }, actions = {
                        WarmActionButton("应用设置", { scope.launch { model.applyDisplay() } }, Modifier.fillMaxWidth(), enabled = !model.busy)
                    }) {
                    DisplayPreviewCard()
                    DisplayChoices("文字大小", listOf(1f to "标准", 1.15f to "较大", 1.3f to "更大"), draft.fontScale, !model.busy) { value -> model.updateDisplay { it.copy(fontScale = value) } }
                    DisplayChoices("卡片宽度", listOf(.88f to "88%", .94f to "94%", 1f to "100%"), draft.cardWidthRatio, !model.busy) { value -> model.updateDisplay { it.copy(cardWidthRatio = value) } }
                    DisplayChoices("卡片高度", listOf(CardDensity.compact to "紧凑", CardDensity.comfortable to "舒适", CardDensity.roomy to "宽松"), draft.cardDensity, !model.busy) { value -> model.updateDisplay { it.copy(cardDensity = value) } }
                    DisplayChoices("横向间距", listOf(8 to "紧凑", 12 to "标准", 16 to "宽松"), draft.horizontalGapDp, !model.busy) { value -> model.updateDisplay { it.copy(horizontalGapDp = value) } }
                    DisplayChoices("纵向间距", listOf(8 to "紧凑", 12 to "标准", 16 to "宽松"), draft.verticalGapDp, !model.busy) { value -> model.updateDisplay { it.copy(verticalGapDp = value) } }
                    SettingsFeedback(model.message)
                }
            }
        } }
        SettingsPage.A_TEST -> {
            val test = model.test
            val prerequisite = model.testPrerequisite(states[test.provider], selectedModel)
            val shown = if (test.phase == TestPhase.Running) test else prerequisite ?: test
            val needsKey = shown.phase == TestPhase.NotConfigured
            val needsModel = shown.phase == TestPhase.NeedsInput && shown.provider == Provider.DeepSeek
            val testReady = shown.phase == TestPhase.Ready
            WarmFormPage("连接测试", modifier, onBack = ::back, centerTitle = true, horizontalPadding = 12.dp, actions = {
                val actionModifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                if (testReady) WarmActionButton("完成", ::back, actionModifier)
                else if (shown.phase == TestPhase.Running) WarmActionButton("取消测试", { model.cancelTest() },
                    actionModifier, style = WarmActionStyle.tonal)
                else if (!needsKey && !needsModel) WarmActionButton("开始测试", model::runTest, actionModifier, enabled = prerequisite == null)
            }) {
                if (testReady) {
                    Column(Modifier.fillMaxWidth().padding(top = 42.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val colors = MaterialTheme.colorScheme
                        Icon(WarmIcons.check, null, Modifier.size(48.dp), tint = colors.tertiary)
                        Text("连接成功", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(providerLabel(shown.provider), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        shown.resultDetail?.let { detail ->
                            Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center)
                        }
                    }
                } else if (needsKey || needsModel) {
                    Text(providerLabel(shown.provider), style = MaterialTheme.typography.titleSmall)
                    WarmCard {
                        Text(if (needsKey) "连接前需配置凭据" else "连接前需选择模型", style = MaterialTheme.typography.titleSmall)
                        Text(shown.message, style = MaterialTheme.typography.bodyLarge)
                    }
                    if (needsKey) WarmActionButton("配置此服务", { model.openKey(shown.provider) }, Modifier.fillMaxWidth())
                    else WarmActionButton("选择模型", { scope.launch { model.openModel() } }, Modifier.fillMaxWidth())
                } else {
                    Text(providerLabel(shown.provider), style = MaterialTheme.typography.titleSmall)
                    if (shown.provider == Provider.AMapWeb) WarmInput(model.webQuery, model::updateWebQuery, "地点查询词", enabled = shown.phase != TestPhase.Running)
                    else if (shown.provider == Provider.DeepSeek) WarmInfoRow("模型ID", selectedModel.ifBlank { "未选择" })
                    Text(shown.message, style = MaterialTheme.typography.bodyLarge,
                        color = if (shown.phase == TestPhase.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    shown.modelId?.let { WarmInfoRow("本次模型", it) }
                }
            }
        }
        SettingsPage.A_SDK -> SdkBindingPage(ctx, modifier,
            if (appPrivacy?.mode?.allowsNetwork == false) "仅离线使用，高德 SDK 验证已暂停"
            else sdkText(states[Provider.AMapSdk], sdkState, sdkCredentialRevision, revisions.getValue(Provider.AMapSdk)),
            onBack = ::back, onConfigure = { model.openKey(Provider.AMapSdk) }, onValidate = { onOpenMap(model.source) },
            test = model.test.takeIf { it.provider == Provider.AMapSdk && sdkConsent == AmapSdkConsent.Granted },
            canVerify = sdkSession != null && states[Provider.AMapSdk] == CredentialState.Configured &&
                appPrivacy?.mode?.allowsNetwork != false,
            sdkConsent = sdkConsent, sdkConsentBusy = sdkConsentBusy,
            onVerify = {
                if (sdkSession != null) saveSdkConsent(AmapSdkConsent.Granted) {
                    if (scope.isActive) {
                        model.runSdkTest(ctx, sdkSession, AmapSdkConsent.Granted.sdkPrivacy())
                    }
                }
            },
            onDecline = { saveSdkConsent(AmapSdkConsent.Declined) {} },
            onWithdraw = {
                model.cancelTest()
                saveSdkConsent(AmapSdkConsent.Declined) {}
            },
            onCancel = { model.cancelTest() })
    }
}

@Composable
private fun SdkBindingPage(ctx: Context, modifier: Modifier, status: String,
    onBack: () -> Unit, onConfigure: () -> Unit, onValidate: () -> Unit,
    test: ServiceTest?, canVerify: Boolean, sdkConsent: AmapSdkConsent, sdkConsentBusy: Boolean,
    onVerify: () -> Unit, onDecline: () -> Unit, onWithdraw: () -> Unit, onCancel: () -> Unit,
) {
    val binding by produceState<InstalledBinding?>(null, ctx.packageName) {
        value = withContext(Dispatchers.IO) { InstalledBinding.read(ctx) }
    }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    val verifying = test?.phase == TestPhase.Running
    if (showPrivacy) AlertDialog(onDismissRequest = { showPrivacy = false }, containerColor = WarmColors.dialog,
        title = { Text(AmapPrivacyTitle, style = MaterialTheme.typography.headlineSmall.copy(lineBreak = LineBreak.Heading)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AmapPrivacyExplanation)
                WarmActionButton(AmapPrivacyPolicyLabel, { uriHandler.openUri(AmapPrivacyPolicy) },
                    style = WarmActionStyle.text)
            }
        }, confirmButton = { WarmActionButton("同意并验证", { showPrivacy = false; onVerify() }) },
        dismissButton = { WarmActionButton("暂不启用", { showPrivacy = false; onDecline() }, style = WarmActionStyle.tonal) })
    val packageName = binding?.packageName ?: ctx.packageName
    val fingerprints = binding?.sha1.orEmpty()
    val codeStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace)
    var copyFeedback by remember { mutableStateOf("") }
    fun copy(value: String, message: String) {
        clipboard.setText(AnnotatedString(value))
        copyFeedback = message
    }
    val stacked = LocalDensity.current.fontScale > 1.3f || LocalDisplayPreferences.current.fontScale > 1.3f
    WarmFormPage("应用绑定信息", modifier, onBack = onBack, centerTitle = true, actions = {
        WarmActionButton("返回服务配置", onBack, Modifier.fillMaxWidth())
    }) {
        Text("包名", style = MaterialTheme.typography.bodySmall)
        WarmCard { BindingValue(packageName, '.', codeStyle) }
        Text("签名指纹（SHA-1）", style = MaterialTheme.typography.bodySmall)
        WarmCard {
            when {
                binding == null -> Text("正在读取安装签名")
                fingerprints.isEmpty() -> {
                    Text("无法读取签名证书", style = MaterialTheme.typography.titleSmall)
                    Text(binding?.failure.orEmpty().ifBlank { "当前安装没有可读签名证书" })
                }
                else -> fingerprints.forEach { BindingValue(it, ':', codeStyle) }
            }
        }
        WarmCard {
            @Composable fun CopyActions(packageModifier: Modifier, signatureModifier: Modifier) {
                BindingCopyButton("复制包名", packageModifier) { copy(packageName, "已复制包名") }
                BindingCopyButton("复制 SHA-1", signatureModifier, enabled = fingerprints.isNotEmpty()) {
                    copy(fingerprints.joinToString("\n"), "已复制 SHA-1")
                }
            }
            if (stacked) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyActions(Modifier.fillMaxWidth(), Modifier.fillMaxWidth())
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyActions(Modifier.weight(1f), Modifier.weight(1f))
            }
            if (copyFeedback.isNotEmpty()) Text(copyFeedback, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall)
        }
        Text(test?.takeIf { it.phase != TestPhase.Idle }?.message ?: status,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium,
            color = if (test?.phase == TestPhase.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        WarmActionButton("配置Android SDK Key", onConfigure, style = WarmActionStyle.tonal, enabled = !verifying)
        if (verifying) WarmActionButton("取消测试", onCancel, style = WarmActionStyle.tonal)
        else WarmActionButton("验证 SDK Key", { if (sdkConsent == AmapSdkConsent.Granted) onVerify() else showPrivacy = true },
            enabled = canVerify && !sdkConsentBusy)
        WarmActionButton("打开地图验证", onValidate, enabled = !verifying && !sdkConsentBusy)
        if (sdkConsent == AmapSdkConsent.Granted) {
            WarmActionButton("撤回高德 SDK 授权", onWithdraw, style = WarmActionStyle.tonal)
        }
    }
}

@Composable
private fun BindingValue(value: String, separator: Char, style: TextStyle) {
    // Offer the renderer a break after each segment without changing the spoken or copied value.
    val wrapped = remember(value, separator) { value.replace(separator.toString(), "${separator}\u200B") }
    Text(wrapped, Modifier.clearAndSetSemantics { text = AnnotatedString(value) }, style = style)
}

@Composable
private fun BindingCopyButton(label: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onSurface), contentPadding = PaddingValues(horizontal = 12.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    val width = LocalDisplayPreferences.current.cardWidthRatio
    Surface(Modifier.widthIn(max = 336.dp).fillMaxWidth(width), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 12.dp), content = content)
    }
}

@Composable
private fun SettingsActionRow(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit, showChevron: Boolean = false) {
    val preferences = LocalDisplayPreferences.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = enabled, onClick = onClick)
        .padding(vertical = preferences.cardDensity.paddingDp.dp),
        horizontalArrangement = Arrangement.spacedBy(preferences.horizontalGapDp.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(24.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (showChevron) Icon(WarmIcons.chevron, null, Modifier.size(24.dp))
    }
}

@Composable
private fun DisplayPreviewCard() {
    WarmCard(Modifier.semantics { contentDescription = "排版预览" }) {
        Row(horizontalArrangement = Arrangement.spacedBy(LocalDisplayPreferences.current.horizontalGapDp.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center) {
                Icon(WarmIcons.hotel, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                Text("从酒店出发", style = MaterialTheme.typography.titleSmall)
                Text("汉庭酒店 · 通州会议中心店", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> DisplayChoices(title: String, choices: List<Pair<T, String>>, selected: T, enabled: Boolean, choose: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = colors.surface) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val longestLabel = choices.maxOf { (_, label) ->
                    with(density) { measurer.measure(label, labelStyle, softWrap = false).size.width.toDp() }
                }
                if (longestLabel + 42.dp <= maxWidth / choices.size) {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        choices.forEachIndexed { index, (value, label) ->
                            SegmentedButton(selected = selected == value, onClick = { choose(value) },
                                shape = SegmentedButtonDefaults.itemShape(index, choices.size), enabled = enabled,
                                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$title：$label" },
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = colors.primaryContainer,
                                    activeContentColor = colors.onSurface, activeBorderColor = colors.outlineVariant,
                                    inactiveContainerColor = colors.surface, inactiveBorderColor = colors.outlineVariant),
                                label = { Text(label, style = labelStyle, softWrap = false) })
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, colors.outlineVariant)) {
                        Column(Modifier.fillMaxWidth().selectableGroup()) {
                            choices.forEachIndexed { index, (value, label) ->
                                if (index > 0) HorizontalDivider()
                                val active = selected == value
                                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .background(if (active) colors.primaryContainer else colors.surface)
                                    .semantics { contentDescription = "$title：$label" }
                                    .selectable(active, enabled, Role.RadioButton) { choose(value) }
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                                        if (active) Icon(WarmIcons.check, null, tint = colors.primary)
                                    }
                                    Text(label, style = labelStyle)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun ProfileAvatar(assets: AssetStore, assetId: String?, role: ProfileRole, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val assistant = role == ProfileRole.assistant
    Box(modifier.clip(CircleShape).background(if (assistant) colors.primaryContainer else colors.outlineVariant), contentAlignment = Alignment.Center) {
        if (assetId == null) Icon(if (assistant) WarmIcons.explore else WarmIcons.walk, null,
            Modifier.fillMaxSize(.55f), tint = colors.onSurfaceVariant)
        else AssetPhoto(assets, assetId, "${roleLabel(role)}的头像", Modifier.fillMaxSize())
    }
}
private fun credentialText(state: CredentialState?) = when (state) {
    CredentialState.Configured -> "已配置，尚需实际测试"; CredentialState.RequiresConfiguration -> "配置无法读取，请重新填写或重置"; else -> "未配置"
}
private fun sdkText(credential: CredentialState?, state: AmapSdkState?, reportedRevision: Int?, currentRevision: Int): String {
    if (credential != CredentialState.Configured) return credentialText(credential)
    if (reportedRevision != currentRevision) return "Android SDK Key 已配置，等待验证"
    return when (state) {
        AmapSdkState.NotConfigured -> "Android SDK未配置"
        AmapSdkState.RequiresConfiguration -> "Android SDK凭据无法读取"
        AmapSdkState.PrivacyRequired -> "地图隐私条款尚未确认"
        AmapSdkState.Offline -> "仅离线使用，高德地图已暂停"
        AmapSdkState.Initialized -> "SDK已初始化；鉴权与地图显示尚未验证"
        AmapSdkState.InitializationFailed -> "地图SDK初始化失败"
        AmapSdkState.RestartRequired -> "SDK凭据已更换，需要重启应用后验证"
        null -> "地图尚未验证"
    }
}
@Composable private fun SettingsFeedback(message: String) { if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
