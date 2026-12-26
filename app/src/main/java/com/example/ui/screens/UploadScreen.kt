package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Commit
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ApkFileInfo
import com.example.data.ApkMetadataExtractor
import com.example.data.local.RepoDefaults
import com.example.ui.UploaderUiState
import com.example.ui.components.UploadStatusSection
import com.example.ui.theme.CodeBodyStyle
import com.example.ui.theme.CodeSmallStyle
import com.example.ui.theme.DevTheme

@Composable
fun UploadScreen(
    uiState: UploaderUiState,
    onPickApk: () -> Unit,
    onClearApk: () -> Unit,
    onTokenChanged: (String) -> Unit,
    onClearToken: () -> Unit,
    onOpenTokenGuide: () -> Unit,
    onOwnerChanged: (String) -> Unit,
    onRepoChanged: (String) -> Unit,
    onBranchChanged: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDestinationPathChanged: (String) -> Unit,
    onCommitMessageChanged: (String) -> Unit,
    onUploadClick: () -> Unit,
    onCancelUpload: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val devColors = DevTheme.colors
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .widthIn(max = if (isWide) 1080.dp else 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Subtle offline status strip
            AnimatedVisibility(
                visible = !uiState.isOnline,
                enter = fadeIn(spring()) + expandVertically(spring()),
                exit = fadeOut(spring()) + shrinkVertically(spring()),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = devColors.warningContainer,
                    border = BorderStroke(1.dp, devColors.warning.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = devColors.warning,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.offline_banner_text),
                            style = MaterialTheme.typography.bodySmall,
                            color = devColors.onWarningContainer,
                        )
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.05f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        ApkPickerCard(
                            apk = uiState.selectedApk,
                            isInspecting = uiState.isInspectingApk,
                            apkError = uiState.validationErrors.apkError,
                            isUploading = uiState.isUploading,
                            onPickApk = onPickApk,
                            onClearApk = onClearApk,
                        )
                        TokenAuthCard(
                            token = uiState.token,
                            hasSavedToken = uiState.hasSavedToken,
                            tokenError = uiState.validationErrors.tokenError,
                            isUploading = uiState.isUploading,
                            onTokenChanged = onTokenChanged,
                            onClearToken = onClearToken,
                            onOpenGuide = onOpenTokenGuide,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RepositoryDestinationCard(
                            uiState = uiState,
                            onOwnerChanged = onOwnerChanged,
                            onRepoChanged = onRepoChanged,
                            onBranchChanged = onBranchChanged,
                            onResetDefaults = onResetDefaults,
                            onDestinationPathChanged = onDestinationPathChanged,
                        )
                        CommitDetailsCard(
                            commitMessage = uiState.commitMessage,
                            commitError = uiState.validationErrors.commitError,
                            isUploading = uiState.isUploading,
                            onCommitMessageChanged = onCommitMessageChanged,
                        )
                        UploadStatusSection(
                            status = uiState.uploadStatus,
                            onOpenUrl = onOpenUrl,
                            onCopyUrl = onCopyUrl,
                            onCancel = onCancelUpload,
                            onRetry = onUploadClick,
                            onDismiss = onDismissStatus,
                        )
                        UploadActionButton(
                            isUploading = uiState.isUploading,
                            onUploadClick = onUploadClick,
                        )
                    }
                }
            } else {
                ApkPickerCard(
                    apk = uiState.selectedApk,
                    isInspecting = uiState.isInspectingApk,
                    apkError = uiState.validationErrors.apkError,
                    isUploading = uiState.isUploading,
                    onPickApk = onPickApk,
                    onClearApk = onClearApk,
                )

                UploadStatusSection(
                    status = uiState.uploadStatus,
                    onOpenUrl = onOpenUrl,
                    onCopyUrl = onCopyUrl,
                    onCancel = onCancelUpload,
                    onRetry = onUploadClick,
                    onDismiss = onDismissStatus,
                )

                TokenAuthCard(
                    token = uiState.token,
                    hasSavedToken = uiState.hasSavedToken,
                    tokenError = uiState.validationErrors.tokenError,
                    isUploading = uiState.isUploading,
                    onTokenChanged = onTokenChanged,
                    onClearToken = onClearToken,
                    onOpenGuide = onOpenTokenGuide,
                )

                RepositoryDestinationCard(
                    uiState = uiState,
                    onOwnerChanged = onOwnerChanged,
                    onRepoChanged = onRepoChanged,
                    onBranchChanged = onBranchChanged,
                    onResetDefaults = onResetDefaults,
                    onDestinationPathChanged = onDestinationPathChanged,
                )

                CommitDetailsCard(
                    commitMessage = uiState.commitMessage,
                    commitError = uiState.validationErrors.commitError,
                    isUploading = uiState.isUploading,
                    onCommitMessageChanged = onCommitMessageChanged,
                )

                UploadActionButton(
                    isUploading = uiState.isUploading,
                    onUploadClick = onUploadClick,
                )
            }

            ApiLimitsFooterNote(onOpenGuide = onOpenTokenGuide)

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ApkPickerCard(
    apk: ApkFileInfo?,
    isInspecting: Boolean,
    apkError: String?,
    isUploading: Boolean,
    onPickApk: () -> Unit,
    onClearApk: () -> Unit,
) {
    val devColors = DevTheme.colors
    val borderColor = when {
        apkError != null -> devColors.danger.copy(alpha = 0.7f)
        apk?.exceedsGitHubContentsLimit == true -> devColors.danger.copy(alpha = 0.7f)
        apk?.isNearGitHubContentsLimit == true -> devColors.warning.copy(alpha = 0.65f)
        apk != null -> devColors.success.copy(alpha = 0.55f)
        else -> devColors.borderMuted
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            if (apk != null) devColors.success.copy(alpha = 0.06f) else devColors.info.copy(alpha = 0.04f),
                            MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                icon = Icons.Outlined.Android,
                label = stringResource(R.string.section_apk_file),
                accentColor = devColors.success,
                trailing = {
                    if (apk != null && !isUploading) {
                        IconButton(onClick = onClearApk) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_remove_apk),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )

            if (isInspecting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = devColors.success,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Reading APK package info...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (apk == null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = devColors.canvasInset.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, devColors.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = devColors.successContainer,
                            border = BorderStroke(1.dp, devColors.success.copy(alpha = 0.35f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = devColors.success,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(26.dp),
                            )
                        }
                        Text(
                            text = "Choose an Android .apk file",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Uses Android's system file picker — no broad storage permissions required.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Button(
                            onClick = onPickApk,
                            enabled = !isUploading,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pick_apk_button"),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = devColors.surfaceRaised,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            border = BorderStroke(1.dp, devColors.borderMuted),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_pick_apk),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            } else {
                // Selected APK info panel
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = devColors.canvasInset.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, devColors.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("selected_apk_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (apk.appIcon != null) {
                                Image(
                                    bitmap = apk.appIcon,
                                    contentDescription = stringResource(R.string.cd_apk_icon),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = devColors.successContainer,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Android,
                                            contentDescription = stringResource(R.string.cd_apk_icon),
                                            tint = devColors.success,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = apk.appLabel ?: apk.fileName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = apk.fileName,
                                    style = CodeSmallStyle,
                                    color = devColors.info,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    apk.exceedsGitHubContentsLimit -> devColors.dangerContainer
                                    apk.isNearGitHubContentsLimit -> devColors.warningContainer
                                    else -> devColors.successContainer
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        apk.exceedsGitHubContentsLimit -> devColors.danger.copy(alpha = 0.5f)
                                        apk.isNearGitHubContentsLimit -> devColors.warning.copy(alpha = 0.5f)
                                        else -> devColors.success.copy(alpha = 0.4f)
                                    },
                                ),
                            ) {
                                Text(
                                    text = ApkMetadataExtractor.formatFileSize(apk.sizeBytes),
                                    style = CodeSmallStyle,
                                    color = when {
                                        apk.exceedsGitHubContentsLimit -> devColors.onDangerContainer
                                        apk.isNearGitHubContentsLimit -> devColors.onWarningContainer
                                        else -> devColors.onSuccessContainer
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (!apk.packageName.isNullOrBlank()) {
                            Text(
                                text = apk.packageName,
                                style = CodeSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!apk.versionName.isNullOrBlank()) {
                                MetadataChip(
                                    text = buildString {
                                        append("v").append(apk.versionName)
                                        apk.versionCode?.let { append(" (").append(it).append(")") }
                                    },
                                )
                            }
                            apk.minSdk?.let { sdk ->
                                MetadataChip(text = "API $sdk+")
                            }
                            if (!apk.isApkExtension) {
                                MetadataChip(text = "Non-.apk", isWarning = true)
                            }
                        }

                        apk.inspectionNote?.let { note ->
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        OutlinedButton(
                            onClick = onPickApk,
                            enabled = !isUploading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("change_apk_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, devColors.borderMuted),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_change_apk),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                if (apk.exceedsGitHubContentsLimit) {
                    InlineAlertBanner(
                        text = "Exceeds GitHub's ~100 MB REST Contents API limit. Upload large APKs via GitHub Releases instead.",
                        isError = true,
                    )
                } else if (apk.isNearGitHubContentsLimit) {
                    InlineAlertBanner(
                        text = "Large APK (${ApkMetadataExtractor.formatFileSize(apk.sizeBytes)}). Streaming Base64 upload may take a minute on mobile data.",
                        isError = false,
                    )
                }
            }

            if (apkError != null && apk == null) {
                InlineAlertBanner(text = apkError, isError = true)
            }
        }
    }
}

@Composable
private fun TokenAuthCard(
    token: String,
    hasSavedToken: Boolean,
    tokenError: String?,
    isUploading: Boolean,
    onTokenChanged: (String) -> Unit,
    onClearToken: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val devColors = DevTheme.colors
    var tokenVisible by rememberSaveable { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (tokenError != null) devColors.danger.copy(alpha = 0.7f) else devColors.borderMuted,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(
                icon = Icons.Outlined.Key,
                label = stringResource(R.string.section_auth),
                accentColor = devColors.info,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (hasSavedToken) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = devColors.successContainer,
                                border = BorderStroke(1.dp, devColors.success.copy(alpha = 0.35f)),
                            ) {
                                Text(
                                    text = "AES-GCM",
                                    style = CodeSmallStyle,
                                    color = devColors.onSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenGuide,
                            modifier = Modifier.testTag("token_guide_icon_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                contentDescription = stringResource(R.string.cd_token_guide),
                                tint = devColors.info,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )

            OutlinedTextField(
                value = token,
                onValueChange = onTokenChanged,
                enabled = !isUploading,
                singleLine = true,
                isError = tokenError != null,
                label = { Text(stringResource(R.string.label_token)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.hint_token),
                        style = CodeBodyStyle,
                    )
                },
                textStyle = CodeBodyStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                visualTransformation = if (tokenVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None,
                    imeAction = ImeAction.Next,
                ),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (token.isNotEmpty() && !isUploading) {
                            IconButton(
                                onClick = onClearToken,
                                modifier = Modifier.testTag("clear_token_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_clear_token),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { tokenVisible = !tokenVisible },
                            modifier = Modifier.testTag("toggle_token_visibility_button"),
                        ) {
                            Icon(
                                imageVector = if (tokenVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = stringResource(R.string.cd_toggle_token_visibility),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
                supportingText = {
                    Text(
                        text = tokenError
                            ?: "Stored locally only, encrypted with Android Keystore. Needs Contents: Read and write.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                colors = devTextFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("token_input"),
            )
        }
    }
}

@Composable
private fun RepositoryDestinationCard(
    uiState: UploaderUiState,
    onOwnerChanged: (String) -> Unit,
    onRepoChanged: (String) -> Unit,
    onBranchChanged: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDestinationPathChanged: (String) -> Unit,
) {
    val devColors = DevTheme.colors
    val isDefaultRepo = uiState.owner.trim() == RepoDefaults.DEFAULT_OWNER &&
        uiState.repo.trim() == RepoDefaults.DEFAULT_REPO &&
        uiState.branch.trim() == RepoDefaults.DEFAULT_BRANCH
    val errors = uiState.validationErrors

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (errors.ownerError != null || errors.repoError != null || errors.branchError != null || errors.pathError != null) {
                devColors.danger.copy(alpha = 0.65f)
            } else {
                devColors.borderMuted
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(
                icon = Icons.Outlined.Code,
                label = stringResource(R.string.section_destination),
                accentColor = devColors.violet,
                trailing = {
                    if (!isDefaultRepo && !uiState.isUploading) {
                        TextButton(
                            onClick = onResetDefaults,
                            modifier = Modifier.testTag("reset_defaults_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.RestartAlt,
                                contentDescription = stringResource(R.string.cd_reset_defaults),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                },
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stackFields = maxWidth < 330.dp
                if (stackFields) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        RepoField(
                            value = uiState.owner,
                            label = stringResource(R.string.label_owner),
                            error = errors.ownerError,
                            enabled = !uiState.isUploading,
                            onValueChange = onOwnerChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_input"),
                        )
                        RepoField(
                            value = uiState.repo,
                            label = stringResource(R.string.label_repo),
                            error = errors.repoError,
                            enabled = !uiState.isUploading,
                            onValueChange = onRepoChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("repo_input"),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RepoField(
                            value = uiState.owner,
                            label = stringResource(R.string.label_owner),
                            error = errors.ownerError,
                            enabled = !uiState.isUploading,
                            onValueChange = onOwnerChanged,
                            modifier = Modifier
                                .weight(0.95f)
                                .testTag("owner_input"),
                        )
                        RepoField(
                            value = uiState.repo,
                            label = stringResource(R.string.label_repo),
                            error = errors.repoError,
                            enabled = !uiState.isUploading,
                            onValueChange = onRepoChanged,
                            modifier = Modifier
                                .weight(1.25f)
                                .testTag("repo_input"),
                        )
                    }
                }
            }

            RepoField(
                value = uiState.branch,
                label = stringResource(R.string.label_branch),
                error = errors.branchError,
                enabled = !uiState.isUploading,
                onValueChange = onBranchChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("branch_input"),
            )

            OutlinedTextField(
                value = uiState.destinationPath,
                onValueChange = onDestinationPathChanged,
                enabled = !uiState.isUploading,
                singleLine = true,
                isError = errors.pathError != null,
                label = { Text(stringResource(R.string.label_path)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.hint_path),
                        style = CodeBodyStyle,
                    )
                },
                textStyle = CodeBodyStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                supportingText = errors.pathError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(
                    autoCorrectEnabled = false,
                    capitalization = KeyboardCapitalization.None,
                    imeAction = ImeAction.Next,
                ),
                colors = devTextFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("path_input"),
            )

            // Live target URL preview
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = devColors.canvasInset,
                border = BorderStroke(1.dp, devColors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = devColors.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = uiState.previewGitHubUrl.removePrefix("https://"),
                        style = CodeSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitDetailsCard(
    commitMessage: String,
    commitError: String?,
    isUploading: Boolean,
    onCommitMessageChanged: (String) -> Unit,
) {
    val devColors = DevTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (commitError != null) devColors.danger.copy(alpha = 0.7f) else devColors.borderMuted,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionHeader(
                icon = Icons.Outlined.Commit,
                label = stringResource(R.string.section_commit),
                accentColor = devColors.success,
            )

            OutlinedTextField(
                value = commitMessage,
                onValueChange = onCommitMessageChanged,
                enabled = !isUploading,
                singleLine = true,
                isError = commitError != null,
                label = { Text(stringResource(R.string.label_commit_message)) },
                placeholder = { Text("Upload APK: MyApp.apk") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                supportingText = commitError?.let { msg -> { Text(msg) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                colors = devTextFieldColors(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("commit_message_input"),
            )
        }
    }
}

@Composable
private fun UploadActionButton(
    isUploading: Boolean,
    onUploadClick: () -> Unit,
) {
    val devColors = DevTheme.colors
    Button(
        onClick = onUploadClick,
        enabled = !isUploading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = devColors.successButton,
            contentColor = MaterialTheme.colorScheme.onBackground,
            disabledContainerColor = devColors.surfaceRaised,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = if (!isUploading) {
            BorderStroke(1.dp, devColors.success.copy(alpha = 0.55f))
        } else {
            BorderStroke(1.dp, devColors.borderMuted)
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("upload_button"),
    ) {
        if (isUploading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = devColors.info,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Uploading...",
                style = MaterialTheme.typography.titleSmall,
            )
        } else {
            Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.action_upload_apk),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
private fun ApiLimitsFooterNote(onOpenGuide: () -> Unit) {
    val devColors = DevTheme.colors
    Surface(
        onClick = onOpenGuide,
        shape = RoundedCornerShape(12.dp),
        color = devColors.canvasInset.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, devColors.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("api_limits_note"),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = devColors.info,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp),
            )
            Text(
                text = stringResource(R.string.note_api_limits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RepoField(
    value: String,
    label: String,
    error: String?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        isError = error != null,
        label = { Text(label) },
        textStyle = CodeBodyStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        supportingText = error?.let { msg -> { Text(msg) } },
        keyboardOptions = KeyboardOptions(
            autoCorrectEnabled = false,
            capitalization = KeyboardCapitalization.None,
            imeAction = ImeAction.Next,
        ),
        colors = devTextFieldColors(),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    )
}

@Composable
private fun SectionHeader(
    icon: ImageVector,
    label: String,
    accentColor: androidx.compose.ui.graphics.Color,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun MetadataChip(
    text: String,
    isWarning: Boolean = false,
) {
    val devColors = DevTheme.colors
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (isWarning) devColors.warningContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (isWarning) devColors.warning.copy(alpha = 0.5f) else devColors.borderMuted,
        ),
    ) {
        Text(
            text = text,
            style = CodeSmallStyle,
            color = if (isWarning) devColors.onWarningContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun InlineAlertBanner(
    text: String,
    isError: Boolean,
) {
    val devColors = DevTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isError) devColors.dangerContainer else devColors.warningContainer,
        border = BorderStroke(
            1.dp,
            (if (isError) devColors.danger else devColors.warning).copy(alpha = 0.5f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = if (isError) devColors.danger else devColors.warning,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) devColors.onDangerContainer else devColors.onWarningContainer,
            )
        }
    }
}

@Composable
private fun devTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DevTheme.colors.info,
    unfocusedBorderColor = DevTheme.colors.borderMuted,
    disabledBorderColor = DevTheme.colors.borderSubtle,
    errorBorderColor = DevTheme.colors.danger,
    focusedContainerColor = DevTheme.colors.canvasInset,
    unfocusedContainerColor = DevTheme.colors.canvasInset,
    disabledContainerColor = DevTheme.colors.canvasInset.copy(alpha = 0.5f),
    errorContainerColor = DevTheme.colors.canvasInset,
    focusedLabelColor = DevTheme.colors.info,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    cursorColor = DevTheme.colors.info,
)
