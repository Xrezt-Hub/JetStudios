package com.jetstudios.app.ui

import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.jetstudios.app.engine.NativeBridge

@Composable
fun ViewportSurfaceHost(
    modifier: Modifier = Modifier,
    onGpuStatus: (String) -> Unit,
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
            detectTransformGestures { _, pan, zoom, _ ->
                if (!NativeBridge.isLoaded) return@detectTransformGestures
                if (zoom != 1f) {
                    NativeBridge.nativeCameraZoom((zoom - 1f) * 18f)
                }
                if (pan.x != 0f || pan.y != 0f) {
                    NativeBridge.nativeCameraOrbit(pan.x, pan.y)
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
