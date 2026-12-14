package com.mousa.mizani.data.database

/**
 * Built-in subcategories, stored in English. The app shows them in the app language through
 * `CategoryNames`; every name here must have a translation there.
 */
object DefaultCategories {

    const val PERSONAL_CARE_HOME = "Personal Care & Home"

    /** Personal Care & Home subcategories added in database version 24. */
    val personalCareAndHomeAdditions: List<String> = listOf(
        "Barber & Salon",
        "Skincare & Cosmetics",
        "Toiletries",
        "Perfume",
        "Kitchenware",
        "Tools & Hardware",
        "Furniture & Décor",
        "Appliances & Electronics",
        "Laundry",
        "Garden & Plants"
    )

    /** Subcategories created for each built-in category on a new install. */
    val subCategories: List<Pair<String, List<String>>> = listOf(
        "Groceries & Shopping" to listOf("Groceries", "Shopping", "Chicken & Meat", "Snacks & Sweets"),
        "Education & Learning" to listOf("Education", "Learning", "Courses", "Books"),
        "Car & Transportation" to listOf("Transportation", "Fuel", "Car", "Maintenance"),
        "Restaurants & Cafés" to listOf("Restaurants", "Cafés", "Fast Food"),
        "Subscriptions & AI / Work" to listOf("Subscriptions", "AI", "Work"),
        "Travel & Entertainment" to listOf("Travel", "Entertainment", "Movies"),
        PERSONAL_CARE_HOME to listOf("Personal care", "Cleaning supplies", "Home maintenance") +
            personalCareAndHomeAdditions,
        "Family & Kids" to listOf("Family", "Kids"),
        "Charity & Giving" to listOf("Charity", "Giving"),
        "Freelance & Work" to listOf("Freelance", "Work", "Consulting")
    )

    /**
     * The names in [wanted] that are not already in [existing], compared without case or
     * surrounding spaces, so a subcategory the user already has is never added twice.
     */
    fun missing(wanted: List<String>, existing: Collection<String>): List<String> {
        val have = existing.map { it.trim().lowercase() }.toSet()
        return wanted.filter { it.trim().lowercase() !in have }
    }
}
