package com.bilal.apiprobe.data

data class HeaderItem(
    val key: String,
    val value: String
)

data class RequestConfig(
    val method: String = "GET",
    val url: String = "https://httpbin.org/get",
    val headersText: String = "Accept: */*",
    val body: String = "",
    val authType: AuthType = AuthType.NONE,
    val authValue: String = "",
    val bodyType: BodyType = BodyType.JSON,
    val timeoutSeconds: Int = 25,
    val repeatCount: Int = 500,
    val delayMs: Int = 0
)

enum class AuthType { NONE, BEARER, BASIC }
enum class BodyType { JSON, FORM, TEXT }
enum class SmartBodyKind { JSON, IMAGE, HTML, TEXT, EMPTY, ERROR }

data class LatencySample(
    val index: Int,
    val latencyMs: Long,
    val statusCode: Int,
    val ok: Boolean,
    val error: String? = null
)

data class LatencySummary(
    val totalRequests: Int = 0,
    val successCount: Int = 0,
    val failureCount: Int = 0,
    val minMs: Long = 0,
    val maxMs: Long = 0,
    val avgMs: Double = 0.0,
    val p50Ms: Long = 0,
    val p95Ms: Long = 0,
    val p99Ms: Long = 0,
    val csvText: String = ""
)

data class ResponsePayload(
    val statusCode: Int = 0,
    val statusText: String = "",
    val contentType: String = "",
    val durationMs: Long = 0,
    val sizeBytes: Long = 0,
    val headers: List<HeaderItem> = emptyList(),
    val rawText: String = "",
    val imageBytes: ByteArray? = null,
    val smartBodyKind: SmartBodyKind = SmartBodyKind.EMPTY,
    val errorMessage: String? = null,
    val latencySamples: List<LatencySample> = emptyList(),
    val latencySummary: LatencySummary = LatencySummary()
)
