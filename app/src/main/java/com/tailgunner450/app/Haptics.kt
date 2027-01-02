package com.tailgunner450.app

import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Single gate for every in-app buzz: button, chip, toggle, slider, tab and hold-to-confirm
 * haptics all pass through here. The Accessibility toggle in Setup ([AppSettings.haptics])
 * switches them off together; when it is off nothing calls the platform haptic feedback.
 * Defaults to on, matching Android's own touch feedback.
 */
internal fun View.gdHaptic(feedback: Int = HapticFeedbackConstants.KEYBOARD_TAP) {
    if (AppSettings.current.haptics) performHapticFeedback(feedback)
}
