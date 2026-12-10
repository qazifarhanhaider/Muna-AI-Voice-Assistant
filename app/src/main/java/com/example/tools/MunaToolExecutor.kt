package com.example.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import com.example.BuildConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val TAG = "MunaToolExecutor"

class MunaToolExecutor(
    context: Context,
    private val isMediaControlAllowed: () -> Boolean,
    private val onToolActivity: (String?) -> Unit
) {
    private val appContext = context.applicationContext

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    val declarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "openWebsite",
            description = "Open a requested public website URL safely in the device browser. Only http or https URLs are permitted.",
            parameters = mapOf(
                "url" to Schema.string("The full HTTPS or HTTP website URL or domain name to open, e.g. https://www.wikipedia.org")
            )
        ),
        FunctionDeclaration(
            name = "getCurrentTime",
            description = "Retrieve the device's current local date, time, day of week, and timezone.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "getDeviceInformation",
            description = "Retrieve permitted basic device and Muna AI application status such as device model, OS version, battery percentage, and network type.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "searchInformation",
            description = "Search the web knowledge base for up-to-date facts, definitions, summaries, or general information.",
            parameters = mapOf(
                "query" to Schema.string("The concise search query to look up")
            )
        ),
        FunctionDeclaration(
            name = "calculate",
            description = "Perform accurate mathematical calculations supporting arithmetic (+, -, *, /, %, ^), parentheses, sqrt, abs, sin, cos, tan, log, ln, pi, and e.",
            parameters = mapOf(
                "expression" to Schema.string("The mathematical expression to evaluate, e.g. '(250 * 1.13) + sqrt(144)'")
            )
        ),
        FunctionDeclaration(
            name = "controlMedia",
            description = "Control media playback or media volume on the Android device when permitted by the user.",
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf(
                        "play",
                        "pause",
                        "toggle",
                        "next",
                        "previous",
                        "stop",
                        "volume_up",
                        "volume_down",
                        "mute"
                    ),
                    description = "The media playback or volume action to perform"
                )
            )
        )
    )

    val tools: List<Tool> = listOf(Tool.functionDeclarations(declarations))

    suspend fun execute(call: FunctionCallPart): FunctionResponsePart {
        Log.d(TAG, "Executing tool '${call.name}' with args=${call.args}")
        val resultJson: JsonObject = try {
            when (call.name) {
                "openWebsite" -> {
                    onToolActivity("Opening website…")
                    executeOpenWebsite(call)
                }
                "getCurrentTime" -> {
                    onToolActivity("Checking local time…")
                    executeGetCurrentTime()
                }
                "getDeviceInformation" -> {
                    onToolActivity("Reading device status…")
                    executeGetDeviceInformation()
                }
                "searchInformation" -> {
                    onToolActivity("Searching knowledge base…")
                    executeSearchInformation(call)
                }
                "calculate" -> {
                    onToolActivity("Calculating…")
                    executeCalculate(call)
                }
                "controlMedia" -> {
                    onToolActivity("Adjusting media…")
                    executeControlMedia(call)
                }
                else -> errorJson("Unsupported tool '${call.name}'.")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            onToolActivity(null)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tool execution error for ${call.name}", e)
            errorJson(e.localizedMessage ?: "Tool execution failed.")
        }

        return FunctionResponsePart(
            name = call.name,
            response = resultJson,
            id = call.id
        )
    }

    private fun executeOpenWebsite(call: FunctionCallPart): JsonObject {
        val rawUrl = call.args["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (rawUrl.isEmpty()) {
            return errorJson("Missing required 'url' argument.")
        }
        if (rawUrl.contains(Regex("\\s"))) {
            return errorJson("URL contains invalid whitespace.")
        }

        val lower = rawUrl.lowercase(Locale.ROOT)
        val forbiddenPrefixes = listOf("javascript:", "file:", "intent:", "content:", "data:", "tel:", "sms:")
        if (forbiddenPrefixes.any { lower.startsWith(it) }) {
            return errorJson("Blocked unsafe URL scheme. Only http and https websites are allowed.")
        }

        val normalized = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            rawUrl
        } else if (rawUrl.contains(".")) {
            "https://$rawUrl"
        } else {
            return errorJson("Invalid website URL '$rawUrl'.")
        }

        val uri = try {
            Uri.parse(normalized)
        } catch (e: Exception) {
            return errorJson("Malformed URL '$rawUrl'.")
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host
        if ((scheme != "https" && scheme != "http") || host.isNullOrBlank() || !host.contains(".")) {
            return errorJson("Invalid or unsupported website host.")
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            appContext.startActivity(intent)
            buildJsonObject {
                put("success", JsonPrimitive(true))
                put("openedUrl", JsonPrimitive(normalized))
                put("message", JsonPrimitive("Opened $host in the browser."))
            }
        } catch (e: ActivityNotFoundException) {
            errorJson("No web browser app is available on this device to open $normalized.")
        } catch (e: Exception) {
            errorJson("Could not open website: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun executeGetCurrentTime(): JsonObject {
        val now = Date()
        val tz = TimeZone.getDefault()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = tz }
        val dateFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).apply { timeZone = tz }
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { timeZone = tz }

        return buildJsonObject {
            put("success", JsonPrimitive(true))
            put("localTime", JsonPrimitive(timeFmt.format(now)))
            put("localDate", JsonPrimitive(dateFmt.format(now)))
            put("timezoneId", JsonPrimitive(tz.id))
            put("timezoneName", JsonPrimitive(tz.displayName))
            put("isoTimestamp", JsonPrimitive(isoFmt.format(now)))
        }
    }

    private fun executeGetDeviceInformation(): JsonObject {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val networkType = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        return buildJsonObject {
            put("success", JsonPrimitive(true))
            put("appName", JsonPrimitive("Muna AI"))
            put("appVersion", JsonPrimitive(BuildConfig.VERSION_NAME))
            put("manufacturer", JsonPrimitive(Build.MANUFACTURER))
            put("model", JsonPrimitive(Build.MODEL))
            put("androidVersion", JsonPrimitive(Build.VERSION.RELEASE))
            put("sdkLevel", JsonPrimitive(Build.VERSION.SDK_INT))
            put("batteryPercent", JsonPrimitive(batteryPct))
            put("isCharging", JsonPrimitive(isCharging))
            put("network", JsonPrimitive(networkType))
        }
    }

    private suspend fun executeSearchInformation(call: FunctionCallPart): JsonObject {
        val query = call.args["query"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (query.isEmpty()) {
            return errorJson("Missing required 'query' argument.")
        }
        if (query.length > 200) {
            return errorJson("Search query exceeds maximum length of 200 characters.")
        }

        return withContext(Dispatchers.IO) {
            val encoded = URLEncoder.encode(query, "UTF-8")

            val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            try {
                val request = Request.Builder()
                    .url(ddgUrl)
                    .header("User-Agent", "MunaAI-Android/1.0")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank()) {
                            val json = JSONObject(body)
                            val abstractText = json.optString("AbstractText").trim()
                            val answerText = json.optString("Answer").trim()
                            val heading = json.optString("Heading").trim()
                            val sourceUrl = json.optString("AbstractURL").trim()

                            val summary = answerText.ifBlank { abstractText }
                            if (summary.isNotBlank()) {
                                return@withContext buildJsonObject {
                                    put("success", JsonPrimitive(true))
                                    put("query", JsonPrimitive(query))
                                    put("title", JsonPrimitive(heading.ifBlank { query }))
                                    put("summary", JsonPrimitive(summary))
                                    if (sourceUrl.isNotBlank()) {
                                        put("sourceUrl", JsonPrimitive(sourceUrl))
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "DuckDuckGo search fallback to Wikipedia", e)
            }

            val wikiUrl =
                "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&utf8=&format=json&srlimit=3"
            try {
                val request = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "MunaAI-Android/1.0")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext errorJson("Search service returned HTTP ${response.code}.")
                    }
                    val body = response.body?.string().orEmpty()
                    val root = JSONObject(body)
                    val searchArr = root.optJSONObject("query")?.optJSONArray("search")
                    if (searchArr != null && searchArr.length() > 0) {
                        val snippets = StringBuilder()
                        var firstTitle = ""
                        for (i in 0 until searchArr.length().coerceAtMost(3)) {
                            val item = searchArr.getJSONObject(i)
                            val title = item.optString("title")
                            if (i == 0) firstTitle = title
                            val snippet = item.optString("snippet")
                                .replace(Regex("<[^>]+>"), "")
                                .trim()
                            if (snippet.isNotBlank()) {
                                if (snippets.isNotEmpty()) snippets.append(" | ")
                                snippets.append("$title: $snippet")
                            }
                        }
                        if (snippets.isNotEmpty()) {
                            return@withContext buildJsonObject {
                                put("success", JsonPrimitive(true))
                                put("query", JsonPrimitive(query))
                                put("title", JsonPrimitive(firstTitle))
                                put("summary", JsonPrimitive(snippets.toString()))
                                put("source", JsonPrimitive("Wikipedia"))
                            }
                        }
                    }
                    return@withContext errorJson("No factual search results were found for '$query'.")
                }
            } catch (e: Exception) {
                return@withContext errorJson(
                    "Search failed due to a network error: ${e.localizedMessage ?: "Offline"}"
                )
            }
        }
    }

    private fun executeCalculate(call: FunctionCallPart): JsonObject {
        val expr = call.args["expression"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (expr.isEmpty()) {
            return errorJson("Missing required 'expression' argument.")
        }

        val evalResult = MathEvaluator.evaluate(expr)
        return evalResult.fold(
            onSuccess = { value ->
                val formatted = if (value % 1.0 == 0.0 && abs(value) < 1e12) {
                    value.toLong().toString()
                } else {
                    String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
                }
                buildJsonObject {
                    put("success", JsonPrimitive(true))
                    put("expression", JsonPrimitive(expr))
                    put("result", JsonPrimitive(formatted))
                }
            },
            onFailure = { err ->
                errorJson(err.message ?: "Invalid mathematical expression.")
            }
        )
    }

    private fun executeControlMedia(call: FunctionCallPart): JsonObject {
        if (!isMediaControlAllowed()) {
            return errorJson("Media control is currently turned off in Muna AI Settings. Ask the user to enable Media Control Permission in Settings.")
        }

        val action = call.args["action"]?.jsonPrimitive?.contentOrNull?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (action.isEmpty()) {
            return errorJson("Missing required 'action' argument.")
        }

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return try {
            when (action) {
                "play" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY)
                "pause" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PAUSE)
                "toggle" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                "next" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_NEXT)
                "previous" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                "stop" -> dispatchMediaKey(audioManager, KeyEvent.KEYCODE_MEDIA_STOP)
                "volume_up" -> audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                "volume_down" -> audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                "mute" -> audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_TOGGLE_MUTE,
                    AudioManager.FLAG_SHOW_UI
                )
                else -> return errorJson("Unsupported media action '$action'.")
            }

            buildJsonObject {
                put("success", JsonPrimitive(true))
                put("action", JsonPrimitive(action))
                put("message", JsonPrimitive("Executed media action: $action."))
            }
        } catch (e: Exception) {
            errorJson("Failed to execute media control '$action': ${e.localizedMessage ?: "Denied"}")
        }
    }

    private fun dispatchMediaKey(audioManager: AudioManager, keyCode: Int) {
        val eventTime = SystemClock.uptimeMillis()
        val down = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0)
        audioManager.dispatchMediaKeyEvent(down)
        audioManager.dispatchMediaKeyEvent(up)
    }

    private fun errorJson(message: String): JsonObject = buildJsonObject {
        put("success", JsonPrimitive(false))
        put("error", JsonPrimitive(message))
    }
}
