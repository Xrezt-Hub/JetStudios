package com.jetstudios.app.ui

import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.jetstudios.app.engine.NativeBridge

@Composable
fun ViewportSurfaceHost(
    modifier: Modifier = Modifier,
    onGpuStatus: (String) -> Unit,
    onGizmoDragEnd: () -> Unit = {},
    onTap: (Float, Float) -> Unit = { _, _ -> },
) {
    val frameCallback = remember {
        object : Choreographer.FrameCallback {
            @Volatile
            var running = false

            override fun doFrame(frameTimeNanos: Long) {
                if (!running) return
                if (NativeBridge.isLoaded) {
                    NativeBridge.nativeRenderFrame()
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            frameCallback.running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            if (NativeBridge.isLoaded) {
                NativeBridge.nativeDestroySurface()
            }
        }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)

                // Touching a gizmo handle starts a part drag instead of a camera move.
                val grabbed = NativeBridge.isLoaded &&
                    NativeBridge.nativeGizmoBegin(down.position.x, down.position.y)

                if (grabbed) {
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null && change.pressed) {
                            val d = change.positionChange()
                            if (d != Offset.Zero) {
                                NativeBridge.nativeGizmoDrag(d.x, d.y)
                            }
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                    NativeBridge.nativeGizmoEnd()
                    onGizmoDragEnd()
                } else {
                    // Camera: one finger orbits, two fingers pinch-zoom (+ orbit).
                    // A short touch that barely moves selects what is under it.
                    var travel = 0f
                    var fingers = 1
                    var lastTime = down.uptimeMillis
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        fingers = maxOf(fingers, pressed.size)
                        event.changes.firstOrNull { it.id == down.id }?.let {
                            travel += it.positionChange().getDistance()
                            lastTime = it.uptimeMillis
                        }
                        if (NativeBridge.isLoaded) {
                            if (pressed.size >= 2) {
                                val a = pressed[0]
                                val b = pressed[1]
                                val span = (a.position - b.position).getDistance()
                                val prev = (a.previousPosition - b.previousPosition).getDistance()
                                if (prev > 0f && span > 0f) {
                                    val zoom = span / prev
                                    if (zoom != 1f) {
                                        NativeBridge.nativeCameraZoom((zoom - 1f) * 18f)
                                    }
                                }
                                val pan = (a.positionChange() + b.positionChange()) / 2f
                                if (pan != Offset.Zero) {
                                    NativeBridge.nativeCameraOrbit(pan.x, pan.y)
                                }
                            } else if (pressed.size == 1) {
                                val pan = pressed[0].positionChange()
                                if (pan != Offset.Zero) {
                                    NativeBridge.nativeCameraOrbit(pan.x, pan.y)
                                }
                            }
                        }
                        event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (fingers == 1 && travel < viewConfiguration.touchSlop && lastTime - down.uptimeMillis < 300) {
                        onTap(down.position.x, down.position.y)
                    }
                }
            }
        },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                SurfaceView(context).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            if (!NativeBridge.isLoaded) {
                                onGpuStatus("ERR: Native library not loaded")
                                return
                            }
                            val res = NativeBridge.nativeInitSurface(
                                holder.surface,
                                width.coerceAtLeast(1),
                                height.coerceAtLeast(1),
                            )
                            onGpuStatus(res)
                            frameCallback.running = true
                            Choreographer.getInstance().postFrameCallback(frameCallback)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int,
                        ) {
                            if (NativeBridge.isLoaded) {
                                NativeBridge.nativeResizeSurface(width, height)
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            frameCallback.running = false
                            Choreographer.getInstance().removeFrameCallback(frameCallback)
                            if (NativeBridge.isLoaded) {
                                NativeBridge.nativeDestroySurface()
                            }
                        }
                    })
                }
            },
        )
    }
}
