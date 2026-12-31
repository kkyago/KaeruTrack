package com.kaeru.app.tracking

import android.content.Context
import android.util.Log
import com.kaeru.app.R
import com.kaeru.app.tracking.utils.TrackingCarrier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jsoup.Jsoup
import okhttp3.CookieJar
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import java.io.IOException

class TrackingRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .cookieJar(object : CookieJar {
            private val cookieStore = mutableMapOf<String, List<Cookie>>()
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                cookieStore[url.host] = cookies
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host] ?: listOf()
            }
        })
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val jsonParser = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    fun isCarrierSupported(code: String): Boolean {
        return TrackingCarrier.fromCode(code) != TrackingCarrier.UNKNOWN
    }

    suspend fun trackPackage(
        code: String,
        forceRefresh: Boolean = false,
        carrier: String = "Auto",
        cpf: String? = null
    ): TrackingResponse? {
        val cleanCode = code.trim().uppercase()

        if (!forceRefresh) {
            val cached = TrackingCache.get(cleanCode)
            if (cached != null) {
                return cached
            }
        }

        val result = when (carrier) {
            context.getString(R.string.carrier_correios) -> trackViaFourTracking(cleanCode)
            context.getString(R.string.carrier_loggi) -> trackViaFourTracking(cleanCode)
            context.getString(R.string.carrier_shopee_xpress) -> trackViaSpx(cleanCode)
            context.getString(R.string.carrier_cainiao) -> trackCainiaoFree(cleanCode)
            context.getString(R.string.carrier_anjun) -> trackViaAnjun(cleanCode)
            context.getString(R.string.carrier_melhor_envio) -> trackMelhorRastreioFree(cleanCode)
            context.getString(R.string.carrier_total_express) -> trackViaTotalExpress(cleanCode)
            context.getString(R.string.carrier_jt) -> trackViaJTExpress(cleanCode, cpf)
            context.getString(R.string.carrier_magalog) -> trackViaMagalog(cleanCode, cpf)
            else -> {
                val carrier = TrackingCarrier.fromCode(cleanCode)
                return when (carrier) {
                    TrackingCarrier.LOGGI -> trackViaFourTracking(cleanCode)
                    TrackingCarrier.CAINIAO -> trackCainiaoFree(cleanCode)
                    TrackingCarrier.MELHOR_ENVIO -> trackMelhorRastreioFree(cleanCode)
                    TrackingCarrier.ANJUN -> trackViaAnjun(cleanCode)
                    TrackingCarrier.SHOPEE -> trackViaSpx(cleanCode)
                    TrackingCarrier.TOTAL_EXPRESS -> trackViaTotalExpress(cleanCode)
                    TrackingCarrier.CORREIOS -> trackViaFourTracking(cleanCode)
                    TrackingCarrier.JT_EXPRESS -> trackViaJTExpress(cleanCode, cpf)
                    TrackingCarrier.MAGALOG -> trackViaMagalog(cleanCode, cpf)
                    TrackingCarrier.UNKNOWN -> null
                }
            }
        }

        if (result != null && !result.events.isNullOrEmpty()) {
            TrackingCache.save(cleanCode, result)
        }

        return result
    }

    private suspend fun trackViaSpx(code: String): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val url =
                    "https://spx.com.br/shipment/order/open/order/get_order_info?spx_tn=$code&language_code=pt"
                val request = Request.Builder()
                    .url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                    )
                    .build()
                val response = client.newCall(request).execute()
                val bodyString = response.body?.string() ?: return@withContext null
                val rawData = jsonParser.decodeFromString<SpxResponse>(bodyString)

                val records = rawData.data?.slsTrackingInfo?.records ?: return@withContext null
                val uiEvents = records.map { record ->
                    val dateObj = java.util.Date(record.actualTime * 1000L)
                    val sdfDate =
                        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                    val sdfTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                    val d = sdfDate.format(dateObj)
                    val t = sdfTime.format(dateObj)
                    val stat = record.buyerDescription.ifBlank { record.description }.trim()
                    val loc = record.currentLocation.ifBlank { "Em Trânsito" } ?: "Em Trânsito"

                    TrackingEvent(
                        status = loc,
                        date = d,
                        time = t,
                        location = stat,
                        subStatus = null
                    )
                }
                return@withContext TrackingResponse(tracking_code = code, events = uiEvents)
            } catch (e: Exception) {
                e.printStackTrace()
                throw e
            }
        }
    }

    suspend fun trackViaJTExpress(code: String, cpf: String?): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                if (cpf.isNullOrBlank()) {
                    return@withContext null
                }
                val url =
                    "https://official.jtjms-br.com/official/logisticsTracking/v2/getDetailByWaybillNo"
                val appId = "3B29A9C5728BF3E1DB0C4D66B79748B7"
                val key = "94bbcac67ab47c736d530efe3e1dc358"
                val time = System.currentTimeMillis().toString()
                val nonce = Math.random().toString()
                val jsonPayload = """{"cpf":"$cpf","langType":"PT","waybillNo":"$code"}"""
                val rawString = appId + time + nonce + jsonPayload + key
                val sign = rawString.md5().uppercase()
                val body = jsonPayload.toRequestBody("application/json".toMediaType())
                val request = okhttp3.Request.Builder()
                    .url(url)
                    .post(body)
                    .addHeader("appId", appId)
                    .addHeader("key", key)
                    .addHeader("timestamp", time)
                    .addHeader("nonce", nonce)
                    .addHeader("sign", sign)
                    .addHeader("langType", "PT")
                    .addHeader("clientSource", "web")
                    .addHeader("timezone", "GMT-0300")
                    .addHeader("Origin", "https://www.jtexpress.com.br")
                    .addHeader(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
                    )
                    .build()
                val response = client.newCall(request).execute()
                val bodyString = response.body?.string() ?: return@withContext null
                val rawData = jsonParser.decodeFromString<JTExpressResponse>(bodyString)

                if (rawData.success != true || rawData.data?.details == null) {
                    return@withContext null
                }
                val uiEvents = rawData.data.details.map { detail ->
                    val parts = (detail.dateString ?: "").split(" ")
                    val d = try {
                        val s = parts.getOrElse(0) { "" }.split("-")
                        "${s[2]}/${s[1]}/${s[0]}"
                    } catch (e: Exception) {
                        parts.getOrElse(0) { "" }
                    }
                    var loc = "Nacional"
                    var stat = detail.statusTitle ?: "Status atualizado"
                    var desc = detail.description ?: ""
                    val m = Regex("^\\[(.*?)\\](.*)").find(stat)
                    if (m != null) {
                        loc = m.groupValues[1].trim()
                        stat = m.groupValues[2].trim().removePrefix("-").trim()
                    }

                    TrackingEvent(
                        status = stat,
                        date = d,
                        time = parts.getOrElse(1) { "" },
                        location = desc,
                        subStatus = null
                    )
                }

                return@withContext TrackingResponse(tracking_code = code, events = uiEvents)

            } catch (e: Exception) {
                throw e
            }
        }
    }

    private suspend fun trackViaTotalExpress(code: String): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val url =
                    "https://totalconecta.totalexpress.com.br/mfe-rastreio/api/order-data?awb=$code&language=pt"
                val request = Request.Builder()
                    .url(url)
                    .addHeader(
                        "User-Agent",
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
                    )
                    .addHeader("Accept", "application/json, text/plain, */*")
                    .addHeader("Accept-Language", "pt-BR,pt;q=0.9,en-US;q=0.8,en;q=0.7")
                    .addHeader(
                        "Sec-Ch-Ua",
                        "\"Chromium\";v=\"122\", \"Not(A:Brand\";v=\"24\", \"Google Chrome\";v=\"122\""
                    )
                    .addHeader("Sec-Ch-Ua-Mobile", "?0")
                    .addHeader("Sec-Ch-Ua-Platform", "\"Windows\"")
                    .addHeader("Sec-Fetch-Dest", "empty")
                    .addHeader("Sec-Fetch-Mode", "cors")
                    .addHeader("Sec-Fetch-Site", "same-site")
                    .addHeader("Referer", "https://totalconecta.totalexpress.com.br/mfe-rastreio/")
                    .build()
                val response = client.newCall(request).execute()
                val body = response.body?.string()
                if (!response.isSuccessful) {
                    return@withContext null
                }
                if (body.isNullOrBlank()) {
                    return@withContext null
                }
                val rawData = jsonParser.decodeFromString<TotalExpressResponse>(body)

                val layouts = rawData.data?.layouts
                if (layouts.isNullOrEmpty()) {
                    return@withContext null
                }
                val events = mutableListOf<Pair<LocalDateTime, TrackingEvent>>()

                layouts.forEach { layout ->
                    layout.etapas?.forEach { etapa ->
                        etapa.listaStatus?.forEach { status ->
                            val dateParts = status.data?.split("-")
                            val formattedDate = if (dateParts != null && dateParts.size == 3) {
                                "${dateParts[2]}/${dateParts[1]}/${dateParts[0]}"
                            } else {
                                status.data ?: ""
                            }

                            val timestamp = runCatching {
                                val timeParts = status.hora.orEmpty().trim().split(":")
                                if (dateParts == null || dateParts.size != 3 || timeParts.size < 2) {
                                    null
                                } else {
                                    LocalDateTime.of(
                                        dateParts[0].toInt(),
                                        dateParts[1].toInt(),
                                        dateParts[2].toInt(),
                                        timeParts[0].toInt(),
                                        timeParts[1].toInt(),
                                        timeParts.getOrNull(2)?.toInt() ?: 0
                                    )
                                }
                            }.getOrNull() ?: LocalDateTime.MIN
                            events.add(
                                timestamp to TrackingEvent(
                                    status = status.statusDescricao ?: "Atualização",
                                    date = formattedDate,
                                    time = status.hora ?: "",
                                    location = status.mensagemEvaTraducao?.mensagemEva
                                        ?: "Total Express",
                                    subStatus = null
                                )
                            )
                        }
                    }
                }

                if (events.isEmpty()) {
                    return@withContext null
                }
                return@withContext TrackingResponse(
                    tracking_code = code,
                    events = events.sortedWith(compareByDescending { it.first }).map { it.second }
                )

            } catch (e: Exception) {
                e.printStackTrace()
                throw e
            }
        }
    }

    private suspend fun trackViaFourTracking(code: String): TrackingResponse? {
        val cleanCode = code.substringBefore("|").trim()
        return FourTrackingClient.track(cleanCode)
    }

    private suspend fun trackViaAnjun(code: String): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val url = "https://anjunexpress.com/trackPackage?tracking=$code"
                val doc = Jsoup.connect(url).userAgent("Mozilla/5.0").timeout(30000).get()
                val items = doc.select(".progress-item")
                if (items.isEmpty()) return@withContext null
                val events = items.map { item ->
                    val parts = item.select(".progress-time").text().trim().split(" ")
                    TrackingEvent(
                        status = item.select(".progress-title").text().trim().ifBlank { "Status" },
                        date = parts.getOrNull(0) ?: "",
                        time = parts.getOrNull(1) ?: "",
                        location = item.select(".progress-desc").text().trim()
                            .ifBlank { "Em trânsito" },
                        subStatus = null
                    )
                }.toMutableList()
                return@withContext TrackingResponse(tracking_code = code, events = events)
            } catch (e: Exception) {
                throw e
            }
        }
    }

    private suspend fun trackCainiaoFree(code: String): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://global.cainiao.com/global/detail.json?mailNos=$code&lang=pt-BR")
                    .build()
                val response = client.newCall(request).execute()
                val bodyString = response.body?.string() ?: return@withContext null
                val rawData = jsonParser.decodeFromString<CainiaoResponse>(bodyString)

                val packageData = rawData.modules?.firstOrNull() ?: return@withContext null
                val uiEvents = packageData.details?.map { detail ->
                    val parts = (detail.dateString ?: "").split(" ")
                    val d = try {
                        val s = parts.getOrElse(0) { "" }.split("-"); "${s[2]}/${s[1]}/${s[0]}"
                    } catch (e: Exception) {
                        parts.getOrElse(0) { "" }
                    }
                    var loc = "Internacional";
                    var stat = detail.statusDescription ?: detail.altDescription ?: "Status"
                    val m = Regex("^\\[(.*?)\\](.*)").find(stat)
                    if (m != null) {
                        loc = m.groupValues[1].trim(); stat =
                            m.groupValues[2].trim().removePrefix("-").trim()
                    }
                    TrackingEvent(
                        status = stat,
                        date = d,
                        time = parts.getOrElse(1) { "" },
                        location = loc,
                        subStatus = null
                    )
                }
                return@withContext TrackingResponse(tracking_code = code, events = uiEvents)
            } catch (e: Exception) {
                throw e
            }
        }
    }

    private suspend fun trackMelhorRastreioFree(code: String): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                val body =
                    """{"operationName":"searchParcel","variables":{"tracker":{"trackingCode":"$code","type":"melhorenvio"}},"query":"mutation searchParcel(${"$"}tracker:TrackerSearchInput!){result:searchParcel(tracker:${"$"}tracker){trackingEvents{title createdAt from description}}}"}""".toRequestBody(
                        "application/json".toMediaType()
                    )
                val req = Request.Builder()
                    .url("https://melhor-rastreio-api.melhorrastreio.com.br/graphql").post(body)
                    .header("User-Agent", "Mozilla/5.0").build()
                val bodyString = client.newCall(req).execute().use { it.body?.string() }
                    ?: return@withContext null
                val data = jsonParser.decodeFromString<MelhorEnvioResponse>(bodyString)

                val zone = java.time.ZoneId.systemDefault()
                val dateFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
                val timeFormatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

                // createdAt vem em UTC. Sem converter, um evento das 22:07 em Brasília
                // aparece como 01:07 do dia seguinte.
                val evs = data.data?.result?.events
                    ?.mapNotNull { event ->
                        val instant = parseIsoInstant(event.createdAt) ?: return@mapNotNull null
                        val local = instant.atZone(zone)

                        instant.toEpochMilli() to TrackingEvent(
                            status = event.title?.trim().orEmpty(),
                            date = local.format(dateFormatter),
                            time = local.format(timeFormatter),
                            location = event.fromLocation?.trim().orEmpty(),
                            subStatus = null
                        )
                    }
                    ?.sortedByDescending { it.first }
                    ?.map { it.second }
                    ?: return@withContext null
                return@withContext TrackingResponse(tracking_code = code, events = evs)
            } catch (e: Exception) {
                throw e
            }
        }
    }

    private suspend fun trackViaMagalog(code: String, cpf: String?): TrackingResponse? {
        return withContext(Dispatchers.IO) {
            try {
                var targetCode = code

                if (!code.startsWith("MLG")) {
                    if (cpf.isNullOrBlank()) {
                        return@withContext null
                    }
                    val documentDigits = cpf.takeLast(4)

                    val summaryBase = "https://tracking-bff.mglu.io/v1/shippings/summary"
                    var summaries = fetchMagalogSummary(
                        "$summaryBase?grouper_code=$code&document_digits=$documentDigits"
                    )
                    if (summaries.isEmpty()) {
                        summaries = fetchMagalogSummary(
                            "$summaryBase?invoice_number=$code&document_digits=$documentDigits"
                        )
                    }

                    targetCode = summaries.firstOrNull()?.externalCode ?: return@withContext null
                }

                val queryParam = if (targetCode.startsWith("MLG")) "code_id" else "external_code"
                val url = "https://tracking-bff.mglu.io/v1/shippings?$queryParam=$targetCode"

                val request = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .addHeader("Accept", "application/json, text/plain, */*")
                    .addHeader("Referer", "https://rastreio.magalog.com.br/")
                    .addHeader("Origin", "https://rastreio.magalog.com.br")
                    .build()

                val bodyString = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    response.body?.string()
                } ?: return@withContext null

                val rawData = jsonParser.decodeFromString<MagalogResponse>(bodyString)
                val steps = rawData.tracking?.steps ?: return@withContext null
                if (steps.isEmpty()) return@withContext null

                val zone = java.time.ZoneId.systemDefault()
                val dateFormatter = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
                val timeFormatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

                // occurred_at vem em UTC (ex.: 2026-09-15T19:35:22Z). Sem converter, um
                // evento das 22:07 em Brasília aparece como 01:07 do dia seguinte.
                val uiEvents = steps.mapNotNull { step ->
                    val instant = parseIsoInstant(step.occurredAt) ?: return@mapNotNull null
                    val local = instant.atZone(zone)

                    val title = step.title?.trim().takeUnless { it.isNullOrBlank() } ?: "Atualização"
                    val desc = step.details?.trim().takeUnless { it.isNullOrBlank() } ?: "Magalog"

                    instant.toEpochMilli() to TrackingEvent(
                        status = title,
                        date = local.format(dateFormatter),
                        time = local.format(timeFormatter),
                        location = desc,
                        subStatus = null
                    )
                }
                    .sortedByDescending { it.first }
                    .map { it.second }

                if (uiEvents.isEmpty()) return@withContext null

                return@withContext TrackingResponse(tracking_code = code, events = uiEvents)

            } catch (e: Exception) {
                throw e
            }
        }
    }

    private fun fetchMagalogSummary(url: String): List<MagalogSummaryResponse> {
        val response = try {
            client.newCall(
                Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "Mozilla/5.0")
                    .addHeader("Referer", "https://rastreio.magalog.com.br/")
                    .build()
            ).execute()
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Magalog summary request failed", e)
        }

        return response.use {
            if (!it.isSuccessful) {
                if (it.code == 429 || it.code >= 500) {
                    throw IOException("Magalog summary HTTP ${it.code}")
                }
                return emptyList()
            }
            val body = it.body?.string() ?: return emptyList()
            if (body.isBlank()) return emptyList()
            try {
                jsonParser.decodeFromString<List<MagalogSummaryResponse>>(body)
            } catch (e: Exception) {
                throw IOException("Magalog summary parse failed", e)
            }
        }
    }

    /**
     * Datas das APIs (Magalog, Melhor Envio) vêm em ISO-8601 com offset, normalmente
     * "Z" (UTC). Aceita também datas sem fuso, tratadas como hora local.
     */
    private fun parseIsoInstant(raw: String?): java.time.Instant? {
        if (raw.isNullOrBlank()) return null
        val zone = java.time.ZoneId.systemDefault()
        return try {
            java.time.OffsetDateTime.parse(raw).toInstant()
        } catch (e: Exception) {
            try {
                java.time.LocalDateTime.parse(raw).atZone(zone).toInstant()
            } catch (e2: Exception) {
                try {
                    java.time.LocalDate.parse(raw).atStartOfDay(zone).toInstant()
                } catch (e3: Exception) {
                    null
                }
            }
        }
    }
}

fun String.md5(): String {
    val bytes = MessageDigest.getInstance("MD5").digest(this.toByteArray())
    return bytes.joinToString("") { "%02X".format(it) }
}
