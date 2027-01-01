package com.samco.trackandgraph.gps

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GpsScreenViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: GpsTraceRepository,
) : ViewModel() {
    val trace: StateFlow<GpsTrace?> = repository.trace

    init {
        viewModelScope.launch {
            val current = repository.load()
            if (current?.isRecording == true) {
                startRecording()
            }
        }
    }

    fun startRecording() {
        val intent = Intent(context, GpsRecordingService::class.java)
            .setAction(GpsRecordingService.ACTION_START)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopRecording() {
        val intent = Intent(context, GpsRecordingService::class.java)
            .setAction(GpsRecordingService.ACTION_STOP)
        context.startService(intent)
    }
}
