package com.lhrc.inventorycount.util

import android.graphics.Color

object ColorUtil {

    // Variance dollar thresholds → color steps (green → yellow → orange → red)
    private val STEPS = listOf(
        0.0   to Color.parseColor("#34c759"),  // green
        25.0  to Color.parseColor("#ffcc00"),  // yellow
        75.0  to Color.parseColor("#ff9500"),  // orange
        150.0 to Color.parseColor("#ff3b30")   // red
    )

    /**
     * Returns a color on a green-to-red scale based on absolute variance dollars.
     * Zero variance = green. Large variance = red.
     */
    fun varianceColor(varianceDollars: Double): Int {
        val abs = Math.abs(varianceDollars)
        if (abs <= STEPS[0].first) return STEPS[0].second
        for (i in 1 until STEPS.size) {
            val (lo, colorLo) = STEPS[i - 1]
            val (hi, colorHi) = STEPS[i]
            if (abs <= hi) {
                val t = ((abs - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f)
                return interpolateColor(colorLo, colorHi, t)
            }
        }
        return STEPS.last().second
    }

    private fun interpolateColor(c1: Int, c2: Int, t: Float): Int {
        val r = (Color.red(c1)   + t * (Color.red(c2)   - Color.red(c1))).toInt()
        val g = (Color.green(c1) + t * (Color.green(c2) - Color.green(c1))).toInt()
        val b = (Color.blue(c1)  + t * (Color.blue(c2)  - Color.blue(c1))).toInt()
        return Color.rgb(r, g, b)
    }

    /** Text color to use on a given background (black or white for readability) */
    fun contrastText(bgColor: Int): Int {
        val luminance = (0.299 * Color.red(bgColor) +
                         0.587 * Color.green(bgColor) +
                         0.114 * Color.blue(bgColor)) / 255
        return if (luminance > 0.5) Color.BLACK else Color.WHITE
    }
}
