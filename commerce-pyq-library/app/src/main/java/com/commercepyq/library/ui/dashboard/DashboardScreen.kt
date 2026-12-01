package com.commercepyq.library.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.data.local.entity.SubjectWithCount
import com.commercepyq.library.ui.components.EmptyStateCard
import com.commercepyq.library.ui.components.MetadataBadge
import com.commercepyq.library.ui.components.PaperListCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenCategory: (PaperType) -> Unit,
    onOpenSubject: (PaperType, Long, String) -> Unit,
    onOpenPaper: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Commerce PYQ Library",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Class 12 Commerce • Bihar Board (2015–2025)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                    IconButton(onClick = onOpenAdmin) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = "Admin Upload Panel"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Global Search Bar
            item {
                Surface(
                    onClick = onOpenSearch,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Search \"Accountancy 2025\", \"Economics 2023\"...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary Library Categories (PYQ, Model Papers, Guess Papers)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Study Sections",
                        style = MaterialTheme.typography.titleMedium
                    )

                    CategoryHeroCard(
                        title = "Previous Year Questions (PYQ)",
                        subtitle = if (state.pyqCount > 0) {
                            "${state.pyqCount} published paper${if (state.pyqCount == 1) "" else "s"} organized by subject & year"
                        } else {
                            "Upload and publish PYQ PDFs in Admin Panel"
                        },
                        badgeText = if (state.pyqCount > 0) "${state.pyqCount} Papers" else "Ready",
                        icon = Icons.Outlined.LibraryBooks,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        onClick = { onOpenCategory(PaperType.PYQ) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecondaryCategoryCard(
                            title = "Model Papers",
                            count = state.modelPaperCount,
                            icon = Icons.Outlined.AutoStories,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onOpenCategory(PaperType.MODEL_PAPER) },
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryCategoryCard(
                            title = "Guess Papers",
                            count = state.guessPaperCount,
                            icon = Icons.Outlined.Quiz,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = { onOpenCategory(PaperType.GUESS_PAPER) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Dynamic Available Subjects (Only subjects with published papers)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Available PYQ Subjects",
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (state.availablePyqSubjects.isEmpty()) {
                        EmptyStateCard(
                            title = "No Subjects Published Yet",
                            subtitle = "Subjects appear automatically once PDFs are analyzed and published from the Admin Panel."
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.availablePyqSubjects, key = { it.id }) { subject ->
                                SubjectChipCard(
                                    subject = subject,
                                    onClick = {
                                        onOpenSubject(PaperType.PYQ, subject.id, subject.subjectName)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Recently Added Published Papers
            item {
                Text(
                    text = "Recently Added Papers",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.recentlyAdded.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Your Library is Empty",
                        subtitle = "Tap the Admin icon in the top bar to batch-upload Class 12 Commerce PDFs."
                    )
                }
            } else {
                items(state.recentlyAdded, key = { it.paper.id }) { item ->
                    PaperListCard(
                        item = item,
                        onClick = { onOpenPaper(item.paper.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryHeroCard(
    title: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(36.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    MetadataBadge(
                        text = badgeText,
                        containerColor = contentColor.copy(alpha = 0.14f),
                        contentColor = contentColor
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun SecondaryCategoryCard(
    title: String,
    count: Int,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor
            )
            MetadataBadge(
                text = if (count > 0) "$count Paper${if (count == 1) "" else "s"}" else "Coming Soon",
                containerColor = contentColor.copy(alpha = 0.14f),
                contentColor = contentColor
            )
        }
    }
}

@Composable
private fun SubjectChipCard(
    subject: SubjectWithCount,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Book,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = subject.subjectName,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "${subject.paperCount} paper${if (subject.paperCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
