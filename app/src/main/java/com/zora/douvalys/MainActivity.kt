package com.zora.douvalys

import android.Manifest
import android.content.ContentUris
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import coil.compose.AsyncImage
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight

val Ink = Color(0xFF090A0E)
val Surface = Color(0xFF171920)
val Glass = Color(0xB8222630)
val Accent = Color(0xFFB7A7FF)
val Soft = Color(0xFF9DA1AE)
val White = Color(0xFFF5F4FA)

data class AudioTrack(val id: Long, val title: String, val artist: String, val album: String, val uri: Uri, val duration: Long, val albumId: Long = -1L)

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var connectedPlayer by remember { mutableStateOf<Player?>(null) }
            LaunchedEffect(Unit) {
                val token = SessionToken(this@MainActivity, ComponentName(this@MainActivity, DouvalysPlaybackService::class.java))
                val future = MediaController.Builder(this@MainActivity, token).buildAsync()
                controllerFuture = future
                future.addListener({
                    connectedPlayer = runCatching { future.get() }.getOrNull()
                }, MoreExecutors.directExecutor())
            }
            DouvalysTheme {
                if (connectedPlayer != null) {
                    DouvalysApp(
                        tracks = { loadTracks() },
                        player = connectedPlayer!!,
                        hasPermission = { hasAudioPermission() },
                        requestPermission = { request -> requestAudioPermission(request) }
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Accent)
                    }
                }
            }
        }
    }

    private fun hasAudioPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAudioPermission(callback: (Boolean) -> Unit) {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        permissionCallback = callback
        requestPermissions(arrayOf(permission), 41)
    }

    private var permissionCallback: ((Boolean) -> Unit)? = null
    @Deprecated("Use Activity Result API")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            permissionCallback?.invoke(grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED)
            permissionCallback = null
        }
    }

    private fun loadTracks(): List<AudioTrack> {
        val list = mutableListOf<AudioTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID)
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        contentResolver.query(collection, projection, selection, null, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                list += AudioTrack(id, cursor.getString(titleCol) ?: "Unknown title", cursor.getString(artistCol) ?: "Unknown artist", cursor.getString(albumCol) ?: "Unknown album", ContentUris.withAppendedId(collection, id), cursor.getLong(durationCol), cursor.getLong(albumIdCol))
            }
        }
        return list
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}

@Composable
private fun DouvalysTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Surface, primary = Accent, onPrimary = Ink,
        onBackground = White, onSurface = White, secondary = Soft
    ), content = content)
}

