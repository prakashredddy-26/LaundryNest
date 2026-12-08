package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hostelapp.laundrynest.data.AppNotification
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Personal messages for one student (opened with the bell icon). Announcements are separate. */
@Composable
fun MessagesScreen(notifications: List<AppNotification>, onSeen: () -> Unit) {
    val newIds = remember { notifications.filter { !it.read }.map { it.id }.toSet() }
    LaunchedEffect(Unit) { onSeen() }
    val cs = MaterialTheme.colorScheme
    val format = remember { DateTimeFormatter.ofPattern("d MMM, h:mm a") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Messages") }
        item {
            Text(
                "Personal messages about your clothes. Notices for everyone are under Announcements in the menu.",
                style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
            )
        }
        if (notifications.isEmpty()) {
            item { EmptyNote("No messages yet. You will get one as soon as your clothes are submitted.") }
        }
        items(notifications, key = { it.id }) { n ->
            val isNew = n.id in newIds
            val textColor = if (isNew) cs.onSecondaryContainer else cs.onSurface
            AppCard(container = if (isNew) cs.secondaryContainer else cs.surface) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        n.title, fontWeight = FontWeight.Bold, color = textColor,
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                    )
                    if (isNew) {
                        Text("NEW", fontWeight = FontWeight.Bold, color = cs.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(n.body, color = textColor)
                Text(
                    Instant.ofEpochMilli(n.createdAt).atZone(ZoneId.systemDefault()).format(format),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isNew) cs.onSecondaryContainer else cs.onSurfaceVariant
                )
            }
        }
    }
}
