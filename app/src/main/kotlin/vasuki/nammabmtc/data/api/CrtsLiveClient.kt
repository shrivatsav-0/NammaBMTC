package vasuki.nammabmtc.data.api

import com.google.gson.JsonParser
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import vasuki.nammabmtc.data.model.CrtsLiveRecord
import vasuki.nammabmtc.data.model.CrtsSocketMessage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Lightweight Engine.IO v3 / Socket.IO polling client for Chalo's CRTS live feed (`crtslb.chalo.com`).
 * Uses per-call sticky cookies (`AWSALB`/`AWSALBCORS`/`io`) and `once` snapshot queries.
 */
object CrtsLiveClient {
    private const val BASE_POLLING_URL = "https://crtslb.chalo.com/products/live/partitions/0/?EIO=3&transport=polling"
    private val SID_REGEX = Regex(""""sid":"([^"]+)"""")
    private val TEXT_PLAIN = "text/plain; charset=UTF-8".toMediaType()

    private class SessionCookieJar : CookieJar {
        private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = store.computeIfAbsent(url.host) { mutableListOf() }
            synchronized(list) {
                for (cookie in cookies) {
                    list.removeAll { it.name == cookie.name && it.path == cookie.path }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val list = store[url.host] ?: return emptyList()
            synchronized(list) {
                return list.toList()
            }
        }
    }

    fun fetchOnce(refs: List<String>): Map<String, Map<String, CrtsLiveRecord>> {
        val cleanRefs = refs.distinct().filter { it.isNotBlank() }
        if (cleanRefs.isEmpty()) return emptyMap()

        val client = OkHttpClient.Builder()
            .cookieJar(SessionCookieJar())
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()

        // 1. Handshake to obtain sid + AWSALB sticky cookie
        val handshakeReq = Request.Builder().url(BASE_POLLING_URL).get().build()
        val sid = client.newCall(handshakeReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw BmtcApiException("Live feed handshake failed (${resp.code})")
            }
            val body = resp.body?.string().orEmpty()
            SID_REGEX.find(body)?.groupValues?.getOrNull(1)
                ?: throw BmtcApiException("Live feed session ID missing")
        }

        // 2. Emit `once` requests for every ref in one length-prefixed Engine.IO batch
        val payloadBuilder = StringBuilder()
        cleanRefs.forEachIndexed { index, ref ->
            val inner = """{"requestId":"r$index","ref":"${escapeJson(ref)}"}"""
            val packet = """42["once","${escapeJson(inner)}"]"""
            payloadBuilder.append(packet.length).append(':').append(packet)
        }

        val sessionUrl = "$BASE_POLLING_URL&sid=$sid"
        val postReq = Request.Builder()
            .url(sessionUrl)
            .post(payloadBuilder.toString().toRequestBody(TEXT_PLAIN))
            .build()
        client.newCall(postReq).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw BmtcApiException("Live feed subscription failed (${resp.code})")
            }
        }

        // 3. Poll until all requested refs are received (up to 3 short polls)
        val results = LinkedHashMap<String, Map<String, CrtsLiveRecord>>()
        val gson = OpenBmtcClient.gson
        for (attempt in 0 until 3) {
            if (results.size >= cleanRefs.size) break
            val pollReq = Request.Builder().url(sessionUrl).get().build()
            val body = client.newCall(pollReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                resp.body?.string().orEmpty()
            }
            if (body.isEmpty()) break

            val packets = parseEngineIoPayload(body)
            var gotNoop = false
            for (packet in packets) {
                if (packet == "6") {
                    gotNoop = true
                    continue
                }
                if (!packet.startsWith("42")) continue
                val jsonArrayStr = packet.removePrefix("42")
                runCatching {
                    val arr = JsonParser.parseString(jsonArrayStr).asJsonArray
                    if (arr.size() >= 2 && arr[0].asString == "message") {
                        val msgJson = if (arr[1].isJsonPrimitive) arr[1].asString else arr[1].toString()
                        val msg = gson.fromJson(msgJson, CrtsSocketMessage::class.java)
                        val ref = msg?.ref ?: return@runCatching
                        val parsedRecords = LinkedHashMap<String, CrtsLiveRecord>()
                        msg.res.orEmpty().forEach { (key, recordJson) ->
                            runCatching {
                                val record = gson.fromJson(recordJson, CrtsLiveRecord::class.java)
                                if (record != null) {
                                    parsedRecords[key] = record
                                }
                            }
                        }
                        results[ref] = parsedRecords
                    }
                }
            }
            if (gotNoop && results.size >= cleanRefs.size) break
        }
        return results
    }

    private fun parseEngineIoPayload(raw: String): List<String> {
        val packets = mutableListOf<String>()
        var idx = 0
        while (idx < raw.length) {
            val colon = raw.indexOf(':', idx)
            if (colon <= idx) {
                packets.add(raw.substring(idx))
                break
            }
            val len = raw.substring(idx, colon).toIntOrNull()
            if (len == null || len < 0) {
                packets.add(raw.substring(idx))
                break
            }
            val start = colon + 1
            val end = (start + len).coerceAtMost(raw.length)
            packets.add(raw.substring(start, end))
            idx = end
        }
        return packets
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