@Composable
private fun DouvalysApp(
    tracks: () -> List<AudioTrack>,
    player: Player,
    hasPermission: () -> Boolean,
    requestPermission: ((Boolean) -> Unit) -> Unit
) {
    var selectedTab by remember { mutableStateOf("Home") }
    var library by remember { mutableStateOf(emptyList<AudioTrack>()) }
    var current by remember { mutableStateOf<AudioTrack?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var showPlayer by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("douvalys_library", Context.MODE_PRIVATE) }
    var liked by remember { mutableStateOf(prefs.getStringSet("liked_tracks", emptySet())?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()) }
    var sleepMinutes by remember { mutableIntStateOf(0) }
    var totalListenedMs by remember { mutableLongStateOf(prefs.getLong("total_listened_ms", 0L)) }
    var selectedPlaylist by remember { mutableStateOf("") }
    var playlists by remember {
        val saved = prefs.getStringSet("local_playlists", emptySet()) ?: emptySet()
        val parsed = saved.mapNotNull { entry ->
            val parts = entry.split("##", limit = 2)
            if (parts.size == 2) parts[0] to parts[1].split(",").mapNotNull { it.toLongOrNull() } else null
        }.toMap()
        mutableStateOf(parsed)
    }
    var playbackPosition by remember { mutableLongStateOf(0L) }
    var playbackDuration by remember { mutableLongStateOf(0L) }

    LaunchedEffect(liked) { prefs.edit().putStringSet("liked_tracks", liked.map { it.toString() }.toSet()).apply() }
    LaunchedEffect(playlists) {
        prefs.edit().putStringSet("local_playlists", playlists.map { entry -> entry.key + "##" + entry.value.joinToString(",") }.toSet()).apply()
    }
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            kotlinx.coroutines.delay(sleepMinutes * 60_000L)
            player.pause()
            sleepMinutes = 0
        }
    }
    LaunchedEffect(player, current, isPlaying) {
        while (true) {
            playbackPosition = player.currentPosition.coerceAtLeast(0L)
            playbackDuration = player.duration.takeIf { it > 0L } ?: (current?.duration ?: 0L)
            if (player.isPlaying) {
                totalListenedMs += 500L
                prefs.edit().putLong("total_listened_ms", totalListenedMs).apply()
            }
            kotlinx.coroutines.delay(500)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = player.currentMediaItemIndex
                if (index in library.indices) current = library[index]
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (hasPermission()) {
            library = tracks()
        } else {
            requestPermission { granted -> if (granted) library = tracks() }
        }
    }

    fun playTrack(track: AudioTrack) {
        if (library.isEmpty()) return
        val index = library.indexOf(track).coerceAtLeast(0)
        player.setMediaItems(library.map { MediaItem.fromUri(it.uri) }, index, 0L)
        player.prepare()
        player.play()
        current = track
        val history = prefs.getString("history_tracks", "")!!.split(",").mapNotNull { it.toLongOrNull() }
        prefs.edit().putString("history_tracks", (listOf(track.id) + history.filterNot { it == track.id }).take(100).joinToString(",")).apply()
        showPlayer = true
    }

    val glassBackdrop = rememberLayerBackdrop()

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF171822), Ink, Ink)))
                .layerBackdrop(glassBackdrop)
        )
        Column(Modifier.fillMaxSize()) {
            AnimatedContent(modifier = Modifier.weight(1f), targetState = selectedTab, transitionSpec = {
                androidx.compose.animation.fadeIn(tween(180, easing = FastOutSlowInEasing)) togetherWith
                    androidx.compose.animation.fadeOut(tween(120))
            }, label = "tab") { tab ->
                when (tab) {
                    "Search" -> SearchPage(search, { search = it }, library.filter { it.title.contains(search, true) || it.artist.contains(search, true) }, ::playTrack)
                    "Library" -> LibraryPage(library, liked, ::playTrack, { selectedTab = "Downloads" }, { selectedTab = "Liked" })
                    "Downloads" -> SimplePage("Downloads", "Musik yang kamu simpan akan muncul di sini.", Icons.Rounded.Download)
                    "Settings" -> SettingsPage(library.size, { library = tracks() })
                    "You" -> YouPage(library.size, liked.size) { selectedTab = it }
                    "Liked" -> LikedPage(library.filter { it.id in liked }, ::playTrack)
                    "Queue" -> QueuePage(library, current, ::playTrack)
                    "Lyrics" -> LyricsPage(current, playbackPosition)
                    "Equalizer" -> EqualizerPage(player)
                    "Tuning" -> PlaybackTuningPage(player)
                    "Recap" -> RecapPage(totalListenedMs, prefs.getString("history_tracks", "")!!.split(",").mapNotNull { it.toLongOrNull() }.mapNotNull { id -> library.firstOrNull { it.id == id } }, liked.size)
                    "Sleep" -> SleepTimerPage(sleepMinutes, { sleepMinutes = it }, { sleepMinutes = 0 })
                    "History" -> HistoryPage(prefs.getString("history_tracks", "")!!.split(",").mapNotNull { it.toLongOrNull() }.mapNotNull { id -> library.firstOrNull { it.id == id } })
                    "Playlists" -> PlaylistsPage(
                        playlistNames = playlists.keys.toList(),
                        onCreate = { name -> playlists = playlists + (name to emptyList()) },
                        onOpen = { name -> selectedPlaylist = name; selectedTab = "PlaylistDetail" },
                        onDelete = { name -> playlists = playlists - name }
                    )
                    "PlaylistDetail" -> PlaylistDetailPage(
                        name = selectedPlaylist,
                        selectedTracks = playlists[selectedPlaylist].orEmpty().mapNotNull { id -> library.firstOrNull { it.id == id } },
                        allTracks = library,
                        onPlay = ::playTrack,
                        onAdd = { id -> playlists = playlists + (selectedPlaylist to (playlists[selectedPlaylist].orEmpty() + id)) },
                        onRemove = { id -> playlists = playlists + (selectedPlaylist to playlists[selectedPlaylist].orEmpty().filterNot { it == id }) }
                    )
                    else -> HomePage(library, current, isPlaying, liked, ::playTrack, { selectedTab = "Search" }, { selectedTab = "Library" }, { selectedTab = "Settings" })
                }
            }
            Spacer(Modifier.weight(1f))
            if (current != null) MiniPlayer(current!!, isPlaying, { if (isPlaying) player.pause() else player.play() }, { showPlayer = true })
            BottomNavigation(selectedTab, glassBackdrop) { selectedTab = it }
        }

        if (showPlayer && current != null) {
            NowPlayingPage(
                track = current!!, playing = isPlaying, onClose = { showPlayer = false },
                onPlayPause = { if (isPlaying) player.pause() else player.play() },
                onNext = { player.seekToNextMediaItem() }, onPrevious = { player.seekToPreviousMediaItem() },
                isLiked = current!!.id in liked,
                position = playbackPosition,
                duration = playbackDuration,
                onSeek = { player.seekTo(it) },
                onLike = { liked = if (current!!.id in liked) liked - current!!.id else liked + current!!.id },
                onQueue = { showPlayer = false; selectedTab = "Queue" },
                onLyrics = { showPlayer = false; selectedTab = "Lyrics" },
                onEqualizer = { showPlayer = false; selectedTab = "Equalizer" },
                onTuning = { showPlayer = false; selectedTab = "Tuning" },
                onSleep = { showPlayer = false; selectedTab = "Sleep" }
            )
        }
    }
}

