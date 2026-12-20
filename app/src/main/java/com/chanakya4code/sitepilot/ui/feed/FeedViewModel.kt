package com.chanakya4code.sitepilot.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.chanakya4code.sitepilot.data.local.SnagTicketEntity
import com.chanakya4code.sitepilot.data.model.FeedFilter
import com.chanakya4code.sitepilot.data.model.TicketSeverity
import com.chanakya4code.sitepilot.data.model.TicketStatus
import com.chanakya4code.sitepilot.data.repository.TicketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class FeedUiState(
    val tickets: List<SnagTicketEntity> = emptyList(),
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val searchQuery: String = "",
    val totalCount: Int = 0,
    val openCount: Int = 0,
    val criticalOpenCount: Int = 0,
    val meshCount: Int = 0
)

class FeedViewModel(
    repository: TicketRepository
) : ViewModel() {
    private val selectedFilter = MutableStateFlow(FeedFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    val uiState: StateFlow<FeedUiState> = combine(
        repository.observeAllTickets(),
        selectedFilter,
        searchQuery
    ) { allTickets, filter, query ->
        val filteredByChip = when (filter) {
            FeedFilter.ALL -> allTickets
            FeedFilter.CRITICAL -> allTickets.filter { it.severity == TicketSeverity.CRITICAL.name }
            FeedFilter.HIGH -> allTickets.filter { it.severity == TicketSeverity.HIGH.name }
            FeedFilter.OPEN -> allTickets.filter { it.status != TicketStatus.RESOLVED.name }
            FeedFilter.RESOLVED -> allTickets.filter { it.status == TicketStatus.RESOLVED.name }
            FeedFilter.VIA_MESH -> allTickets.filter { it.receivedViaMesh }
        }
        val trimmedQuery = query.trim().lowercase()
        val finalTickets = if (trimmedQuery.isEmpty()) {
            filteredByChip
        } else {
            filteredByChip.filter {
                it.title.lowercase().contains(trimmedQuery) ||
                    it.locationHint.lowercase().contains(trimmedQuery) ||
                    it.category.lowercase().contains(trimmedQuery) ||
                    it.description.lowercase().contains(trimmedQuery)
            }
        }
        FeedUiState(
            tickets = finalTickets,
            selectedFilter = filter,
            searchQuery = query,
            totalCount = allTickets.size,
            openCount = allTickets.count { it.status != TicketStatus.RESOLVED.name },
            criticalOpenCount = allTickets.count {
                it.severity == TicketSeverity.CRITICAL.name && it.status != TicketStatus.RESOLVED.name
            },
            meshCount = allTickets.count { it.receivedViaMesh }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FeedUiState()
    )

    fun selectFilter(filter: FeedFilter) {
        selectedFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    class Factory(private val repository: TicketRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = FeedViewModel(repository) as T
    }
}
