package com.kartik.studentorganizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as StudentOrganizerApp).container
        setContent {
            StudentOrganizerRoot(container)
        }
    }

    override fun onResume() {
        super.onResume()
        // Foregrounding the app re-syncs reminder alarms with current tasks
        // and settings (also covers changes made elsewhere since last open).
        val container = (application as StudentOrganizerApp).container
        lifecycleScope.launch(Dispatchers.IO) {
            container.reminderScheduler.resync()
        }
    }
}
