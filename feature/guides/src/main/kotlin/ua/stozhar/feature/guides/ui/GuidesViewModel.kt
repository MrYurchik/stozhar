package ua.stozhar.feature.guides.ui

import android.database.SQLException
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import ua.stozhar.core.database.entity.GuideEntity
import ua.stozhar.core.model.GuideDomain
import ua.stozhar.feature.guides.data.GuideAssetRepository
import java.io.IOException

/** Immutable UI state for the emergency guides list screen. */
data class GuidesUiState(
    val isLoading: Boolean = true,
    val guides: List<GuideEntity> = emptyList(),
    val selectedDomain: GuideDomain? = null,
    val searchQuery: String = "",
    val hasError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class GuidesViewModel(
    private val repository: GuideAssetRepository,
) : ViewModel() {
    private val selectedDomain = MutableStateFlow<GuideDomain?>(null)
    private val searchQuery = MutableStateFlow("")

    private val mutableUiState = MutableStateFlow(GuidesUiState())
    val uiState: StateFlow<GuidesUiState> = mutableUiState.asStateFlow()

    init {
        syncGuides(force = false)
        observeFilteredGuides()
    }

    fun onSelectDomain(domain: GuideDomain?) {
        selectedDomain.value = domain
        mutableUiState.update { it.copy(selectedDomain = domain) }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
        mutableUiState.update { it.copy(searchQuery = query) }
    }

    fun onRetry() {
        syncGuides(force = true)
    }

    private fun syncGuides(force: Boolean) {
        mutableUiState.update { it.copy(isLoading = true, hasError = false) }
        viewModelScope.launch {
            try {
                repository.syncFromAssets(force = force)
                mutableUiState.update { it.copy(isLoading = false, hasError = false) }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: IOException) {
                handleSyncError(error)
            } catch (error: SerializationException) {
                handleSyncError(error)
            } catch (error: SQLException) {
                handleSyncError(error)
            } catch (error: IllegalStateException) {
                handleSyncError(error)
            } catch (error: IllegalArgumentException) {
                handleSyncError(error)
            }
        }
    }

    private fun handleSyncError(error: Throwable) {
        Log.e(TAG, "Failed to sync guides from assets", error)
        mutableUiState.update { it.copy(isLoading = false, hasError = true) }
    }

    private fun observeFilteredGuides() {
        viewModelScope.launch {
            combine(selectedDomain, searchQuery) { domain, query -> domain to query }
                .flatMapLatest { (domain, query) ->
                    repository.observeGuides(domain = domain, query = query)
                }.catch { error ->
                    Log.e(TAG, "Failed to observe guides", error)
                    mutableUiState.update { it.copy(isLoading = false, hasError = true) }
                }.collect { items ->
                    mutableUiState.update { it.copy(guides = items) }
                }
        }
    }

    companion object {
        private const val TAG = "GuidesViewModel"
    }

    class Factory(
        private val repository: GuideAssetRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(GuidesViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return GuidesViewModel(repository) as T
        }
    }
}