@Composable
private fun HomePage(
    tracks: List<AudioTrack>, current: AudioTrack?, playing: Boolean, liked: Set<Long>,
    onPlay: (AudioTrack) -> Unit, onSearch: () -> Unit, onLibrary: () -> Unit, onSettings: () -> Unit
) {
    var mood by remember { mutableStateOf("Semua") }
    val moods = listOf("Semua", "Senang", "Bersantai", "Mengisi energi", "Perjalanan")
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 30.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("DOUVALYS", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.4.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Selamat datang kembali", color = White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                GlassIcon(Icons.Rounded.Search, onSearch)
                Spacer(Modifier.width(9.dp))
                GlassIcon(Icons.Rounded.PersonOutline, onSettings)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sering diputar", color = White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Putar semua", color = Accent, fontSize = 12.sp, modifier = Modifier.clickable { tracks.firstOrNull()?.let(onPlay) })
            }
        }
        if (tracks.isEmpty()) {
            item { EmptyMusicCard(onLibrary) }
        } else {
            items(tracks.take(6).chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { track ->
                        Row(
                            Modifier.weight(1f).height(66.dp).clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1B1D25)).clickable { onPlay(track) }.padding(7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlbumArtwork(track, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                            Spacer(Modifier.width(9.dp))
                            Text(track.title, color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF29243A), Color(0xFF1C202B))))
                    .padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.LocalFireDepartment, null, tint = Color(0xFFFFA45B), modifier = Modifier.size(34.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text("Ruang musikmu", color = White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(if (tracks.isEmpty()) "Tambahkan musik untuk memulai." else "${tracks.size} lagu siap menemani harimu.", color = Soft, fontSize = 11.sp)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Soft)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(moods) { item ->
                    val selected = mood == item
                    Box(
                        Modifier.clip(CircleShape)
                            .background(if (selected) Color(0xFFEDEAF7) else Color(0xFF20222B))
                            .clickable { mood = item }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(item, color = if (selected) Ink else White, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lanjutkan", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Lihat semua", color = Accent, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onLibrary))
            }
        }
        if (tracks.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    items(tracks.take(10), key = { it.id }) { track ->
                        Column(Modifier.width(154.dp).clickable { onPlay(track) }) {
                            AlbumArtwork(track, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(21.dp)))
                            Spacer(Modifier.height(9.dp))
                            Text(track.title, color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Soft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pustaka musik", color = White, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("Buka", color = Accent, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onLibrary))
            }
        }
        items(tracks.take(5), key = { it.id }) { track -> TrackRow(track, onPlay, track.id in liked) }
    }
}

