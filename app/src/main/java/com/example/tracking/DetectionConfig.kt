package com.example.tracking

/**
 * Single centralized configuration file for Instagram Reels and YouTube Shorts detection.
 *
 * When Instagram or YouTube updates its internal UI layout or view resource IDs, update ONLY
 * this file (you can inspect live structural view IDs using Settings -> Debug Screen).
 *
 * Privacy contract: EyeD inspects ONLY package names, class names, and structural resource IDs.
 * It NEVER reads, stores, or logs messages, captions, usernames, or typed text.
 */
object DetectionConfig {

    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    val TARGET_PACKAGES: Set<String> = setOf(
        INSTAGRAM_PACKAGE,
        YOUTUBE_PACKAGE
    )

    /** Gaps shorter than 10 seconds between leaving and returning merge into the same session. */
    const val SESSION_MERGE_GAP_MS: Long = 10_000L

    /** Ignore micro-sessions under 1 second (e.g., accidental tab flash). */
    const val MIN_VALID_SESSION_MS: Long = 1_000L

    /** Minimum time between two counted swipes to avoid double-counting one gesture. */
    const val SWIPE_DEBOUNCE_MS: Long = 450L

    /** Minimum window-content event debounce interval to keep CPU and battery usage minimal. */
    const val CONTENT_EVENT_DEBOUNCE_MS: Long = 220L

    /** Maximum number of structural view IDs shown in the in-memory debug screen. */
    const val MAX_DEBUG_VIEW_IDS: Int = 80

    /**
     * Instagram Reels detection rules.
     * Multiple known IDs across recent Instagram versions are listed so minor updates keep working.
     */
    object Reels {
        /** Resource IDs unique to the active Reels vertical video player. */
        val PLAYER_VIEW_IDS: Set<String> = setOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_viewer_video_layout",
            "com.instagram.android:id/clips_video_container",
            "com.instagram.android:id/clips_swipe_refresh_container",
            "com.instagram.android:id/clips_viewer_root_container",
            "com.instagram.android:id/clips_ufi_component",
            "com.instagram.android:id/clips_media_info_container",
            "com.instagram.android:id/reel_viewer_root"
        )

        /** Resource ID substrings used as a resilient secondary check when exact IDs shift. */
        val PLAYER_ID_SUBSTRINGS: Set<String> = setOf(
            "clips_viewer_view_pager",
            "clips_video_container",
            "clips_viewer_video_layout",
            "clips_viewer_root",
            "clips_ufi"
        )

        /**
         * View IDs that indicate a NON-Reels surface (Home feed, DMs/chat, Search/Explore, Profile).
         * If any of these are visible without a Reels player pager, tracking stops immediately.
         */
        val EXCLUDED_SURFACE_VIEW_IDS: Set<String> = setOf(
            "com.instagram.android:id/direct_thread_recycler_view",
            "com.instagram.android:id/row_thread_composer_edittext",
            "com.instagram.android:id/direct_inbox_recycler_view",
            "com.instagram.android:id/search_tab_bar_layout",
            "com.instagram.android:id/action_bar_search_edit_text",
            "com.instagram.android:id/explore_grid_recycler_view",
            "com.instagram.android:id/feed_timeline_recycler_view",
            "com.instagram.android:id/layout_comment_thread_edittext",
            "com.instagram.android:id/profile_header_container",
            "com.instagram.android:id/story_tray_recycler_view"
        )

        /** Activity / fragment class name hints for the dedicated Reels viewer. */
        val PLAYER_CLASS_HINTS: Set<String> = setOf(
            "ClipsViewerActivity",
            "ClipsViewerFragment",
            "ReelsViewer"
        )

