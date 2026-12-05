package com.codythelildev.touchemu

import android.os.Bundle
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.codythelildev.touchemu.ui.theme.TouchEmuTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

const val GT_I9000_ROM_URL =
    "https://archive.org/download/ohnowhatshouldicallthis/SAMFW.COM_GT-I9000_NEE_I9000XWJWB.zip"

data class RomCatalogItem(
    val id: String,
    val name: String,
    val uiSkin: String,
    val androidVersion: String,
    val arch: String,
    val packageSize: String,
    val downloadUrl: String,
    val defaultSettings: RomSettings
)

data class InstalledRom(
    val id: String,
    val name: String,
    val uiSkin: String,
    val androidVersion: String,
    val arch: String,
    val storageGb: String,
    val romDirPath: String = "",
    val kernelPath: String = "",
    val systemImgPath: String = "",
    val cacheImgPath: String = "",
    val romSettings: RomSettings
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("uiSkin", uiSkin)
        put("androidVersion", androidVersion)
        put("arch", arch)
        put("storageGb", storageGb)
        put("romDirPath", romDirPath)
        put("kernelPath", kernelPath)
        put("systemImgPath", systemImgPath)
        put("cacheImgPath", cacheImgPath)
        put("romSettings", romSettings.toJson())
    }
}

private enum class AppRoute {
    LIBRARY,
    SETTINGS,
    VIEWPORT
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TouchEmuRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchEmuRoot() {
    val context = LocalContext.current
    val repository = remember(context) {
        TouchEmuPreferencesRepository(context.touchEmuDataStore)
    }
    val scope = rememberCoroutineScope()
    val persistentState by repository.stateFlow.collectAsState(
        initial = TouchEmuPersistentState()
    )

    val appSettings = persistentState.appSettings
    val installedRoms = persistentState.installedRoms
    val romSettingsById = persistentState.romSettingsById

    val isDark = when (appSettings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val catalogRoms = remember {
        listOf(
            RomCatalogItem(
                id = "samsung_gt_i9000_touchwiz_236",
                name = "Samsung GT-I9000 • TouchWiz",
                uiSkin = "TouchWiz",
                androidVersion = "Android 2.3.6 (API 10) (Build GINGERBREAD)",
                arch = "armeabi-v7a",
                packageSize = "I9000XWJWB NEE",
                downloadUrl = GT_I9000_ROM_URL,
                defaultSettings = RomSettings(
                    ramMb = 286,
                    dpi = 240,
                    resolution = "480x800 (WVGA)",
                    touchWizGlow = true,
                    enableAudioBridge = true
                )
            )
        )
    }

    val hydratedRoms = remember(installedRoms, romSettingsById) {
        installedRoms.map { rom ->
            val saved = romSettingsById[rom.id]
            if (saved != null) rom.copy(romSettings = saved) else rom
        }
    }

    var expandedRomId by remember { mutableStateOf<String?>(null) }
    var editingRomId by remember { mutableStateOf<String?>(null) }
    var activeBootRom by remember { mutableStateOf<InstalledRom?>(null) }
    var route by remember { mutableStateOf(AppRoute.LIBRARY) }
    var showDownloadSheet by remember { mutableStateOf(false) }

    TouchEmuTheme(
        darkTheme = isDark,
        dynamicColor = appSettings.dynamicColor
    ) {
        AnimatedContent(
            targetState = route,
            transitionSpec = {
                if (appSettings.springAnimations) {
                    (fadeIn(tween(260)) + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    )).togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.97f))
                } else {
                    fadeIn(tween(160)).togetherWith(fadeOut(tween(140)))
                }
            },
            label = "app_route_transition"
        ) { currentRoute ->
            when (currentRoute) {
                AppRoute.SETTINGS -> {
                    SettingsScreen(
                        appSettings = appSettings,
                        downloadedCount = hydratedRoms.size,
                        onUpdateSettings = { updated ->
                            scope.launch {
                                repository.saveAppSettings(updated)
                            }
                        },
                        onClearAllRoms = {
                            scope.launch {
                                repository.clearAllRoms(hydratedRoms)
                                expandedRomId = null
                            }
                        },
                        onBack = { route = AppRoute.LIBRARY }
                    )
                }

                AppRoute.VIEWPORT -> {
                    val running = activeBootRom
                    if (running != null) {
                        RealQemuViewportScreen(
                            rom = running,
                            onShutdown = {
                                QemuNativeBridge.nativeStopVm()
                                activeBootRom = null
                                route = AppRoute.LIBRARY
                            }
                        )
                    } else {
                        route = AppRoute.LIBRARY
                    }
                }

                AppRoute.LIBRARY -> {
                    RomLibraryScreen(
                        installedRoms = hydratedRoms,
                        expandedRomId = expandedRomId,
                        springEnabled = appSettings.springAnimations,
                        onToggleExpand = { id ->
                            expandedRomId = if (expandedRomId == id) null else id
                        },
                        onOpenRomSettings = { id -> editingRomId = id },
                        onDeleteRom = { id ->
                            scope.launch {
                                repository.removeRom(
                                    romId = id,
                                    currentRoms = hydratedRoms,
                                    currentMap = romSettingsById
                                )
                                if (expandedRomId == id) expandedRomId = null
                                if (editingRomId == id) editingRomId = null
                            }
                        },
                        onBootRom = { rom ->
                            activeBootRom = rom
                            route = AppRoute.VIEWPORT
                        },
                        onOpenDownloadSheet = { showDownloadSheet = true },
                        onOpenSettings = { route = AppRoute.SETTINGS }
                    )
                }
            }
        }

