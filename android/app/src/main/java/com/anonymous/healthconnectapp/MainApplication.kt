package com.anonymous.healthconnectapp

import android.app.Application
import android.os.Build
import android.content.res.Configuration

import com.facebook.react.PackageList
import com.facebook.react.ReactApplication
import com.facebook.react.ReactNativeApplicationEntryPoint.loadReactNative
import com.facebook.react.ReactPackage
import com.facebook.react.ReactHost
import com.facebook.react.common.ReleaseLevel
import com.facebook.react.defaults.DefaultNewArchitectureEntryPoint

import expo.modules.ApplicationLifecycleDispatcher
import expo.modules.ExpoReactHostFactory

import com.anonymous.healthconnectapp.hrv.SDKSyncObserver

class MainApplication : Application(), ReactApplication {

  override val reactHost: ReactHost by lazy {
    ExpoReactHostFactory.getDefaultReactHost(
      context = applicationContext,
      packageList =
        PackageList(this).packages.apply {
          add(HealthConnectPackage())
          add(HRVCapturePackage())
        }
    )
  }

  override fun onCreate() {
    super.onCreate()
    // Application.onCreate runs in every process of the app. The Hume node dump runs in
    // ":hume" (health-app design 0017 U9 R6) and needs none of React Native, Expo or the
    // HRV schedule, so a secondary process stops here.
    if (!isMainProcess()) return
    DefaultNewArchitectureEntryPoint.releaseLevel = try {
      ReleaseLevel.valueOf(BuildConfig.REACT_NATIVE_RELEASE_LEVEL.uppercase())
    } catch (e: IllegalArgumentException) {
      ReleaseLevel.STABLE
    }
    loadReactNative(this)
    ApplicationLifecycleDispatcher.onApplicationCreate(this)

    // Start the SDK sync observer: 10-min poll + daily 03:00 flag reset.
    SDKSyncObserver.schedule(this)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (!isMainProcess()) return
    ApplicationLifecycleDispatcher.onConfigurationChanged(this, newConfig)
  }

  /** True in the default process (named after the package), false in ":hume" and any other. */
  private fun isMainProcess(): Boolean {
    val name = if (Build.VERSION.SDK_INT >= 28) {
      Application.getProcessName()
    } else {
      try {
        java.io.File("/proc/self/cmdline").readText().trimEnd(0.toChar())
      } catch (e: Exception) {
        null
      }
    }
    // An unreadable name is treated as main: skipping React Native in the main process would
    // break the app, while running it in ":hume" only costs memory.
    return name == null || name == packageName
  }
}
