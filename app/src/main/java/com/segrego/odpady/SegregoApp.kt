package com.segrego.odpady

import android.app.Application
import com.segrego.odpady.data.Repo
import com.segrego.odpady.notify.Notifier
import com.segrego.odpady.notify.ReminderScheduler
import com.segrego.odpady.work.SyncWorker
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class SegregoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        PDFBoxResourceLoader.init(applicationContext)
        Notifier.createChannels(this)
        SyncWorker.schedulePeriodic(this)
        ReminderScheduler.reschedule(this)
    }
}
