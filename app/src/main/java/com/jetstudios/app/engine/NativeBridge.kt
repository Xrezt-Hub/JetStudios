package com.jetstudios.app.engine

import android.view.Surface

object NativeBridge {
    @Volatile
    var isLoaded: Boolean = false
        private set

    init {
        isLoaded = try {
            System.loadLibrary("jetstudios_core")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    external fun nativeInitSurface(surface: Surface, width: Int, height: Int): String
    external fun nativeResizeSurface(width: Int, height: Int)
    external fun nativeDestroySurface()
    external fun nativeRenderFrame()

    external fun nativeCameraOrbit(dx: Float, dy: Float)
    external fun nativeCameraMove(strafe: Float, forward: Float, vertical: Float)
    external fun nativeCameraZoom(delta: Float)

    external fun nativeGetExplorerJson(): String
    external fun nativeGetSelectedJson(): String
    external fun nativeSelectInstance(id: String): Boolean
    external fun nativeInsertPart(name: String): String
    external fun nativeUpdateSelected(
        name: String,
        px: Float,
        py: Float,
        pz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        cr: Float,
        cg: Float,
        cb: Float,
        anchored: Boolean,
    ): Boolean

    external fun nativeLoadPlace(title: String, bytes: ByteArray): String
    external fun nativeSavePlace(xml: Boolean): ByteArray
}
