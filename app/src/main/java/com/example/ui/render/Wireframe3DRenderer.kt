package com.example.ui.render

import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.example.engine.Camera
import com.example.engine.EntityType
import com.example.engine.GameEngine
import com.example.engine.Point2D
import com.example.engine.ShiftGateField
import com.example.engine.Vector3D
import com.example.ui.CyberAmber
import com.example.ui.CyberCyan
import com.example.ui.CyberGreen
import com.example.ui.CyberMagenta
import com.example.ui.CyberRed
import com.example.ui.ScreenGrid
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance, zero-allocation 3D Wireframe Graphics Renderer.
 */
object Wireframe3DRenderer {

    /** A thin directional interference wave, oriented to the shot rather than camera shake. */
    private fun renderImpulse(ds:DrawScope,engine:GameEngine,w:Float,h:Float,surfaces:GenesisSurfaceRenderer?) {
        if(!engine.isImpulseActive) return
        val progress=(engine.impulseWaveAge/com.example.engine.ImpulseRules.WAVE_DURATION).coerceIn(0f,1f)
        val yaw=engine.impulseYaw; val pitch=engine.impulsePitch
        val forward=com.example.engine.ImpulseRules.direction(yaw,pitch)
        val right=Vector3D(cos(yaw),0f,-sin(yaw))
        val up=Vector3D(-sin(yaw)*sin(pitch),cos(pitch),-cos(yaw)*sin(pitch))
        val d=0.9f+progress*(engine.impulseWaveRange-0.9f)
        val radius=d*0.46f
        val center=engine.impulseOrigin+forward*d
        for(i in 0 until 28) {
            val a=i*6.2831853f/28f
            val b=(i+1)*6.2831853f/28f
            val p1=engine.camera.project(center+right*(cos(a)*radius)+up*(sin(a)*radius),w,h)
            val p2=engine.camera.project(center+right*(cos(b)*radius)+up*(sin(b)*radius),w,h)
            if(p1!=null && p2!=null) {
                val color=CyberCyan.copy(alpha=(1f-progress)*0.85f)
                if(surfaces!=null) surfaces.drawLine(ds,p1,p2,color,2.5f)
                else ds.drawLine(color,Offset(p1.x,p1.y),Offset(p2.x,p2.y),2.5f)
            }
        }
    }

    /** Small original abstract emitter; no conventional muzzle flash or damage marker. */
    private fun renderProjector(ds:DrawScope,engine:GameEngine,w:Float,h:Float) {
        val scale=minOf(w,h)*0.13f
        val recoil=if(engine.isImpulseActive) sin(engine.impulseWaveAge/com.example.engine.ImpulseRules.WAVE_DURATION*3.14159f)*0.18f else 0f
        val anchor=Offset(w*0.56f,h+scale*(0.14f+recoil))
        fun p(x:Float,y:Float)=anchor+Offset(x*scale,y*scale)
        val main=if(engine.canPulse || engine.isImpulseActive) CyberCyan else CyberAmber.copy(alpha=0.62f)
        val contour=listOf(p(-0.44f,0f),p(-0.31f,-0.65f),p(-0.12f,-1.0f),p(0.17f,-1.10f),p(0.36f,-0.68f),p(0.50f,0f))
        for(i in 0 until contour.lastIndex) ds.drawLine(main.copy(alpha=0.72f),contour[i],contour[i+1],1.5f)
        ds.drawLine(main,p(-0.31f,-0.65f),p(0.36f,-0.68f),1.5f)
        ds.drawLine(main,p(-0.12f,-1.0f),p(0.17f,-1.10f),2f)
        ds.drawLine(main,p(-0.18f,-0.68f),p(-0.08f,0f),1f)
        ds.drawLine(main,p(0.24f,-0.68f),p(0.30f,0f),1f)
        val ring=p(0.03f,-0.86f)
        ds.drawCircle(main.copy(alpha=if(engine.isImpulseActive) 1f else 0.56f),scale*0.12f,ring,style=Stroke(1.5f))
    }

