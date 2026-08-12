package com.astroweather.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.astroweather.data.model.PointerTarget

class SkyPointerViewModelFactory(
    private val application: Application,
    private val target: PointerTarget
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SkyPointerViewModel::class.java)) {
            return SkyPointerViewModel(application, target) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
