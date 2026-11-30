/*
 * 白い熊 店 (shiroikuma-mise) fork: the Versions pane of an app's page — pick one of the versions
 * known to have existed, have Play asked whether it still serves it, and install it; going down
 * a version is settled before anything is downloaded or uninstalled. It stands in for upstream's
 * ManualDownloadScreen, which is left untouched for the sake of the rebases.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.mise

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.extensions.adaptiveNavigationIcon
import com.aurora.extensions.isWindowCompact
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.AlertDialog
import com.aurora.store.compose.composable.HorizontalDivider
import com.aurora.store.compose.composable.MiseSwitch
import com.aurora.store.compose.composable.ModalBottomSheet
import com.aurora.store.compose.composable.OutlinedButton
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.houseMainButtonBorder
import com.aurora.store.data.model.formatExodusDate
import com.aurora.store.data.room.version.KnownVersion
import com.aurora.store.mise.LocalMiseUi
import com.aurora.store.mise.MiseUiState.ColorSlot
import com.aurora.store.util.PackageUtil
import com.aurora.store.viewmodel.details.AppDetailsViewModel
import com.aurora.store.viewmodel.details.AppDetailsViewModel.VersionRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MiseVersionsScreen(
    packageName: String,
    onRequestInstall: (requestedApp: App) -> Unit,
    viewModel: AppDetailsViewModel = hiltViewModel(key = packageName),
    windowAdaptiveInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2()
) {
    val context = LocalContext.current
    val loadedApp by viewModel.app.collectAsStateWithLifecycle()
    val app = loadedApp ?: return
    val state by viewModel.state.collectAsStateWithLifecycle()
    val versions by viewModel.knownVersions.collectAsStateWithLifecycle()
    val lookupInProgress by viewModel.versionLookupInProgress.collectAsStateWithLifecycle()
    val request by viewModel.versionRequest.collectAsStateWithLifecycle()
    val held by viewModel.isHeld.collectAsStateWithLifecycle()

    // Re-read with the state: an install or an uninstall changes it.
    val installedCode = remember(state) {
        PackageUtil.getInstalledVersionCode(context, packageName)
    }

    LaunchedEffect(Unit) { viewModel.versionCleared.collect { onRequestInstall(it) } }

    (request as? VersionRequest.NeedsUninstall)?.let { needed ->
        DowngradeDialog(
            appName = app.displayName,
            installedVersionName = needed.installedVersionName,
            targetName = versions.nameOf(needed.versionCode),
            onConfirm = viewModel::uninstallForVersion,
            onDismiss = viewModel::dismissVersionRequest
        )
    }

    ScreenContent(
        title = if (windowAdaptiveInfo.isWindowCompact) {
            app.displayName
        } else {
            stringResource(R.string.mise_versions_title)
        },
        inProgress = state.inProgress(),
        newestCode = app.versionCode,
        installedCode = installedCode,
        versions = versions,
        lookupInProgress = lookupInProgress,
        request = request,
        alreadyHeld = held,
        onLookup = viewModel::lookupVersions,
        onPicked = viewModel::checkVersion,
        onEdited = viewModel::clearVersionRequest,
        onInstall = viewModel::requestVersion,
        windowAdaptiveInfo = windowAdaptiveInfo
    )
}

@Composable
private fun ScreenContent(
    title: String,
    inProgress: Boolean,
    newestCode: Long,
    installedCode: Long,
    versions: List<KnownVersion>,
    lookupInProgress: Boolean,
    request: VersionRequest?,
    alreadyHeld: Boolean,
    onLookup: () -> Unit,
    onPicked: (versionCode: Long) -> Unit,
    onEdited: () -> Unit,
    onInstall: (versionCode: Long, hold: Boolean) -> Unit,
    windowAdaptiveInfo: WindowAdaptiveInfo
) {
    val activity = LocalActivity.current as? ComponentActivity
    val focusManager = LocalFocusManager.current
    val ui = LocalMiseUi.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    var codeText by rememberSaveable { mutableStateOf(newestCode.toString()) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var holdWanted by rememberSaveable { mutableStateOf(true) }

    val code = codeText.toLongOrNull()
    val older = code != null && code < newestCode
    val checking = request is VersionRequest.Checking
    val busy = inProgress || checking

    if (showPicker) {
        VersionPickerSheet(
            versions = versions,
            loading = lookupInProgress,
            newestCode = newestCode,
            installedCode = installedCode,
            onSelect = { entry ->
                codeText = entry.versionCode.toString()
                showPicker = false
                onPicked(entry.versionCode)
            },
            onDismiss = { showPicker = false }
        )
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(title = title, navigationIcon = windowAdaptiveInfo.adaptiveNavigationIcon)
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(dimensionResource(R.dimen.spacing_medium)),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
            ) {
                Text(
                    text = stringResource(R.string.mise_versions_hint),
                    style = MaterialTheme.typography.bodyMedium
                )

                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    value = codeText,
                    onValueChange = { typed ->
                        val digits = typed.filter(Char::isDigit).take(18)
                        if (digits != codeText) {
                            codeText = digits
                            onEdited()
                        }
                    },
                    label = { Text(stringResource(R.string.mise_versions_field_label)) },
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    supportingText = {
                        val name = code?.let { versions.nameOrNull(it) }
                        if (name != null) Text(stringResource(R.string.mise_versions_name, name))
                    },
                    trailingIcon = {
                        if (busy) {
                            ContainedLoadingIndicator(
                                modifier = Modifier
                                    .requiredSize(dimensionResource(R.dimen.icon_size_default))
                            )
                        }
                    }
                )

                RequestStatus(request = request?.takeIf { it.versionCode == code })

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    onClick = {
                        // Dismiss the keyboard so the sheet opens over a settled layout
                        focusManager.clearFocus()
                        showPicker = true
                        onLookup()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_list_check),
                        contentDescription = null,
                        modifier = Modifier.requiredSize(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.mise_versions_pick),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Installing the newest version is an ordinary update; holding only makes
                // sense for an older one, which the next check would offer to replace.
                if (older && !alreadyHeld) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(ui.cornerRadius.dp))
                            .clickable(enabled = !busy) { holdWanted = !holdWanted }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_lock),
                            contentDescription = null,
                            modifier = Modifier.requiredSize(22.dp)
                        )
                        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_medium)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mise_versions_hold),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = stringResource(R.string.mise_versions_hold_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = dim
                            )
                        }
                        Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
                        MiseSwitch(checked = holdWanted)
                    }
                }

                Text(
                    text = stringResource(R.string.mise_versions_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = dim
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = dimensionResource(R.dimen.spacing_medium)),
                horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
            ) {
                OutlinedButton(
                    modifier = Modifier.weight(1F),
                    onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }
                ) {
                    Text(
                        text = stringResource(R.string.action_close),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    modifier = Modifier.weight(1F),
                    enabled = !busy && code != null && code > 0 &&
                        (request as? VersionRequest.Unavailable)?.versionCode != code,
                    border = houseMainButtonBorder(),
                    onClick = {
                        focusManager.clearFocus()
                        // An app already held stays held, and takes the tested mark with it.
                        code?.let { onInstall(it, older && (alreadyHeld || holdWanted)) }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_install),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** What Play answered for the version in the field, in one line under it. */
