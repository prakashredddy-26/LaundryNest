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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hostelapp.laundrynest.data.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val SUBMITTED_BLUE = Color(0xFF2F80ED)
private val RETURN_AMBER = Color(0xFFD98E04)

/**
 * A normal calendar: you can move to any month or year to see the dates and days.
 * The drop-off schedule is only coloured for this week and next week, because the
 * schedule can change with every academic year. Tokens (submitted / expected back)
 * are real records, so they are marked on the days they happened.
 *
 * Students see their own block's drop-off days. Staff see their work: which blocks hand
 * over clothes, the tokens received, and the tokens due back from the laundry.
 */
@Composable
fun CalendarScreen(user: User, tokens: List<Token>) {
    val isStaff = user.role != Role.STUDENT
    val cs = MaterialTheme.colorScheme
    val today = remember { LocalDate.now() }
    val weekStart = remember(today) { today.minusDays((today.dayOfWeek.value - 1).toLong()) }
    val windowEnd = remember(weekStart) { weekStart.plusDays(13) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }

    fun inWindow(d: LocalDate): Boolean = !d.isBefore(weekStart) && !d.isAfter(windowEnd)

    val submittedBy = remember(tokens) { tokens.groupBy { it.submittedAt } }
    val returnBy = remember(tokens) {
        tokens.filter { it.status != Status.COLLECTED }.groupBy { it.expectedReturn }
    }

    val nextCollection: LocalDate? =
        if (isStaff) (0..13).map { today.plusDays(it.toLong()) }.firstOrNull { Schedule.blocksToday(it).isNotEmpty() }
        else Schedule.nextDropDay(user.block, today)
    val nextDue: LocalDate? = returnBy.keys.filter { !it.isBefore(today) }.minOrNull()

    val monthTitle = month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year
    val firstOffset = month.atDay(1).dayOfWeek.value - 1
    val length = month.lengthOfMonth()
    val rows = (firstOffset + length + 6) / 7

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ScreenTitle("Calendar")

        // ---- the next dates that matter ----
        AppCard(container = cs.primaryContainer) {
            Text(
                if (isStaff) "Next collection day" else "Your next drop-off",
                style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer
            )
            Text(
                if (nextCollection != null) {
                    val blocks = if (isStaff) " (Block ${Schedule.blocksToday(nextCollection).joinToString(", ")})" else ""
                    Schedule.dayName(nextCollection) + ", " + Schedule.fmt(nextCollection) + blocks
                } else "No collection in the next two weeks",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = cs.onPrimaryContainer
            )
            Text(
                if (isStaff) "Next clothes due back from the laundry" else "Next clothes expected back",
                style = MaterialTheme.typography.labelMedium, color = cs.onPrimaryContainer
            )
            Text(
                if (nextDue != null) Schedule.dayName(nextDue) + ", " + Schedule.fmt(nextDue) else "Nothing expected yet",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = cs.onPrimaryContainer
            )
        }

        // ---- month calendar ----
        AppCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(
                    monthTitle, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { month = month.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
            if (month != YearMonth.from(today)) {
                TextButton(
                    onClick = { month = YearMonth.from(today); selected = today },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) { Text("Back to today") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                    Text(
                        d, Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant
                    )
                }
            }
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val day = r * 7 + c - firstOffset + 1
                        if (day in 1..length) {
                            val date = month.atDay(day)
                            val scheduled = inWindow(date)
                            DayCell(
                                date = date,
                                isToday = date == today,
                                isSelected = date == selected,
                                dropDay = scheduled && (
                                    if (isStaff) Schedule.blocksToday(date).isNotEmpty()
                                    else Schedule.isDropDay(user.block, date)
                                    ),
                                closed = scheduled && date.dayOfWeek == DayOfWeek.SUNDAY,
                                hasSubmitted = submittedBy.containsKey(date),
                                hasReturn = returnBy.containsKey(date)
                            ) { selected = date }
                        } else {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(cs.primaryContainer, if (isStaff) "Collection day" else "Your drop-off day", square = true)
                LegendItem(cs.primary, "Today", ring = true)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendItem(SUBMITTED_BLUE, if (isStaff) "Clothes received" else "Submitted", square = true)
                LegendItem(RETURN_AMBER, if (isStaff) "Due back" else "Expected back", square = true)
            }
            Text(
                "Drop-off days are shown for this week and next week only.",
                style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
            )
        }

        DayDetails(
            date = selected, user = user, isStaff = isStaff, today = today,
            scheduled = inWindow(selected),
            submitted = submittedBy[selected].orEmpty(),
            expected = returnBy[selected].orEmpty(),
            waiting = tokens.count { it.status == Status.SUBMITTED }
        )
    }
}

