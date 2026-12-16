package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BirdSpecies
import com.example.data.model.BirdWithProgress
import com.example.data.model.SightingSource
import com.example.data.remote.AiBirdIdentifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PhotoStage {
    data object Idle : PhotoStage
    data class Identifying(val bitmap: Bitmap) : PhotoStage
    data class ManualPicker(
        val bitmap: Bitmap,
        val infoMessage: String?
    ) : PhotoStage

    data class Confirmation(
        val bitmap: Bitmap,
        val species: BirdSpecies,
        val previousCount: Int,
        val aiConfidence: Int?,
        val aiReasoning: String?,
        val alternatives: List<BirdSpecies>,
        val source: SightingSource
    ) : PhotoStage
}

class PhotoIdentifyViewModel(
    private val aiIdentifier: AiBirdIdentifier = AiBirdIdentifier()
) : ViewModel() {

    private val _stage = MutableStateFlow<PhotoStage>(PhotoStage.Idle)
    val stage: StateFlow<PhotoStage> = _stage.asStateFlow()

    fun analyzePhoto(bitmap: Bitmap, birdsWithProgress: List<BirdWithProgress>) {
        val catalog = birdsWithProgress.map { it.species }
        val progressById = birdsWithProgress.associateBy { it.species.id }
        _stage.value = PhotoStage.Identifying(bitmap)

        viewModelScope.launch {
            try {
                val result = aiIdentifier.identifyBird(bitmap, catalog)
                val matched = result.matchedSpecies
                if (result.isBirdDetected && matched != null && result.confidencePercent >= 30) {
                    val prevCount = progressById[matched.id]?.count ?: 0
                    _stage.value = PhotoStage.Confirmation(
                        bitmap = bitmap,
                        species = matched,
                        previousCount = prevCount,
                        aiConfidence = result.confidencePercent,
                        aiReasoning = result.reasoning,
                        alternatives = result.candidateNames,
                        source = SightingSource.PHOTO_AI
                    )
                } else {
                    val hint = if (!result.isBirdDetected) {
                        "Kein Vogel eindeutig erkannt. Bitte Art manuell aus dem Thüringer Register wählen."
                    } else {
                        "Unsichere Erkennung (${result.confidencePercent}%). Bitte wähle den Vogel direkt aus dem Register."
                    }
                    _stage.value = PhotoStage.ManualPicker(bitmap, hint)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI bird identification timed out", e)
                _stage.value = PhotoStage.ManualPicker(
                    bitmap,
                    "Zeitüberschreitung bei der KI-Bestimmung. Bitte wähle die Art manuell aus dem Register."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI bird identification failed", e)
                _stage.value = PhotoStage.ManualPicker(
                    bitmap,
                    "KI-Bestimmung derzeit nicht erreichbar (${e.localizedMessage ?: "Offline"}). Bitte wähle die Art manuell."
                )
            }
        }
    }

    fun switchToManualPicker() {
        val current = _stage.value
        val bitmap = when (current) {
            is PhotoStage.Confirmation -> current.bitmap
            is PhotoStage.ManualPicker -> current.bitmap
            is PhotoStage.Identifying -> current.bitmap
            PhotoStage.Idle -> return
        }
        _stage.value = PhotoStage.ManualPicker(
            bitmap = bitmap,
            infoMessage = "Wähle die passende Vogelart aus dem Thüringer Register."
        )
    }

    fun selectSpeciesManually(
        species: BirdSpecies,
        previousCount: Int,
        aiConfidence: Int? = null,
        aiReasoning: String? = null,
        alternatives: List<BirdSpecies> = emptyList(),
        source: SightingSource = SightingSource.PHOTO_MANUAL
    ) {
        val current = _stage.value
        val bitmap = when (current) {
            is PhotoStage.ManualPicker -> current.bitmap
            is PhotoStage.Confirmation -> current.bitmap
            is PhotoStage.Identifying -> current.bitmap
            PhotoStage.Idle -> return
        }
        _stage.value = PhotoStage.Confirmation(
            bitmap = bitmap,
            species = species,
            previousCount = previousCount,
            aiConfidence = aiConfidence,
            aiReasoning = aiReasoning,
            alternatives = alternatives,
            source = source
        )
    }

    fun resetToCamera() {
        _stage.value = PhotoStage.Idle
    }

    companion object {
        private const val TAG = "PhotoIdentifyVM"
    }
}
