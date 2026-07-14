package com.visionassist.app.sensors

import android.content.Context
import android.os.BatteryManager

/**
 * Reads current battery percentage for the persistent status bar
 * (specs/function4.md §2 mockup: "(Battery: 94%)").
 */
object BatteryLevelProvider {
    fun getBatteryPercent(context: Context): Int {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
}
