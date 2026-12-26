package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.RepoDefaults
import com.example.ui.UploaderViewModel
import com.example.ui.components.TokenGuideSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.ApkUploaderTheme
import com.example.ui.theme.CodeSmallStyle
import com.example.ui.theme.DevTheme

private enum class AppTab {
    UPLOAD,
    HISTORY,
}

class MainActivity : ComponentActivity() {
    private val viewModel: UploaderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            ApkUploaderTheme {
                ApkUploaderApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApkUploaderApp(viewModel: UploaderViewModel) {
    val context = LocalContext.current
    val devColors = DevTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.historyList.collectAsStateWithLifecycle()
    var currentTab by rememberSaveable { mutableStateOf(AppTab.UPLOAD) }
    val snackbarHostState = remember { SnackbarHostState() }

    val apkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            // Try persisting read permission briefly if provider allows it (non-fatal if not)
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.onApkSelected(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = currentTab == AppTab.HISTORY) {
        currentTab = AppTab.UPLOAD
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            viewModel.notifyCopied("No browser found to open URL")
        }
    }

    val copyUrl: (String) -> Unit = { url ->
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("GitHub APK URL", url))
        viewModel.notifyCopied("URL copied to clipboard")
    }

    val launchPicker: () -> Unit = {
        apkPickerLauncher.launch(
            arrayOf(
                "application/vnd.android.package-archive",
                "application/octet-stream",
                "*/*",
            ),
        )
    }

    val repoBadgeText = remember(uiState.owner, uiState.repo, uiState.branch) {
        val o = uiState.owner.trim().ifEmpty { RepoDefaults.DEFAULT_OWNER }
        val r = uiState.repo.trim().ifEmpty { RepoDefaults.DEFAULT_REPO }
        val b = uiState.branch.trim().ifEmpty { RepoDefaults.DEFAULT_BRANCH }
        "$o/$r@$b"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 820.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = if (useNavRail) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    TopAppBar(
                        windowInsets = WindowInsets.statusBars,
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, devColors.borderMuted),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_app_foreground),
                                        contentDescription = stringResource(R.string.cd_app_icon),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = repoBadgeText,
                                        style = CodeSmallStyle,
                                        color = devColors.success,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.setTokenGuideVisible(true) },
                                modifier = Modifier.testTag("top_bar_guide_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                                    contentDescription = stringResource(R.string.cd_token_guide),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        },
                    )
                    HorizontalDivider(color = devColors.borderSubtle, thickness = 1.dp)
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        HorizontalDivider(color = devColors.borderSubtle, thickness = 1.dp)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                        ) {
                            NavigationBarItem(
                                selected = currentTab == AppTab.UPLOAD,
                                onClick = { currentTab = AppTab.UPLOAD },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.UPLOAD) {
                                            Icons.Filled.CloudUpload
                                        } else {
                                            Icons.Outlined.CloudUpload
                                        },
                                        contentDescription = null,
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_upload)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = devColors.onSuccessContainer,
                                    selectedTextColor = devColors.success,
                                    indicatorColor = devColors.successContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_upload_tab"),
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.HISTORY,
                                onClick = { currentTab = AppTab.HISTORY },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (history.isNotEmpty()) {
                                                Badge(
                                                    containerColor = devColors.infoContainer,
                                                    contentColor = devColors.onInfoContainer,
                                                ) {
                                                    Text(
                                                        text = history.size.coerceAtMost(99).toString(),
                                                        style = CodeSmallStyle,
                                                    )
                                                }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (currentTab == AppTab.HISTORY) {
                                                Icons.Filled.History
                                            } else {
                                                Icons.Outlined.History
                                            },
                                            contentDescription = null,
                                        )
                                    }
                                },
                                label = { Text(stringResource(R.string.nav_history)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = devColors.onSuccessContainer,
                                    selectedTextColor = devColors.success,
                                    indicatorColor = devColors.successContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_history_tab"),
                            )
                        }
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(10.dp),
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NavigationRailItem(
                            selected = currentTab == AppTab.UPLOAD,
                            onClick = { currentTab = AppTab.UPLOAD },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.UPLOAD) {
                                        Icons.Filled.CloudUpload
                                    } else {
                                        Icons.Outlined.CloudUpload
                                    },
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(R.string.nav_upload)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = devColors.onSuccessContainer,
                                selectedTextColor = devColors.success,
                                indicatorColor = devColors.successContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("rail_upload_tab"),
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.HISTORY,
                            onClick = { currentTab = AppTab.HISTORY },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (history.isNotEmpty()) {
                                            Badge(
                                                containerColor = devColors.infoContainer,
                                                contentColor = devColors.onInfoContainer,
                                            ) {
                                                Text(
                                                    text = history.size.coerceAtMost(99).toString(),
                                                    style = CodeSmallStyle,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.HISTORY) {
                                            Icons.Filled.History
                                        } else {
                                            Icons.Outlined.History
                                        },
                                        contentDescription = null,
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_history)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = devColors.onSuccessContainer,
                                selectedTextColor = devColors.success,
                                indicatorColor = devColors.successContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("rail_history_tab"),
                        )
                    }
                    VerticalDivider(color = devColors.borderSubtle, thickness = 1.dp)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentTab,
                        label = "tab_crossfade",
                    ) { tab ->
                        when (tab) {
                            AppTab.UPLOAD -> UploadScreen(
                                uiState = uiState,
                                onPickApk = launchPicker,
                                onClearApk = viewModel::clearSelectedApk,
                                onTokenChanged = viewModel::onTokenChanged,
                                onClearToken = viewModel::clearToken,
                                onOpenTokenGuide = { viewModel.setTokenGuideVisible(true) },
                                onOwnerChanged = viewModel::onOwnerChanged,
                                onRepoChanged = viewModel::onRepoChanged,
                                onBranchChanged = viewModel::onBranchChanged,
                                onResetDefaults = viewModel::resetRepoDefaults,
                                onDestinationPathChanged = viewModel::onDestinationPathChanged,
                                onCommitMessageChanged = viewModel::onCommitMessageChanged,
                                onUploadClick = viewModel::startUpload,
                                onCancelUpload = viewModel::cancelUpload,
                                onOpenUrl = openUrl,
                                onCopyUrl = copyUrl,
                                onDismissStatus = viewModel::dismissStatusCard,
                            )

                            AppTab.HISTORY -> HistoryScreen(
                                history = history,
                                showClearDialog = uiState.showClearHistoryDialog,
                                onOpenUrl = openUrl,
                                onCopyUrl = copyUrl,
                                onDeleteItem = viewModel::deleteHistoryItem,
                                onRequestClearAll = { viewModel.setClearHistoryDialogVisible(true) },
                                onDismissClearAll = { viewModel.setClearHistoryDialogVisible(false) },
                                onConfirmClearAll = viewModel::clearAllHistory,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showTokenGuideSheet) {
        TokenGuideSheet(
            owner = uiState.owner.trim().ifEmpty { RepoDefaults.DEFAULT_OWNER },
            repo = uiState.repo.trim().ifEmpty { RepoDefaults.DEFAULT_REPO },
            onDismiss = { viewModel.setTokenGuideVisible(false) },
            onOpenGitHubTokens = {
                viewModel.setTokenGuideVisible(false)
                openUrl("https://github.com/settings/personal-access-tokens/new")
            },
        )
    }
}
