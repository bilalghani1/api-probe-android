package com.bilal.apiprobe

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bilal.apiprobe.data.AuthType
import com.bilal.apiprobe.data.BodyType
import com.bilal.apiprobe.data.RequestConfig
import com.bilal.apiprobe.data.SmartBodyKind
import com.bilal.apiprobe.ui.theme.ApiProbeTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApiProbeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ApiProbeApp()
                }
            }
        }
    }
}

@Composable
fun ApiProbeApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(vm.exportLatencyCsv().toByteArray())
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (vm.history.isNotEmpty()) {
                HistoryBar(vm.history, onLoad = vm::loadRequest)
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { HeaderCard() }
            item { RequestEditor(vm) }
            item { ResponseSummary(vm) }
            item {
                ResponseViewer(
                    vm = vm,
                    onSaveCsv = {
                        csvLauncher.launch("latency_results.csv")
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeaderCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "API Probe",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Run one request or benchmark 500+ requests and keep every latency sample.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Latency samples", "p50/p95/p99", "CSV export", "Image preview").forEach {
                    AssistChip(onClick = {}, label = { Text(it) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestEditor(vm: MainViewModel) {
    val req = vm.request

    Card {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Request",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )

            val methods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                methods.forEachIndexed { index, method ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index, methods.size),
                        onClick = { vm.updateMethod(method) },
                        selected = req.method == method,
                        label = { Text(method) }
                    )
                }
            }

            OutlinedTextField(
                value = req.url,
                onValueChange = vm::updateUrl,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("URL") },
                singleLine = true
            )

            OutlinedTextField(
                value = req.headersText,
                onValueChange = vm::updateHeaders,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Headers") },
                minLines = 3
            )

            OutlinedTextField(
                value = req.body,
                onValueChange = vm::updateBody,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Body") },
                minLines = 4
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = req.authType == AuthType.NONE,
                    onClick = { vm.updateAuthType(AuthType.NONE) },
                    label = { Text("No auth") }
                )
                FilterChip(
                    selected = req.authType == AuthType.BEARER,
                    onClick = { vm.updateAuthType(AuthType.BEARER) },
                    label = { Text("Bearer") }
                )
                FilterChip(
                    selected = req.authType == AuthType.BASIC,
                    onClick = { vm.updateAuthType(AuthType.BASIC) },
                    label = { Text("Basic") }
                )
            }

            OutlinedTextField(
                value = req.authValue,
                onValueChange = vm::updateAuthValue,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Token or user:pass") },
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = req.bodyType == BodyType.JSON,
                    onClick = { vm.updateBodyType(BodyType.JSON) },
                    label = { Text("JSON") }
                )
                FilterChip(
                    selected = req.bodyType == BodyType.FORM,
                    onClick = { vm.updateBodyType(BodyType.FORM) },
                    label = { Text("Form") }
                )
                FilterChip(
                    selected = req.bodyType == BodyType.TEXT,
                    onClick = { vm.updateBodyType(BodyType.TEXT) },
                    label = { Text("Text") }
                )
            }

            OutlinedTextField(
                value = req.timeoutSeconds.toString(),
                onValueChange = vm::updateTimeout,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Timeout seconds") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            OutlinedTextField(
                value = req.repeatCount.toString(),
                onValueChange = vm::updateRepeatCount,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Benchmark request count") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            OutlinedTextField(
                value = req.delayMs.toString(),
                onValueChange = vm::updateDelayMs,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Delay between requests (ms)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = vm::send, enabled = !vm.loading) {
                    Text(if (vm.loading) "Running…" else "Send once")
                }
                Button(onClick = vm::benchmark, enabled = !vm.loading) {
                    Text(if (vm.loading) "Running…" else "Run benchmark")
                }
                Button(onClick = { vm.updateTab("curl") }) {
                    Text("cURL")
                }
            }
        }
    }
}

@Composable
fun ResponseSummary(vm: MainViewModel) {
    val res = vm.response
    val sum = res.latencySummary

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        StatCard(
            "Status",
            if (res.statusCode == 0) "—" else res.statusCode.toString(),
            Modifier.weight(1f)
        )
        StatCard(
            "Time",
            if (res.durationMs == 0L) "—" else "${res.durationMs} ms",
            Modifier.weight(1f)
        )
        StatCard(
            "Samples",
            if (sum.totalRequests == 0) "—" else sum.totalRequests.toString(),
            Modifier.weight(1f)
        )
    }

    if (sum.totalRequests > 0) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        ) {
            StatCard("p50", "${sum.p50Ms} ms", Modifier.weight(1f))
            StatCard("p95", "${sum.p95Ms} ms", Modifier.weight(1f))
            StatCard("p99", "${sum.p99Ms} ms", Modifier.weight(1f))
        }
    }
}

