package com.lloir.ornaassistant.presentation.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.OnBackPressedCallback
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.enableEdgeToEdge
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.lloir.ornaassistant.domain.model.ThemeMode
import com.lloir.ornaassistant.domain.model.ThemeType
import com.lloir.ornaassistant.domain.repository.SettingsRepository
import com.lloir.ornaassistant.presentation.theme.OrnaAssistantTheme
import com.lloir.ornaassistant.presentation.viewmodel.AccessibilityServiceViewModel
import com.lloir.ornaassistant.presentation.viewmodel.PermissionStatus
import com.lloir.ornaassistant.service.overlay.OverlayManager
import com.lloir.ornaassistant.utils.AccessibilityUtils
import com.lloir.ornaassistant.utils.DatabaseDownloadManager
import com.lloir.ornaassistant.utils.PermissionHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun AccessibilityDisclosureDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Dialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "ACCESSIBILITY PERMISSION REQUIRED",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Orna Assistant needs accessibility permission to provide the following features:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(12.dp))

                val features = listOf(
                    "• Monitor game screen content to track dungeon runs and battles",
                    "• Display helpful overlays with dungeon statistics and progress",
                    "• Track wayvessel sessions and party notifications",
                    "• Provide item assessment and quality analysis",
                    "• Show real-time battle and loot information"
                )

                features.forEach { feature ->
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "DATA USAGE & PRIVACY:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                val privacyItems = listOf(
                    "• Game data is stored locally on your device",
                    "• Item assessment uses the bundled offline database",
                    "• No internet permission; accessibility data stays on this device",
                    "• Only Orna game content is monitored when active",
                    "• You can disable this permission at any time in Settings"
                )

                privacyItems.forEach { item ->
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "By continuing, you consent to this use of accessibility services for enhancing your Orna gameplay experience.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Decline")
                    }

                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Accept & Continue")
                    }
                }
            }
        }
    }
}

@AndroidEntryPoint
class MainActivity : BaseActivity() {

    @Inject
    lateinit var overlayManager: OverlayManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var databaseDownloadManager: DatabaseDownloadManager

    // State for showing accessibility disclosure dialog
    private var showAccessibilityDisclosure by mutableStateOf(false)

    private val accessibilityEnabled = MutableStateFlow(false)
    private val overlayEnabled = MutableStateFlow(false)

    private companion object {
        private const val TAG = "MainActivity"
        private const val PERMISSION_CHECK_DELAY = 1000L
        private const val PREF_ACCESSIBILITY_DISCLOSURE_ACCEPTED = "accessibility_disclosure_accepted"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "MainActivity created")

        // Enable edge-to-edge for proper Android 15+ compatibility
        enableEdgeToEdge()

