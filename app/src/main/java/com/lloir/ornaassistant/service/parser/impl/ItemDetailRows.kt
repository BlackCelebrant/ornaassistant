package com.lloir.ornaassistant.service.parser.impl

/** The selected item panel has its own Stats and Details sections, unlike the equipment grid. */
internal object ItemDetailRows {
    data class Detail(val name: String, val level: Int, val attributes: Map<String, Int>, val hasAdornments: Boolean)
    private val levelPattern = Regex("""(?i)^level\s+(\d+)$""")
    private val statPattern = Regex("""(HP|Mana|Att|Mag|Def|Res|Dex|Crit|Ward):\s*(-?\d[\d,]*)""", RegexOption.IGNORE_CASE)
    private val slotsPattern = Regex("""^(\d+)\s*/\s*(\d+)$""")

    fun hasDetailMarkers(rows: List<String>): Boolean {
        val stats = rows.indexOfFirst { it.trim().equals("Stats", true) }
        val details = rows.indexOfFirst { it.trim().equals("Details", true) }
        return stats >= 0 && details > stats && rows.drop(details + 1).any { it.trim().equals("Acquired", true) }
    }

    fun extract(rows: List<String>): Detail? {
        if (!hasDetailMarkers(rows)) return null
        val stats = rows.indexOfFirst { it.trim().equals("Stats", true) }
        val details = rows.indexOfFirst { it.trim().equals("Details", true) }
        val levelIndex = (stats - 1 downTo 1).firstOrNull { levelPattern.matches(rows[it].trim()) } ?: return null
        val level = levelPattern.matchEntire(rows[levelIndex].trim())?.groupValues?.get(1)?.toIntOrNull() ?: return null
        val name = rows[levelIndex - 1].trim()
        if (name.isBlank() || level !in 1..13) return null
        val attributes = mutableMapOf<String, Int>()
        for (row in rows.subList(stats + 1, details)) {
            for (match in statPattern.findAll(row.replace('−', '-'))) {
                val nameKey = match.groupValues[1].lowercase(java.util.Locale.ROOT)
                val key = if (nameKey == "hp") "HP" else nameKey.replaceFirstChar { it.uppercase() }
                val value = match.groupValues[2].replace(",", "").toIntOrNull() ?: continue
                attributes[key] = value
            }
        }
        if (attributes.isEmpty()) return null
        val slots = rows.indexOfFirst { it.trim().equals("Slots", true) }
        val used = if (slots > details) rows.getOrNull(slots + 1)?.trim()?.let { slotsPattern.matchEntire(it) }?.groupValues?.get(1)?.toIntOrNull() else null
        return Detail(name, level, attributes, used?.let { it > 0 } ?: false)
    }
}
