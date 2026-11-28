package me.travel.journal.ui.map

import android.content.Context
import com.amap.api.maps.MapsInitializer
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.ServiceSettings
import com.amap.api.services.help.Inputtips
import com.amap.api.services.help.InputtipsQuery
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

sealed interface AmapSdkAuthorization {
    data class Unavailable(val state: AmapSdkState) : AmapSdkAuthorization
    data class Response(val code: Int) : AmapSdkAuthorization
    data object TimedOut : AmapSdkAuthorization
}

internal fun revokeAmapSdkAuthorization(context: Context) {
    MapsInitializer.updatePrivacyShow(context, true, true)
    MapsInitializer.updatePrivacyAgree(context, false)
    ServiceSettings.updatePrivacyShow(context, true, true)
    ServiceSettings.updatePrivacyAgree(context, false)
}

/** The fixed public query checks the Android platform Key without using GPS, a trip, or the Web Key. */
internal suspend fun verifyAmapSdkKey(context: Context, session: AmapSdkSession, revision: Int,
    privacy: AmapPrivacyConsent): AmapSdkAuthorization = withTimeoutOrNull(15_000) {
    suspendCancellableCoroutine { pending ->
        val state = session.withKey(privacy, revision) { key ->
            try {
                ServiceSettings.updatePrivacyShow(context, privacy.includesAmapPolicy, privacy.shown)
                ServiceSettings.updatePrivacyAgree(context, privacy.agreed)
                ServiceSettings.getInstance().setApiKey(key)
                val request = Inputtips(context, InputtipsQuery("天坛", "北京"))
                request.setInputtipsListener { _, code ->
                    if (pending.isActive) pending.resume(AmapSdkAuthorization.Response(code))
                }
                request.requestInputtipsAsyn()
            } catch (error: AMapException) {
                pending.resume(AmapSdkAuthorization.Response(error.errorCode))
            }
        }
        if (state != AmapSdkState.Initialized) pending.resume(AmapSdkAuthorization.Unavailable(state))
    }
} ?: AmapSdkAuthorization.TimedOut
