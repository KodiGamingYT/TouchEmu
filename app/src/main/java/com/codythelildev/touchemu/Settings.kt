package com.codythelildev.touchemu

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

val Context.touchEmuDataStore: DataStore<Preferences> by preferencesDataStore(name = "touchemu_prefs")

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val springAnimations: Boolean = true,
    val autoBootAfterDownload: Boolean = false
)

data class RomSettings(
    val ramMb: Int = 286,
    val dpi: Int = 240,
    val resolution: String = "480x800 (WVGA)",
    val touchWizGlow: Boolean = true,
    val enableAudioBridge: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ramMb", ramMb)
        put("dpi", dpi)
        put("resolution", resolution)
        put("touchWizGlow", touchWizGlow)
        put("enableAudioBridge", enableAudioBridge)
    }

    companion object {
        fun fromJson(json: JSONObject?): RomSettings {
            if (json == null) return RomSettings()
            return RomSettings(
                ramMb = json.optInt("ramMb", 286),
                dpi = json.optInt("dpi", 240),
                resolution = json.optString("resolution", "480x800 (WVGA)"),
                touchWizGlow = json.optBoolean("touchWizGlow", true),
                enableAudioBridge = json.optBoolean("enableAudioBridge", true)
            )
        }
    }
}

data class TouchEmuPersistentState(
    val appSettings: AppSettings = AppSettings(),
    val installedRoms: List<InstalledRom> = emptyList(),
    val romSettingsById: Map<String, RomSettings> = emptyMap()
)

