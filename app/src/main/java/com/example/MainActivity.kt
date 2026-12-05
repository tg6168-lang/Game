package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.BattlefieldCanvas
import com.example.game.GameViewModel
import com.example.game.TacticalHudOverlay
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive fullscreen RTS experience while keeping safe inset handling
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            MyApplicationTheme {
                val gameViewModel: GameViewModel = viewModel()
                val hudState by gameViewModel.hudState.collectAsStateWithLifecycle()
                val snapshot by gameViewModel.snapshot.collectAsStateWithLifecycle()
                val cameraX by gameViewModel.cameraX.collectAsStateWithLifecycle()
                val cameraY by gameViewModel.cameraY.collectAsStateWithLifecycle()
                val zoom by gameViewModel.zoom.collectAsStateWithLifecycle()

                var viewportWidthPx by remember { mutableFloatStateOf(1280f) }
                var viewportHeightPx by remember { mutableFloatStateOf(720f) }

                Box(modifier = Modifier.fillMaxSize()) {
                    BattlefieldCanvas(
                        snapshot = snapshot,
                        cameraX = cameraX,
                        cameraY = cameraY,
                        zoom = zoom,
                        activeTool = hudState.activeTool,
                        pendingBuildType = hudState.pendingBuildType,
                        onViewportSizeChanged = { w, h ->
                            viewportWidthPx = w
                            viewportHeightPx = h
                            gameViewModel.updateViewportSize(w, h)
                        },
                        onTap = { sx, sy -> gameViewModel.handleMapTap(sx, sy) },
                        onBoxSelect = { sx1, sy1, sx2, sy2 -> gameViewModel.handleBoxSelection(sx1, sy1, sx2, sy2) },
                        onPanDelta = { dx, dy -> gameViewModel.panCameraByScreenDelta(dx, dy) },
                        onZoomFactor = { f -> gameViewModel.adjustZoom(f) },
                        resolvePlacementPreview = { wx, wy, type ->
                            gameViewModel.resolvePlacementPreview(wx, wy, type)
                        }
                    )

                    TacticalHudOverlay(
                        hud = hudState,
                        snapshot = snapshot,
                        cameraX = cameraX,
                        cameraY = cameraY,
                        zoom = zoom,
                        viewportWidthPx = viewportWidthPx,
                        viewportHeightPx = viewportHeightPx,
                        onMinimapNavigate = { wx, wy -> gameViewModel.centerCameraOn(wx, wy) },
                        onSelectBuildingType = { type -> gameViewModel.startBuildPlacement(type) },
                        onCancelBuildPlacement = { gameViewModel.cancelBuildPlacement() },
                        onQueueUnit = { unitType -> gameViewModel.queueFactoryUnit(unitType) },
                        onCancelLastQueued = { gameViewModel.cancelFactoryQueueLast() },
                        onToggleRepeat = { gameViewModel.toggleFactoryRepeat() },
                        onToggleTool = { tool -> gameViewModel.toggleTool(tool) },
                        onSelectCommander = { gameViewModel.selectCommander() },
                        onSelectAllArmy = { gameViewModel.selectAllArmy() },
                        onZoomIn = { gameViewModel.adjustZoom(1.18f) },
                        onZoomOut = { gameViewModel.adjustZoom(0.85f) },
                        onToggleSpeed = { gameViewModel.toggleSpeed() },
                        onToggleMute = { gameViewModel.toggleMute() },
                        onTogglePause = { gameViewModel.togglePause() },
                        onRestartMatch = { gameViewModel.startNewMatch() }
                    )
                }
            }
        }
    }
}