        /** Scrollable pager view IDs where scroll events map 1:1 to swiping to a new Reel. */
        val SWIPE_CONTAINER_IDS: Set<String> = setOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_swipe_refresh_container"
        )

        /** Substrings identifying a scrollable Reels pager if IDs change slightly. */
        val SWIPE_CONTAINER_SUBSTRINGS: Set<String> = setOf(
            "clips_viewer_view_pager",
            "clips_viewer_pager"
        )

        const val RULES_VERSION: String = "2026.12.2"
    }

    /**
     * YouTube Shorts detection rules.
     * Covers classic WatchWhile/Reel views AND newer Litho-era Shorts player containers.
     */
    object Shorts {
        /** Resource IDs unique to the active Shorts vertical player. */
        val PLAYER_VIEW_IDS: Set<String> = setOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/reel_player_overlay_container",
            "com.google.android.youtube:id/reel_player_overlay_root",
            "com.google.android.youtube:id/reel_main_container",
            "com.google.android.youtube:id/reel_player_underlay",
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/reel_player_header",
            "com.google.android.youtube:id/reel_player_footer_container",
            "com.google.android.youtube:id/reel_metapanel",
            "com.google.android.youtube:id/reel_channel_bar",
            "com.google.android.youtube:id/reel_pivot_button",
            "com.google.android.youtube:id/reel_dyn_share",
            "com.google.android.youtube:id/reel_dyn_comment",
            "com.google.android.youtube:id/reel_dyn_remix",
            "com.google.android.youtube:id/reel_like_button",
            "com.google.android.youtube:id/reel_dislike_button",
            "com.google.android.youtube:id/reel_comment_button",
            "com.google.android.youtube:id/reel_share_button",
            "com.google.android.youtube:id/reel_progress_bar",
            "com.google.android.youtube:id/reel_scrubbing_bar",
            "com.google.android.youtube:id/reel_seekbar",
            "com.google.android.youtube:id/reel_multi_format_link",
            "com.google.android.youtube:id/reel_vod_link",
            "com.google.android.youtube:id/shorts_player_view",
            "com.google.android.youtube:id/shorts_container"
        )

        /** Resource ID substrings used as a resilient secondary check across YouTube updates. */
        val PLAYER_ID_SUBSTRINGS: Set<String> = setOf(
            "reel_player_",
            "reel_watch_",
            "reel_recycler",
            "reel_main_container",
            "reel_metapanel",
            "reel_channel_bar",
            "reel_pivot",
            "reel_dyn_",
            "reel_progress_bar",
            "reel_scrubbing",
            "reel_multi_format",
            "shorts_player",
            "shorts_container"
        )

        /**
         * Strong YouTube Shorts container IDs — if ANY of these are visible, the user is
         * definitively inside the Shorts player (even if YouTube keeps hidden watch wrappers around).
         */
        val STRONG_PLAYER_SUBSTRINGS: Set<String> = setOf(
            "reel_recycler",
            "reel_player_page_container",
            "reel_watch_fragment_root",
            "reel_player_overlay_container",
            "reel_player_underlay",
            "reel_watch_player",
            "shorts_player_view",
            "shorts_container"
        )

        /**
         * Excluded YouTube surfaces: long-form video watch page and Search input.
         * Note: `engagement_panel_content` is intentionally NOT a hard blocker because modern
         * YouTube keeps collapsed/persistent panel containers in the Shorts view hierarchy.
         */
        val EXCLUDED_SURFACE_VIEW_IDS: Set<String> = setOf(
            "com.google.android.youtube:id/player_control_play_pause_replay_button",
            "com.google.android.youtube:id/watch_while_time_bar_view",
            "com.google.android.youtube:id/next_gen_watch_layout",
            "com.google.android.youtube:id/watch_panel",
            "com.google.android.youtube:id/search_edit_text",
            "com.google.android.youtube:id/results",
            "com.google.android.youtube:id/simple_box_edit_text"
        )

        /** Activity / fragment class name hints for the Shorts player. */
        val PLAYER_CLASS_HINTS: Set<String> = setOf(
            "ReelWatchActivity",
            "ReelWatchFragment",
            "ShortsActivity",
            "ShortsFragment",
            "ReelPlayback"
        )

        /** Scrollable container IDs where vertical scroll events mean advancing to a new Short. */
        val SWIPE_CONTAINER_IDS: Set<String> = setOf(
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root"
        )

        /** Substrings identifying a scrollable Shorts container if IDs shift. */
        val SWIPE_CONTAINER_SUBSTRINGS: Set<String> = setOf(
            "reel_recycler",
            "reel_player_page",
            "shorts_player",
            "reel_watch"
        )

        const val RULES_VERSION: String = "2026.12.2"
    }

    /** Exact list of system/overlay packages to ignore briefly without falsely breaking a session check. */
    val IGNORED_SYSTEM_OVERLAYS: Set<String> = setOf(
        "com.android.systemui"
    )
}
