package com.chirag.scanapp.presentation.scanner

import android.content.Intent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds an external "open with" intent (PDF/CSV) delivered to [MainActivity] while the app may be
 * running on any screen. [AppNavGraph] consumes it exactly once and hands the URI to
 * [ImportViewModel.onFilesPicked] so the file is imported and opened in the document screen just
 * like the in-app Upload button.
 */
@Singleton
class ExternalOpenIntentHolder @Inject constructor() {
    private val _intent = MutableStateFlow<Intent?>(null)
    val intent: StateFlow<Intent?> = _intent.asStateFlow()

    fun submit(intent: Intent?) {
        _intent.value = intent
    }

    fun consume() {
        _intent.value = null
    }
}
