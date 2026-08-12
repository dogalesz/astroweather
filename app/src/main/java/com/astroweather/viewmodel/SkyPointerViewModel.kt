package com.astroweather.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astroweather.data.local.CalibrationStore
import com.astroweather.data.model.PointerTarget
import com.astroweather.domain.AstronomyCalculator
import com.astroweather.domain.LowPassFilter
import com.astroweather.domain.ObjectSearchUseCase
import com.astroweather.domain.RadarBeeper
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import kotlin.math.abs
import kotlin.math.sqrt

class SkyPointerViewModel(
    application: Application,
    private val target: PointerTarget
) : AndroidViewModel(application) {

    private val sensorManager = application.getSystemService(SensorManager::class.java)
    private val calibrationStore = CalibrationStore(application)
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)
    private val radarBeeper = RadarBeeper()

    // Target position (refreshed periodically)
    private val _targetAz = MutableStateFlow(target.initialAzimuthDeg)
    val targetAz: StateFlow<Double> = _targetAz.asStateFlow()
    private val _targetAlt = MutableStateFlow(target.initialAltitudeDeg)
    val targetAlt: StateFlow<Double> = _targetAlt.asStateFlow()

    // Phone orientation
    private val _phoneAzimuth = MutableStateFlow(0.0)
    val phoneAzimuth: StateFlow<Double> = _phoneAzimuth.asStateFlow()
    private val _phonePitch = MutableStateFlow(0.0)
    val phonePitch: StateFlow<Double> = _phonePitch.asStateFlow()

    // Errors
    private val _azError = MutableStateFlow(0.0)
    val azError: StateFlow<Double> = _azError.asStateFlow()
    private val _altError = MutableStateFlow(0.0)
    val altError: StateFlow<Double> = _altError.asStateFlow()
    private val _totalError = MutableStateFlow(180.0)
    val totalError: StateFlow<Double> = _totalError.asStateFlow()

    // State
    private val _magneticInterference = MutableStateFlow(false)
    val magneticInterference: StateFlow<Boolean> = _magneticInterference.asStateFlow()
    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()
    private val _isCalibrated = MutableStateFlow(false)
    val isCalibrated: StateFlow<Boolean> = _isCalibrated.asStateFlow()

    // Calibration offsets
    private var azOffset = 0.0
    private var altOffset = 0.0
    private var declination = 0.0
    private var currentLat = 0.0
    private var currentLon = 0.0
    private var currentElev = 0.0
    private var hasLocation = false

    private var rotationVector: FloatArray? = null
    private var filteredOrientation: FloatArray? = null

    private var tickerJob: Job? = null

    val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            when (event.sensor.type) {
                Sensor.TYPE_ROTATION_VECTOR -> onRotationUpdate(event.values)
                Sensor.TYPE_MAGNETIC_FIELD -> onMagneticFieldUpdate(event.values)
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    init {
        viewModelScope.launch {
            loadCalibration()
            loadLocation()
        }
        radarBeeper.start(viewModelScope, _totalError, _isMuted)
    }

    private suspend fun loadCalibration() {
        calibrationStore.azOffset.first().let { azOffset = it }
        calibrationStore.altOffset.first().let { altOffset = it }
        _isCalibrated.value = azOffset != 0.0 || altOffset != 0.0
    }

    @SuppressLint("MissingPermission")
    private suspend fun loadLocation() {
        try {
            val context = getApplication<Application>()
            val hasPermission = ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (hasPermission) {
                val cancellationToken = CancellationTokenSource()
                val location = try {
                    fusedLocationClient.getCurrentLocation(
                        Priority.PRIORITY_HIGH_ACCURACY,
                        cancellationToken.token
                    ).await()
                } finally {
                    cancellationToken.cancel()
                }

                if (location != null) {
                    currentLat = location.latitude
                    currentLon = location.longitude
                    currentElev = location.altitude
                    hasLocation = true

                    val geoField = GeomagneticField(
                        currentLat.toFloat(),
                        currentLon.toFloat(),
                        currentElev.toFloat(),
                        System.currentTimeMillis()
                    )
                    declination = geoField.declination.toDouble()

                    calibrationStore.checkAndResetIfMoved(currentLat, currentLon)
                    refreshTargetPosition()
                    startTargetTicker()
                }
            }
        } catch (_: Exception) {}
    }

    private fun startTargetTicker() {
        if (target.solarBody == null && (target.raHours == null || target.declinationDeg == null)) return
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                refreshTargetPosition()
            }
        }
    }

    private fun refreshTargetPosition() {
        if (!hasLocation) return
        val info = when {
            target.solarBody != null -> AstronomyCalculator.getSolarBodyInfo(
                ObjectSearchUseCase.solarBodyToAstronomy(target.solarBody),
                currentLat,
                currentLon,
                currentElev
            )
            target.raHours != null && target.declinationDeg != null -> AstronomyCalculator.getStarInfo(
                target.raHours,
                target.declinationDeg,
                currentLat,
                currentLon,
                currentElev
            )
            else -> return
        }
        _targetAz.value = info.azimuthDeg
        _targetAlt.value = info.altitudeDeg
        computeErrors()
    }

    private fun onRotationUpdate(values: FloatArray) {
        val rotationMatrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(rotationMatrix, values)

        val orientation = FloatArray(3)
        SensorManager.getOrientation(rotationMatrix, orientation)

        filteredOrientation = LowPassFilter.filter(orientation, filteredOrientation)
        val filtered = filteredOrientation ?: return

        // Azimuth: filtered[0] is in radians, -PI to PI
        var azimuthDeg = Math.toDegrees(filtered[0].toDouble())
        azimuthDeg = (azimuthDeg + declination + 360.0) % 360.0
        azimuthDeg += azOffset

        // Pitch: filtered[1] is in radians, -PI/2 to PI/2
        // When phone is held vertically pointing at sky, pitch ~ -PI/2 → altitude ~ 90
        // Negate pitch and convert to altitude: 0° = horizon, 90° = zenith
        var altitudeDeg = -Math.toDegrees(filtered[1].toDouble())
        altitudeDeg += altOffset

        _phoneAzimuth.value = (azimuthDeg + 360.0) % 360.0
        _phonePitch.value = altitudeDeg.coerceIn(-10.0, 90.0)

        computeErrors()
    }

    private fun onMagneticFieldUpdate(values: FloatArray) {
        val magnitude = sqrt(
            values[0].toDouble() * values[0] +
            values[1].toDouble() * values[1] +
            values[2].toDouble() * values[2]
        )
        // Earth's magnetic field is typically 25-65 µT
        _magneticInterference.value = magnitude < 20.0 || magnitude > 70.0
    }

    private fun computeErrors() {
        val tAz = _targetAz.value
        val tAlt = _targetAlt.value
        val pAz = _phoneAzimuth.value
        val pAlt = _phonePitch.value

        var azErr = tAz - pAz
        if (azErr > 180.0) azErr -= 360.0
        if (azErr < -180.0) azErr += 360.0

        val altErr = tAlt - pAlt

        _azError.value = azErr
        _altError.value = altErr
        _totalError.value = sqrt(azErr * azErr + altErr * altErr)
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun calibrateWithStar(starAz: Double, starAlt: Double) {
        // The user points at a known star and we compute the offset
        val currentPhoneAz = _phoneAzimuth.value - azOffset // raw phone az
        val currentPhoneAlt = _phonePitch.value - altOffset // raw phone alt

        azOffset = starAz - currentPhoneAz
        altOffset = starAlt - currentPhoneAlt

        _isCalibrated.value = true

        viewModelScope.launch {
            calibrationStore.saveCalibration(azOffset, altOffset, currentLat, currentLon)
        }
    }

    fun clearCalibration() {
        azOffset = 0.0
        altOffset = 0.0
        _isCalibrated.value = false
        viewModelScope.launch { calibrationStore.clear() }
    }

    fun getCalibrationStarInfo(raHours: Double, decDeg: Double): AstronomyCalculator.CelestialInfo {
        return AstronomyCalculator.getStarInfo(raHours, decDeg, currentLat, currentLon, currentElev)
    }

    override fun onCleared() {
        super.onCleared()
        radarBeeper.stop()
        tickerJob?.cancel()
    }
}
