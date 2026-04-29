package com.bilal.apiprobe

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bilal.apiprobe.data.ApiRepository
import com.bilal.apiprobe.data.AuthType
import com.bilal.apiprobe.data.BodyType
import com.bilal.apiprobe.data.RequestConfig
import com.bilal.apiprobe.data.ResponsePayload
import com.bilal.apiprobe.data.SmartBodyKind
import kotlinx.coroutines.launch

class MainViewModel : ViewModel() {
    private val repository = ApiRepository()

    var request by mutableStateOf(RequestConfig())
        private set

    var response by mutableStateOf(ResponsePayload())
        private set

    var loading by mutableStateOf(false)
        private set

    var selectedTab by mutableStateOf("smart")
        private set

    val history = mutableStateListOf<RequestConfig>()

    fun updateMethod(value: String) { request = request.copy(method = value) }
    fun updateUrl(value: String) { request = request.copy(url = value) }
    fun updateHeaders(value: String) { request = request.copy(headersText = value) }
    fun updateBody(value: String) { request = request.copy(body = value) }
    fun updateAuthType(value: AuthType) { request = request.copy(authType = value) }
    fun updateAuthValue(value: String) { request = request.copy(authValue = value) }
    fun updateBodyType(value: BodyType) { request = request.copy(bodyType = value) }
    fun updateTimeout(value: String) {
        request = request.copy(timeoutSeconds = value.toIntOrNull()?.coerceIn(1, 120) ?: 25)
    }
    fun updateRepeatCount(value: String) {
        request = request.copy(repeatCount = value.toIntOrNull()?.coerceIn(1, 5000) ?: 500)
    }
    fun updateDelayMs(value: String) {
        request = request.copy(delayMs = value.toIntOrNull()?.coerceIn(0, 60000) ?: 0)
    }
    fun updateTab(value: String) { selectedTab = value }
    fun loadRequest(saved: RequestConfig) { request = saved }

    fun send() {
        loading = true
        response = ResponsePayload(rawText = "Loading…", smartBodyKind = SmartBodyKind.EMPTY)
        viewModelScope.launch {
            response = repository.execute(request)
            loading = false
            pushHistory()
        }
    }

    fun benchmark() {
        loading = true
        selectedTab = "benchmark"
        response = ResponsePayload(rawText = "Benchmark running…", smartBodyKind = SmartBodyKind.TEXT)
        viewModelScope.launch {
            response = repository.benchmark(request)
            loading = false
            pushHistory()
        }
    }

    private fun pushHistory() {
        val key = request.method + request.url
        history.removeAll { it.method + it.url == key }
        history.add(0, request)
        if (history.size > 8) history.removeLast()
    }

    fun buildCurl(): String {
        val headers = mutableListOf<String>()

        request.headersText
            .lineSequence()
            .map { it.trim() }
            .filter { it.contains(":") }
            .forEach { headers.add("-H \"$it\"") }

        when (request.authType) {
            AuthType.BEARER -> {
                if (request.authValue.isNotBlank()) {
                    headers.add("-H \"Authorization: Bearer ${request.authValue.trim()}\"")
                }
            }
            AuthType.BASIC -> {
                if (request.authValue.isNotBlank()) {
                    headers.add("-u \"${request.authValue.trim()}\"")
                }
            }
            AuthType.NONE -> Unit
        }

        val data = if (
            request.method in listOf("POST", "PUT", "PATCH", "DELETE") &&
            request.body.isNotBlank()
        ) {
            " --data ${jsonEscape(request.body)}"
        } else {
            ""
        }

        return "curl -X ${request.method} ${headers.joinToString(" ")}$data \"${request.url}\""
            .replace(Regex("\\s+"), " ")
            .trim()
    }
    fun exportLatencyCsv(): String {
        return response.latencySummary.csvText.ifBlank {
            buildString {
                appendLine("index,latency_ms,status_code,ok,error")
                response.latencySamples.forEach { sample ->
                    val safeError = (sample.error ?: "").replace("\"", "'")
                    appendLine("${sample.index},${sample.latencyMs},${sample.statusCode},${sample.ok},\"$safeError\"")
                }
            }
        }
    }
    private fun jsonEscape(value: String): String {
        return "\"" + value.replace("\"", "\\\"") + "\""
    }
}