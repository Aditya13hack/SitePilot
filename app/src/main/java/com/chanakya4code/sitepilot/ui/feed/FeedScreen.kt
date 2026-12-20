package com.chanakya4code.sitepilot.ui.feed

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chanakya4code.sitepilot.data.model.FeedFilter
import com.chanakya4code.sitepilot.ui.components.TicketCard
import com.chanakya4code.sitepilot.ui.theme.CardSurface
import com.chanakya4code.sitepilot.ui.theme.CriticalBorder
import com.chanakya4code.sitepilot.ui.theme.CriticalCrimson
import com.chanakya4code.sitepilot.ui.theme.CriticalTint
import com.chanakya4code.sitepilot.ui.theme.Forest
import com.chanakya4code.sitepilot.ui.theme.ForestBorder
import com.chanakya4code.sitepilot.ui.theme.ForestDeep
import com.chanakya4code.sitepilot.ui.theme.ForestTint
import com.chanakya4code.sitepilot.ui.theme.HairlineBorder
import com.chanakya4code.sitepilot.ui.theme.InkPrimary
import com.chanakya4code.sitepilot.ui.theme.InkSecondary
import com.chanakya4code.sitepilot.ui.theme.InkTertiary
import com.chanakya4code.sitepilot.ui.theme.LinenCanvas
import com.chanakya4code.sitepilot.ui.theme.LinenHeaderTop
import com.chanakya4code.sitepilot.ui.theme.SandstoneWell
import com.chanakya4code.sitepilot.ui.theme.StrongBorder
import com.chanakya4code.sitepilot.ui.theme.Terracotta
import com.chanakya4code.sitepilot.ui.theme.TerracottaBorder
import com.chanakya4code.sitepilot.ui.theme.TerracottaDeep
import com.chanakya4code.sitepilot.ui.theme.TerracottaTint

@Composable
fun FeedScreen(
    viewModel: FeedViewModel,
    onTicketClick: (String) -> Unit,
    onNewSnagClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LinenCanvas,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNewSnagClick()
                },
                containerColor = Terracotta,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 4.dp,
                    pressedElevation = 2.dp
                ),
                shape = RoundedCornerShape(16.dp),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = {
                    Text(
                        text = "New Snag",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Subtle warm gradient executive summary band
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(LinenHeaderTop.copy(alpha = 0.55f), LinenCanvas)
                        )
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    SummaryMetricTile(
                        label = "Open",
                        value = state.openCount.toString(),
                        icon = Icons.AutoMirrored.Rounded.FactCheck,
                        accent = TerracottaDeep,
                        bg = TerracottaTint,
                        border = TerracottaBorder,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "Critical",
                        value = state.criticalOpenCount.toString(),
                        icon = Icons.Rounded.PriorityHigh,
                        accent = CriticalCrimson,
                        bg = CriticalTint,
                        border = CriticalBorder,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMetricTile(
                        label = "Synced",
                        value = state.meshCount.toString(),
                        icon = Icons.Rounded.SyncAlt,
                        accent = ForestDeep,
                        bg = ForestTint,
                        border = ForestBorder,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Crisp elevated daylight search field
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CardSurface,
                    shadowElevation = 1.dp,
                    border = BorderStroke(0.75.dp, HairlineBorder)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = {
                            Text(
                                text = "Search by defect, zone, pillar, or trade",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkTertiary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = InkTertiary
                            )
                        },
                        trailingIcon = {
                            AnimatedVisibility(
                                visible = state.searchQuery.isNotEmpty(),
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = InkSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = CardSurface,
                            unfocusedContainerColor = CardSurface,
                            focusedBorderColor = Terracotta,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                            cursorColor = Terracotta
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Filter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeedFilter.entries.forEach { filter ->
                    val selected = filter == state.selectedFilter
                    val label = if (filter == FeedFilter.ALL && state.totalCount > 0) {
                        "${filter.label} (${state.totalCount})"
                    } else {
                        filter.label
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFilter(filter) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardSurface,
                            labelColor = InkSecondary,
                            selectedContainerColor = if (filter == FeedFilter.VIA_MESH || filter == FeedFilter.RESOLVED) {
                                ForestTint
                            } else {
                                InkPrimary
                            },
                            selectedLabelColor = if (filter == FeedFilter.VIA_MESH || filter == FeedFilter.RESOLVED) {
                                ForestDeep
                            } else {
                                Color.White
                            }
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = HairlineBorder,
                            selectedBorderColor = if (filter == FeedFilter.VIA_MESH || filter == FeedFilter.RESOLVED) {
                                ForestBorder
                            } else {
                                InkPrimary
                            },
                            borderWidth = 0.85.dp
                        )
                    )
                }
            }

            // Section header
            if (state.tickets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "FIELD LOG",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkTertiary
                    )
                    Text(
                        text = "${state.tickets.size} ${if (state.tickets.size == 1) "record" else "records"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }

            if (state.tickets.isEmpty()) {
                EmptyFeedState(
                    isFiltered = state.totalCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = 104.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = state.tickets, key = { it.ticketId }) { ticket ->
                        TicketCard(
                            ticket = ticket,
                            onClick = { onTicketClick(ticket.ticketId) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(bg, RoundedCornerShape(12.dp))
            .border(0.85.dp, border, RoundedCornerShape(12.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent.copy(alpha = 0.85f)
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent.copy(alpha = 0.8f),
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFeatureSettings = "tnum"
            ),
            color = accent
        )
    }
}

@Composable
private fun EmptyFeedState(
    isFiltered: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CardSurface,
            shadowElevation = 1.dp,
            border = BorderStroke(0.85.dp, HairlineBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(if (isFiltered) SandstoneWell else TerracottaTint, RoundedCornerShape(14.dp))
                        .border(
                            0.85.dp,
                            if (isFiltered) StrongBorder else TerracottaBorder,
                            RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFiltered) Icons.Rounded.FilterListOff else Icons.AutoMirrored.Rounded.FactCheck,
                        contentDescription = null,
                        tint = if (isFiltered) InkSecondary else Terracotta,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (isFiltered) "No matching records" else "No snag reports yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isFiltered) {
                        "Adjust your active filter or search term to view other inspection records."
                    } else {
                        "Record your first defect photo and voice note. Nearby crew devices automatically synchronize offline over Wi-Fi Direct and Bluetooth."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