    fun renderScene(
        drawScope: DrawScope,
        engine: GameEngine,
        time: Float,
        isScanning: Boolean,
        scanRadiusProgress: Float,
        glitchIntensity: Float,
        nanobotSignal: Float,
        buffers: RenderBuffers
    ) {
        val w = drawScope.size.width
        val h = drawScope.size.height
        if (w <= 0f || h <= 0f) return

        val camera = engine.camera
        val level = engine.level

        // 1. Glowing background grid lines
        val gridSpacing = 40f
        if (!engine.genesisMode) {
        val maxW = w.toInt()
        val maxH = h.toInt()
        var gx = 0
        while (gx <= maxW) {
            drawScope.drawLine(
                color = ScreenGrid,
                start = Offset(gx.toFloat(), 0f),
                end = Offset(gx.toFloat(), h),
                strokeWidth = 1f
            )
            gx += gridSpacing.toInt()
        }
        var gy = 0
        while (gy <= maxH) {
            drawScope.drawLine(
                color = ScreenGrid,
                start = Offset(0f, gy.toFloat()),
                end = Offset(w, gy.toFloat()),
                strokeWidth = 1f
            )
            gy += gridSpacing.toInt()
        }

        }

        // 2. Draw 3D Static Level Wireframe Lines
        val linesToRender = if (engine.isSpatialOpenWorldMode && !engine.genesisMode) {
            val spatialLines = engine.openWorldEngine.queryVisibleLines(camera, w, h)
            engine.spatialTelemetry = engine.openWorldEngine.telemetry
            spatialLines
        } else {
            level.lines
        }

        val stealthFactor = if (engine.isDashing) {
            1.0f
        } else if (engine.isRecoveryActive) {
            0.65f
        } else {
            (1.0f - (engine.stealthDetectionMeter / 100f)).coerceIn(0.0f, 0.5f)
        }

        val effGlitch = if(engine.genesisMode) 0f else kotlin.math.max(glitchIntensity, nanobotSignal)

        val genesis = engine.genesis
        val surfaces=if(genesis!=null && engine.solidSurfaces) buffers.genesisSurfaces else null
        fun worldStroke(a:Point2D,b:Point2D,color:Color,width:Float,jitter:Float=0f) {
            if(surfaces!=null) surfaces.drawLine(drawScope,a,b,color,width)
            else drawScope.drawLine(color,Offset(a.x+jitter,a.y),Offset(b.x+jitter,b.y),width)
        }
        if (genesis != null) {
            surfaces?.render(drawScope,engine,w,h)
            buffers.genesisPhotonics.render(drawScope,engine,time,w,h,surfaces)
            // Coherent moving ribs, the same endpoints and lower edge as the
            // opaque panel. The classic diagnostic wireframe also shows state.
            for(i in 0 until ShiftGateField.count()) {
                val gate=ShiftGateField.gate(i)
                val low=engine.shiftGates.lower(i);val high=engine.shiftGates.upper(i)
                val dx=gate.x-camera.x;val dz=gate.z-camera.z
                if(dx*dx+dz*dz>40f*40f || !camera.isSphereInFrustum(Vector3D(gate.x,(low+high)*.5f,gate.z),5f,w,h))continue
                val color=if(engine.shiftGates.moving(i)) Color.White else if(engine.shiftGates.passable(i)) CyberCyan else CyberAmber
                fun edge(ax:Float,ay:Float,az:Float,bx:Float,by:Float,bz:Float,width:Float=1.6f) {
                    val a=camera.projectCoherent(Vector3D(ax,ay,az),w,h)
                    val b=camera.projectCoherent(Vector3D(bx,by,bz),w,h)
                    if(a!=null&&b!=null)worldStroke(a,b,color,width)
                }
                edge(gate.x1,high,gate.z1,gate.x2,high,gate.z2,2.6f)
                if(high-low>.005f) {
                    edge(gate.x1,low,gate.z1,gate.x2,low,gate.z2,2.6f)
                    edge(gate.x1,low,gate.z1,gate.x1,high,gate.z1)
                    edge(gate.x2,low,gate.z2,gate.x2,high,gate.z2)
                    for(n in 1..5) {
                        val t=n/6f;val a=gate.x1+(gate.x2-gate.x1)*t;val b=gate.z1+(gate.z2-gate.z1)*t
                        edge(a,low,b,a,high,b)
                    }
                    edge(gate.x1,(low+high)*.5f,gate.z1,gate.x2,(low+high)*.5f,gate.z2)
                }
            }
        } else linesToRender.forEach { line ->
            val cx = (line.start.x + line.end.x) * 0.5f
            val cy = (line.start.y + line.end.y) * 0.5f
            val cz = (line.start.z + line.end.z) * 0.5f
            val dx = line.end.x - line.start.x
            val dy = line.end.y - line.start.y
            val dz = line.end.z - line.start.z
            val radius = sqrt(dx * dx + dy * dy + dz * dz) * 0.5f

            if (camera.isSphereInFrustum(Vector3D(cx, cy, cz), radius, w, h)) {
                val p1 = camera.project(line.start, w, h)
                val p2 = camera.project(line.end, w, h)

                if (p1 != null && p2 != null) {
                    val maxDepth = 25f
                    val avgDepth = (p1.depth + p2.depth) * 0.5f
                    val revealRadius = 30f - (stealthFactor * 18f)
                    val visibilityFactor = (1.0f - (avgDepth / revealRadius)).coerceIn(0.0f, 1.0f)
                    val alpha = (1.0f - (avgDepth / maxDepth)).coerceIn(0.1f, 1.0f) * visibilityFactor

                    if (alpha > 0.01f) {
                        val color = when (line.colorType) {
                            0 -> CyberGreen.copy(alpha = alpha)
                            1 -> CyberAmber.copy(alpha = alpha)
                            2 -> CyberRed.copy(alpha = alpha)
                            else -> CyberCyan.copy(alpha = alpha)
                        }

                        val lineId = (line.start.x * 17f + line.start.z * 31f).toInt()
                        val isJittering = effGlitch > 0.08f && ((time * 12f).toInt() + lineId) % 9 < (effGlitch * 7f).toInt()
                        val jitterOffset = if (isJittering) {
                            sin(p1.y * 0.08f + time * 45f) * 18f * effGlitch
                        } else 0f

                        val warpStrength = stealthFactor * 12f
                        val (p1WarpX, p1WarpY) = if (stealthFactor > 0.15f) {
                            Pair(
                                p1.x + sin(time * 6.0f + p1.y * 0.05f) * warpStrength,
                                p1.y + cos(time * 5.0f + p1.x * 0.05f) * warpStrength
                            )
                        } else {
                            Pair(p1.x, p1.y)
                        }

                        val (p2WarpX, p2WarpY) = if (stealthFactor > 0.15f) {
                            Pair(
                                p2.x + sin(time * 6.0f + p2.y * 0.05f) * warpStrength,
                                p2.y + cos(time * 5.0f + p2.x * 0.05f) * warpStrength
                            )
                        } else {
                            Pair(p2.x, p2.y)
                        }

                        drawScope.drawLine(
                            color = color,
                            start = Offset(p1WarpX + jitterOffset, p1WarpY),
                            end = Offset(p2WarpX + jitterOffset, p2WarpY),
                            strokeWidth = (2.0f / (avgDepth * 0.1f)).coerceIn(0.5f, 3.5f)
                        )
                    }
                }
            }
        }

        // 2.5 Safe Pathways
        if (!engine.genesisMode && stealthFactor >= 0.5f) {
            val playerPos = Vector3D(camera.x, camera.y - 1.2f, camera.z)
            val elevator = level.entities.firstOrNull { it.type == EntityType.ELEVATOR && it.active }
            val nearestUpgrade = level.entities
                .filter { it.type == EntityType.UPGRADE && it.active }
                .minByOrNull {
                    val dxx = it.position.x - camera.x
                    val dyy = it.position.y - (camera.y - 1.2f)
                    val dzz = it.position.z - camera.z
                    dxx * dxx + dyy * dyy + dzz * dzz
                }

            fun drawDashedPath3D(start: Vector3D, end: Vector3D, color: Color) {
                val segments = 15
                for (i in 0 until segments step 2) {
                    val sRatio = i.toFloat() / segments
                    val eRatio = (i + 1).toFloat() / segments
                    val sPos = Vector3D(
                        start.x + (end.x - start.x) * sRatio,
                        start.y + (end.y - start.y) * sRatio,
                        start.z + (end.z - start.z) * sRatio
                    )
                    val ePos = Vector3D(
                        start.x + (end.x - start.x) * eRatio,
                        start.y + (end.y - start.y) * eRatio,
                        start.z + (end.z - start.z) * eRatio
                    )
                    val p1 = camera.project(sPos, w, h)
                    val p2 = camera.project(ePos, w, h)
                    if (p1 != null && p2 != null && p1.depth < 25f && p2.depth < 25f) {
                        val avgDepth = (p1.depth + p2.depth) * 0.5f
                        val pAlpha = (1.0f - (avgDepth / 25f)).coerceIn(0.1f, 1.0f) * (stealthFactor - 0.4f) * 2f
                        if (pAlpha > 0f) {
                            val warpS = sin(time * 10f + i) * 6f * stealthFactor
                            drawScope.drawLine(
                                color = color.copy(alpha = pAlpha.coerceIn(0f, 1f)),
                                start = Offset(p1.x + warpS, p1.y + warpS),
                                end = Offset(p2.x + warpS, p2.y + warpS),
                                strokeWidth = 3f
                            )
                        }
                    }
                }
            }

            if (elevator != null) drawDashedPath3D(playerPos, elevator.position, CyberGreen)
            if (nearestUpgrade != null) drawDashedPath3D(playerPos, nearestUpgrade.position, CyberCyan)
        }

        // Willpower Surge Expanding Shockwave Ring
        if (engine.isSurgeActive) {
            val surgeCenter = engine.surgeOrigin
            val currentRadius = engine.surgeRadius
            val pulseProgress = (currentRadius / engine.surgeMaxRadius).coerceIn(0f, 1f)
            val ringAlpha = (1.0f - pulseProgress).coerceIn(0.1f, 1.0f)

            val segments = 32
            var lastPrimary: Point2D? = null
            var firstPrimary: Point2D? = null
            var lastInner: Point2D? = null
            var firstInner: Point2D? = null

            for (s in 0..segments) {
                val angle = (s.toFloat() / segments) * 2f * Math.PI.toFloat()
                val px = surgeCenter.x + currentRadius * cos(angle)
                val pz = surgeCenter.z + currentRadius * sin(angle)
                val projPt = camera.project(Vector3D(px, surgeCenter.y - 0.2f, pz), w, h)
                if (projPt != null) {
                    if (lastPrimary != null) {
                        drawScope.drawLine(
                            color = CyberCyan.copy(alpha = ringAlpha),
                            start = Offset(lastPrimary.x, lastPrimary.y),
                            end = Offset(projPt.x, projPt.y),
                            strokeWidth = 3.5f
                        )
                    } else {
                        firstPrimary = projPt
                    }
                    lastPrimary = projPt
                }

                val pxInner = surgeCenter.x + (currentRadius * 0.85f) * cos(angle)
                val pzInner = surgeCenter.z + (currentRadius * 0.85f) * sin(angle)
                val projInner = camera.project(Vector3D(pxInner, surgeCenter.y - 0.2f, pzInner), w, h)
                if (projInner != null) {
                    if (lastInner != null) {
                        drawScope.drawLine(
                            color = CyberAmber.copy(alpha = ringAlpha * 0.7f),
                            start = Offset(lastInner.x, lastInner.y),
                            end = Offset(projInner.x, projInner.y),
                            strokeWidth = 1.5f
                        )
                    } else {
                        firstInner = projInner
                    }
                    lastInner = projInner
                }
            }
        }

        // Stealth Hex Aura
        if (engine.isStealthFieldActive) {
            val pX = camera.x
            val pY = camera.y - 0.9f
            val pZ = camera.z
            val auraRadius = 1.2f + engine.stealthCoverFactor * 0.6f
            val sides = 6
            val auraAlpha = (0.3f + 0.4f * engine.stealthCoverFactor).coerceIn(0.2f, 0.9f)
            var lastHex: Point2D? = null

            for (s in 0..sides) {
                val angle = (s.toFloat() / sides) * 2f * Math.PI.toFloat() + (time * 1.5f)
                val hx = pX + auraRadius * cos(angle)
                val hz = pZ + auraRadius * sin(angle)
                val projPt = camera.project(Vector3D(hx, pY, hz), w, h)
                if (projPt != null) {
                    if (lastHex != null) {
                        drawScope.drawLine(
                            color = CyberGreen.copy(alpha = auraAlpha),
                            start = Offset(lastHex.x, lastHex.y),
                            end = Offset(projPt.x, projPt.y),
                            strokeWidth = 2.5f
                        )
                    }
                    lastHex = projPt
                }
            }
        }

        // 2.8 Nanite Decoy Hologram Projection (3D Wireframe Avatar & Beacon)
        if (engine.isDecoyActive) {
            val decoyPos = engine.decoyPosition
            val pCenter = camera.project(decoyPos, w, h)
            if (pCenter != null && pCenter.depth < 30f &&
                (surfaces==null || surfaces.raster.visible(pCenter.x,pCenter.y,pCenter.depth))) {
                val depthAlpha = (1.0f - (pCenter.depth / 30f)).coerceIn(0.2f, 1.0f)
                val glitchAlpha = depthAlpha * (0.7f + 0.3f * sin(time * 25f))
                val decoyColor = if ((time * 8f).toInt() % 2 == 0) CyberCyan else CyberMagenta

                // Base holographic scanning ring
                val ringSegments = 16
                val ringRadius = 1.1f
                var lastRingPt: Point2D? = null
                var firstRingPt: Point2D? = null
                for (i in 0..ringSegments) {
                    val angle = (i.toFloat() / ringSegments) * 2f * Math.PI.toFloat() + (time * 3f)
                    val rx = decoyPos.x + ringRadius * cos(angle)
                    val rz = decoyPos.z + ringRadius * sin(angle)
                    val projRing = camera.project(Vector3D(rx, decoyPos.y - 1.1f, rz), w, h)
                    if (projRing != null) {
                        if (lastRingPt != null) {
                            drawScope.drawLine(
                                color = decoyColor.copy(alpha = glitchAlpha * 0.8f),
                                start = Offset(lastRingPt.x, lastRingPt.y),
                                end = Offset(projRing.x, projRing.y),
                                strokeWidth = 2.5f
                            )
                        } else {
                            firstRingPt = projRing
                        }
                        lastRingPt = projRing
                    }
                }

                // Vertical holographic beam lines
                val pTop = camera.project(Vector3D(decoyPos.x, decoyPos.y + 1.2f, decoyPos.z), w, h)
                val pBottom = camera.project(Vector3D(decoyPos.x, decoyPos.y - 1.1f, decoyPos.z), w, h)
                if (pTop != null && pBottom != null) {
                    drawScope.drawLine(
                        color = CyberCyan.copy(alpha = glitchAlpha * 0.5f),
                        start = Offset(pTop.x, pTop.y),
                        end = Offset(pBottom.x, pBottom.y),
                        strokeWidth = 1.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), time * 30f)
                    )
                }

                // Rotating wireframe avatar torso / head mesh
                val sz = 0.5f
                val rotAngle = time * 2.0f
                val cosA = cos(rotAngle)
                val sinA = sin(rotAngle)
                val meshVerts = arrayOf(
                    Vector3D(0f, sz, 0f),
                    Vector3D(-sz * 0.7f, 0f, -sz * 0.7f), Vector3D(sz * 0.7f, 0f, -sz * 0.7f),
                    Vector3D(sz * 0.7f, 0f, sz * 0.7f), Vector3D(-sz * 0.7f, 0f, sz * 0.7f),
                    Vector3D(0f, -sz, 0f)
                ).map { v ->
                    val rx = v.x * cosA - v.z * sinA
                    val rz = v.x * sinA + v.z * cosA
                    camera.project(Vector3D(decoyPos.x + rx, decoyPos.y + v.y, decoyPos.z + rz), w, h)
                }
                val meshEdges = arrayOf(
                    Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                    Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                    Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                )
                meshEdges.forEach { edge ->
                    val ep1 = meshVerts[edge.first]
                    val ep2 = meshVerts[edge.second]
                    if (ep1 != null && ep2 != null) {
                        worldStroke(ep1,ep2,decoyColor.copy(alpha=glitchAlpha),2f)
                    }
                }

                // Overhead Decoy Telemetry Tag
                val tagPaint = buffers.tagTextPaint.apply {
                    color = AndroidColor.argb((glitchAlpha * 255).toInt(), 0, 240, 255)
                }
                drawScope.drawContext.canvas.nativeCanvas.drawText(
                    "[SYNTH DECOY: ${String.format("%.1f", engine.decoyTimeRemaining)}s]",
                    pCenter.x,
                    pCenter.y - 45f,
                    tagPaint
                )
            }
        }

        // 3. Draw Game Entities
        level.entities.forEach { entity ->
            if (!entity.active) return@forEach
            if(engine.genesisMode && entity.type==EntityType.DRONE) {
                buffers.genesisMorph.render(drawScope,camera,entity,w,h,surfaces?.raster)
                return@forEach
            }

            val radius = when (entity.type) {
                EntityType.FORCEFIELD -> entity.range * 1.5f
                EntityType.ELEVATOR -> 5f
                else -> 2f
            }

            if (camera.isSphereInFrustum(entity.position, radius, w, h)) {
                val pCenter = camera.project(entity.position, w, h)
                if (pCenter != null) {
                    val scaleFactor = (350f / pCenter.depth).coerceIn(5f, 150f)
                    val alpha = (1.0f - (pCenter.depth / 25f)).coerceIn(0.1f, 1.0f)
                    val entityId = entity.name.hashCode()
                    val isEntityJittering = effGlitch > 0.10f && ((time * 10f).toInt() + entityId) % 7 < (effGlitch * 5f).toInt()
                    val entityJitterOffset = if (isEntityJittering) {
                        cos(pCenter.y * 0.08f + time * 50f) * 14f * effGlitch
                    } else 0f

                    when (entity.type) {
                        EntityType.DRONE -> {
                            val isStunned = entity.stunTimer > 0f
                            val droneColor = if (isStunned) CyberCyan else if (entity.slowTimer>0f) CyberAmber else CyberRed
                            val rad = if(engine.genesisMode) 0.62f else scaleFactor * 0.4f

                            val cosA = cos(entity.rotationAngle)
                            val sinA = sin(entity.rotationAngle)
                            val v0 = Vector3D(entity.position.x, entity.position.y + rad, entity.position.z)
                            val v5 = Vector3D(entity.position.x, entity.position.y - rad, entity.position.z)
                            val v1 = Vector3D(entity.position.x + (-rad * cosA + rad * sinA), entity.position.y, entity.position.z + (-rad * sinA - rad * cosA))
                            val v2 = Vector3D(entity.position.x + (rad * cosA + rad * sinA), entity.position.y, entity.position.z + (rad * sinA - rad * cosA))
                            val v3 = Vector3D(entity.position.x + (rad * cosA - rad * sinA), entity.position.y, entity.position.z + (rad * sinA + rad * cosA))
                            val v4 = Vector3D(entity.position.x + (-rad * cosA - rad * sinA), entity.position.y, entity.position.z + (-rad * sinA + rad * cosA))

                            val p0 = camera.project(v0, w, h)
                            val p1 = camera.project(v1, w, h)
                            val p2 = camera.project(v2, w, h)
                            val p3 = camera.project(v3, w, h)
                            val p4 = camera.project(v4, w, h)
                            val p5 = camera.project(v5, w, h)

                            val proj = arrayOf(p0, p1, p2, p3, p4, p5)
                            val edges = arrayOf(
                                Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                                Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                                Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                            )
                            edges.forEach { edge ->
                                val ep1 = proj[edge.first]
                                val ep2 = proj[edge.second]
                                if (ep1 != null && ep2 != null) {
                                    drawScope.drawLine(
                                        color = droneColor.copy(alpha = alpha),
                                        start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                        end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                        strokeWidth = if (isStunned) 2.5f else 2f
                                    )
                                }
                            }

                            if (isStunned) {
                                val topPos = Vector3D(entity.position.x, entity.position.y + 1.2f, entity.position.z)
                                val topPt = camera.project(topPos, w, h)
                                if (topPt != null) {
                                    drawScope.drawCircle(
                                        color = (if(engine.genesisMode) CyberCyan else CyberAmber).copy(alpha = alpha * 0.85f),
                                        radius = scaleFactor * 0.35f,
                                        center = Offset(topPt.x, topPt.y),
                                        style = Stroke(
                                            width = 2f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), time * 25f)
                                        )
                                    )
                                }
                            }
                        }
                        EntityType.TERMINAL -> {
                            val isResonator=engine.genesisMode&&com.example.engine.ResonanceField.isDevice(entity.id)
                            val gateIndex=if(engine.genesisMode) ShiftGateField.controlIndex(entity.id) else -1
                            val tone=when {
                                gateIndex>=0 -> if(engine.shiftGates.moving(gateIndex)) Color.White
                                    else if(engine.shiftGates.passable(gateIndex)) CyberCyan else CyberAmber
                                engine.genesisRecord(entity.id)!=null -> CyberCyan
                                isResonator && engine.resonatorArmed(entity.id) -> Color.White
                                isResonator && engine.resonatorRemaining(entity.id)>0f -> CyberAmber.copy(alpha=.45f)
                                else -> CyberAmber
                            }
                            val sz = if(engine.genesisMode) 0.48f else scaleFactor * 0.3f
                            val cosA = cos(0.4f)
                            val sinA = sin(0.4f)
                            val corners = arrayOf(
                                Vector3D(-sz, -sz, -sz), Vector3D(sz, -sz, -sz),
                                Vector3D(sz, sz, -sz), Vector3D(-sz, sz, -sz),
                                Vector3D(-sz, -sz, sz), Vector3D(sz, -sz, sz),
                                Vector3D(sz, sz, sz), Vector3D(-sz, sz, sz)
                            ).map { v ->
                                val rx = v.x * cosA - v.z * sinA
                                val rz = v.x * sinA + v.z * cosA
                                camera.project(Vector3D(entity.position.x + rx, entity.position.y + v.y, entity.position.z + rz), w, h)
                            }
                            val edges = arrayOf(
                                Pair(0, 1), Pair(1, 2), Pair(2, 3), Pair(3, 0),
                                Pair(4, 5), Pair(5, 6), Pair(6, 7), Pair(7, 4),
                                Pair(0, 4), Pair(1, 5), Pair(2, 6), Pair(3, 7)
                            )
                            edges.forEach { edge ->
                                val ep1 = corners[edge.first]
                                val ep2 = corners[edge.second]
                                if (ep1 != null && ep2 != null) {
                                    worldStroke(ep1,ep2,tone.copy(alpha=alpha*tone.alpha),2f,entityJitterOffset)
                                }
                            }
                        }
                        EntityType.FORCEFIELD -> {
                            val fieldWidth = entity.range * 1.5f
                            for (laserOffset in -2..2) {
                                val zDelta = laserOffset * 0.5f
                                val left = Vector3D(entity.position.x - fieldWidth, entity.position.y + zDelta, entity.position.z)
                                val right = Vector3D(entity.position.x + fieldWidth, entity.position.y + zDelta, entity.position.z)
                                val ep1 = camera.project(left, w, h)
                                val ep2 = camera.project(right, w, h)
                                if (ep1 != null && ep2 != null) {
                                    drawScope.drawLine(
                                        color = CyberAmber.copy(alpha = (0.3f + 0.7f * sin(entity.rotationAngle)) * alpha),
                                        start = Offset(ep1.x + entityJitterOffset, ep1.y),
                                        end = Offset(ep2.x + entityJitterOffset, ep2.y),
                                        strokeWidth = 3f
                                    )
                                }
                            }
                        }
                        EntityType.UPGRADE -> {
                            val sz = if(engine.genesisMode) 0.42f else scaleFactor * 0.25f
                            val cosA = cos(entity.rotationAngle)
                            val sinA = sin(entity.rotationAngle)
                            val oct = arrayOf(
                                Vector3D(0f, sz, 0f),
                                Vector3D(-sz, 0f, 0f), Vector3D(0f, 0f, -sz),
                                Vector3D(sz, 0f, 0f), Vector3D(0f, 0f, sz),
                                Vector3D(0f, -sz, 0f)
                            ).map { v ->
                                val rx = v.x * cosA - v.z * sinA
                                val rz = v.x * sinA + v.z * cosA
                                camera.project(Vector3D(entity.position.x + rx, entity.position.y + v.y + sin(entity.rotationAngle) * 0.1f, entity.position.z + rz), w, h)
                            }
                            val edges = arrayOf(
                                Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                                Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                                Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                            )
                            edges.forEach { edge ->
                                val ep1 = oct[edge.first]
                                val ep2 = oct[edge.second]
                                if (ep1 != null && ep2 != null) {
                                    worldStroke(ep1,ep2,CyberGreen.copy(alpha=alpha),2.5f,entityJitterOffset)
                                }
                            }
                        }
                        else -> {}
                    }
                }
            }
        }

        // Objective Beacon
        val currentObj = if (engine.activeObjectiveIndex < engine.objectives.size) {
            engine.objectives[engine.activeObjectiveIndex]
        } else null

        if (currentObj != null && currentObj.floorIndex == engine.currentFloorIndex) {
            val targetPos = currentObj.targetPosition
            val pTop = camera.project(Vector3D(targetPos.x, targetPos.y + 4.0f, targetPos.z), w, h)
            val pBottom = camera.project(Vector3D(targetPos.x, targetPos.y, targetPos.z), w, h)

            if (pBottom != null) {
                val alpha = (1.0f - (pBottom.depth / 25f)).coerceIn(0.1f, 1.0f)
                if (pTop != null) {
                    drawScope.drawLine(
                        color = CyberCyan.copy(alpha = alpha * 0.7f),
                        start = Offset(pTop.x, pTop.y),
                        end = Offset(pBottom.x, pBottom.y),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), time * 20f)
                    )
                }

                val scaleFactor = (350f / pBottom.depth).coerceIn(5f, 150f)
                val rad = scaleFactor * 0.35f
                val beaconY = pBottom.y - (1.2f / pBottom.depth * 350f)
                val bAngle = time * 2.5f
                val cosA = cos(bAngle)
                val sinA = sin(bAngle)
                val oct = arrayOf(
                    Vector3D(0f, rad, 0f),
                    Vector3D(-rad, 0f, -rad), Vector3D(rad, 0f, -rad),
                    Vector3D(rad, 0f, rad), Vector3D(-rad, 0f, rad),
                    Vector3D(0f, -rad, 0f)
                ).map { v ->
                    val rx = v.x * cosA - v.z * sinA
                    val rz = v.x * sinA + v.z * cosA
                    Offset(pBottom.x + rx, beaconY + v.y)
                }
                val edgesB = arrayOf(
                    Pair(0, 1), Pair(0, 2), Pair(0, 3), Pair(0, 4),
                    Pair(1, 2), Pair(2, 3), Pair(3, 4), Pair(4, 1),
                    Pair(5, 1), Pair(5, 2), Pair(5, 3), Pair(5, 4)
                )
                edgesB.forEach { edge ->
                    drawScope.drawLine(
                        color = CyberCyan.copy(alpha = alpha * 0.9f),
                        start = oct[edge.first],
                        end = oct[edge.second],
                        strokeWidth = 2f
                    )
                }
            }
        }

        // Tactical Neural Echo Ping Wavefront & Recon Brackets
        if (engine.isNeuralPingActive || engine.neuralPingTimeRemaining > 0f) {
            val pingAlpha = if (engine.isNeuralPingActive) {
                (1f - (engine.neuralPingRadius / engine.neuralPingMaxRadius)).coerceIn(0.1f, 0.9f)
            } else {
                (engine.neuralPingTimeRemaining / 6.0f).coerceIn(0.05f, 0.5f)
            }

            if (engine.isNeuralPingActive && engine.neuralPingRadius > 0.5f) {
                val pingOrigin = engine.neuralPingOrigin
                val pingR = engine.neuralPingRadius
                val numSegments = 24
                var lastRingPt: Point2D? = null
                var firstRingPt: Point2D? = null

                for (i in 0..numSegments) {
                    val angle = (i.toFloat() / numSegments) * 2.0 * Math.PI
                    val rx = cos(angle).toFloat() * pingR
                    val rz = sin(angle).toFloat() * pingR
                    val proj = camera.project(Vector3D(pingOrigin.x + rx, pingOrigin.y - 1.2f, pingOrigin.z + rz), w, h)
                    if (proj != null) {
                        if (lastRingPt != null) {
                            drawScope.drawLine(
                                color = CyberGreen.copy(alpha = pingAlpha),
                                start = Offset(lastRingPt.x, lastRingPt.y),
                                end = Offset(proj.x, proj.y),
                                strokeWidth = 2.5f,
                                pathEffect = buffers.dashEffectMedium
                            )
                        } else {
                            firstRingPt = proj
                        }
                        lastRingPt = proj
                    }
                }
            }

            val currentFloorY = level.floorHeights[engine.currentFloorIndex]
            level.entities.forEach { entity ->
                if (!entity.active) return@forEach
                if (kotlin.math.abs(entity.position.y - currentFloorY) > 2.5f) return@forEach
                val dist = engine.getDistanceToPlayer(entity.position)
                if (dist <= engine.neuralPingMaxRadius) {
                    val proj = camera.project(Vector3D(entity.position.x, entity.position.y + 0.6f, entity.position.z), w, h)
                    if (proj != null) {
                        val (entityLabel, bracketColor) = when (entity.type) {
                            EntityType.DRONE -> Pair("BOT", if (entity.isAlert) CyberRed else CyberMagenta)
                            EntityType.TERMINAL -> when { engine.genesisSource(entity.id)!=null -> Pair("SOURCE",CyberAmber); engine.genesisRecord(entity.id)!=null -> Pair("LOG",CyberCyan); ShiftGateField.controlIndex(entity.id)>=0 -> Pair("SHIFT",CyberCyan); com.example.engine.ResonanceField.isDevice(entity.id) -> Pair("LURE",CyberAmber); else -> Pair("NODE",CyberAmber) }
                            EntityType.UPGRADE -> Pair("CORE", CyberGreen)
                            EntityType.ELEVATOR -> Pair("LIFT", CyberCyan)
                            EntityType.FORCEFIELD -> Pair("FIELD", CyberAmber)
                            else -> Pair("NODE", CyberCyan)
                        }

                        val bracketAlpha = (pingAlpha * 1.2f).coerceIn(0.2f, 1.0f)
                        val bracketSize = (450f / proj.depth).coerceIn(16f, 60f)
                        val bx = proj.x
                        val by = proj.y
                        val halfB = bracketSize / 2f
                        val bColor = bracketColor.copy(alpha = bracketAlpha)
                        val cornerLen = halfB * 0.45f

                        // Top-Left corner
                        drawScope.drawLine(bColor, Offset(bx - halfB, by - halfB), Offset(bx - halfB + cornerLen, by - halfB), 2f)
                        drawScope.drawLine(bColor, Offset(bx - halfB, by - halfB), Offset(bx - halfB, by - halfB + cornerLen), 2f)
                        // Top-Right corner
                        drawScope.drawLine(bColor, Offset(bx + halfB, by - halfB), Offset(bx + halfB - cornerLen, by - halfB), 2f)
                        drawScope.drawLine(bColor, Offset(bx + halfB, by - halfB), Offset(bx + halfB, by - halfB + cornerLen), 2f)
                        // Bottom-Left corner
                        drawScope.drawLine(bColor, Offset(bx - halfB, by + halfB), Offset(bx - halfB + cornerLen, by + halfB), 2f)
                        drawScope.drawLine(bColor, Offset(bx - halfB, by + halfB), Offset(bx - halfB, by - halfB - cornerLen), 2f)
                        // Bottom-Right corner
                        drawScope.drawLine(bColor, Offset(bx + halfB, by + halfB), Offset(bx + halfB - cornerLen, by + halfB), 2f)
                        drawScope.drawLine(bColor, Offset(bx + halfB, by + halfB), Offset(bx + halfB, by - halfB - cornerLen), 2f)

                        val tagPaint = buffers.tagTextPaint.apply {
                            color = AndroidColor.argb((bracketAlpha * 255).toInt(), (bracketColor.red * 255).toInt(), (bracketColor.green * 255).toInt(), (bracketColor.blue * 255).toInt())
                        }
                        drawScope.drawContext.canvas.nativeCanvas.drawText("[$entityLabel: ${"%.1f".format(dist)}m]", bx, by - halfB - 4f, tagPaint)
                    }
                }
            }
        }

        if(engine.genesisMode) renderImpulse(drawScope,engine,w,h,surfaces)

        // Speed Lines
        val speedFactor = engine.movementVelocity
        if (speedFactor > 0.1f && (!engine.genesisMode || engine.isDashing)) {
            val numSpeedLines = (speedFactor * 12).toInt().coerceIn(1, 15)
            for (i in 0 until numSpeedLines) {
                val speedSeed = time * (15f + i * 3f)
                val lineLen = 40f + (i % 3) * 60f + (sin(speedSeed) * 20f)
                val yPos = (kotlin.math.abs(sin(i * 54.32f + time * 2f)) * h)

                drawScope.drawLine(
                    color = CyberCyan.copy(alpha = speedFactor * 0.45f),
                    start = Offset(0f, yPos),
                    end = Offset(lineLen, yPos),
                    strokeWidth = 2f
                )
                drawScope.drawLine(
                    color = CyberCyan.copy(alpha = speedFactor * 0.45f),
                    start = Offset(w, yPos),
                    end = Offset(w - lineLen, yPos),
                    strokeWidth = 2f
                )
            }
        }
        if(engine.genesisMode) renderProjector(drawScope,engine,w,h)
    }
}
