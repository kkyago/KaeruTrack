package com.kaeru.app.tracking

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cliente direto da API interna do 4tracking.net.
 *
 * Fluxo:
 *  1. GET na página para pegar csrf_token + cookies (só quando não há cache)
 *  2. POST a:"1" -> desafio de proof-of-work
 *  3. resolve o PoW e repete o POST -> recebe t/s criptografados
 *  4. descriptografa t (token) e s (servidor) com AES-GCM
 *  5. POST a:"2" no servidor -> job
 *  6. GET no result_url -> checkpoints
 */
object FourTrackingClient {

    private const val TAG = "4TRACKING"
    private const val BASE = "https://www.4tracking.net"
    private const val API = "$BASE/ajax/api/"
    private const val PAGE = "$BASE/pt/tjax/track?nums=%s"
    private const val AAD = "4tracking-protected-value-v2"

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    private val json = Json { ignoreUnknownKeys = true }

    private val authMutex = Mutex()

    @Volatile
    private var csrf: String? = null

    @Volatile
    private var rtk: String? = null

    private val cookieJar = object : CookieJar {
        private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val list = store.getOrPut(url.host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { cookie ->
                    list.removeAll { it.name == cookie.name }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val list = store[url.host] ?: return emptyList()
            synchronized(list) { return list.toList() }
        }
    }

    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val key: ByteArray by lazy { deriveKey() }

    suspend fun track(code: String): TrackingResponse? = withContext(Dispatchers.IO) {
        try {
            val credentials = authenticate(code) ?: return@withContext null
            val resultUrl = requestJob(code, credentials) ?: return@withContext null
            val checkpoints = pollResult(credentials.server, resultUrl) ?: return@withContext null

            val events = checkpoints.mapNotNull { cp ->
                val obj = cp.jsonObject
                val rawTime = obj["checkpoint_time"]?.jsonPrimitive?.contentOrNull ?: ""
                val (date, time) = splitDateTime(rawTime)
                val status = obj["description"]?.jsonPrimitive?.contentOrNull
                if (status.isNullOrBlank()) {
                    null
                } else {
                    TrackingEvent(
                        date = date,
                        time = time,
                        location = obj["location"]?.jsonPrimitive?.contentOrNull,
                        status = status,
                        subStatus = null
                    )
                }
            }.reversed() // 4tracking devolve do mais antigo para o mais novo

            if (events.isEmpty()) return@withContext null

            TrackingResponse(
                tracking_code = code,
                events = events
            )
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "falha ao rastrear $code: ${e.message}")
            null
        }
    }

    // ------------------------------------------------------------------ auth

