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
        material: Int,
    ): Boolean

    external fun nativeLoadPlace(title: String, bytes: ByteArray): String
    external fun nativeSavePlace(xml: Boolean): ByteArray

    // Gizmos: mode 0 = off, 1 = Move, 2 = Scale, 3 = Rotate
    external fun nativeSetGizmoMode(mode: Int)
    external fun nativeSetSnap(enabled: Boolean)
    external fun nativeGizmoBegin(x: Float, y: Float): Boolean
    external fun nativeGizmoDrag(dx: Float, dy: Float)
    external fun nativeGizmoEnd()

    // Undo / redo. Flags: bit 0 = can undo, bit 1 = can redo
    external fun nativeUndo(): Boolean
    external fun nativeRedo(): Boolean
    external fun nativeHistoryFlags(): Int

    // Scene editing
    external fun nativeNewFromTemplate(id: String)
    external fun nativeDeleteSelected(): Boolean
    external fun nativeDuplicateSelected(): Boolean
    external fun nativePick(x: Float, y: Float): Boolean
    external fun nativeDragReadout(): String
    external fun nativeSetSnapSteps(moveStuds: Float, rotateDegrees: Float)
    external fun nativeSceneInfo(): String
    external fun nativeSetView(yaw: Float, pitch: Float)

    // Scripts
    external fun nativeCreateScript(className: String): String
    external fun nativeGetScriptSource(id: String): String
    external fun nativeSetScriptSource(id: String, source: String): Boolean
    external fun nativeRunLuau(source: String): String
    external fun nativeRunAllScripts(): String
}
