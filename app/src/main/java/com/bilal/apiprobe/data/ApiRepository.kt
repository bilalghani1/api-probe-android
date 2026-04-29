package com.bilal.apiprobe.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

class ApiRepository {

    suspend fun execute(config: RequestConfig): ResponsePayload = withContext(Dispatchers.IO) {
        val client = buildClient(config)
        val request = buildRequest(config)

        val started = System.nanoTime()

        try {
            client.newCall(request).execute().use { response ->
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val durationMs = (System.nanoTime() - started) / 1_000_000
                val contentType = response.header("Content-Type").orEmpty()

                val headers = response.headers.names()
                    .sorted()
                    .map { name -> HeaderItem(name, response.header(name).orEmpty()) }

                val kind = when {
                    contentType.contains("json", ignoreCase = true) -> SmartBodyKind.JSON
                    contentType.startsWith("image/", ignoreCase = true) -> SmartBodyKind.IMAGE
                    contentType.contains("html", ignoreCase = true) -> SmartBodyKind.HTML
                    bytes.isEmpty() -> SmartBodyKind.EMPTY
                    else -> SmartBodyKind.TEXT
                }

                val rawText = if (kind == SmartBodyKind.IMAGE) {
                    "[binary image ${bytes.size} bytes]"
                } else {
                    bytes.toString(Charsets.UTF_8)
                }

                ResponsePayload(
                    statusCode = response.code,
                    statusText = response.message,
                    contentType = contentType,
                    durationMs = durationMs,
                    sizeBytes = bytes.size.toLong(),
                    headers = headers,
                    rawText = rawText,
                    imageBytes = if (kind == SmartBodyKind.IMAGE) bytes else null,
                    smartBodyKind = kind
                )
            }
        } catch (e: Exception) {
            ResponsePayload(
                smartBodyKind = SmartBodyKind.ERROR,
                errorMessage = e.message ?: "Unknown request error",
                rawText = e.stackTraceToString()
            )
        }
    }

    suspend fun benchmark(config: RequestConfig): ResponsePayload = withContext(Dispatchers.IO) {
        val client = buildClient(config)
        val samples = mutableListOf<LatencySample>()

        val total = config.repeatCount.coerceIn(1, 5000)

        repeat(total) { idx ->
            val request = buildRequest(config)
            val started = System.nanoTime()

            try {
                client.newCall(request).execute().use { response ->
                    response.body?.close()
                    val durationMs = (System.nanoTime() - started) / 1_000_000

                    samples += LatencySample(
                        index = idx + 1,
                        latencyMs = durationMs,
                        statusCode = response.code,
                        ok = response.isSuccessful
                    )
                }
            } catch (e: Exception) {
                val durationMs = (System.nanoTime() - started) / 1_000_000

                samples += LatencySample(
                    index = idx + 1,
                    latencyMs = durationMs,
                    statusCode = 0,
                    ok = false,
                    error = e.message
                )
            }

            if (config.delayMs > 0 && idx != total - 1) {
                delay(config.delayMs.toLong())
            }
        }

        val summary = summarize(samples)

        ResponsePayload(
            rawText = summary.csvText,
            smartBodyKind = SmartBodyKind.TEXT,
            latencySamples = samples,
            latencySummary = summary,
            statusText = "Benchmark complete",
            statusCode = 200,
            durationMs = samples.sumOf { it.latencyMs }
        )
    }

    private fun buildClient(config: RequestConfig): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(config.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .readTimeout(config.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .writeTimeout(config.timeoutSeconds.toLong(), TimeUnit.SECONDS)
            .addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
            .build()
    }

    private fun buildRequest(config: RequestConfig): Request {
        val headerMap = parseHeaders(config.headersText).toMutableMap()

        when (config.authType) {
            AuthType.BEARER -> {
                if (config.authValue.isNotBlank()) {
                    headerMap["Authorization"] = "Bearer ${config.authValue.trim()}"
                }
            }
            AuthType.BASIC -> {
                if (config.authValue.isNotBlank()) {
                    val username = config.authValue.substringBefore(":", "")
                    val password = config.authValue.substringAfter(":", "")
                    headerMap["Authorization"] = Credentials.basic(username, password)
                }
            }
            AuthType.NONE -> Unit
        }

        val bodyMediaType = when (config.bodyType) {
            BodyType.JSON -> "application/json; charset=utf-8"
            BodyType.FORM -> "application/x-www-form-urlencoded; charset=utf-8"
            BodyType.TEXT -> "text/plain; charset=utf-8"
        }.toMediaTypeOrNull()

        val requestBuilder = Request.Builder()
            .url(config.url.trim())

        headerMap.forEach { (key, value) ->
            requestBuilder.addHeader(key, value)
        }

        if (config.method in listOf("POST", "PUT", "PATCH", "DELETE")) {
            requestBuilder.method(
                config.method,
                config.body.toRequestBody(bodyMediaType)
            )
        } else {
            requestBuilder.method(config.method, null)
        }

        return requestBuilder.build()
    }

    private fun summarize(samples: List<LatencySample>): LatencySummary {
        if (samples.isEmpty()) return LatencySummary()

        val sorted = samples.map { it.latencyMs }.sorted()
        val success = samples.count { it.ok }
        val failure = samples.size - success

        fun percentile(p: Double): Long {
            val index = ceil((p / 100.0) * sorted.size).toInt().coerceIn(1, sorted.size) - 1
            return sorted[index]
        }

        val csv = buildString {
            appendLine("index,latency_ms,status_code,ok,error")
            samples.forEach { sample ->
                val safeError = (sample.error ?: "").replace("\"", "'")
                appendLine(
                    "${sample.index},${sample.latencyMs},${sample.statusCode},${sample.ok},\"$safeError\""
                )
            }
        }

        return LatencySummary(
            totalRequests = samples.size,
            successCount = success,
            failureCount = failure,
            minMs = sorted.first(),
            maxMs = sorted.last(),
            avgMs = sorted.average(),
            p50Ms = percentile(50.0),
            p95Ms = percentile(95.0),
            p99Ms = percentile(99.0),
            csvText = csv
        )
    }

    private fun parseHeaders(text: String): Map<String, String> {
        return text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() && it.contains(":") }
            .associate { line ->
                val index = line.indexOf(':')
                line.substring(0, index).trim() to line.substring(index + 1).trim()
            }
    }
}