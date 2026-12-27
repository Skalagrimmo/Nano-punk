package com.example

import android.os.Bundle
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.engine.AudioSynth
import com.example.engine.GameEngine
import com.example.engine.SoundType
import com.example.ui.GameScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.GenesisOnboarding
import com.example.engine.GenesisProgress

class MainActivity : ComponentActivity() {
    private val gameEngine by lazy {
        val prefs=getSharedPreferences("genesis_world_v1",MODE_PRIVATE)
        val progress=GenesisProgress(
            prefs.getStringSet("sources",emptySet())?.toSet() ?: emptySet(),
            prefs.getStringSet("journal",emptySet())?.toSet() ?: emptySet(),
            prefs.getString("checkpoint",null)
        )
        GameEngine(genesisMode=true,initialProgress=progress).also { engine ->
            engine.setGenesisProgressListener { p ->
                prefs.edit().putStringSet("sources",p.sources).putStringSet("journal",p.journal)
                    .putString("checkpoint",p.checkpoint).apply()
            }
        }
    }
    private var gameplayActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.ui.graphics.Color.Black
                ) {
                    var currentScreen by remember { mutableStateOf("onboarding") }
                    LaunchedEffect(currentScreen) {
                        gameplayActive = currentScreen == "game"
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (gameplayActive) controller.hide(WindowInsetsCompat.Type.systemBars())
                        else controller.show(WindowInsetsCompat.Type.systemBars())
                    }

                    Crossfade(targetState = currentScreen, label = "ScreenTransition") { screen ->
                        when (screen) {
                            "onboarding" -> GenesisOnboarding(
                                engine = gameEngine,
                                onStartGame = { currentScreen = "game" }
                            )
                            "game" -> GameScreen(
                                engine = gameEngine,
                                onBackToOnboarding = { currentScreen = "onboarding" }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AudioSynth.init(applicationContext)
        AudioSynth.startNanobotAmbientStaticGenerator { gameEngine.audioSignal }
    }

    override fun onStop() {
        AudioSynth.stop()
        super.onStop()
    }

    override fun onPause() {
        gameEngine.setMovementInput(0f, 0f)
        super.onPause()
    }

    // Support for physical keyboard and gamepad button events
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Only handle when game is active
        if (!gameplayActive || gameEngine.isPaused || gameEngine.activeTerminal != null || gameEngine.isGameOver || gameEngine.gameCompleted) {
            return super.onKeyDown(keyCode, event)
        }

        when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                gameEngine.movePlayer(forward = 1f, strafe = 0f)
                return true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                gameEngine.movePlayer(forward = -1f, strafe = 0f)
                return true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                gameEngine.movePlayer(forward = 0f, strafe = -1f)
                return true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                gameEngine.movePlayer(forward = 0f, strafe = 1f)
                return true
            }
            // Camera Look controls (Q/E for fast turning)
            KeyEvent.KEYCODE_Q -> {
                gameEngine.rotateCamera(deltaYaw = -25f, deltaPitch = 0f)
                return true
            }
            KeyEvent.KEYCODE_E -> {
                gameEngine.rotateCamera(deltaYaw = 25f, deltaPitch = 0f)
                return true
            }
            // Primary Gamepad button A / Spacebar: Interactive Node Overrides
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER -> {
                gameEngine.interactWithTarget()
                return true
            }
            // Gamepad Button X / Key F: Trigger radar sensor scanner sweep
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_R -> {
                gameEngine.triggerImpulse()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_F -> {
                AudioSynth.playSound(SoundType.SCANNER)
                gameEngine.recoverPlayerPosition()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    // Support for gamepad Analog Joysticks
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (!gameplayActive || gameEngine.isPaused || gameEngine.activeTerminal != null || gameEngine.isGameOver || gameEngine.gameCompleted) {
            return super.onGenericMotionEvent(event)
        }
        // Verify input source is a joystick
        if (event.source and InputDevice.SOURCE_CLASS_JOYSTICK == InputDevice.SOURCE_CLASS_JOYSTICK &&
            event.action == MotionEvent.ACTION_MOVE
        ) {
            // Left Stick: Moves player forward/strafe
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val y = event.getAxisValue(MotionEvent.AXIS_Y)
            gameEngine.setMovementInput(
                forward = if (Math.abs(y) > 0.15f) -y else 0f,
                strafe = if (Math.abs(x) > 0.15f) x else 0f
            )

            // Right Stick: Looks/Rotates Camera Yaw & Pitch
            val rx = event.getAxisValue(MotionEvent.AXIS_Z)
            val ry = event.getAxisValue(MotionEvent.AXIS_RZ)
            if (Math.abs(rx) > 0.15f || Math.abs(ry) > 0.15f) {
                gameEngine.rotateCamera(deltaYaw = rx * 30f, deltaPitch = -ry * 30f)
            }
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}
