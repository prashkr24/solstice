package app.solstice.jellyfin.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.SpaceGroteskFontFamily
import app.solstice.jellyfin.core.model.AudioSinkCapability
import app.solstice.jellyfin.core.model.DeviceCapabilitiesReport
import app.solstice.jellyfin.core.model.DisplayModeInfo
import app.solstice.jellyfin.core.model.HdrFormatSupport
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.NativeExtensionStatus
import app.solstice.jellyfin.feature.settings.components.SettingsBannerBar
import app.solstice.jellyfin.feature.settings.components.SettingsGroupCard
import app.solstice.jellyfin.feature.settings.components.SettingsToggleRow
import app.solstice.jellyfin.feature.settings.components.SolsticeTextField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full Wholphin `DebugPage` parity (`AppRoute.Diagnostics`):
 * - Device & App info + Heap memory meter
 * - Native Extension Status (FFmpeg, AV1, libass, MPV)
 * - HDR Format Support chips (HDR10, HDR10+, HLG, Dolby Vision)
 * - Supported Display Modes & Refresh Rates
 * - Audio Sink Codec Capabilities
 * - Live 500-Line Color-Coded Logcat Viewer with severity filter (`ALL / V / D / I / W / E`)
 * - Upload Client Logs to Jellyfin Server action with result banner
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    onNavigateBack: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DiagnosticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val uploadButtonFocus = remember { FocusRequester() }
    val logListState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    LaunchedEffect(Unit) {
        if (layoutInfo.isTv) {
            runCatching { uploadButtonFocus.requestFocus() }
        }
    }

    // Auto-scroll live logcat viewer to newest entries when enabled
    val filteredLogs = uiState.filteredLogs
    LaunchedEffect(filteredLogs.size, uiState.autoScrollLogs) {
        if (uiState.autoScrollLogs && filteredLogs.isNotEmpty()) {
            logListState.scrollToItem(filteredLogs.lastIndex)
        }
    }

    SolsticeAmbientCanvas(
        modifier = modifier.fillMaxSize(),
        glowColor = SolsticePalette.TileCyan,
        glowAlpha = 0.14f,
    ) {
        ProvideSolsticePivotScroll(parentFraction = 0.25f) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = PaddingValues(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = layoutInfo.verticalSafePadding,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Top Action Header
                item(key = "diag_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(fallback = uploadButtonFocus),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SolsticeCircularGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onNavigateBack,
                            size = 44.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            SolsticeSectionHeader(
                                title = "Diagnostics",
                                accentPeriod = true,
                                countText = uiState.capabilities?.let { "v${it.appVersion} (${it.buildType})" },
                            )
                        }
                        SolsticeGlassPillButton(
                            text = "Refresh",
                            icon = Icons.Rounded.Refresh,
                            enabled = !uiState.isLoadingCapabilities,
                            onClick = viewModel::refreshCapabilities,
                        )
                        SolsticePrimaryPillButton(
                            text = if (uiState.isUploadingLogs) "Uploading..." else "Upload Client Logs",
                            icon = Icons.Rounded.CloudUpload,
                            enabled = !uiState.isUploadingLogs,
                            onClick = viewModel::uploadLogsToServer,
                            modifier = Modifier.focusRequester(uploadButtonFocus),
                        )
                    }
                }

                // Upload Client Logs Result Banner
                item(key = "diag_upload_banner") {
                    AnimatedVisibility(
                        visible = uiState.uploadResult != null,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(160)),
                    ) {
                        uiState.uploadResult?.let { result ->
                            val bannerMessage = buildString {
                                append(result.message)
                                if (!result.serverLogFileName.isNullOrBlank()) {
                                    append(" — Server file: ${result.serverLogFileName}")
                                }
                            }
                            SettingsBannerBar(
                                banner = SettingsBanner(
                                    message = bannerMessage,
                                    isError = !result.success,
                                ),
                                onDismiss = viewModel::dismissUploadResult,
                            )
                        }
                    }
                }

                // Capabilities Loading / Error / Sections
                if (uiState.isLoadingCapabilities && uiState.capabilities == null) {
                    item(key = "diag_shimmer") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SolsticeShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                shape = RoundedCornerShape(18.dp),
                            )
                            SolsticeShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp),
                                shape = RoundedCornerShape(18.dp),
                            )
                        }
                    }
                } else if (uiState.capabilitiesError != null && uiState.capabilities == null) {
                    item(key = "diag_error") {
                        SolsticeErrorBanner(
                            title = "Device capability scan failed",
                            message = uiState.capabilitiesError.orEmpty(),
                            onRetry = viewModel::refreshCapabilities,
                        )
                    }
                } else {
                    uiState.capabilities?.let { report ->
                        item(key = "diag_device_info") {
                            DeviceAndAppInfoCard(report = report)
                        }

                        item(key = "diag_native_ext") {
                            NativeExtensionsCard(extensions = report.nativeExtensions)
                        }

                        item(key = "diag_hdr_support") {
                            HdrSupportMatrixCard(hdrSupport = report.hdrSupport)
                        }

                        item(key = "diag_display_modes") {
                            DisplayModesCard(
                                modes = report.displayModes,
                                activeModeId = report.activeDisplayModeId,
                            )
                        }

                        item(key = "diag_audio_sinks") {
                            AudioCapabilitiesCard(audioCapabilities = report.audioCapabilities)
                        }
                    }
                }

                // Live 500-Line Color-Coded Logcat Viewer
                item(key = "diag_logcat_viewer") {
                    SettingsGroupCard(
                        eyebrow = "LIVE LOGCAT RING BUFFER • UP TO 500 LINES",
                        title = "Client Log Viewer (${filteredLogs.size} / ${uiState.allLogs.size})",
                        subtitle = "Filter by severity (V/D/I/W/E) or tag and upload logs directly to your Jellyfin server.",
                        accentColor = SolsticePalette.TileCyan,
                    ) {
                        SettingsToggleRow(
                            title = "Verbose Debug Logging",
                            subtitle = "Include verbose Media3, MPV, and Jellyfin SDK diagnostic traces.",
                            icon = Icons.Rounded.Terminal,
                            checked = uiState.verboseLoggingEnabled,
                            onCheckedChange = viewModel::toggleVerboseLogging,
                        )

                        // Severity Filter Bar (ALL / V / D / I / W / E)
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .solsticeFocusGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SolsticeFilterChip(
                                label = "ALL (${uiState.allLogs.size})",
                                selected = uiState.selectedSeverityFilter == null,
                                onClick = { viewModel.selectSeverityFilter(null) },
                            )
                            LogSeverity.entries.forEach { severity ->
                                val count = uiState.countForSeverity(severity)
                                SolsticeFilterChip(
                                    label = "${severity.shortCode()} ($count)",
                                    selected = uiState.selectedSeverityFilter == severity,
                                    onClick = { viewModel.selectSeverityFilter(severity) },
                                )
                            }
                            SolsticeFilterChip(
                                label = if (uiState.autoScrollLogs) "Auto-Scroll: ON" else "Auto-Scroll: PAUSED",
                                selected = uiState.autoScrollLogs,
                                leadingIcon = Icons.Rounded.VerticalAlignBottom,
                                onClick = viewModel::toggleAutoScroll,
                            )
                        }

                        SolsticeTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            label = "Filter logs by tag or message",
                            placeholder = "e.g. ExoPlayer, Playback, Seerr, Jellyfin",
                        )

                        // Color-Coded Scrollable Log Console
                        val consoleShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (layoutInfo.isTv) 320.dp else 360.dp)
                                .clip(consoleShape)
                                .background(Color(0xFF07080C), consoleShape)
                                .border(1.dp, extended.glassBorder, consoleShape)
                                .padding(10.dp),
                        ) {
                            if (filteredLogs.isEmpty()) {
                                SolsticeEmptyState(
                                    title = "No matching log entries",
                                    message = if (uiState.allLogs.isEmpty()) {
                                        "Live log entries will appear here as Solstice runs."
                                    } else {
                                        "Clear the severity filter or search query to view all ${uiState.allLogs.size} captured lines."
                                    },
                                    icon = Icons.Rounded.Terminal,
                                )
                            } else {
                                LazyColumn(
                                    state = logListState,
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    itemsIndexed(
                                        items = filteredLogs,
                                        key = { index, entry -> "${entry.timestampEpochMs}_${entry.tag}_$index" },
                                    ) { _, entry ->
                                        LogLineRow(
                                            entry = entry,
                                            formattedTime = timeFormatter.format(Date(entry.timestampEpochMs)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeviceAndAppInfoCard(report: DeviceCapabilitiesReport) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val heapFraction = if (report.maxHeapMb > 0) {
        (report.usedHeapMb.toFloat() / report.maxHeapMb.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    SettingsGroupCard(
        eyebrow = "DEVICE & RUNTIME",
        title = "App & Hardware Profile",
        accentColor = SolsticePalette.TileCyan,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoMetricTile(label = "App Version", value = "${report.appVersion} (${report.buildType})")
            InfoMetricTile(
                label = "Device",
                value = listOf(report.manufacturer, report.deviceModel)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "Unknown Device" },
            )
            InfoMetricTile(label = "Android OS", value = "Android ${report.androidVersion} (API ${report.apiLevel})")
            InfoMetricTile(label = "Form Factor", value = if (report.isTvDevice) "Android TV (Leanback)" else "Phone / Tablet")
        }

        if (report.maxHeapMb > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceContainer)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "JVM Heap Memory",
                            style = SolsticeTheme.typography.titleSmall,
                            color = colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = "${report.usedHeapMb} MB / ${report.maxHeapMb} MB (${(heapFraction * 100).toInt()}%)",
                        style = SolsticeTheme.typography.labelLarge,
                        color = if (heapFraction > 0.85f) colorScheme.error else colorScheme.primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(heapFraction)
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (heapFraction > 0.85f) colorScheme.error else extended.success),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeExtensionsCard(extensions: NativeExtensionStatus) {
    SettingsGroupCard(
        eyebrow = "NATIVE DECODERS",
        title = "Native Extension Status",
        subtitle = "Verifies bundled prebuilt native libraries for FFmpeg, AV1 (libdav1d), libass, and libmpv.",
        accentColor = SolsticePalette.TileLime,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ExtensionStatusChip("FFmpeg Audio/Video", extensions.ffmpegLoaded)
            ExtensionStatusChip("AV1 (libdav1d)", extensions.av1Loaded)
            ExtensionStatusChip("libass (ASS/SSA)", extensions.libassLoaded)
            ExtensionStatusChip("MPV (libmpv)", extensions.libmpvLoaded)
        }
    }
}

@Composable
private fun ExtensionStatusChip(
    name: String,
    loaded: Boolean,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)
    val accent = if (loaded) extended.success else colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .clip(shape)
            .background(
                if (loaded) extended.success.copy(alpha = 0.14f) else colorScheme.surfaceContainer,
                shape,
            )
            .border(
                width = 1.dp,
                color = if (loaded) extended.success.copy(alpha = 0.45f) else extended.glassBorder,
                shape = shape,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (loaded) Icons.Rounded.CheckCircle else Icons.Rounded.DeveloperBoard,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
        Column {
            Text(
                text = name,
                style = SolsticeTheme.typography.titleSmall,
                color = colorScheme.onSurface,
            )
            Text(
                text = if (loaded) "Loaded" else "Not Loaded",
                style = SolsticeTheme.typography.labelMedium,
                color = accent,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HdrSupportMatrixCard(hdrSupport: List<HdrFormatSupport>) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    SettingsGroupCard(
        eyebrow = "HDR CAPABILITIES",
        title = "HDR & Dolby Vision Format Support",
        subtitle = "Shows hardware-advertised HDR formats alongside your active ExoPlayer overrides.",
        accentColor = SolsticePalette.TileTangerine,
    ) {
        if (hdrSupport.isEmpty()) {
            Text(
                text = "No HDR display capabilities reported by this display.",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                hdrSupport.forEach { hdr ->
                    val shape = RoundedCornerShape(14.dp)
                    val accent = when {
                        hdr.isEffectivelyEnabled -> extended.success
                        hdr.isDeviceSupported -> extended.warning
                        else -> colorScheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .clip(shape)
                            .background(colorScheme.surfaceContainer, shape)
                            .border(1.dp, accent.copy(alpha = 0.45f), shape)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HdrOn,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = hdr.formatName,
                                style = SolsticeTheme.typography.titleSmall,
                                color = colorScheme.onBackground,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SolsticeTechBadge(
                                text = if (hdr.isDeviceSupported) "HW Supported" else "No HW",
                                accentColor = if (hdr.isDeviceSupported) extended.success else null,
                            )
                            if (hdr.overrideMode != HdrOverrideMode.AUTO) {
                                SolsticeTechBadge(
                                    text = hdr.overrideMode.name.replace('_', ' '),
                                    accentColor = extended.warning,
                                )
                            }
                            SolsticeTechBadge(
                                text = if (hdr.isEffectivelyEnabled) "Active" else "Off",
                                accentColor = if (hdr.isEffectivelyEnabled) colorScheme.primary else colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DisplayModesCard(
    modes: List<DisplayModeInfo>,
    activeModeId: Int,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    SettingsGroupCard(
        eyebrow = "HDMI / PANEL MODES",
        title = "Supported Display Modes & Refresh Rates (${modes.size})",
        subtitle = "Used by Refresh Rate & Resolution Switching to match cinema 23.976 / 24 / 50 / 60 / 120 Hz cadences.",
        accentColor = SolsticePalette.TileCyan,
    ) {
        if (modes.isEmpty()) {
            Text(
                text = "No display modes enumerated.",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modes.forEach { mode ->
                    val isActive = mode.modeId == activeModeId
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (isActive) colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else colorScheme.surfaceContainer.copy(alpha = 0.72f),
                                shape,
                            )
                            .border(
                                width = 1.dp,
                                color = if (isActive) colorScheme.primary else extended.glassBorder.copy(alpha = 0.5f),
                                shape = shape,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DisplaySettings,
                            contentDescription = null,
                            tint = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${mode.width}×${mode.height} @ ${String.format(Locale.US, "%.2f", mode.refreshRateHz)} Hz",
                                    style = SolsticeTheme.typography.labelLarge,
                                    color = colorScheme.onBackground,
                                )
                                if (isActive) {
                                    SolsticeTechBadge(text = "ACTIVE", accentColor = colorScheme.primary)
                                }
                                SolsticeTechBadge(text = "ID ${mode.modeId}")
                            }
                            if (mode.alternativeRefreshRatesHz.isNotEmpty()) {
                                val altRates = mode.alternativeRefreshRatesHz.joinToString(", ") {
                                    "${String.format(Locale.US, "%.2f", it)} Hz"
                                }
                                Text(
                                    text = "Seamless alt rates: $altRates",
                                    style = SolsticeTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            if (mode.supportedHdrTypes.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    mode.supportedHdrTypes.forEach { hdrName ->
                                        SolsticeTechBadge(text = hdrName, accentColor = SolsticePalette.TileTangerine)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioCapabilitiesCard(audioCapabilities: List<AudioSinkCapability>) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    SettingsGroupCard(
        eyebrow = "AUDIO SINK & PASSTHROUGH",
        title = "Audio Sink Codec Capabilities (${audioCapabilities.size})",
        subtitle = "Detected Android AudioTrack / HDMI / eARC sink encodings.",
        accentColor = SolsticePalette.TileViolet,
    ) {
        if (audioCapabilities.isEmpty()) {
            Text(
                text = "Standard PCM stereo sink detected (no extended passthrough encodings reported).",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                audioCapabilities.forEach { sink ->
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .clip(shape)
                            .background(colorScheme.surfaceContainer, shape)
                            .border(1.dp, extended.glassBorder, shape)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (sink.isPassthroughSupported) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text(
                                text = sink.encodingName,
                                style = SolsticeTheme.typography.titleSmall,
                                color = colorScheme.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SolsticeTechBadge(text = "${sink.maxChannels} ch")
                                if (sink.isPassthroughSupported) {
                                    SolsticeTechBadge(text = "Passthrough", accentColor = extended.success)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMetricTile(
    label: String,
    value: String,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .clip(shape)
            .background(colorScheme.surfaceContainer, shape)
            .border(1.dp, extended.glassBorder.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = SolsticeTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = SolsticeTheme.typography.titleSmall,
            color = colorScheme.onBackground,
        )
    }
}

@Composable
private fun LogLineRow(
    entry: LogEntry,
    formattedTime: String,
) {
    val severityColor = entry.severity.displayColor()
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = {},
                focusedScale = 1.005f,
                ringWidth = 1.5.dp,
                ringGap = 1.dp,
                showGlowHalo = false,
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = formattedTime,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.sp,
            color = SolsticePalette.QuietInk,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(severityColor.copy(alpha = 0.18f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
            Text(
                text = entry.severity.shortCode(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = severityColor,
            )
        }
        Text(
            text = entry.tag,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            color = SolsticePalette.OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(108.dp),
        )
        Text(
            text = entry.message,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.sp,
            color = if (entry.severity == LogSeverity.ERROR) SolsticePalette.Error else SolsticePalette.OnSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun LogSeverity.shortCode(): String = when (this) {
    LogSeverity.VERBOSE -> "V"
    LogSeverity.DEBUG -> "D"
    LogSeverity.INFO -> "I"
    LogSeverity.WARN -> "W"
    LogSeverity.ERROR -> "E"
}

private fun LogSeverity.displayColor(): Color = when (this) {
    LogSeverity.VERBOSE -> SolsticePalette.QuietInk
    LogSeverity.DEBUG -> SolsticePalette.TileViolet
    LogSeverity.INFO -> SolsticePalette.TileCyan
    LogSeverity.WARN -> SolsticePalette.Warning
    LogSeverity.ERROR -> SolsticePalette.Error
}
