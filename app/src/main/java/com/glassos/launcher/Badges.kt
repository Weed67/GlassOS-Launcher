package com.glassos.launcher

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Badges {
    var counts by mutableStateOf(mapOf<String, Int>())
}

class BadgeService : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()
    override fun onListenerDisconnected() {
        Badges.counts = emptyMap()
    }

    private fun refresh() {
        try {
            Badges.counts = activeNotifications
                .filter {
                    !it.isOngoing &&
                        it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0
                }
                .groupingBy { it.packageName }
                .eachCount()
        } catch (_: Exception) {
        }
    }
}

@Composable
fun NotifBadge(packageName: String, modifier: Modifier) {
    NotifBadge(listOf(packageName), modifier)
}

@Composable
fun NotifBadge(packages: List<String>, modifier: Modifier) {
    val count = packages.sumOf { Badges.counts[it] ?: 0 }
    if (count == 0) return
    Box(
        modifier.offset(x = 7.dp, y = (-7).dp)
            .height(22.dp).widthIn(min = 22.dp)
            .background(Color(0xFFFF3B30), CircleShape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(if (count > 99) "99+" else "$count", color = Color.White,
            fontSize = 13.sp, lineHeight = 13.sp)
    }
}
