package me.travel.journal.repairs

import android.content.Context
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import me.travel.journal.*
import me.travel.journal.application.ConversationActions
import me.travel.journal.application.ConversationTargetState
import me.travel.journal.data.*
import me.travel.journal.services.deepseek.DeepSeekToolCall
import org.json.JSONArray
import org.json.JSONObject

/** Uses only private synthetic conversations/workspace, no provider or system effects. */
object WarmConversationChecks {
    @JvmStatic fun run(context: Context): JSONArray {
        val results = pure()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        val dir = File(context.filesDir, "qa-warm-conversations").apply { mkdirs() }
        val a = trip("会话测试行程甲", "北京")
        a.getJSONArray("days").put(day("第二天"))
        val b = trip("会话测试行程乙", "杭州")
        val seed = export(obj("trips" to JSONArray().put(a).put(b), "activeTripId" to a.getString("id")))
        val coreFile = File(dir, "workspace.json")
        writeAtomic(coreFile, seed)
        val workspace = WorkspaceStore(coreFile, File(dir, "restore.json")) { seed }
        writeAtomic(File(dir, "conversations.json"), """{"version":1,"currentId":null,"conversations":[]}""")
        val store = ConversationStore(dir)
        val actions = ConversationActions(store, workspace)
        val targetA = ConversationContext(a.getString("id"), a.getJSONArray("days").getJSONObject(0).getString("id"))
        val targetA2 = targetA.copy(dayId = a.getJSONArray("days").getJSONObject(1).getString("id"))
        val targetB = ConversationContext(b.getString("id"), b.getJSONArray("days").getJSONObject(0).getString("id"))
        fun saved(id: String) = store.state.value!!.conversations.first { it.id == id }
        check("A01-empty-is-real", store.state.value == ConversationArchive())
        val first = actions.create().entityId!!
        check("A01-create-empty-independent-name", saved(first).name == "新会话" && saved(first).messages.isEmpty() && saved(first).target == null)
        val name = "我的 任意文本\n旅行🚆"
        val second = actions.create("另一个会话", targetB).entityId!!
        check("A01-rename-exact-text", actions.rename(first, name).accepted && saved(first).name == name && saved(second).name == "另一个会话" &&
            workspace.snapshot()!!.getJSONArray("trips").getJSONObject(0).getString("title") == "会话测试行程甲")
        actions.pin(first, true); actions.select(first)
        val reopened = ConversationStore(dir).state.value!!
        check("A01-current-pin-rename-reopen", reopened.currentId == first && reopened.conversations.first { it.id == first }.pinned &&
            reopened.conversations.first { it.id == first }.name == name)
        val beforeCancel = store.state.value
        check("A01-cancel-delete-no-mutation", actions.delete(first, false).status == MutationStatus.unchanged && store.state.value == beforeCancel)
        check("A01-explicit-target", actions.selectTarget(first, targetA).accepted && saved(first).target == targetA)
        val run = actions.beginRun(first, "想去故宫看展览", targetA).entityId!!
        val assistant = ConversationMessage("reply", run, ConversationRole.assistant, "请确认原行程日期", targetA, 1,
            reasoningContent = "不可搜索的内部思考词", toolCalls = listOf(DeepSeekToolCall("same-call", "getDayAssessment", "{}")))
        check("A01-save-protocol-message", actions.appendMessage(first, assistant).accepted)
        check("A01-save-card", actions.saveCard(first, ConversationCard("card", run, "assessment", "draft", targetA, "卡片内容关键词", "{\"dayId\":\"${targetA.dayId}\"}")).accepted)
        check("A01-search-actual-content", ConversationActions.search(store.state.value!!.conversations, "故宫").single().id == first &&
            ConversationActions.search(store.state.value!!.conversations, "卡片内容关键词").single().id == first &&
            ConversationActions.search(store.state.value!!.conversations, "内部思考词").isEmpty())
        check("A01-switch-day-preserves-old-context", actions.selectTarget(first, targetA2).accepted && saved(first).messages.all { it.context == targetA } &&
            saved(first).cards.single().context == targetA && saved(first).target == targetA2)
        check("A01-switch-trip-preserves-old-context", actions.selectTarget(first, targetB).accepted && saved(first).messages.all { it.context == targetA })
        val beforeInvalid = store.state.value
        check("A01-cross-trip-day-rejected", !actions.selectTarget(first, targetA.copy(dayId = targetB.dayId)).accepted && store.state.value == beforeInvalid)
        check("A01-old-card-cannot-retarget", !actions.saveCard(first, saved(first).cards.single().copy(context = targetB)).accepted)
        check("A01-key-field-not-a-card", !actions.saveCard(first, ConversationCard("secret-card", run, "text", "draft", targetA,
            "", "{\"api_key\":\"synthetic-secret\"}")).accepted && !store.file.readText().contains("synthetic-secret"))
        val call = DeepSeekToolCall("same-call", "getDayAssessment", "{}")
        check("A01-tool-start-persisted", actions.recordToolStart(first, run, call).status == MutationStatus.applied)
        val uncertain = ConversationStore(dir).state.value!!.conversations.first { it.id == first }
        check("A01-reopen-executing-needs-verification", uncertain.runs.single().state == ConversationRunState.needs_verification &&
            uncertain.tools.single().state == ConversationToolState.needs_verification)
        check("A01-tool-result-persisted", actions.recordToolResult(first, run, call.id, ConversationToolState.completed, "实际合成只读结果").accepted &&
            actions.recordToolStart(first, run, call).status == MutationStatus.unchanged && actions.tool(first, run, call.id)?.result == "实际合成只读结果")
        check("A01-same-call-result-not-overwritten", actions.recordToolResult(first, run, call.id, ConversationToolState.completed, "不应覆盖").status == MutationStatus.unchanged &&
            actions.tool(first, run, call.id)?.result == "实际合成只读结果")
        actions.setRunState(first, run, ConversationRunState.completed)
        val secondRun = actions.beginRun(second, "另一个请求", targetB).entityId!!
        check("A01-call-id-scoped-by-conversation-run", actions.recordToolStart(second, secondRun, call).status == MutationStatus.applied &&
            actions.tool(first, run, call.id)?.state == ConversationToolState.completed && actions.tool(second, secondRun, call.id)?.state == ConversationToolState.started)
        actions.recordToolResult(second, secondRun, call.id, ConversationToolState.waiting_user, "等待用户选图")
        actions.setRunState(second, secondRun, ConversationRunState.waiting_user)
        val third = actions.create("已取消", targetA).entityId!!
        val cancelled = actions.beginRun(third, "取消这个请求", targetA).entityId!!
        actions.setRunState(third, cancelled, ConversationRunState.cancelled)
        check("A01-late-result-after-cancel-rejected", !actions.recordToolStart(third, cancelled, call).accepted &&
            !actions.appendMessage(third, assistant.copy(id = "late", runId = cancelled)).accepted &&
            ConversationStore(dir).state.value!!.conversations.first { it.id == third }.runs.single().state == ConversationRunState.cancelled)
        val unknown = actions.create("取消时工具未确认", targetA).entityId!!
        val unknownRun = actions.beginRun(unknown, "工具结果尚未保存", targetA).entityId!!
        actions.recordToolStart(unknown, unknownRun, call)
        check("A01-started-tool-cannot-mark-completed", !actions.setRunState(unknown, unknownRun, ConversationRunState.completed).accepted)
        actions.setRunState(unknown, unknownRun, ConversationRunState.cancelled)
        val unknownReopened = ConversationStore(dir).state.value!!.conversations.first { it.id == unknown }
        check("A01-cancelled-unconfirmed-tool-needs-verification", unknownReopened.runs.single().state == ConversationRunState.needs_verification &&
            unknownReopened.tools.single().state == ConversationToolState.needs_verification)
        val receiving = actions.create("接收中", targetA).entityId!!
        actions.beginRun(receiving, "尚未完成", targetA)
        check("A01-reopen-receiving-interrupted", ConversationStore(dir).state.value!!.conversations.first { it.id == receiving }.runs.single().state == ConversationRunState.interrupted)
        check("A01-core-not-changed-by-conversation-recovery", workspace.raw.value == seed && coreFile.readText() == seed)
        workspace.mutate { w -> w.getJSONArray("trips").remove(1); MutationStatus.applied }
        check("A01-deleted-target-needs-choice", actions.targetState(saved(first).target) == ConversationTargetState.missing &&
            !actions.beginRun(first, "不能猜另一个行程", targetB).accepted && saved(first).target == targetB)
        val disposable = actions.create("临时删除").entityId!!
        check("A01-delete-selected-only", actions.delete(receiving, true).accepted && saved(first).id == first &&
            store.state.value!!.conversations.none { it.id == receiving } && store.state.value!!.currentId == disposable)
        check("A01-delete-current-clears-selection", actions.delete(disposable, true).accepted && store.state.value!!.currentId == null)
        actions.select(first)

        val blocker = File(dir, "not-directory-${UUID.randomUUID()}").apply { writeText("blocked") }
        val failing = ConversationStore(blocker)
        check("A01-save-failure-no-publication", ConversationActions(failing, workspace).create().status == MutationStatus.save_failed && failing.state.value == ConversationArchive())
        val corrupt = File(dir, "corrupt-${UUID.randomUUID()}").apply { mkdirs() }
        val corruptFile = File(corrupt, "conversations.json").apply { writeText("broken json") }
        val broken = ConversationStore(corrupt)
        check("A01-corrupt-history-preserved", broken.state.value == null && !ConversationActions(broken, workspace).create().accepted && corruptFile.readText() == "broken json")
        val malformed = JSONObject(store.file.readText())
        malformed.getJSONArray("conversations").getJSONObject(0).getJSONArray("messages").getJSONObject(0).getJSONObject("context").put("tripId", "other-owner")
        writeAtomic(corruptFile, malformed.toString())
        check("A01-persisted-message-owner-validated", ConversationStore(corrupt).state.value == null)
        waitingClaims(context, workspace, targetA).let { extra ->
            for (index in 0 until extra.length()) results.put(extra.getJSONObject(index))
        }
        globalContexts(context, store.file.readText()).let { extra ->
            for (index in 0 until extra.length()) results.put(extra.getJSONObject(index))
        }
        return results
    }

