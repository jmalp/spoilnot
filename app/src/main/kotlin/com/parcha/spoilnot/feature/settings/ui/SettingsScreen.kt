package com.parcha.spoilnot.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ActionRow
import com.parcha.spoilnot.core.designsystem.component.ErrorText
import com.parcha.spoilnot.core.designsystem.component.HighlightCard
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.ListSegment
import com.parcha.spoilnot.core.designsystem.component.PasswordField
import com.parcha.spoilnot.core.designsystem.component.PlainCard
import com.parcha.spoilnot.core.designsystem.component.PushedScaffold
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSnackbarHost
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.isLargeText
import com.parcha.spoilnot.core.designsystem.component.userInitials
import com.parcha.spoilnot.core.designsystem.theme.ColorTheme
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.prefs.ThemeMode
import com.parcha.spoilnot.core.prefs.WeekStart
import com.parcha.spoilnot.feature.auth.domain.Units
import com.parcha.spoilnot.feature.household.domain.ResetOutcome
import com.parcha.spoilnot.feature.household.ui.DeleteAccountDialog
import com.parcha.spoilnot.feature.household.ui.UnsyncedSignOutDialog
import com.parcha.spoilnot.feature.notifications.domain.NotificationPrefs
import com.parcha.spoilnot.feature.notifications.domain.NotificationPrompt
import com.parcha.spoilnot.feature.notifications.ui.formatHour
import com.parcha.spoilnot.feature.notifications.ui.rememberNotificationsAllowed

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenKitchen: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val device by viewModel.device.collectAsStateWithLifecycle()
    val automations by viewModel.automations.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val exportedText = stringResource(R.string.settings_exported)
    // The system's Save dialog picks where the export goes (DESIGN 13.4). It opens once the export has been read from
    // the server, so offline there is no dialog and no empty file, only "You're offline".
    val saveExport =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.saveExport(uri) else viewModel.cancelExport()
        }
    LaunchedEffect(state.exportReady) {
        state.exportReady?.let { fileName ->
            viewModel.exportDialogOpened()
            saveExport.launch(fileName)
        }
    }
    LaunchedEffect(state.exported) {
        if (state.exported) {
            snackbar.showSnackbar(exportedText)
            viewModel.dismissExported()
        }
    }
    val exportErrorText = state.exportError?.let { stringResource(it) }
    LaunchedEffect(exportErrorText) {
        if (exportErrorText != null) {
            snackbar.showSnackbar(exportErrorText)
            viewModel.dismissExported()
        }
    }
    val content by viewModel.content.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // Clear household data (owner, after v1): an "are you sure" step, then the owner's password.
    var clearStep by rememberSaveable { mutableStateOf(ClearStep.None) }
    val clearedText = stringResource(R.string.clear_household_done)
    val clearQueuedText = stringResource(R.string.clear_household_when_online)
    LaunchedEffect(state.householdCleared) {
        val outcome = state.householdCleared ?: return@LaunchedEffect
        clearStep = ClearStep.None
        snackbar.showSnackbar(if (outcome == ResetOutcome.Cleared) clearedText else clearQueuedText)
        viewModel.dismissHouseholdCleared()
    }

    SettingsPage(
        content = content,
        state = state,
        device = device,
        automations = automations,
        units = units,
        notifications = notifications,
        notificationsAllowed = rememberNotificationsAllowed(),
        // The page's error, unless a dialog shows it.
        error = state.error?.takeIf { !confirmDelete && clearStep == ClearStep.None }?.let { stringResource(it) },
        actions = SettingsActions(
            onBack = onBack,
            onOpenHousehold = onOpenHousehold,
            onOpenNotifications = onOpenNotifications,
            onOpenKitchen = onOpenKitchen,
            onOpenAbout = onOpenAbout,
            onThemeMode = { viewModel.setThemeMode(it) },
            onColorTheme = { viewModel.setColorTheme(it) },
            onUnits = viewModel::setUnits,
            onWeekStart = { viewModel.setWeekStart(it) },
            onAutoGeofence = { viewModel.setAutoGeofence(it) },
            onShareStore = { viewModel.setShareStorePresence(it) },
            onAutoExitUnpack = { viewModel.setAutoExitUnpack(it) },
            onAutoRouteStore = { viewModel.setAutoRouteStore(it) },
            onAutoFreezeThaw = { viewModel.setAutoFreezeThawExpiry(it) },
            onQuietBestBefore = { viewModel.setQuietBestBefore(it) },
            onActionableNotifications = { viewModel.setActionableNotifications(it) },
            onExport = viewModel::export,
            onCrashReports = { viewModel.setCrashReports(it) },
            onTakeTour = { viewModel.takeTour() },
            onSignOut = { viewModel.signOut() },
            onDeleteAccount = {
                viewModel.dismissError()
                confirmDelete = true
            },
            onClearHousehold = {
                viewModel.dismissError()
                clearStep = ClearStep.AreYouSure
            },
        ),
        modifier = modifier,
        snackbar = snackbar,
    )

    when (clearStep) {
        ClearStep.None -> Unit

        ClearStep.AreYouSure -> AlertDialog(
            onDismissRequest = { clearStep = ClearStep.None },
            title = { Text(stringResource(R.string.clear_household_title), style = SpoilNotText.DialogTitle) },
            text = {
                Text(stringResource(R.string.clear_household_body, content?.householdName.orEmpty()))
            },
            confirmButton = {
                TextButton(
                    onClick = { clearStep = ClearStep.Password },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("clear_household_yes"),
                ) { Text(stringResource(R.string.clear_household_yes), style = SpoilNotText.ButtonMedium) }
            },
            dismissButton = {
                TextButton(onClick = { clearStep = ClearStep.None }) {
                    Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
                }
            },
        )

        ClearStep.Password -> PasswordConfirmDialog(
            title = stringResource(R.string.clear_household_password_title),
            body = stringResource(R.string.clear_household_password_body),
            action = stringResource(R.string.clear_household_confirm),
            busy = state.busy,
            error = state.error,
            onDismiss = {
                viewModel.dismissError()
                clearStep = ClearStep.None
            },
            onConfirm = viewModel::clearHouseholdData,
        )
    }

    if (state.askSignOutUnsynced) {
        UnsyncedSignOutDialog(
            onSignOut = { viewModel.signOut(evenIfUnsynced = true) },
            onDismiss = viewModel::dismissSignOutUnsynced,
        )
    }

    if (confirmDelete) {
        DeleteAccountDialog(
            busy = state.busy,
            error = state.error,
            onDismiss = { confirmDelete = false },
            onDelete = viewModel::deleteAccount,
        )
    }
}

