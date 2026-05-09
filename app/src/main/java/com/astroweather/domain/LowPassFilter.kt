package com.astroweather.domain

object LowPassFilter {
    fun filter(input: FloatArray, output: FloatArray?, alpha: Float = 0.15f): FloatArray {
        if (output == null) return input.copyOf()
        return FloatArray(input.size) { i ->
            output[i] + alpha * (input[i] - output[i])
        }
    }
}