    private fun globalContexts(context: Context, legacyData: String): JSONArray {
        val root = File(context.filesDir, "qa-global-context-${UUID.randomUUID()}").apply { mkdirs() }
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to "A01-global-$id", "passed" to passed)) }
        val empty = export(obj("trips" to JSONArray(), "activeTripId" to JSONObject.NULL))
        val workspace = WorkspaceStore(File(root, "workspace.json"), File(root, "restore.json")) { empty }
        val store = ConversationStore(root)
        val actions = ConversationActions(store, workspace)
        val id = actions.create("明确选择全局").entityId!!
        check("not-selected-is-not-global", actions.targetState(null) == ConversationTargetState.not_selected &&
            !actions.beginRun(id, "不能默认全局", ConversationContext.Global).accepted && store.state.value!!.conversations.single().target == null)
        val selected = actions.selectTarget(id, ConversationContext.Global)
        val run = actions.beginRun(id, "空库创建行程任务", ConversationContext.Global).entityId!!
        check("explicit-empty-workspace-run", selected.status == MutationStatus.applied && actions.targetState(ConversationContext.Global) == ConversationTargetState.ready &&
            store.state.value!!.conversations.single().runs.single().context == ConversationContext.Global && workspace.snapshot()!!.getJSONArray("trips").length() == 0)
        actions.appendMessage(id, ConversationMessage("global-reply", run, ConversationRole.assistant, "全局合成回复", ConversationContext.Global, 1))
        actions.saveCard(id, ConversationCard("global-card", run, "settings", "ready", ConversationContext.Global, "全局合成卡片"))
        val call = DeepSeekToolCall("global-call", "getSettings", "{}")
        actions.recordToolStart(id, run, call)
        actions.recordToolResult(id, run, call.id, ConversationToolState.completed, "全局合成结果")
        actions.setRunState(id, run, ConversationRunState.completed)
        val unavailable = WorkspaceStore(File(root, "unavailable-workspace.json"), File(root, "unavailable-restore.json")) { "broken workspace" }
        val blocked = ConversationActions(store, unavailable)
        check("global-does-not-bypass-workspace-recovery", blocked.targetState(ConversationContext.Global) != ConversationTargetState.ready &&
            !blocked.beginRun(id, "不能绕过恢复", ConversationContext.Global).accepted)
        val unselected = actions.create("仍未选择").entityId!!
        val serialized = JSONObject(store.file.readText())
        val decoded = ConversationStore(root).state.value!!
        val global = decoded.conversations.first { it.id == id }
        check("v2-global-all-contexts-roundtrip", serialized.getInt("version") == 2 &&
            serialized.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").has("tripId") &&
            serialized.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").isNull("tripId") &&
            global.target == ConversationContext.Global && global.runs.all { it.context.isGlobal } && global.messages.all { it.context.isGlobal } &&
            global.cards.single().context.isGlobal && global.tools.single().context.isGlobal && decoded.conversations.first { it.id == unselected }.target == null)
        val trip = trip("有归属的行程", "北京")
        val bound = ConversationContext(trip.getString("id"), trip.getJSONArray("days").getJSONObject(0).getString("id"))
        workspace.mutate { core -> core.put("trips", JSONArray().put(trip)).put("activeTripId", bound.tripId); MutationStatus.applied }
        val boundId = actions.create("原绑定目标", bound).entityId!!
        val boundRun = actions.beginRun(boundId, "原目标请求", bound).entityId!!
        actions.selectTarget(boundId, ConversationContext.Global)
        val stillBound = store.state.value!!.conversations.first { it.id == boundId }
        check("select-global-does-not-retarget-old-run", stillBound.target?.isGlobal == true && stillBound.runs.single().context == bound &&
            stillBound.messages.single().context == bound && !actions.appendMessage(boundId,
                ConversationMessage("wrong-global-reply", boundRun, ConversationRole.assistant, "错误归属", ConversationContext.Global, 2)).accepted)
        val deletedTargetId = actions.create("目标被删除", bound).entityId!!
        workspace.mutate { core -> core.put("trips", JSONArray()).put("activeTripId", JSONObject.NULL); MutationStatus.applied }
        check("deleted-target-does-not-become-global", actions.targetState(bound) == ConversationTargetState.missing &&
            !actions.beginRun(deletedTargetId, "不能改全局", ConversationContext.Global).accepted &&
            store.state.value!!.conversations.first { it.id == deletedTargetId }.target == bound)
        val legacy = File(root, "legacy-v1").apply { mkdirs() }
        val oldJson = JSONObject(legacyData).put("version", 1)
        writeAtomic(File(legacy, "conversations.json"), oldJson.toString())
        val oldStore = ConversationStore(legacy)
        val oldArchive = oldStore.state.value!!
        val oldConversation = oldArchive.conversations.first { it.target?.tripId != null }
        check("v1-bound-history-remains-readable", oldArchive.conversations.none { it.target?.isGlobal == true } &&
            oldArchive.conversations.flatMap { it.runs }.all { !it.context.isGlobal } && oldArchive.conversations.flatMap { it.messages }.all { !it.context.isGlobal })
        val upgraded = ConversationActions(oldStore, workspace).rename(oldConversation.id, "旧历史正常改名")
        check("ordinary-write-upgrades-v1-without-retargeting", upgraded.status == MutationStatus.applied && JSONObject(oldStore.file.readText()).getInt("version") == 2 &&
            ConversationStore(legacy).state.value!!.conversations.first { it.id == oldConversation.id }.target == oldConversation.target)
        fun rejected(name: String, json: JSONObject): Boolean {
            val dir = File(root, name).apply { mkdirs() }
            writeAtomic(File(dir, "conversations.json"), json.toString())
            return ConversationStore(dir).state.value == null
        }
        val oldNull = JSONObject(oldJson.toString())
        oldNull.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").put("tripId", JSONObject.NULL)
        val missingField = JSONObject(serialized.toString())
        missingField.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").remove("tripId")
        val globalDay = JSONObject(serialized.toString())
        globalDay.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").put("dayId", "not-global")
        val wrongType = JSONObject(serialized.toString())
        wrongType.getJSONArray("conversations").getJSONObject(0).getJSONObject("target").put("tripId", 42)
        check("malformed-legacy-or-global-never-inferred", rejected("legacy-null", oldNull) && rejected("missing-trip-field", missingField) &&
            rejected("global-with-day", globalDay) && rejected("trip-id-not-string", wrongType))
        return results
    }

    private fun waitingClaims(context: Context, workspace: WorkspaceStore, target: ConversationContext): JSONArray {
        val root = File(context.filesDir, "qa-waiting-claims-${UUID.randomUUID()}").apply { mkdirs() }
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to "A01-claim-$id", "passed" to passed)) }
        val store = ConversationStore(root)
        val actions = ConversationActions(store, workspace)
        val call = DeepSeekToolCall("waiting-call", "adoptGuide", "{}")
        fun waiting(name: String, owner: ConversationActions = actions): Pair<String, String> {
            val conversationId = owner.create(name, target).entityId!!
            val runId = owner.beginRun(conversationId, "用户确认本机操作", target).entityId!!
            kotlin.check(owner.recordToolStart(conversationId, runId, call, "effect-$runId").status == MutationStatus.applied)
            kotlin.check(owner.recordToolResult(conversationId, runId, call.id, ConversationToolState.waiting_user, "等待确认").accepted)
            kotlin.check(owner.setRunState(conversationId, runId, ConversationRunState.waiting_user).accepted)
            return conversationId to runId
        }
        val (id, run) = waiting("首次领取")
        val claimed = actions.claimWaitingTool(id, run, call.id, "effect-$run")
        val saved = JSONObject(store.file.readText()).getJSONArray("conversations").getJSONObject(0)
        val tool = actions.tool(id, run, call.id)!!
        check("persisted-before-permission", claimed.status == MutationStatus.applied &&
            saved.getJSONArray("runs").getJSONObject(0).getString("state") == "executing_tool" &&
            saved.getJSONArray("tools").getJSONObject(0).getString("state") == "started" && tool.result == null &&
            tool.call == call && tool.context == target && tool.effectId == "effect-$run")
        val beforeDuplicate = store.file.readText()
        check("started-not-granted-twice", actions.claimWaitingTool(id, run, call.id, "effect-$run").status != MutationStatus.applied &&
            store.file.readText() == beforeDuplicate)
        val reopened = ConversationStore(root)
        val recovered = reopened.state.value!!.conversations.first { it.id == id }
        check("reopen-unknown-needs-verification-no-reclaim", recovered.runs.single().state == ConversationRunState.needs_verification &&
            recovered.tools.single().state == ConversationToolState.needs_verification &&
            ConversationActions(reopened, workspace).claimWaitingTool(id, run, call.id, "effect-$run").status != MutationStatus.applied)
        val (waitingId, waitingRun) = waiting("错误归属")
        val beforeWrong = store.state.value
        check("wrong-owner-run-call-effect-not-granted", listOf(
            actions.claimWaitingTool("missing", waitingRun, call.id, "effect-$waitingRun"),
            actions.claimWaitingTool(waitingId, run, call.id, "effect-$waitingRun"),
            actions.claimWaitingTool(waitingId, waitingRun, "other-call", "effect-$waitingRun"),
            actions.claimWaitingTool(waitingId, waitingRun, call.id, "other-effect"),
            actions.claimWaitingTool(waitingId, waitingRun, call.id, ""),
        ).none { it.status == MutationStatus.applied } && store.state.value == beforeWrong)
        actions.setRunState(waitingId, waitingRun, ConversationRunState.cancelled)
        val stopped = store.state.value
        check("stopped-run-not-granted", actions.claimWaitingTool(waitingId, waitingRun, call.id, "effect-$waitingRun").status != MutationStatus.applied &&
            store.state.value == stopped)
        val (completedId, completedRun) = waiting("已保存结果")
        actions.recordToolResult(completedId, completedRun, call.id, ConversationToolState.completed, "已经提交的结果")
        val completeBefore = store.state.value
        check("completed-unchanged-is-not-permission", actions.claimWaitingTool(completedId, completedRun, call.id, "effect-$completedRun").status == MutationStatus.unchanged &&
            store.state.value == completeBefore && actions.tool(completedId, completedRun, call.id)!!.result == "已经提交的结果")
        val rejected = listOf(ConversationToolState.failed, ConversationToolState.cancelled).all { state ->
            val (terminalId, terminalRun) = waiting(state.name)
            actions.recordToolResult(terminalId, terminalRun, call.id, state, "已结束")
            actions.claimWaitingTool(terminalId, terminalRun, call.id, "effect-$terminalRun").status != MutationStatus.applied
        }
        check("failed-and-cancelled-tools-not-granted", rejected)
        val (raceId, raceRun) = waiting("并发回调")
        val pool = Executors.newFixedThreadPool(2)
        try {
            val gate = CountDownLatch(1)
            val attempts = List(2) { pool.submit(Callable {
                gate.await()
                actions.claimWaitingTool(raceId, raceRun, call.id, "effect-$raceRun").status
            }) }
            gate.countDown()
            check("concurrent-callbacks-exactly-one-permission", attempts.map { it.get(5, TimeUnit.SECONDS) }.count { it == MutationStatus.applied } == 1)
        } finally { pool.shutdown() }
        val blocked = File(root, "blocked").apply { mkdirs() }
        val blockedStore = ConversationStore(blocked)
        val blockedActions = ConversationActions(blockedStore, workspace)
        val (blockedId, blockedRun) = waiting("保存失败", blockedActions)
        val beforeFailure = blockedStore.state.value
        val held = File(root, "preserved-before-failure")
        kotlin.check(blocked.renameTo(held))
        blocked.writeText("not a directory")
        val failed = blockedActions.claimWaitingTool(blockedId, blockedRun, call.id, "effect-$blockedRun")
        check("save-failure-no-permission-or-publication", failed.status == MutationStatus.save_failed && blockedStore.state.value == beforeFailure &&
            ConversationStore(held).state.value!!.conversations.single().tools.single().state == ConversationToolState.waiting_user)
        return results
    }

    @JvmStatic fun reopen(context: Context): JSONArray {
        val dir = File(context.filesDir, "qa-warm-conversations")
        val saved = ConversationStore(dir).state.value
        val runs = saved?.conversations?.flatMap { it.runs }.orEmpty()
        return JSONArray().put(obj("id" to "A01-process-reopen-terminal-and-waiting", "passed" to
            (saved?.currentId != null && runs.any { it.state == ConversationRunState.completed } && runs.any { it.state == ConversationRunState.waiting_user } &&
                runs.any { it.state == ConversationRunState.cancelled } && runs.any { it.state == ConversationRunState.needs_verification })))
            .put(obj("id" to "A01-process-reopen-completed-tool-kept", "passed" to
                (saved?.conversations?.flatMap { it.tools }?.any { it.state == ConversationToolState.completed && it.result == "实际合成只读结果" } == true)))
    }

    @JvmStatic fun pure(): JSONArray {
        val zone = ZoneId.of("Asia/Shanghai")
        val today = LocalDate.of(2026, 11, 17)
        fun c(id: String, ago: Long, pinned: Boolean = false) = Conversation(id, "会话$id", 0,
            today.minusDays(ago).atStartOfDay(zone).toInstant().toEpochMilli(), pinned)
        val values = listOf(c("a", 0), c("b", 1), c("c", 3), c("d", 10), c("p", 2, true))
        val groups = ConversationActions.groups(values, today, zone)
        val message = ConversationMessage("m", "r", ConversationRole.assistant, "可见正文", ConversationContext("t", "d"), 1,
            "仅协议思考", listOf(DeepSeekToolCall("call", "read", "{}")))
        val conversation = values[0].copy(messages = listOf(message))
        return JSONArray().put(obj("id" to "A01-pure-date-groups-pin-once", "passed" to (groups.map { it.label } == listOf("置顶", "今天", "昨天", "过去7天", "更早") &&
            groups.flatMap { it.conversations }.map { it.id }.distinct().size == values.size)))
            .put(obj("id" to "A01-pure-blank-search-clear", "passed" to ConversationActions.search(values, "").isEmpty()))
            .put(obj("id" to "A01-pure-reasoning-hidden", "passed" to (conversation.preview == "可见正文" && ConversationActions.search(listOf(conversation), "仅协议思考").isEmpty() &&
                message.toProtocolMessage().getString("reasoning_content") == "仅协议思考")))
            .put(obj("id" to "A01-pure-explicit-global-valid-without-trip", "passed" to (ConversationContext.Global.isGlobal &&
                !ConversationActions.validTarget(null, ConversationContext.Global) && ConversationActions.validTarget(obj("trips" to JSONArray()), ConversationContext.Global))))
            .put(obj("id" to "A01-pure-global-cannot-contain-day-event", "passed" to (listOf(
                { ConversationContext(null, "day") }, { ConversationContext(null, eventId = "event") }
            ).all { make -> try { make(); false } catch (_: IllegalArgumentException) { true } })))
            .put(obj("id" to "A01-pure-missing-bound-target-not-global", "passed" to !ConversationActions.validTarget(obj("trips" to JSONArray()), ConversationContext("deleted-trip"))))
    }

    @JvmStatic fun main(args: Array<String>) {
        val checks = pure()
        println(checks)
        kotlin.check((0 until checks.length()).all { checks.getJSONObject(it).getBoolean("passed") })
    }
}
