package com.ramesh.fatiguepoc.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ramesh.fatiguepoc.ml.FatigueState
import com.ramesh.fatiguepoc.ml.FatigueStatus
import com.ramesh.fatiguepoc.service.FatigueService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FatigueViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(FatigueState())
    val uiState: StateFlow<FatigueState> = _uiState.asStateFlow()

    private var fatigueService: FatigueService? = null
    private var isBound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as FatigueService.LocalBinder
            fatigueService = binder.getService()
            isBound = true
            
            viewModelScope.launch {
                fatigueService?.fatigueState?.collect { state ->
                    _uiState.value = state
                }
            }
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isBound = false
            fatigueService = null
        }
    }

    fun startService(context: Context) {
        val intent = Intent(context, FatigueService::class.java)
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    }

    fun unbindService(context: Context) {
        if (isBound) {
            context.unbindService(connection)
            isBound = false
        }
    }

    fun updateState(state: FatigueState) {
        _uiState.value = state
    }

    fun startCalibration() {
        _uiState.value = _uiState.value.copy(status = FatigueStatus.CALIBRATING)
    }

    fun finishCalibration() {
        val state = _uiState.value
        val avgEar = (state.leftEar + state.rightEar) / 2.0
        val newThreshold = (avgEar * 0.55).coerceIn(0.14, 0.20)
        
        _uiState.value = state.copy(
            status = FatigueStatus.NORMAL,
            earThreshold = newThreshold
        )
    }
}
