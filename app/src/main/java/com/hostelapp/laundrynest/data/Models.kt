package com.hostelapp.laundrynest.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

enum class Role { STUDENT, STAFF, ADMIN }

enum class Status(val label: String, val short: String) {
    SUBMITTED("Submitted", "Submitted"),
    IN_LAUNDRY("In laundry", "In laundry"),
    RETURNED("Returned to hostel", "Returned"),
    COLLECTED("Collected", "Collected")
}

enum class ComplaintType(val label: String) {
    MISSING("Some clothes are missing"),
    WRONG("I received someone else's clothes"),
    DAMAGED("Clothes are damaged or not clean"),
    OTHER("Something else")
}

data class User(
    val uid: String,
    val rollNo: String,      // staff use this field as their staff ID
    val name: String,
    val role: Role,
    val hostel: String,
    val block: String,
    val room: String
)

data class ClothItem(val type: String, val count: Int)

data class Token(
    val id: String,
    val studentUid: String,
    val studentRoll: String,
    val studentName: String,
    val hostel: String,
    val block: String,
    val items: List<ClothItem>,
    val status: Status,
    val submittedAt: LocalDate,
    val expectedReturn: LocalDate
) {
    val total: Int get() = items.sumOf { it.count }
    val number: Int get() = id.removePrefix("T").toIntOrNull() ?: 0
}

data class Complaint(
    val id: String,
    val tokenId: String,
    val studentUid: String,
    val studentRoll: String,
    val studentName: String,
    val type: ComplaintType,
    val details: String,
    val resolved: Boolean,
    val createdAt: LocalDate,
    val createdMillis: Long
)

data class AppNotification(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: Long,
    val read: Boolean
)

object Schedule {
    val days: Map<String, List<DayOfWeek>> = mapOf(
        "A" to listOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
        "B" to listOf(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY),
        "C" to listOf(DayOfWeek.WEDNESDAY, DayOfWeek.SATURDAY)
    )

    fun isDropDay(block: String, date: LocalDate = LocalDate.now()): Boolean =
        days[block]?.contains(date.dayOfWeek) == true

    fun nextDropDay(block: String, from: LocalDate = LocalDate.now()): LocalDate? =
        (0..6).map { from.plusDays(it.toLong()) }.firstOrNull { isDropDay(block, it) }

    fun blocksToday(date: LocalDate = LocalDate.now()): List<String> =
        days.filter { it.value.contains(date.dayOfWeek) }.keys.toList()

    fun dayName(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, Locale.getDefault())
    fun dayName(d: LocalDate): String = dayName(d.dayOfWeek)
    fun fmt(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM"))
}

const val MIN_ITEMS = 3
const val MAX_ITEMS = 10
val CLOTH_TYPES = listOf("Shirt", "T-shirt", "Pant", "Shorts", "Bedsheet", "Towel", "Other")
val BOYS_HOSTELS = (1..12).map { "Boys Hostel $it" }
val GIRLS_HOSTELS = (1..10).map { "Girls Hostel $it" }
val HOSTELS = BOYS_HOSTELS + GIRLS_HOSTELS
val BLOCKS = listOf("A", "B", "C")

data class Announcement(
    val id: String,
    val title: String,
    val message: String,
    val author: String,
    val createdAt: Long
)

data class FeedbackItem(
    val id: String,
    val studentName: String,
    val rollNo: String,
    val rating: Int,
    val message: String,
    val createdAt: Long
)

// ---- Edit these to your real laundry office details ----
const val LAUNDRY_OFFICE_PHONE = "9876543210"
const val LAUNDRY_OFFICE_HOURS = "Monday to Saturday, 9:00 AM to 5:00 PM"
const val LAUNDRY_OFFICE_PLACE = "Laundry room of your hostel"
const val DEVELOPER_NAME = "Gayam Prakash Reddy"
