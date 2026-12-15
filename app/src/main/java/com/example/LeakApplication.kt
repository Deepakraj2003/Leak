package com.example

import android.app.Application
import com.example.worker.LeakNotificationHelper
import com.example.worker.LeakScheduler

class LeakApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    LeakNotificationHelper.ensureChannels(this)
    LeakScheduler.schedulePeriodicHabits(this)
  }
}
