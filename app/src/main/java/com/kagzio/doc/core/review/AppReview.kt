package com.kagzio.doc.core.review

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import com.google.android.play.core.review.ReviewManagerFactory
import com.kagzio.doc.core.util.openRateAppLink

/** Shares one launch decision across navigation and Activity recreation. */
object AppReview {
    private var checkedThisSession = false
    private var inFlight = false

    fun onHomeOpened(context: Context, stillOnHome: () -> Boolean) {
        if (checkedThisSession) return
        checkedThisSession = true
        val prefs = context.applicationContext.getSharedPreferences("app_review", Context.MODE_PRIVATE)
        val hasOpenedBefore = prefs.getBoolean("has_opened_home", false)
        prefs.edit().putBoolean("has_opened_home", true).apply()
        if (hasOpenedBefore && kotlin.random.Random.nextFloat() < 0.2f) {
            request(context, canShow = stillOnHome)
        }
    }

    fun rateApp(context: Context) = request(context, fallback = { openRateAppLink(context) })

    private fun request(context: Context, canShow: () -> Boolean = { true }, fallback: () -> Unit = {}) {
        if (inFlight) return
        val activity = context.findActivity()
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            fallback()
            return
        }
        inFlight = true
        try {
            val manager = ReviewManagerFactory.create(context.applicationContext)
            manager.requestReviewFlow().addOnCompleteListener { result ->
                if (!result.isSuccessful) {
                    inFlight = false
                    fallback()
                } else if (activity.isFinishing || activity.isDestroyed || !canShow() || !activity.hasWindowFocus()) {
                    inFlight = false
                } else {
                    try {
                        manager.launchReviewFlow(activity, result.result).addOnCompleteListener { flow ->
                            inFlight = false
                            // Completion does not tell us whether a review was displayed/submitted.
                            if (!flow.isSuccessful) fallback()
                        }
                    } catch (_: Exception) {
                        inFlight = false
                        fallback()
                    }
                }
            }
        } catch (_: Exception) {
            inFlight = false
            fallback()
        }
    }

    private fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> if (baseContext !== this) baseContext.findActivity() else null
        else -> null
    }
}