@Composable
private fun AlbumArtwork(track: AudioTrack, modifier: Modifier = Modifier) {
    val artUri = remember(track.albumId) {
        if (track.albumId > 0L) Uri.parse("content://media/external/audio/albumart/${track.albumId}") else null
    }
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF645B83), Color(0xFF292D3B)))), contentAlignment = Alignment.Center) {
        if (artUri != null) {
            AsyncImage(model = artUri, contentDescription = track.album, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Rounded.Album, null, tint = Color.White.copy(alpha = .78f), modifier = Modifier.fillMaxSize(.42f))
        }
    }
}

@Composable
private fun SearchPage(query: String, onQuery: (String) -> Unit, tracks: List<AudioTrack>, onPlay: (AudioTrack) -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp).padding(top = 28.dp)) {
        Text("Search", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), placeholder = { Text("Lagu, artis, album...") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Color(0xFF343743)))
        Spacer(Modifier.height(15.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) { items(tracks, key = { it.id }) { TrackRow(it, onPlay) } }
    }
}

@Composable
private fun LibraryPage(tracks: List<AudioTrack>, liked: Set<Long>, onPlay: (AudioTrack) -> Unit, onDownloads: () -> Unit, onLiked: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item { Text("Your Library", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold) }
        item { LibraryTile("Liked songs", "${liked.size} lagu disukai", Icons.Rounded.Favorite, Accent, onLiked) }
        item { LibraryTile("Downloads", "Musik offline", Icons.Rounded.Download, Color(0xFF9CC9FF), onDownloads) }
        item { LibraryTile("All songs", "${tracks.size} lagu di perangkat", Icons.Rounded.MusicNote, Color(0xFF9ADBC4)) { } }
        item { Text("On this device", color = Soft, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
        items(tracks, key = { it.id }) { TrackRow(it, onPlay, it.id in liked) }
    }
}

@Composable
private fun SettingsPage(songCount: Int, onRescan: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Settings", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold) }
        item { LibraryTile("Scan music library", "$songCount lagu ditemukan di perangkat", Icons.Rounded.Refresh, Accent, onRescan) }
        item { LibraryTile("Audio output", "Pemutaran melalui perangkat ini", Icons.Rounded.Speaker, Color(0xFF9CC9FF)) }
        item { LibraryTile("About DOUVALYS", "Version 1.0.0 · com.zora.douvalys", Icons.Rounded.Info, Color(0xFF9ADBC4)) }
    }
}

@Composable
private fun LikedPage(tracks: List<AudioTrack>, onPlay: (AudioTrack) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Liked songs", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold) }
        if (tracks.isEmpty()) item { Text("Lagu yang kamu sukai akan muncul di sini.", color = Soft) }
        items(tracks, key = { it.id }) { TrackRow(it, onPlay, true) }
    }
}

@Composable
private fun SimplePage(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, color = White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Soft, fontSize = 13.sp)
    }
}

@Composable
private fun EmptyMusicCard(onScan: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Surface).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.LibraryMusic, null, tint = Accent, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(10.dp))
        Text("Belum ada musik", color = White, fontWeight = FontWeight.SemiBold)
        Text("Izinkan akses audio untuk membaca lagu di perangkat.", color = Soft, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onScan, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Ink)) { Text("Buka Library") }
    }
}

@Composable
fun TrackRow(track: AudioTrack, onPlay: (AudioTrack) -> Unit, isLiked: Boolean = false) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).clickable { onPlay(track) }.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(49.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Color(0xFF514B72), Color(0xFF252936)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFFE2DCFF), modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
            Text(track.artist, color = Soft, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
        }
        if (isLiked) Icon(Icons.Rounded.Favorite, null, tint = Accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Icon(Icons.Rounded.MoreHoriz, null, tint = Soft)
    }
}

@Composable
private fun MiniPlayer(track: AudioTrack, playing: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 7.dp).clip(RoundedCornerShape(19.dp)).background(Glass).clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        AlbumArtwork(track, Modifier.size(39.dp).clip(RoundedCornerShape(11.dp)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = White, maxLines = 1, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(track.artist, color = Soft, maxLines = 1, fontSize = 10.sp)
        }
        IconButton(onClick = onToggle) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = White) }
    }
}

