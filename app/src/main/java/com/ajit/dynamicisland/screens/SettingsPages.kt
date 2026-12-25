package com.ajit.dynamicisland.screens

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.text.InputType
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ajit.dynamicisland.R
import com.ajit.dynamicisland.core.IslandDebug
import com.ajit.dynamicisland.core.IslandRepository
import com.ajit.dynamicisland.core.NotificationParser
import com.ajit.dynamicisland.core.Prefs
import com.ajit.dynamicisland.core.modules.ModuleRegistry
import com.ajit.dynamicisland.core.tools.ToolCatalog
import com.ajit.dynamicisland.core.tools.ToolLayout
import com.ajit.dynamicisland.core.tools.ToolNeed
import com.ajit.dynamicisland.service.IslandAccessibilityService
import com.ajit.dynamicisland.service.IslandNotificationListener
import com.ajit.dynamicisland.ui.Themes
import com.ajit.dynamicisland.ui.circle
import com.ajit.dynamicisland.ui.hig.Hig
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** The pages behind each Settings row. Each builds into [column]; [refresh] rebuilds it. */
class SettingsPages(private val a: AppCompatActivity, private val hig: Hig, private val column: LinearLayout) {
    private val prefs = Prefs(a)
    private fun toast(t: String) = Toast.makeText(a, t, Toast.LENGTH_LONG).show()

    fun build(key: String) {
        column.removeAllViews()
        when (key) {
            PAGE_LOOK -> look()
            PAGE_SHOWS -> shows()
            PAGE_BEHAVIOUR -> behaviour()
            PAGE_APPS -> apps()
            PAGE_TOOLS -> tools()
            PAGE_INBOX -> inbox()
            PAGE_SMART -> smart()
            PAGE_POPUPS -> popups()
            PAGE_GESTURES -> gestures()
            PAGE_HARDWARE_KEYS -> hardwareKeys()
            PAGE_DIAGNOSTICS -> diagnostics()
        }
    }

    private fun sw(s: Hig.Section, title: String, key: String, def: Boolean, subtitle: String? = null) =
        s.add(hig.toggle(title, prefs.sp.getBoolean(key, def), subtitle) { prefs.set(key, it) })

    private fun slider(s: Hig.Section, title: String, key: String, from: Float, to: Float, def: Float, unit: String = "") =
        s.add(hig.slider(title, from, to, prefs.sp.getInt(key, def.toInt()).toFloat(), format = { "${it.toInt()}$unit" }) { prefs.setInt(key, it.toInt()) })

