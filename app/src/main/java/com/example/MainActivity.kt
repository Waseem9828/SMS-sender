package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.sms.SmsUtils
import com.example.model.MainTab
import com.example.ui.PulseSmsViewModel
import com.example.ui.components.ActiveQueueMiniBanner
import com.example.ui.components.AddManualRecipientDialog
import com.example.ui.components.ConfirmSendDialog
import com.example.ui.components.PasteBulkNumbersDialog
import com.example.ui.components.SmsPermissionHelpDialog
import com.example.ui.screens.ComposeScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DispatchScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.PulseSmsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PulseSmsTheme {
                PulseSmsApp()
            }
        }
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_ITEMS = listOf(
    NavItemSpec(
        tab = MainTab.COMPOSE,
        labelRes = R.string.nav_compose,
        selectedIcon = Icons.Rounded.EditNote,
        unselectedIcon = Icons.Outlined.EditNote,
        testTag = "nav_compose",
    ),
    NavItemSpec(
        tab = MainTab.CONTACTS,
        labelRes = R.string.nav_contacts,
        selectedIcon = Icons.Rounded.Contacts,
        unselectedIcon = Icons.Outlined.Contacts,
        testTag = "nav_contacts",
    ),
    NavItemSpec(
        tab = MainTab.TEMPLATES,
        labelRes = R.string.nav_templates,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_templates",
    ),
    NavItemSpec(
        tab = MainTab.HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history",
    ),
)

