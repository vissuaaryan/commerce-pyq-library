package com.commercepyq.library.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.ui.components.EmptyStateCard
import com.commercepyq.library.ui.components.PaperListCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySubjectsScreen(
    paperType: PaperType,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
    onSelectSubject: (Long, String) -> Unit
) {
    val subjects by viewModel.observeSubjects(paperType)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(paperType.displayName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (subjects.isEmpty()) {
                item {
                    val emptyMsg = when (paperType) {
                        PaperType.PYQ -> "Loading Bihar Board PYQ papers..."
                        PaperType.MODEL_PAPER -> "Model Papers coming soon. Admins can upload Model Paper PDFs anytime from the Admin Panel."
                        PaperType.GUESS_PAPER -> "Guess Papers coming soon. Admins can upload Guess Paper PDFs anytime from the Admin Panel."
                    }
                    EmptyStateCard(
                        title = "No ${paperType.displayName} Available",
                        subtitle = emptyMsg
                    )
                }
            } else {
                items(subjects, key = { it.id }) { subject ->
                    Card(
                        onClick = { onSelectSubject(subject.id, subject.subjectName) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Book,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subject.subjectName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val codeLabel = subject.subjectCode?.let { " • Code $it" }.orEmpty()
                                Text(
                                    text = "${subject.paperCount} paper${if (subject.paperCount == 1) "" else "s"}$codeLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryYearsScreen(
    paperType: PaperType,
    subjectId: Long,
    subjectName: String,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
    onSelectYear: (Int) -> Unit
) {
    val years by viewModel.observeYears(paperType, subjectId)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(subjectName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${paperType.displayName} • Select Year",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (years.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Years Available",
                        subtitle = "No published papers found for $subjectName."
                    )
                }
            } else {
                items(years, key = { it.year }) { yearItem ->
                    Card(
                        onClick = { onSelectYear(yearItem.year) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = yearItem.year.toString(),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "${yearItem.paperCount} paper${if (yearItem.paperCount == 1) "" else "s"} available",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryPapersScreen(
    paperType: PaperType,
    subjectId: Long,
    subjectName: String,
    year: Int,
    viewModel: LibraryViewModel,
    onBack: () -> Unit,
    onOpenPaper: (Long) -> Unit
) {
    val papers by viewModel.observePapers(paperType, subjectId, year)
        .collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("$subjectName ($year)", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = paperType.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (papers.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Papers Found",
                        subtitle = "No published papers found for $subjectName ($year)."
                    )
                }
            } else {
                items(papers, key = { it.paper.id }) { item ->
                    PaperListCard(
                        item = item,
                        onClick = { onOpenPaper(item.paper.id) }
                    )
                }
            }
        }
    }
}