@Composable
private fun RowScope.DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    dropDay: Boolean,
    closed: Boolean,
    hasSubmitted: Boolean,
    hasReturn: Boolean,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        isSelected -> cs.primary
        hasReturn -> RETURN_AMBER.copy(alpha = 0.30f)
        hasSubmitted -> SUBMITTED_BLUE.copy(alpha = 0.28f)
        dropDay && !closed -> cs.primaryContainer
        else -> Color.Transparent
    }
    val fg = when {
        isSelected -> cs.onPrimary
        hasReturn || hasSubmitted -> cs.onSurface
        dropDay && !closed -> cs.onPrimaryContainer
        closed -> cs.onSurfaceVariant.copy(alpha = 0.55f)
        else -> cs.onSurface
    }
    Box(
        Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
            .clip(shape).background(bg)
            .then(if (isToday) Modifier.border(1.5.dp, cs.primary, shape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            date.dayOfMonth.toString(), color = fg,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (hasSubmitted) {
                Box(Modifier.size(5.dp).background(if (isSelected) cs.onPrimary else SUBMITTED_BLUE, CircleShape))
            }
            if (hasReturn) {
                Box(Modifier.size(5.dp).background(if (isSelected) cs.onPrimary else RETURN_AMBER, CircleShape))
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String, square: Boolean = false, ring: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val shape = if (square) RoundedCornerShape(3.dp) else CircleShape
        Box(
            Modifier.size(10.dp).then(
                if (ring) Modifier.border(1.5.dp, color, shape) else Modifier.background(color, shape)
            )
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DayDetails(
    date: LocalDate,
    user: User,
    isStaff: Boolean,
    today: LocalDate,
    scheduled: Boolean,
    submitted: List<Token>,
    expected: List<Token>,
    waiting: Int
) {
    val cs = MaterialTheme.colorScheme
    val title = date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy"))
    val sunday = date.dayOfWeek == DayOfWeek.SUNDAY

    AppCard {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        if (isStaff) {
            if (scheduled) {
                val blocks = Schedule.blocksToday(date)
                Text(
                    when {
                        sunday -> "Laundry is closed (Sunday). No collection."
                        blocks.isEmpty() -> "No students come to hand over clothes on this day."
                        else -> "Collect clothes from Block ${blocks.joinToString(", ")} students."
                    },
                    color = cs.primary, fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    "The collection schedule is shown for this week and next week only.",
                    color = cs.onSurfaceVariant
                )
            }
            Text("Received: ${submitted.size} tokens, ${submitted.sumOf { it.total }} items")
            Text("Due back from the laundry: ${expected.size} tokens")
            if (date == today && waiting > 0) {
                Text("Waiting to be sent to the laundry: $waiting tokens", fontWeight = FontWeight.SemiBold)
            }
            if (submitted.isNotEmpty()) {
                Text("Received tokens", fontWeight = FontWeight.SemiBold)
                submitted.take(6).forEach {
                    Text(
                        "${it.id}: ${it.studentName}, ${it.hostel}, ${it.total} items",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
                if (submitted.size > 6) {
                    Text("and ${submitted.size - 6} more", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
            if (expected.isNotEmpty()) {
                Text("Due back", fontWeight = FontWeight.SemiBold)
                expected.take(6).forEach {
                    Text(
                        "${it.id}: ${it.studentName}, ${it.hostel}",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
                if (expected.size > 6) {
                    Text("and ${expected.size - 6} more", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        } else {
            if (scheduled) {
                Text(
                    when {
                        sunday -> "Laundry is closed (Sunday)"
                        Schedule.isDropDay(user.block, date) -> "Your drop-off day (Block ${user.block})"
                        else -> "Not your drop-off day"
                    },
                    color = cs.primary, fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    "The drop-off schedule is shown for this week and next week only.",
                    color = cs.onSurfaceVariant
                )
            }
            if (submitted.isNotEmpty()) {
                Text("You submitted", fontWeight = FontWeight.SemiBold)
                submitted.forEach {
                    Text(
                        "${it.id}: ${it.total} items, ${it.status.label}",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
            }
            if (expected.isNotEmpty()) {
                Text("Expected back", fontWeight = FontWeight.SemiBold)
                expected.forEach {
                    Text(
                        "${it.id}: ${it.total} items, ${it.status.label}",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
            }
            if (submitted.isEmpty() && expected.isEmpty()) {
                Text("Nothing of yours on this day.", color = cs.onSurfaceVariant)
            }
        }
    }
}
