package com.tawakkul.app

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.RequiresApi

/**
 * Semantic Material 3 Expressive haptic feedback helper.
 * Uses crisp Vibrator composition primitives (API 30+) so discrete Settings buttons,
 * chips, toggles, and segmented pills feel unmistakably firm and responsive on Pixel
 * hardware while honoring the system touch-feedback toggle.
 */
object TawakkulHaptics {

    private fun getVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private fun hapticsEnabled(context: Context): Boolean = runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0
    }.getOrDefault(true)

    @RequiresApi(Build.VERSION_CODES.R)
    private fun playComposition(
        view: View,
        fallbackConst: Int,
        build: VibrationEffect.Composition.() -> Unit
    ) {
        val ctx = view.context
        if (!hapticsEnabled(ctx)) return
        val vib = getVibrator(ctx)
        if (vib != null && vib.hasVibrator()) {
            val ok = runCatching {
                val comp = VibrationEffect.startComposition().apply(build).compose()
                vib.vibrate(comp)
                true
            }.getOrDefault(false)
            if (ok) return
        }
        view.performHapticFeedback(fallbackConst)
    }

    /** Crisp tick for nav tab switches, scroll/slider steps, and clear actions. */
    fun tick(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            playComposition(view, fallback) {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.72f)
            }
        } else {
            view.performHapticFeedback(fallback)
        }
    }

    /** Firm tactile click for Settings pills, chips, toggles, tones, and dropdown rows. */
    fun segment(view: View) {
        val fallback = HapticFeedbackConstants.VIRTUAL_KEY
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            playComposition(view, fallback) {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f)
            }
        } else {
            view.performHapticFeedback(fallback)
        }
    }

    /** Strong intentional press for primary actions (GPS, Preview, Update, Export/Restore). */
    fun press(view: View) {
        val fallback = HapticFeedbackConstants.VIRTUAL_KEY
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            playComposition(view, fallback) {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f)
            }
        } else {
            view.performHapticFeedback(fallback)
        }
    }

    /** Distinct upbeat double-pulse for In Time logging, Qibla alignment, and completed tasks. */
    fun confirm(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            playComposition(view, fallback) {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.65f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 55)
            }
        } else {
            view.performHapticFeedback(fallback)
        }
    }

    /** Distinct heavier double-thud for Missed status, locked taps, or errors. */
    fun reject(view: View) {
        val fallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            playComposition(view, fallback) {
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.95f)
                addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.70f, 65)
            }
        } else {
            view.performHapticFeedback(fallback)
        }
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
