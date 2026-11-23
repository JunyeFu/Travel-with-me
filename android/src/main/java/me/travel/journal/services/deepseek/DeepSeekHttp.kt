package me.travel.journal.services.deepseek

import java.io.IOException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.trySendBlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response

/** Shared transport; Call is already authorized by the controlled client boundary. */
internal fun deepSeekEvents(call: Call): Flow<DeepSeekEvent> = callbackFlow {
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!call.isCanceled()) trySend(DeepSeekEvent.Failed(DeepSeekFailure.Network, networkReason(e)))
            close()
        }

        override fun onResponse(call: Call, response: Response) {
            try {
                response.use {
                    if (!it.isSuccessful) {
                        val kind = if (it.code == 401 || it.code == 403) DeepSeekFailure.Authentication else DeepSeekFailure.Provider
                        trySend(DeepSeekEvent.Failed(kind, httpReason(it.code), it.code))
                    } else {
                        val body = it.body ?: throw DeepSeekProtocolException("响应缺少流式消息体")
                        DeepSeekSse.read(body.byteStream()) { event ->
                            if (call.isCanceled() || trySendBlocking(event).isFailure) throw IOException("collection cancelled")
                        }
                    }
                }
            } catch (e: DeepSeekProtocolException) {
                if (!call.isCanceled()) trySendBlocking(DeepSeekEvent.Failed(DeepSeekFailure.Protocol, e.message!!))
            } catch (e: IOException) {
                if (!call.isCanceled()) trySendBlocking(DeepSeekEvent.Failed(DeepSeekFailure.Network, networkReason(e)))
            } finally { close() }
        }
    })
    awaitClose { call.cancel() }
}

private fun networkReason(error: IOException): String = when (error) {
    is java.net.UnknownHostException -> "DeepSeek域名解析失败"
    is java.net.SocketTimeoutException -> "DeepSeek网络请求超时"
    is javax.net.ssl.SSLException -> "DeepSeek安全连接失败"
    else -> "DeepSeek网络连接中断"
}

private fun httpReason(status: Int): String = when (status) {
    401, 403 -> "DeepSeek鉴权失败，请检查服务凭据或权限"
    402 -> "DeepSeek账户余额不足"
    429 -> "DeepSeek请求受限，请稍后手动重试"
    500, 503 -> "DeepSeek服务暂时不可用"
    else -> "DeepSeek请求失败（HTTP $status）"
}
