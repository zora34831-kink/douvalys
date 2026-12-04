package com.zora.douvalys

import android.media.audiofx.Equalizer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder

@Composable
fun YouPage(songCount: Int, likedCount: Int, onRoute: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Text("Ruang kamu", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Semua yang kamu butuhkan untuk menikmati musik.", color = Soft, fontSize = 13.sp)
        }
        item { LibraryTile("Lagu disukai", likedCount.toString() + " lagu", Icons.Rounded.Favorite, Accent) { onRoute("Liked") } }
        item { LibraryTile("Playlist", "Buat dan susun playlist pribadi", Icons.Rounded.PlaylistPlay, Color(0xFFB8A5FF)) { onRoute("Playlists") } }
        item { LibraryTile("Antrean pemutaran", "Atur lagu berikutnya", Icons.Rounded.QueueMusic, Color(0xFF9CC9FF)) { onRoute("Queue") } }
        item { LibraryTile("Riwayat", "Musik yang baru diputar", Icons.Rounded.History, Color(0xFF9ADBC4)) { onRoute("History") } }
        item { LibraryTile("Ekualiser", "Bass, vokal, treble dan preset", Icons.Rounded.Equalizer, Color(0xFFFFC27D)) { onRoute("Equalizer") } }
        item { LibraryTile("Gaya suara", "Atur tempo dan nada lagu", Icons.Rounded.Speed, Color(0xFF9ADBC4)) { onRoute("Tuning") } }
        item { LibraryTile("Recap", "Ringkasan waktu mendengarkan", Icons.Rounded.AutoGraph, Color(0xFFFFC27D)) { onRoute("Recap") } }
        item { LibraryTile("Timer tidur", "Atur waktu berhenti", Icons.Rounded.Timer, Color(0xFFC5A8FF)) { onRoute("Sleep") } }
        item { LibraryTile("Pengaturan", songCount.toString() + " lagu di perangkat", Icons.Rounded.Settings, Soft) { onRoute("Settings") } }
    }
}

@Composable
fun QueuePage(tracks: List<AudioTrack>, current: AudioTrack?, onPlay: (AudioTrack) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Antrean pemutaran", color = White, fontSize = 27.sp, fontWeight = FontWeight.Bold) }
        item { Text("Daftar lagu dari perangkat yang bisa diputar.", color = Soft, fontSize = 12.sp) }
        items(tracks, key = { it.id }) { track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (track.id == current?.id) Icon(Icons.Rounded.VolumeUp, null, tint = Accent, modifier = Modifier.size(17.dp))
                else Spacer(Modifier.width(17.dp))
                TrackRow(track, onPlay, track.id == current?.id)
            }
        }
    }
}

@Composable
fun HistoryPage(history: List<AudioTrack>) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Riwayat mendengarkan", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        if (history.isEmpty()) item { Text("Lagu yang kamu putar akan muncul di sini.", color = Soft) }
        items(history, key = { it.id }) { track -> TrackRow(track, {}) }
    }
}

@Composable
fun SleepTimerPage(minutes: Int, onSet: (Int) -> Unit, onCancel: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Timer tidur", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Musik akan berhenti otomatis setelah waktu yang dipilih.", color = Soft, fontSize = 13.sp)
        listOf(5, 10, 15, 30, 45, 60, 90).forEach { value ->
            LibraryTile(value.toString() + " menit", if (minutes == value) "Sedang aktif" else "Atur timer", Icons.Rounded.Timer, if (minutes == value) Accent else Soft) { onSet(value) }
        }
        if (minutes > 0) TextButton(onClick = onCancel) { Text("Batalkan timer", color = Color(0xFFFF9C9C)) }
    }
}

