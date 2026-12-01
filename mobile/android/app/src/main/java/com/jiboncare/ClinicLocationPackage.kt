package com.jiboncare

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.uimanager.ViewManager
import java.util.Locale

class ClinicLocationPackage : ReactPackage {
  override fun createNativeModules(context: ReactApplicationContext): List<NativeModule> =
    listOf(ClinicLocationModule(context))

  override fun createViewManagers(context: ReactApplicationContext): List<ViewManager<*, *>> =
    emptyList()
}

class ClinicLocationModule(private val context: ReactApplicationContext) :
  ReactContextBaseJavaModule(context) {
  override fun getName() = "ClinicLocation"

  @ReactMethod
  fun currentCity(promise: Promise) {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
      promise.reject("PERMISSION", "Location permission is required.")
      return
    }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val handler = Handler(Looper.getMainLooper())
    val provider = LocationManager.NETWORK_PROVIDER
    handler.post {
      val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
          handler.removeCallbacksAndMessages(null)
          manager.removeUpdates(this)
          Thread {
            try {
              @Suppress("DEPRECATION")
              val address = Geocoder(context, Locale.ENGLISH)
                .getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()
              val city = address?.locality ?: address?.subAdminArea
              if (city.isNullOrBlank()) promise.reject("NO_CITY", "Choose your city manually.")
              else promise.resolve(city)
            } catch (error: Exception) {
              promise.reject("NO_CITY", "Choose your city manually.", error)
            }
          }.start()
        }
      }
      try {
        if (!manager.isProviderEnabled(provider)) {
          promise.reject("LOCATION_OFF", "Turn on location or choose a city.")
          return@post
        }
        manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
        handler.postDelayed({
          manager.removeUpdates(listener)
          promise.reject("LOCATION_TIMEOUT", "Location timed out. Choose a city manually.")
        }, 12000)
      } catch (error: Exception) {
        promise.reject("LOCATION_ERROR", "Choose your city manually.", error)
      }
    }
  }
}
