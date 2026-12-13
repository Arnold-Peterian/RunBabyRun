
package com.example.journeytrack

// RunBabyRun - Milestone 3
// Student Name: Arnold Ruhunda
// Student Number: 3097100

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Provides reusable fitness calculations for
 * the Home, Run Session and Stats screens.
 */
object FitnessCalculator {

    // Estimated average step length in metres.
    private const val STEP_LENGTH = 0.75

    // Estimated calories burned per step.
    private const val CALORIES_PER_STEP = 0.04

    // Converts the number of steps into kilometres.
    fun calculateDistance(steps: Int): Double {
        return (steps.coerceAtLeast(0) * STEP_LENGTH) / 1000
    }

    // Estimates calories burned from recorded steps.
    fun calculateCalories(steps: Int): Int {
        return (steps.coerceAtLeast(0) *
                CALORIES_PER_STEP).roundToInt()
    }

    // Formats distance to two decimal places.
    fun formatDistance(steps: Int): String {
        return String.format(
            Locale.US,
            "%.2f km",
            calculateDistance(steps)
        )
    }

    // Formats the session duration as hours,
    // minutes and seconds.
    fun formatDuration(totalSeconds: Int): String {
        val seconds = totalSeconds.coerceAtLeast(0)

        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remainingSeconds = seconds % 60

        return String.format(
            Locale.US,
            "%02d:%02d:%02d",
            hours,
            minutes,
            remainingSeconds
        )
    }

    // Calculates progress towards a fitness goal.
    fun calculateProgress(
        steps: Int,
        goal: Float
    ): Float {
        if (goal <= 0f) return 0f

        return (steps / goal).coerceIn(0f, 1f)
    }
}