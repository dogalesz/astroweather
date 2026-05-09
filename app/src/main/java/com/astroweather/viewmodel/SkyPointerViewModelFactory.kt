package com.astroweather.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class SkyPointerViewModelFactory(
    private val application: Application,
    private val targetAz: Double,
    private val targetAlt: Double
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SkyPointerViewModel::class.java)) {
            return SkyPointerViewModel(application, targetAz, targetAlt) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
