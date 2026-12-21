package com.mukul.kavach

import android.app.Application

class KavachApp : Application() {
    override fun onCreate() {
        super.onCreate()
        LockStore.init(this)
        WatchdogJob.schedule(this)
        Thread { Policy.enforce(this) }.start()
    }
}
