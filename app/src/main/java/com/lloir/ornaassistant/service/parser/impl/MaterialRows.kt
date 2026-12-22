package com.lloir.ornaassistant.service.parser.impl

/** Strict matching: no substring names or guessed zero quantities. */
internal object MaterialRows {
    private val quantity = Regex("""(?i)^(?:x\s*)?(\d{1,3}(?:,\d{3})+|\d+)$""")
    private fun parseQuantity(text: String): Int? =
        quantity.matchEntire(text.trim())?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull()

    fun extract(rows: List<String>, names: Set<String>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val orderedNames = names.sortedByDescending { it.length }
        for ((index, raw) in rows.withIndex()) {
            val row = raw.trim().replace(Regex("""\s+"""), " ").lowercase(java.util.Locale.ROOT)
            for (name in orderedNames) {
                if (row == name) {
                    rows.getOrNull(index + 1)?.let(::parseQuantity)?.let { result[name] = it }
                    break
                }
                if (row.startsWith("$name:") || row.startsWith("$name ")) {
                    val suffix = row.removePrefix(name).trimStart(':', ' ')
                    val value = if (suffix.startsWith("(") && suffix.endsWith(")")) {
                        parseQuantity(suffix.substring(1, suffix.length - 1))
                    } else parseQuantity(suffix)
                    value?.let { result[name] = it }
                    break
                }
            }
        }
        return result
    }
}
