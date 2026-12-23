package com.panamatrip.app.features.update.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.panamatrip.app.di.AppContainer
import com.panamatrip.app.domain.repository.UpdateRepository
import com.panamatrip.app.domain.repository.UpdateStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Modal de actualización al abrir la app: aparece una sola vez por versión
 * nueva («Más tarde» la silencia) y su estado vive en el mismo DataStore que
 * alimenta el bloque Actualizar de Configuración.
 */
class UpdateViewModel(
    private val updateRepository: UpdateRepository,
) : ViewModel() {

    val state: StateFlow<UpdateGateState> = updateRepository.status
        .map { status ->
            when (status) {
                is UpdateStatus.Available -> UpdateGateState.Visible(
                    version = status.version,
                    notes = status.notes,
                    htmlUrl = status.htmlUrl,
                    downloadUrl = status.downloadUrl,
                    // El modal no molesta dos veces para la misma versión.
                    showGate = !status.dismissed,
                )
                else -> UpdateGateState.Hidden
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UpdateGateState.Hidden,
        )

    init {
        // Verificación silenciosa al abrir la app: sin señal el modal nunca
        // aparece y el bloque de Configuración muestra la última verificación.
        viewModelScope.launch { updateRepository.checkForUpdates() }
    }

    fun dismissUpdate() {
        val current = state.value as? UpdateGateState.Visible ?: return
        viewModelScope.launch { updateRepository.dismissUpdate(current.version) }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                UpdateViewModel(updateRepository = container.updateRepository)
            }
        }
    }
}

sealed interface UpdateGateState {
    /** Sin versión nueva (o aún sin verificación): nada que mostrar. */
    data object Hidden : UpdateGateState

    data class Visible(
        val version: String,
        val notes: String?,
        val htmlUrl: String,
        val showGate: Boolean,
        val downloadUrl: String = htmlUrl,
    ) : UpdateGateState
}
