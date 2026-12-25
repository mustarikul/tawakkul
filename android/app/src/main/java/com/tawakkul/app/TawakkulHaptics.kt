package com.tawakkul.app

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Semantic Material 3 Expressive haptic feedback helper.
 * Uses Android's expressive system haptic primitives (API 30–34+) with clean
 * fallbacks for API 26–29 so every interactive surface feels tailored to its action.
 */
object TawakkulHaptics {

    /** Subtle crisp tick for bottom nav switches, tone preview taps, and scrub ticks. */
    fun tick(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_START
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code)
    }

    /** Light tactile click for segmented pills, chips, toggles, and accordion expand/collapse. */
    fun segment(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    /** Firm intentional press for primary actions (GPS, Preview notification, Check/Download update). */
    fun press(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    /** Celebratory confirmation pulse for In Time logging, Qibla alignment, and completed downloads. */
    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    /** Distinct lower-energy double/reject cue for Missed status or error feedback. */
    fun reject(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(code)
    }

    /** Semantic feedback tailored to each prayer tracking status. */
    fun forStatus(view: View, status: PrayerStatus) {
        when (status) {
            PrayerStatus.IN_TIME -> confirm(view)
            PrayerStatus.QAZA -> press(view)
            PrayerStatus.MISSED -> reject(view)
        }
    }
}
