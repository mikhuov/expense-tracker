package io.github.mikhuov.expenses.support

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import io.github.mikhuov.expenses.features.app.Haptic
import io.github.mikhuov.expenses.features.app.Haptics

@Composable
fun HapticsPlayer(haptics: Haptics) {
    val view = LocalView.current
    LaunchedEffect(haptics, view) {
        haptics.requests.collect { haptic -> view.performHapticFeedback(haptic.feedback()) }
    }
}

private fun Haptic.feedback(): Int = when (this) {
    Haptic.Success -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
    Haptic.Impact -> HapticFeedbackConstants.LONG_PRESS
}
