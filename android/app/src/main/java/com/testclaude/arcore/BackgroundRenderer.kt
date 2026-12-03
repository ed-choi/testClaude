package com.testclaude.arcore

import android.opengl.GLES11Ext
import android.opengl.GLES20
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.exceptions.NotYetAvailableException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Draws a full-screen quad showing either the ARCore depth map (colorized by
 * distance) or the camera image. All methods run on the GL thread.
 */
class BackgroundRenderer {
  var textureId = -1
    private set

  private var depthTextureId = -1
  private var depthReady = false
  private var depthUpload: ByteBuffer? = null

  private val camera = Program()
  private val depth = Program()

  private val quadCoords: FloatBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
  private val quadTexCoords: FloatBuffer = floatBuffer(FloatArray(8))

  fun createOnGlThread() {
    val textures = IntArray(2)
    GLES20.glGenTextures(2, textures, 0)
    textureId = textures[0]
    depthTextureId = textures[1]
    depthReady = false

    configureTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
    configureTexture(GLES20.GL_TEXTURE_2D, depthTextureId)

    camera.build(VERTEX_SHADER, CAMERA_FRAGMENT_SHADER)
    depth.build(VERTEX_SHADER, DEPTH_FRAGMENT_SHADER)
  }

  fun draw(frame: Frame, showDepth: Boolean) {
    if (frame.hasDisplayGeometryChanged()) {
      quadCoords.position(0)
      quadTexCoords.position(0)
      // The depth image is aligned with the camera image, so one set of UVs serves both.
      frame.transformCoordinates2d(
        Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
        quadCoords,
        Coordinates2d.TEXTURE_NORMALIZED,
        quadTexCoords,
      )
    }
    if (frame.timestamp == 0L) return

    if (showDepth) uploadDepth(frame)

    GLES20.glDisable(GLES20.GL_DEPTH_TEST)
    GLES20.glDepthMask(false)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    if (showDepth && depthReady) {
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
      drawQuad(depth)
    } else {
      // Camera feed until the first depth image arrives (or if depth is unsupported).
      GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
      drawQuad(camera)
    }
    GLES20.glDepthMask(true)
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
  }

