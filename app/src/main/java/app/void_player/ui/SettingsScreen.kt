package app.void_player.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import kotlinx.coroutines.launch
import app.void_player.ui.glass.GlassIntensity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import app.void_player.data.Backup
import app.void_player.data.SongRepository
import app.void_player.playback.EqState
import app.void_player.playback.PlayerController
import app.void_player.ui.glass.GlassSettings

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    val intensity by GlassSettings.intensity.collectAsState()
    val dynamicColor by GlassSettings.dynamicColor.collectAsState()
    val settingsScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(settingsScroll)
            .padding(horizontal = 24.dp)
            .padding(bottom = LocalBottomInset.current + 16.dp)
    ) {
        Text(
            stringResource(R.string.tab_settings),
            style = MaterialTheme.typography.headlineMedium
        )
        var section by androidx.compose.runtime.saveable.rememberSaveable {
            androidx.compose.runtime.mutableIntStateOf(0)
        }
        androidx.compose.runtime.LaunchedEffect(section) {
            settingsScroll.scrollTo(0)
        }
        Row(modifier = Modifier.horizontalScroll(
            androidx.compose.foundation.rememberScrollState()
        )) {
            listOf("Library", "Filtering", "Playback", "Appearance")
                .forEachIndexed { i, label ->
                    FilterChip(
                        selected = section == i,
                        onClick = { section = i },
                        label = { Text(label) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
        }
        Spacer(modifier = Modifier.height(24.dp))
        val repository = remember { SongRepository(context) }
        val refreshScope = rememberCoroutineScope()
        if (section == 0) {
        Text(
            "Library",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        val allSongs by repository.songs
            .collectAsState(initial = emptyList())
        val folders = remember(allSongs) {
            allSongs.groupBy { it.folder }
                .entries.sortedBy { it.key.lowercase() }
        }
        var excludedSet by remember {
            androidx.compose.runtime.mutableStateOf(
                context.getSharedPreferences("library", Context.MODE_PRIVATE)
                    .getString("excluded_folders", "")
                    ?.split(",")?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }?.toSet()
                    ?: emptySet()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, contentDescription = null)
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    Text(
                        "Excluded Directories",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        "Folders here will be skipped when " +
                            "scanning your library.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            val folderNames = (folders.map { it.key } + excludedSet)
                .distinct().sortedBy { it.lowercase() }
            var showAllFolders by remember { mutableStateOf(false) }
            val shownFolders = if (showAllFolders) {
                folderNames
            } else {
                folderNames.filter { it in excludedSet } +
                    folderNames.filter { it !in excludedSet }.take(5)
            }
            shownFolders.forEach { folder ->
                val folderSongs = folders
                    .firstOrNull { it.key == folder }?.value
                    ?: emptyList()
                val isExcluded = folder in excludedSet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            folder.ifBlank { "Root" },
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1
                        )
                        Text(
                            if (isExcluded) {
                                "Excluded"
                            } else {
                                "${folderSongs.size} songs"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        modifier = Modifier.graphicsLayer {
                            scaleX = 0.8f
                            scaleY = 0.8f
                        },
                        checked = isExcluded,
                        onCheckedChange = { checked ->
                            haptics.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback
                                    .HapticFeedbackType.TextHandleMove
                            )
                            excludedSet = if (checked) {
                                excludedSet + folder
                            } else {
                                excludedSet - folder
                            }
                            context.getSharedPreferences(
                                "library", Context.MODE_PRIVATE
                            ).edit()
                                .putString(
                                    "excluded_folders",
                                    excludedSet.joinToString(",")
                                ).apply()
                            refreshScope.launch {
                                runCatching { repository.refresh(context) }
                            }
                        }
                    )
                }
            }
            if (folderNames.size > shownFolders.size ||
                showAllFolders
            ) {
                Text(
                    if (showAllFolders) {
                        "Show less"
                    } else {
                        "Show all ${folderNames.size} folders"
                    },
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable { showAllFolders = !showAllFolders }
                        .padding(top = 12.dp)
                )
            }
            if (folders.isEmpty()) {
                Text(
                    "No folders yet. Grant library access first.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
        }
        if (section == 1) {
        Text(
            "Filtering",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        var minDuration by remember {
            androidx.compose.runtime.mutableFloatStateOf(
                context.getSharedPreferences("library", Context.MODE_PRIVATE)
                    .getInt("min_duration_s", 30).toFloat()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Minimum Song Duration",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "${minDuration.toInt()}s",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = minDuration,
                onValueChange = { minDuration = it },
                onValueChangeFinished = {
                    context.getSharedPreferences(
                        "library", Context.MODE_PRIVATE
                    ).edit()
                        .putInt("min_duration_s", minDuration.toInt())
                        .apply()
                    refreshScope.launch {
                        runCatching { repository.refresh(context) }
                    }
                },
                valueRange = 0f..60f,
                steps = 59
            )
        }
        }
        if (section == 2) {
        Text(
            "Playback",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        val speed by PlayerController.speed.collectAsState()
        Text(
            stringResource(R.string.playback_speed),
            style = MaterialTheme.typography.titleMedium
        )
        Row(modifier = Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            listOf(0.75f, 1f, 1.25f, 1.5f, 2f).forEach { value ->
                FilterChip(
                    colors = androidx.compose.material3
                        .FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.primary,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onPrimary
                        ),
                    selected = speed == value,
                    onClick = { PlayerController.setSpeed(value) },
                    label = { Text("${value}x", maxLines = 1) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        val pitch by PlayerController.pitch.collectAsState()
        Text(
            stringResource(R.string.pitch),
            style = MaterialTheme.typography.titleMedium
        )
        Row(modifier = Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            listOf(0.8f, 0.9f, 1f, 1.1f, 1.25f).forEach { value ->
                FilterChip(
                    colors = androidx.compose.material3
                        .FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.primary,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onPrimary
                        ),
                    selected = pitch == value,
                    onClick = { PlayerController.setPitch(value) },
                    label = { Text("${value}x", maxLines = 1) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        val skipSilence by PlayerController.skipSilence.collectAsState()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.skip_silence),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                        modifier = Modifier.graphicsLayer {
                            scaleX = 0.8f
                            scaleY = 0.8f
                        },
                checked = skipSilence,
                onCheckedChange = {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    PlayerController.setSkipSilence(it)
                }
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        var replayGain by androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(
                context.getSharedPreferences("audio", android.content.Context.MODE_PRIVATE)
                    .getBoolean("replaygain", false)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.replaygain),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                        modifier = Modifier.graphicsLayer {
                            scaleX = 0.8f
                            scaleY = 0.8f
                        },
                checked = replayGain,
                onCheckedChange = { value ->
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    replayGain = value
                    context.getSharedPreferences(
                        "audio", android.content.Context.MODE_PRIVATE
                    ).edit().putBoolean("replaygain", value).apply()
                    if (!value) EqState.replayGainDb = 0f
                }
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            stringResource(R.string.crossfade),
            style = MaterialTheme.typography.titleMedium
        )
        var crossfade by androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(
                context.getSharedPreferences("audio", android.content.Context.MODE_PRIVATE)
                    .getInt("crossfade", 0)
            )
        }
        Row(modifier = Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            listOf(0, 3, 5, 8, 12).forEach { seconds ->
                FilterChip(
                    colors = androidx.compose.material3
                        .FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.primary,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onPrimary
                        ),
                    selected = crossfade == seconds,
                    onClick = {
                        crossfade = seconds
                        context.getSharedPreferences(
                            "audio", android.content.Context.MODE_PRIVATE
                        ).edit().putInt("crossfade", seconds).apply()
                    },
                    label = {
                        Text(
                            if (seconds == 0) {
                                stringResource(R.string.off)
                            } else {
                                "${seconds}s"
                            },
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            stringResource(R.string.equalizer),
            style = MaterialTheme.typography.titleMedium
        )
        var gains by androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(EqState.gains(context))
        }
        var eqOn by androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(
                context.getSharedPreferences(
                    "audio", android.content.Context.MODE_PRIVATE
                ).getBoolean("eq_enabled", true)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Enabled", Modifier.weight(1f))
            androidx.compose.material3.Switch(
                checked = eqOn,
                onCheckedChange = {
                    eqOn = it
                    EqState.setEnabled(context, it)
                }
            )
        }
        val autoEqLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText() ?: ""
                if (EqState.importAutoEq(context, text)) {
                    gains = EqState.gains(context)
                }
            }
        }
        androidx.compose.material3.OutlinedButton(onClick = {
            autoEqLauncher.launch(arrayOf("text/plain"))
        }) {
            Text(stringResource(R.string.import_autoeq))
        }
        Row(modifier = Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            EqState.presets.keys.forEach { name ->
                FilterChip(
                    colors = androidx.compose.material3
                        .FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.primary,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onPrimary
                        ),
                    selected = gains == EqState.presets[name],
                    onClick = {
                        EqState.applyPreset(context, name)
                        gains = EqState.gains(context)
                    },
                    label = { Text(name, maxLines = 1) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        val curveColor = MaterialTheme.colorScheme.primary
        Canvas(
            modifier = Modifier.fillMaxWidth().height(64.dp)
                .padding(top = 16.dp)
        ) {
            val points = gains.mapIndexed { index, gain ->
                androidx.compose.ui.geometry.Offset(
                    x = size.width * index / (gains.size - 1),
                    y = size.height / 2f -
                        gain / 15f * size.height / 2f
                )
            }
            for (i in 0 until points.size - 1) {
                drawLine(
                    color = curveColor,
                    start = points[i],
                    end = points[i + 1],
                    strokeWidth = 4f
                )
            }
            points.forEach { point ->
                drawCircle(color = curveColor, radius = 6f, center = point)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement =
                androidx.compose.foundation.layout.Arrangement.SpaceBetween
        ) {
            EqState.bands.forEachIndexed { band, freq ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${gains[band].toInt()}",
                        style = MaterialTheme.typography.labelSmall
                    )
                    val primary = MaterialTheme.colorScheme.primary
                    val track = MaterialTheme.colorScheme
                        .onSurfaceVariant.copy(alpha = 0.35f)
                    Canvas(
                        modifier = Modifier.width(28.dp).height(140.dp)
                            .pointerInput(band) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitPointerEvent()
                                            .changes
                                            .firstOrNull { it.pressed }
                                            ?: continue
                                        down.consume()
                                        fun set(y: Float) {
                                            val f = (y / size.height)
                                                .coerceIn(0f, 1f)
                                            val value = 12f - f * 24f
                                            gains = gains.toMutableList()
                                                .also { it[band] = value }
                                            EqState.setGain(
                                                context, band, value
                                            )
                                        }
                                        set(down.position.y)
                                        while (true) {
                                            val change =
                                                awaitPointerEvent()
                                                    .changes.firstOrNull()
                                                    ?: break
                                            if (!change.pressed) break
                                            change.consume()
                                            set(change.position.y)
                                        }
                                    }
                                }
                            }
                    ) {
                        val cx = size.width / 2f
                        drawLine(
                            track,
                            androidx.compose.ui.geometry.Offset(cx, 0f),
                            androidx.compose.ui.geometry.Offset(
                                cx, size.height
                            ),
                            strokeWidth = 6f,
                            cap = androidx.compose.ui.graphics
                                .StrokeCap.Round
                        )
                        val f = (12f - gains[band]) / 24f
                        drawLine(
                            primary,
                            androidx.compose.ui.geometry.Offset(
                                cx, size.height / 2f
                            ),
                            androidx.compose.ui.geometry.Offset(
                                cx, f * size.height
                            ),
                            strokeWidth = 6f,
                            cap = androidx.compose.ui.graphics
                                .StrokeCap.Round
                        )
                        drawCircle(
                            primary,
                            radius = 14f,
                            center = androidx.compose.ui.geometry
                                .Offset(cx, f * size.height)
                        )
                    }
                    Text(
                        text = if (freq >= 1000) {
                            "${freq / 1000}k"
                        } else {
                            "$freq"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            stringResource(R.string.sleep_timer),
            style = MaterialTheme.typography.titleMedium
        )
        val sleepMinutes by PlayerController.sleepMinutes.collectAsState()
        Row(modifier = Modifier.padding(top = 8.dp).horizontalScroll(androidx.compose.foundation.rememberScrollState())) {
            listOf(0, 15, 30, 45, 60).forEach { minutes ->
                FilterChip(
                    colors = androidx.compose.material3
                        .FilterChipDefaults.filterChipColors(
                            selectedContainerColor =
                                MaterialTheme.colorScheme.primary,
                            selectedLabelColor =
                                MaterialTheme.colorScheme.onPrimary
                        ),
                    selected = sleepMinutes == minutes,
                    onClick = { PlayerController.setSleepTimer(minutes) },
                    label = { Text(if (minutes == 0) stringResource(R.string.off) else "$minutes", maxLines = 1) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            stringResource(R.string.backup),
            style = MaterialTheme.typography.titleMedium
        )
        val backupScope = androidx.compose.runtime.rememberCoroutineScope()
        val exportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                backupScope.launch {
                    val text = Backup.export(context)
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray())
                    }
                }
            }
        }
        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                backupScope.launch {
                    val text = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.readText() ?: return@launch
                    Backup.import(context, text)
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement =
                androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
        ) {
            PillButton(
                stringResource(R.string.export_backup),
                Icons.Rounded.Upload,
                Modifier.weight(1f),
                filled = true
            ) { exportLauncher.launch("void-backup.json") }
            PillButton(
                stringResource(R.string.import_backup),
                Icons.Rounded.Download,
                Modifier.weight(1f)
            ) { importLauncher.launch(arrayOf("application/json")) }
        }
        }
        if (section == 3) {
        Text(
            "Appearance",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.dynamic_color),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                        modifier = Modifier.graphicsLayer {
                            scaleX = 0.8f
                            scaleY = 0.8f
                        },
                checked = dynamicColor,
                onCheckedChange = {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    GlassSettings.setDynamicColor(context, it)
                }
            )
        }
        }
    }
}