@Composable
private fun BottomNavigation(selected: String, backdrop: Backdrop, onSelect: (String) -> Unit) {
    val items = listOf(
        Triple("Home", Icons.Rounded.Home, "Beranda"),
        Triple("Search", Icons.Rounded.Search, "Cari"),
        Triple("Library", Icons.Rounded.LibraryMusic, "Pustaka"),
        Triple("You", Icons.Rounded.PersonOutline, "Kamu")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 15.dp, vertical = 9.dp)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { RoundedCornerShape(29.dp) },
                effects = {
                    blur(22.dp.toPx())
                    lens(22.dp.toPx(), 28.dp.toPx())
                },
                highlight = { Highlight.Default },
                onDrawSurface = { drawRect(Color(0xC51A1C27)) }
            )
            .padding(horizontal = 7.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (key, icon, label) ->
            val active = selected == key
            val scale by animateFloatAsState(
                targetValue = if (active) 1.08f else 1f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 430f),
                label = "nav-icon-scale-$key"
            )
            val tint = if (active) Color(0xFFEAE4FF) else Color(0xFFA4A6B4)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(57.dp)
                    .clip(RoundedCornerShape(21.dp))
                    .clickable { onSelect(key) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 53.dp)
                        .height(31.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .then(
                            if (active) Modifier.drawBackdrop(
                                backdrop = backdrop,
                                shape = { RoundedCornerShape(18.dp) },
                                effects = {
                                    blur(10.dp.toPx())
                                    lens(15.dp.toPx(), 20.dp.toPx())
                                },
                                highlight = { Highlight.Default },
                                onDrawSurface = { drawRect(Color(0xB94C4566)) }
                            ) else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = label,
                    color = if (active) Color(0xFFF4F0FF) else Color(0xFF9B9EAC),
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun NowPlayingPage(
    track: AudioTrack, playing: Boolean, onClose: () -> Unit, onPlayPause: () -> Unit,
    onNext: () -> Unit, onPrevious: () -> Unit, isLiked: Boolean,
    position: Long, duration: Long, onSeek: (Long) -> Unit, onLike: () -> Unit,
    onQueue: () -> Unit, onLyrics: () -> Unit, onEqualizer: () -> Unit, onTuning: () -> Unit, onSleep: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF40385C), Color(0xFF191A25), Ink)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIcon(Icons.Rounded.KeyboardArrowDown, onClose)
                Spacer(Modifier.weight(1f))
                Text("NOW PLAYING", color = White.copy(alpha = .8f), fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                GlassIcon(Icons.Rounded.MoreHoriz) { }
            }
            Spacer(Modifier.weight(1f))
            AlbumArtwork(track, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp)))
            Spacer(Modifier.height(34.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(track.title, color = White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = Soft, fontSize = 14.sp, maxLines = 1)
                }
                IconButton(onClick = onLike) { Icon(if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, null, tint = if (isLiked) Accent else Soft) }
            }
            Spacer(Modifier.height(18.dp))
            Slider(
                value = if (duration > 0L) position.coerceIn(0L, duration).toFloat() else 0f,
                onValueChange = { onSeek(it.toLong()) },
                valueRange = 0f..duration.coerceAtLeast(1L).toFloat(),
                modifier = Modifier.fillMaxWidth().height(30.dp),
                colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Color.White.copy(alpha = .16f))
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(position), color = Soft, fontSize = 10.sp)
                Text(formatDuration(duration), color = Soft, fontSize = 10.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) { Icon(Icons.Rounded.SkipPrevious, null, tint = White, modifier = Modifier.size(32.dp)) }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(70.dp).clip(CircleShape).background(Accent)) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Ink, modifier = Modifier.size(35.dp)) }
                IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, null, tint = White, modifier = Modifier.size(32.dp)) }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                PlayerTool(Icons.Rounded.QueueMusic, "Antrean", onQueue)
                PlayerTool(Icons.Rounded.Notes, "Lirik", onLyrics)
                PlayerTool(Icons.Rounded.Equalizer, "Ekualiser", onEqualizer)
                PlayerTool(Icons.Rounded.Speed, "Gaya suara", onTuning)
                PlayerTool(Icons.Rounded.Timer, "Timer", onSleep)
            }
        }
    }
}

@Composable
private fun GlassIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(Glass).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, null, tint = White, modifier = Modifier.size(20.dp)) }
}

@Composable
fun LibraryTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Surface).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(43.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = .15f)), contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, color = White, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Soft, fontSize = 11.sp) }
        Icon(Icons.Rounded.ChevronRight, null, tint = Soft)
    }
}

private fun formatDuration(ms: Long): String {
    val total = ms / 1000
    return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
}
