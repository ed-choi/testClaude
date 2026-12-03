package com.testclaude.arcore

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.Surface
import com.facebook.react.bridge.LifecycleEventListener
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.UIManagerHelper
import com.facebook.react.uimanager.events.Event
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Full-screen ARCore view. Draws the colorized depth map (or the camera feed when
 * the device has no Depth API support) and reports the phone's
 * pose (display-oriented, gravity-aligned world frame) to JS on every frame.
 */
class ArCoreView(private val reactContext: ThemedReactContext) :
  GLSurfaceView(reactContext), GLSurfaceView.Renderer, LifecycleEventListener {

  @Volatile private var session: Session? = null
  private var textureBoundTo: Session? = null
  private var installRequested = false
  @Volatile private var depthSupported = false
  private var running = false
  private val background = BackgroundRenderer()

  @Volatile private var geometryDirty = true
  private var viewWidth = 0
  private var viewHeight = 0
  @Volatile private var lastStatus: String? = null

  init {
    preserveEGLContextOnPause = true
    setEGLContextClientVersion(2)
    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
    setRenderer(this)
    renderMode = RENDERMODE_CONTINUOUSLY
    reactContext.addLifecycleEventListener(this)
  }

  // region Lifecycle

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    start()
  }

  override fun onDetachedFromWindow() {
    stop()
    super.onDetachedFromWindow()
  }

  override fun onHostResume() {
    if (isAttachedToWindow) start()
  }

  override fun onHostPause() = stop()

  override fun onHostDestroy() = destroy()

  fun destroy() {
    stop()
    reactContext.removeLifecycleEventListener(this)
    session?.close()
    session = null
  }

  private fun start() {
    if (running) return
    val activity = reactContext.currentActivity ?: return
    if (session == null) {
      try {
        if (ArCoreApk.getInstance().requestInstall(activity, !installRequested) ==
          ArCoreApk.InstallStatus.INSTALL_REQUESTED
        ) {
          // Play Store opens; we get onHostResume again once the user returns.
          installRequested = true
          emitStatus("installing", "Installing Google Play Services for AR…")
          return
        }
        val newSession = Session(activity)
        newSession.configure(
          Config(newSession).apply {
            focusMode = Config.FocusMode.AUTO
            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
            depthSupported = newSession.isDepthModeSupported(Config.DepthMode.AUTOMATIC)
            depthMode = if (depthSupported) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
          },
        )
        if (!depthSupported) Log.w(TAG, "Depth API not supported on this device; showing camera feed")
        session = newSession
        geometryDirty = true
      } catch (e: UnavailableUserDeclinedInstallationException) {
        emitStatus("error", "Google Play Services for AR is required.")
        return
      } catch (e: UnavailableDeviceNotCompatibleException) {
        emitStatus("error", "This device does not support ARCore.")
        return
      } catch (e: Exception) {
        emitStatus("error", "ARCore failed to start: ${e.message}")
        return
      }
    }
    try {
      session?.resume()
    } catch (e: CameraNotAvailableException) {
      emitStatus("error", "Camera is not available.")
      session?.close()
      session = null
      return
    }
    onResume()
    running = true
  }

  private fun stop() {
    if (!running) return
    running = false
    onPause() // Blocks until the GL thread has stopped drawing.
    session?.pause()
  }

  // endregion

  // region GLSurfaceView.Renderer (GL thread)

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES20.glClearColor(0f, 0f, 0f, 1f)
    background.createOnGlThread()
    textureBoundTo = null
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    GLES20.glViewport(0, 0, width, height)
    viewWidth = width
    viewHeight = height
    geometryDirty = true
  }

  override fun onDrawFrame(gl: GL10?) {
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    val s = session ?: return
    try {
      if (textureBoundTo !== s) {
        s.setCameraTextureName(background.textureId)
        textureBoundTo = s
      }
      if (geometryDirty) {
        s.setDisplayGeometry(display?.rotation ?: Surface.ROTATION_0, viewWidth, viewHeight)
        geometryDirty = false
      }
      val frame = s.update()
      background.draw(frame, depthSupported)

      val camera = frame.camera
      val tracking = camera.trackingState
      if (tracking == TrackingState.TRACKING) {
        emitStatus("tracking", null)
        val p = camera.displayOrientedPose
        dispatch(PoseEvent(surfaceId(), id, p.qx(), p.qy(), p.qz(), p.qw(), p.tx(), p.ty(), p.tz()))
      } else {
        emitStatus(
          if (tracking == TrackingState.PAUSED) "searching" else "stopped",
          "Move the phone slowly to start tracking…",
        )
      }
    } catch (e: Throwable) {
      Log.w(TAG, "ARCore frame failed", e)
    }
  }

  // endregion

  private fun emitStatus(status: String, message: String?) {
    if (status == lastStatus) return
    lastStatus = status
    dispatch(StatusEvent(surfaceId(), id, status, message))
  }

  private fun surfaceId() = UIManagerHelper.getSurfaceId(this)

  private fun dispatch(event: Event<*>) {
    UIManagerHelper.getEventDispatcherForReactTag(reactContext, id)?.dispatchEvent(event)
  }

  private companion object {
    const val TAG = "ArCoreView"
  }
}