        val targetEditingRom = hydratedRoms.find { it.id == editingRomId }
        if (targetEditingRom != null) {
            RomSettingsBottomSheet(
                romName = targetEditingRom.name,
                androidVersion = targetEditingRom.androidVersion,
                currentSettings = targetEditingRom.romSettings,
                onDismiss = { editingRomId = null },
                onSaveSettings = { updated ->
                    val updatedList = hydratedRoms.map { rom ->
                        if (rom.id == targetEditingRom.id) rom.copy(romSettings = updated) else rom
                    }
                    scope.launch {
                        repository.saveRomSettings(
                            romId = targetEditingRom.id,
                            romSettings = updated,
                            currentMap = romSettingsById
                        )
                        repository.saveInstalledRoms(updatedList)
                    }
                    editingRomId = null
                }
            )
        }

        if (showDownloadSheet) {
            DownloadRomBottomSheet(
                catalog = catalogRoms,
                installedRoms = hydratedRoms,
                onDismiss = { showDownloadSheet = false },
                onRomDownloaded = { item, extracted ->
                    val effectiveSettings = romSettingsById[item.id] ?: item.defaultSettings
                    val totalBytes = (extracted.romDir.listFiles()?.sumOf { it.length() } ?: 0L)
                    val realSizeLabel = if (totalBytes > 0L) {
                        String.format(Locale.US, "%.1f MB", totalBytes / (1024f * 1024f))
                    } else {
                        item.packageSize
                    }

                    val newInstalled = InstalledRom(
                        id = item.id,
                        name = item.name,
                        uiSkin = item.uiSkin,
                        androidVersion = item.androidVersion,
                        arch = item.arch,
                        storageGb = realSizeLabel,
                        romDirPath = extracted.romDir.absolutePath,
                        kernelPath = extracted.kernelFile.absolutePath,
                        systemImgPath = extracted.systemImageFile.absolutePath,
                        cacheImgPath = extracted.cacheImageFile?.absolutePath ?: "",
                        romSettings = effectiveSettings
                    )
                    val updatedList = buildList {
                        add(newInstalled)
                        addAll(hydratedRoms.filterNot { it.id == item.id })
                    }
                    val updatedSettingsMap = romSettingsById + (item.id to effectiveSettings)

                    scope.launch {
                        repository.saveRomSettingsMap(updatedSettingsMap)
                        repository.saveInstalledRoms(updatedList)
                    }

                    expandedRomId = newInstalled.id
                    showDownloadSheet = false

                    if (appSettings.autoBootAfterDownload) {
                        activeBootRom = newInstalled
                        route = AppRoute.VIEWPORT
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RomLibraryScreen(
    installedRoms: List<InstalledRom>,
    expandedRomId: String?,
    springEnabled: Boolean,
    onToggleExpand: (String) -> Unit,
    onOpenRomSettings: (String) -> Unit,
    onDeleteRom: (String) -> Unit,
    onBootRom: (InstalledRom) -> Unit,
    onOpenDownloadSheet: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "TouchEmu",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "ROM Library • Real QEMU ARM VM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onOpenDownloadSheet,
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Download ROM") },
                text = { Text("Download ROM") },
                shape = RoundedCornerShape(20.dp)
            )
        }
    ) { innerPadding ->
        if (installedRoms.isEmpty()) {
            EmptyRomLibraryState(
                onClickPlus = onOpenDownloadSheet,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    LibraryHeaderBanner(count = installedRoms.size)
                }

                items(installedRoms, key = { it.id }) { rom ->
                    InstalledRomCard(
                        rom = rom,
                        isExpanded = expandedRomId == rom.id,
                        springEnabled = springEnabled,
                        onClick = { onToggleExpand(rom.id) },
                        onOpenRomSettings = { onOpenRomSettings(rom.id) },
                        onDeleteRom = { onDeleteRom(rom.id) },
                        onBoot = { onBootRom(rom) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(76.dp))
                }
            }
        }
    }
}

@Composable
fun EmptyRomLibraryState(
    onClickPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .clickable { onClickPlus() }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Click plus to download a new ROM",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "No ROMs in Library",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Click + to download Samsung GT-I9000 TouchWiz (I9000XWJWB) from Archive.org and boot it in QEMU.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onClickPlus,
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Browse ROM Library")
        }
    }
}

