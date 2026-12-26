package com.mousa.mizani.presentation

import com.mousa.mizani.data.database.DefaultCategories
import com.mousa.mizani.presentation.common.CategoryNames
import com.mousa.mizani.presentation.common.CategoryTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryNamesTest {

    private val builtInCategories = listOf(
        "Car & Transportation", "Groceries & Shopping", "Restaurants & Cafés",
        "Subscriptions & AI / Work", "Travel & Entertainment", "Personal Care & Home",
        "Bills & Utilities", "Healthcare", "Education & Learning", "Family & Kids",
        "Charity & Giving", "Loan", "Dept", "Other",
        "Salary", "Freelance & Work", "Business", "Investment", "Gift"
    )

    @Test
    fun `every built-in category has a translation`() {
        builtInCategories.forEach { assertNotNull("missing $it", CategoryNames.resFor(it)) }
    }

    @Test
    fun `every built-in subcategory has a translation`() {
        DefaultCategories.subCategories.forEach { (category, subs) ->
            assertNotNull("missing $category", CategoryNames.resFor(category))
            subs.forEach { assertNotNull("missing $it", CategoryNames.resFor(it)) }
        }
    }

    @Test
    fun `lookup ignores case and surrounding spaces`() {
        assertEquals(CategoryNames.resFor("Salary"), CategoryNames.resFor("  salary "))
    }

    @Test
    fun `names the user typed are not translated`() {
        assertNull(CategoryNames.resFor("Kitchen & Home supplies"))
        assertNull(CategoryNames.resFor(null))
    }

    @Test
    fun `only missing subcategories are added`() {
        val existing = listOf("Personal care", "cleaning supplies", " PERFUME ", "Kitchen & Home supplies")

        val toAdd = DefaultCategories.missing(DefaultCategories.personalCareAndHomeAdditions, existing)

        assertEquals(DefaultCategories.personalCareAndHomeAdditions - "Perfume", toAdd)
    }

    @Test
    fun `an English custom name shows its translation in Arabic`() {
        val shown = CategoryNames.resolve("Kitchen & Home supplies", "مستلزمات المطبخ", appIsArabic = true, builtInText = null)
        assertEquals("مستلزمات المطبخ", shown)
    }

    @Test
    fun `an English custom name stays as typed in English`() {
        val shown = CategoryNames.resolve("Kitchen & Home supplies", "مستلزمات المطبخ", appIsArabic = false, builtInText = null)
        assertEquals("Kitchen & Home supplies", shown)
    }

    @Test
    fun `an Arabic custom name shows its translation in English`() {
        assertEquals("Mosque", CategoryNames.resolve("المسجد", "Mosque", appIsArabic = false, builtInText = null))
        assertEquals("المسجد", CategoryNames.resolve("المسجد", "Mosque", appIsArabic = true, builtInText = null))
    }

    @Test
    fun `a custom name without translation is shown as typed`() {
        assertEquals("Kitchen", CategoryNames.resolve("Kitchen", null, appIsArabic = true, builtInText = null))
        assertEquals("Kitchen", CategoryNames.resolve("Kitchen", "  ", appIsArabic = true, builtInText = null))
    }

    @Test
    fun `a built-in name uses its resource unless the user set a translation`() {
        assertEquals("البقالة", CategoryNames.resolve("Groceries", null, appIsArabic = true, builtInText = "البقالة"))
        assertEquals("تموين", CategoryNames.resolve("Groceries", "تموين", appIsArabic = true, builtInText = "البقالة"))
        assertEquals("Groceries", CategoryNames.resolve("Groceries", "تموين", appIsArabic = false, builtInText = "Groceries"))
    }

    @Test
    fun `Arabic letters are detected`() {
        assertEquals(true, CategoryNames.isArabic("قهوة"))
        assertEquals(true, CategoryNames.isArabic("Coffee قهوة"))
        assertEquals(false, CategoryNames.isArabic("Coffee & Tea 2"))
    }

    @Test
    fun `translation cache is keyed by stored name ignoring case and spaces`() {
        val cache = CategoryTranslations.build(
            listOf("Kitchen & Home supplies" to "مستلزمات المطبخ", "Fuel" to null, "Blank" to " ")
        )
        assertEquals("مستلزمات المطبخ", cache["  kitchen & home SUPPLIES "])
        assertNull(cache["fuel"])
        assertNull(cache["blank"])
    }
}
