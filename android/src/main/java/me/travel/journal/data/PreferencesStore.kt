package me.travel.journal.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.map

private val Context.travelPreferences by preferencesDataStore("display")

enum class CardDensity(val minHeightDp: Int, val paddingDp: Int) {
    compact(64, 8), comfortable(76, 12), roomy(88, 16)
}

data class DisplayPreferences(
    val fontScale: Float = 1f,
    val cardWidthRatio: Float = 1f,
    val cardDensity: CardDensity = CardDensity.compact,
    val horizontalGapDp: Int = 8,
    val verticalGapDp: Int = 8,
) {
    fun valid() = fontScale in listOf(1f, 1.15f, 1.3f) && cardWidthRatio in listOf(.88f, .94f, 1f) &&
        horizontalGapDp in listOf(8, 12, 16) && verticalGapDp in listOf(8, 12, 16)
    val trafficSlotDp get() = 48 + (verticalGapDp - 8) * 2
}

data class ChatBubbleColors(val userBlue: Boolean = false, val assistantGreen: Boolean = false)

enum class AmapSdkConsent { Unanswered, Declined, Granted }

class PreferencesStore internal constructor(private val data: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.travelPreferences)
    private val font = floatPreferencesKey("fontScale")
    private val width = floatPreferencesKey("cardWidthRatio")
    private val density = stringPreferencesKey("cardDensity")
    private val horizontal = intPreferencesKey("horizontalGapDp")
    private val vertical = intPreferencesKey("verticalGapDp")
    private val navigation = stringPreferencesKey("navigationMode")
    private val modelId = stringPreferencesKey("deepSeekModelId")
    // A new disclosure version uses a new key, so earlier acceptance never approves new terms.
    private val sdkPrivacy = stringPreferencesKey("amapSdkPrivacyV1")
    private val appPrivacyVersion = stringPreferencesKey("appPrivacyVersion")
    private val appPrivacyDecision = stringPreferencesKey("appPrivacyDecision")
    private val userBubbleBlue = booleanPreferencesKey("userBubbleBlue")
    private val assistantBubbleGreen = booleanPreferencesKey("assistantBubbleGreen")
    val display = data.data.map { values ->
        DisplayPreferences(values[font] ?: 1f, values[width] ?: 1f,
            values[density]?.let(CardDensity::valueOf) ?: CardDensity.compact,
            values[horizontal] ?: 8, values[vertical] ?: 8)
    }
    val navigationMode = data.data.map { it[navigation] ?: "driving" }
    val deepSeekModelId = data.data.map { it[modelId].orEmpty() }
    val chatBubbleColors = data.data.map { ChatBubbleColors(it[userBubbleBlue] ?: false, it[assistantBubbleGreen] ?: false) }

    val amapSdkConsent = data.data.map { prefs ->
        AmapSdkConsent.entries.firstOrNull { it.name == prefs[sdkPrivacy] } ?: AmapSdkConsent.Unanswered
    }

    suspend fun setAmapSdkConsent(consent: AmapSdkConsent): MutationResult = try {
        data.edit { it[sdkPrivacy] = consent.name }
        MutationResult(MutationStatus.applied)
    } catch (_: IOException) {
        MutationResult(MutationStatus.save_failed, "高德地图授权设置保存失败，请重试")
    }

    val appPrivacyChoice = data.data.map { prefs ->
        val version = prefs[appPrivacyVersion] ?: return@map null
        val choice = AppPrivacyChoice.entries.firstOrNull { it.name == prefs[appPrivacyDecision] } ?: return@map null
        version to choice
    }

    suspend fun setAppPrivacyChoice(version: String, choice: AppPrivacyChoice): MutationResult = try {
        data.edit {
            it[appPrivacyVersion] = version
            it[appPrivacyDecision] = choice.name
        }
        MutationResult(MutationStatus.applied)
    } catch (_: IOException) {
        MutationResult(MutationStatus.save_failed, "应用隐私选择保存失败，请重试")
    }

    /** Each non-null value corresponds to an explicit choice in the current settings draft. */
    suspend fun saveChatBubbleColors(userBlue: Boolean?, assistantGreen: Boolean?): MutationResult {
        if (userBlue == null && assistantGreen == null) return MutationResult(MutationStatus.unchanged)
        return try {
            data.edit { values ->
                userBlue?.let { values[userBubbleBlue] = it }
                assistantGreen?.let { values[assistantBubbleGreen] = it }
            }
            MutationResult(MutationStatus.applied)
        } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "气泡颜色保存失败，所选颜色已保留") }
    }

    suspend fun setDeepSeekModelId(value: String): MutationResult = try {
        data.edit { if (value.isBlank()) it.remove(modelId) else it[modelId] = value.trim() }
        MutationResult(MutationStatus.applied)
    } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "模型ID保存失败，输入已保留") }

    suspend fun applyDisplayPreferences(preferences: DisplayPreferences): MutationResult {
        if (!preferences.valid()) return MutationResult(MutationStatus.invalid_input, "显示选项无效")
        return try {
            data.edit {
                it[font] = preferences.fontScale
                it[width] = preferences.cardWidthRatio
                it[density] = preferences.cardDensity.name
                it[horizontal] = preferences.horizontalGapDp
                it[vertical] = preferences.verticalGapDp
            }
            MutationResult(MutationStatus.applied)
        } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "显示设置保存失败，草稿已保留") }
    }

    suspend fun setNavigationMode(mode: String): MutationResult {
        if (mode !in listOf("walking", "riding", "driving")) return MutationResult(MutationStatus.invalid_input, "出行方式无效")
        return try {
            data.edit { it[navigation] = mode }
            MutationResult(MutationStatus.applied)
        } catch (_: IOException) { MutationResult(MutationStatus.save_failed, "出行方式保存失败") }
    }
}