/** What Settings' rows and buttons do; [SettingsScreen] wires them to its view model. */
internal class SettingsActions(
    val onBack: () -> Unit = {},
    val onOpenHousehold: () -> Unit = {},
    val onOpenNotifications: () -> Unit = {},
    val onOpenKitchen: () -> Unit = {},
    val onOpenAbout: () -> Unit = {},
    val onThemeMode: (ThemeMode) -> Unit = {},
    val onColorTheme: (ColorTheme) -> Unit = {},
    val onUnits: (Units) -> Unit = {},
    val onWeekStart: (WeekStart) -> Unit = {},
    val onAutoGeofence: (Boolean) -> Unit = {},
    val onShareStore: (Boolean) -> Unit = {},
    val onAutoExitUnpack: (Boolean) -> Unit = {},
    val onAutoRouteStore: (Boolean) -> Unit = {},
    val onAutoFreezeThaw: (Boolean) -> Unit = {},
    val onQuietBestBefore: (Boolean) -> Unit = {},
    val onActionableNotifications: (Boolean) -> Unit = {},
    val onExport: () -> Unit = {},
    val onCrashReports: (Boolean) -> Unit = {},
    val onTakeTour: () -> Unit = {},
    val onSignOut: () -> Unit = {},
    val onDeleteAccount: () -> Unit = {},
    val onClearHousehold: () -> Unit = {},
)

