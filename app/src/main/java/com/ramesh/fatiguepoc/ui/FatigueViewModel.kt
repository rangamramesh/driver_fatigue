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
        // Simple calibration: set threshold to 75% of current "open" eye EAR
        val avgEar = (state.leftEar + state.rightEar) / 2.0
        val newThreshold = (avgEar * 0.75).coerceIn(0.15, 0.30)
        
        _uiState.value = state.copy(
            status = FatigueStatus.NORMAL,
            earThreshold = newThreshold
        )
    }
}
