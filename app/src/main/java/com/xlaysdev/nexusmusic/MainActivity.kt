package com.xlaysdev.nexusmusic

import androidx.activity.ComponentActivity
import android.app.AlertDialog
import android.content.ComponentName
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null
    private lateinit var status: TextView
    private lateinit var playButton: Button

    private val pickAudio = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            playUri(it, "Local audio")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 10, 22)
        window.navigationBarColor = Color.rgb(13, 10, 22)
        buildUi()
        connectPlayer()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(34), dp(22), dp(22))
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(13, 10, 22), Color.rgb(35, 15, 61), Color.rgb(15, 12, 25))
            )
        }
        val brand = TextView(this).apply {
            text = "NEXUS"
            textSize = 30f
            letterSpacing = 0.18f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "M U S I C"
            textSize = 11f
            letterSpacing = 0.35f
            setTextColor(Color.rgb(190, 145, 255))
            gravity = Gravity.CENTER
        }
        val orb = TextView(this).apply {
            text = "♫"
            textSize = 76f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(220, 190, 255))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(62, 29, 99))
                setStroke(dp(2), Color.rgb(160, 95, 245))
            }
        }
        val orbWrap = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(34), 0, dp(24))
            addView(orb, LinearLayout.LayoutParams(dp(172), dp(172)))
        }
        status = TextView(this).apply {
            text = "Ready to play"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(20))
        }
        val choose = makeButton("CHOOSE LOCAL AUDIO") { pickAudio.launch(arrayOf("audio/*")) }
        val stream = makeButton("PLAY STREAM URL") { showStreamDialog() }
        playButton = makeButton("PLAY / PAUSE") {
            controller?.let { if (it.isPlaying) it.pause() else it.play() }
        }
        root.addView(brand)
        root.addView(subtitle)
        root.addView(orbWrap)
        root.addView(status)
        root.addView(choose)
        root.addView(stream)
        root.addView(playButton)
        val foot = TextView(this).apply {
            text = "YOUR MUSIC. YOUR SPACE."
            textSize = 10f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(145, 125, 170))
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, 0)
        }
        root.addView(foot)
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.rgb(105, 55, 170))
                setStroke(dp(1), Color.rgb(178, 125, 255))
            }
            setOnClickListener { action() }
            val lp = LinearLayout.LayoutParams(-1, dp(54))
            lp.bottomMargin = dp(12)
            layoutParams = lp
        }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, MusicPlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener({
            controller = future.get()
            status.text = "Player connected • ready"
        }, MoreExecutors.directExecutor())
    }

    private fun playUri(uri: Uri, label: String) {
        controller?.let {
            it.setMediaItem(MediaItem.fromUri(uri))
            it.prepare()
            it.play()
            status.text = label
        } ?: run { status.text = "Connecting player… try again in a moment" }
    }

    private fun showStreamDialog() {
        val field = EditText(this).apply {
            hint = "https://your-authorized-audio-stream"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        AlertDialog.Builder(this)
            .setTitle("Play an audio stream")
            .setMessage("Paste a direct audio URL you own or are authorized to stream.")
            .setView(field)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Play") { _, _ ->
                val value = field.text.toString().trim()
                if (value.startsWith("https://")) playUri(Uri.parse(value), "Streaming • cached as it plays")
                else status.text = "Please enter a valid HTTPS audio URL"
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