/**
 * Settings (DESIGN 5.6, 20.17): the account as the highlight card, then Household, Notifications and Your kitchen,
 * Appearance, Smart automations, Data, the tour and About as groups of rows, then Sign out as a full-width tonal button, Delete account
 * and, for the owner, Clear household data.
 */
@Composable
internal fun SettingsPage(
    content: SettingsViewModel.Content?,
    state: SettingsViewModel.UiState,
    device: SettingsViewModel.Device,
    units: Units,
    notifications: NotificationPrefs?,
    notificationsAllowed: Boolean,
    error: String?,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    automations: SettingsViewModel.Automations = SettingsViewModel.Automations(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    if (confirmSignOut) {
        SignOutDialog(
            onDismiss = { confirmSignOut = false },
            onConfirm = {
                confirmSignOut = false
                actions.onSignOut()
            },
        )
    }
    PushedScaffold(
        title = stringResource(R.string.settings),
        onBack = actions.onBack,
        modifier = modifier.testTag("screen_settings"),
        snackbarHost = { SpoilNotSnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ErrorText(error)
            AccountCard(content)
            Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                ActionRow(
                    position = SegmentPosition.First,
                    icon = Icons.Rounded.Group,
                    title = stringResource(R.string.settings_household),
                    summary = content?.householdName?.let { name ->
                        pluralStringResource(
                            R.plurals.settings_household_summary,
                            content.memberCount,
                            name,
                            content.memberCount,
                        )
                    },
                    onClick = actions.onOpenHousehold,
                    opensPage = true,
                    modifier = Modifier.testTag("row_household"),
                )
                NotificationsRow(
                    notifications,
                    notificationsAllowed,
                    actions.onOpenNotifications,
                    position = SegmentPosition.Middle,
                )
                ActionRow(
                    position = SegmentPosition.Last,
                    icon = Icons.Rounded.CheckCircle,
                    title = stringResource(R.string.insights_title),
                    summary = stringResource(R.string.settings_kitchen_summary),
                    onClick = actions.onOpenKitchen,
                    opensPage = true,
                    modifier = Modifier.testTag("row_kitchen"),
                )
            }
            AppearanceCard(
                device = device,
                units = units,
                onThemeMode = actions.onThemeMode,
                onColorTheme = actions.onColorTheme,
                onUnits = actions.onUnits,
                onWeekStart = actions.onWeekStart,
            )
            SmartAutomationsSection(
                automations = automations,
                onAutoGeofence = actions.onAutoGeofence,
                onShareStore = actions.onShareStore,
                onAutoExitUnpack = actions.onAutoExitUnpack,
                onAutoRouteStore = actions.onAutoRouteStore,
                onAutoFreezeThaw = actions.onAutoFreezeThaw,
                onQuietBestBefore = actions.onQuietBestBefore,
                onActionableNotifications = actions.onActionableNotifications,
            )
            DataSection(
                busy = state.busy,
                crashReports = device.crashReports,
                onExport = actions.onExport,
                onCrashReports = actions.onCrashReports,
            )
            TourAndAbout(onTakeTour = actions.onTakeTour, onOpenAbout = actions.onOpenAbout)
            TonalButton(
                text = stringResource(R.string.action_sign_out),
                onClick = { confirmSignOut = true },
                icon = Icons.AutoMirrored.Rounded.Logout,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp),
            )
            DangerTextButton(
                stringResource(R.string.action_delete_account),
                enabled = !state.busy,
                onClick = actions.onDeleteAccount,
            )
            if (content?.isOwner == true) {
                DangerTextButton(
                    stringResource(R.string.action_clear_household),
                    enabled = !state.busy,
                    onClick = actions.onClearHousehold,
                    modifier = Modifier.testTag("button_clear_household"),
                )
            }
        }
    }
}

