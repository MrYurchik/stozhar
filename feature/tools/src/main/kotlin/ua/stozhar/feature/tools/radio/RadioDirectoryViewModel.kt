package ua.stozhar.feature.tools.radio

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import ua.stozhar.core.database.entity.RadioFrequencyEntity

/**
 * ViewModel for the offline regional radio directory (APP-505).
 *
 * On start it syncs the bundled asset into Room, then observes the rows and
 * applies the channel filter and free-text query on every change. Loading
 * failures surface as an explicit error state with retry, never as an empty
 * list.
 */
class RadioDirectoryViewModel(
    private val repository: RadioDirectoryRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(RadioDirectoryUiState())
    val uiState: StateFlow<RadioDirectoryUiState> = mutableUiState.asStateFlow()

    private var allEntries: List<RadioFrequencyEntity> = emptyList()
    private var source: RadioSourceInfo? = null
    private var query: String = ""
    private var selectedChannelId: String? = null
    private var isLoading: Boolean = true
    private var hasError: Boolean = false
    private var loadJob: Job? = null

    init {
        load(force = false)
    }

    fun onQueryChange(value: String) {
        query = value
        publish()
    }

    fun onSelectChannel(channelId: String?) {
        selectedChannelId = channelId
        publish()
    }

    fun onClearFilters() {
        query = ""
        selectedChannelId = null
        publish()
    }

    fun onRetry() {
        load(force = true)
    }

    // Boundary between storage/asset layers and the UI: any read or parse
    // failure must land in the explicit retryable error state, not crash.
    @Suppress("TooGenericExceptionCaught")
    private fun load(force: Boolean) {
        loadJob?.cancel()
        isLoading = true
        hasError = false
        publish()
        loadJob =
            viewModelScope.launch {
                try {
                    source = repository.syncFromAssets(force = force)
                    repository
                        .observeEntries()
                        .catch { error ->
                            Log.e(TAG, "Failed to observe radio frequencies", error)
                            isLoading = false
                            hasError = true
                            publish()
                        }.collect { entries ->
                            allEntries = entries
                            isLoading = false
                            hasError = false
                            publish()
                        }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    // Asset IO, serialization, Room/SQLite and parser failures all
                    // surface as the explicit error state with a retry action.
                    handleError(error)
                }
            }
    }

    private fun handleError(error: Throwable) {
        Log.e(TAG, "Failed to load radio directory", error)
        isLoading = false
        hasError = true
        publish()
    }

    private fun publish() {
        mutableUiState.value =
            buildRadioDirectoryUiState(
                allEntries = allEntries,
                source = source,
                isLoading = isLoading,
                hasError = hasError,
                filters = RadioDirectoryFilters(query = query, selectedChannelId = selectedChannelId),
            )
    }

    companion object {
        private const val TAG = "RadioDirectoryViewModel"
    }

    class Factory(
        private val repository: RadioDirectoryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(RadioDirectoryViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return RadioDirectoryViewModel(repository) as T
        }
    }
}
