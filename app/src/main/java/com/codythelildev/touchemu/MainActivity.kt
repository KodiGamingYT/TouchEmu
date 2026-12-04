package com.codythelildev.touchemu

import android.os.Bundle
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codythelildev.touchemu.ui.theme.TouchEmuTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

data class RomCatalogItem(
    val id: String,
    val name: String,
    val uiSkin: String,
    val androidVersion: String,
    val arch: String,
    val packageSize: String,
    val defaultSettings: RomSettings
)

data class InstalledRom(
    val id: String,
    val name: String,
    val uiSkin: String,
    val androidVersion: String,
    val arch: String,
    val storageGb: String,
    val romSettings: RomSettings
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("uiSkin", uiSkin)
        put("androidVersion", androidVersion)
        put("arch", arch)
        put("storageGb", storageGb)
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
                id = "i9100_gb_236",
                name = "Galaxy S2 GT-I9100",
                uiSkin = "TouchWiz UX 4.0",
                androidVersion = "Android 2.3.6 Gingerbread",
                arch = "armeabi-v7a",
                packageSize = "420 MB",
                defaultSettings = RomSettings(
                    ramMb = 1024,
                    dpi = 240,
                    resolution = "480x800 (WVGA)",
                    touchWizGlow = true,
                    enableAudioBridge = true
                )
            ),
            RomCatalogItem(
                id = "i9100_xwki8_236",
                name = "GT-I9100 Stock XWKI8",
                uiSkin = "TouchWiz UX 4.0",
                androidVersion = "Android 2.3.6 Gingerbread",
                arch = "armeabi-v7a",
                packageSize = "395 MB",
                defaultSettings = RomSettings(
                    ramMb = 768,
                    dpi = 240,
                    resolution = "480x800 (WVGA)",
                    touchWizGlow = true,
                    enableAudioBridge = true
                )
            ),
            RomCatalogItem(
                id = "nexus_s_236",
                name = "Nexus S Crespo",
                uiSkin = "AOSP Gingerbread",
                androidVersion = "Android 2.3.6 Gingerbread",
                arch = "armeabi-v7a",
                packageSize = "310 MB",
                defaultSettings = RomSettings(
                    ramMb = 512,
                    dpi = 240,
                    resolution = "480x800 (WVGA)",
                    touchWizGlow = false,
                    enableAudioBridge = true
                )
            ),
            RomCatalogItem(
                id = "i9300_jb_43",
                name = "Galaxy S3 GT-I9300",
                uiSkin = "TouchWiz Nature UX",
                androidVersion = "Android 4.3 Jelly Bean",
                arch = "armeabi-v7a",
                packageSize = "780 MB",
                defaultSettings = RomSettings(
                    ramMb = 1536,
                    dpi = 320,
                    resolution = "720x1280 (HD)",
                    touchWizGlow = true,
                    enableAudioBridge = true
                )
            ),
            RomCatalogItem(
                id = "mako_mm_601",
                name = "Nexus 4 Mako",
                uiSkin = "AOSP Marshmallow",
                androidVersion = "Android 6.0.1 Marshmallow",
                arch = "armeabi-v7a",
                packageSize = "940 MB",
                defaultSettings = RomSettings(
                    ramMb = 2048,
                    dpi = 320,
                    resolution = "720x1280 (HD)",
                    touchWizGlow = false,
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
                                repository.clearAllRoms()
                                expandedRomId = null
                            }
                        },
                        onBack = { route = AppRoute.LIBRARY }
                    )
                }

                AppRoute.VIEWPORT -> {
                    val running = activeBootRom
                    if (running != null) {
                        RomBootViewportScreen(
                            rom = running,
                            onShutdown = {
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
                installedIds = hydratedRoms.map { it.id }.toSet(),
                onDismiss = { showDownloadSheet = false },
                onRomDownloaded = { item ->
                    val effectiveSettings = romSettingsById[item.id] ?: item.defaultSettings
                    val newInstalled = InstalledRom(
                        id = item.id,
                        name = item.name,
                        uiSkin = item.uiSkin,
                        androidVersion = item.androidVersion,
                        arch = item.arch,
                        storageGb = item.packageSize,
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
                            text = "ROM Library • Android 2.x to 6",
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
            text = "Click + to download a new ROM (such as GT-I9100 TouchWiz Android 2.3.6) and boot it.",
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
                    text = "TouchEmu ROM Library",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "$count ROM saved in DataStore • Per-ROM settings active",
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
                        text = "${rom.uiSkin} • ${rom.androidVersion}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            label = { Text("${rom.romSettings.ramMb} MB") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Memory,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("${rom.romSettings.dpi} DPI") }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text(rom.arch) }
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
                            Text("Boot ROM", fontWeight = FontWeight.SemiBold)
                        }

                        FilledTonalButton(
                            onClick = onOpenRomSettings,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = "ROM Settings")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ROM Settings")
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
    installedIds: Set<String>,
    onDismiss: () -> Unit,
    onRomDownloaded: (RomCatalogItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                text = "ROM Library (Android 2.x – 6)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Select a ROM package to download and save to DataStore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            catalog.forEach { item ->
                val isInstalled = item.id in installedIds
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
                                    text = "${item.uiSkin} • ${item.androidVersion} (${item.packageSize})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (isInstalled) {
                                AssistChip(
                                    onClick = { onRomDownloaded(item) },
                                    label = { Text("Saved") },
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
                                        downloadingId = item.id
                                        progress = 0f
                                        coroutineScope.launch {
                                            for (step in 1..10) {
                                                delay(140)
                                                progress = step / 10f
                                            }
                                            downloadingId = null
                                            onRomDownloaded(item)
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
                                    Text(if (isDownloading) "Downloading..." else "Download")
                                }
                            }
                        }

                        if (isDownloading) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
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
fun RomBootViewportScreen(
    rom: InstalledRom,
    onShutdown: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "boot_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    var bootStage by remember(rom.id) { mutableStateOf("Initializing virtual machine...") }
    var isBooted by remember(rom.id) { mutableStateOf(false) }
    var showOverlayControls by remember { mutableStateOf(true) }

    LaunchedEffect(rom.id) {
        isBooted = false
        bootStage = "Allocating ${rom.romSettings.ramMb} MB RAM for ${rom.name}..."
        delay(550)
        bootStage = "Configuring framebuffer (${rom.romSettings.resolution}, ${rom.romSettings.dpi} DPI)..."
        delay(650)
        bootStage = "Mounting ${rom.uiSkin} (${rom.androidVersion})..."
        delay(650)
        isBooted = true
        bootStage = "${rom.name} (${rom.uiSkin}) booted successfully"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(14.dp),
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
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = rom.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isBooted) {
                                    "Booted • ${rom.romSettings.ramMb} MB • ${rom.romSettings.dpi} DPI"
                                } else {
                                    "Booting ROM..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row {
                        IconButton(onClick = { showOverlayControls = !showOverlayControls }) {
                            Icon(Icons.Rounded.Terminal, contentDescription = "Toggle Controls")
                        }
                        IconButton(onClick = onShutdown) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Stop ROM",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(
                            text = if (isBooted) "[ ${rom.uiSkin} Active ]" else "[ Booting ROM ]",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bootStage,
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(onClick = {}) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume")
                        }
                        FilledTonalIconButton(onClick = {}) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power")
                        }
                        Button(
                            onClick = onShutdown,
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
