package cn.satinau.plus17wear.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class UnauthorizedException : IOException("登录已过期，请重新扫码")

class SatinAuApi {
    private val baseUrl = "https://account.satinau.cn"
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .build()

    private val longPollClient = client.newBuilder()
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun baseRequest(url: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("User-Agent", "17PLUS-WearOS/1.0 (Android; Wear OS)")

    suspend fun createQrSession(): QrCreateResponse = withContext(Dispatchers.IO) {
        val req = baseRequest("$baseUrl/api/qr/create")
            .post("{}".toRequestBody(jsonType))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("创建粒子云失败 (${resp.code})")
            json.decodeFromString(body)
        }
    }

    suspend fun pollQrStatus(
        sid: String,
        pollSecret: String,
        lastStatus: String
    ): QrStatusResponse = withContext(Dispatchers.IO) {
        val req = baseRequest("$baseUrl/api/qr/status?sid=$sid&last=$lastStatus")
            .header("X-QR-Secret", pollSecret)
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("轮询异常 (${resp.code})")
            json.decodeFromString(body)
        }
    }

    suspend fun fetchUserInfo(token: String): SatinAuUser = withContext(Dispatchers.IO) {
        val req = baseRequest("$baseUrl/api/sso/userinfo")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw UnauthorizedException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("获取用户信息失败 (${resp.code})")
            json.decodeFromString(body)
        }
    }

    suspend fun fetch17PlusState(
        token: String,
        since: Long = 0L,
        wait: Boolean = false
    ): Plus17State = withContext(Dispatchers.IO) {
        val params = buildList {
            if (since > 0L || wait) add("since=$since")
            if (wait) add("wait=1")
        }
        val suffix = if (params.isNotEmpty()) "?${params.joinToString("&")}" else ""
        val req = baseRequest("$baseUrl/api/17plus/state$suffix")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        val httpClient = if (wait) longPollClient else client
        httpClient.newCall(req).execute().use { resp ->
            if (resp.code == 401) throw UnauthorizedException()
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("拉取名单失败 (${resp.code})")
            json.decodeFromString(body)
        }
    }

    suspend fun patch17PlusState(token: String, patch: Plus17PatchRequest): Plus17PutResponse =
        withContext(Dispatchers.IO) {
            val payload = json.encodeToString(patch)
            val req = baseRequest("$baseUrl/api/17plus/state")
                .header("Authorization", "Bearer $token")
                .patch(payload.toRequestBody(jsonType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw UnauthorizedException()
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IOException("更新名单失败 (${resp.code})")
                json.decodeFromString(body)
            }
        }
}