    // ---- Look and fit ----
    private fun look() {
        val t = hig.section(column, "Theme")
        Themes.all.forEach { th ->
            t.add(hig.row(th.name, leading = View(a).apply { background = circle(th.bg).apply { setStroke(hig.dp(1), 0x55888888) }; layoutParams = LinearLayout.LayoutParams(hig.dp(28), hig.dp(28)) },
                trailing = if (prefs.theme == th.id) hig.text("✓", Hig.Style.HEADLINE, hig.blue) else null,
                onClick = { prefs.sp.edit().putString(Prefs.THEME, th.id).apply(); build(PAGE_LOOK) }))
        }
        idle()
        val size = hig.section(column, "Size and shape", "Sizes start from your phone's status bar and camera hole. The real island updates while you drag.")
        slider(size, "Width", Prefs.WIDTH_SCALE, 60f, 180f, 100f, "%")
        slider(size, "Height", Prefs.HEIGHT_SCALE, 40f, 150f, 100f, "%")
        slider(size, "Corner roundness", Prefs.ROUNDNESS, 0f, 100f, 100f, "%")
        slider(size, "Opacity", Prefs.OPACITY, 20f, 100f, 100f, "%")
        sw(size, "Glow outline in the activity's colour", Prefs.OUTLINE, false)
        slider(size, "Animation speed", Prefs.ANIM_SPEED, 50f, 200f, 100f, "%")

        val effects = hig.section(column, "Visual effects", "Optional effects for notifications and media. Blur and lighting are off by default to keep the island lightweight.")
        sw(effects, "Notification edge lighting", Prefs.EDGE_LIGHTING, false, "Pulse the island border when a new activity arrives")
        val edgeModes = arrayOf("Activity colour", "Rainbow", "Custom colour")
        val edgeValues = arrayOf("app", "rainbow", "custom")
        val currentMode = edgeValues.indexOf(prefs.sp.getString(Prefs.EDGE_COLOR_MODE, "app")).coerceAtLeast(0)
        effects.add(hig.nav("Edge lighting colour", value = edgeModes[currentMode]) {
            MaterialAlertDialogBuilder(a).setTitle("Edge lighting colour")
                .setSingleChoiceItems(edgeModes, currentMode) { dialog, which ->
                    prefs.sp.edit().putString(Prefs.EDGE_COLOR_MODE, edgeValues[which]).apply()
                    dialog.dismiss()
                    if (edgeValues[which] == "custom") {
                        val input = EditText(a).apply {
                            hint = "#0A84FF"
                            inputType = InputType.TYPE_CLASS_TEXT
                            setSingleLine(true)
                            setText(String.format("#%06X", 0xFFFFFF and prefs.edgeCustomColor))
                        }
                        MaterialAlertDialogBuilder(a).setTitle("Custom edge colour").setView(input)
                            .setPositiveButton("Apply") { _, _ ->
                                val value = input.text.toString().trim().let { if (it.startsWith("#")) it else "#$it" }
                                val parsed = runCatching { Color.parseColor(value) }.getOrNull()
                                if (parsed != null) prefs.setInt(Prefs.EDGE_CUSTOM_COLOR, parsed)
                                else toast("Enter a valid colour such as #0A84FF")
                                build(PAGE_LOOK)
                            }.setNegativeButton("Cancel", null).show()
                    } else build(PAGE_LOOK)
                }.setNegativeButton("Cancel", null).show()
        })
        slider(effects, "Edge lighting duration", Prefs.EDGE_DURATION, 1f, 10f, 4f, " s")
        val media = hig.section(column, "Music player", "Customize the expanded now-playing card. Album-art effects are optional and may use additional GPU resources.")
        sw(media, "Blurred album-art background", Prefs.BLUR_MEDIA_ART, false)
        sw(media, "Full-cover album-art background", Prefs.FULL_COVER_ALBUM_ART, false)
        sw(media, "Album blur equalizer", Prefs.MEDIA_BLUR_EQUALIZER, false, "Animated bars over blurred album artwork while music is playing")
        sw(media, "Animated music waveform", Prefs.MEDIA_WAVE_ANIMATION, true)
        sw(media, "Spinning album artwork", Prefs.SPINNING_ALBUM_ART, false)
        sw(media, "Wavy playback progress", Prefs.WAVY_PROGRESS_BAR, true)
        sw(media, "Show synchronized lyrics", Prefs.SHOW_MEDIA_LYRICS, true, "Displays embedded synced lyrics when available")
        sw(media, "Allow online lyrics lookup", Prefs.ONLINE_LYRICS, false, "Optional LRCLIB lookup sends track title and artist only")
        slider(media, "Playback controls size", Prefs.MEDIA_CONTROLS_SCALE, 70f, 130f, 100f, "%")
        slider(media, "Lyrics text size", Prefs.MEDIA_LYRICS_SCALE, 70f, 150f, 100f, "%")
        val alignments = arrayOf("CENTER", "START", "END")
        media.add(hig.nav("Media control alignment", value = prefs.mediaControlAlignment.lowercase().replaceFirstChar { it.uppercase() }) {
            val selected = alignments.indexOf(prefs.mediaControlAlignment).coerceAtLeast(0)
            MaterialAlertDialogBuilder(a).setTitle("Media control alignment")
                .setSingleChoiceItems(arrayOf("Center", "Start", "End"), selected) { dialog, which ->
                    prefs.sp.edit().putString(Prefs.MEDIA_CONTROL_ALIGNMENT, alignments[which]).apply()
                    dialog.dismiss(); build(PAGE_LOOK)
                }.setNegativeButton("Cancel", null).show()
        })
        media.add(hig.nav("Media layer order", value = prefs.mediaLayersOrder.joinToString(" → ") { it.lowercase().replaceFirstChar { ch -> ch.uppercase() } }) {
            val orders = arrayOf(
                "COVER_AND_TITLE,SLIDER,CONTROLS,LYRICS",
                "SLIDER,COVER_AND_TITLE,CONTROLS,LYRICS",
                "CONTROLS,COVER_AND_TITLE,SLIDER,LYRICS",
                "COVER_AND_TITLE,LYRICS,SLIDER,CONTROLS"
            )
            val labels = arrayOf(
                "Artwork and title → Progress → Controls → Lyrics",
                "Progress → Artwork and title → Controls → Lyrics",
                "Controls → Artwork and title → Progress → Lyrics",
                "Artwork and title → Lyrics → Progress → Controls"
            )
            val selected = orders.indexOf(prefs.sp.getString(Prefs.MEDIA_LAYERS_ORDER, orders[0])).coerceAtLeast(0)
            MaterialAlertDialogBuilder(a).setTitle("Media layer order")
                .setSingleChoiceItems(labels, selected) { dialog, which ->
                    prefs.sp.edit().putString(Prefs.MEDIA_LAYERS_ORDER, orders[which]).apply()
                    dialog.dismiss(); build(PAGE_LOOK)
                }.setNegativeButton("Cancel", null).show()
        })

        media.add(hig.row("Live preview", subtitle = "Change the controls below while this preview stays visible. Demo playback never controls your real music session."))
        media.add(buildMusicPreview())
        sw(media, "Ambient album wave", Prefs.AMBIENT_ALBUM_WAVE, false, "Animated wave overlay on expanded album artwork")

        val spring = hig.section(column, "Liquid spring motion", "Tune how the pill expands and contracts. Android's reduced-motion setting still takes priority.")
        slider(spring, "Spring stiffness", Prefs.SPRING_STIFFNESS, 200f, 1200f, 500f)
        slider(spring, "Damping ratio", Prefs.SPRING_DAMPING, 40f, 120f, 72f, "%")

        val pop = hig.section(column, "Pop-ups", "How wide a pop-up opens and how big its text is. How long it stays open is under Behaviour → Preview time.")
        listOf("Narrow", "Standard", "Wide").forEachIndexed { i, label ->
            pop.add(hig.row(label, if (i == 1) "Default" else null, trailing = if (prefs.popupWidth == i) check() else null,
                onClick = { prefs.setInt(Prefs.POPUP_WIDTH, i); build(PAGE_LOOK) }).apply {
                contentDescription = "Pop-up width $label" + if (prefs.popupWidth == i) ", selected" else ""
            })
        }
        sw(pop, "Larger text in pop-ups", Prefs.POPUP_LARGE_TEXT, false)
        val fit = hig.section(column, "Invisible at rest",
            "With nothing running, the island shrinks to exactly your camera hole. Turn on Calibrate (the hole turns red), line it up with the sliders, then turn Calibrate off.")
        sw(fit, "Calibrate", Prefs.CALIBRATE, false, "Show the resting island in red")
        slider(fit, "Camera hole size", Prefs.HOLE_ADJUST, -20f, 30f, 0f, " px")
        slider(fit, "Move sideways", Prefs.OFFSET_X, -60f, 60f, 0f, " dp")
        slider(fit, "Move down", Prefs.OFFSET_Y, -20f, 40f, 0f, " dp")
        val r = hig.section(column)
        r.add(hig.action("Reset look and position", destructive = true) { prefs.resetLook(); build(PAGE_LOOK) })
    }


