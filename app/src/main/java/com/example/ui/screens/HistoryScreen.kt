package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkMetadataExtractor
import com.example.data.local.UploadHistoryEntity
import com.example.ui.theme.CodeSmallStyle
import com.example.ui.theme.DevTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistoryFilter(val label: String) {
    ALL("All"),
    SUCCEEDED("Uploaded"),
    FAILED("Failed"),
}

@Composable
fun HistoryScreen(
    history: List<UploadHistoryEntity>,
    showClearDialog: Boolean,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onRequestClearAll: () -> Unit,
    onDismissClearAll: () -> Unit,
    onConfirmClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val devColors = DevTheme.colors
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }

    val filteredItems = remember(history, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> history
            HistoryFilter.SUCCEEDED -> history.filter { it.status == "SUCCESS" || it.status == "UPDATED" }
            HistoryFilter.FAILED -> history.filter { it.status == "FAILED" }
        }
    }

    val dateFormatter = remember {
        SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Filter + clear bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = devColors.successContainer,
                                selectedLabelColor = devColors.onSuccessContainer,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selectedFilter == filter,
                                borderColor = devColors.borderMuted,
                                selectedBorderColor = devColors.success.copy(alpha = 0.55f),
                            ),
                            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
                        )
                    }
                }

                if (history.isNotEmpty()) {
                    IconButton(
                        onClick = onRequestClearAll,
                        modifier = Modifier.testTag("clear_all_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_all_history),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredItems.isEmpty()) {
                EmptyHistoryState(
                    hasAnyRecords = history.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("history_list"),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = filteredItems, key = { it.id }) { item ->
                        UploadHistoryCard(
                            item = item,
                            formattedDate = dateFormatter.format(Date(item.timestamp)),
                            onOpenUrl = onOpenUrl,
                            onCopyUrl = onCopyUrl,
                            onDelete = { onDeleteItem(item.id) },
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = onDismissClearAll,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = {
                Text(
                    text = "Clear upload history?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = "This only removes the local log saved on your phone. Files already uploaded to GitHub will remain untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmClearAll,
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text(
                        text = "Clear All",
                        color = devColors.danger,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissClearAll) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
        )
    }
}

@Composable
private fun UploadHistoryCard(
    item: UploadHistoryEntity,
    formattedDate: String,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val devColors = DevTheme.colors
    val isFailed = item.status == "FAILED"
    val isUpdated = item.status == "UPDATED"
    val url = item.htmlUrl

    val badgeColor = when {
        isFailed -> devColors.dangerContainer
        isUpdated -> devColors.infoContainer
        else -> devColors.successContainer
    }
    val badgeBorder = when {
        isFailed -> devColors.danger.copy(alpha = 0.5f)
        isUpdated -> devColors.info.copy(alpha = 0.5f)
        else -> devColors.success.copy(alpha = 0.45f)
    }
    val badgeTextColor = when {
        isFailed -> devColors.onDangerContainer
        isUpdated -> devColors.onInfoContainer
        else -> devColors.onSuccessContainer
    }

    Surface(
        onClick = { if (!url.isNullOrBlank()) onOpenUrl(url) },
        enabled = !url.isNullOrBlank(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, devColors.borderMuted),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_item_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor,
                    border = BorderStroke(1.dp, badgeBorder),
                ) {
                    Text(
                        text = when (item.status) {
                            "UPDATED" -> "UPDATED"
                            "FAILED" -> "FAILED"
                            else -> "UPLOADED"
                        },
                        style = CodeSmallStyle,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }

                Text(
                    text = formattedDate,
                    style = CodeSmallStyle,
                    color = devColors.textTertiary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.repoOwner}/${item.repoName} @ ${item.branch}",
                        style = CodeSmallStyle,
                        color = devColors.info,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = item.repoPath,
                        style = CodeSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = ApkMetadataExtractor.formatFileSize(item.fileSizeBytes),
                    style = CodeSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!item.packageName.isNullOrBlank()) {
                    Text(
                        text = buildString {
                            append("• ").append(item.packageName)
                            item.versionName?.let { append(" v").append(it) }
                        },
                        style = CodeSmallStyle,
                        color = devColors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }

            if (isFailed && !item.errorSummary.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = devColors.canvasInset,
                    border = BorderStroke(1.dp, devColors.danger.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = item.errorSummary,
                        style = CodeSmallStyle,
                        color = devColors.onDangerContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }

            // Footer actions (48dp touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!url.isNullOrBlank()) {
                    Text(
                        text = "Tap card to open on GitHub",
                        style = MaterialTheme.typography.bodySmall,
                        color = devColors.textTertiary,
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!url.isNullOrBlank()) {
                        IconButton(onClick = { onCopyUrl(url) }) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_url),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(onClick = { onOpenUrl(url) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.cd_open_url),
                                tint = devColors.info,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_history),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHistoryState(
    hasAnyRecords: Boolean,
    modifier: Modifier = Modifier,
) {
    val devColors = DevTheme.colors
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, devColors.borderMuted),
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = devColors.info,
                modifier = Modifier
                    .padding(18.dp)
                    .size(36.dp),
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasAnyRecords) "No matching entries" else stringResource(R.string.empty_history_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (hasAnyRecords) {
                "Try switching the filter chip above to view all local upload logs."
            } else {
                stringResource(R.string.empty_history_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
