package com.astroweather.data.local

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.TimeoutCancellationException
import java.net.ConnectException
import java.net.UnknownHostException

object NetworkMonitor {

    fun isConnected(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun friendlyMessage(e: Exception): String = when (e) {
        is UnknownHostException, is ConnectException -> "no internet connection"
        is SecurityException -> "location permission required"
        is TimeoutCancellationException -> "location unavailable"
        else -> when {
            e.message?.contains("unable to determine location", ignoreCase = true) == true -> "location unavailable"
            e.message?.contains("host", ignoreCase = true) == true -> "no internet connection"
            else -> "unable to load data"
        }
    }
}
