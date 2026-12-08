package com.hostelapp.laundrynest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One line of the menu. Entries with the same [section] are grouped under a small heading. */
data class DrawerEntry(val key: String, val label: String, val icon: ImageVector, val section: String = "")

/** A round person icon, drawn with shapes. */
@Composable
fun UserAvatar(size: Dp = 76.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.18f))
            .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
    ) {
        Box(
            Modifier.align(Alignment.TopCenter)
                .padding(top = size * 0.18f)
                .size(size * 0.3f)
                .background(Color.White, CircleShape)
        )
        Box(
            Modifier.align(Alignment.BottomCenter)
                .width(size * 0.62f)
                .height(size * 0.36f)
                .background(
                    Color.White,
                    RoundedCornerShape(topStart = size * 0.3f, topEnd = size * 0.3f)
                )
        )
    }
}

@Composable
private fun DrawerRow(
    label: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    labelColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(container),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = labelColor, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun AppDrawer(
    name: String,
    subtitle: String,
    items: List<DrawerEntry>,
    onItem: (String) -> Unit,
    onLogout: () -> Unit,
    role: String = ""
) {
    val cs = MaterialTheme.colorScheme
    ModalDrawerSheet(
        modifier = Modifier.width(290.dp),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFF0B3F4D), Color(0xFF127287))))
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UserAvatar(76.dp)
            Spacer(Modifier.height(12.dp))
            Text(
                name, color = Color.White, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle, color = Color(0xFFBFE6EE),
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
            )
            if (role.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.2f)) {
                    Text(
                        role, color = Color.White, style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            var lastSection = ""
            items.forEach { entry ->
                if (entry.section.isNotEmpty() && entry.section != lastSection) {
                    Text(
                        entry.section.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 4.dp)
                    )
                    lastSection = entry.section
                }
                DrawerRow(entry.label, entry.icon, cs.primary, cs.primaryContainer, cs.onSurface) {
                    onItem(entry.key)
                }
            }
        }

        HorizontalDivider()
        Spacer(Modifier.height(6.dp))
        DrawerRow(
            "Log out", Icons.AutoMirrored.Filled.ExitToApp,
            cs.error, cs.error.copy(alpha = 0.12f), cs.error, onLogout
        )
        Spacer(Modifier.height(10.dp))
    }
}
