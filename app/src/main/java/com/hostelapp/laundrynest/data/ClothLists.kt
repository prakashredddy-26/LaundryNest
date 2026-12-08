package com.hostelapp.laundrynest.data

/** Clothes shown when the student lives in a boys' hostel. */
val BOYS_CLOTHES = listOf(
    "Shirt", "T-shirt", "Jeans pant", "Trouser", "Pyjama", "Shorts", "Track pant",
    "Kurta", "Jacket", "Bed sheet", "Pillow cover", "Towel", "Lab coat", "Other"
)

/** Clothes shown when the student lives in a girls' hostel. */
val GIRLS_CLOTHES = listOf(
    "Top", "T-shirt", "Shirt", "Kurti", "Kurta", "Jeans pant", "Leggings", "Skirt", "Dupatta",
    "Pyjama", "Shorts", "Jacket", "Bed sheet", "Pillow cover", "Towel", "Lab coat", "Other"
)

fun isGirlsHostel(hostel: String): Boolean = hostel.startsWith("Girls", ignoreCase = true)

fun clothTypesFor(hostel: String): List<String> =
    if (isGirlsHostel(hostel)) GIRLS_CLOTHES else BOYS_CLOTHES
