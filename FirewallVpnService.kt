package com.example.localappfirewall

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class FirewallVpnService : VpnService() {
    companion object {
        const val ACTION_START = "com.example.localappfirewall.START"
        private const val CHANNEL_ID = "local_firewall"
        private const val NOTIFICATION_ID = 41
    }

    private var tunnel: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_START) startFirewall()
        return START_STICKY
    }

    private fun startFirewall() {
        if (running.get()) stopTunnel()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        val blocked = FirewallPrefs.loadBlocking(this)
        if (blocked.isEmpty()) {
            stopSelf()
            return
        }

        try {
            val builder = Builder()
                .setSession("Local App Firewall")
                .setMtu(1500)
                .addAddress("10.77.0.1", 32)
                .addRoute("0.0.0.0", 0)
                .addAddress("fd77:77::1", 128)
                .addRoute("::", 0)

            // Only selected packages enter this VPN. Other apps keep their
            // ordinary network route. Packets entering this TUN are discarded.
            blocked.forEach { builder.addAllowedApplication(it) }

            tunnel = builder.establish()
            val fd = tunnel?.fileDescriptor ?: run {
                stopSelf()
                return
            }
            running.set(true)

            thread(name = "FirewallPacketDropper", isDaemon = true) {
                try {
                    FileInputStream(fd).use { input ->
                        val packet = ByteArray(32767)
                        while (running.get()) {
                            val count = input.read(packet)
                            if (count <= 0) break
                            // Deliberately drop packets from selected apps.
                        }
                    }
                } catch (_: Exception) {
                    // Service shutdown closes the descriptor.
                } finally {
                    running.set(false)
                    stopSelf()
                }
            }
        } catch (_: Exception) {
            stopTunnel()
            stopSelf()
        }
    }

    private fun stopTunnel() {
        running.set(false)
        try { tunnel?.close() } catch (_: Exception) {}
        tunnel = null
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Firewall status", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Local App Firewall active")
            .setContentText("Selected applications are being blocked")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()
}
