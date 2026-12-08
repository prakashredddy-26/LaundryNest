package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hostelapp.laundrynest.data.Schedule
import com.hostelapp.laundrynest.data.Status
import com.hostelapp.laundrynest.data.Token

fun statusColor(s: Status): Color = when (s) {
    Status.SUBMITTED -> Color(0xFF6B7C85)
    Status.IN_LAUNDRY -> Color(0xFF2F80ED)
    Status.RETURNED -> Color(0xFFD98E04)
    Status.COLLECTED -> Color(0xFF2E9E5B)
}

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
fun EmptyNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun StatusChip(status: Status) {
    val c = statusColor(status)
    Surface(color = c.copy(alpha = 0.15f), shape = RoundedCornerShape(50)) {
        Text(
            status.label, color = c, style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun StatusTimeline(current: Status) {
    Row(Modifier.fillMaxWidth()) {
        Status.entries.forEach { step ->
            val reached = step.ordinal <= current.ordinal
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(14.dp).background(
                        if (reached) statusColor(current) else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    step.short, fontSize = 11.sp,
                    color = if (reached) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun TokenCard(
    token: Token,
    showStudent: Boolean = false,
    actions: @Composable ColumnScope.() -> Unit = {}
) {
    AppCard {
        Box(
            Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(statusColor(token.status))
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Token ${token.id}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            StatusChip(token.status)
        }
        if (showStudent) {
            Text(
                "${token.studentName}, ${token.studentRoll}, ${token.hostel} Block ${token.block}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Text(
            "${token.total} items: " + token.items.joinToString { "${it.count} ${it.type.lowercase()}" },
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Submitted ${Schedule.fmt(token.submittedAt)}. Expected back around ${Schedule.fmt(token.expectedReturn)}.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        StatusTimeline(token.status)
        actions()
    }
}
