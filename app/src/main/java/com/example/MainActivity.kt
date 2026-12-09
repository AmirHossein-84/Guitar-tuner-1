package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.StudioDestination
import com.example.ui.components.StudioFloatingNavDock
import com.example.ui.screens.SelectTuningScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TunerScreen
import com.example.ui.theme.AureaTuneTheme
import com.example.ui.theme.StudioColors
import com.example.viewmodel.TunerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            AureaTuneTheme {
                AureaTuneApp()
            }
        }
    }
}

@Composable
fun AureaTuneApp(
    viewModel: TunerViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(StudioDestination.TUNE) }

    // Runtime RECORD_AUDIO permission flow
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.updateMicPermission(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.updateMicPermission(granted)
    }

    // Automatically pause/release AudioRecord when backgrounded and resume when foregrounded
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    viewModel.updateMicPermission(granted)
                    viewModel.onHostResumed()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.onHostPaused()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onHostPaused()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.ObsidianBase)
    ) {
        Crossfade(
            targetState = currentDestination,
            animationSpec = tween(durationMillis = 190),
            label = "studio_screen_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { destination ->
            when (destination) {
                StudioDestination.TUNE -> {
                    TunerScreen(
                        state = uiState,
                        onOpenSelectTuning = { currentDestination = StudioDestination.TUNINGS },
                        onToggleAutoMode = viewModel::setAutoMode,
                        onStringButtonTapped = viewModel::onStringButtonTapped,
                        onRequestMicPermission = {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onEnableDemoMode = { viewModel.setDemoModeEnabled(true) },
                        onDisableDemoMode = { viewModel.setDemoModeEnabled(false) }
                    )
                }

                StudioDestination.TUNINGS -> {
                    SelectTuningScreen(
                        state = uiState,
                        onBack = { currentDestination = StudioDestination.TUNE },
                        onSelectPreset = viewModel::selectPreset,
                        onSelectHeadstockStyle = viewModel::setHeadstockStyle,
                        onCreateCustomTuning = viewModel::saveAndApplyCustomTuning,
                        onDeleteCustomTuning = viewModel::deleteCustomTuning,
                        onPreviewNote = viewModel::previewNote
                    )
                }

                StudioDestination.SETTINGS -> {
                    SettingsScreen(
                        state = uiState,
                        onBack = { currentDestination = StudioDestination.TUNE },
                        onA4CalibrationChange = viewModel::setA4Calibration,
                        onWoodFinishChange = viewModel::setWoodFinish,
                        onLeftHandedChange = viewModel::setLeftHanded,
                        onNoteNamingChange = viewModel::setNoteNamingMode,
                        onChimeChange = viewModel::setInTuneChimeEnabled,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onDemoModeChange = viewModel::setDemoModeEnabled
                    )
                }
            }
        }

        // Custom floating glass pill navigation dock (3 items: Tune, Tunings, Settings)
        StudioFloatingNavDock(
            selected = currentDestination,
            onSelect = { currentDestination = it },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
