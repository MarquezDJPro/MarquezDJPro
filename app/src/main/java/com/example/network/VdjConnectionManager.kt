package com.example.network

import com.example.model.ConnectionState
import com.example.model.DeckId
import com.example.model.DiscoveredHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DeckTelemetrySnapshot(
    val title: String,
    val artist: String,
    val bpm: Double,
    val key: String,
    val elapsedSeconds: Double,
    val totalSeconds: Double,
    val isPlaying: Boolean
)

/**
 * Coordinates VirtualDJ Network Control connection lifecycle, automatic reconnect,
 * sub-50ms command dispatch, and periodic telemetry polling.
 */
class VdjConnectionManager(
    private val scope: CoroutineScope,
    private val networkClient: VdjNetworkClient,
    private val discoveryManager: VdjDiscoveryManager
) {
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val discoveredHosts: StateFlow<List<DiscoveredHost>> = _discoveredHosts.asStateFlow()

    private var activeHost: String = ""
    private var activePort: Int = 80
    private var activeToken: String = ""
    private var autoReconnectEnabled: Boolean = true
    private var manualDisconnect: Boolean = false

    private var discoveryJob: Job? = null
    private var telemetryJob: Job? = null
    private var reconnectJob: Job? = null

    private var onTelemetryReceived: ((DeckId, DeckTelemetrySnapshot) -> Unit)? = null

    fun setTelemetryListener(listener: (DeckId, DeckTelemetrySnapshot) -> Unit) {
        onTelemetryReceived = listener
    }

    fun startDiscovery(bearerToken: String = activeToken) {
        if (!discoveryManager.isLocalNetworkAvailable()) {
            _connectionState.value = ConnectionState.Disconnected(
                "Wi-Fi or local network is unavailable. Connect to the same Wi-Fi router as your VirtualDJ computer."
            )
            return
        }
        discoveryJob?.cancel()
        val previousState = _connectionState.value
        if (previousState is ConnectionState.Disconnected || previousState is ConnectionState.Lost) {
            _connectionState.value = ConnectionState.Discovering
        }
        discoveryJob = scope.launch {
            discoveryManager.discoverHosts(bearerToken).collect { hosts ->
                _discoveredHosts.value = hosts
            }
            if (_connectionState.value is ConnectionState.Discovering && _discoveredHosts.value.isEmpty()) {
                _connectionState.value = ConnectionState.Disconnected(
                    "No VirtualDJ instance auto-discovered. Enter your computer's IP and Network Control port manually."
                )
            }
        }
    }

    fun stopDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = null
        if (_connectionState.value is ConnectionState.Discovering) {
            _connectionState.value = ConnectionState.Disconnected()
        }
    }

    fun connect(
        host: String,
        port: Int,
        bearerToken: String = "",
        autoReconnect: Boolean = true
    ) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) {
            _connectionState.value = ConnectionState.Disconnected("Please enter the VirtualDJ computer IP address.")
            return
        }
        if (port !in 1..65535) {
            _connectionState.value = ConnectionState.Disconnected("Port must be between 1 and 65535 (default is 80 or 8090).")
            return
        }

        manualDisconnect = false
        activeHost = cleanHost
        activePort = port
        activeToken = bearerToken
        autoReconnectEnabled = autoReconnect

        reconnectJob?.cancel()
        telemetryJob?.cancel()
        _connectionState.value = ConnectionState.Connecting(cleanHost, port)

        scope.launch {
            when (val res = networkClient.ping(cleanHost, port, bearerToken)) {
                is VdjResponse.Success -> {
                    _connectionState.value = ConnectionState.Connected(
                        host = cleanHost,
                        port = port,
                        latencyMs = res.latencyMs
                    )
                    startTelemetryLoop()
                }
                is VdjResponse.Failure -> {
                    _connectionState.value = ConnectionState.Lost(
                        host = cleanHost,
                        port = port,
                        errorMessage = res.errorMessage
                    )
                    if (autoReconnectEnabled && !res.isAuthError && !manualDisconnect) {
                        scheduleReconnect(res.errorMessage)
                    }
                }
            }
        }
    }

    fun disconnect() {
        manualDisconnect = true
        reconnectJob?.cancel()
        telemetryJob?.cancel()
        discoveryJob?.cancel()
        _connectionState.value = ConnectionState.Disconnected("Disconnected by user.")
    }

    fun sendCommand(script: String) {
        val current = _connectionState.value
        if (current !is ConnectionState.Connected) return
        val host = current.host
        val port = current.port
        val token = activeToken

        scope.launch(Dispatchers.IO) {
            when (val res = networkClient.execute(host, port, script, token)) {
                is VdjResponse.Success -> {
                    val latest = _connectionState.value
                    if (latest is ConnectionState.Connected) {
                        _connectionState.value = latest.copy(latencyMs = res.latencyMs)
                    }
                }
                is VdjResponse.Failure -> {
                    handleConnectionDropped(res.errorMessage, res.isAuthError)
                }
            }
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch(Dispatchers.IO) {
            while (isActive && _connectionState.value is ConnectionState.Connected) {
                val okA = pollDeck(DeckId.A)
                val okB = pollDeck(DeckId.B)
                if (!okA && !okB) {
                    break
                }
                delay(180L)
            }
        }
    }

    private suspend fun pollDeck(deckId: DeckId): Boolean {
        val host = activeHost
        val port = activePort
        val token = activeToken
        val titleRes = networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_title", token)
        if (titleRes is VdjResponse.Failure) {
            handleConnectionDropped(titleRes.errorMessage, titleRes.isAuthError)
            return false
        }
        val title = (titleRes as VdjResponse.Success).data
        val artist = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_artist", token) as? VdjResponse.Success)?.data.orEmpty()
        val bpmRaw = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_bpm", token) as? VdjResponse.Success)?.data.orEmpty()
        val key = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_key", token) as? VdjResponse.Success)?.data.orEmpty()
        val elapsedRaw = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_time elapsed", token) as? VdjResponse.Success)?.data.orEmpty()
        val totalRaw = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} get_time total", token) as? VdjResponse.Success)?.data.orEmpty()
        val playRaw = (networkClient.query(host, port, "${VdjScriptBuilder.deckPrefix(deckId)} play", token) as? VdjResponse.Success)?.data.orEmpty()

        val snapshot = DeckTelemetrySnapshot(
            title = title,
            artist = artist,
            bpm = bpmRaw.toDoubleOrNull() ?: 0.0,
            key = key.ifBlank { "--" },
            elapsedSeconds = parseVdjTimeToSeconds(elapsedRaw),
            totalSeconds = parseVdjTimeToSeconds(totalRaw),
            isPlaying = playRaw.equals("true", ignoreCase = true) || playRaw == "1"
        )
        onTelemetryReceived?.invoke(deckId, snapshot)
        return true
    }

    private fun handleConnectionDropped(errorMessage: String, isAuthError: Boolean) {
        telemetryJob?.cancel()
        if (manualDisconnect) return
        _connectionState.value = ConnectionState.Lost(activeHost, activePort, errorMessage)
        if (autoReconnectEnabled && !isAuthError && reconnectJob?.isActive != true) {
            scheduleReconnect(errorMessage)
        }
    }

    private fun scheduleReconnect(initialError: String) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            var attempt = 1
            var lastError = initialError
            while (isActive && !manualDisconnect && autoReconnectEnabled) {
                _connectionState.value = ConnectionState.Reconnecting(
                    host = activeHost,
                    port = activePort,
                    attempt = attempt,
                    lastError = lastError
                )
                val backoffMs = (1000L * (1 shl (attempt - 1).coerceAtMost(3))).coerceAtMost(8000L)
                delay(backoffMs)
                if (manualDisconnect) break
                when (val res = networkClient.ping(activeHost, activePort, activeToken)) {
                    is VdjResponse.Success -> {
                        _connectionState.value = ConnectionState.Connected(
                            host = activeHost,
                            port = activePort,
                            latencyMs = res.latencyMs
                        )
                        startTelemetryLoop()
                        return@launch
                    }
                    is VdjResponse.Failure -> {
                        lastError = res.errorMessage
                        if (res.isAuthError) {
                            _connectionState.value = ConnectionState.Lost(activeHost, activePort, lastError)
                            return@launch
                        }
                    }
                }
                attempt++
            }
        }
    }

    companion object {
        fun parseVdjTimeToSeconds(raw: String): Double {
            val clean = raw.trim().removePrefix("-")
            if (clean.isEmpty()) return 0.0
            clean.toDoubleOrNull()?.let { return it }
            val parts = clean.split(":")
            return when (parts.size) {
                2 -> (parts[0].toDoubleOrNull() ?: 0.0) * 60.0 + (parts[1].toDoubleOrNull() ?: 0.0)
                3 -> (parts[0].toDoubleOrNull() ?: 0.0) * 3600.0 +
                    (parts[1].toDoubleOrNull() ?: 0.0) * 60.0 +
                    (parts[2].toDoubleOrNull() ?: 0.0)
                else -> 0.0
            }
        }
    }
}
