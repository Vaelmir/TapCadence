package com.example

import android.app.Application
import com.example.data.TapRepository
import com.example.data.local.TapDatabase
import com.example.update.AppUpdateManager

class TapCadenceApp : Application() {
  val database: TapDatabase by lazy { TapDatabase.getInstance(this) }
  val repository: TapRepository by lazy { TapRepository(database.tapDao()) }
  val updateManager: AppUpdateManager by lazy { AppUpdateManager(this) }

  override fun onCreate() {
    super.onCreate()
    instance = this
  }

  companion object {
    lateinit var instance: TapCadenceApp
      private set
  }
}
