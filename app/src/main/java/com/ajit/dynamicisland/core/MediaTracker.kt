package com.ajit.dynamicisland.core

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import java.util.Objects

/**
 * Watches every active MediaSession (Spotify, YouTube Music, JioSaavn, podcasts, video apps)
 * and publishes the one that's playing as the "now playing" activity.
 * Requires notification-listener access (that's what lets us read other apps' sessions).
 *
 * All controller-map and listener operations are serialized on the main thread. Each start
 * receives a generation so callbacks queued by an earlier registration cannot publish after
 * stop(), including when the tracker is subsequently started again.
 */
class MediaTracker(
    private val ctx: Context,
    private val component: ComponentName,
    private val prefs: Prefs,
) {
    companion object { const val ID = "media" }

    private val msm = ctx.getSystemService(MediaSessionManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val lifecycle = MediaTrackerLifecycleGate()
    private val controllers = LinkedHashMap<MediaSession.Token, Pair<MediaController, MediaController.Callback>>()
    private var lastPlaying: MediaSession.Token? = null
    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null

    /** Safe to call from any thread; lifecycle work is serialized on the main looper. */
    fun start() = onMain {
        val manager = msm ?: return@onMain
        val generation = lifecycle.start() ?: return@onMain
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
            if (lifecycle.isActive(generation)) update(sessions.orEmpty(), generation)
        }
        sessionsListener = listener

        try {
            manager.addOnActiveSessionsChangedListener(listener, component, handler)
            update(manager.getActiveSessions(component).orEmpty(), generation)
        } catch (_: SecurityException) {
            // Notification-listener access may be revoked between service connection and registration.
            lifecycle.stop()
            sessionsListener = null
            runCatching { manager.removeOnActiveSessionsChangedListener(listener) }
            clearControllers()
            lastPlaying = null
            IslandRepository.remove(ID)
        }
    }

    /** Invalidates the generation before unregistering so already-queued callbacks become no-ops. */
    fun stop() = onMain {
        lifecycle.stop()
        val listener = sessionsListener
        sessionsListener = null
        if (listener != null) {
            runCatching { msm?.removeOnActiveSessionsChangedListener(listener) }
        }
        clearControllers()
        lastPlaying = null
        IslandRepository.remove(ID)
    }

    private fun onMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) action() else handler.post { action() }
    }

    private fun clearControllers() {
        val old = controllers.values.toList()
        controllers.clear()
        old.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }
    }

    private fun update(list: List<MediaController>, generation: Long) {
        if (!lifecycle.isActive(generation)) return

        val snapshot = list.toList()
        val tokens = snapshot.mapTo(HashSet()) { it.sessionToken }
        controllers.keys.filter { it !in tokens }.toList().forEach { token ->
            controllers.remove(token)?.let { (controller, callback) ->
                runCatching { controller.unregisterCallback(callback) }
            }
        }
        if (lastPlaying?.let { it !in tokens } == true) lastPlaying = null

        snapshot.forEach { controller ->
            val token = controller.sessionToken
            if (!controllers.containsKey(token)) {
                val callback = object : MediaController.Callback() {
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        if (lifecycle.isActive(generation)) publish(generation)
                    }

                    override fun onMetadataChanged(metadata: MediaMetadata?) {
                        if (lifecycle.isActive(generation)) publish(generation)
                    }

                    override fun onSessionDestroyed() {
                        handler.post {
                            if (!lifecycle.isActive(generation)) return@post
                            val current = controllers[token]
                            // A stale callback must not remove a newer controller reusing this token.
                            if (current?.first !== controller) return@post
                            controllers.remove(token)?.let { (oldController, oldCallback) ->
                                runCatching { oldController.unregisterCallback(oldCallback) }
                            }
                            if (lastPlaying == token) lastPlaying = null
                            publish(generation)
                        }
                    }
                }
                try {
                    controller.registerCallback(callback, handler)
                    controllers[token] = controller to callback
                } catch (_: RuntimeException) {
                    // A session can be destroyed while the active-session snapshot is being processed.
                }
            }
        }
        publish(generation)
    }

    private fun publish(generation: Long) {
        if (!lifecycle.isActive(generation)) return

        val all = controllers.values.map { it.first }
        val playing = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        if (playing != null) lastPlaying = playing.sessionToken
        val controller = playing ?: all.firstOrNull { it.sessionToken == lastPlaying }
        val meta = controller?.metadata
        if (controller == null || meta == null || !prefs.fMedia) {
            IslandRepository.remove(ID)
            return
        }
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        if (title.isNullOrBlank()) {
            IslandRepository.remove(ID)
            return
        }
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        val art = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val isPlaying = playing != null
        val pkg = controller.packageName
        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val lyrics = LyricsManager.load(
            title = title,
            artist = artist,
            durationMs = duration,
            embeddedLrc = meta.getString("android.media.metadata.LYRICS"),
            allowOnline = prefs.onlineLyrics && prefs.showMediaLyrics,
            onLoaded = { handler.post { publish(generation) } },
        )
        if (!lifecycle.isActive(generation)) return

        IslandRepository.upsert(
            IslandActivity(
                id = ID, kind = Kind.MEDIA, packageName = pkg, title = title, text = artist,
                icon = NotificationParser.appIcon(ctx, pkg), image = art,
                accent = Colors.vivid(art) ?: Colors.PINK,
                isPlaying = isPlaying, media = controller, lyrics = lyrics,
                contentIntent = controller.sessionActivity,
                appLabel = NotificationParser.appLabel(ctx, pkg),
                // Paused media lingers for a minute (like iOS), then disappears.
                expiresAt = if (isPlaying) 0L else System.currentTimeMillis() + 60_000,
                priority = if (isPlaying) Kind.MEDIA.basePriority else 15,
                contentHash = Objects.hash(title, artist, isPlaying, pkg, lyrics.size),
            )
        )
    }
}