    /**
     * Inline demo player. It reads the real customization preferences but owns
     * only local demo state; no MediaController or transport controls are used.
     */
    private fun buildMusicPreview(): View {
        val density = a.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + 0.5f).toInt()
        data class DemoTrack(
            val title: String,
            val artist: String,
            val duration: Long,
            val lyrics: List<Pair<Long, String>>
        )
        val tracks = listOf(
            DemoTrack("Midnight Drive", "Neon Avenue", 214_000L, listOf(
                0L to "♪ The city lights are fading",
                28_000L to "♪ We keep moving through the night",
                56_000L to "♪ The skyline starts to glow",
                84_000L to "♪ And every road leads home"
            )),
            DemoTrack("Ocean Between Us", "The Satellites", 187_000L, listOf(
                0L to "♪ Waves are calling from afar",
                25_000L to "♪ We are closer than we know",
                51_000L to "♪ Across the blue we find our way"
            )),
            DemoTrack("Afterglow", "Paper Planets", 242_000L, listOf(
                0L to "♪ Leave a little light behind",
                32_000L to "♪ Watch the colours come alive",
                64_000L to "♪ We can start another day"
            ))
        )
        val coverPalettes = listOf(
            intArrayOf(0xFF403B83.toInt(), 0xFF9C477E.toInt(), 0xFFE39A58.toInt()),
            intArrayOf(0xFF075985.toInt(), 0xFF0F766E.toInt(), 0xFF9CC5A1.toInt()),
            intArrayOf(0xFF7C2D12.toInt(), 0xFFBE6B4B.toInt(), 0xFFF0C27B.toInt())
        )
        val coverGlyphs = listOf("♫", "≈", "✦")
        var trackIndex = 0
        var positionMs = 42_000L
        var playing = true
        fun durationMs() = tracks[trackIndex].duration
        fun format(ms: Long): String {
            val seconds = (ms.coerceAtLeast(0L) / 1000L)
            return "%d:%02d".format(seconds / 60, seconds % 60)
        }

        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFF17171B.toInt())
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), 0x334C4C55)
            }
        }
        val art = android.widget.FrameLayout(a).apply {
            clipToOutline = true
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
            }
        }
        val artBackdrop = View(a).apply {
            background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF403B83.toInt(), 0xFF9C477E.toInt(), 0xFFE39A58.toInt())
            ).apply { cornerRadius = dp(14).toFloat() }
        }
        art.addView(artBackdrop, android.widget.FrameLayout.LayoutParams(-1, -1))
        val artGlyph = android.widget.TextView(a).apply {
            text = "♫"
            textSize = 58f
            gravity = android.view.Gravity.CENTER
            setTextColor(0xEFFFFFFF.toInt())
            contentDescription = "Sample album artwork"
        }
        art.addView(artGlyph, android.widget.FrameLayout.LayoutParams(-1, -1))

        var wavePhase = 0f
        val ambientWave = object : View(a) {
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeWidth = dp(2).toFloat()
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                if (width <= 0 || height <= 0) return
                paint.color = 0xDFFFFFFF.toInt()
                for (row in 0..2) {
                    val base = height * (0.62f + row * 0.09f)
                    val amplitude = dp(4 + row * 2).toFloat()
                    val path = android.graphics.Path().apply { moveTo(0f, base) }
                    var x = 0f
                    while (x <= width) {
                        val angle = (x / width.toFloat() * Math.PI * 2.4 + wavePhase + row * 1.1).toFloat()
                        path.lineTo(x, base + kotlin.math.sin(angle) * amplitude)
                        x += dp(3).coerceAtLeast(1).toFloat()
                    }
                    paint.alpha = 160 - row * 35
                    canvas.drawPath(path, paint)
                }
            }
        }
        art.addView(ambientWave, android.widget.FrameLayout.LayoutParams(-1, -1))

        var equalizerPhase = 0f
        val equalizer = object : View(a) {
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xEFFFFFFF.toInt()
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeWidth = dp(4).toFloat()
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val count = 5
                val gap = dp(9).toFloat()
                val total = count * dp(4) + (count - 1) * gap
                val left = (width - total) / 2f
                val base = height - dp(18).toFloat()
                for (i in 0 until count) {
                    val wave = kotlin.math.abs(kotlin.math.sin(equalizerPhase + i * 0.85))
                    val barHeight = dp(8).toFloat() + dp(23).toFloat() * wave.toFloat()
                    val x = left + i * (dp(4) + gap) + dp(2).toFloat()
                    canvas.drawLine(x, base - barHeight, x, base, paint)
                }
            }
        }
        art.addView(equalizer, android.widget.FrameLayout.LayoutParams(-1, -1))

        val title = android.widget.TextView(a).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            gravity = android.view.Gravity.CENTER
        }
        val artist = android.widget.TextView(a).apply {
            textSize = 12f
            setTextColor(0xFFD7D7DC.toInt())
            maxLines = 1
            gravity = android.view.Gravity.CENTER
        }
        val coverAndTitle = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            addView(art, LinearLayout.LayoutParams(-1, dp(150)))
            addView(title, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })
            addView(artist, LinearLayout.LayoutParams(-1, -2))
        }

        val progress = object : View(a) {
            var fraction = 0f
                set(value) { field = value.coerceIn(0f, 1f); invalidate() }
            var wavy = true
            private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeWidth = dp(2).toFloat()
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val w = width.toFloat()
                if (w <= 0f) return
                val center = height / 2f
                paint.color = 0x66777780
                canvas.drawLine(0f, center, w, center, paint)
                val end = w * fraction
                paint.color = Color.WHITE
                val path = android.graphics.Path().apply { moveTo(0f, center) }
                var x = 0f
                while (x <= end) {
                    val offset = if (wavy) kotlin.math.sin(x / w * Math.PI * 8).toFloat() * dp(2) else 0f
                    path.lineTo(x, center + offset)
                    x += dp(2).coerceAtLeast(1).toFloat()
                }
                if (end > 0f && end < w) path.lineTo(end, center)
                canvas.drawPath(path, paint)
                canvas.drawCircle(end, center, dp(4).toFloat(), paint.apply { style = android.graphics.Paint.Style.FILL })
                paint.style = android.graphics.Paint.Style.STROKE
            }
        }.apply { contentDescription = "Seek through demo track" }
        val elapsed = android.widget.TextView(a).apply {
            textSize = 10f
            setTextColor(0xFFD7D7DC.toInt())
        }
        val remaining = android.widget.TextView(a).apply {
            textSize = 10f
            setTextColor(0xFFD7D7DC.toInt())
            gravity = android.view.Gravity.END
        }
        val times = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
            addView(remaining, LinearLayout.LayoutParams(0, -2, 1f))
        }
        val timeline = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            addView(progress, LinearLayout.LayoutParams(-1, dp(18)))
            addView(times, LinearLayout.LayoutParams(-1, -2))
        }
        var updateDemo: () -> Unit = {}

        val controls = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
        }
        fun makeControl(label: String, description: String, action: () -> Unit) =
            android.widget.TextView(a).apply {
                text = label
                textSize = if (label == "Ⅱ" || label == "▶") 23f else 19f
                setTextColor(Color.WHITE)
                gravity = android.view.Gravity.CENTER
                contentDescription = description
                background = androidx.core.content.ContextCompat.getDrawable(a, R.drawable.ripple_round)
                setOnClickListener { action() }
            }
        val previous = makeControl("⏮", "Previous demo track") {
            trackIndex = (trackIndex - 1 + tracks.size) % tracks.size
            positionMs = 0L
            updateDemo()
        }
        val play = makeControl("Ⅱ", "Toggle demo playback") {}
        val next = makeControl("⏭", "Next demo track") {
            trackIndex = (trackIndex + 1) % tracks.size
            positionMs = 0L
            updateDemo()
        }
        listOf(previous, play, next).forEachIndexed { index, view ->
            controls.addView(view, LinearLayout.LayoutParams(dp(if (index == 1) 52 else 44), dp(46)).apply {
                marginStart = dp(7)
                marginEnd = dp(7)
            })
        }

        val lyrics = android.widget.TextView(a).apply {
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            includeFontPadding = false
        }
        updateDemo = {
            val track = tracks[trackIndex]
            artBackdrop.background = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, coverPalettes[trackIndex]
            ).apply { cornerRadius = dp(14).toFloat() }
            artGlyph.text = coverGlyphs[trackIndex]
            title.text = track.title
            artist.text = track.artist
            progress.fraction = positionMs.toFloat() / durationMs().coerceAtLeast(1L)
            elapsed.text = format(positionMs)
            remaining.text = "-${format(durationMs() - positionMs)}"
            lyrics.text = track.lyrics.lastOrNull { it.first <= positionMs }?.second ?: track.lyrics.first().second
        }
        val layers = linkedMapOf(
            "COVER_AND_TITLE" to coverAndTitle,
            "SLIDER" to timeline,
            "CONTROLS" to controls,
            "LYRICS" to lyrics
        )
        progress.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_MOVE,
                android.view.MotionEvent.ACTION_UP -> {
                    if (view.width > 0) {
                        positionMs = (durationMs() * (event.x / view.width.toFloat()).coerceIn(0f, 1f)).toLong()
                        updateDemo()
                    }
                    true
                }
                else -> false
            }
        }

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val ticker = object : Runnable {
            override fun run() {
                if (!card.isAttachedToWindow) return
                if (playing) {
                    positionMs = if (positionMs + 500L >= durationMs()) 0L else positionMs + 500L
                    updateDemo()
                }
                handler.postDelayed(this, 500L)
            }
        }
        val spinAnimator = android.animation.ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 12_000L
            repeatCount = android.animation.ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { art.rotation = it.animatedValue as Float }
        }
        val waveAnimator = android.animation.ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 4_200L
            repeatCount = android.animation.ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                wavePhase = it.animatedValue as Float
                ambientWave.invalidate()
            }
        }
        val equalizerAnimator = android.animation.ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 850L
            repeatCount = android.animation.ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener {
                equalizerPhase = it.animatedValue as Float
                equalizer.invalidate()
            }
        }
        fun syncAnimator(animator: android.animation.ValueAnimator, enabled: Boolean) {
            if (enabled && card.isAttachedToWindow) {
                if (!animator.isStarted) animator.start()
            } else if (!enabled || !card.isAttachedToWindow) {
                animator.cancel()
            }
        }
        fun applyPreferences(changedKey: String? = null) {
            val alignment = when (prefs.mediaControlAlignment) {
                "START" -> android.view.Gravity.START
                "END" -> android.view.Gravity.END
                else -> android.view.Gravity.CENTER
            }
            title.gravity = alignment
            artist.gravity = alignment
            coverAndTitle.gravity = alignment
            controls.gravity = alignment
            controls.scaleX = prefs.mediaControlsScale
            controls.scaleY = prefs.mediaControlsScale
            lyrics.textSize = 12f * prefs.mediaLyricsScale
            lyrics.visibility = if (prefs.showMediaLyrics) View.VISIBLE else View.GONE
            progress.wavy = prefs.wavyProgressBar
            ambientWave.visibility = if (prefs.ambientAlbumWave) View.VISIBLE else View.GONE
            equalizer.visibility = if (prefs.mediaBlurEqualizer && playing) View.VISIBLE else View.GONE
            artBackdrop.setRenderEffect(
                if (android.os.Build.VERSION.SDK_INT >= 31 && (prefs.blurMediaArt || prefs.mediaBlurEqualizer))
                    android.graphics.RenderEffect.createBlurEffect(dp(10).toFloat(), dp(10).toFloat(), android.graphics.Shader.TileMode.CLAMP)
                else null
            )
            val artParams = art.layoutParams
            if (artParams != null && artParams.height != dp(if (prefs.fullCoverAlbumArt) 190 else 150)) {
                artParams.height = dp(if (prefs.fullCoverAlbumArt) 190 else 150)
                art.layoutParams = artParams
            }
            if (changedKey == null || changedKey == Prefs.MEDIA_LAYERS_ORDER) {
                card.removeAllViews()
                prefs.mediaLayersOrder.forEach { key ->
                    layers[key]?.let { layer ->
                        card.addView(layer, LinearLayout.LayoutParams(-1, -2).apply {
                            if (key != "SLIDER") topMargin = dp(9)
                        })
                    }
                }
            }
            syncAnimator(spinAnimator, prefs.spinningAlbumArt && playing)
            syncAnimator(waveAnimator, prefs.ambientAlbumWave)
            syncAnimator(equalizerAnimator, prefs.mediaBlurEqualizer && playing)
        }
        play.setOnClickListener {
            playing = !playing
            play.text = if (playing) "Ⅱ" else "▶"
            equalizer.visibility = if (prefs.mediaBlurEqualizer && playing) View.VISIBLE else View.GONE
            syncAnimator(spinAnimator, prefs.spinningAlbumArt && playing)
            syncAnimator(equalizerAnimator, prefs.mediaBlurEqualizer && playing)
        }
        val previewPreferenceKeys = setOf(
            Prefs.BLUR_MEDIA_ART, Prefs.FULL_COVER_ALBUM_ART, Prefs.MEDIA_BLUR_EQUALIZER,
            Prefs.AMBIENT_ALBUM_WAVE, Prefs.SPINNING_ALBUM_ART, Prefs.WAVY_PROGRESS_BAR,
            Prefs.SHOW_MEDIA_LYRICS, Prefs.MEDIA_CONTROL_ALIGNMENT, Prefs.MEDIA_LAYERS_ORDER,
            Prefs.MEDIA_CONTROLS_SCALE, Prefs.MEDIA_LYRICS_SCALE
        )
        val preferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key in previewPreferenceKeys) applyPreferences(key)
        }
        card.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                prefs.sp.registerOnSharedPreferenceChangeListener(preferenceListener)
                applyPreferences()
                handler.removeCallbacks(ticker)
                handler.postDelayed(ticker, 500L)
            }
            override fun onViewDetachedFromWindow(v: View) {
                prefs.sp.unregisterOnSharedPreferenceChangeListener(preferenceListener)
                handler.removeCallbacks(ticker)
                spinAnimator.cancel()
                art.rotation = 0f
                waveAnimator.cancel()
                equalizerAnimator.cancel()
            }
        })
        updateDemo()
        // Apply once before attachment; the attach callback also registers live updates.
        val initialAlignment = when (prefs.mediaControlAlignment) {
            "START" -> android.view.Gravity.START
            "END" -> android.view.Gravity.END
            else -> android.view.Gravity.CENTER
        }
        title.gravity = initialAlignment
        artist.gravity = initialAlignment
        return card
    }

    private fun check() = hig.text("✓", Hig.Style.HEADLINE, hig.blue)

    /** When nothing is running (2.4, GitHub issue #1): hidden, just the camera, or the info pill with two items you choose. */
    private fun idle() {
        val style = prefs.idleStyle
        val s = hig.section(column, "When idle", when (style) {
            com.ajit.dynamicisland.core.IdleInfo.Style.INFO -> "With nothing running, the island stays as a small pill showing what you choose on each side of the camera. Long-press it for your tools."
            com.ajit.dynamicisland.core.IdleInfo.Style.CAMERA -> "With nothing running, the island shrinks to exactly your camera hole, so it's invisible."
            com.ajit.dynamicisland.core.IdleInfo.Style.HIDDEN -> "With nothing running, the island is hidden. Long-press needs the pill, so tools open from the app."
        })
        com.ajit.dynamicisland.core.IdleInfo.Style.entries.reversed().forEach { st ->
            s.add(hig.row(st.label, trailing = if (st == style) check() else null, onClick = {
                prefs.setIdleStyle(st); build(PAGE_LOOK)
            }).apply { contentDescription = st.label + if (st == style) ", selected" else "" })
        }
        if (style == com.ajit.dynamicisland.core.IdleInfo.Style.INFO) {
            val items = hig.section(column, "Info pill")
            fun pick(left: Boolean) {
                val all = com.ajit.dynamicisland.core.IdleInfo.Item.entries
                val cur = if (left) prefs.idleLeft else prefs.idleRight
                MaterialAlertDialogBuilder(a).setTitle(if (left) "Left of the Camera" else "Right of the Camera")
                    .setSingleChoiceItems(all.map { it.label }.toTypedArray(), all.indexOf(cur)) { d, i -> prefs.setIdleItem(left, all[i]); d.dismiss(); build(PAGE_LOOK) }
                    .setNegativeButton("Cancel", null).show()
            }
            items.add(hig.nav("Left of the Camera", value = prefs.idleLeft.label) { pick(true) })
            items.add(hig.nav("Right of the Camera", value = prefs.idleRight.label) { pick(false) })
        }
    }

    // ---- What shows ----
    private fun shows() {
        val s = hig.section(column, "Show in the island")
        sw(s, "Messages and quick reply", Prefs.F_MESSAGES, true)
        sw(s, "Now playing", Prefs.F_MEDIA, true, "Any music or video app")
        sw(s, "Calls", Prefs.F_CALLS, true, "Phone, WhatsApp, Telegram…")
        sw(s, "Timers and stopwatches", Prefs.F_TIMERS, true)
        sw(s, "Navigation", Prefs.F_NAV, true)
        sw(s, "Downloads, deliveries, uploads", Prefs.F_PROGRESS, true)
        sw(s, "Live scores, rides, Live Updates", Prefs.F_LIVE, true)
        sw(s, "Payment confirmations", Prefs.F_PAYMENTS, true)
        sw(s, "Screen and voice recording", Prefs.F_RECORDING, true)
        sw(s, "Every other notification", Prefs.F_ALL, true)
        val sys = hig.section(column, "System")
        sw(sys, "Charging, silent, Bluetooth, flashlight", Prefs.F_SYSTEM, true)
        sw(sys, "Internet lost and back, hotspot, NFC", Prefs.CONNECTIVITY, true)
        sw(sys, "Camera and microphone in-use dots", Prefs.F_PRIVACY_DOTS, true)
        sw(sys, "Unlock animation", Prefs.UNLOCK_ANIM, true)
    }

    // ---- Behaviour ----
    private fun behaviour() {
        val s = hig.section(column, "Tap and expand")
        sw(s, "Tap to preview", Prefs.TAP_PREVIEW, true, "Tap again or Open to open the app")
        sw(s, "Pop open for new messages and calls", Prefs.PEEK, true)
        slider(s, "Preview time", Prefs.PEEK_SECONDS, 2f, 10f, 5f, " s")
        sw(s, "Haptic feedback", Prefs.HAPTICS, true)
        val h = hig.section(column, "Hide", "Accessibility: if Android's \"Time to take action\" is set longer, previews stay open at least that long.")
        sw(h, "Hide message text on the lock screen", Prefs.PRIVACY_LOCK, true)
        sw(h, "Hide an app's activity while it's open", Prefs.HIDE_FG_APP, true)
        sw(h, "Hide in landscape", Prefs.HIDE_LANDSCAPE, true)
        sw(h, "Hide in full-screen apps", Prefs.HIDE_FULLSCREEN, false, "Experimental")
    }

    // ---- Apps ----
    private fun apps() {
        val pkgs = prefs.seenApps().toList().map { it to NotificationParser.appLabel(a, it) }.sortedBy { it.second.lowercase() }
        if (pkgs.isEmpty()) { hig.note(column, "Apps appear here after they post their first notification."); return }
        val blocked = prefs.blockedApps().toMutableSet()
        val s = hig.section(column, "Allowed in the island", "Turn an app off to keep it out of the island. It still notifies as usual.")
        pkgs.forEach { (pkg, label) ->
            s.add(hig.row(label, leading = hig.iconView(NotificationParser.appIcon(a, pkg), 30),
                trailing = com.google.android.material.materialswitch.MaterialSwitch(a).apply {
                    isChecked = pkg !in blocked; contentDescription = label
                    setOnCheckedChangeListener { _, on -> if (on) blocked -= pkg else blocked += pkg; prefs.setBlocked(blocked) }
                }))
        }
    }

    // ---- Island tools ----
    private fun tools() {
        val ids = prefs.tools
        val perPage = prefs.toolsPerPage
        ToolLayout.pages(ids, perPage).forEachIndexed { p, pageIds ->
            val s = hig.section(column, "Page ${p + 1}", if (p == 0) "Long-press the empty island to open your tools; swipe sideways for more pages." else null)
            if (pageIds.isEmpty()) s.add(hig.row("No tools", titleColor = hig.secondary))
            pageIds.forEach { id ->
                val i = ids.indexOf(id)
                val (label, icon, tint) = toolLabelIcon(id)
                val btns = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
                fun btn(res: Int, desc: String, enabled: Boolean, f: () -> Unit) = btns.addView(ImageButton(a).apply {
                    setImageResource(res); contentDescription = "$desc $label"; isEnabled = enabled; alpha = if (enabled) 1f else 0.3f
                    setColorFilter(hig.blue); setBackgroundColor(0); setOnClickListener { f() }
                }, LinearLayout.LayoutParams(hig.dp(44), hig.dp(48)))
                btn(R.drawable.ic_up, "Move up", i > 0) { prefs.tools = ToolLayout.move(ids, i, i - 1); build(PAGE_TOOLS) }
                btn(R.drawable.ic_down, "Move down", i < ids.size - 1) { prefs.tools = ToolLayout.move(ids, i, i + 1); build(PAGE_TOOLS) }
                btn(R.drawable.ic_close, "Remove", true) { prefs.tools = ids - id; build(PAGE_TOOLS) }
                val lead = if (tint) hig.tile(iconRes(id), Hig.Tile.INDIGO) else hig.iconView(icon, 30)
                s.add(hig.row(label, leading = lead, trailing = btns))
            }
        }
        val add = hig.section(column)
        add.add(hig.action("Add tools…") { addToolDialog() })
        add.add(hig.action("Add an app…") { addAppDialog() })
        add.add(hig.action("Reset to default", destructive = true) { prefs.sp.edit().remove(Prefs.TOOLS).apply(); build(PAGE_TOOLS) })
        val per = hig.section(column)
        slider(per, "Tools per page", Prefs.TOOLS_PER_PAGE, 3f, 8f, 6f)
    }

    private fun iconRes(id: String) = ToolCatalog.def(id)?.icon ?: R.drawable.ic_apps

    private fun toolLabelIcon(id: String): Triple<String, android.graphics.drawable.Drawable?, Boolean> {
        if (id.startsWith(ModuleRegistry.TOOL_PREFIX)) {
            val t = ModuleRegistry.tool(id)
            return Triple(t?.label ?: "Module tool (not connected)", t?.icon, false)
        }
        return if (ToolCatalog.isApp(id)) {
            val pkg = ToolCatalog.appPackage(id)
            Triple(NotificationParser.appLabel(a, pkg), NotificationParser.appIcon(a, pkg), false)
        } else Triple(ToolCatalog.def(id)?.label ?: id, null, true)
    }

    private fun addToolDialog() {
        val current = prefs.tools.toSet()
        ModuleRegistry.start(a)
        val builtIn = ToolCatalog.builtIn.filter { it.id !in current }
            .map { it.id to "${it.label}  ·  ${it.category}" + if (it.need == ToolNeed.DND_ACCESS) " (asks for DND access)" else "" }
        val fromModules = ModuleRegistry.tools.value.filter { it.fullId !in current }
            .map { t -> t.fullId to "${t.label}  ·  ${NotificationParser.appLabel(a, t.pkg)}" }
        val available = builtIn + fromModules
        if (available.isEmpty()) { toast("All tools are already added"); return }
        val checked = BooleanArray(available.size)
        MaterialAlertDialogBuilder(a).setTitle("Add tools")
            .setMultiChoiceItems(available.map { it.second }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton("Add") { _, _ -> prefs.tools = prefs.tools + available.filterIndexed { i, _ -> checked[i] }.map { it.first }; build(PAGE_TOOLS) }
            .setNegativeButton("Cancel", null).show()
    }

    private fun addAppDialog() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = a.packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(a.packageManager).toString() }
            .filter { it.first != a.packageName }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
        MaterialAlertDialogBuilder(a).setTitle("Add an app")
            .setItems(apps.map { it.second }.toTypedArray()) { _, i -> prefs.tools = prefs.tools + (ToolCatalog.APP_PREFIX + apps[i].first); build(PAGE_TOOLS) }
            .setNegativeButton("Cancel", null).show()
    }

    // ---- Inbox ----
    private fun inbox() {
        val s = hig.section(column, footer = "Every notification is kept here, encrypted on your phone, until you clear it. Open it from the Island tab, by swiping down on the empty island, or with the Inbox tool.")
        sw(s, "Keep notifications in the Inbox", Prefs.INBOX_ENABLED, true)
        slider(s, "Keep for", Prefs.INBOX_DAYS, 1f, 30f, 7f, " days")
        val o = hig.section(column)
        o.add(hig.action("Open the Inbox") { a.startActivity(Intent(a, com.ajit.dynamicisland.InboxActivity::class.java)) })
    }

    // ---- Smart Inbox ----
    private fun smart() {
        val ai = com.ajit.dynamicisland.sdk.ai.AiClient
        val footer = when {
            !ai.isInstalled(a) -> "Install the AI Engine module to use these. Everything runs on your phone."
            !ai.isTrusted(a) -> "⚠ The installed AI Engine isn't signed by the same developer as this app, so Smart Inbox won't use it."
            else -> "Uses the AI Engine module on this phone. When a feature is on, the text of the notifications involved goes to that module only, never to the internet. One-time codes are masked first."
        }
        val s = hig.section(column, footer = footer)
        sw(s, "Catch me up", Prefs.SMART_DIGEST, false, "A summary of what's unread, in the Inbox and as an island tool")
        sw(s, "Suggest replies", Prefs.SMART_REPLIES, false, "✨ next to Reply in the island")
        if (!ai.isInstalled(a)) hig.section(column).add(hig.action("Get the AI Engine") {
            Setup.tryStart(a, Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/ajitpal/dynamic-island-android/releases/latest")))
        })
    }

    // ---- Duplicate pop-ups ----
    private fun popups() {
        val rec = hig.section(column, "Recommended",
            "Android doesn't let any app hide another app's pop-up banner. Turn off \"Pop-up\" (on Xiaomi/POCO \"Floating notifications\") for an app: it still notifies, and the island replaces the banner.")
        rec.add(hig.action("Turn off pop-ups for an app…") { popupSettingsDialog() })
        rec.add(hig.action("Copy ADB command for all apps") {
            a.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(
                android.content.ClipData.newPlainText("adb", "adb shell settings put global heads_up_notifications_enabled 0"))
            toast("Copied. Run it from a computer with USB debugging on. Use 1 instead of 0 to undo.")
        })
        val adv = hig.section(column, "Advanced",
            "For the apps you pick, the island takes the notification out of the shade, so it lives only in the island and the Inbox. Replies and Open still work. Calls and ongoing notifications are never moved.")
        adv.add(hig.action("Move notifications into the island…") { moveAppsDialog() })
    }

    private fun seenAppsSorted() = prefs.seenApps().toList().map { it to NotificationParser.appLabel(a, it) }.sortedBy { it.second.lowercase() }

    private fun popupSettingsDialog() {
        val apps = seenAppsSorted()
        if (apps.isEmpty()) { toast("No apps yet: wait for a few notifications to arrive"); return }
        MaterialAlertDialogBuilder(a).setTitle("Turn off pop-ups for…")
            .setItems(apps.map { it.second }.toTypedArray()) { _, i ->
                toast("Turn off \"Pop-up\" / \"Floating notifications\" on the next screen")
                Setup.tryStart(a, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, apps[i].first),
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${apps[i].first}")))
            }.setNegativeButton("Close", null).show()
    }

    private fun moveAppsDialog() {
        val apps = seenAppsSorted()
        if (apps.isEmpty()) { toast("No apps yet: wait for a few notifications to arrive"); return }
        val chosen = prefs.moveApps().toMutableSet()
        val checked = BooleanArray(apps.size) { apps[it].first in chosen }
        MaterialAlertDialogBuilder(a).setTitle("Move into the island")
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), checked) { _, i, on -> if (on) chosen += apps[i].first else chosen -= apps[i].first }
            .setPositiveButton("Save") { _, _ -> prefs.setMoveApps(chosen) }
            .setNegativeButton("Cancel", null).show()
    }

    // ---- Gestures ----
    private fun gestures() {
        val s = hig.section(column, "On an activity")
        listOf("Tap" to "Preview it (or open the app, see Behaviour)", "Long-press or swipe down" to "Expand, music controls",
            "Swipe up or sideways" to "Shrink back to the pill", "Tap the side bubble" to "Switch between two activities")
            .forEach { (g, d) -> s.add(hig.row(g, d)) }
        val e = hig.section(column, "On the empty island")
        listOf("Long-press" to "Your tools (swipe sideways for more pages)", "Swipe down" to "Inbox",
            "Long-press a module tool" to "Shortcuts and options for that module", "Tap" to "Bring back shrunk activities")
            .forEach { (g, d) -> e.add(hig.row(g, d)) }
    }

    // ---- Hardware keys ----
    private fun hardwareKeys() {
        val enabled = prefs.sp.getBoolean(Prefs.HARDWARE_KEYS_ENABLED, false)
        val keyCode = prefs.sp.getInt(Prefs.HARDWARE_KEYS_CODE, android.view.KeyEvent.KEYCODE_UNKNOWN)
        val action = prefs.sp.getString(Prefs.HARDWARE_KEYS_ACTION, IslandAccessibilityService.ACTION_TOGGLE_ISLAND)
            ?: IslandAccessibilityService.ACTION_TOGGLE_ISLAND
        val keyName = when (keyCode) {
            android.view.KeyEvent.KEYCODE_VOLUME_UP -> "Volume up"
            android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> "Volume down"
            else -> "Not selected"
        }
        val actionName = when (action) {
            IslandAccessibilityService.ACTION_OPEN_APP -> "Open Dynamic Island"
            else -> "Toggle Dynamic Island"
        }
        val info = hig.section(column, "Hardware key remapping",
            "Optional accessibility feature. It is off by default and only handles the one volume key you select. Other keys pass through. Dynamic Island does not read screen content.")
        info.add(hig.toggle("Enable hardware key remapping", enabled,
            "You must also enable Dynamic Island in Android's Accessibility settings.") {
            prefs.set(Prefs.HARDWARE_KEYS_ENABLED, it)
            build(PAGE_HARDWARE_KEYS)
        })
        val mapping = hig.section(column, "Mapping", "Volume-key remapping can interfere with normal volume adjustment. Choose deliberately; the default is disabled.")
        mapping.add(hig.nav("Hardware key", value = keyName) {
            val labels = arrayOf("Volume up", "Volume down")
            val codes = intArrayOf(android.view.KeyEvent.KEYCODE_VOLUME_UP, android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
            MaterialAlertDialogBuilder(a).setTitle("Choose a key")
                .setSingleChoiceItems(labels, codes.indexOf(keyCode).coerceAtLeast(-1)) { dialog, which ->
                    prefs.sp.edit().putInt(Prefs.HARDWARE_KEYS_CODE, codes[which]).apply()
                    dialog.dismiss()
                    build(PAGE_HARDWARE_KEYS)
                }.setNegativeButton("Cancel", null).show()
        })
        mapping.add(hig.nav("Action", value = actionName) {
            val labels = arrayOf("Toggle Dynamic Island", "Open Dynamic Island")
            val values = arrayOf(IslandAccessibilityService.ACTION_TOGGLE_ISLAND, IslandAccessibilityService.ACTION_OPEN_APP)
            val selected = values.indexOf(action).coerceAtLeast(0)
            MaterialAlertDialogBuilder(a).setTitle("Choose an action")
                .setSingleChoiceItems(labels, selected) { dialog, which ->
                    prefs.sp.edit().putString(Prefs.HARDWARE_KEYS_ACTION, values[which]).apply()
                    dialog.dismiss()
                    build(PAGE_HARDWARE_KEYS)
                }.setNegativeButton("Cancel", null).show()
        })
        val setup = hig.section(column, "Android permission",
            "Android requires you to enable the accessibility service yourself. This app cannot enable it for you. The service keeps screen-content access disabled. Some manufacturers may restrict key delivery.")
        setup.add(hig.action("Open Accessibility Settings") {
            runCatching { a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                .onFailure { toast("Couldn't open Accessibility Settings") }
        })
    }

    // ---- Diagnostics ----
    private fun diagnostics() {
        val acts = IslandRepository.activities.value.values
        val d = IslandDebug
        val rows = listOf(
            "Accessibility running" to IslandAccessibilityService.running.toString(),
            "Listener connected" to IslandNotificationListener.connected.toString(),
            "Overlay attached" to d.overlayAttached.toString(),
            "Island mode" to d.mode, "Hidden because" to d.hiddenReason,
            "Status bar (overlay)" to d.statusBarReported.toString(), "Foreground app" to d.foreground,
            "Last peek" to d.lastPeek, "Last notification" to d.lastNotification, "Geometry" to d.geometry,
            "Modules" to ModuleRegistry.summary(),
            "Activities (${acts.size})" to acts.joinToString { it.kind.name + ":" + it.title }.ifEmpty { "none" },
            "Phone" to "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}",
        )
        val s = hig.section(column, footer = "If something doesn't appear, take a screenshot of this page and attach it to a GitHub issue.")
        rows.forEach { (k, v) -> s.add(hig.row(k, v.toString())) }
        val c = hig.section(column)
        c.add(hig.action("Copy all") {
            a.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(
                android.content.ClipData.newPlainText("diagnostics", rows.joinToString("\n") { "${it.first}: ${it.second}" }))
            toast("Copied")
        })
        c.add(hig.action("Refresh") { build(PAGE_DIAGNOSTICS) })
    }

    companion object {
        const val PAGE_LOOK = "look"; const val PAGE_SHOWS = "shows"; const val PAGE_BEHAVIOUR = "behaviour"; const val PAGE_APPS = "apps"
        const val PAGE_TOOLS = "tools"; const val PAGE_INBOX = "inbox"; const val PAGE_SMART = "smart"; const val PAGE_POPUPS = "popups"
        const val PAGE_GESTURES = "gestures"; const val PAGE_DIAGNOSTICS = "diagnostics"; const val PAGE_HARDWARE_KEYS = "hardware_keys"
        val TITLES = mapOf(PAGE_LOOK to "Look and fit", PAGE_SHOWS to "What shows", PAGE_BEHAVIOUR to "Behaviour", PAGE_APPS to "Apps",
            PAGE_TOOLS to "Island tools", PAGE_INBOX to "Inbox", PAGE_SMART to "Smart Inbox", PAGE_POPUPS to "Duplicate pop-ups",
            PAGE_GESTURES to "Gestures", PAGE_DIAGNOSTICS to "Diagnostics", PAGE_HARDWARE_KEYS to "Hardware keys")
    }
}
