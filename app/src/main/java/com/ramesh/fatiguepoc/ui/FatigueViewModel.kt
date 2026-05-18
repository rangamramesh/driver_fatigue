package com.ramesh.fatiguepoc.ui

import androidx.lifecycle.ViewModel
import com.ramesh.fatiguepoc.ml.FatigueState
import com.ramesh.fatiguepoc.ml.FatigueStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FatigueViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(FatigueState())
    val uiState: StateFlow<FatigueState> = _uiState.asStateFlow()

    fun updateState(state: FatigueState) {
        _uiState.value = state
    }

    fun startCalibration() {
        _uiState.value = _uiState.value.copy(status = FatigueStatus.CALIBRATING)
    }

    fun finishCalibration() {
        val state = _uiState.value
        // More forgiving calibration: set threshold to 55% of current "open" eye EAR
        // This significantly helps users with naturally smaller eyes or when squinting.
        val avgEar = (state.leftEar + state.rightEar) / 2.0
        val newThreshold = (avgEar * 0.55).coerceIn(0.14, 0.20)
        
        _uiState.value = state.copy(
            status = FatigueStatus.NORMAL,
            earThreshold = newThreshold
        )
    }
}
