package com.testclaude.arcore

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.SimpleViewManager
import com.facebook.react.uimanager.ThemedReactContext
import com.facebook.react.uimanager.ViewManager

class ArCoreViewManager : SimpleViewManager<ArCoreView>() {
  override fun getName() = "ArCoreView"

  override fun createViewInstance(reactContext: ThemedReactContext) = ArCoreView(reactContext)

  override fun onDropViewInstance(view: ArCoreView) {
    view.destroy()
    super.onDropViewInstance(view)
  }

  override fun getExportedCustomDirectEventTypeConstants(): Map<String, Any> =
    mapOf(
      PoseEvent.EVENT_NAME to mapOf("registrationName" to "onPose"),
      StatusEvent.EVENT_NAME to mapOf("registrationName" to "onStatus"),
    )
}

class ArCorePackage : ReactPackage {
  override fun createNativeModules(reactContext: ReactApplicationContext): List<NativeModule> = emptyList()

  override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<in Nothing, in Nothing>> =
    listOf(ArCoreViewManager())
}
