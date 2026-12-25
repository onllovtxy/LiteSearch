package com.litesearch.app.mcp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.coroutineContext

class McpException(
    message: String,
    val httpStatus: Int? = null,
    val isAuthError: Boolean = false
) : Exception(message)

data class McpToolCallResult(
    val text: String,
    val isError: Boolean
)

data class McpHealthResult(
    val latencyMs: Long,
    val toolNames: List<String>
)

/**
 * Lightweight MCP Streamable HTTP (2025-03-26) client using Android's built-in HttpURLConnection.
 * Supports both application/json and text/event-stream (SSE) responses, plus mcp-session-id handshakes.
 */
object McpHttpClient {

    private const val PROTOCOL_VERSION = "2025-03-26"
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 25_000

    suspend fun testConnection(
        endpointUrl: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): McpHealthResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val sessionId = initializeSession(endpointUrl, extraHeaders)
        sendInitializedNotification(endpointUrl, extraHeaders, sessionId)

        val listBody = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 2)
            put("method", "tools/list")
            put("params", JSONObject())
        }
        val response = postJsonRpc(endpointUrl, listBody, extraHeaders, sessionId)
        val resultObj = extractJsonRpcResult(response, expectedId = 2)
        val toolsArr = resultObj.optJSONArray("tools") ?: JSONArray()
        val names = buildList {
            for (i in 0 until toolsArr.length()) {
                val name = toolsArr.optJSONObject(i)?.optString("name").orEmpty()
                if (name.isNotEmpty()) add(name)
            }
        }
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        McpHealthResult(latencyMs = elapsedMs, toolNames = names)
    }

    suspend fun callTool(
        endpointUrl: String,
        toolName: String,
        arguments: JSONObject,
        extraHeaders: Map<String, String> = emptyMap()
    ): McpToolCallResult = withContext(Dispatchers.IO) {
        coroutineContext.ensureActive()
        val sessionId = initializeSession(endpointUrl, extraHeaders)
        coroutineContext.ensureActive()
        sendInitializedNotification(endpointUrl, extraHeaders, sessionId)
        coroutineContext.ensureActive()

        val callBody = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 2)
            put("method", "tools/call")
            put("params", JSONObject().apply {
                put("name", toolName)
                put("arguments", arguments)
            })
        }
        val response = postJsonRpc(endpointUrl, callBody, extraHeaders, sessionId)
        val resultObj = extractJsonRpcResult(response, expectedId = 2)
        val isError = resultObj.optBoolean("isError", false)
        val contentArr = resultObj.optJSONArray("content")
        val combinedText = buildString {
            if (contentArr != null) {
                for (i in 0 until contentArr.length()) {
                    val item = contentArr.optJSONObject(i) ?: continue
                    val text = item.optString("text", "")
                    if (text.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(text)
                    }
                }
            }
        }
        McpToolCallResult(text = combinedText, isError = isError)
    }

    private fun initializeSession(
        endpointUrl: String,
        extraHeaders: Map<String, String>
    ): String? {
        val initBody = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", "initialize")
            put("params", JSONObject().apply {
                put("protocolVersion", PROTOCOL_VERSION)
                put("capabilities", JSONObject())
                put("clientInfo", JSONObject().apply {
                    put("name", "litesearch-android")
                    put("version", "1.0.0")
                })
            })
        }
        val response = postJsonRpc(endpointUrl, initBody, extraHeaders, sessionId = null)
        // Verify initialize didn't return a JSON-RPC error
        extractJsonRpcResult(response, expectedId = 1)
        return response.sessionId
    }

    private fun sendInitializedNotification(
        endpointUrl: String,
        extraHeaders: Map<String, String>,
        sessionId: String?
    ) {
        val notifBody = JSONObject().apply {
            put("jsonrpc", "2.0")
            put("method", "notifications/initialized")
        }
        runCatching {
            postJsonRpc(endpointUrl, notifBody, extraHeaders, sessionId, expectPayload = false)
        }
    }

    private data class RawHttpResponse(
        val statusCode: Int,
        val contentType: String,
        val sessionId: String?,
        val body: String
    )

    private fun postJsonRpc(
        endpointUrl: String,
        payload: JSONObject,
        extraHeaders: Map<String, String>,
        sessionId: String?,
        expectPayload: Boolean = true
    ): RawHttpResponse {
        val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json, text/event-stream")
            setRequestProperty("User-Agent", "LiteSearchAndroid/1.0")
            if (!sessionId.isNullOrBlank()) {
                setRequestProperty("mcp-session-id", sessionId)
            }
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
        }

        try {
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val contentType = conn.contentType.orEmpty()
            val returnedSessionId = findHeaderIgnoreCase(conn, "mcp-session-id")
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }

            if (code !in 200..299) {
                val isAuth = code == 401 || code == 403
                val detail = extractErrorSnippet(bodyText)
                val msg = when {
                    code == 401 || code == 403 -> "认证失败 ($code)${if (detail.isNotEmpty()) ": $detail" else ""}"
                    code == 429 -> "请求过于频繁 (429)，可配置 API Key 提高限额"
                    else -> "HTTP $code${if (detail.isNotEmpty()) ": $detail" else ""}"
                }
                throw McpException(msg, httpStatus = code, isAuthError = isAuth)
            }

            if (expectPayload && bodyText.isBlank()) {
                throw McpException("服务返回空响应")
            }

            return RawHttpResponse(
                statusCode = code,
                contentType = contentType,
                sessionId = returnedSessionId,
                body = bodyText
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun findHeaderIgnoreCase(conn: HttpURLConnection, headerName: String): String? {
        for ((key, values) in conn.headerFields) {
            if (key != null && key.equals(headerName, ignoreCase = true)) {
                return values.firstOrNull { !it.isNullOrBlank() }
            }
        }
        return null
    }

    private fun extractJsonRpcResult(response: RawHttpResponse, expectedId: Int): JSONObject {
        val messages = parseJsonRpcMessages(response.body, response.contentType)
        if (messages.isEmpty()) {
            throw McpException("无法解析 MCP 响应")
        }

        val target = messages.firstOrNull { it.optInt("id", -1) == expectedId }
            ?: messages.firstOrNull { it.has("result") || it.has("error") }
            ?: messages.first()

        if (target.has("error") && !target.isNull("error")) {
            val errObj = target.optJSONObject("error")
            val errMsg = errObj?.optString("message").orEmpty().ifEmpty { target.optString("error") }
            val isAuth = errMsg.contains("key", ignoreCase = true) ||
                errMsg.contains("auth", ignoreCase = true) ||
                errMsg.contains("token", ignoreCase = true)
            throw McpException(errMsg.ifEmpty { "MCP 返回未知错误" }, isAuthError = isAuth)
        }

        return target.optJSONObject("result")
            ?: throw McpException("MCP 响应缺少 result 字段")
    }

    internal fun parseJsonRpcMessages(body: String, contentType: String): List<JSONObject> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Direct JSON response
        if (trimmed.startsWith("{") && !contentType.contains("text/event-stream", ignoreCase = true)) {
            return runCatching { listOf(JSONObject(trimmed)) }.getOrDefault(emptyList())
        }

        // SSE (text/event-stream) response: blocks separated by blank lines, each with one or more `data:` lines
        val results = mutableListOf<JSONObject>()
        val blocks = trimmed.split(Regex("\\r?\\n\\r?\\n"))
        for (block in blocks) {
            val dataLines = block.lines()
                .filter { it.startsWith("data:") }
                .map { it.removePrefix("data:").trim() }
                .filter { it.isNotEmpty() && it != "[DONE]" }
            if (dataLines.isEmpty()) continue
            val joined = dataLines.joinToString("\n")
            runCatching { JSONObject(joined) }.getOrNull()?.let { results.add(it) }
        }

        if (results.isEmpty() && trimmed.startsWith("{")) {
            runCatching { JSONObject(trimmed) }.getOrNull()?.let { results.add(it) }
        }
        return results
    }

    private fun extractErrorSnippet(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        runCatching {
            val obj = JSONObject(trimmed)
            obj.optString("error_description").takeIf { it.isNotBlank() }?.let { return it }
            obj.optString("message").takeIf { it.isNotBlank() }?.let { return it }
            obj.optString("error").takeIf { it.isNotBlank() }?.let { return it }
        }
        return trimmed.replace(Regex("\\s+"), " ").take(140)
    }
}
