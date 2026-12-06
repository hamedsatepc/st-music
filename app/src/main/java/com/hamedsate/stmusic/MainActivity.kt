package com.hamedsate.stmusic

import android.Manifest
import android.content.ContentUris
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay

private data class Track(val id: Long, val title: String, val artist: String, val album: String, val duration: Long, val uri: Uri, val art: Uri?) {
    fun mediaItem() = MediaItem.Builder().setMediaId(id.toString()).setUri(uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).setArtworkUri(art).build()).build()
}
private val ink = Color(0xFF171918)
private val paper = Color(0xFFF6F7F4)
private val lime = Color(0xFFB7F36B)
private val muted = Color(0xFF858A82)

class MainActivity : ComponentActivity() {
    private var future: ListenableFuture<MediaController>? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        future = MediaController.Builder(this, SessionToken(this, ComponentName(this, PlaybackService::class.java))).buildAsync()
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = ink, background = paper, surface = Color.White, secondary = lime)) {
            MusicScreen(future, ::readTracks)
        } }
    }
    private fun readTracks(): List<Track> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID)
        val out = mutableListOf<Track>()
        contentResolver.query(collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC")?.use { c ->
            val id = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID); val title = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST); val album = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val duration = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION); val albumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            while (c.moveToNext()) {
                val n = c.getLong(id); val a = c.getLong(albumId)
                out += Track(n, c.getString(title) ?: "Unknown title", c.getString(artist)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown artist",
                    c.getString(album) ?: "Unknown album", c.getLong(duration), ContentUris.withAppendedId(collection, n),
                    if (a > 0) ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), a) else null)
            }
        }
        return out
    }
    override fun onDestroy() { future?.let(MediaController::releaseFuture); future = null; super.onDestroy() }
}

@Composable
private fun MusicScreen(future: ListenableFuture<MediaController>?, readTracks: () -> List<Track>) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var player by remember { mutableStateOf<MediaController?>(null) }
    var tracks by remember { mutableStateOf(emptyList<Track>()) }
    var search by remember { mutableStateOf("") }
    var allowed by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, permission()) == PackageManager.PERMISSION_GRANTED) }
    var playing by remember { mutableStateOf(false) }
    var hasCurrentTrack by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("Choose a song") }
    var artist by remember { mutableStateOf("Your library is ready") }
    var pos by remember { mutableLongStateOf(0L) }
    var dur by remember { mutableLongStateOf(0L) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; if (it) tracks = readTracks() }
    LaunchedEffect(allowed) { if (allowed) tracks = readTracks() }
    LaunchedEffect(future) {
        try { future?.let { while (!it.isDone) delay(50); player = it.get() } } catch (_: Exception) { player = null }
    }
    DisposableEffect(player) {
        val p = player
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(value: Boolean) { playing = value }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { hasCurrentTrack = mediaItem != null }
            override fun onPlaybackStateChanged(playbackState: Int) { hasCurrentTrack = p?.currentMediaItem != null }
            override fun onMediaMetadataChanged(metadata: MediaMetadata) {
                title = metadata.title?.toString() ?: "Unknown title"; artist = metadata.artist?.toString() ?: "Unknown artist"
            }
        }
        p?.addListener(listener)
        hasCurrentTrack = p?.currentMediaItem != null
        p?.currentMediaMetadata?.let { title = it.title?.toString() ?: title; artist = it.artist?.toString() ?: artist }
        onDispose { p?.removeListener(listener) }
    }
    LaunchedEffect(player) { while (true) { player?.let { pos = it.currentPosition.coerceAtLeast(0); dur = it.duration.coerceAtLeast(0); playing = it.isPlaying }; delay(500) } }
    val shown = remember(tracks, search) { tracks.filter { search.isBlank() || it.title.contains(search, true) || it.artist.contains(search, true) || it.album.contains(search, true) } }

    Scaffold(containerColor = paper, bottomBar = {
        if (hasCurrentTrack) {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(lime), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null) }
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                        Text(artist, color = muted, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = { player?.seekToPreviousMediaItem() }) { Icon(Icons.Default.SkipPrevious, "Previous") }
                    IconButton(onClick = { player?.let { if (it.isPlaying) it.pause() else it.play() } }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play or pause") }
                    IconButton(onClick = { player?.seekToNextMediaItem() }) { Icon(Icons.Default.SkipNext, "Next") }
                }
                Slider(value = if (dur > 0) pos.toFloat().coerceIn(0f, dur.toFloat()) else 0f, onValueChange = { pos = it.toLong() }, onValueChangeFinished = { player?.seekTo(pos) }, valueRange = 0f..(dur.coerceAtLeast(1).toFloat()), modifier = Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(time(pos), fontSize = 10.sp, color = muted); Text(time(dur), fontSize = 10.sp, color = muted) }
            }
        }
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 25.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("ST MUSIC", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp); Text("MUSIC, IN YOUR OWN WAY", fontSize = 9.sp, color = muted, letterSpacing = 1.6.sp) }
                Box(Modifier.size(46.dp).clip(CircleShape).background(lime), contentAlignment = Alignment.Center) { Icon(Icons.Default.GraphicEq, "ST Music") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Your library", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("${tracks.size} songs on this device", color = muted, fontSize = 13.sp) }
                IconButton(onClick = { if (allowed) tracks = readTracks() }) { Icon(Icons.Default.Refresh, "Refresh") }
            }
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Search songs, artists, albums") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                shape = RoundedCornerShape(18.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White, unfocusedBorderColor = Color.Transparent, focusedBorderColor = lime))
            Spacer(Modifier.height(16.dp))
            when {
                !allowed -> Empty("Allow audio access", "ST Music only reads audio files stored on this device.", "Grant access") { request.launch(permission()) }
                tracks.isEmpty() -> Empty("No music found", "Add audio files to your device and refresh.", "Refresh") { tracks = readTracks() }
                shown.isEmpty() -> Empty("No results", "Try another search.")
                else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Text(if (search.isBlank()) "ALL TRACKS" else "SEARCH RESULTS", color = muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, modifier = Modifier.padding(vertical = 5.dp)) }
                    items(shown, key = { it.id }) { track ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(if (player?.currentMediaItem?.mediaId == track.id.toString()) Color(0xFFEAF5DE) else Color.White).clickable {
                            player?.let { p -> p.setMediaItems(shown.map { it.mediaItem() }, shown.indexOf(track), 0L); p.prepare(); p.play() }
                        }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(lime.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) { Icon(Icons.Default.MusicNote, null) }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(track.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(track.artist, color = muted, fontSize = 12.sp, maxLines = 1) }
                            Text(time(track.duration), color = muted, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Empty(title: String, subtitle: String, action: String? = null, click: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.LibraryMusic, null, modifier = Modifier.size(40.dp), tint = muted); Spacer(Modifier.height(12.dp))
        Text(title, fontWeight = FontWeight.Bold); Text(subtitle, color = muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        if (action != null && click != null) { Spacer(Modifier.height(12.dp)); Button(onClick = click) { Text(action) } }
    }
}
private fun time(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "${s / 60}:${(s % 60).toString().padStart(2, '0')}" }
private fun permission() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
