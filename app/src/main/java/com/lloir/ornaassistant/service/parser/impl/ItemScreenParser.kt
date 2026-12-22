package com.lloir.ornaassistant.service.parser.impl

import com.lloir.ornaassistant.utils.PrivateLog as Log
import com.lloir.ornaassistant.utils.Diagnostics
import com.lloir.ornaassistant.domain.model.AssessmentResult
import com.lloir.ornaassistant.domain.model.ParsedScreen
import com.lloir.ornaassistant.domain.model.ScreenData
import com.lloir.ornaassistant.domain.repository.OrnaItemRepository
import com.lloir.ornaassistant.domain.usecase.AssessItemUseCase
import com.lloir.ornaassistant.service.parser.ScreenParser
import com.lloir.ornaassistant.utils.Constants
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.pow

@Singleton
class ItemScreenParser @Inject constructor(
    private val assessItemUseCase: AssessItemUseCase,
    private val ornaItemRepository: OrnaItemRepository
) : ScreenParser {

    private val parserScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // State for tracking current assessment
    private val _currentAssessment = MutableStateFlow<AssessmentResult?>(null)
    val currentAssessment: StateFlow<AssessmentResult?> = _currentAssessment.asStateFlow()

    private val _currentItemName = MutableStateFlow<String?>(null)
    val currentItemName: StateFlow<String?> = _currentItemName.asStateFlow()

    private val _currentItemLevel = MutableStateFlow<Int?>(null)
    val currentItemLevel: StateFlow<Int?> = _currentItemLevel.asStateFlow()

    private val _originalItemName = MutableStateFlow<String?>(null)

    // State for tracking adornment warnings
    private val _adornmentWarning = MutableStateFlow<AdornmentWarning?>(null)
    val adornmentWarning: StateFlow<AdornmentWarning?> = _adornmentWarning.asStateFlow()

    // Store adornment values for the current item
    private val adornmentValues = mutableMapOf<String, Int>()

    // Data class for adornment warnings
    data class AdornmentWarning(
        val slotsUsed: Int,
        val slotsTotal: Int,
        val visibleAdornments: Int
    )

    // Enhanced debouncing - track processing state
    private val isProcessing = AtomicBoolean(false)
    private val lastProcessedItem = AtomicReference<String?>(null)
    private var lastProcessedTime: Long = 0
    private val minProcessInterval = 1000L // Reduced to 1 second for faster response
    private var currentAssessmentJob: Job? = null

    // Cache recent assessments to avoid repeated API calls
    private val assessmentCache = mutableMapOf<String, CachedAssessment>()
    private val cacheExpiryMs = 60000L // 1 minute cache

    data class CachedAssessment(
        val result: AssessmentResult,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        fun isExpired(): Boolean = System.currentTimeMillis() - timestamp > 60000L
    }

    companion object {
        private const val TAG = "ItemScreenParser"

        // Invalid item names that should be filtered out
        private val INVALID_ITEM_NAMES = setOf(
            "gold", "orns", "exp", "experience", "level", "tier", "you are", "acquired",
            "drop", "new", "send to keep", "map", "character", "inventory", "codex",
            "runeshop", "options", "gauntlet", "party", "arena", "knights of inferno",
            "earthen legion", "frozenguard", "wayvessel", "notifications", "inbox",
            "vagrant beasts", "daily login", "news", "settings", "profile", "mail",
            "messages", "friends", "guild", "kingdom", "chat", "world", "help",
            "tutorial", "guide", "shop", "store", "buy", "sell", "trade", "market",
            "items", "equipment", "weapons", "armor", "accessories", "consumables",
            "materials", "keys", "misc", "followers", "pets", "mounts", "stats",
            "achievements", "quests", "events", "leaderboards", "rankings", "pvp",
            "raids", "dungeons", "bosses", "monsters", "npcs", "locations", "areas",
            "regions", "territories", "towns", "cities", "kingdoms", "guilds",
            "alliances", "wars", "battles", "competitions", "tournaments", "seasons",
            "rewards", "prizes", "loot", "drops", "finds", "discoveries", "treasures"
        )

        // UI element patterns to exclude
        private val UI_ELEMENT_PATTERNS = listOf(
            Regex("^\\d+$"), // Pure numbers
            Regex("^\\d+[km]$"), // Numbers with k/m suffix
            Regex("^[a-zA-Z]$"), // Single letters
            Regex("^.{1,2}$"), // Very short strings
            Regex("^[^a-zA-Z]+$"), // No letters at all
            Regex(".*[_]{2,}.*"), // Multiple underscores
            Regex("^(Level|Tier|★|\\+|-).*"), // Starts with level/tier indicators
            Regex(".*\\d{2,}.*"), // Contains multiple consecutive digits
            Regex("^(\\+\\d+|\\-\\d+)"), // Starts with +/- numbers
            Regex(".*%.*"), // Contains percentage
        )

        // Common UI elements/sections to skip
        private val UI_SECTIONS = setOf(
            "adornments", "stats", "attributes", "requirements", "effects", "abilities",
            "description", "lore", "flavor", "text", "details", "info", "information",
            "properties", "characteristics", "features", "bonuses", "penalties",
            "modifiers", "enhancements", "augmentations", "improvements", "upgrades"
        )
    }

    override suspend fun parseScreen(parsedScreen: ParsedScreen) {
        try {
            val detail = ItemDetailRows.extract(parsedScreen.data.map { it.text })
            val itemName = detail?.let { processItemName(it.name) }
            if (detail == null || itemName == null) {
                Diagnostics.record(Diagnostics.Event.ITEM_INVALID)
                clearCurrentAssessment()
                return
            }
            val level = detail.level
            val attributes = detail.attributes
            val originalItemName = detail.name
            _currentItemLevel.value = level
            adornmentValues.clear()
            _adornmentWarning.value = null
            if (detail.hasAdornments) {
                // Without the complete adornment stats, quality cannot be derived reliably.
                clearCurrentAssessment()
                _currentItemName.value = itemName
                _currentAssessment.value = AssessmentResult(0.0, emptyMap(), emptyList())
                Diagnostics.record(Diagnostics.Event.ITEM_UNAVAILABLE)
                return
            }

            // Check if this is a new item or we should skip processing
            if (!shouldProcessItem(itemName)) {
                return
            }

            // Update current item name immediately for overlay
            _currentItemName.value = itemName
            _originalItemName.value = originalItemName

            // Check cache first
            val cacheKey = createCacheKey(originalItemName, level, attributes)
            val cachedResult = assessmentCache[cacheKey]
            if (cachedResult != null && !cachedResult.isExpired()) {
                Log.d(TAG, "Using cached assessment for: $itemName")
                _currentAssessment.value = cachedResult.result
                return
            }

            // Mark as processing and start assessment
            if (isProcessing.compareAndSet(false, true)) {
                startAssessment(itemName, level, attributes, cacheKey)
            } else {
                Log.d(TAG, "Already processing, skipping: $itemName")
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error parsing item screen", e)
        }
    }

    private fun shouldProcessItem(itemName: String): Boolean {
        val currentTime = System.currentTimeMillis()
        val lastItem = lastProcessedItem.get()

        return when {
            // Always process if it's a different item
            lastItem != itemName -> {
                lastProcessedItem.set(itemName)
                lastProcessedTime = currentTime
                true
            }
            // Skip if same item and within cooldown
            (currentTime - lastProcessedTime) < minProcessInterval -> {
                Log.d(TAG, "Skipping duplicate processing of: $itemName (cooldown)")
                false
            }
            // Process if enough time has passed
            else -> {
                lastProcessedTime = currentTime
                true
            }
        }
    }

    private fun startAssessment(itemName: String, level: Int, attributes: Map<String, Int>, cacheKey: String) {
        // Cancel any existing assessment job
        currentAssessmentJob?.cancel()

        currentAssessmentJob = parserScope.launch {
            try {
                Log.d(TAG, "Starting assessment for: $itemName (level $level)")

                // Use the stored original item name if available
                val originalItemName = _originalItemName.value ?: itemName

                // Extract adornment values from the screen data
                val adornmentValues = extractAdornmentValues(attributes)

                val result = assessItemUseCase(
                    itemName = itemName,
                    level = level,
                    attributes = attributes,
                    originalItemName = originalItemName,
                    adornmentValues = adornmentValues
                )

                // Cache the result
                assessmentCache[cacheKey] = CachedAssessment(result)
                cleanupExpiredCache()

                // Update state
                _currentAssessment.value = result
                Diagnostics.record(if (result.stats.isEmpty() || result.quality <= 0.0) Diagnostics.Event.ITEM_UNAVAILABLE else Diagnostics.Event.ITEM_ASSESSED)

                Log.d(TAG, "Assessment completed for: $itemName, quality: ${result.quality}")

            } catch (e: CancellationException) {
                Log.d(TAG, "Assessment cancelled for: $itemName")
            } catch (e: Exception) {
                Diagnostics.record(Diagnostics.Event.ITEM_ERROR)
                _currentAssessment.value = null
            } finally {
                isProcessing.set(false)
            }
        }
    }

    private fun createCacheKey(itemName: String, level: Int, attributes: Map<String, Int>): String {
        val sortedAttributes = attributes.toSortedMap().toString()
        return "$itemName|$level|$sortedAttributes"
    }

    private fun cleanupExpiredCache() {
        val iterator = assessmentCache.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.isExpired()) {
                iterator.remove()
            }
        }
    }

    // Clear current assessment (called when screen changes)
    fun clearCurrentAssessment() {
        Log.d(TAG, "Clearing current assessment")
        currentAssessmentJob?.cancel()
        _currentAssessment.value = null
        _currentItemName.value = null
        _currentItemLevel.value = null
        _originalItemName.value = null
        _adornmentWarning.value = null
        lastProcessedItem.set(null)
        isProcessing.set(false)
    }

    private fun processItemName(rawName: String): String? {
        var processedName = rawName.trim()

        // Remove quality prefixes
        Constants.ITEM_QUALITY_PREFIXES.forEach { prefix ->
            if (processedName.startsWith(prefix, ignoreCase = true)) {
                processedName = processedName.removePrefix(prefix).trim()
            }
        }

        // Remove enchantment prefixes
        Constants.ENCHANTMENT_PREFIXES.forEach { prefix ->
            val capitalizedPrefix = prefix.replaceFirstChar { it.uppercase() }
            if (processedName.startsWith(capitalizedPrefix)) {
                processedName = processedName.removePrefix("$capitalizedPrefix ").trim()
            }
        }

        // Final validation
        if (processedName.isBlank() || processedName.length < 3) {
            Log.w(TAG, "Processed name too short: '$processedName' from '$rawName'")
            return null
        }

        // Check against banned names one more time
        if (INVALID_ITEM_NAMES.any { banned ->
                processedName.equals(banned, ignoreCase = true)
            }) {
            Log.w(TAG, "Processed name contains banned term: '$processedName'")
            return null
        }

        Log.d(TAG, "Extracted item name: '$processedName' from original: '$rawName'")
        return processedName
    }

    private suspend fun extractAdornmentValues(attributes: Map<String, Int>): Map<String, Int> {
        val result = adornmentValues.toMutableMap()

        // Check if we have adornments but are missing some key stats
        if (adornmentValues.isNotEmpty()) {
            // Get the item from repository to check base stats
            val itemName = _currentItemName.value ?: return result
            val level = _currentItemLevel.value ?: return result

            // Try to find the item in the database
            try {
                val foundItem = ornaItemRepository.searchItems(itemName)
                    .firstOrNull { it.name.equals(itemName, ignoreCase = true) }

                if (foundItem != null) {
                    // For each stat that might have adornments but isn't in our map
                    val statsToCheck = listOf("HP", "Ward")
                    for (statName in statsToCheck) {
                        if (!result.containsKey(statName) && attributes.containsKey(statName)) {
                            val actualValue = attributes[statName] ?: continue
                            val baseStat = when (statName) {
                                "HP" -> foundItem.stats.hp
                                "Ward" -> foundItem.stats.ward
                                else -> 0
                            }

                            if (baseStat > 0) {
                                // Calculate what this stat should be at the current level
                                val growthRate = if (foundItem.isBossItem) 0.125 else 0.10
                                val levelMultiplier = (1.0 + growthRate).pow((level - 1).toDouble())
                                val expectedAtLevel = (baseStat * levelMultiplier).toInt()

                                // If actual is significantly higher than expected, assume the difference is from adornments
                                if (actualValue > expectedAtLevel * 1.5) {
                                    val estimatedAdornment = actualValue - expectedAtLevel
                                    result[statName] = estimatedAdornment
                                    Log.d(TAG, "Estimated adornment for $statName: $estimatedAdornment")
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error estimating adornment values", e)
            }
        }

        return result
    }

}
