package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ApkMetadataExtractor
import com.example.data.github.UploadStage
import com.example.ui.UploadUiStatus
import com.example.ui.theme.CodeBodyStyle
import com.example.ui.theme.CodeSmallStyle
import com.example.ui.theme.DevTheme
import java.util.Locale

@Composable
fun UploadStatusSection(
    status: UploadUiStatus,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = status != UploadUiStatus.Idle,
        enter = fadeIn(spring()) + expandVertically(spring()),
        exit = fadeOut(spring()) + shrinkVertically(spring()),
        modifier = modifier,
    ) {
        when (status) {
            UploadUiStatus.Idle -> Unit
            is UploadUiStatus.Uploading -> UploadingProgressCard(
                status = status,
                onCancel = onCancel,
            )
            is UploadUiStatus.Success -> UploadSuccessCard(
                status = status,
                onOpenUrl = onOpenUrl,
                onCopyUrl = onCopyUrl,
                onDismiss = onDismiss,
            )
            is UploadUiStatus.Error -> UploadErrorCard(
                status = status,
                onRetry = onRetry,
                onDismiss = onDismiss,
            )
            UploadUiStatus.Cancelled -> CancelledStatusCard(onDismiss = onDismiss)
        }
    }
}

@Composable
private fun UploadingProgressCard(
    status: UploadUiStatus.Uploading,
    onCancel: () -> Unit,
) {
    val devColors = DevTheme.colors
    val progress = status.progress
    val stageTitle = when (progress.stage) {
        UploadStage.CHECKING_EXISTING -> "Checking existing file on GitHub..."
        UploadStage.STREAMING_BASE64 -> "Streaming Base64 APK payload..."
        UploadStage.WAITING_GITHUB_COMMIT -> "Waiting for GitHub to finalize commit..."
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = devColors.infoContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, devColors.info.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_progress_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudSync,
                    contentDescription = null,
                    tint = devColors.info,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = devColors.onInfoContainer,
                    )
                    if (!progress.existingShaFound.isNullOrBlank()) {
                        Text(
                            text = "Existing file found • will update sha ${progress.existingShaFound.take(7)}",
                            style = CodeSmallStyle,
                            color = devColors.info,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (progress.stage == UploadStage.STREAMING_BASE64 && progress.totalBytes > 0L) {
                    Text(
                        text = String.format(Locale.US, "%d%%", (progress.fraction * 100f).toInt()),
                        style = CodeBodyStyle,
                        color = devColors.onInfoContainer,
                    )
                }
            }

            if (progress.stage == UploadStage.STREAMING_BASE64 && progress.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    color = devColors.info,
                    trackColor = devColors.canvasInset.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            } else {
                LinearProgressIndicator(
                    color = devColors.info,
                    trackColor = devColors.canvasInset.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val transferText = if (progress.totalBytes > 0L) {
                    "${ApkMetadataExtractor.formatFileSize(progress.bytesSent)} / ${ApkMetadataExtractor.formatFileSize(progress.totalBytes)}"
                } else if (progress.bytesSent > 0L) {
                    "${ApkMetadataExtractor.formatFileSize(progress.bytesSent)} sent"
                } else {
                    "Preparing stream..."
                }
                Text(
                    text = transferText,
                    style = CodeSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (progress.speedBytesPerSec > 0L && progress.stage == UploadStage.STREAMING_BASE64) {
                    Text(
                        text = "${ApkMetadataExtractor.formatFileSize(progress.speedBytesPerSec)}/s",
                        style = CodeSmallStyle,
                        color = devColors.info,
                    )
                }
            }

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_upload_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, devColors.danger.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = devColors.danger),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Cancel Upload", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun UploadSuccessCard(
    status: UploadUiStatus.Success,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val devColors = DevTheme.colors
    val result = status.result

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = devColors.successContainer,
        border = BorderStroke(1.dp, devColors.success.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_success_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = devColors.success,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (result.wasUpdate) "Updated on GitHub" else "Uploaded to GitHub",
                        style = MaterialTheme.typography.titleMedium,
                        color = devColors.onSuccessContainer,
                    )
                    Text(
                        text = buildString {
                            append(status.fileName)
                            result.commitSha?.let { append(" • commit ").append(it.take(7)) }
                        },
                        style = CodeSmallStyle,
                        color = devColors.onSuccessContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss success banner",
                        tint = devColors.onSuccessContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = devColors.canvasInset.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, devColors.borderMuted),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SelectionContainer {
                    Text(
                        text = result.htmlUrl,
                        style = CodeSmallStyle,
                        color = devColors.info,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onOpenUrl(result.htmlUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("success_open_url_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = devColors.successButton,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open URL", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { onCopyUrl(result.htmlUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("success_copy_url_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, devColors.success.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = devColors.onSuccessContainer),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy URL", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun UploadErrorCard(
    status: UploadUiStatus.Error,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val devColors = DevTheme.colors

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = devColors.dangerContainer,
        border = BorderStroke(1.dp, devColors.danger.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upload_error_card"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = devColors.danger,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = status.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = devColors.onDangerContainer,
                    )
                    status.httpCode?.let { code ->
                        Text(
                            text = "HTTP STATUS $code",
                            style = CodeSmallStyle,
                            color = devColors.danger,
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss error",
                        tint = devColors.onDangerContainer.copy(alpha = 0.7f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = status.message,
                style = MaterialTheme.typography.bodyMedium,
                color = devColors.onDangerContainer.copy(alpha = 0.92f),
            )

            if (!status.githubDetail.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = devColors.canvasInset.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, devColors.borderMuted),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "GitHub: ${status.githubDetail}",
                        style = CodeSmallStyle,
                        color = devColors.onDangerContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("retry_upload_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, devColors.danger.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = devColors.onDangerContainer),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry Upload", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CancelledStatusCard(
    onDismiss: () -> Unit,
) {
    val devColors = DevTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, devColors.borderMuted),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Upload cancelled before commit completed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