@Composable
private fun RequestStatus(request: VersionRequest?) {
    val ui = LocalMiseUi.current
    val good = Color(ui.colorOf(ColorSlot.HELD_NEW))
    val warn = Color(ui.warnColor)
    val caution = Color(ui.colorOf(ColorSlot.HELD_SKIPPED))

    val (icon, color, text) = when (request) {
        null, is VersionRequest.NeedsUninstall -> return

        is VersionRequest.Checking -> Triple(
            R.drawable.ic_refresh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            stringResource(R.string.mise_versions_checking)
        )

        is VersionRequest.Available ->
            Triple(R.drawable.ic_check, good, stringResource(R.string.mise_versions_available))

        is VersionRequest.Unavailable -> Triple(
            R.drawable.ic_cancel,
            warn,
            stringResource(R.string.mise_versions_unavailable_long, request.versionCode)
        )

        is VersionRequest.Unknown ->
            Triple(R.drawable.ic_help, caution, stringResource(R.string.mise_versions_unknown))

        is VersionRequest.UninstallRefused -> Triple(
            R.drawable.ic_help,
            warn,
            stringResource(R.string.mise_versions_uninstall_refused)
        )
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = color,
            modifier = Modifier.requiredSize(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
private fun DowngradeDialog(
    appName: String,
    installedVersionName: String,
    targetName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val ui = LocalMiseUi.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.mise_versions_downgrade_title),
                color = Color(ui.warnColor),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                stringResource(
                    R.string.mise_versions_downgrade_message,
                    appName,
                    installedVersionName,
                    targetName
                )
            )
        },
        confirmButton = {
            OutlinedButton(onClick = onConfirm, border = houseMainButtonBorder()) {
                Text(
                    text = stringResource(R.string.mise_versions_downgrade_confirm),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.mise_action_cancel))
            }
        }
    )
}

