package com.chirag.scanapp.core.time

import javax.inject.Inject
import javax.inject.Singleton

interface Clock {
    fun now(): Long
}

@Singleton
class SystemClock @Inject constructor() : Clock {
    override fun now(): Long = System.currentTimeMillis()
}