@Composable
fun PulseSmsApp(viewModel: PulseSmsViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val campaigns by viewModel.campaigns.collectAsStateWithLifecycle()
    val totalSent by viewModel.totalSentCount.collectAsStateWithLifecycle()
    val totalDelivered by viewModel.totalDeliveredCount.collectAsStateWithLifecycle()
    val totalFailed by viewModel.totalFailedCount.collectAsStateWithLifecycle()
    val activeDispatch by viewModel.activeDispatch.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showManualAddDialog by remember { mutableStateOf(false) }
    var showPasteBulkDialog by remember { mutableStateOf(false) }
    var showSmsHelpDialog by remember { mutableStateOf(false) }
    var sendAfterSmsPermission by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onContactsPermissionResult(granted)
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onSmsPermissionResult(granted)
        if (granted) {
            showSmsHelpDialog = false
            if (sendAfterSmsPermission) {
                sendAfterSmsPermission = false
                viewModel.startSendingCampaign()
            }
        } else {
            sendAfterSmsPermission = false
            showSmsHelpDialog = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back from secondary tabs returns to Compose tab
    BackHandler(enabled = uiState.currentTab != MainTab.COMPOSE && activeDispatch?.isVisibleFullScreen != true) {
        viewModel.selectTab(MainTab.COMPOSE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && activeDispatch?.isVisibleFullScreen != true) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        badgeCount = if (item.tab == MainTab.CONTACTS) uiState.selectedContactIds.size else 0,
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag(item.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail && activeDispatch?.isVisibleFullScreen != true) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NAV_ITEMS.forEach { item ->
                            val selected = uiState.currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    NavTabIcon(
                                        item = item,
                                        selected = selected,
                                        badgeCount = if (item.tab == MainTab.CONTACTS) uiState.selectedContactIds.size else 0,
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                modifier = Modifier.testTag("${item.testTag}_rail"),
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Mini banner if a queue is running or paused while minimized
                    val currentDispatch = activeDispatch
                    if (currentDispatch != null && !currentDispatch.isVisibleFullScreen) {
                        ActiveQueueMiniBanner(
                            dispatch = currentDispatch,
                            onExpand = { viewModel.expandDispatch() },
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        Crossfade(
                            targetState = uiState.currentTab,
                            label = "main_tab_crossfade",
                        ) { tab ->
                            when (tab) {
                                MainTab.COMPOSE -> ComposeScreen(
                                    uiState = uiState,
                                    onSelectMode = viewModel::setSendMode,
                                    onMessageChanged = viewModel::updateMessageBody,
                                    onInsertVariable = viewModel::insertVariable,
                                    onDelayChanged = viewModel::setDelaySeconds,
                                    onSkipDuplicatesChanged = viewModel::setSkipDuplicates,
                                    onOpenContacts = { viewModel.selectTab(MainTab.CONTACTS) },
                                    onOpenTemplates = { viewModel.selectTab(MainTab.TEMPLATES) },
                                    onOpenManualAdd = { showManualAddDialog = true },
                                    onOpenPasteBulk = { showPasteBulkDialog = true },
                                    onSelectAllContacts = { viewModel.selectAllContacts() },
                                    onClearSelection = viewModel::clearSelectedContacts,
                                    onRequestSmsPermission = {
                                        if (uiState.smsPermissionAppOpsBlocked) {
                                            showSmsHelpDialog = true
                                        } else {
                                            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                                        }
                                    },
                                    onOpenSmsSettings = { showSmsHelpDialog = true },
                                    onStartSendClick = { viewModel.requestConfirmSend() },
                                )

                                MainTab.CONTACTS -> ContactsScreen(
                                    uiState = uiState,
                                    onSearchQueryChange = viewModel::updateContactSearchQuery,
                                    onToggleContact = viewModel::toggleContactSelection,
                                    onSelectAll = { ids -> viewModel.selectAllContacts(ids) },
                                    onClearSelection = viewModel::clearSelectedContacts,
                                    onRequestContactsPermission = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    onRefreshContacts = viewModel::loadContacts,
                                    onOpenManualAdd = { showManualAddDialog = true },
                                    onOpenPasteBulk = { showPasteBulkDialog = true },
                                    onRemoveManualContact = viewModel::removeManualContact,
                                    onQuickSendSmsApp = viewModel::openSingleContactInSmsApp,
                                    onProceedToCompose = { viewModel.selectTab(MainTab.COMPOSE) },
                                )

                                MainTab.TEMPLATES -> TemplatesScreen(
                                    templates = templates,
                                    onUseTemplate = viewModel::useTemplateInCompose,
                                    onSaveTemplate = viewModel::saveTemplate,
                                    onDeleteTemplate = viewModel::deleteTemplate,
                                )

                                MainTab.HISTORY -> HistoryScreen(
                                    campaigns = campaigns,
                                    totalSent = totalSent,
                                    totalDelivered = totalDelivered,
                                    totalFailed = totalFailed,
                                    selectedCampaign = uiState.selectedCampaignDetail,
                                    observeLogs = viewModel::observeLogsForCampaign,
                                    onOpenCampaign = viewModel::openCampaignDetail,
                                    onCloseCampaign = viewModel::closeCampaignDetail,
                                    onRetryFailed = { campaign ->
                                        if (uiState.hasSmsPermission) {
                                            viewModel.retryFailedFromCampaign(campaign)
                                        } else if (uiState.smsPermissionAppOpsBlocked) {
                                            showSmsHelpDialog = true
                                        } else {
                                            smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                                        }
                                    },
                                    onDeleteCampaign = viewModel::deleteCampaign,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen live dispatch overlay
        AnimatedVisibility(
            visible = activeDispatch?.isVisibleFullScreen == true,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            activeDispatch?.let { dispatch ->
                DispatchScreen(
                    dispatch = dispatch,
                    onPause = viewModel::pauseDispatch,
                    onResume = viewModel::resumeDispatch,
                    onStop = viewModel::stopDispatch,
                    onMinimize = viewModel::minimizeDispatch,
                    onDone = { openHistory -> viewModel.dismissDispatch(openHistory) },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                )
            }
        }
    }

    if (uiState.showConfirmDialog) {
        val first = uiState.selectedRecipients.firstOrNull()
        val preview = first?.let { SmsUtils.resolveTemplate(uiState.messageBody, it) } ?: uiState.messageBody
        val segs = SmsUtils.calculateSmsSegments(preview).segmentCount.coerceAtLeast(1)

        ConfirmSendDialog(
            mode = uiState.sendMode,
            recipientCount = uiState.selectedRecipients.size,
            duplicateRemovedCount = uiState.duplicateCountRemoved,
            delaySeconds = uiState.delaySeconds,
            estimatedSeconds = uiState.estimatedTotalSeconds,
            messagePreview = preview,
            segmentCount = segs,
            hasTelephony = uiState.hasTelephonyHardware,
            hasSmsPermission = uiState.hasSmsPermission,
            onConfirm = {
                if (uiState.hasSmsPermission) {
                    viewModel.startSendingCampaign()
                } else if (uiState.smsPermissionAppOpsBlocked) {
                    viewModel.dismissConfirmDialog()
                    showSmsHelpDialog = true
                } else {
                    viewModel.dismissConfirmDialog()
                    sendAfterSmsPermission = true
                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                }
            },
            onOpenDefaultSmsApp = viewModel::openSelectedInDefaultSmsApp,
            onDismiss = viewModel::dismissConfirmDialog,
        )
    }

    if (showManualAddDialog) {
        AddManualRecipientDialog(
            onAdd = viewModel::addManualRecipient,
            onDismiss = { showManualAddDialog = false },
        )
    }

    if (showPasteBulkDialog) {
        PasteBulkNumbersDialog(
            onImport = viewModel::importBulkNumbers,
            onDismiss = { showPasteBulkDialog = false },
        )
    }

    if (showSmsHelpDialog) {
        SmsPermissionHelpDialog(
            isAppOpsBlocked = uiState.smsPermissionAppOpsBlocked,
            onOpenAppSettings = viewModel::openAppSettings,
            onTryPromptAgain = {
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            },
            onOpenDefaultSmsApp = viewModel::openSelectedInDefaultSmsApp,
            onDismiss = { showSmsHelpDialog = false },
        )
    }
}

@Composable
private fun NavTabIcon(
    item: NavItemSpec,
    selected: Boolean,
    badgeCount: Int,
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        ) {
            Icon(icon, contentDescription = stringResource(item.labelRes))
        }
    } else {
        Icon(icon, contentDescription = stringResource(item.labelRes))
    }
}