/**
 * The versions known for the app, newest first. A row says what is known about its version:
 * its date, whether it is the installed or the newest one, and what Play answered when it was
 * last asked for.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VersionPickerSheet(
    versions: List<KnownVersion>,
    loading: Boolean,
    newestCode: Long,
    installedCode: Long,
    onSelect: (KnownVersion) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(
                    horizontal = dimensionResource(R.dimen.spacing_medium),
                    vertical = dimensionResource(R.dimen.spacing_xsmall)
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.mise_versions_pick_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                // Exodus is still answering; what the history already holds is shown meanwhile.
                if (loading) ContainedLoadingIndicator(Modifier.requiredSize(24.dp))
            }

            Spacer(Modifier.height(dimensionResource(R.dimen.spacing_xsmall)))

            if (versions.isEmpty()) {
                if (!loading) {
                    Text(
                        text = stringResource(R.string.mise_versions_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(dimensionResource(R.dimen.spacing_medium))
                    )
                } else {
                    Box(Modifier.height(dimensionResource(R.dimen.spacing_large)))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .padding(horizontal = dimensionResource(R.dimen.spacing_small))
                        .clip(RoundedCornerShape(dimensionResource(R.dimen.radius_medium)))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    items(items = versions, key = { it.versionCode }) { entry ->
                        VersionRow(
                            entry = entry,
                            isNewest = entry.versionCode == newestCode,
                            isInstalled = entry.versionCode == installedCode,
                            onClick = { onSelect(entry) }
                        )
                        HorizontalDivider()
                    }
                }
            }

            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun VersionRow(
    entry: KnownVersion,
    isNewest: Boolean,
    isInstalled: Boolean,
    onClick: () -> Unit
) {
    val ui = LocalMiseUi.current
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = dimensionResource(R.dimen.spacing_large),
                vertical = dimensionResource(R.dimen.spacing_small)
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (entry.versionName.isBlank()) {
                    entry.versionCode.toString()
                } else {
                    "${entry.versionName} (${entry.versionCode})"
                },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    if (entry.releaseDate.isNotBlank()) {
                        formatExodusDate(entry.releaseDate)
                    } else {
                        stringResource(R.string.mise_versions_seen_on, formatDay(entry.seenAt))
                    },
                    stringResource(R.string.mise_versions_installed).takeIf { isInstalled },
                    stringResource(R.string.mise_versions_newest).takeIf { isNewest }
                ).joinToString("  •  "),
                style = MaterialTheme.typography.bodySmall,
                color = dim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        entry.available?.let { available ->
            val color = Color(if (available) ui.colorOf(ColorSlot.HELD_NEW) else ui.warnColor)
            Spacer(Modifier.width(dimensionResource(R.dimen.spacing_small)))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(
                            if (available) R.drawable.ic_check else R.drawable.ic_cancel
                        ),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.requiredSize(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            if (available) {
                                R.string.mise_versions_available
                            } else {
                                R.string.mise_versions_unavailable
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                }
                entry.checkedAt?.let {
                    Text(
                        text = formatDay(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = dim
                    )
                }
            }
        }
    }
}

/** The name the history has for [versionCode], when it has one. */
private fun List<KnownVersion>.nameOrNull(versionCode: Long): String? =
    firstOrNull { it.versionCode == versionCode }?.versionName?.takeIf { it.isNotBlank() }

private fun List<KnownVersion>.nameOf(versionCode: Long): String =
    nameOrNull(versionCode) ?: versionCode.toString()

private fun formatDay(epochMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(epochMillis))
