package com.commercepyq.library.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.ui.components.EmptyStateCard
import com.commercepyq.library.ui.components.PaperListCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onOpenPaper: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filters = state.filters
    val hasActiveFilters = filters.query.isNotBlank() ||
        filters.selectedType != null ||
        filters.selectedSubjectId != null ||
        filters.selectedYear != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Library") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (hasActiveFilters) {
                        TextButton(onClick = viewModel::clearAllFilters) {
                            Text("Reset")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            OutlinedTextField(
                value = filters.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("e.g. Accountancy 2025, Economics 2023") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (filters.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            // Paper Type filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PaperType.entries) { type ->
                    FilterChip(
                        selected = filters.selectedType == type,
                        onClick = { viewModel.toggleType(type) },
                        label = { Text(type.displayName) }
                    )
                }
            }

            // Dynamic Subject filter chips
            if (state.availableSubjects.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.availableSubjects, key = { it.id }) { subject ->
                        FilterChip(
                            selected = filters.selectedSubjectId == subject.id,
                            onClick = { viewModel.toggleSubject(subject.id) },
                            label = { Text(subject.subjectName) }
                        )
                    }
                }
            }

            // Dynamic Year filter chips
            if (state.availableYears.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.availableYears, key = { "yr_$it" }) { year ->
                        FilterChip(
                            selected = filters.selectedYear == year,
                            onClick = { viewModel.toggleYear(year) },
                            label = { Text(year.toString()) }
                        )
                    }
                }
            }

            Text(
                text = "${state.results.size} matching paper${if (state.results.size == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.results.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Matching Papers",
                            subtitle = "Try a different subject or year filter.",
                            icon = Icons.Outlined.Search
                        )
                    }
                } else {
                    items(state.results, key = { it.paper.id }) { item ->
                        PaperListCard(
                            item = item,
                            onClick = { onOpenPaper(item.paper.id) }
                        )
                    }
                }
            }
        }
    }
}
