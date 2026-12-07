package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed class VdjResponse<out T> {
    data class Success<T>(val data: T, val latencyMs: Long) : VdjResponse<T>()
    data class Failure(val errorMessage: String, val isAuthError: Boolean = false) : VdjResponse<Nothing>()
}

/**
 * Low-latency HTTP/1.1 keep-alive client for VirtualDJ's Network Control Plugin.
 * Uses POST /execute and POST /query with plain text VDJScript bodies and optional Bearer auth.
 */
class VdjNetworkClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    companion object {
        private val PLAIN_TEXT = "text/plain; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .connectTimeout(1500, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .writeTimeout(1200, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    suspend fun ping(host: String, port: Int, bearerToken: String = ""): VdjResponse<String> =
        query(host, port, VdjScriptBuilder.queryClock(), bearerToken)

    suspend fun execute(
        host: String,
        port: Int,
        script: String,
        bearerToken: String = ""
    ): VdjResponse<Boolean> = withContext(Dispatchers.IO) {
        val url = "http://$host:$port/execute"
        val startNs = System.nanoTime()
        try {
            val request = buildRequest(url, script, bearerToken)
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                when {
                    response.code == 401 || response.code == 403 -> {
                        VdjResponse.Failure(
                            "VirtualDJ rejected the password (HTTP ${response.code}). Check Bearer token in Network Control settings.",
                            isAuthError = true
                        )
                    }
                    !response.isSuccessful -> {
                        VdjResponse.Failure("VirtualDJ returned HTTP ${response.code}: ${response.message}")
                    }
                    else -> {
                        val body = response.body?.string()?.trim().orEmpty()
                        VdjResponse.Success(body.equals("true", ignoreCase = true) || body.isEmpty(), latencyMs)
                    }
                }
            }
        } catch (e: Exception) {
            VdjResponse.Failure(mapExceptionToPlainError(e, host, port))
        }
    }

    suspend fun query(
        host: String,
        port: Int,
        script: String,
        bearerToken: String = ""
    ): VdjResponse<String> = withContext(Dispatchers.IO) {
        val url = "http://$host:$port/query"
        val startNs = System.nanoTime()
        try {
            val request = buildRequest(url, script, bearerToken)
            httpClient.newCall(request).execute().use { response ->
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                when {
                    response.code == 401 || response.code == 403 -> {
                        VdjResponse.Failure(
                            "VirtualDJ password required or incorrect (HTTP ${response.code}).",
                            isAuthError = true
                        )
                    }
                    !response.isSuccessful -> {
                        VdjResponse.Failure("VirtualDJ returned HTTP ${response.code} for query.")
                    }
                    else -> {
                        val body = response.body?.string()?.trim().orEmpty()
                        VdjResponse.Success(body, latencyMs)
                    }
                }
            }
        } catch (e: Exception) {
            VdjResponse.Failure(mapExceptionToPlainError(e, host, port))
        }
    }

    private fun buildRequest(url: String, script: String, bearerToken: String): Request {
        val builder = Request.Builder()
            .url(url)
            .post(script.toRequestBody(PLAIN_TEXT))
        if (bearerToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${bearerToken.trim()}")
        }
        return builder.build()
    }

    private fun mapExceptionToPlainError(e: Exception, host: String, port: Int): String {
        return when (e) {
            is ConnectException ->
                "Port $port is closed on $host. In VirtualDJ, enable the Network Control plugin (Config > Extensions > Effects > Other) and verify port $port."
            is SocketTimeoutException ->
                "Timed out reaching $host:$port. Confirm both devices are on the same Wi-Fi and firewall allows port $port."
            is UnknownHostException ->
                "Could not resolve host \"$host\". Enter a valid local IP address (e.g., 192.168.1.10)."
            is IOException ->
                "Network error reaching $host:$port: ${e.localizedMessage ?: "Wi-Fi link interrupted"}."
            else ->
                "Connection error: ${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }
}
