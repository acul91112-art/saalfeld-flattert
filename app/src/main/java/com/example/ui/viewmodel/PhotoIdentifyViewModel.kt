package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import java.net.UnknownHostException

sealed interface PhotoStage {
    data object Idle : PhotoStage
    data class Identifying(val bitmap: Bitmap) : PhotoStage
    data class ManualPicker(
        val bitmap: Bitmap,
        val infoMessage: String?,
        val suggestedSpecies: List<BirdSpecies> = emptyList()
    ) : PhotoStage

    data class Confirmation(
        val bitmap: Bitmap,
        val species: BirdSpecies,
        val previousCount: Int,
        val aiConfidence: Int?,
        val aiReasoning: String?,
        val alternatives: List<BirdSpecies>,
        val source: SightingSource,
        val isSaving: Boolean = false,
        val saveError: String? = null
    ) : PhotoStage {
        val isUncertainAiMatch: Boolean
            get() = aiConfidence != null && aiConfidence < UNCERTAIN_CONFIDENCE_THRESHOLD
    }

    companion object {
        const val UNCERTAIN_CONFIDENCE_THRESHOLD = 70
    }
}

class PhotoIdentifyViewModel(
    private val aiIdentifier: AiBirdIdentifier = AiBirdIdentifier()
) : ViewModel() {

    private val _stage = MutableStateFlow<PhotoStage>(PhotoStage.Idle)
    val stage: StateFlow<PhotoStage> = _stage.asStateFlow()

    fun analyzePhoto(
        bitmap: Bitmap,
        birdsWithProgress: List<BirdWithProgress>,
        context: Context? = null
    ) {
        if (context != null && !isNetworkAvailable(context)) {
            _stage.value = PhotoStage.ManualPicker(
                bitmap = bitmap,
                infoMessage = "Keine Internetverbindung erkannt. Für die KI-Bestimmung wird Internet benötigt – wähle die Vogelart manuell aus dem Thüringer Register."
            )
            return
        }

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
                    val suggestions = buildList {
                        if (matched != null) add(matched)
                        addAll(result.candidateNames)
                    }.distinctBy { it.id }.take(3)
                    val hint = when {
                        !result.isBirdDetected ->
                            "Kein Vogel eindeutig erkannt. Bitte wähle die Art manuell aus dem Thüringer Register."
                        matched == null && !result.rawSuggestedGermanName.isNullOrBlank() ->
                            "KI-Vermutung „${result.rawSuggestedGermanName}“ konnte nicht eindeutig zugeordnet werden (${result.confidencePercent}%). Bitte wähle direkt im Register."
                        else ->
                            "Unsichere Erkennung (${result.confidencePercent}%). Bitte prüfe die Vorschläge oder wähle direkt aus dem Register."
                    }
                    _stage.value = PhotoStage.ManualPicker(
                        bitmap = bitmap,
                        infoMessage = hint,
                        suggestedSpecies = suggestions
                    )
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
                val msg = formatAiErrorMessage(e)
                _stage.value = PhotoStage.ManualPicker(
                    bitmap,
                    msg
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
        val suggestions = if (current is PhotoStage.Confirmation) {
            (listOf(current.species) + current.alternatives).distinctBy { it.id }
        } else {
            emptyList()
        }
        _stage.value = PhotoStage.ManualPicker(
            bitmap = bitmap,
            infoMessage = "Wähle die passende Vogelart aus dem Thüringer Register.",
            suggestedSpecies = suggestions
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

    fun setConfirmationSaving(saving: Boolean, errorMessage: String? = null) {
        val current = _stage.value
        if (current is PhotoStage.Confirmation) {
            _stage.value = current.copy(
                isSaving = saving,
                saveError = errorMessage
            )
        }
    }

    fun resetToCamera() {
        _stage.value = PhotoStage.Idle
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    private fun formatAiErrorMessage(e: Exception): String {
        val raw = e.message.orEmpty().lowercase()
        return when {
            e is UnknownHostException || "unable to resolve host" in raw || "network" in raw ->
                "Keine Internetverbindung für die KI-Bestimmung. Bitte wähle die Art manuell."
            "app check" in raw || "403" in raw ->
                "KI-Bestimmung derzeit wegen Firebase App Check gesperrt (bitte Debug-Token oder reCAPTCHA-Schlüssel in Firebase freigeben). Wähle die Art solange über die Suche."
            "429" in raw || "quota" in raw ->
                "KI-Kontingent vorübergehend ausgeschöpft. Bitte wähle die Art manuell oder versuche es gleich erneut."
            else ->
                "KI-Bestimmung derzeit nicht erreichbar (${e.localizedMessage ?: "Unbekannter Fehler"}). Bitte wähle die Art manuell."
        }
    }

    companion object {
        private const val TAG = "PhotoIdentifyVM"
    }
}
