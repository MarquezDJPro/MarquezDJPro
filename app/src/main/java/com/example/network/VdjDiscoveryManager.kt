package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.DiscoveredHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Discovers VirtualDJ hosts on the local Wi-Fi network via:
 * 1) Android NsdManager (mDNS/Bonjour) for _vdjremote8._tcp and _http._tcp services
 * 2) Fast parallel LAN subnet probe on Network Control ports (80, 8090, 8088)
 */
class VdjDiscoveryManager(
    private val context: Context,
    private val networkClient: VdjNetworkClient
) {
    companion object {
        private const val SERVICE_VDJ_REMOTE = "_vdjremote8._tcp."
        private const val SERVICE_HTTP = "_http._tcp."
        private val COMMON_PORTS = listOf(80, 8090, 8088)
    }

    fun isLocalNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            val info = cm.activeNetworkInfo
            info != null && info.isConnected
        }
    }

    fun discoverHosts(bearerToken: String = ""): Flow<List<DiscoveredHost>> = callbackFlow {
        val found = ConcurrentHashMap<String, DiscoveredHost>()
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wifiManager?.createMulticastLock("vdj_mobile_mdns")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        }.getOrNull()

        val listeners = CopyOnWriteArrayList<NsdManager.DiscoveryListener>()

        fun emitCurrent() {
            trySend(found.values.toList())
        }

        fun registerNsd(serviceType: String, sourceLabel: String) {
            if (nsdManager == null) return
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    val lowerName = service.serviceName.lowercase()
                    val isVdj = serviceType == SERVICE_VDJ_REMOTE ||
                        lowerName.contains("virtualdj") ||
                        lowerName.contains("vdj")
                    if (!isVdj) return

                    runCatching {
                        @Suppress("DEPRECATION")
                        nsdManager.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                                val hostAddr = serviceInfo.host?.hostAddress ?: return
                                val resolvedPort = if (serviceType == SERVICE_VDJ_REMOTE) 80 else serviceInfo.port
                                val key = "$hostAddr:$resolvedPort"
                                found[key] = DiscoveredHost(
                                    name = serviceInfo.serviceName.ifBlank { "VirtualDJ Host" },
                                    ip = hostAddr,
                                    port = resolvedPort,
                                    source = sourceLabel
                                )
                                emitCurrent()
                            }
                        })
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    runCatching { nsdManager.stopServiceDiscovery(this) }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            listeners.add(listener)
            runCatching {
                nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            }
        }

        registerNsd(SERVICE_VDJ_REMOTE, "Bonjour (_vdjremote8)")
        registerNsd(SERVICE_HTTP, "mDNS HTTP")

        // Parallel LAN subnet probe as fallback when Bonjour/mDNS is blocked by router
        val probeJob: Job = launch(Dispatchers.IO) {
            val probed = probeLocalSubnet(bearerToken)
            probed.forEach { host ->
                val key = "${host.ip}:${host.port}"
                if (!found.containsKey(key)) {
                    found[key] = host
                }
            }
            emitCurrent()
        }

        awaitClose {
            probeJob.cancel()
            listeners.forEach { listener ->
                runCatching { nsdManager?.stopServiceDiscovery(listener) }
            }
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }
    }

    private suspend fun probeLocalSubnet(bearerToken: String): List<DiscoveredHost> = withContext(Dispatchers.IO) {
        val localIp = getLocalIpv4Address() ?: return@withContext emptyList()
        val prefix = localIp.substringBeforeLast('.')
        val semaphore = Semaphore(24)
        val results = mutableListOf<DiscoveredHost>()

        coroutineScope {
            val jobs = (1..254).map { octet ->
                val candidateIp = "$prefix.$octet"
                if (candidateIp == localIp) return@map async { null }
                async {
                    semaphore.withPermit {
                        for (port in COMMON_PORTS) {
                            val response = networkClient.ping(candidateIp, port, bearerToken)
                            if (response is VdjResponse.Success) {
                                return@withPermit DiscoveredHost(
                                    name = "VirtualDJ ($candidateIp)",
                                    ip = candidateIp,
                                    port = port,
                                    source = "LAN Probe"
                                )
                            } else if (response is VdjResponse.Failure && response.isAuthError) {
                                return@withPermit DiscoveredHost(
                                    name = "VirtualDJ (Auth Required)",
                                    ip = candidateIp,
                                    port = port,
                                    source = "LAN Probe"
                                )
                            }
                        }
                        null
                    }
                }
            }
            results.addAll(jobs.awaitAll().filterNotNull())
        }
        results
    }

    private fun getLocalIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress
                        if (!ip.isNullOrBlank()) return ip
                    }
                }
            }
            null
        }.getOrNull()
    }
}
