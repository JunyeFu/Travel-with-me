package me.travel.journal.repairs

import android.app.Instrumentation
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import me.travel.journal.application.ImportActions
import me.travel.journal.data.Provider
import me.travel.journal.JournalApplication
import me.travel.journal.MainActivity
import me.travel.journal.obj
import me.travel.journal.objects
import me.travel.journal.services.AmapClient
import me.travel.journal.ui.library.ImportViewModel
import me.travel.journal.ui.library.LibraryStage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray

/** Exercise the actual launcher and navigation over the isolated visual QA fixture. */
object WarmLibraryFigmaChecks {
    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        check(context.packageName.endsWith(".visualqa")) { "Library Figma UI uses only the isolated visual QA package" }
        val app = context.applicationContext as JournalApplication
        val ui = LibraryUi(instrumentation, context.packageName)
        ui.await("workspace ready") { app.startupRecovery.value?.ready == true }
        val workspace = app.journalModel.workspace
        val before = requireNotNull(workspace.raw.value)
        val seed = requireNotNull(workspace.snapshot())
        check(objects(seed.getJSONArray("trips")).map { it.getString("title") } == listOf("五一北京行程", "杭州两天慢旅行"))
        check(seed.getString("activeTripId") == "demo-trip-bj-may")
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as ComponentActivity
        val library = ui.main { ViewModelProvider(activity)[ImportViewModel::class.java] }
        val evidence = File(context.filesDir, "qa-library-figma-ui").apply { mkdirs() }
        val results = JSONArray()
        fun record(id: String, detail: Any) { results.put(obj("id" to id, "passed" to true, "observed" to detail)) }
        fun stage(expected: LibraryStage) = ui.main { library.state.stage == expected && !library.state.busy }
        fun imeVisible() = ui.main {
            ViewCompat.getRootWindowInsets(activity.window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        suspend fun screenshot(id: String, verify: () -> Boolean) {
            ui.await(id, verify)
            delay(200)
            val file = File(evidence, "$id.png")
            ui.screenshot(file)
            record("B02-figma-shot-$id", file.name)
        }
        record("B02-figma-display", obj("systemFontScale" to context.resources.configuration.fontScale,
            "densityDpi" to context.resources.displayMetrics.densityDpi, "package" to context.packageName))
        ui.tap("行程库")
        screenshot("L06") { stage(LibraryStage.library) && ui.visible("杭州两天慢旅行") && ui.visible("当前行程") }
        ui.tap("五一北京行程，更多")
        screenshot("A_TRIPMENU") { ui.visible("重命名") && ui.visible("分享行程") && ui.visible("取消") && !ui.visible("删除行程") }
        ui.tap("重命名")
        ui.await("native rename focus") { stage(LibraryStage.edit_name) && imeVisible() && ui.hasEditor() }
        ui.input("亮马河漫步")
        screenshot("A_TEXT") { imeVisible() && ui.visible("亮马河漫步") &&
            ui.main { library.state.nameText == "亮马河漫步" } }
        ui.tap("返回")
        ui.await("rename cancel retained menu") { ui.visible("重命名") && stage(LibraryStage.library) }
        check(workspace.raw.value == before)
        record("B02-figma-name-back-keeps-original", "same trip menu and original core")
        ui.tap("取消")
        ui.tap("新建行程")
        ui.tap("填写名称")
        ui.await("create name editor") { stage(LibraryStage.edit_name) && ui.hasEditor() }
        ui.input("五一北京行程")
        ui.tap("完成")
        ui.await("return to new trip") { stage(LibraryStage.new_trip) && ui.visible("行程天数") }
        ui.tap("行程天数")
        ui.tap("4天")
        ui.await("date selection returned to the editable city row") {
            stage(LibraryStage.new_trip) && ui.main { library.state.dayCount == 4 } && ui.hasEditor()
        }
        ui.input("北京")
        if (imeVisible()) ui.back()
        screenshot("A_NEW") { stage(LibraryStage.new_trip) && !imeVisible() &&
            ui.main { library.state.newName == "五一北京行程" && library.state.dayCount == 4 && library.state.city == "北京" } }
        ui.tap("返回")
        check(workspace.raw.value == before)
        record("B02-figma-new-entry-collects-actual-values-and-back", "name, Beijing, four days; core unchanged")
        ui.tap("导入行程")
        screenshot("A_IMPORT") { stage(LibraryStage.import_trip) && ui.visible("对话创建") && ui.visible("导入示例行程") }
        ui.tap("导入示例行程")
        screenshot("A_ADJUST") { stage(LibraryStage.adjust) && ui.visible("草稿封面") &&
            ui.visible("北京四日慢旅行") && ui.visible("确认创建") }
        val draftId = ui.main { requireNotNull(library.draft()).getString("id") }
        check(workspace.raw.value == before)
        ui.tap("留出更多休息时间")
        ui.tap("返回")
        ui.await("sample back to import chooser") { stage(LibraryStage.import_trip) }
        check(workspace.raw.value == before)
        ui.tap("导入示例行程")
        ui.await("same sample restored") { stage(LibraryStage.adjust) && ui.main { library.draft()?.getString("id") == draftId && library.state.moreRest } }
        record("B02-figma-example-preview-and-return", "same draft and preference; core unchanged before confirmation")
        ui.tap("确认创建")
        ui.await("one adopted trip in formal core") {
            val trips = workspace.snapshot()?.getJSONArray("trips")?.let(::objects).orEmpty()
            trips.size == 3 && trips.count { it.getString("id") == draftId } == 1
        }
        record("B02-figma-example-confirm-adopts-once", draftId)
        results
    }

    @JvmStatic fun runSupplement(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        check(context.packageName.endsWith(".visualqa"))
        val app = context.applicationContext as JournalApplication
        val ui = LibraryUi(instrumentation, context.packageName)
        ui.await("workspace ready") { app.startupRecovery.value?.ready == true }
        val workspace = app.journalModel.workspace
        val originalCore = requireNotNull(workspace.raw.value)
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as ComponentActivity
        val library = ui.main { ViewModelProvider(activity)[ImportViewModel::class.java] }
        val evidence = File(context.filesDir, "qa-library-figma-supplement").apply { mkdirs() }
        val result = JSONArray()
        fun pass(id: String, details: Any = true) { result.put(obj("id" to id, "passed" to true, "observed" to details)) }
        suspend fun shot(id: String, expected: String) {
            ui.await(id) { ui.visible(expected) }
            delay(200)
            ui.screenshot(File(evidence, "$id.png"))
        }
        fun stage(expected: LibraryStage) = ui.main { library.state.stage == expected && !library.state.busy }
        fun eventById(id: String) = ui.main { ImportActions.allEvents(requireNotNull(library.draft())).single { it.getString("id") == id } }
        ui.tap("行程库")
        ui.tap("导入行程")
        ui.tap("导入示例行程")
        ui.await("sample created only as draft") { stage(LibraryStage.adjust) }
        val owner = ui.main { library.state.entryId }
        val original = ui.main { requireNotNull(library.draft()) }
        val exampleId = original.getString("id")
        val first = ImportActions.allEvents(original).first()
        val firstId = first.getString("id")
        val firstName = first.getString("title")
        ui.tap("返回")
        ui.tap("返回")
        ui.tap("设置")
        shot("A_SETTINGS_LIBRARY", "管理行程")
        ui.tap("导入文本或文件")
        ui.await("same owned import") { stage(LibraryStage.import_source) && ui.hasEditor() }
        val guide = "上午去天坛公园，下午逛前门和大栅栏。"
        ui.input(guide)
        ui.await("typed guide") { ui.visible(guide) }
        shot("A_IMPORT_SOURCE", guide)
        ui.tap("导入参数")
        ui.await("import options") { ui.visible("DeepSeek 模型 ID") }
        ui.input("北京", "城市（可选）")
        ui.input("deepseek-flash", "DeepSeek 模型 ID")
        shot("A_IMPORT_OPTIONS", "deepseek-flash")
        ui.tap("完成")
        ui.await("options back without changing guide") { ui.visible(guide) && stage(LibraryStage.import_source) }
        check(ui.main { library.state.entryId == owner && library.state.modelId == "deepseek-flash" && library.state.guide == guide && library.state.city == "北京" })
        pass("B02-supplement-import-options-same-entry-and-typed-guide")
        ui.tap("选择 JSON 文件")
        ui.await("actual system chooser") { !ui.appHasFocus() }
        ui.back()
        ui.await("system cancel back to import") { ui.visible("选择 JSON 文件") && ui.visible(guide) && stage(LibraryStage.import_source) }
        check(workspace.raw.value == originalCore)
        pass("B02-supplement-actual-system-file-cancel-keeps-original")
        ui.tap("继续编辑草稿")
        ui.await("retained sample on editor") { stage(LibraryStage.adjust_details) && ui.visible(firstName) }
        ui.input("45", "预计停留")
        ui.input("编辑保留", "备注")
        shot("A_DRAFT_EDIT", "更换地点")
        val secondName = ImportActions.allEvents(original)[1].getString("title")
        ui.tap(secondName)
        ui.await("next station selected") { !ui.visible("编辑保留") }
        shot("A_DRAFT_EDIT_NEXT", "更换地点")
        ui.tap(firstName)
        ui.await("first station selected again") { ui.visible("编辑保留") }
        val places = JSONArray().put(obj("id" to "visual-ti-1", "name" to "天坛公园",
            "address" to "北京市东城区天坛东路甲1号")).put(obj("id" to "visual-ti-2", "name" to "天坛公园南门",
            "address" to "北京市东城区永定门内大街"))
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            check(chain.request().url.encodedPath == "/v3/assistant/inputtips")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("Visual fixture")
                .body(obj("status" to "1", "tips" to places).toString().toResponseBody("application/json".toMediaType())).build()
        }.build()
        try {
            val shared = app.journalModel
            ui.main {
                library.bind(shared.imports, shared.deepSeek, AmapClient({ "visual-fixture-only" }, http),
                    owner, library.state.sourceRoute)
            }
            ui.tap("更换地点")
            ui.input("天坛公园", "地点关键词")
            ui.tap("查询")
            shot("A_DRAFT_PICK_PLACE", "天坛公园南门")
            ui.tap("返回")
        } finally {
            val shared = app.journalModel
            ui.main { library.bind(shared.imports, shared.deepSeek, shared.amap, owner, library.state.sourceRoute) }
            http.connectionPool.evictAll()
            http.dispatcher.executorService.shutdown()
        }
        ui.await("place cancel returns to same editor") { stage(LibraryStage.adjust_details) && ui.visible(firstName) && ui.visible("更换地点") }
        check(eventById(firstId).getJSONObject("visit").getInt("min") == 45)
        check(eventById(firstId).getString("note") == "编辑保留")
        ui.tap("草稿设置")
        shot("A_DRAFT_OPTIONS", "保存草稿设置")
        ui.tap("Day 4")
        ui.tap("保存草稿设置")
        ui.await("moved original first event still selected and visible") {
            stage(LibraryStage.adjust_details) && ui.visible("编辑保留") && ui.visible("Day 4 · 颐和园")
        }
        val moved = ui.main { requireNotNull(library.draft()) }
        check(objects(moved.getJSONArray("days").getJSONObject(3).getJSONArray("events")).any { it.getString("id") == firstId })
        check(moved.getString("id") == exampleId && workspace.raw.value == originalCore)
        pass("B02-supplement-draft-settings-moves-same-selected-event-with-edits")
        ui.tap("查看草稿")
        ui.await("draft preview") { stage(LibraryStage.adjust) && ui.visible("确认创建") }
        ui.tap("返回")
        ui.await("same event after summary return") { stage(LibraryStage.adjust_details) && ui.visible("编辑保留") }
        ui.tap("返回")
        ui.tap("返回")
        ui.await("back to library settings") { ui.visible("管理行程") }
        ui.tap("管理行程")
        shot("A_TRIP_MANAGE", "管理行程")
        ui.tap("五一北京行程，删除")
        shot("A_TRIP_DELETE", "删除行程？")
        ui.tap("取消")
        check(workspace.raw.value == originalCore)
        ui.tap("杭州两天慢旅行，删除")
        shot("A_TRIP_DELETE_OTHER", "删除行程？")
        ui.tap("删除")
        ui.await("selected Hangzhou only was deleted") {
            workspace.snapshot()?.getJSONArray("trips")?.let(::objects)?.map { it.getString("id") } == listOf("demo-trip-bj-may")
        }
        pass("B02-supplement-delete-cancel-then-confirm-only-selected")
        ui.tap("返回")
        ui.await("settings still has library source") { ui.visible("导入文本或文件") && ui.visible("管理行程") }
        ui.tap("返回")
        ui.await("same library root") { stage(LibraryStage.library) && ui.visible("五一北京行程") }
        pass("B02-supplement-root-back")
        result
    }