/** The account (DESIGN 20.17): your initials, name and email on the highlight card, and whether you own the household. */
@Composable
private fun AccountCard(content: SettingsViewModel.Content?) {
    val colors = MaterialTheme.colorScheme
    val name = content?.displayName.orEmpty()
    val initials = userInitials(name)
    HighlightCard(Modifier.testTag("card_account")) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterVertically)
                    .size(48.dp)
                    .background(colors.onPrimaryContainer, CircleShape)
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                if (initials == null) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.primaryContainer)
                } else {
                    // Decoration in a circle that doesn't grow, so the letters don't either.
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                        Text(initials, style = SpoilNotText.RowTitle, color = colors.primaryContainer)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = SpoilNotText.CardTitle)
                if (!content?.email.isNullOrBlank()) {
                    Text(content.email.orEmpty(), style = SpoilNotText.RowSupporting)
                }
                if (content != null && isLargeText()) RoleChip(content.isOwner)
            }
            if (content != null && !isLargeText()) RoleChip(content.isOwner)
        }
    }
}

/** "Owner" or "Member" on the account card. */
@Composable
private fun RoleChip(isOwner: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(if (isOwner) R.string.settings_role_owner else R.string.settings_role_member),
        style = SpoilNotText.ChipLabel,
        color = colors.primaryContainer,
        modifier = Modifier
            .background(colors.onPrimaryContainer, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

/** "Sign out?" (DESIGN 20.17): signing out asks first; unsynced changes ask again with what would be lost. */
@Composable
private fun SignOutDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sign_out_title), style = SpoilNotText.DialogTitle) },
        text = { Text(stringResource(R.string.sign_out_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("sign_out_confirm")) {
                Text(stringResource(R.string.action_sign_out), style = SpoilNotText.ButtonMedium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/** Delete account and Clear household data: text buttons in the error color, 48 dp, the width of the page. */
@Composable
private fun DangerTextButton(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text(text, style = SpoilNotText.ButtonMedium) }
}

/** The steps of Clear household data. */
private enum class ClearStep { None, AreYouSure, Password }

/** A password field with a destructive action, for the last step of Clear household data. */
@Composable
private fun PasswordConfirmDialog(
    title: String,
    body: String,
    action: String,
    busy: Boolean,
    error: Int?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = SpoilNotText.DialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(body)
                PasswordField(value = password, onValueChange = {
                    password = it
                }, onImeAction = { onConfirm(password) })
                ErrorText(error?.let { stringResource(it) })
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(password) },
                enabled = !busy && password.isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("clear_household_confirm"),
            ) { Text(action, style = SpoilNotText.ButtonMedium) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), style = SpoilNotText.ButtonMedium)
            }
        },
    )
}

/**
 * Settings' Notifications row: the reminder time, "Off", or after v1 (review UX-02) "Off on this phone" when the
 * member's reminder is on but this phone blocks notifications, which used to read as on. Its tile shows a crossed-out
 * bell then.
 */
@Composable
internal fun NotificationsRow(
    prefs: NotificationPrefs?,
    allowed: Boolean,
    onOpen: () -> Unit,
    position: SegmentPosition = SegmentPosition.Only,
) {
    val blocked = NotificationPrompt.blockedHere(allowed, prefs?.enabled)
    ActionRow(
        position = position,
        icon = if (blocked) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
        title = stringResource(R.string.settings_notifications),
        summary = prefs?.let {
            when {
                !prefs.enabled -> stringResource(R.string.settings_notifications_off)
                blocked -> stringResource(R.string.settings_notifications_blocked)
                else -> stringResource(R.string.settings_notifications_on, formatHour(prefs.hour))
            }
        },
        onClick = onOpen,
        opensPage = true,
        modifier = Modifier.testTag("row_notifications"),
    )
}
