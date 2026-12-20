package com.example.jarvis.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "SafeBrowsingVpn"
const val VPN_CHANNEL_ID = "jarvis_safe_browsing_channel"
private const val VPN_NOTIFICATION_ID = 4108
const val ACTION_VPN_START = "com.example.jarvis.action.VPN_START"
const val ACTION_VPN_STOP = "com.example.jarvis.action.VPN_STOP"

// Cloudflare for Families (blocks malware & adult content) with OpenDNS FamilyShield fallback
private const val PRIMARY_SAFE_DNS = "1.1.1.3"
private const val FALLBACK_SAFE_DNS = "208.67.222.123"
private const val VIRTUAL_TUN_IP = "10.8.0.2"
private const val VIRTUAL_DNS_IP = "10.8.0.1"

object SafeBrowsingState {
    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _blockedCount = MutableStateFlow(0)
    val blockedCount: StateFlow<Int> = _blockedCount.asStateFlow()

    private val _statusMessage = MutableStateFlow("Off")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    internal fun setActive(active: Boolean, message: String) {
        _isActive.value = active
        _statusMessage.value = message
    }

    internal fun incrementBlocked() {
        _blockedCount.value += 1
    }

    fun resetCounter() {
        _blockedCount.value = 0
    }
}

/**
 * Local DNS-only Android VpnService for optional adult-content filtering.
 * Routes ONLY DNS queries (10.8.0.1/32) through the TUN interface so regular app/web traffic
 * keeps full native speed. Does NOT store or upload browsing history.
 */
class SafeBrowsingVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var workerThread: Thread? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_VPN_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }

        if (running.get()) {
            return START_STICKY
        }

        ensureNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                VPN_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(VPN_NOTIFICATION_ID, notification)
        }

        startVpnTunnel()
        return START_STICKY
    }

    private fun startVpnTunnel() {
        try {
            val builder = Builder()
                .setSession("JARVIS Safe Browsing Shield")
                .addAddress(VIRTUAL_TUN_IP, 32)
                .addDnsServer(VIRTUAL_DNS_IP)
                .addRoute(VIRTUAL_DNS_IP, 32)
                .setMtu(1500)

            vpnInterface = builder.establish()
            if (vpnInterface == null) {
                SafeBrowsingState.setActive(false, "VPN permission denied or unavailable")
                stopSelf()
                return
            }

            running.set(true)
            SafeBrowsingState.setActive(true, "Active • Family DNS + Adult Filter")

            workerThread = Thread({ runDnsProxyLoop() }, "JarvisDnsProxy").apply {
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish Safe Browsing VPN", e)
            SafeBrowsingState.setActive(false, "VPN failed: ${e.localizedMessage ?: "error"}")
            stopVpn()
        }
    }

    private fun runDnsProxyLoop() {
        val pfd = vpnInterface ?: return
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val packet = ByteArray(2048)

        while (running.get()) {
            val length = try {
                input.read(packet)
            } catch (_: Exception) {
                break
            }
            if (length <= 0) continue

            val parsed = SafeBrowsingDnsFilter.extractIpv4UdpDstPort(packet, length) ?: continue
            val (ipHeaderLen, dstPort, udpPayloadLen) = parsed
            if (dstPort != 53) continue

            val dnsQuery = packet.copyOfRange(ipHeaderLen + 8, ipHeaderLen + 8 + udpPayloadLen)
            val domain = SafeBrowsingDnsFilter.parseDnsQueryDomain(dnsQuery, udpPayloadLen)

            val responseDns = if (domain != null && SafeBrowsingDnsFilter.isAdultDomain(domain)) {
                SafeBrowsingState.incrementBlocked()
                SafeBrowsingDnsFilter.buildNxDomainResponse(dnsQuery, udpPayloadLen)
            } else {
                forwardToSafeDns(dnsQuery)
            }

            if (responseDns != null) {
                try {
                    val replyPacket = SafeBrowsingDnsFilter.wrapUdpIpv4Response(
                        origPacket = packet,
                        ipHeaderLen = ipHeaderLen,
                        dnsResponse = responseDns
                    )
                    output.write(replyPacket)
                } catch (_: Exception) {
                    // Interface closed or packet dropped
                }
            }
        }
    }

    private fun forwardToSafeDns(query: ByteArray): ByteArray? {
        for (dnsIp in listOf(PRIMARY_SAFE_DNS, FALLBACK_SAFE_DNS)) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                protect(socket)
                socket.soTimeout = 2_500
                val upstream = InetAddress.getByName(dnsIp)
                socket.send(DatagramPacket(query, query.size, upstream, 53))
                val respBuf = ByteArray(2048)
                val respPacket = DatagramPacket(respBuf, respBuf.size)
                socket.receive(respPacket)
                return respBuf.copyOf(respPacket.length)
            } catch (_: Exception) {
                // Try fallback family DNS server
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun stopVpn() {
        running.set(false)
        try {
            vpnInterface?.close()
            vpnInterface = null
        } catch (_: Exception) {
        }
        workerThread?.interrupt()
        workerThread = null
        SafeBrowsingState.setActive(false, "Off")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        if (running.get()) {
            stopVpn()
        }
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                VPN_CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            20,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, SafeBrowsingVpnService::class.java).apply {
            action = ACTION_VPN_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            21,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, VPN_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("J.A.R.V.I.S. Safe Browsing Shield")
            .setContentText("Adult-content DNS filtering active (no history saved)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "Disable Filter", stopPending)
            .build()
    }

    companion object {
        fun prepare(context: Context): Intent? = VpnService.prepare(context)

        fun start(context: Context) {
            val intent = Intent(context, SafeBrowsingVpnService::class.java).apply {
                action = ACTION_VPN_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SafeBrowsingVpnService::class.java).apply {
                action = ACTION_VPN_STOP
            }
            context.startService(intent)
        }
    }
}