class TouchEmuPreferencesRepository(private val dataStore: DataStore<Preferences>) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SPRING_ANIMATIONS = booleanPreferencesKey("spring_animations")
        val AUTO_BOOT_AFTER_DOWNLOAD = booleanPreferencesKey("auto_boot_after_download")
        val INSTALLED_ROMS_JSON = stringPreferencesKey("installed_roms_json")
        val ROM_SETTINGS_MAP_JSON = stringPreferencesKey("rom_settings_map_json")
    }

    val stateFlow: Flow<TouchEmuPersistentState> = dataStore.data.map { prefs ->
        val mode = runCatching {
            ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)

        val appSettings = AppSettings(
            themeMode = mode,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            springAnimations = prefs[Keys.SPRING_ANIMATIONS] ?: true,
            autoBootAfterDownload = prefs[Keys.AUTO_BOOT_AFTER_DOWNLOAD] ?: false
        )

        val settingsMap = parseRomSettingsMap(prefs[Keys.ROM_SETTINGS_MAP_JSON])
        val installedRoms = parseInstalledRoms(prefs[Keys.INSTALLED_ROMS_JSON], settingsMap)

        TouchEmuPersistentState(
            appSettings = appSettings,
            installedRoms = installedRoms,
            romSettingsById = settingsMap
        )
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = settings.dynamicColor
            prefs[Keys.SPRING_ANIMATIONS] = settings.springAnimations
            prefs[Keys.AUTO_BOOT_AFTER_DOWNLOAD] = settings.autoBootAfterDownload
        }
    }

    suspend fun saveInstalledRoms(roms: List<InstalledRom>) {
        val array = JSONArray()
        roms.forEach { rom ->
            array.put(rom.toJson())
        }
        dataStore.edit { prefs ->
            prefs[Keys.INSTALLED_ROMS_JSON] = array.toString()
        }
    }

    suspend fun saveRomSettings(
        romId: String,
        romSettings: RomSettings,
        currentMap: Map<String, RomSettings>
    ) {
        val updatedMap = currentMap.toMutableMap().apply {
            put(romId, romSettings)
        }
        saveRomSettingsMap(updatedMap)
    }

    suspend fun saveRomSettingsMap(map: Map<String, RomSettings>) {
        val root = JSONObject()
        map.forEach { (id, settings) ->
            root.put(id, settings.toJson())
        }
        dataStore.edit { prefs ->
            prefs[Keys.ROM_SETTINGS_MAP_JSON] = root.toString()
        }
    }

    suspend fun removeRom(
        romId: String,
        currentRoms: List<InstalledRom>,
        currentMap: Map<String, RomSettings>
    ) {
        val target = currentRoms.find { it.id == romId }
        if (target != null && target.romDirPath.isNotBlank()) {
            runCatching { File(target.romDirPath).deleteRecursively() }
        }

        val updatedRoms = currentRoms.filterNot { it.id == romId }
        val updatedMap = currentMap - romId

        val array = JSONArray()
        updatedRoms.forEach { rom ->
            array.put(rom.toJson())
        }

        val root = JSONObject()
        updatedMap.forEach { (id, settings) ->
            root.put(id, settings.toJson())
        }

        dataStore.edit { prefs ->
            prefs[Keys.INSTALLED_ROMS_JSON] = array.toString()
            prefs[Keys.ROM_SETTINGS_MAP_JSON] = root.toString()
        }
    }

    suspend fun clearAllRoms(currentRoms: List<InstalledRom>) {
        currentRoms.forEach { rom ->
            if (rom.romDirPath.isNotBlank()) {
                runCatching { File(rom.romDirPath).deleteRecursively() }
            }
        }
        dataStore.edit { prefs ->
            prefs[Keys.INSTALLED_ROMS_JSON] = JSONArray().toString()
            prefs[Keys.ROM_SETTINGS_MAP_JSON] = JSONObject().toString()
        }
    }

    private fun parseRomSettingsMap(raw: String?): Map<String, RomSettings> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, RomSettings>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                result[id] = RomSettings.fromJson(obj.optJSONObject(id))
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun parseInstalledRoms(
        raw: String?,
        settingsMap: Map<String, RomSettings>
    ): List<InstalledRom> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val list = mutableListOf<InstalledRom>()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                val fallbackSettings = RomSettings.fromJson(item.optJSONObject("romSettings"))
                val resolvedSettings = settingsMap[id] ?: fallbackSettings
                list.add(
                    InstalledRom(
                        id = id,
                        name = item.optString("name", "Samsung GT-I9000 • TouchWiz"),
                        uiSkin = item.optString("uiSkin", "TouchWiz"),
                        androidVersion = item.optString(
                            "androidVersion",
                            "Android 2.3.6 (API 10) (Build GINGERBREAD)"
                        ),
                        arch = item.optString("arch", "armeabi-v7a"),
                        storageGb = item.optString("storageGb", "340 MB"),
                        romDirPath = item.optString("romDirPath", ""),
                        kernelPath = item.optString("kernelPath", ""),
                        systemImgPath = item.optString("systemImgPath", ""),
                        cacheImgPath = item.optString("cacheImgPath", ""),
                        romSettings = resolvedSettings
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    appSettings: AppSettings,
    downloadedCount: Int,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearAllRoms: () -> Unit,
    onBack: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Settings",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "TouchEmu • Official QEMU ARM Real VM",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Appearance & Material 3",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                val label = when (mode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.LIGHT -> "Light"
                                }
                                FilterChip(
                                    selected = appSettings.themeMode == mode,
                                    onClick = {
                                        onUpdateSettings(appSettings.copy(themeMode = mode))
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dynamic Color (Material You)",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Extract palette from device wallpaper",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appSettings.dynamicColor,
                                onCheckedChange = {
                                    onUpdateSettings(appSettings.copy(dynamicColor = it))
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Spring Motion Physics",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Bouncy card expansion and transitions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appSettings.springAnimations,
                                onCheckedChange = {
                                    onUpdateSettings(appSettings.copy(springAnimations = it))
                                }
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "VM & Download Behavior",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Boot QEMU After Download",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Launch VM immediately after unpacking Odin firmware",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appSettings.autoBootAfterDownload,
                                onCheckedChange = {
                                    onUpdateSettings(appSettings.copy(autoBootAfterDownload = it))
                                }
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Installed ROMs ($downloadedCount)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = "Delete all extracted zImage/factoryfs.rfs partitions and saved settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = onClearAllRoms,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove All Installed ROMs")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RomSettingsBottomSheet(
    romName: String,
    androidVersion: String,
    currentSettings: RomSettings,
    onDismiss: () -> Unit,
    onSaveSettings: (RomSettings) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var ramSlider by remember(currentSettings.ramMb) {
        mutableFloatStateOf(currentSettings.ramMb.toFloat())
    }
    var dpiSlider by remember(currentSettings.dpi) {
        mutableFloatStateOf(currentSettings.dpi.toFloat())
    }
    var selectedResolution by remember(currentSettings.resolution) {
        mutableStateOf(currentSettings.resolution)
    }
    var touchWizGlow by remember(currentSettings.touchWizGlow) {
        mutableStateOf(currentSettings.touchWizGlow)
    }
    var audioBridge by remember(currentSettings.enableAudioBridge) {
        mutableStateOf(currentSettings.enableAudioBridge)
    }

    val resolutions = listOf(
        "480x800 (WVGA)",
        "720x1280 (HD)",
        "1080x1920 (FHD)"
    )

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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "$romName Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = androidVersion,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Memory,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 2.dp)
                )
                Text(
                    text = "QEMU RAM Allocation: ${ramSlider.roundToInt()} MB",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Slider(
                value = ramSlider,
                onValueChange = { ramSlider = it },
                valueRange = 256f..2048f
            )

            Text(
                text = "Display Density: ${dpiSlider.roundToInt()} DPI",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Slider(
                value = dpiSlider,
                onValueChange = { dpiSlider = it },
                valueRange = 160f..480f,
                steps = 7
            )

            Text(
                text = "Display Resolution",
                style = MaterialTheme.typography.labelLarge
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                resolutions.forEach { res ->
                    FilterChip(
                        selected = selectedResolution == res,
                        onClick = { selectedResolution = res },
                        label = { Text(res) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TouchWiz Overscroll Glow",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = touchWizGlow,
                    onCheckedChange = { touchWizGlow = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "QEMU Audio Output Bridge",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = audioBridge,
                    onCheckedChange = { audioBridge = it }
                )
            }

            Button(
                onClick = {
                    onSaveSettings(
                        RomSettings(
                            ramMb = ramSlider.roundToInt(),
                            dpi = dpiSlider.roundToInt(),
                            resolution = selectedResolution,
                            touchWizGlow = touchWizGlow,
                            enableAudioBridge = audioBridge
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 18.dp)
            ) {
                Text("Save ROM Settings")
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
