package com.videotagger.app.protection

/**
 * User-selectable PuryFi body-part categories. Each entry is one PuryFi channel, so the settings
 * match exactly what the model outputs (exposed and covered variants where PuryFi has them).
 * Face channels are not listed here: faces use the separate "face" toggle and face selector.
 */
object PuryFiCategories {
    data class Category(val label: String, val title: String)

    val ALL: List<Category> = listOf(
        Category("belly_exposed", "Belly · exposed"),
        Category("belly_covered", "Belly · covered"),
        Category("buttocks_exposed", "Buttocks · exposed"),
        Category("buttocks_covered", "Buttocks · covered"),
        Category("female_breast_exposed", "Female breast · exposed"),
        Category("female_breast_covered", "Female breast · covered"),
        Category("female_genitalia_exposed", "Female genitalia · exposed"),
        Category("female_genitalia_covered", "Female genitalia · covered"),
        Category("male_genitalia_exposed", "Male genitalia · exposed"),
        Category("male_genitalia_covered", "Male genitalia · covered"),
        Category("male_breast_exposed", "Male breast · exposed"),
        Category("male_breast_covered", "Male breast · covered"),
        Category("feet_exposed", "Feet · exposed"),
        Category("feet_covered", "Feet · covered"),
        Category("armpits_exposed", "Armpits · exposed"),
        Category("armpits_covered", "Armpits · covered"),
        Category("anus_exposed", "Anus · exposed"),
        Category("anus_covered", "Anus · covered")
    )

    /** Exposed (naked) variants, shown as their own group in settings. */
    val EXPOSED: List<Category> = ALL.filter { it.label.endsWith("_exposed") }

    /** Covered variants, shown as their own group in settings. */
    val COVERED: List<Category> = ALL.filter { it.label.endsWith("_covered") }

    /** Every body label, in settings order. This is the default selection. */
    val ALL_LABELS: Set<String> = ALL.map { it.label }.toSet()

    /** Stored default, matching the Room column default. Keep in sync with the migration SQL. */
    val DEFAULT_STORED: String = ALL.joinToString(",") { it.label }

    /** Parses the stored comma-separated list, dropping anything this build does not know. */
    fun parse(stored: String): Set<String> =
        stored.split(',').map { it.trim() }.filter { it in ALL_LABELS }.toSet()

    /** Formats labels in settings order so the stored value is stable. */
    fun format(labels: Set<String>): String =
        ALL.filter { it.label in labels }.joinToString(",") { it.label }
}
