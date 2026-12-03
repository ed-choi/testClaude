package com.testclaude.arcore

import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.WritableMap
import com.facebook.react.uimanager.events.Event

class PoseEvent(
  surfaceId: Int,
  viewId: Int,
  private val qx: Float,
  private val qy: Float,
  private val qz: Float,
  private val qw: Float,
  private val tx: Float,
  private val ty: Float,
  private val tz: Float,
) : Event<PoseEvent>(surfaceId, viewId) {
  override fun getEventName() = EVENT_NAME

  // Only the newest pose matters; let RN drop stale ones if JS falls behind.
  override fun canCoalesce() = true

  override fun getEventData(): WritableMap =
    Arguments.createMap().apply {
      putDouble("qx", qx.toDouble())
      putDouble("qy", qy.toDouble())
      putDouble("qz", qz.toDouble())
      putDouble("qw", qw.toDouble())
      putDouble("tx", tx.toDouble())
      putDouble("ty", ty.toDouble())
      putDouble("tz", tz.toDouble())
    }

  companion object {
    const val EVENT_NAME = "topArPose"
  }
}

class StatusEvent(
  surfaceId: Int,
  viewId: Int,
  private val status: String,
  private val message: String?,
) : Event<StatusEvent>(surfaceId, viewId) {
  override fun getEventName() = EVENT_NAME

  override fun canCoalesce() = false

  override fun getEventData(): WritableMap =
    Arguments.createMap().apply {
      putString("status", status)
      putString("message", message)
    }

  companion object {
    const val EVENT_NAME = "topArStatus"
  }
}
