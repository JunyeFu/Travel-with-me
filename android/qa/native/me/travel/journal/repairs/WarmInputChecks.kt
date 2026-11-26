package me.travel.journal.repairs

import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.travel.journal.MainActivity
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.DisplayPreferences
import me.travel.journal.data.Provider
import me.travel.journal.obj
import me.travel.journal.ui.components.WarmFormPage
import me.travel.journal.ui.components.WarmInput
import me.travel.journal.ui.settings.ServiceSettings
import me.travel.journal.ui.theme.WarmTheme
import org.json.JSONArray

/** The production field and secure form are exercised with a private synthetic fixture. */
object WarmInputChecks {
    @JvmStatic fun run(instrumentation: Instrumentation): JSONArray = runBlocking {
        val app = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as ComponentActivity
        val automation = instrumentation.uiAutomation
        val results = JSONArray()
        val directory = File(app.filesDir, "qa-ui63").apply { mkdirs() }
        fun <T> main(action: () -> T): T = AtomicReference<T>().also { result ->
            instrumentation.runOnMainSync { result.set(action()) }
        }.get()
        fun secure() = main { activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0 }
        fun nodes(): List<AccessibilityNodeInfo> = buildList {
            fun addTree(node: AccessibilityNodeInfo) {
                if (node.isVisibleToUser) add(node)
                for (index in 0 until node.childCount) node.getChild(index)?.let(::addTree)
            }
            automation.rootInActiveWindow?.let(::addTree)
        }
        fun label(node: AccessibilityNodeInfo, value: String) =
            node.text?.toString() == value || node.contentDescription?.toString() == value || node.hintText?.toString() == value
        suspend fun <T : Any> await(find: () -> T?): T = withTimeout(5000) {
            var result = find()
            while (result == null) { delay(60); result = find() }
            result
        }
        suspend fun tap(value: String) {
            val target = await {
                nodes().firstOrNull { label(it, value) }?.let { start ->
                    generateSequence(start) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }
                }
            }
            check(target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { value }
        }
        fun checkResult(id: String, passed: Boolean) { results.put(obj("id" to "UI63-$id", "passed" to passed)) }
        val wasSecure = secure()
        try {
            main {
                activity.setContent {
                    WarmTheme(DisplayPreferences()) {
                        var value by remember { mutableStateOf("") }
                        WarmFormPage("输入状态样例") {
                            WarmInput(value, { value = it }, "空白输入")
                            WarmInput("可读的既有内容", {}, "已填输入")
                            WarmInput("保留的内容", {}, "禁用输入", enabled = false)
                            WarmInput("待修正的值", {}, "错误输入", isError = true, supportingText = "请修正示例内容")
                        }
                    }
                }
            }
            await { nodes().firstOrNull { label(it, "请修正示例内容") } }
            val screenshot = requireNotNull(automation.takeScreenshot())
            try {
                File(directory, "field-states.png").outputStream().use { output ->
                    check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
                }
            } finally { screenshot.recycle() }
            val preview = nodes()
            checkResult("field-states-visible", preview.any { label(it, "空白输入") } &&
                preview.any { label(it, "可读的既有内容") } && preview.any { !it.isEnabled && it.text?.contains("保留的内容") == true })

            val store = CredentialStore(File(directory, "secure-" + System.nanoTime()).apply { mkdirs() })
            var closed = false
            main {
                activity.setContent {
                    WarmTheme(DisplayPreferences()) {
                        var showing by remember { mutableStateOf(true) }
                        if (showing) ServiceSettings(activity, store, { showing = false; closed = true }, Provider.DeepSeek)
                    }
                }
            }
            await { nodes().firstOrNull { it.isEditable && it.isPassword } }
            checkResult("credential-protected-on-entry", secure())
            tap("保存凭据")
            await { nodes().firstOrNull { label(it, "请填写凭据") } }
            checkResult("credential-empty-shows-field-error", nodes().any { it.isEditable && it.isPassword } && secure())
            val editor = await { nodes().firstOrNull { it.isEditable && it.isPassword } }
            val sample = "ui63-synthetic"
            check(editor.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, sample)
            }))
            await { nodes().firstOrNull { it.isPassword && !it.text.isNullOrEmpty() && sample !in it.text.toString() } }
            checkResult("synthetic-value-masked-and-error-cleared",
                nodes().none { label(it, "请填写凭据") } && nodes().none { it.text?.toString()?.contains(sample) == true })
            tap("显示")
            await { nodes().firstOrNull { it.isEditable && !it.isPassword && label(it, sample) } }
            checkResult("explicit-reveal-keeps-secure-window", secure())
            tap("隐藏")
            await { nodes().firstOrNull { it.isEditable && it.isPassword } }
            tap("取消输入")
            await { true.takeIf { main { closed } && secure() == wasSecure } }
            checkResult("credential-cancel-restores-window", secure() == wasSecure)
            results
        } finally { main { activity.finish() } }
    }
}
