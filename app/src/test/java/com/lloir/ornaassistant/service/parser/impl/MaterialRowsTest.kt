package com.lloir.ornaassistant.service.parser.impl

import org.junit.Assert.assertEquals
import org.junit.Test

class MaterialRowsTest {
    private val names = setOf("wood", "bone", "undead bone", "steel", "hardened steel")

    @Test fun readsSeparateAndInlineQuantities() {
        assertEquals(mapOf("wood" to 1234, "undead bone" to 5, "steel" to 0, "hardened steel" to 12),
            MaterialRows.extract(listOf("Materials", "Wood", "1,234", "Undead Bone: 5", "Steel", "0", "Hardened Steel x12"), names))
    }

    @Test fun ignoresUnknownQuantitiesAndSubstringNames() {
        assertEquals(emptyMap<String, Int>(),
            MaterialRows.extract(listOf("wooden sword: 80", "Bone", "unreadable", "steel"), names))
    }
}