@Composable
fun EqualizerPage(player: Player) {
    val equalizer = remember(player) { runCatching { Equalizer(0, 0) }.getOrNull() }
    var levels by remember(equalizer) { mutableStateOf(emptyList<Int>()) }
    var minLevel by remember(equalizer) { mutableIntStateOf(-1500) }
    var maxLevel by remember(equalizer) { mutableIntStateOf(1500) }
    DisposableEffect(equalizer) {
        if (equalizer != null) runCatching {
            equalizer.enabled = true
            minLevel = equalizer.bandLevelRange[0].toInt()
            maxLevel = equalizer.bandLevelRange[1].toInt()
            levels = (0 until equalizer.numberOfBands.toInt()).map { equalizer.getBandLevel(it.toShort()).toInt() }
        }
        onDispose { runCatching { equalizer?.release() } }
    }
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Ekualiser", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Efek audio perangkat. Ketersediaannya bergantung pada dukungan Android.", color = Soft, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("Flat", "Bass", "Vokal", "Treble").forEach { preset ->
                TextButton(onClick = {
                    val values = when (preset) {
                        "Bass" -> listOf(700, 500, 100, 0, 0)
                        "Vokal" -> listOf(-100, 200, 500, 500, 200)
                        "Treble" -> listOf(0, 0, 100, 500, 700)
                        else -> List(levels.size) { 0 }
                    }
                    if (equalizer != null) {
                        values.take(levels.size).forEachIndexed { index, value ->
                            runCatching { equalizer.setBandLevel(index.toShort(), value.coerceIn(minLevel, maxLevel).toShort()) }
                        }
                        levels = values.take(levels.size).map { it.coerceIn(minLevel, maxLevel) }
                    }
                }) { Text(preset, color = Accent, fontSize = 11.sp) }
            }
        }
        if (levels.isEmpty()) Text("Kontrol ekualiser belum tersedia untuk sesi audio ini.", color = Soft)
        levels.forEachIndexed { index, level ->
            Column {
                Text("Band " + (index + 1) + " · " + level + " mB", color = White, fontSize = 12.sp)
                Slider(value = level.toFloat(), onValueChange = { value ->
                    val updated = levels.toMutableList()
                    updated[index] = value.toInt()
                    levels = updated
                    runCatching { equalizer?.setBandLevel(index.toShort(), value.toInt().toShort()) }
                }, valueRange = minLevel.toFloat()..maxLevel.toFloat())
            }
        }
    }
}

@Composable
fun LyricsPage(track: AudioTrack?, position: Long) {
    var lyrics by remember(track?.id) { mutableStateOf("Mencari lirik...") }
    LaunchedEffect(track?.id) {
        val selected = track ?: return@LaunchedEffect
        lyrics = withContext(Dispatchers.IO) {
            runCatching {
                val title = URLEncoder.encode(selected.title, "UTF-8")
                val artist = URLEncoder.encode(selected.artist, "UTF-8")
                val url = URL("https://lrclib.net/api/get?track_name=" + title + "&artist_name=" + artist + "&duration=" + (selected.duration / 1000))
                val connection = url.openConnection()
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                val json = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
                json.optString("syncedLyrics").ifBlank { json.optString("plainLyrics") }.ifBlank { "Lirik tidak ditemukan untuk lagu ini." }
            }.getOrElse { "Lirik belum tersedia. Periksa koneksi internet lalu coba lagi." }
        }
    }
    val lines = remember(lyrics) {
        lyrics.lines().mapNotNull { line ->
            val match = Regex("\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})]").find(line)
            val clean = Regex("\\[[^]]+]").replace(line, "").trim()
            if (clean.isBlank()) null else {
                val time = match?.let {
                    val minute = it.groupValues[1].toLong()
                    val second = it.groupValues[2].toLong()
                    val fraction = it.groupValues[3].padEnd(3, '0').take(3).toLong()
                    minute * 60000 + second * 1000 + fraction
                } ?: -1L
                time to clean
            }
        }
    }
    val active = lines.indexOfLast { it.first >= 0 && it.first <= position }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(26.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        item { Text("Lirik", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        if (track == null) item { Text("Putar lagu untuk mencari lirik.", color = Soft) }
        else item { Text(track.title + " · " + track.artist, color = Soft, fontSize = 12.sp) }
        items(lines.size) { index ->
            Text(lines[index].second, color = if (index == active) White else Soft.copy(alpha = .62f), fontSize = if (index == active) 22.sp else 17.sp, fontWeight = if (index == active) FontWeight.Bold else FontWeight.Medium)
        }
    }
}

@Composable
fun PlayerTool(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Soft, fontSize = 10.sp)
    }
}

