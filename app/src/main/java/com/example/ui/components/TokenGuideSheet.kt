package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CodeSmallStyle
import com.example.ui.theme.DevTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenGuideSheet(
    owner: String,
    repo: String,
    onDismiss: () -> Unit,
    onOpenGitHubTokens: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val devColors = DevTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(devColors.borderMuted, RoundedCornerShape(2.dp)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = devColors.infoContainer,
                    border = BorderStroke(1.dp, devColors.info.copy(alpha = 0.35f)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = null,
                        tint = devColors.info,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(22.dp),
                    )
                }
                Column {
                    Text(
                        text = "GitHub Token Setup",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Fine-grained Personal Access Token",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            GuideStepRow(
                number = "1",
                title = "Create a fine-grained token",
                description = "Go to GitHub Settings → Developer settings → Personal access tokens → Fine-grained tokens.",
            )
            GuideStepRow(
                number = "2",
                title = "Select repository access",
                description = "Under Repository access, choose 'Only select repositories' and pick $owner/$repo.",
            )
            GuideStepRow(
                number = "3",
                title = "Grant Contents permission",
                description = "Expand Repository permissions and set Contents to 'Read and write'. No other scopes are required.",
            )
            GuideStepRow(
                number = "4",
                title = "Paste into the app",
                description = "Copy the generated github_pat_... token and paste it into the token field.",
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = devColors.warningContainer,
                border = BorderStroke(1.dp, devColors.warning.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = devColors.warning,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "REST Contents API Limit: ~100 MB",
                            style = MaterialTheme.typography.titleSmall,
                            color = devColors.onWarningContainer,
                        )
                        Text(
                            text = "GitHub rejects files over 100 MB on PUT /contents. APKs are Base64-streamed directly from disk in 48 KB chunks to stay memory-safe. For APKs larger than 100 MB, attach them to a GitHub Release instead.",
                            style = MaterialTheme.typography.bodySmall,
                            color = devColors.onWarningContainer.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = devColors.successContainer,
                border = BorderStroke(1.dp, devColors.success.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = devColors.success,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Local-Only Encrypted Storage",
                            style = MaterialTheme.typography.titleSmall,
                            color = devColors.onSuccessContainer,
                        )
                        Text(
                            text = "Your token is encrypted using Android Keystore (AES-256-GCM), excluded from backups, never logged, and sent strictly to api.github.com over HTTPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = devColors.onSuccessContainer.copy(alpha = 0.9f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onOpenGitHubTokens,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("open_github_tokens_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = devColors.successButton,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Create Token on GitHub",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun GuideStepRow(
    number: String,
    title: String,
    description: String,
) {
    val devColors = DevTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, devColors.borderMuted),
            modifier = Modifier.size(26.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = CodeSmallStyle,
                    color = devColors.success,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
