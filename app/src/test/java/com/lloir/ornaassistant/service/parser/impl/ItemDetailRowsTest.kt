package com.lloir.ornaassistant.service.parser.impl

import org.junit.Assert.*
import org.junit.Test

class ItemDetailRowsTest {
    @Test fun extractsOnlySelectedPanel() {
        // Synthetic data in the same layout as the supplied XML; no user data.
        val rows = listOf("Map", "Inventory", "Materials", "Famed Sample Spear", "Inventory",
            "sample_spear", "Famed Sample Spear", "Level 3", "Locked", "★ 8", "Description",
            "Stats", "HP: 0 (-5)Mana: 0 (-5)Att: 199 (-223)Mag: 0 (-3)Def: 40 (+37)Res: 30 (+27)Dex: 33 (+31)Ward: 8% (+8)",
            "Details", "Equip place", "Weapon", "Acquired", "Date", "Slots", "0/2", "Max: 3",
            "VIEW", "Ornate Other Weapon", "Level 8")
        val detail = ItemDetailRows.extract(rows)!!
        assertEquals("Famed Sample Spear", detail.name)
        assertEquals(3, detail.level)
        assertEquals(mapOf("HP" to 0, "Mana" to 0, "Att" to 199, "Mag" to 0,
            "Def" to 40, "Res" to 30, "Dex" to 33, "Ward" to 8), detail.attributes)
        assertFalse(detail.hasAdornments)
        assertTrue(ItemDetailRows.extract(rows.map { if (it == "0/2") "1/2" else it })!!.hasAdornments)
    }

    @Test fun rejectsEquipmentOverview() {
        val rows = listOf("Inventory", "Ornate Helmet", "Level 7", "HP: 100", "Def: 100",
            "Ornate Sword", "Level 8", "Att: 200")
        assertFalse(ItemDetailRows.hasDetailMarkers(rows))
        assertNull(ItemDetailRows.extract(rows))
    }
}