@Composable
fun PlaylistsPage(
    playlistNames: List<String>,
    onCreate: (String) -> Unit,
    onOpen: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Playlist kamu", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(playlistNames.size.toString() + " playlist", color = Soft, fontSize = 12.sp)
            }
            FilledTonalButton(onClick = { showDialog = true }) { Icon(Icons.Rounded.Add, null); Text("Buat") }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (playlistNames.isEmpty()) item { Text("Belum ada playlist. Buat playlist pertamamu.", color = Soft) }
            items(playlistNames, key = { it }) { title ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        LibraryTile(title, "Playlist pribadi", Icons.Rounded.QueueMusic, Accent) { onOpen(title) }
                    }
                    IconButton(onClick = { onDelete(title) }) { Icon(Icons.Rounded.DeleteOutline, null, tint = Soft) }
                }
            }
        }
    }
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Playlist baru") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama playlist") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty() && clean !in playlistNames) onCreate(clean)
                    name = ""
                    showDialog = false
                }) { Text("Buat") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } }
        )
    }
}

@Composable
fun PlaylistDetailPage(
    name: String,
    selectedTracks: List<AudioTrack>,
    allTracks: List<AudioTrack>,
    onPlay: (AudioTrack) -> Unit,
    onAdd: (Long) -> Unit,
    onRemove: (Long) -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(name, color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(selectedTracks.size.toString() + " lagu", color = Soft, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
        }
        if (selectedTracks.isNotEmpty()) item {
            Button(onClick = { selectedTracks.firstOrNull()?.let(onPlay) }) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text("Putar playlist")
            }
        }
        items(selectedTracks, key = { it.id }) { track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TrackRow(track, onPlay) }
                IconButton(onClick = { onRemove(track.id) }) { Icon(Icons.Rounded.RemoveCircleOutline, null, tint = Soft) }
            }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Text("Tambahkan lagu", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Pilih lagu dari perangkat.", color = Soft, fontSize = 12.sp)
        }
        items(allTracks.filterNot { track -> selectedTracks.any { it.id == track.id } }, key = { it.id }) { track ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TrackRow(track, onPlay) }
                IconButton(onClick = { onAdd(track.id) }) { Icon(Icons.Rounded.AddCircleOutline, null, tint = Accent) }
            }
        }
    }
}

@Composable
fun PlaybackTuningPage(player: Player) {
    var speed by remember { mutableFloatStateOf(1f) }
    var pitch by remember { mutableFloatStateOf(1f) }
    val presets = listOf(
        Triple("Normal", 1f, 1f),
        Triple("Sped up", 1.2f, 1.12f),
        Triple("Slowed", 0.85f, 0.92f),
        Triple("Nightcore", 1.25f, 1.2f),
        Triple("Lo-fi", 0.92f, 0.92f)
    )
    fun apply(nextSpeed: Float, nextPitch: Float) {
        speed = nextSpeed
        pitch = nextPitch
        player.setPlaybackParameters(androidx.media3.common.PlaybackParameters(nextSpeed, nextPitch))
    }
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(17.dp)) {
        Text("Gaya suara", color = White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Atur tempo dan nada. Efek tambahan seperti reverb belum diterapkan pada preset ini.", color = Soft, fontSize = 12.sp)
        presets.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { preset ->
                    FilledTonalButton(onClick = { apply(preset.second, preset.third) }, modifier = Modifier.weight(1f)) {
                        Text(preset.first, fontSize = 11.sp)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Kecepatan · " + String.format("%.2fx", speed), color = White, fontWeight = FontWeight.SemiBold)
        Slider(value = speed, onValueChange = { apply(it, pitch) }, valueRange = 0.5f..2f)
        Text("Nada · " + String.format("%.2fx", pitch), color = White, fontWeight = FontWeight.SemiBold)
        Slider(value = pitch, onValueChange = { apply(speed, it) }, valueRange = 0.5f..2f)
        TextButton(onClick = { apply(1f, 1f) }) { Text("Reset ke normal", color = Accent) }
    }
}

@Composable
fun RecapPage(totalListenedMs: Long, history: List<AudioTrack>, likedCount: Int) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("Recap musikmu", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Ringkasan dari aktivitas mendengarkan di perangkat ini.", color = Soft, fontSize = 12.sp)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Waktu mendengar", (totalListenedMs / 60000L).toString() + " mnt", Modifier.weight(1f))
                StatTile("Lagu berbeda", history.map { it.id }.distinct().size.toString(), Modifier.weight(1f))
            }
        }
        item { StatTile("Lagu disukai", likedCount.toString(), Modifier.fillMaxWidth()) }
        item { Text("Baru diputar", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        items(history.take(8), key = { it.id }) { TrackRow(it, {}) }
    }
}

@Composable
private fun StatTile(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(Glass).padding(16.dp)) {
        Text(value, color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(title, color = Soft, fontSize = 11.sp)
    }
}
