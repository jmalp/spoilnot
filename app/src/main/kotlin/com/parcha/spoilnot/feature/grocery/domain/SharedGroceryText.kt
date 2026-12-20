package com.parcha.spoilnot.feature.grocery.domain

/**
 * Parses shared plain text (from OS Share sheet or voice/URL quick-add) into grocery lines when it is not a recipe
 * URL: supports comma-separated ("milk, eggs, cilantro") and newline/bullet lists ("- 2 lb chicken\n- oat milk").
 */
object SharedGroceryText {
    private const val MAX_ITEMS = 25
    private val BULLET_PREFIX = Regex("^[\\s\\-*•·\\[\\]xX\\u2610\\u2611\\u2713]+")

    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return emptyList()
        }
        val lines = trimmed.split('\n', '\r')
            .flatMap { line ->
                // Split comma-separated single lines ("milk, eggs, bread") unless the comma looks like a decimal ("1,5 kg").
                line.split(Regex(""",(?!\d)"""))
            }
            .map { it.replace(BULLET_PREFIX, "").trim().take(GroceryRules.MAX_NAME_LENGTH) }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(MAX_ITEMS)
        return lines
    }
}
