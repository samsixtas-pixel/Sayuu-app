package tz.sayuu.app.ui.common

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

object UiAnimations {

    fun animationsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachPressFeedback(view: View) {
        view.setOnTouchListener { v, event ->
            if (!animationsEnabled()) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.96f).scaleY(0.96f)
                        .setDuration(150L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1.0f).scaleY(1.0f)
                        .setDuration(150L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
            }
            false
        }
    }

    fun animateCollectFab(view: View) {
        if (!animationsEnabled()) return
        view.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(90L)
            .withEndAction {
                view.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(160L)
                    .setInterpolator(OvershootInterpolator(1.8f))
                    .start()
            }
            .start()
    }

    fun shakeError(view: View) {
        if (!animationsEnabled()) return
        val d = view.resources.displayMetrics.density
        ObjectAnimator.ofFloat(
            view,
            View.TRANSLATION_X,
            0f, -8f * d, 8f * d, -6f * d, 6f * d, -3f * d, 0f
        ).apply {
            duration = 250L
            start()
        }
    }

    fun animateFadeSlideIn(view: View, delayMs: Long = 0L) {
        if (!animationsEnabled()) {
            view.alpha = 1f
            view.translationY = 0f
            return
        }
        val offset = 14f * view.resources.displayMetrics.density
        view.alpha = 0f
        view.translationY = offset
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delayMs)
            .setDuration(240L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun animateSplash(logo: View, wordmark: View, subtitle: View) {
        if (!animationsEnabled()) return
        logo.alpha = 0f
        logo.scaleX = 0.86f
        logo.scaleY = 0.86f
        logo.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(280L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        animateFadeSlideIn(wordmark, 80L)
        animateFadeSlideIn(subtitle, 140L)
    }
}
