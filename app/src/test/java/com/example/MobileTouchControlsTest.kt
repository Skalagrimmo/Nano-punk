package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.ui.components.MobileTouchControls
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-port")
class MobileTouchControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun moveAndLookWithTwoFingersThenRelease() {
        val engine = GameEngine()
        compose.setContent {
            MyApplicationTheme {
                Box(Modifier.fillMaxSize()) {
                    MobileTouchControls(engine, {}, {}, {}, {})
                }
            }
        }
        compose.runOnIdle {
            engine.level.entities.filter { it.type == EntityType.DRONE }.forEach { it.active = false }
        }
        val stick = compose.onNodeWithTag("move_stick").fetchSemanticsNode().boundsInRoot
        val look = compose.onNodeWithTag("look_pad").fetchSemanticsNode().boundsInRoot
        val startZ = engine.camera.z
        val lookStart = look.center
        compose.onRoot().performTouchInput {
            down(0, stick.center - Offset(0f, stick.height * 0.31f))
            down(1, lookStart)
            moveTo(1, lookStart + Offset(look.width * 0.14f, -look.height * 0.08f))
        }
        compose.runOnIdle {
            assertTrue("Horizontal swipe must rotate camera right", engine.camera.yaw > 0.05f)
            assertTrue("Vertical swipe must look up", engine.camera.pitch > 0.05f)
            engine.updateTicks()
            assertTrue("Left stick must still be active during look", engine.camera.z > startZ)
        }
        compose.onRoot().performTouchInput {
            up(1)
            up(0)
        }
        compose.runOnIdle {
            val x = engine.camera.x
            val z = engine.camera.z
            engine.updateTicks()
            assertEquals(x, engine.camera.x, 0.001f)
            assertEquals(z, engine.camera.z, 0.001f)
        }
    }
}