    private suspend fun authenticate(code: String): Credentials? = authMutex.withLock {
        try {
            if (csrf.isNullOrBlank()) {
                bootstrap(code)
            }

            var response = postAuth(code, "")
            if (response["msg"]?.jsonPrimitive?.contentOrNull == "Proof of work required!") {
                val challenge = response["pow_ch"]?.jsonPrimitive?.contentOrNull
                    ?: return@withLock null
                val proof = solvePow(challenge)
                response = postAuth(code, proof)
            }

            if (response["result"]?.jsonPrimitive?.contentOrNull != "true") {
                // csrf expirado: refaz o bootstrap uma vez
                bootstrap(code)
                var retry = postAuth(code, "")
                if (retry["msg"]?.jsonPrimitive?.contentOrNull == "Proof of work required!") {
                    val challenge = retry["pow_ch"]?.jsonPrimitive?.contentOrNull
                        ?: return@withLock null
                    retry = postAuth(code, solvePow(challenge))
                }
                response = retry
            }

            val node = response["response"]
                ?.jsonObject
                ?.get(code)
                ?.jsonObject
                ?: return@withLock null

            val t = node["t"]?.jsonPrimitive?.contentOrNull ?: return@withLock null
            val s = node["s"]?.jsonPrimitive?.contentOrNull ?: return@withLock null
            val carrier = node["sc"]
                ?.jsonArray
                ?.firstOrNull()
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()

            Credentials(
                carrier = carrier,
                token = decryptValue(t),
                server = decryptValue(s)
            )
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "falha na autenticação: ${e.message}")
            null
        }
    }

    private fun bootstrap(code: String) {
        val request = Request.Builder()
            .url(PAGE.format(code))
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8")
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("bootstrap HTTP ${response.code}")
            }
            val match = Regex("csrf_token:\"([a-f0-9]{64})\"").find(body)
                ?: throw IllegalStateException("csrf_token não encontrado")
            csrf = match.groupValues[1]
            rtk = cookieJar
                .loadForRequest("$BASE/".toHttpUrl())
                .firstOrNull { it.name == "rtk" }
                ?.value
                ?: ""
        }
    }

    private fun postAuth(code: String, proof: String): kotlinx.serialization.json.JsonObject {
        val data = """{"a":"1","ids":["$code"],"lang":"pt"}"""
        val form = FormBody.Builder()
            .add("data", data)
            .add("csrf_token", csrf.orEmpty())
            .add("pow_proof", proof)
            .add("recaptcha_token", "")
            .add("cu", "0")
            .add("rtk", rtk.orEmpty())
            .build()

        val request = Request.Builder()
            .url(API)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("FT-LANG", "pt")
            .header("Referer", PAGE.format(code))
            .header("Origin", BASE)
            .post(form)
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("auth HTTP ${response.code}")
            }
            val obj = json.parseToJsonElement(body).jsonObject

            obj["token"]?.jsonPrimitive?.contentOrNull?.let { csrf = it }
            obj["rtk"]?.jsonPrimitive?.contentOrNull?.let { rtk = it }

            return obj
        }
    }

    // ------------------------------------------------------------------ job

    private fun requestJob(code: String, credentials: Credentials): String? {
        val ri = Base64.encodeToString(
            "$code::${credentials.carrier}".toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        val data = buildJsonObject {
            put("a", "2")
            put("c", credentials.carrier)
            put("num", code)
            put("t", credentials.token)
            put("s", credentials.server)
            put("ri", ri)
            put("cid", "")
        }.toString()

        val form = FormBody.Builder()
            .add("data", data)
            .add("__tr", "1")
            .build()

        val request = Request.Builder()
            .url("https://${credentials.server}/ajax/api/")
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .header("FT-LANG", "pt")
            .header("Origin", BASE)
            .header("Referer", "$BASE/")
            .post(form)
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("job HTTP ${response.code}")
            }
            val obj = json.parseToJsonElement(body).jsonObject
            return obj["result_url"]?.jsonPrimitive?.contentOrNull
        }
    }

    private suspend fun pollResult(
        server: String,
        resultUrl: String
    ): kotlinx.serialization.json.JsonArray? {
        repeat(15) {
            val request = Request.Builder()
                .url("https://$server$resultUrl")
                .header("User-Agent", USER_AGENT)
                .header("FT-LANG", "pt")
                .header("Referer", "$BASE/")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("result HTTP ${response.code}")
                }
                val obj = json.parseToJsonElement(body).jsonObject
                val checkpoints = obj["response"]
                    ?.jsonObject
                    ?.get("checkpoints")
                    ?.jsonArray
                if (checkpoints != null) {
                    return checkpoints
                }
                val msg = obj["msg"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (msg != "pending" && obj["result"]?.jsonPrimitive?.contentOrNull == "false") {
                    throw IllegalStateException("result: $msg")
                }
            }
            delay(800)
        }
        return null
    }
    // ------------------------------------------------------------------ crypto

    private fun deriveKey(): ByteArray {
        val material =
            "akFLJTQwR3hCJTI0JTIyV3VULjkuWiUyM0p0JTNDdCU3QiUyMUclMjNUMiUyQSUyQUNRJTI5"
        val padded = material + "=".repeat((4 - material.length % 4) % 4)
        val decoded = String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
        val unquoted = URLDecoder.decode(decoded, "UTF-8")
        return MessageDigest.getInstance("SHA-256")
            .digest(unquoted.toByteArray(Charsets.UTF_8))
    }

    private fun decryptValue(token: String): String {
        val parts = token.split(".")
        require(parts.size == 3 && parts[0] == "v2") { "token inválido" }

        val iv = Base64.decode(
            parts[1],
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val ciphertext = Base64.decode(
            parts[2],
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(128, iv)
        )
        cipher.updateAAD(AAD.toByteArray(Charsets.UTF_8))
        val plain = cipher.doFinal(ciphertext)

        return json.parseToJsonElement(String(plain, Charsets.UTF_8))
            .jsonPrimitive
            .content
    }

    private fun solvePow(challenge: String): String {
        val parts = challenge.split(":")
        val nonce = parts[1]
        val zeros = parts[2].toInt()
        val sidsha = parts[4]
        val target = "0".repeat(zeros)

        val digest = MessageDigest.getInstance("SHA-256")
        var counter = 0L
        while (counter < 20_000_000L) {
            val proof = counter.toString(16)
            counter++
            digest.reset()
            val hash = digest.digest("$nonce|$proof|$USER_AGENT|$sidsha".toByteArray(Charsets.UTF_8))
            if (hashToHex(hash).startsWith(target)) {
                return proof
            }
        }
        throw IllegalStateException("PoW não resolvido")
    }

    private fun hashToHex(bytes: ByteArray): String {
        val out = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            out.append("0123456789abcdef"[v ushr 4])
            out.append("0123456789abcdef"[v and 0x0F])
        }
        return out.toString()
    }

    private fun splitDateTime(raw: String): Pair<String?, String?> {
        val pieces = raw.trim().split(" ")
        val datePart = pieces.getOrNull(0).orEmpty()
        val timePart = pieces.getOrNull(1).orEmpty()
        val date = datePart.split("-").let { parts ->
            if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else datePart
        }
        return date.ifBlank { null } to timePart.ifBlank { null }
    }

    private data class Credentials(
        val carrier: String,
        val token: String,
        val server: String
    )
}