@Composable
fun LibraryHeaderBanner(count: Int) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeveloperBoard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = "TouchEmu QEMU VM Engine",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "$count unpacked Odin firmware • zImage + factoryfs.rfs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun InstalledRomCard(
    rom: InstalledRom,
    isExpanded: Boolean,
    springEnabled: Boolean,
    onClick: () -> Unit,
    onOpenRomSettings: () -> Unit,
    onDeleteRom: () -> Unit,
    onBoot: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (isExpanded) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        animationSpec = tween(220),
        label = "rom_card_color"
    )

    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = if (springEnabled) {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        } else {
            tween(180)
        },
        label = "rom_card_arrow"
    )

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable { onClick() }
            .then(
                if (springEnabled) {
                    Modifier.animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                } else {
                    Modifier.animateContentSize(animationSpec = tween(180))
                }
            )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rom.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${rom.androidVersion} • ${rom.storageGb}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onDeleteRom) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete ROM",
                        tint = MaterialTheme.colorScheme.error
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Expand",
                    modifier = Modifier.rotate(arrowRotation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AssistChip(
                            onClick = {},
                            label = { Text(rom.uiSkin) }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text(rom.romSettings.resolution.substringBefore(" ")) }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("${rom.romSettings.ramMb} MB") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Memory,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onBoot,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start", fontWeight = FontWeight.SemiBold)
                        }

                        FilledTonalIconButton(
                            onClick = onOpenRomSettings,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "ROM Settings")
                        }

                        FilledTonalIconButton(
                            onClick = onDeleteRom,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove ROM",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadRomBottomSheet(
    catalog: List<RomCatalogItem>,
    installedRoms: List<InstalledRom>,
    onDismiss: () -> Unit,
    onRomDownloaded: (RomCatalogItem, ExtractedOdinFirmware) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    var downloadingId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var progressText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = {
            if (downloadingId == null) onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ROM Library",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Downloads & extracts Samsung Odin partitions (zImage + factoryfs.rfs) from Archive.org.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            catalog.forEach { item ->
                val existingRom = installedRoms.find { it.id == item.id }
                val isFilesReady = existingRom != null &&
                    existingRom.kernelPath.isNotBlank() &&
                    File(existingRom.kernelPath).exists() &&
                    existingRom.systemImgPath.isNotBlank() &&
                    File(existingRom.systemImgPath).exists()
                val isDownloading = downloadingId == item.id

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.androidVersion} • ${item.defaultSettings.resolution.substringBefore(" ")} • ${item.defaultSettings.ramMb} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (isFilesReady && existingRom != null) {
                                AssistChip(
                                    onClick = {
                                        onRomDownloaded(
                                            item,
                                            ExtractedOdinFirmware(
                                                romDir = File(existingRom.romDirPath),
                                                kernelFile = File(existingRom.kernelPath),
                                                systemImageFile = File(existingRom.systemImgPath),
                                                cacheImageFile = existingRom.cacheImgPath
                                                    .takeIf { it.isNotBlank() }
                                                    ?.let { File(it) },
                                                extractedFiles = emptyList()
                                            )
                                        )
                                    },
                                    label = { Text("Unpacked") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            } else {
                                Button(
                                    enabled = downloadingId == null,
                                    onClick = {
                                        errorMessage = null
                                        downloadingId = item.id
                                        progress = 0f
                                        progressText = "Connecting to archive.org..."
                                        coroutineScope.launch {
                                            val result = QemuNativeBridge.downloadAndUnpackSamsungOdinZip(
                                                context = context,
                                                romId = item.id,
                                                urlString = item.downloadUrl,
                                                onProgress = { p, label ->
                                                    progress = p
                                                    progressText = label
                                                }
                                            )
                                            downloadingId = null
                                            result.onSuccess { extracted ->
                                                onRomDownloaded(item, extracted)
                                            }.onFailure { err ->
                                                errorMessage = err.message ?: "Download/unpack failed"
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isDownloading) "Working..." else "Download")
                                }
                            }
                        }

                        if (isDownloading) {
                            Spacer(modifier = Modifier.height(10.dp))
                            if (progress >= 0f) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = progressText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
fun RealQemuViewportScreen(
    rom: InstalledRom,
    onShutdown: () -> Unit
) {
    val context = LocalContext.current
    val pulseTransition = rememberInfiniteTransition(label = "vm_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    var qemuPid by remember(rom.id) { mutableStateOf(-1) }
    var vmStatus by remember(rom.id) { mutableStateOf("Starting QEMU ARM...") }
    var serialConsoleText by remember(rom.id) { mutableStateOf("") }
    var showConsoleLogs by remember(rom.id) { mutableStateOf(true) }
    var showOverlayControls by remember { mutableStateOf(true) }

    val serialLogFile = remember(rom.id) {
        File(context.cacheDir, "qemu_serial_${rom.id}.log")
    }

    val parsedDims = remember(rom.romSettings.resolution) {
        val parts = rom.romSettings.resolution.substringBefore(" ").split("x")
        val w = parts.getOrNull(0)?.toIntOrNull() ?: 480
        val h = parts.getOrNull(1)?.toIntOrNull() ?: 800
        w to h
    }

    LaunchedEffect(rom.id) {
        val qemuBin = QemuNativeBridge.findQemuBinary(context)
        val kernel = File(rom.kernelPath)
        val systemImg = File(rom.systemImgPath)

        if (qemuBin == null) {
            vmStatus = "Missing libqemu-system-arm.so in jniLibs"
            serialConsoleText = "ERROR: qemu-system-arm binary not bundled in nativeLibraryDir (${context.applicationInfo.nativeLibraryDir}).\nBuild via GitHub Actions workflow to compile official QEMU ARM."
            return@LaunchedEffect
        }

        if (!kernel.exists() || !systemImg.exists()) {
            vmStatus = "Missing extracted kernel/system images"
            serialConsoleText = "ERROR: Kernel (${rom.kernelPath}) or system image (${rom.systemImgPath}) missing. Re-download ROM."
            return@LaunchedEffect
        }

        val pid = withContext(Dispatchers.IO) {
            QemuNativeBridge.nativeStartVm(
                qemuBinaryPath = qemuBin.absolutePath,
                nativeLibDir = context.applicationInfo.nativeLibraryDir,
                kernelPath = kernel.absolutePath,
                systemImgPath = systemImg.absolutePath,
                cacheImgPath = rom.cacheImgPath,
                ramMb = rom.romSettings.ramMb,
                width = parsedDims.first,
                height = parsedDims.second,
                serialLogPath = serialLogFile.absolutePath
            )
        }

        qemuPid = pid
        if (pid > 0) {
            vmStatus = "QEMU PID $pid • ${parsedDims.first}x${parsedDims.second} • ${rom.romSettings.ramMb} MB"
        } else {
            vmStatus = "Failed to fork QEMU process"
        }

        while (isActive && pid > 0) {
            if (serialLogFile.exists()) {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        val text = serialLogFile.readText()
                        if (text.length > 6000) text.takeLast(6000) else text
                    }.getOrDefault("")
                }
                serialConsoleText = content
            }
            delay(350)
        }
    }

    DisposableEffect(rom.id) {
        onDispose {
            QemuNativeBridge.nativeSetSurface(null)
            QemuNativeBridge.nativeStopVm()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (qemuPid > 0) Color(0xFF4CAF50).copy(alpha = pulseAlpha)
                                    else MaterialTheme.colorScheme.error
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = rom.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = vmStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = { showConsoleLogs = !showConsoleLogs }) {
                            Icon(Icons.Rounded.Terminal, contentDescription = "Toggle Serial Console")
                        }
                        IconButton(onClick = {
                            QemuNativeBridge.nativeStopVm()
                            onShutdown()
                        }) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Stop QEMU",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(parsedDims.first.toFloat() / parsedDims.second.toFloat())
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceView(ctx).apply {
                                holder.addCallback(object : SurfaceHolder.Callback {
                                    override fun surfaceCreated(holder: SurfaceHolder) {
                                        QemuNativeBridge.nativeSetSurface(holder.surface)
                                    }

                                    override fun surfaceChanged(
                                        holder: SurfaceHolder,
                                        format: Int,
                                        width: Int,
                                        height: Int
                                    ) {
                                        QemuNativeBridge.nativeSetSurface(holder.surface)
                                    }

                                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                                        QemuNativeBridge.nativeSetSurface(null)
                                    }
                                })
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            AnimatedVisibility(
                visible = showConsoleLogs,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .padding(bottom = 8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(
                            text = serialConsoleText.ifBlank {
                                "Waiting for ttyAMA0 serial output from ${File(rom.kernelPath).name}..."
                            },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showOverlayControls,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = { showOverlayControls = !showOverlayControls }) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume")
                        }
                        FilledTonalIconButton(onClick = {}) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power")
                        }
                        Button(
                            onClick = {
                                QemuNativeBridge.nativeStopVm()
                                onShutdown()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text("Force Stop")
                        }
                    }
                }
            }
        }
    }
}