    @JvmStatic fun runImportRecovery(instrumentation: Instrumentation): JSONArray = runBlocking {
        val context = instrumentation.targetContext
        check(context.packageName == "me.travel.journal.ui94qa") { "Use the isolated library acceptance package" }
        val app = context.applicationContext as JournalApplication
        val shared = app.journalModel
        val ui = LibraryUi(instrumentation, context.packageName)
        ui.await("workspace ready") { app.startupRecovery.value?.ready == true }
        val workspace = shared.workspace
        val seed = context.assets.open("beijing.json").bufferedReader().use { me.travel.journal.parse(it.readText()) }
        check(shared.actions.replaceWorkspace(seed, saveRestorePoint = false).accepted)
        check(shared.imports.create("杭州周末", "杭州", 2).accepted)
        check(shared.imports.create("西安周末", "西安", 2).accepted)
        check(!shared.imports.create("第四个行程", "上海", 1).accepted)
        check(shared.credentials.clearCredential(Provider.DeepSeek).accepted)
        val before = workspace.raw.value
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as ComponentActivity
        val library = ui.main { ViewModelProvider(activity)[ImportViewModel::class.java] }
        val evidence = File(context.filesDir, "qa-library-import-recovery").apply { mkdirs() }
        val results = JSONArray()
        fun pass(id: String, observed: Any = true) { results.put(obj("id" to id, "passed" to true, "observed" to observed)) }
        suspend fun tap(label: String) { ui.reveal(label); ui.tap(label) }
        suspend fun shot(id: String, label: String) {
            ui.reveal(label)
            ui.await(id) { ui.visible(label) }
            ui.screenshot(File(evidence, "$id.png"))
        }
        val source = "上午在西湖码头游览，停留45分钟。"
        val modelId = "fixture-guide"
        var expectedContext = ""
        val scenario = AtomicReference("success")
        val models = java.util.concurrent.CopyOnWriteArrayList<String>()
        val started = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val encoded = okio.Buffer().also { request.body!!.writeTo(it) }.readUtf8()
            models += org.json.JSONObject(encoded).getString("model")
            check(encoded.contains(source))
            if (scenario.get() == "held") {
                started.countDown()
                release.await(6, java.util.concurrent.TimeUnit.SECONDS)
            }
            val reply = obj("title_suggestion" to "西湖新行程", "events" to JSONArray().put(obj(
                "place_name" to "西湖码头", "source_quote" to source, "day" to 1)))
            val content = if (scenario.get() == "invalid") "无效响应" else reply.toString()
            fun frame(delta: org.json.JSONObject, finish: Any) = "data: " + obj("model" to modelId,
                "choices" to JSONArray().put(obj("index" to 0, "delta" to delta, "finish_reason" to finish))) + "\n\n"
            val body = frame(obj("content" to content), org.json.JSONObject.NULL) + frame(obj(), "stop") + "data: [DONE]\n\n"
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("Controlled reply")
                .body(body.toResponseBody("text/event-stream".toMediaType())).build()
        }.build()
        fun bindFixture() = ui.main {
            library.bind(shared.imports, me.travel.journal.services.DeepSeekClient(shared.credentials, http), shared.amap,
                library.state.entryId, library.state.sourceRoute)
        }
        try {
            tap("行程库")
            shot("01-library-full", "已保存 3 条行程")
            tap("管理行程")
            shot("02-manage-from-full", "西安周末，删除")
            tap("西安周末，删除")
            shot("03-delete-confirm", "删除行程？")
            tap("取消")
            tap("返回")
            shot("04-capacity-still-full", "已保存 3 条行程")
            check(workspace.raw.value == before)
            pass("UI-94-capacity-and-management-cancel", 3)
            tap("导入行程")
            tap("导入示例行程")
            ui.await("old draft ready") { ui.visible("调整草稿") && ui.main { library.state.stage == LibraryStage.adjust && library.draft() != null } }
            val original = ui.main { requireNotNull(library.draft()) }
            val draftId = original.getString("id")
            val first = ImportActions.allEvents(original).first().getString("id")
            val cover = context.assets.open("b02-library/temple-cover.png").use(shared.assets::prepare)
            ui.main {
                library.editDraftOptions("保留的北京草稿", 4, first, 1)
                library.eventNote(first, "原活动备注")
                library.eventStay(first, 45)
                library.adoptDuration(first, true)
                library.moreRest(true)
                library.acceptDraftCover(library.state.entryId, draftId, cover)
            }
            val oldDraft = ui.main { library.state.draftJson }
            val oldDurations = ui.main { library.state.adoptedDurations }
            fun preserved() = ui.main {
                library.state.entryId == expectedContext && library.state.draftJson == oldDraft &&
                    library.state.draftCoverAssetId == cover && library.state.adoptedDurations == oldDurations &&
                    library.state.guide == source && library.state.draftGuide == "" && library.state.moreRest
            } && workspace.raw.value == before
            tap("返回")
            tap("返回")
            tap("设置")
            tap("导入文本或文件")
            ui.await("text import") { ui.hasEditor() && ui.main { library.state.stage == LibraryStage.import_source } }
            expectedContext = ui.main { library.state.entryId }
            ui.input(source)
            tap("导入参数")
            ui.input("杭州", "城市（可选）")
            ui.input("", "DeepSeek 模型 ID")
            tap("完成")
            bindFixture()
            tap("提取行程")
            shot("05-no-model", "选择提取模型")
            check(models.isEmpty() && preserved())
            tap("打开导入参数")
            shot("06-import-options", "DeepSeek 模型 ID")
            ui.input(modelId, "DeepSeek 模型 ID")
            tap("完成")
            ui.await("parameters returned") { ui.visible(source) }
            check(ui.main { library.state.modelId == modelId && library.state.city == "杭州" } && preserved())
            tap("提取行程")
            shot("07-no-key", "缺少 DeepSeek 凭据")
            check(models.isEmpty() && preserved())
            tap("填写 DeepSeek 凭据")
            ui.await("actual credential editor") { ui.visible("保存凭据") }; pass("UI-94-direct-key-editor")
            tap("返回")
            ui.await("credentials returned") { ui.visible(source) && ui.visible("提取行程") }
            check(models.isEmpty() && preserved())
            pass("UI-94-missing-model-and-key-recover-to-same-entry-without-request")
            bindFixture()
            tap("提取行程")
            tap("填写 DeepSeek 凭据")
            ui.input("synthetic-import-only", "API Key")
            tap("保存凭据")
            ui.await("credential saved back to import") { ui.visible(source) && ui.visible("提取行程") }
            check(models.isEmpty() && preserved() && shared.credentials.withCredential(Provider.DeepSeek) { it == "synthetic-import-only" } == true)
            pass("UI-94-saving-key-returns-to-import-without-auto-request")
            bindFixture()
            scenario.set("invalid")
            tap("提取行程")
            shot("09-invalid-keeps-original", "提取结果不是完整行程JSON")
            check(preserved() && ui.main { library.state.replacement == null })
            scenario.set("held")
            tap("提取行程")
            check(started.await(5, java.util.concurrent.TimeUnit.SECONDS))
            tap("停止提取")
            release.countDown()
            ui.await("cancel settles") { http.dispatcher.runningCallsCount() == 0 }
            shot("10-cancel-keeps-original", "提取已取消，原文已保留")
            check(preserved() && ui.main { library.state.replacement == null })
            pass("UI-94-failure-and-cancel-keep-old-content")
            scenario.set("success")
            tap("提取行程")
            shot("11-success-offers-replacement", "确认替换")
            check(preserved() && ui.main { library.state.replacement != null })
            val candidate = ui.main { requireNotNull(library.state.replacement) }
            check(library.flushDraft())
            val instance = ViewModelStore()
            try {
                val restored = ui.main {
                    ImportViewModel(SavedStateHandle(mapOf("libraryEntryId" to expectedContext))).also {
                        instance.put("library", it)
                        it.bind(shared.imports, shared.deepSeek, shared.amap, expectedContext, library.state.sourceRoute)
                    }
                }
                ui.await("original and offered draft restored separately") { ui.main { !restored.state.busy } }
                check(ui.main {
                    restored.state.draftJson == oldDraft && restored.state.draftCoverAssetId == cover &&
                        restored.state.guide == source && restored.state.replacement == candidate && restored.state.moreRest
                })
                pass("UI-94-original-and-offered-candidate-persist-separately")
            } finally { ui.main { instance.clear() } }
            tap("保留旧草稿")
            ui.await("back to exact input") { ui.visible(source) }
            check(preserved() && ui.main { library.state.replacement == null })
            tap("继续编辑草稿")
            tap("查看草稿")
            shot("12-old-cover-and-draft", "保留的北京草稿")
            tap("管理行程")
            ui.await("capacity manager from draft") { ui.visible("西安周末，删除") }
            tap("返回")
            ui.await("same draft after manager") { ui.visible("保留的北京草稿") }
            check(preserved())
            tap("返回")
            tap("返回")
            tap("提取行程")
            ui.await("replacement again") { ui.visible("确认替换") }
            ui.back()
            ui.await("system back returns import") { ui.visible(source) }
            check(preserved())
            tap("提取行程")
            tap("确认替换")
            shot("13-new-editor", "西湖码头")
            check(ui.main {
                library.draft()?.getString("title") == "西湖新行程" && library.draft()?.getString("id") != draftId &&
                    library.state.draftCoverAssetId == null && library.state.adoptedDurations.isEmpty() &&
                    library.state.draftGuide == source && !library.state.moreRest
            } && workspace.raw.value == before && models.toList() == List(5) { modelId })
            pass("UI-94-keep-system-back-and-explicit-replacement", models.size)
            tap("查看草稿")
            shot("14-full-draft", "已保存 3 条行程")
            tap("管理行程")
            tap("西安周末，删除")
            tap("删除")
            ui.await("only selected trip deleted") { workspace.snapshot()!!.getJSONArray("trips").length() == 2 }
            tap("返回")
            shot("15-draft-after-capacity-freed", "西湖新行程")
            ui.await("creation reenabled") { !ui.visible("已保存 3 条行程") }
            check(ui.main { library.state.stage == LibraryStage.adjust && library.state.entryId == expectedContext })
            tap("确认创建")
            ui.await("only explicit adoption uses free slot") {
                val trips = objects(workspace.snapshot()!!.getJSONArray("trips"))
                trips.size == 3 && trips.any { it.getString("title") == "西湖新行程" } && trips.none { it.getString("title") == "西安周末" }
            }
            pass("UI-94-capacity-delete-back-resumes-same-draft-and-adopts")
            pass("UI-94-device-profile", obj("fontScale" to context.resources.configuration.fontScale,
                "densityDpi" to context.resources.displayMetrics.densityDpi))
            results
        } finally {
            release.countDown()
            http.connectionPool.evictAll()
            http.dispatcher.executorService.shutdown()
        }
    }

    private class LibraryUi(private val instrumentation: Instrumentation, private val packageName: String) {
        private val automation = instrumentation.uiAutomation

        init {
            val info = automation.serviceInfo
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            automation.serviceInfo = info
        }

        fun <T> main(read: () -> T): T = AtomicReference<T>().let { result ->
            instrumentation.runOnMainSync { result.set(read()) }
            result.get()
        }

        private fun nodes(): List<AccessibilityNodeInfo> {
            val root = automation.rootInActiveWindow
            val next = if (root?.packageName?.toString() == packageName) root else
                automation.windows.firstNotNullOfOrNull { it.root?.takeIf { node -> node.packageName?.toString() == packageName } }
            val nodes = mutableListOf<AccessibilityNodeInfo>()
            fun visit(node: AccessibilityNodeInfo) {
                if (!node.refresh() || !node.isVisibleToUser) return
                nodes += node
                for (index in 0 until node.childCount) node.getChild(index)?.let(::visit)
            }
            next?.let(::visit)
            return nodes
        }

        private fun name(node: AccessibilityNodeInfo, label: String) =
            node.text?.toString() == label || node.contentDescription?.toString() == label || node.hintText?.toString() == label

        fun visible(label: String) = nodes().any { name(it, label) }
        fun hasEditor() = nodes().any { it.isEditable && it.isEnabled }
        fun appHasFocus() = automation.rootInActiveWindow?.packageName?.toString() == packageName

        suspend fun reveal(label: String) {
            if (visible(label)) return
            for (direction in listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
                for (attempt in 1..8) {
                    if (visible(label)) return
                    if (nodes().filter { it.isScrollable }.none { it.performAction(direction) }) break
                    delay(200)
                }
            }
        }

        suspend fun await(label: String, condition: () -> Boolean) {
            val reached = withTimeoutOrNull(10_000) {
                while (!condition()) delay(40)
                true
            } == true
            check(reached) { "Library UI state not reached: $label. Visible: " +
                nodes().mapNotNull { it.text?.toString() ?: it.contentDescription?.toString() }.joinToString(" | ").take(800) }
        }

        suspend fun tap(label: String) {
            fun match() = nodes().firstNotNullOfOrNull { node ->
                if (!name(node, label)) null else
                    generateSequence(node) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }
            }
            await(label) { match() != null }
            check(requireNotNull(match()).performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Click failed: $label" }
            instrumentation.waitForIdleSync()
        }

        suspend fun input(value: String, label: String? = null) {
            fun field(): AccessibilityNodeInfo? {
                val current = nodes()
                val editors = current.filter { it.isEditable && it.isEnabled }
                if (label == null) return editors.firstOrNull()
                editors.firstOrNull { name(it, label) }?.let { return it }
                val labelBounds = current.filter { name(it, label) }.map { Rect().also(it::getBoundsInScreen) }
                return editors.singleOrNull { editor ->
                    val editorBounds = Rect().also(editor::getBoundsInScreen)
                    labelBounds.any { editorBounds.contains(it) }
                }
            }
            await(label ?: "editable field") { field() != null }
            val field = requireNotNull(field())
            check(field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
            })) { "Native text input failed" }
            instrumentation.waitForIdleSync()
        }

        fun back() { instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK); instrumentation.waitForIdleSync() }

        fun screenshot(file: File) {
            instrumentation.waitForIdleSync()
            val bitmap = requireNotNull(automation.takeScreenshot())
            try { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            finally { bitmap.recycle() }
        }
    }
}