        // Android 16 predictive back support
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Handle back navigation properly for Android 16
                    finishAndRemoveTask()
                }
            }
            onBackPressedDispatcher.addCallback(this, callback)
        }

        // Handle adaptive layouts for large screens (Android 16)
        if (Build.VERSION.SDK_INT >= 35) {
            // Ensure proper window insets handling for adaptive layouts
            window.decorView.setOnApplyWindowInsetsListener { view, insets ->
                view.onApplyWindowInsets(insets)
            }
        }

        // Observe settings changes to update accessibility features
        lifecycleScope.launch {
            settingsRepository.getSettingsFlow().collect { settings ->
                // TTS functionality has been removed as per requirements
            }
        }

        setContent {
            val appSettings by settingsRepository.getSettingsFlow().collectAsState(initial = null)

            // Determine theme mode based on settings
            val darkTheme = when (appSettings?.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                null -> isSystemInDarkTheme() // Default to system theme if settings not loaded yet
            }

            // Use dynamic colors if enabled in settings (and available on device)
            val dynamicColors = appSettings?.useDynamicColors ?: true

            // Get accessibility settings
            val useLargerFontSize = appSettings?.useLargerFontSize ?: false
            val fontScaleLevel = appSettings?.fontScaleLevel ?: com.lloir.ornaassistant.domain.model.FontScaleLevel.MEDIUM
            val useHighContrastMode = appSettings?.useHighContrastMode ?: false
            // TTS has been removed as per requirements
            // Motion animations have been removed as per requirements

            // Get color blindness settings
            val colorBlindnessType = appSettings?.colorBlindnessType ?: com.lloir.ornaassistant.domain.model.ColorBlindnessType.NONE
            val useColorBlindnessSimulation = appSettings?.useColorBlindnessSimulation ?: false
            val usePatternSupplements = appSettings?.usePatternSupplements ?: false

            // Get keyboard navigation settings
            val enableKeyboardNavigation = appSettings?.enableKeyboardNavigation ?: false
            val enableKeyboardShortcuts = appSettings?.enableKeyboardShortcuts ?: false
            val enhanceFocusIndicators = appSettings?.enhanceFocusIndicators ?: false

            // Get dark mode settings
            val useAmoledDarkMode = appSettings?.useAmoledDarkMode ?: false
            val enhancedDarkModeContrast = appSettings?.enhancedDarkModeContrast ?: false

            OrnaAssistantTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColors,
                useLargerFontSize = useLargerFontSize,
                fontScaleLevel = fontScaleLevel,
                useHighContrastMode = useHighContrastMode,
                useAmoledDarkMode = useAmoledDarkMode,
                enhancedDarkModeContrast = enhancedDarkModeContrast,
                colorBlindnessType = colorBlindnessType,
                useColorBlindnessSimulation = useColorBlindnessSimulation,
                usePatternSupplements = usePatternSupplements,
                enableKeyboardNavigation = enableKeyboardNavigation,
                enableKeyboardShortcuts = enableKeyboardShortcuts,
                enhanceFocusIndicators = enhanceFocusIndicators,
                themeType = appSettings?.selectedTheme ?: ThemeType.DEFAULT
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    val serviceViewModel: AccessibilityServiceViewModel = hiltViewModel()

                    LaunchedEffect(Unit) {
                        Log.d(TAG, "Starting initial permission check")
                        checkAndUpdatePermissions()

                        // Check if we need to prompt for database download
                        if (DatabaseDownloadManager.shouldPromptForDownload) {
                            Log.d(TAG, "Database download needed, showing prompt")
                            databaseDownloadManager.promptForDatabaseDownload(this@MainActivity)
                        }

                    }

                    // Show accessibility disclosure dialog when needed
                    if (showAccessibilityDisclosure) {
                        AccessibilityDisclosureDialog(
                            onAccept = {
                                handleAccessibilityDisclosureAccepted()
                            },
                            onDecline = {
                                showAccessibilityDisclosure = false
                                Log.d(TAG, "User declined accessibility disclosure")
                            }
                        )
                    }

                    OrnaAssistantApp(
                        navController = navController,

                        onRequestAccessibilityPermission = { requestAccessibilityPermissionWithDisclosure() }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "MainActivity resumed, checking permissions")

        lifecycleScope.launch {
            // Add delay to ensure any permission changes are reflected
            delay(PERMISSION_CHECK_DELAY)
            checkAndUpdatePermissions()

            // Check if we need to prompt for database download
            if (DatabaseDownloadManager.shouldPromptForDownload) {
                Log.d(TAG, "Database download needed on resume, showing prompt")
                databaseDownloadManager.promptForDatabaseDownload(this@MainActivity)
            }
        }
    }

    override fun onDestroy() {
        Log.d(TAG, "MainActivity destroyed")
        super.onDestroy()
    }

    private fun checkAndUpdatePermissions() {
        lifecycleScope.launch {
            try {
                val hasOverlayPermission = PermissionHelper.hasOverlayPermission(this@MainActivity)
                val hasAccessibilityPermission = PermissionHelper.isAccessibilityServiceEnabled(this@MainActivity)

                Log.d(TAG, "Permission status - Overlay: $hasOverlayPermission, Accessibility: $hasAccessibilityPermission")

                // Update state flows for UI
                accessibilityEnabled.value = hasAccessibilityPermission
                overlayEnabled.value = hasOverlayPermission

                // Initialize overlay manager if overlay permission is granted
                if (hasOverlayPermission) {
                        try {
                            Log.d(TAG, "Overlay permission granted, initializing overlay manager")
                            overlayManager.initialize()
                        } catch (e: Exception) {
                            Log.e(TAG, "Error initializing overlay manager", e)
                        }
                } else {
                    Log.w(TAG, "Overlay permission not granted")
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error checking permissions", e)
            }
        }
    }

    private fun requestAccessibilityPermissionWithDisclosure() {
        try {
            if (hasUserAcceptedDisclosure()) {
                // User has already accepted disclosure, go directly to settings
                Log.d(TAG, "User previously accepted disclosure, opening accessibility settings")
                openAccessibilitySettings()
            } else {
                // Show disclosure first
                Log.d(TAG, "Showing accessibility disclosure dialog")
                showAccessibilityDisclosure = true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting accessibility permission", e)
        }
    }

    private fun handleAccessibilityDisclosureAccepted() {
        try {
            Log.d(TAG, "User accepted accessibility disclosure")

            // Save acceptance to preferences
            saveDisclosureAcceptance()

            // Hide dialog
            showAccessibilityDisclosure = false

            // Open accessibility settings
            openAccessibilitySettings()

        } catch (e: Exception) {
            Log.e(TAG, "Error handling disclosure acceptance", e)
        }
    }

    private fun openAccessibilitySettings() {
        try {
            Log.d(TAG, "Opening accessibility settings")
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error opening accessibility settings", e)
        }
    }

    private fun hasUserAcceptedDisclosure(): Boolean {
        return getSharedPreferences("orna_assistant_prefs", MODE_PRIVATE)
            .getBoolean(PREF_ACCESSIBILITY_DISCLOSURE_ACCEPTED, false)
    }

    private fun saveDisclosureAcceptance() {
        getSharedPreferences("orna_assistant_prefs", MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_ACCESSIBILITY_DISCLOSURE_ACCEPTED, true)
            .apply()
    }

}