@Composable
fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ResponseViewer(
    vm: MainViewModel,
    onSaveCsv: () -> Unit
) {
    val tabs = listOf(
        "smart" to "Smart",
        "raw" to "Raw",
        "headers" to "Headers",
        "curl" to "cURL",
        "benchmark" to "Benchmark"
    )
    val currentIndex = tabs.indexOfFirst { it.first == vm.selectedTab }.coerceAtLeast(0)

    Card {
        Column(Modifier.fillMaxWidth()) {
            TabRow(selectedTabIndex = currentIndex) {
                tabs.forEach { (id, label) ->
                    Tab(
                        selected = vm.selectedTab == id,
                        onClick = { vm.updateTab(id) },
                        text = { Text(label) }
                    )
                }
            }

            Box(
                Modifier
                    .padding(16.dp)
                    .fillMaxWidth()
            ) {
                when (vm.selectedTab) {
                    "smart" -> SmartTab(vm)
                    "raw" -> RawTab(vm)
                    "headers" -> HeadersTab(vm)
                    "benchmark" -> BenchmarkTab(vm, onSaveCsv)
                    else -> CurlTab(vm)
                }
            }
        }
    }
}

@Composable
fun SmartTab(vm: MainViewModel) {
    val res = vm.response

    when (res.smartBodyKind) {
        SmartBodyKind.IMAGE -> {
            val bitmap = remember(res.imageBytes) {
                res.imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            }
            if (bitmap != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        res.contentType.ifBlank { "image/*" },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Response image",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text("Image bytes received, but decoding failed.")
            }
        }

        SmartBodyKind.JSON,
        SmartBodyKind.TEXT,
        SmartBodyKind.HTML -> {
            Text(
                res.rawText.ifBlank { "No body." },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SmartBodyKind.ERROR -> {
            Text(
                res.errorMessage ?: "Request failed.",
                color = MaterialTheme.colorScheme.error
            )
        }

        else -> {
            Text("Send a request to inspect the response.")
        }
    }
}

@Composable
fun RawTab(vm: MainViewModel) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
    ) {
        Text(
            vm.response.rawText.ifBlank { "No raw response yet." },
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun HeadersTab(vm: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vm.response.headers.isEmpty()) {
            Text("No headers yet.")
        } else {
            vm.response.headers.forEach { item ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        item.key,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(item.value, style = MaterialTheme.typography.bodyMedium)
                    Divider()
                }
            }
        }
    }
}

@Composable
fun CurlTab(vm: MainViewModel) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerLowest,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
    ) {
        Text(vm.buildCurl(), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun BenchmarkTab(
    vm: MainViewModel,
    onSaveCsv: () -> Unit
) {
    val sum = vm.response.latencySummary
    val samples = vm.response.latencySamples

    if (samples.isEmpty()) {
        Text("Run a benchmark to collect latency samples.")
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "${sum.totalRequests} requests · ${sum.successCount} success · ${sum.failureCount} failure",
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "min ${sum.minMs} ms · avg ${String.format(Locale.US, "%.2f", sum.avgMs)} ms · max ${sum.maxMs} ms"
        )
        Text("p50 ${sum.p50Ms} ms · p95 ${sum.p95Ms} ms · p99 ${sum.p99Ms} ms")

        Button(onClick = onSaveCsv) {
            Text("Save CSV")
        }

        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest,
                    RoundedCornerShape(16.dp)
                )
                .padding(14.dp)
        ) {
            Text(sum.csvText.take(6000), style = MaterialTheme.typography.bodySmall)
        }

        Text("First 30 samples", style = MaterialTheme.typography.titleMedium)

        samples.take(30).forEach { sample ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("#${sample.index}")
                Text("${sample.latencyMs} ms")
                Text(if (sample.ok) sample.statusCode.toString() else "ERR")
            }
            Divider()
        }
    }
}

@Composable
fun HistoryBar(history: List<RequestConfig>, onLoad: (RequestConfig) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Recent requests",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            LazyColumn(
                modifier = Modifier.height(132.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(history) { item ->
                    Card(
                        onClick = { onLoad(item) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.method, fontWeight = FontWeight.Bold)
                                Text(
                                    item.url,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "Load",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}