  /**
   * Colours the 16-bit depth image (millimetres) on the CPU and uploads it as an
   * RGBA texture. The image is tiny (e.g. 160x90), so this costs well under 1 ms.
   */
  private fun uploadDepth(frame: Frame) {
    val image =
      try {
        frame.acquireDepthImage16Bits()
      } catch (e: NotYetAvailableException) {
        return // Keep showing the last depth image.
      }
    image.use {
      val plane = it.planes[0]
      val width = it.width
      val height = it.height
      val src = plane.buffer.order(ByteOrder.LITTLE_ENDIAN)

      val size = width * height * 4
      val rgba = depthUpload?.takeIf { buf -> buf.capacity() >= size }
        ?: ByteBuffer.allocateDirect(size).order(ByteOrder.BIG_ENDIAN) // putInt writes R,G,B,A
      depthUpload = rgba
      rgba.clear()
      for (y in 0 until height) {
        val row = y * plane.rowStride
        for (x in 0 until width) {
          val mm = src.getShort(row + x * plane.pixelStride).toInt() and 0xFFFF
          rgba.putInt(DEPTH_COLORS[min(mm, MAX_DEPTH_MM)])
        }
      }
      rgba.flip()

      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, depthTextureId)
      GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
      GLES20.glTexImage2D(
        GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
        GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, rgba,
      )
      depthReady = true
    }
  }

  private fun drawQuad(program: Program) {
    GLES20.glUseProgram(program.id)
    GLES20.glUniform1i(program.texture, 0)
    quadCoords.position(0)
    quadTexCoords.position(0)
    GLES20.glVertexAttribPointer(program.position, 2, GLES20.GL_FLOAT, false, 0, quadCoords)
    GLES20.glVertexAttribPointer(program.texCoord, 2, GLES20.GL_FLOAT, false, 0, quadTexCoords)
    GLES20.glEnableVertexAttribArray(program.position)
    GLES20.glEnableVertexAttribArray(program.texCoord)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    GLES20.glDisableVertexAttribArray(program.position)
    GLES20.glDisableVertexAttribArray(program.texCoord)
  }

  private class Program {
    var id = 0
    var position = 0
    var texCoord = 0
    var texture = 0

    fun build(vertexSource: String, fragmentSource: String) {
      id = GLES20.glCreateProgram()
      GLES20.glAttachShader(id, compile(GLES20.GL_VERTEX_SHADER, vertexSource))
      GLES20.glAttachShader(id, compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource))
      GLES20.glLinkProgram(id)
      position = GLES20.glGetAttribLocation(id, "a_Position")
      texCoord = GLES20.glGetAttribLocation(id, "a_TexCoord")
      texture = GLES20.glGetUniformLocation(id, "sTexture")
    }

    private fun compile(type: Int, source: String): Int {
      val shader = GLES20.glCreateShader(type)
      GLES20.glShaderSource(shader, source)
      GLES20.glCompileShader(shader)
      val status = IntArray(1)
      GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
      if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(shader)
        GLES20.glDeleteShader(shader)
        throw RuntimeException("Shader compile failed: $log")
      }
      return shader
    }
  }

  private companion object {
    fun floatBuffer(values: FloatArray): FloatBuffer =
      ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(values)
        position(0)
      }

    fun configureTexture(target: Int, id: Int) {
      GLES20.glBindTexture(target, id)
      GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
      GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
      GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
      GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    }

    const val VERTEX_SHADER = """
      attribute vec4 a_Position;
      attribute vec2 a_TexCoord;
      varying vec2 v_TexCoord;
      void main() {
        gl_Position = a_Position;
        v_TexCoord = a_TexCoord;
      }
    """

    const val CAMERA_FRAGMENT_SHADER = """
      #extension GL_OES_EGL_image_external : require
      precision mediump float;
      varying vec2 v_TexCoord;
      uniform samplerExternalOES sTexture;
      void main() {
        gl_FragColor = texture2D(sTexture, v_TexCoord);
      }
    """

    const val DEPTH_FRAGMENT_SHADER = """
      precision mediump float;
      varying vec2 v_TexCoord;
      uniform sampler2D sTexture;
      void main() {
        gl_FragColor = texture2D(sTexture, v_TexCoord);
      }
    """

    /** Keep in step with MAX_DEPTH_M in src/ar/DepthLegend.tsx. */
    const val MAX_DEPTH_MM = 5000

    /**
     * Colour for every depth in millimetres, 0..MAX_DEPTH_MM, as RGBA bytes packed
     * big-endian into an Int (matches ByteBuffer.putInt's default order).
     * 0 = no estimate (black); near = red, far = blue (Google's Turbo colormap).
     */
    val DEPTH_COLORS = IntArray(MAX_DEPTH_MM + 1) { mm ->
      if (mm == 0) {
        0x000000FF
      } else {
        val (r, g, b) = turbo(1f - mm.toFloat() / MAX_DEPTH_MM)
        (r shl 24) or (g shl 16) or (b shl 8) or 0xFF
      }
    }

    /** Turbo colormap, polynomial approximation. Same formula as DepthLegend.tsx. */
    fun turbo(t: Float): Triple<Int, Int, Int> {
      val x = t.coerceIn(0f, 1f)
      val x2 = x * x
      val x3 = x2 * x
      val x4 = x2 * x2
      val x5 = x3 * x2
      fun ch(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
        ((a + b * x + c * x2 + d * x3 + e * x4 + f * x5).coerceIn(0f, 1f) * 255f).roundToInt()
      return Triple(
        ch(0.13572138f, 4.6153926f, -42.66032258f, 132.13108234f, -152.94239396f, 59.28637943f),
        ch(0.09140261f, 2.19418839f, 4.84296658f, -14.18503333f, 4.27729857f, 2.82956604f),
        ch(0.1066733f, 12.64194608f, -60.58204836f, 110.36276771f, -89.90310912f, 27.34824973f),
      )
    }
  }
}
