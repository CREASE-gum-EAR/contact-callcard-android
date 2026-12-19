package com.callcard.spike

import android.app.Application

class SpikeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Shows cold starts: a call that wakes the process logs this line first.
        SpikeLog.log(this, "app", "process started")
    }
}
