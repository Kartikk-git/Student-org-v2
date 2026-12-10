package com.kartik.studentorganizer

import android.app.Application

class StudentOrganizerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
