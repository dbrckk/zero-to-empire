package com.zerotoempire.game

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import java.io.IOException
import java.nio.charset.CharacterCodingException

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle
import android.content.ClipboardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * In-game settings: audio and haptics controls, language preference, save export/import,
 * stats, and a double-confirmed local reset. Preferences live outside the game save
 * so they survive an empire reset.
 */
@Composable
fun SettingsDialog(
    vm: GameViewModel,
    state: GameState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findSettingsActivity() }
    val settings by GameSettings.state.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    val importStatus by vm.saveImportStatus.collectAsStateWithLifecycle()
    val clipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    var confirmReset by remember { mutableStateOf(false) }
    var showLanguages by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<SaveImportPreview?>(null) }
    var showSaveFiles by rememberSaveable { mutableStateOf(false) }
    var saveTransferNotice by rememberSaveable { mutableStateOf<String?>(null) }
    var workingWithFile by remember { mutableStateOf(false) }
    val fileScope = rememberCoroutineScope()
    val telemetry = remember(context) { LocalGrowthTelemetry(context.applicationContext) }
    LaunchedEffect(Unit) { telemetry.track(GrowthEvent.SettingsOpened("hud")) }

    val onLabel = stringResource(R.string.settings_on)
    val offLabel = stringResource(R.string.settings_off)
    val copiedLabel = stringResource(R.string.settings_copied)
    val importedLabel = stringResource(R.string.settings_imported)
    val invalidLabel = stringResource(R.string.settings_invalid)
    val savedFileLabel = stringResource(R.string.settings_save_file_written)
    val fileErrorLabel = stringResource(R.string.settings_save_file_error)
    val savingImport = importStatus == SaveImportStatus.WRITING
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null && !workingWithFile) {
            val payload = vm.exportSave()
            workingWithFile = true
            fileScope.launch {
                try {
                    val name = writePortableSave(context.contentResolver, uri, payload)
                    saveTransferNotice = name?.let { context.getString(R.string.settings_save_file_written_named, it) }
                        ?: savedFileLabel
                } catch (_: IOException) {
                    saveTransferNotice = fileErrorLabel
                } catch (_: SecurityException) {
                    saveTransferNotice = fileErrorLabel
                } finally {
                    workingWithFile = false
                }
            }
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !workingWithFile && !savingImport) {
            workingWithFile = true
            fileScope.launch {
                try {
                    val preview = readPortableSave(context.contentResolver, uri)
                    if (preview != null) {
                        saveTransferNotice = null
                        pendingImport = preview
                    } else {
                        saveTransferNotice = invalidLabel
                    }
                } catch (_: CharacterCodingException) {
                    saveTransferNotice = invalidLabel
                } catch (_: IOException) {
                    saveTransferNotice = fileErrorLabel
                } catch (_: SecurityException) {
                    saveTransferNotice = fileErrorLabel
                } finally {
                    workingWithFile = false
                }
            }
        }
    }
    val needsSaveRetry = importStatus == SaveImportStatus.UNSAVED
    val pinnedImportNotice = when (importStatus) {
        SaveImportStatus.IDLE -> null
        SaveImportStatus.WRITING -> stringResource(R.string.settings_import_saving)
        SaveImportStatus.SAVED -> importedLabel
        SaveImportStatus.UNSAVED -> stringResource(R.string.settings_import_unconfirmed)
    }
    val noClipboardLabel = stringResource(R.string.settings_no_clipboard)
    val storeUrl = "https://play.google.com/store/apps/details?id=${context.packageName}"
    val shareAppMessage = stringResource(R.string.settings_share_app_message, storeUrl)
    val shareChooserTitle = stringResource(R.string.share_chooser_title)
    val musicVolumeLabel = stringResource(R.string.settings_volume, (settings.musicVolume * 100).toInt())
    val sfxVolumeLabel = stringResource(R.string.settings_sfx_volume, (settings.sfxVolume * 100).toInt())
    var previewUnavailable by remember { mutableStateOf(false) }
    val canPreviewSfx = settings.sfxEnabled && settings.sfxVolume > 0f
    DisposableEffect(Unit) { onDispose { GameSfxBus.stopPreview() } }

    val sharePayload = rememberEmpireSharePayload(state, meta)
    val copyCurrentSave: () -> String = {
        val payload = vm.exportSave()
        if (clipboard == null) {
            noClipboardLabel
        } else {
            try {
                val saveClip = ClipData.newPlainText("ZERO EMPIRE SAVE", payload).apply {
                    // Android may redact the preview; the clipboard remains pasteable.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        description.extras = PersistableBundle().apply {
                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                        }
                    }
                }
                clipboard.setPrimaryClip(saveClip)
                copiedLabel
            } catch (_: SecurityException) {
                noClipboardLabel
            }
        }
    }
    val shareAction = rememberEmpireShareAction(sharePayload)
    // Keep the scroll position while the preview owns the only settings window.
    val settingsScroll = rememberScrollState()

    if (pendingImport == null && !showSaveFiles) AlertDialog(
        onDismissRequest = {
            vm.clearImportNotice()
            onDismiss()
        },
        containerColor = EmpireColors.Void,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(stringResource(R.string.settings_title), color = EmpireColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text(stringResource(R.string.settings_subtitle), color = EmpireColors.TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Black)
                pinnedImportNotice?.let { message ->
                    Text(
                        message, color = EmpireColors.GoldBright, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 5.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                if (needsSaveRetry) {
                    SettingsActionRow(stringResource(R.string.settings_import_retry_write), accent = EmpireColors.Gold) {
                        saveTransferNotice = null
                        vm.retryImportedSave()
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 500.dp).verticalScroll(settingsScroll),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (meta.onboardingCompleted && state.canRestoreFirstEmpireGuide) {
                    SettingsActionRow(stringResource(R.string.first_steps_restore), accent = EmpireColors.Gold) {
                        if (vm.restoreFirstEmpireGuide()) onDismiss()
                    }
                }
                SettingsSection(stringResource(R.string.settings_audio))
                SettingsToggleRow(stringResource(R.string.settings_music), if (settings.musicEnabled) onLabel else offLabel, settings.musicEnabled) {
                    GameSettings.setMusicEnabled(!settings.musicEnabled)
                }
                Text(musicVolumeLabel, color = EmpireColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = settings.musicVolume,
                    onValueChange = { GameSettings.setMusicVolume(it) },
                    valueRange = 0f..1f,
                    enabled = settings.musicEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = EmpireColors.GoldBright,
                        activeTrackColor = EmpireColors.Gold,
                        inactiveTrackColor = EmpireColors.SurfaceHigh,
                    ),
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = musicVolumeLabel
                        stateDescription = "${(settings.musicVolume * 100).toInt()}%"
                    }
                )
                SettingsToggleRow(stringResource(R.string.settings_sfx), if (settings.sfxEnabled) onLabel else offLabel, settings.sfxEnabled) {
                    GameSettings.setSfxEnabled(!settings.sfxEnabled)
                }
                Text(sfxVolumeLabel, color = EmpireColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = settings.sfxVolume,
                    onValueChange = { GameSettings.setSfxVolume(it) },
                    valueRange = 0f..1f,
                    enabled = settings.sfxEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = EmpireColors.Cyan,
                        activeTrackColor = EmpireColors.Cyan,
                        inactiveTrackColor = EmpireColors.SurfaceHigh,
                    ),
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = sfxVolumeLabel
                        stateDescription = "${(settings.sfxVolume * 100).toInt()}%"
                    },
                )
                SettingsActionRow(
                    stringResource(if (canPreviewSfx) R.string.settings_sfx_preview else R.string.settings_sfx_preview_muted),
                    accent = if (canPreviewSfx) EmpireColors.Cyan else EmpireColors.TextSecondary,
                    enabled = canPreviewSfx,
                ) {
                    previewUnavailable = !GameSfxBus.preview()
                }
                if (canPreviewSfx && previewUnavailable) {
                    Text(
                        stringResource(R.string.settings_sfx_preview_unavailable),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = EmpireColors.TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                SettingsToggleRow(stringResource(R.string.settings_vibrations), if (settings.hapticsEnabled) onLabel else offLabel, settings.hapticsEnabled) {
                    GameSettings.setHapticsEnabled(!settings.hapticsEnabled)
                }

                SettingsSection(stringResource(R.string.settings_automation))
                SettingsToggleRow(stringResource(R.string.settings_auto_invest), if (settings.autoInvestEnabled) onLabel else offLabel, settings.autoInvestEnabled) {
                    GameSettings.setAutoInvestEnabled(!settings.autoInvestEnabled)
                }

                SettingsSection(stringResource(R.string.settings_visuals))
                SettingsToggleRow(stringResource(R.string.settings_reduce_motion), if (settings.reduceMotion) onLabel else offLabel, settings.reduceMotion) {
                    GameSettings.setReduceMotion(!settings.reduceMotion)
                }

                SettingsSection(stringResource(R.string.settings_stats))
                SettingsStatRow(stringResource(R.string.settings_all_time), EmpireNumberFormat.money(state.eraLifetimeCash))
                SettingsStatRow(stringResource(R.string.settings_era), eraName(EmpireEras.current(state.eraLifetimeCash)))
                SettingsStatRow(stringResource(R.string.settings_ascensions), meta.prestigeCount.toString())
                SettingsStatRow(stringResource(R.string.settings_taps), meta.totalTaps.toString())
                SettingsStatRow(stringResource(R.string.settings_purchases), meta.totalPurchases.toString())
                SettingsStatRow(stringResource(R.string.settings_dynasty), stringResource(R.string.settings_dynasty_rank, DynastyProgression.status(state, meta).rank.level))

                SettingsSection(stringResource(R.string.settings_save))
                SettingsActionRow(stringResource(R.string.settings_reset), accent = EmpireColors.Gold, enabled = !savingImport) {
                    confirmReset = true
                }

                SettingsSection(stringResource(R.string.settings_community))
                SettingsActionRow(stringResource(R.string.settings_rate)) {
                    val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${context.packageName}"))
                    try {
                        context.startActivity(market)
                    } catch (_: ActivityNotFoundException) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl)))
                    }
                }
                SettingsActionRow(
                    stringResource(if (shareAction.preparing) R.string.share_card_preparing else R.string.settings_share_card),
                    enabled = !shareAction.preparing,
                    onClick = shareAction.perform,
                )
                SettingsActionRow(stringResource(R.string.settings_share_app)) {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareAppMessage)
                    }
                    context.startActivity(Intent.createChooser(send, shareChooserTitle))
                }

             }
        },
        confirmButton = {
            // Keep file recovery accessible after a clipboard restore and on
            // small screens without making the player scroll across sliders.
            val backupsLabel = stringResource(R.string.settings_save_files)
            val compactPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        saveTransferNotice = null
                        showSaveFiles = true
                    },
                    enabled = !savingImport && !workingWithFile,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        .semantics { contentDescription = backupsLabel },
                    contentPadding = compactPadding,
                ) {
                    Text(
                        stringResource(R.string.settings_save_files_short),
                        color = if (savingImport || workingWithFile) EmpireColors.TextSecondary else EmpireColors.Cyan,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(
                    onClick = { showLanguages = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = compactPadding,
                ) {
                    Text(stringResource(R.string.settings_language), color = EmpireColors.Cyan, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        vm.clearImportNotice()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        .border(1.dp, EmpireColors.Gold.copy(alpha = .42f), RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = EmpireColors.GoldBright),
                    contentPadding = compactPadding,
                ) {
                    Text(stringResource(R.string.close), fontWeight = FontWeight.Black)
                }
            }
        }
    )

    if (showSaveFiles && pendingImport == null) {
        AlertDialog(
            onDismissRequest = { if (!workingWithFile) showSaveFiles = false },
            containerColor = EmpireColors.Void,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.settings_save_files), color = EmpireColors.Gold) },
            text = {
                Column(
                    Modifier.heightIn(max = 350.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Text(
                        stringResource(R.string.settings_save_file_help),
                        color = EmpireColors.TextSecondary,
                        fontSize = 14.sp,
                    )
                    SettingsActionRow(
                        stringResource(R.string.settings_save_file_export),
                        enabled = !workingWithFile && !savingImport,
                    ) {
                        saveTransferNotice = null
                        try { exportFile.launch("Zero-to-Empire.json") }
                        catch (_: ActivityNotFoundException) { saveTransferNotice = fileErrorLabel }
                    }
                    SettingsActionRow(
                        stringResource(R.string.settings_save_file_import),
                        enabled = !workingWithFile && !savingImport,
                    ) {
                        saveTransferNotice = null
                        try { importFile.launch(arrayOf("*/*")) }
                        catch (_: ActivityNotFoundException) { saveTransferNotice = fileErrorLabel }
                    }
                    SettingsActionRow(
                        stringResource(R.string.settings_export),
                        enabled = !workingWithFile && !savingImport,
                    ) {
                        saveTransferNotice = copyCurrentSave()
                    }
                    SettingsActionRow(
                        stringResource(R.string.settings_import),
                        enabled = !workingWithFile && !savingImport,
                    ) {
                        // Only inspect text copied by the player. Never resolve a clipboard URI.
                        val raw = try {
                            clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)?.text?.toString().orEmpty()
                        } catch (_: SecurityException) {
                            saveTransferNotice = noClipboardLabel
                            return@SettingsActionRow
                        }
                        val candidate = SaveTransfer.inspectPortable(raw)
                        if (candidate == null) {
                            saveTransferNotice = invalidLabel
                        } else {
                            saveTransferNotice = null
                            pendingImport = candidate
                        }
                    }
                    val notice = if (workingWithFile) {
                        stringResource(R.string.settings_save_file_working)
                    } else saveTransferNotice
                    notice?.let {
                        Text(
                            it,
                            color = EmpireColors.GoldBright,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showSaveFiles = false },
                    enabled = !workingWithFile,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.settings_back_from_backups)) }
            },
        )
    }

    if (showLanguages) {
        AlertDialog(
            onDismissRequest = { showLanguages = false },
            containerColor = EmpireColors.Void,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.settings_language), color = EmpireColors.Cyan) },
            text = {
                Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        GameSettings.LANGUAGE_SYSTEM to R.string.settings_auto,
                        GameSettings.LANGUAGE_EN to R.string.settings_english,
                        GameSettings.LANGUAGE_FR to R.string.settings_french,
                    ).forEach { (locale, label) ->
                        val selected = settings.language == locale
                        LanguageButton(stringResource(label), selected, Modifier.fillMaxWidth()) {
                            showLanguages = false
                            if (!selected) {
                                GameSettings.setLanguage(locale)
                                activity?.recreate()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguages = false }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    pendingImport?.let { preview ->
        // Compare against a stable opening snapshot, not a balance that changes
        // every income tick. Copy-current still exports the latest live state.
        val currentAtReview = remember(preview) { state }
        SaveImportReview(
            current = currentAtReview,
            incoming = preview.state,
            documentName = preview.documentName,
            onCopyCurrent = copyCurrentSave,
            onCancel = { pendingImport = null },
            onReplace = {
                pendingImport = null
                showSaveFiles = false
                saveTransferNotice = null
                vm.importSave(preview)
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = EmpireColors.Void,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.settings_reset_title), color = EmpireColors.Gold, fontWeight = FontWeight.Black) },
            text = {
                Text(
                    stringResource(R.string.settings_reset_body),
                    color = EmpireColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                EmpireGoldButton(
                    text = stringResource(R.string.settings_reset_confirm),
                    onClick = {
                        confirmReset = false
                        onDismiss()
                        vm.resetSave()
                    },
                    textSize = 12,
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String) {
    EmpireSectionHeader(title)
}

@Composable
private fun SettingsToggleRow(label: String, value: String, active: Boolean, onClick: () -> Unit) {
    EmpirePanel(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Switch, onClick = onClick)
            .semantics { stateDescription = value },
        shape = RoundedCornerShape(14.dp),
        accent = if (active) EmpireColors.Cyan else Color.White,
        strong = active,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = EmpireColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                value,
                color = if (active) EmpireColors.Cyan else EmpireColors.TextSecondary,
                fontWeight = FontWeight.Black,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun LanguageButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    EmpirePanel(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        accent = if (selected) EmpireColors.Violet else Color.White,
        strong = selected,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = if (selected) EmpireColors.TextPrimary else EmpireColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun SaveImportReview(
    current: GameState,
    incoming: GameState,
    documentName: String?,
    onCancel: () -> Unit,
    onReplace: () -> Unit,
    onCopyCurrent: () -> String,
) {
    var copyStatus by remember { mutableStateOf<String?>(null) }
    val lowerProgress = remember(current, incoming) {
        incoming.allTimeCash < current.allTimeCash ||
            incoming.eraLifetimeCash < current.eraLifetimeCash ||
            incoming.prestigePoints < current.prestigePoints ||
            !incoming.hiredManagerIds.containsAll(current.hiredManagerIds) ||
            current.businesses.any { business ->
                (incoming.businesses.firstOrNull { it.id == business.id }?.level ?: 0) < business.level
            } ||
            current.upgradeRanks.any { (id, rank) -> (incoming.upgradeRanks[id] ?: 0) < rank }
    }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.settings_import_review_title), fontWeight = FontWeight.Black) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(stringResource(R.string.settings_import_review_body))
                documentName?.let {
                    Text(
                        stringResource(R.string.settings_import_selected_file, it),
                        color = EmpireColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    stringResource(
                        R.string.settings_import_compare,
                        EmpireEras.current(current.eraLifetimeCash).index + 1,
                        EmpireEras.current(incoming.eraLifetimeCash).index + 1,
                        current.businesses.count { it.level > 0 },
                        incoming.businesses.count { it.level > 0 },
                        current.prestigePoints, incoming.prestigePoints,
                        current.hiredManagerIds.size, incoming.hiredManagerIds.size,
                    ),
                    color = EmpireColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(
                        R.string.settings_import_balances,
                        EmpireNumberFormat.money(current.cash),
                        EmpireNumberFormat.money(incoming.cash),
                        current.gems, incoming.gems,
                    ),
                    color = EmpireColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                if (lowerProgress) {
                    Text(stringResource(R.string.settings_import_less_progress), color = EmpireColors.GoldBright)
                }
                if (incoming.gems < current.gems) {
                    Text(stringResource(R.string.settings_import_fewer_gems), color = EmpireColors.GoldBright)
                }
                TextButton(onClick = { copyStatus = onCopyCurrent() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.settings_import_copy_current))
                }
                copyStatus?.let { message ->
                    Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onReplace, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.settings_import_replace), color = EmpireColors.GoldBright, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun SettingsActionRow(label: String, accent: androidx.compose.ui.graphics.Color = EmpireColors.Cyan, enabled: Boolean = true, onClick: () -> Unit) {
    EmpirePanel(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        accent = accent,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = accent, fontWeight = FontWeight.Black, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SettingsStatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = EmpireColors.TextSecondary, fontSize = 11.sp)
        Text(value, color = EmpireColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Black)
    }
}

private tailrec fun Context.findSettingsActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSettingsActivity()
    else -> null
}
