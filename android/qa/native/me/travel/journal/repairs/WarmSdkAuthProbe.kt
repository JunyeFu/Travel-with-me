package me.travel.journal.repairs

import android.content.Context
import com.amap.api.services.core.AMapException
import com.amap.api.services.core.ServiceSettings
import com.amap.api.services.help.Inputtips
import com.amap.api.services.help.InputtipsQuery
import me.travel.journal.data.CredentialStore
import me.travel.journal.data.Provider
import org.json.JSONArray
import org.json.JSONObject

object WarmSdkAuthProbe {
    @JvmStatic fun run(context: Context, reject: Boolean): JSONArray {
        val key = if (reject) "00000000000000000000000000000004"
            else checkNotNull(CredentialStore(context.filesDir).withCredential(Provider.AMapSdk) { it })
        ServiceSettings.updatePrivacyShow(context, true, true)
        ServiceSettings.updatePrivacyAgree(context, true)
        ServiceSettings.getInstance().setApiKey(key)
        val code = try {
            Inputtips(context, InputtipsQuery("天坛", "北京")).requestInputtips()
            AMapException.CODE_AMAP_SUCCESS
        } catch (error: AMapException) { error.errorCode }
        val correctlyClassified = if (reject) code == AMapException.CODE_AMAP_INVALID_USER_KEY
            else code == AMapException.CODE_AMAP_SUCCESS
        return JSONArray().put(JSONObject().put("id", if (reject) "sdk-search-rejected" else "sdk-search-accepted")
            .put("passed", correctlyClassified).put("resultCode", code))
    }
}
