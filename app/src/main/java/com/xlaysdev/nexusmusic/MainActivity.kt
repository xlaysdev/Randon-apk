package com.xlaysdev.nexusmusic

import android.app.AlertDialog
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import org.json.JSONArray
import org.json.JSONObject

private data class LocalTrack(
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val artwork: Bitmap?
)

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null
    private val tracks = mutableListOf<LocalTrack>()
    private val favorites = mutableSetOf<String>()
    private lateinit var root: LinearLayout
    private lateinit var listArea: LinearLayout
    private lateinit var search: EditText
    private lateinit var miniTitle: TextView
    private lateinit var miniArtist: TextView
    private lateinit var miniPlay: Button
    private lateinit var nowTitle: TextView
    private lateinit var nowArtist: TextView
    private lateinit var nowArt: ImageView
    private lateinit var favoriteButton: Button
    private var currentTrack: LocalTrack? = null
    private var showingPlayer = false
    private var query = ""

    private val pickAudio = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            try {
                contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (tracks.none { it.uri == uri }) tracks.add(readTrack(uri))
            } catch (_: Exception) { }
        }
        saveLibrary()
        renderLibrary()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 10, 22)
        window.navigationBarColor = Color.rgb(13, 10, 22)
        loadFavorites()
        buildShell()
        connectPlayer()
        loadLibrary()
        renderLibrary()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(18), dp(22), dp(18), dp(12))
        }
        setContentView(root)
        showLibrary()
    }

    private fun showLibrary() {
        showingPlayer = false
        root.removeAllViews()
        val header = TextView(this).apply {
            text = "NEXUS"
            textSize = 28f
            letterSpacing = .16f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        val sub = text("M U S I C  •  YOUR LIBRARY", 11f, MUTED)
        root.addView(header)
        root.addView(sub)
        search = EditText(this).apply {
            hint = "Search songs, artists, albums"
            setSingleLine(true)
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
            background = rounded(SURFACE, 16)
            setPadding(dp(15), 0, dp(15), 0)
        }
        val searchLp = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(18); bottomMargin = dp(12) }
        root.addView(search, searchLp)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                query = s?.toString().orEmpty()
                renderLibrary()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(actionButton("＋  Add music") { pickAudio.launch(arrayOf("audio/*")) }, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(actionButton("♥  Favorites") {
            query = "#favorites"
            search.setText("#favorites")
            renderLibrary()
        }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(8) })
        root.addView(actions)
        root.addView(text("YOUR TRACKS", 11f, PURPLE).apply {
            letterSpacing = .12f
            setPadding(2, dp(20), 0, dp(8))
        })
        val scroll = ScrollView(this)
        listArea = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listArea)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val mini = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(SURFACE, 16)
            setPadding(dp(10), dp(7), dp(8), dp(7))
            setOnClickListener { showNowPlaying() }
        }
        val miniArt = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_media_play)
            background = rounded(PURPLE_DARK, 10)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        mini.addView(miniArt, LinearLayout.LayoutParams(dp(42), dp(42)))
        val miniTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        miniTitle = text("Nothing playing", 13f, Color.WHITE)
        miniArtist = text("Choose a track", 10f, MUTED)
        miniTexts.addView(miniTitle); miniTexts.addView(miniArtist)
        mini.addView(miniTexts, LinearLayout.LayoutParams(0, -2, 1f))
        miniPlay = actionButton("▶") { togglePlayback() }
        mini.addView(miniPlay)
        val miniLp = LinearLayout.LayoutParams(-1, dp(60)).apply { topMargin = dp(10) }
        root.addView(mini, miniLp)
    }

    private fun renderLibrary() {
        if (!::listArea.isInitialized) return
        listArea.removeAllViews()
        val visible = tracks.filter {
            val match = query.removePrefix("#favorites").trim().let { q ->
                q.isEmpty() || listOf(it.title, it.artist, it.album).any { value -> value.contains(q, true) }
            }
            match && (!query.startsWith("#favorites") || favorites.contains(it.uri.toString()))
        }
        if (visible.isEmpty()) {
            listArea.addView(text(
                if (tracks.isEmpty()) "Your library is empty. Tap Add music to import audio files." else "No matching tracks found.",
                14f, MUTED
            ).apply { setPadding(dp(8), dp(24), dp(8), dp(24)) })
        }
        visible.forEach { track ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(7), dp(4), dp(7))
                setOnClickListener { playTrack(track) }
            }
            val art = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(PURPLE_DARK, 10)
                if (track.artwork != null) setImageBitmap(track.artwork)
                else setImageResource(android.R.drawable.ic_media_play)
            }
            row.addView(art, LinearLayout.LayoutParams(dp(48), dp(48)))
            val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(4), 0) }
            labels.addView(text(track.title, 14f, Color.WHITE))
            labels.addView(text(track.artist, 11f, MUTED))
            row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
            val fav = actionButton(if (favorites.contains(track.uri.toString())) "♥" else "♡") {
                val key = track.uri.toString()
                if (!favorites.add(key)) favorites.remove(key)
                saveFavorites()
                renderLibrary()
            }
            row.addView(fav)
            listArea.addView(row)
            listArea.addView(View(this).apply { setBackgroundColor(Color.rgb(43, 34, 57)) },
                LinearLayout.LayoutParams(-1, dp(1)))
        }
    }

    private fun showNowPlaying() {
        showingPlayer = true
        root.removeAllViews()
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(actionButton("⌄") { showLibrary() })
        top.addView(text("NOW PLAYING", 11f, MUTED).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(actionButton("⋯") { showStreamDialog() })
        root.addView(top)
        nowArt = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(PURPLE_DARK, 22)
            setImageResource(android.R.drawable.ic_media_play)
        }
        val artWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(28), dp(8), dp(26))
            addView(nowArt, LinearLayout.LayoutParams(-1, dp(280)))
        }
        root.addView(artWrap, LinearLayout.LayoutParams(-1, 0, 1f))
        nowTitle = text("Nothing playing", 22f, Color.WHITE).apply { typeface = Typeface.DEFAULT_BOLD }
        nowArtist = text("Choose something from your library", 14f, MUTED)
        root.addView(nowTitle)
        root.addView(nowArtist)
        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(12))
        }
        controls.addView(actionButton("♥") { toggleFavoriteCurrent() })
        controls.addView(actionButton("|◀") { controller?.seekToPreviousMediaItem() })
        controls.addView(actionButton("▶ / Ⅱ") { togglePlayback() })
        controls.addView(actionButton("▶|") { controller?.seekToNextMediaItem() })
        root.addView(controls)
        favoriteButton = actionButton("♡") { toggleFavoriteCurrent() }
        root.addView(favoriteButton)
        syncNowPlaying()
    }

    private fun syncNowPlaying() {
        val track = currentTrack ?: return
        if (!::nowTitle.isInitialized || !showingPlayer) return
        nowTitle.text = track.title
        nowArtist.text = track.artist
        track.artwork?.let { nowArt.setImageBitmap(it) }
        favoriteButton.text = if (favorites.contains(track.uri.toString())) "♥  Liked" else "♡  Like"
    }

    private fun toggleFavoriteCurrent() {
        val track = currentTrack ?: return
        val key = track.uri.toString()
        if (!favorites.add(key)) favorites.remove(key)
        saveFavorites()
        syncNowPlaying()
        renderLibrary()
    }

    private fun playTrack(track: LocalTrack) {
        val player = controller ?: return
        currentTrack = track
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkData(track.artwork?.let { bitmapBytes(it) }, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        player.setMediaItem(MediaItem.Builder().setUri(track.uri).setMediaMetadata(metadata).build())
        player.prepare()
        player.play()
        updateMini()
        if (showingPlayer) syncNowPlaying()
    }

    private fun updateMini() {
        val track = currentTrack ?: return
        if (::miniTitle.isInitialized) {
            miniTitle.text = track.title
            miniArtist.text = track.artist
            miniPlay.text = if (controller?.isPlaying == true) "Ⅱ" else "▶"
        }
        syncNowPlaying()
    }

    private fun togglePlayback() {
        controller?.let { if (it.isPlaying) it.pause() else it.play() }
        updateMini()
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener({
            controller = future.get()
            controller?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) = updateMini()
                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = updateMini()
            })
            updateMini()
        }, MoreExecutors.directExecutor())
    }

    private fun readTrack(uri: Uri): LocalTrack {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?: displayName(uri) ?: "Unknown track"
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Unknown artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "Unknown album"
            val artwork = retriever.embeddedPicture?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            LocalTrack(uri, title, artist, album, artwork)
        } catch (_: Exception) {
            LocalTrack(uri, displayName(uri) ?: "Audio file", "Unknown artist", "Unknown album", null)
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun displayName(uri: Uri): String? = try {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    } catch (_: Exception) { null }

    private fun saveLibrary() {
        val array = JSONArray()
        tracks.forEach { array.put(it.uri.toString()) }
        getSharedPreferences("nexus", MODE_PRIVATE).edit().putString("library", array.toString()).apply()
    }

    private fun loadLibrary() {
        val array = JSONArray(getSharedPreferences("nexus", MODE_PRIVATE).getString("library", "[]"))
        for (i in 0 until array.length()) {
            try {
                val uri = Uri.parse(array.getString(i))
                contentResolver.openFileDescriptor(uri, "r")?.close()
                tracks.add(readTrack(uri))
            } catch (_: Exception) { }
        }
    }

    private fun saveFavorites() {
        val array = JSONArray()
        favorites.forEach { array.put(it) }
        getSharedPreferences("nexus", MODE_PRIVATE).edit().putString("favorites", array.toString()).apply()
    }

    private fun loadFavorites() {
        val array = JSONArray(getSharedPreferences("nexus", MODE_PRIVATE).getString("favorites", "[]"))
        for (i in 0 until array.length()) favorites.add(array.getString(i))
    }

    private fun showStreamDialog() {
        val field = EditText(this).apply {
            hint = "https://authorized-audio-stream"
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
        }
        AlertDialog.Builder(this).setTitle("Play audio stream")
            .setMessage("Enter a direct HTTPS audio URL that you own or are authorized to stream.")
            .setView(field).setNegativeButton("Cancel", null)
            .setPositiveButton("Play") { _, _ ->
                val value = field.text.toString().trim()
                if (value.startsWith("https://")) {
                    val track = LocalTrack(Uri.parse(value), "Online stream", "Direct audio", "", null)
                    playTrack(track)
                }
            }.show()
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = rounded(PURPLE, 14)
        setOnClickListener { action() }
    }

    private fun text(value: String, size: Float, color: Int) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun bitmapBytes(bitmap: Bitmap): ByteArray =
        java.io.ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        private val BG = Color.rgb(13, 10, 22)
        private val SURFACE = Color.rgb(35, 27, 48)
        private val PURPLE = Color.rgb(116, 66, 190)
        private val PURPLE_DARK = Color.rgb(62, 35, 92)
        private val MUTED = Color.rgb(177, 161, 196)
    }
}
