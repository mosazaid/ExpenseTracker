package com.mousa.mizani.presentation.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shows built-in category and subcategory names in the app language.
 *
 * The database keeps the English names: matching (Salary, Loan, Debt), backups, CSV files and
 * the transaction text all rely on them. Only the displayed text is translated here; a name the
 * user typed is shown exactly as typed.
 */
object CategoryNames {

    private val builtIn: Map<String, Int> = mapOf(
        // Expense categories
        "car & transportation" to R.string.cat_car_transportation,
        "groceries & shopping" to R.string.cat_groceries_shopping,
        "restaurants & cafés" to R.string.cat_restaurants_cafes,
        "restaurants & cafes" to R.string.cat_restaurants_cafes,
        "subscriptions & ai / work" to R.string.cat_subscriptions_ai_work,
        "travel & entertainment" to R.string.cat_travel_entertainment,
        "personal care & home" to R.string.cat_personal_care_home,
        "bills & utilities" to R.string.cat_bills_utilities,
        "healthcare" to R.string.cat_healthcare,
        "education & learning" to R.string.cat_education_learning,
        "family & kids" to R.string.cat_family_kids,
        "charity & giving" to R.string.cat_charity_giving,
        "loan" to R.string.cat_loan,
        "loans" to R.string.cat_loan,
        "dept" to R.string.cat_debt,
        "debt" to R.string.cat_debt,
        "other" to R.string.cat_other,
        // Income categories
        "salary" to R.string.cat_salary,
        "freelance & work" to R.string.cat_freelance_work,
        "business" to R.string.cat_business,
        "investment" to R.string.cat_investment,
        "gift" to R.string.cat_gift,
        // Subcategories
        "groceries" to R.string.sub_groceries,
        "shopping" to R.string.sub_shopping,
        "chicken & meat" to R.string.sub_chicken_meat,
        "snacks & sweets" to R.string.sub_snacks_sweets,
        "education" to R.string.sub_education,
        "learning" to R.string.sub_learning,
        "courses" to R.string.sub_courses,
        "books" to R.string.sub_books,
        "transportation" to R.string.sub_transportation,
        "fuel" to R.string.sub_fuel,
        "car" to R.string.sub_car,
        "maintenance" to R.string.sub_maintenance,
        "restaurants" to R.string.sub_restaurants,
        "cafés" to R.string.sub_cafes,
        "cafes" to R.string.sub_cafes,
        "fast food" to R.string.sub_fast_food,
        "subscriptions" to R.string.sub_subscriptions,
        "ai" to R.string.sub_ai,
        "work" to R.string.sub_work,
        "travel" to R.string.sub_travel,
        "entertainment" to R.string.sub_entertainment,
        "movies" to R.string.sub_movies,
        "personal care" to R.string.sub_personal_care,
        "cleaning supplies" to R.string.sub_cleaning_supplies,
        "home maintenance" to R.string.sub_home_maintenance,
        "family" to R.string.sub_family,
        "kids" to R.string.sub_kids,
        "charity" to R.string.sub_charity,
        "giving" to R.string.sub_giving,
        "freelance" to R.string.sub_freelance,
        "consulting" to R.string.sub_consulting,
        // Personal Care & Home, added in database version 24
        "barber & salon" to R.string.sub_barber_salon,
        "skincare & cosmetics" to R.string.sub_skincare_cosmetics,
        "toiletries" to R.string.sub_toiletries,
        "perfume" to R.string.sub_perfume,
        "kitchenware" to R.string.sub_kitchenware,
        "tools & hardware" to R.string.sub_tools_hardware,
        "furniture & décor" to R.string.sub_furniture_decor,
        "furniture & decor" to R.string.sub_furniture_decor,
        "appliances & electronics" to R.string.sub_appliances_electronics,
        "laundry" to R.string.sub_laundry,
        "garden & plants" to R.string.sub_garden_plants
    )

    /** The string resource for a built-in name, or null for a name the user created. */
    @StringRes
    fun resFor(name: String?): Int? = name?.trim()?.lowercase()?.let { builtIn[it] }

    /** True when [text] has at least one Arabic letter. */
    fun isArabic(text: String): Boolean = text.any { it in '؀'..'ۿ' || it in 'ݐ'..'ݿ' }

    /**
     * The name to show (ADR-005). A name already in the app language is shown as is (or as
     * its built-in text); otherwise the user's translation wins, then the built-in text.
     */
    fun resolve(name: String, translatedName: String?, appIsArabic: Boolean, builtInText: String?): String {
        val translation = translatedName?.trim()?.takeIf { it.isNotEmpty() }
        if (isArabic(name) == appIsArabic) return builtInText ?: name
        return translation ?: builtInText ?: name
    }

    fun localize(context: Context, name: String?): String {
        if (name == null) return ""
        val builtInText = resFor(name)?.let { context.getString(it) }
        return resolve(name, CategoryTranslations.current[name], context.isArabicLocale(), builtInText)
    }

    /** True when [query] matches [name] in English or in the app language. */
    fun matches(context: Context, name: String?, query: String): Boolean {
        if (query.isBlank() || name == null) return false
        return name.contains(query, ignoreCase = true) ||
            localize(context, name).contains(query, ignoreCase = true)
    }
}

private fun Context.isArabicLocale(): Boolean =
    resources.configuration.locales[0]?.language == "ar"

/** A category or subcategory name in the app language (built-in text or the user's translation). */
@Composable
fun localizedCategoryName(name: String?): String {
    if (name == null) return ""
    val translations by CategoryTranslations.lookup.collectAsState()
    val appIsArabic = LocalConfiguration.current.locales[0]?.language == "ar"
    val builtInText = CategoryNames.resFor(name)?.let { stringResource(it) }
    return CategoryNames.resolve(name, translations[name], appIsArabic, builtInText)
}

/** User translations (ADR-005), keyed by stored name ignoring case and outer spaces. */
class TranslationLookup internal constructor(private val byName: Map<String, String>) {
    operator fun get(name: String?): String? = name?.trim()?.lowercase()?.let { byName[it] }
}

/** App-wide cache of user translations, kept in sync with the database from [App]. */
object CategoryTranslations {
    private val state = MutableStateFlow(TranslationLookup(emptyMap()))
    val lookup: StateFlow<TranslationLookup> = state.asStateFlow()
    val current: TranslationLookup get() = state.value

    /** Pairs of (stored name, translated name); blank translations are ignored, first one wins. */
    fun build(pairs: List<Pair<String, String?>>): TranslationLookup {
        val byName = LinkedHashMap<String, String>()
        pairs.forEach { (name, translated) ->
            val text = translated?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
            byName.putIfAbsent(name.trim().lowercase(), text)
        }
        return TranslationLookup(byName)
    }

    fun update(pairs: List<Pair<String, String?>>) {
        state.value = build(pairs)
    }
}
