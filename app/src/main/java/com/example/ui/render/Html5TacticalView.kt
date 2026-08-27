package com.example.ui.render

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.audio.AudioSynth
import com.example.audio.SoundType
import com.example.engine.GameEngine

@Composable
fun Html5TacticalView(
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
                addJavascriptInterface(object {
                    @android.webkit.JavascriptInterface
                    fun getPlayerX(): Float = engine.camera.x
                    @android.webkit.JavascriptInterface
                    fun getPlayerZ(): Float = engine.camera.z
                    @android.webkit.JavascriptInterface
                    fun getPlayerYaw(): Float = engine.camera.yaw
                    @android.webkit.JavascriptInterface
                    fun getFloorIndex(): Int = engine.currentFloorIndex
                    @android.webkit.JavascriptInterface
                    fun getWillpower(): Int = engine.willpower
                    @android.webkit.JavascriptInterface
                    fun getStealthMeter(): Float = engine.stealthDetectionMeter
                    @android.webkit.JavascriptInterface
                    fun isDetected(): Boolean = engine.isDetected
                    @android.webkit.JavascriptInterface
                    fun isDashing(): Boolean = engine.isDashing
                    @android.webkit.JavascriptInterface
                    fun getPlayerVelocity(): Float = engine.movementVelocity
                    @android.webkit.JavascriptInterface
                    fun isRecoveryActive(): Boolean = engine.isRecoveryActive
                    @android.webkit.JavascriptInterface
                    fun getRecoverySecondsLeft(): Float = engine.recoverySecondsLeft
                    @android.webkit.JavascriptInterface
                    fun isInDroneZone(): Boolean = engine.isInDroneDetectionZone()
                    @android.webkit.JavascriptInterface
                    fun getEntitiesJson(): String {
                        val sb = StringBuilder()
                        sb.append("[")
                        engine.level.entities.forEachIndexed { idx, ent ->
                            if (idx > 0) sb.append(",")
                            sb.append("{")
                            sb.append("\"id\":\"" + ent.id + "\",")
                            sb.append("\"type\":\"" + ent.type.name + "\",")
                            sb.append("\"x\":" + ent.position.x + ",")
                            sb.append("\"y\":" + ent.position.y + ",")
                            sb.append("\"z\":" + ent.position.z + ",")
                            sb.append("\"range\":" + ent.range + ",")
                            sb.append("\"active\":" + ent.active + ",")
                            sb.append("\"isAlert\":" + ent.isAlert + ",")
                            sb.append("\"name\":\"" + ent.name.replace("\"", "\\\"") + "\"")
                            sb.append("}")
                        }
                        sb.append("]")
                        return sb.toString()
                    }
                    @android.webkit.JavascriptInterface
                    fun triggerLure(x: Float, z: Float) {
                        engine.triggerMenuHaptic(0.9f)
                        AudioSynth.playSound(SoundType.SCANNER)
                        engine.terminalUnlockedMessage = "DECOY ACTIVE AT: " + String.format("%.1f", x) + ", " + String.format("%.1f", z)
                    }
                }, "AndroidInterface")

                val htmlContent = """
                <!DOCTYPE html>
                <html>
                <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no">
                <style>
                    @keyframes monitor-flicker {
                        0% { opacity: 0.985; }
                        50% { opacity: 1.0; }
                        100% { opacity: 0.99; }
                    }
                    body {
                        margin: 0;
                        padding: 0;
                        background-color: #020905;
                        color: #00ff66;
                        font-family: 'Courier New', Courier, monospace;
                        overflow: hidden;
                        user-select: none;
                        -webkit-user-select: none;
                        animation: monitor-flicker 0.25s infinite;
                    }
                    #canvas {
                        display: block;
                        width: 100vw;
                        height: 100vh;
                        box-sizing: border-box;
                    }
                    .hud-title {
                        position: absolute;
                        top: 8px;
                        left: 12px;
                        font-size: 11px;
                        font-weight: bold;
                        color: #00e5ff;
                        text-shadow: 0 0 4px #00e5ff;
                        pointer-events: none;
                    }
                </style>
                </head>
                <body>
                <div class="hud-title">◆ SYNAPSE TACTICAL OVERVIEW (HTML5/CANVAS)</div>
                <canvas id="canvas"></canvas>
                <script>
                    const canvas = document.getElementById('canvas');
                    const ctx = canvas.getContext('2d');
                    function resize() {
                        canvas.width = window.innerWidth;
                        canvas.height = window.innerHeight;
                    }
                    window.addEventListener('resize', resize);
                    resize();

                    function render() {
                        ctx.fillStyle = '#020905';
                        ctx.fillRect(0, 0, canvas.width, canvas.height);

                        const cx = canvas.width / 2;
                        const cy = canvas.height / 2;
                        const scale = 14;

                        // Grid
                        ctx.strokeStyle = 'rgba(0, 255, 102, 0.08)';
                        ctx.lineWidth = 1;
                        for (let x = 0; x < canvas.width; x += 30) {
                            ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, canvas.height); ctx.stroke();
                        }
                        for (let y = 0; y < canvas.height; y += 30) {
                            ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(canvas.width, y); ctx.stroke();
                        }

                        let px = 0, pz = 0, pyaw = 0;
                        if (window.AndroidInterface) {
                            px = window.AndroidInterface.getPlayerX();
                            pz = window.AndroidInterface.getPlayerZ();
                            pyaw = window.AndroidInterface.getPlayerYaw();
                        }

                        // Player
                        ctx.save();
                        ctx.translate(cx, cy);
                        ctx.rotate(pyaw);
                        ctx.strokeStyle = '#00ff66';
                        ctx.fillStyle = 'rgba(0, 255, 102, 0.3)';
                        ctx.lineWidth = 2;
                        ctx.beginPath();
                        ctx.moveTo(0, -12);
                        ctx.lineTo(-8, 8);
                        ctx.lineTo(8, 8);
                        ctx.closePath();
                        ctx.fill();
                        ctx.stroke();
                        ctx.restore();

                        // Entities
                        if (window.AndroidInterface) {
                            try {
                                const ents = JSON.parse(window.AndroidInterface.getEntitiesJson());
                                ents.forEach(e => {
                                    if (!e.active) return;
                                    const ex = cx + (e.x - px) * scale;
                                    const ey = cy + (e.z - pz) * scale;
                                    if (ex < -20 || ex > canvas.width + 20 || ey < -20 || ey > canvas.height + 20) return;

                                    if (e.type === 'DRONE') {
                                        ctx.strokeStyle = e.isAlert ? '#ff2244' : '#ff00ff';
                                        ctx.strokeRect(ex - 6, ey - 6, 12, 12);
                                    } else if (e.type === 'TERMINAL') {
                                        ctx.strokeStyle = '#ff9900';
                                        ctx.beginPath(); ctx.arc(ex, ey, 7, 0, Math.PI * 2); ctx.stroke();
                                    } else {
                                        ctx.strokeStyle = '#00e5ff';
                                        ctx.strokeRect(ex - 5, ey - 5, 10, 10);
                                    }
                                });
                            } catch (err) {}
                        }

                        requestAnimationFrame(render);
                    }
                    requestAnimationFrame(render);
                </script>
                </body>
                </html>
                """.trimIndent()

                loadDataWithBaseURL("https://game.local", htmlContent, "text/html", "UTF-8", null)
            }
        },
        modifier = modifier.fillMaxSize()
    )
}
