package com.familytracker.app

import android.app.Application
import com.familytracker.app.reminders.NotificationHelper

class FamilyTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
    }
}
