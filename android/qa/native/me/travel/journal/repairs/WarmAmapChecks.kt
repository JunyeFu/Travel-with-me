package me.travel.journal.repairs

import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.*
import me.travel.journal.obj
import me.travel.journal.services.*
import me.travel.journal.ui.map.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray

/** Synthetic interceptors never contact AMap. Register run() in the shared native QA runner. */
object WarmAmapChecks {
    @JvmStatic fun run(): JSONArray = runBlocking {
        val results = JSONArray()
        fun check(id: String, passed: Boolean) { results.put(obj("id" to id, "passed" to passed)) }
        hostChecks().forEach { (id, passed) -> check(id, passed) }
        fun client(body: String) = AmapClient({ "synthetic-web-key" }, OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(body.toResponseBody()).build()
        }.build())
        val tips = client("""{"status":"1","tips":[
            {"id":"east","name":"同名店","district":"东区","address":"东路1号","location":"0,0"},
            {"id":"west","name":"同名店","district":"西区","address":[],"location":[]}] }""")
            .suggestPlaces(AmapPlaceInput("同名店", "测试城"))
        val places = (tips as? AmapResult.Ready)?.value.orEmpty()
        check("C02-branches-zero-and-unresolved", places.size == 2 && places[0].coordinate == AmapCoordinate(0.0, 0.0) &&
            places[0].id != places[1].id && places[1].coordinate == null && places[1].address.isEmpty())
        check("C02-unresolved-cannot-bind", places.size == 2 && runCatching { places[1].location() }.isFailure)
        val unresolved = AmapPlace("west", "同名店", "", "西区", "测试城", null)
        val resolved = client("""{"status":"1","pois":[{"id":"west","name":"同名店","address":"西路2号","cityname":"测试城","location":"116.3,39.9"}]}""")
            .resolvePlace(unresolved)
        check("C02-poi-resolve-by-id", (resolved as? AmapResult.Ready)?.value?.let {
            val stored = it.location()
            it.id == "west" && stored.getJSONArray("lnglat").getDouble(0) == 116.3 &&
                stored.getString("source") == "amap-web-service"
        } == true)
        check("C02-poi-id-mismatch", client("""{"status":"1","pois":[{"id":"east","name":"同名店","location":"116,39"}]}""")
            .resolvePlace(unresolved) is AmapResult.Failed)
        val input = AmapRoadInput(AmapCoordinate(116.0, 39.0), AmapCoordinate(116.1, 39.1), "walking")
        val route = """{"paths":[{"duration":"120","distance":"150","steps":[{"polyline":"116,39;116.1,39.1"}]}]}"""
        val road = client("""{"status":"1","route":$route}""").queryRoad(input)
        val estimate = (road as? AmapResult.Ready)?.value?.estimate()
        check("C02-v6-road-facts", estimate?.getInt("seconds") == 120 && estimate.getInt("distance") == 150 &&
            estimate.getJSONArray("paths").getJSONArray(0).getJSONArray(0).getDouble(0) == 116.0 &&
            estimate.getJSONObject("query").getString("mode") == "walking" &&
            estimate.getString("source") == "amap-web-service")
        val samePoint = client("{}").queryRoad(input.copy(to = input.from))
        check("C02-local-zero-geometry-has-no-provider-source", (samePoint as? AmapResult.Ready)?.value?.estimate()?.has("source") == false)
        check("C02-cycling-v4-envelope", client("""{"errcode":0,"data":$route}""").queryRoad(input.copy(mode = "riding")) is AmapResult.Ready)
        check("C02-incomplete-road-rejected", client("""{"status":"1","route":{"paths":[{"duration":"120","distance":"150","steps":[{"polyline":"116,39"}]}]}}""")
            .queryRoad(input) is AmapResult.Failed)
        check("C02-negative-duration-rejected", client("""{"status":"1","route":${route.replace("120", "-1")}}""").queryRoad(input) is AmapResult.Failed)
        check("C02-no-raw-provider-secret", client("""{"status":"0","info":"synthetic-web-key","infocode":"10001"}""")
            .queryRoad(input).let { it is AmapResult.Failed && it.code == "10001" && !it.toString().contains("synthetic-web-key") })
        val trip = obj("locations" to obj("zero" to obj("lnglat" to JSONArray(listOf(0, 0))), "missing" to obj("name" to "未定位")))
        val content = amapMapContent(trip, listOf(obj("id" to "e", "title" to "零坐标", "locationId" to "zero"),
            obj("id" to "m", "locationId" to "missing")), emptyList(), "e")
        check("C02-map-current-locations", content.markers.single().eventId == "e" && content.focus == AmapCoordinate(0.0, 0.0))
        results
    }

    /** Runnable on the JVM with existing cached dependencies; JSON/SDK/device cases remain in run(). */
    private suspend fun hostChecks(): List<Pair<String, Boolean>> = coroutineScope {
        val checks = mutableListOf<Pair<String, Boolean>>()
        fun check(id: String, passed: Boolean) { checks.add(id to passed) }
        val absent = AmapClient({ null })
        val point = AmapCoordinate(0.0, 0.0)
        check("C02-no-key", absent.suggestPlaces(AmapPlaceInput("地点")) == AmapResult.NotConfigured)
        check("C02-empty-input-offline", (absent.suggestPlaces(AmapPlaceInput(" ")) as? AmapResult.Ready)?.value?.isEmpty() == true)
        check("C02-missing-point", absent.queryRoad(AmapRoadInput(null, point, "walking")) is AmapResult.NeedsInput)
        check("C02-transit-city-required", absent.queryRoad(AmapRoadInput(point, point, "transit")) is AmapResult.NeedsInput)
        check("C02-subway-not-bus", absent.queryRoad(AmapRoadInput(point, point, "transit", "010", "010", "subway")) is AmapResult.Unsupported)
        val slot = AmapRequestSlot<String, String>(this)
        val releaseOld = CompletableDeferred<Unit>()
        slot.submit("A") { withContext(NonCancellable) { releaseOld.await() }; AmapResult.Ready("old") }
        yield()
        slot.submit("B") { AmapResult.Ready("current") }
        yield()
        releaseOld.complete(Unit)
        yield()
        check("C02-late-input-rejected", slot.state.value == AmapRequestState("B", AmapResult.Ready("current")))
        val releaseClear = CompletableDeferred<Unit>()
        slot.submit("clear") { withContext(NonCancellable) { releaseClear.await() }; AmapResult.Ready("late") }
        yield(); slot.clear(); releaseClear.complete(Unit); yield()
        check("C02-clear-invalidates", slot.state.value.input == null && slot.state.value.result == AmapResult.Cancelled)
        val releaseRepeat = CompletableDeferred<Unit>()
        slot.submit("A") { withContext(NonCancellable) { releaseRepeat.await() }; AmapResult.Ready("first-A") }
        yield(); slot.submit("B") { AmapResult.Ready("B") }; yield()
        slot.submit("A") { AmapResult.Ready("second-A") }; yield(); releaseRepeat.complete(Unit); yield()
        check("C02-repeat-input-generation", slot.state.value.result == AmapResult.Ready("second-A"))
        slot.cancel()
        check("C02-cancel-clears-ready", slot.state.value.result == AmapResult.Cancelled)
        var key: String? = null
        var initialized = 0
        val session = AmapSdkSession { key }
        val consent = AmapPrivacyConsent(true, true, true)
        check("V03-sdk-unconfigured", session.prepare(consent) { initialized++ } == AmapSdkState.NotConfigured)
        key = "synthetic-sdk-one"
        check("V03-privacy-before-init", session.prepare(consent.copy(agreed = false)) { initialized++ } == AmapSdkState.PrivacyRequired && initialized == 0)
        check("V03-sdk-init-once", session.prepare(consent) { initialized++ } == AmapSdkState.Initialized &&
            session.prepare(consent) { initialized++ } == AmapSdkState.Initialized && initialized == 1)
        key = "synthetic-sdk-two"
        check("V03-key-change-stops-old-map", session.prepare(consent) { initialized++ } == AmapSdkState.RestartRequired && initialized == 1)
        key = "synthetic-sdk-one"
        check("V03-key-change-latched", session.prepare(consent) { initialized++ } == AmapSdkState.RestartRequired)
        val started = CompletableDeferred<Unit>()
        val stopped = CompletableDeferred<Boolean>()
        val releaseCall = CountDownLatch(1)
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            started.complete(Unit)
            releaseCall.await()
            stopped.complete(chain.call().isCanceled() && request.url.host == "restapi.amap.com" && request.url.isHttps &&
                request.url.encodedPath == "/v3/direction/transit/integrated" && request.url.queryParameter("origin") == "0.0,0.0" &&
                request.url.queryParameter("cityd") == "020" && request.url.queryParameter("strategy") == "0")
            throw IOException("synthetic cancellation")
        }.build()
        val network = async { AmapClient({ "synthetic-web-key" }, http).queryRoad(AmapRoadInput(point,
            AmapCoordinate(1.0, 2.0), "transit", "010", "020", strategy = "0")) }
        started.await(); network.cancelAndJoin(); releaseCall.countDown()
        check("C02-http-cancel-and-query", stopped.await())
        http.dispatcher.executorService.shutdown()
        checks
    }

    @JvmStatic fun main(args: Array<String>) = runBlocking {
        val checks = hostChecks()
        checks.forEach { (id, passed) -> println("$id: $passed") }
        check(checks.all { it.second }) { "AMap host check failed" }
        println("${checks.size} host checks passed; native JSON and SDK LIVE checks not executed")
    }
}
