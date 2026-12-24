package com.ajit.dynamicisland.core

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {
    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("island", Context.MODE_PRIVATE)

    private fun b(key: String, def: Boolean) = sp.getBoolean(key, def)
    fun set(key: String, value: Boolean) = sp.edit().putBoolean(key, value).apply()
    fun setInt(key: String, value: Int) = sp.edit().putInt(key, value).apply()

    // Features
    val fMessages get() = b(F_MESSAGES, true)
    val fMedia get() = b(F_MEDIA, true)
    val fCalls get() = b(F_CALLS, true)
    val fTimers get() = b(F_TIMERS, true)
    val fNav get() = b(F_NAV, true)
    val fProgress get() = b(F_PROGRESS, true)
    val fSystem get() = b(F_SYSTEM, true)
    val fPrivacyDots get() = b(F_PRIVACY_DOTS, true)
    val fAll get() = b(F_ALL, true)
    val fLive get() = b(F_LIVE, true)
    val fPayments get() = b(F_PAYMENTS, true)
    val fRecording get() = b(F_RECORDING, true)

    // Behaviour
    val showIdle get() = b(SHOW_IDLE, true)
    /** When nothing runs: hidden, just the camera hole, or the info pill (2.4). */
    val idleStyle: IdleInfo.Style get() = when {
        !showIdle -> IdleInfo.Style.HIDDEN
        sp.getString(IDLE_STYLE, null) == IdleInfo.Style.INFO.name -> IdleInfo.Style.INFO
        else -> IdleInfo.Style.CAMERA
    }
    fun setIdleStyle(s: IdleInfo.Style) = sp.edit().putBoolean(SHOW_IDLE, s != IdleInfo.Style.HIDDEN)
        .putString(IDLE_STYLE, if (s == IdleInfo.Style.INFO) s.name else IdleInfo.Style.CAMERA.name).apply()
    val idleLeft get() = item(IDLE_LEFT, IdleInfo.Item.TIME)
    val idleRight get() = item(IDLE_RIGHT, IdleInfo.Item.BATTERY)
    private fun item(key: String, def: IdleInfo.Item) = runCatching { IdleInfo.Item.valueOf(sp.getString(key, def.name)!!) }.getOrDefault(def)
    fun setIdleItem(left: Boolean, item: IdleInfo.Item) = sp.edit().putString(if (left) IDLE_LEFT else IDLE_RIGHT, item.name).apply()

    /** Pop-up (expanded island) width: 0 narrow, 1 standard, 2 wide. */
    val popupWidth get() = sp.getInt(POPUP_WIDTH, 1).coerceIn(0, 2)
    val popupLargeText get() = b(POPUP_LARGE_TEXT, false)
    val peek get() = b(PEEK, true)
    /** Tap the compact island to preview the full notification instead of opening the app. */
    val tapPreview get() = b(TAP_PREVIEW, true)
    val unlockAnim get() = b(UNLOCK_ANIM, true)
    val connectivity get() = b(CONNECTIVITY, true)
    val haptics get() = b(HAPTICS, true)
    val privacyLock get() = b(PRIVACY_LOCK, true)
    val hideLandscape get() = b(HIDE_LANDSCAPE, true)
    val hideFullscreen get() = b(HIDE_FULLSCREEN, false)
    val hideForegroundApp get() = b(HIDE_FG_APP, true)

    // Geometry (dp offsets / percent scale) and timing
    val offsetX get() = sp.getInt(OFFSET_X, 0)
    val offsetY get() = sp.getInt(OFFSET_Y, 0)
    val widthScale get() = sp.getInt(WIDTH_SCALE, 100) / 100f
    val heightScale get() = sp.getInt(HEIGHT_SCALE, 100) / 100f
    /** 0 = square corners, 100 = full pill. */
    val roundness get() = sp.getInt(ROUNDNESS, 100) / 100f
    val islandColor get() = sp.getInt(ISLAND_COLOR, 0xFF000000.toInt())
    /** 20..100 % opacity of the island background (content stays fully visible). */
    val opacity get() = sp.getInt(OPACITY, 100) / 100f
    val outline get() = b(OUTLINE, false)
    val theme get() = sp.getString(THEME, "black")
    /** Fine-tune the resting island to the exact camera hole (px, can be negative). */
    val holeAdjust get() = sp.getInt(HOLE_ADJUST, 0)
    val calibrate get() = b(CALIBRATE, false)
    /** 50..200 % animation speed. */
    val animSpeed get() = sp.getInt(ANIM_SPEED, 100) / 100f
    val edgeLighting get() = b(EDGE_LIGHTING, false)
    val edgeColorMode get() = sp.getString(EDGE_COLOR_MODE, "app") ?: "app"
    val edgeCustomColor get() = sp.getInt(EDGE_CUSTOM_COLOR, 0xFF0A84FF.toInt())
    val edgeDuration get() = sp.getInt(EDGE_DURATION, 4).coerceIn(1, 10)
    val blurMediaArt get() = b(BLUR_MEDIA_ART, false)
    val fullCoverAlbumArt get() = b(FULL_COVER_ALBUM_ART, false)
    val mediaBlurEqualizer get() = b(MEDIA_BLUR_EQUALIZER, false)
    val ambientAlbumWave get() = b(AMBIENT_ALBUM_WAVE, false)
    val mediaWaveAnimation get() = b(MEDIA_WAVE_ANIMATION, true)
    val spinningAlbumArt get() = b(SPINNING_ALBUM_ART, false)
    val wavyProgressBar get() = b(WAVY_PROGRESS_BAR, true)
    val showMediaLyrics get() = b(SHOW_MEDIA_LYRICS, true)
    val onlineLyrics get() = b(ONLINE_LYRICS, false)
    val mediaControlAlignment get() = sp.getString(MEDIA_CONTROL_ALIGNMENT, "CENTER") ?: "CENTER"
    val mediaLayersOrder get() = (sp.getString(MEDIA_LAYERS_ORDER, "COVER_AND_TITLE,SLIDER,CONTROLS,LYRICS") ?: "COVER_AND_TITLE,SLIDER,CONTROLS,LYRICS")
        .split(',').filter { it in setOf("COVER_AND_TITLE", "SLIDER", "CONTROLS", "LYRICS") }.distinct()
        .let { order -> order + listOf("COVER_AND_TITLE", "SLIDER", "CONTROLS", "LYRICS").filterNot { it in order } }
    val mediaControlsScale get() = sp.getInt(MEDIA_CONTROLS_SCALE, 100).coerceIn(70, 130) / 100f
    val mediaLyricsScale get() = sp.getInt(MEDIA_LYRICS_SCALE, 100).coerceIn(70, 150) / 100f
    val springStiffness get() = sp.getInt(SPRING_STIFFNESS, 500).coerceIn(200, 1200)
    val springDampingRatio get() = sp.getInt(SPRING_DAMPING, 72).coerceIn(40, 120) / 100f

    // Per-app control
    fun seenApps(): Set<String> = sp.getStringSet(SEEN_APPS, emptySet()) ?: emptySet()
    fun blockedApps(): Set<String> = sp.getStringSet(BLOCKED_APPS, emptySet()) ?: emptySet()
    fun isBlocked(pkg: String) = pkg in blockedApps()
    fun markSeen(pkg: String) { val s = seenApps(); if (pkg !in s) sp.edit().putStringSet(SEEN_APPS, s + pkg).apply() }
    fun setBlocked(pkgs: Set<String>) = sp.edit().putStringSet(BLOCKED_APPS, pkgs).apply()

    fun resetLook() = sp.edit().remove(WIDTH_SCALE).remove(HEIGHT_SCALE).remove(ROUNDNESS)
        .remove(ISLAND_COLOR).remove(THEME).remove(HOLE_ADJUST).remove(ANIM_SPEED).remove(OPACITY).remove(OUTLINE).remove(OFFSET_X).remove(OFFSET_Y)
        .remove(EDGE_LIGHTING).remove(EDGE_COLOR_MODE).remove(EDGE_CUSTOM_COLOR).remove(EDGE_DURATION)
        .remove(BLUR_MEDIA_ART).remove(FULL_COVER_ALBUM_ART).remove(MEDIA_BLUR_EQUALIZER).remove(AMBIENT_ALBUM_WAVE)
        .remove(MEDIA_WAVE_ANIMATION).remove(SPINNING_ALBUM_ART).remove(WAVY_PROGRESS_BAR)
        .remove(SHOW_MEDIA_LYRICS).remove(ONLINE_LYRICS).remove(MEDIA_CONTROL_ALIGNMENT)
        .remove(MEDIA_LAYERS_ORDER).remove(MEDIA_CONTROLS_SCALE).remove(MEDIA_LYRICS_SCALE)
        .remove(SPRING_STIFFNESS).remove(SPRING_DAMPING).apply()
    val peekSeconds get() = sp.getInt(PEEK_SECONDS, 5)

    // Island tools
    var tools: List<String>
        get() = com.ajit.dynamicisland.core.tools.ToolLayout.parse(sp.getString(TOOLS, null))
        set(v) = sp.edit().putString(TOOLS, com.ajit.dynamicisland.core.tools.ToolLayout.join(v)).apply()
    val toolsPerPage get() = sp.getInt(TOOLS_PER_PAGE, 6)

    /** The master switch: false hides the island (the Inbox keeps working). */
    val islandOn get() = b(ISLAND_ON, true)

    // Notification inbox
    val inboxEnabled get() = b(INBOX_ENABLED, true)
    val inboxDays get() = sp.getInt(INBOX_DAYS, 7).coerceIn(1, 90)

    // Smart Inbox (optional, uses the on-device AI Engine module)
    val smartDigest get() = b(SMART_DIGEST, false)
    val smartReplies get() = b(SMART_REPLIES, false)

    // Pop-up duplicates: apps whose notifications are moved out of the shade into the island
    fun moveApps(): Set<String> = sp.getStringSet(MOVE_APPS, emptySet()) ?: emptySet()
    fun setMoveApps(pkgs: Set<String>) = sp.edit().putStringSet(MOVE_APPS, pkgs).apply()

    // Modules
    fun approvedModules(): Set<String> = sp.getStringSet(APPROVED_MODULES, emptySet()) ?: emptySet()
    fun setApprovedModules(pkgs: Set<String>) = sp.edit().putStringSet(APPROVED_MODULES, pkgs).apply()
    val modulesDevMode get() = b(MODULES_DEV_MODE, false)
    /** New modules from the same developer as this app are switched on and their tools added. */
    val modulesAuto get() = b(MODULES_AUTO, true)
    /** Modules / module tools the island has already offered once (so removing one is respected). */
    fun seenModules(): Set<String> = sp.getStringSet(SEEN_MODULES, emptySet()) ?: emptySet()
    fun setSeenModules(v: Set<String>) = sp.edit().putStringSet(SEEN_MODULES, v).apply()
    fun seenModuleTools(): Set<String> = sp.getStringSet(SEEN_MODULE_TOOLS, emptySet()) ?: emptySet()
    fun setSeenModuleTools(v: Set<String>) = sp.edit().putStringSet(SEEN_MODULE_TOOLS, v).apply()

    var note: String
        get() = sp.getString(NOTE, "") ?: ""
        set(v) = sp.edit().putString(NOTE, v).apply()

    fun kindEnabled(k: Kind) = when (k) {
        Kind.CALL -> fCalls
        Kind.MEDIA -> fMedia
        Kind.MESSAGE -> fMessages
        Kind.TIMER -> fTimers
        Kind.NAVIGATION -> fNav
        Kind.PROGRESS -> fProgress
        Kind.SYSTEM, Kind.TOOL -> fSystem
        Kind.NOTE -> true
        Kind.GENERIC -> fAll
        Kind.LIVE -> fLive
    }

    companion object {
        const val F_MESSAGES = "f_messages"
        const val F_MEDIA = "f_media"
        const val F_CALLS = "f_calls"
        const val F_TIMERS = "f_timers"
        const val F_NAV = "f_nav"
        const val F_PROGRESS = "f_progress"
        const val F_SYSTEM = "f_system"
        const val F_PRIVACY_DOTS = "f_privacy_dots"
        const val F_ALL = "f_all"
        const val F_LIVE = "f_live"
        const val F_PAYMENTS = "f_payments"
        const val F_RECORDING = "f_recording"
        const val SHOW_IDLE = "show_idle"
        const val IDLE_STYLE = "idle_style"
        const val IDLE_LEFT = "idle_left"
        const val IDLE_RIGHT = "idle_right"
        const val POPUP_WIDTH = "popup_width"
        const val POPUP_LARGE_TEXT = "popup_large_text"
        const val PEEK = "peek"
        const val TAP_PREVIEW = "tap_preview"
        const val UNLOCK_ANIM = "unlock_anim"
        const val CONNECTIVITY = "connectivity"
        const val HAPTICS = "haptics"
        const val PRIVACY_LOCK = "privacy_lock"
        const val HIDE_LANDSCAPE = "hide_landscape"
        const val HIDE_FULLSCREEN = "hide_fullscreen"
        const val HIDE_FG_APP = "hide_fg_app"
        const val OFFSET_X = "offset_x"
        const val OFFSET_Y = "offset_y"
        const val WIDTH_SCALE = "width_scale"
        const val HEIGHT_SCALE = "height_scale"
        const val ROUNDNESS = "roundness"
        const val ISLAND_COLOR = "island_color"
        const val OPACITY = "opacity"
        const val OUTLINE = "outline"
        const val THEME = "theme"
        const val HOLE_ADJUST = "hole_adjust"
        const val CALIBRATE = "calibrate"
        const val ANIM_SPEED = "anim_speed"
        const val EDGE_LIGHTING = "edge_lighting"
        const val EDGE_COLOR_MODE = "edge_color_mode"
        const val EDGE_CUSTOM_COLOR = "edge_custom_color"
        const val EDGE_DURATION = "edge_duration"
        const val BLUR_MEDIA_ART = "blur_media_art"
        const val FULL_COVER_ALBUM_ART = "full_cover_album_art"
        const val MEDIA_BLUR_EQUALIZER = "media_blur_equalizer"
        const val AMBIENT_ALBUM_WAVE = "ambient_album_wave"
        const val MEDIA_WAVE_ANIMATION = "media_wave_animation"
        const val SPINNING_ALBUM_ART = "spinning_album_art"
        const val WAVY_PROGRESS_BAR = "wavy_progress_bar"
        const val SHOW_MEDIA_LYRICS = "show_media_lyrics"
        const val ONLINE_LYRICS = "online_lyrics"
        const val MEDIA_CONTROL_ALIGNMENT = "media_control_alignment"
        const val MEDIA_LAYERS_ORDER = "media_layers_order"
        const val MEDIA_CONTROLS_SCALE = "media_controls_scale"
        const val MEDIA_LYRICS_SCALE = "media_lyrics_scale"
        const val SPRING_STIFFNESS = "spring_stiffness"
        const val SPRING_DAMPING = "spring_damping"
        const val SEEN_APPS = "seen_apps"
        const val BLOCKED_APPS = "blocked_apps"
        const val PEEK_SECONDS = "peek_seconds"
        const val NOTE = "note"
        const val TOOLS = "tools"
        const val TOOLS_PER_PAGE = "tools_per_page"
        const val INBOX_ENABLED = "inbox_enabled"
        const val ISLAND_ON = "island_on"
        const val HARDWARE_KEYS_ENABLED = "hardware_keys_enabled"
        const val HARDWARE_KEYS_CODE = "hardware_keys_code"
        const val HARDWARE_KEYS_ACTION = "hardware_keys_action"
        const val INBOX_DAYS = "inbox_days"
        const val SMART_DIGEST = "smart_digest"
        const val SMART_REPLIES = "smart_replies"
        const val MOVE_APPS = "move_apps"
        const val APPROVED_MODULES = "approved_modules"
        const val MODULES_DEV_MODE = "modules_dev_mode"
        const val MODULES_AUTO = "modules_auto"
        const val SEEN_MODULES = "seen_modules"
        const val SEEN_MODULE_TOOLS = "seen_module_tools"
    }
}
