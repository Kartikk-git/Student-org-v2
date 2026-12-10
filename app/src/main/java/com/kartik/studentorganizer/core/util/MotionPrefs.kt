package com.kartik.studentorganizer.core.util

import android.content.Context
import android.provider.Settings

/**
 * True when the user has turned animations off at the system level
 * (Developer options → Animator duration scale = off, also used by
 * battery-saver / accessibility presets). Ambient and press animations
 * check this and stand still instead.
 */
object MotionPrefs {
    fun isReducedMotion(context: Context): Boolean = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (error: Exception) {
        false
    }
}
