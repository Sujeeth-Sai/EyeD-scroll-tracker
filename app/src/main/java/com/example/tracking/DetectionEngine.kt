package com.example.tracking

import kotlin.math.abs

/**
 * Pure stateless rule evaluator converting a sanitized [UiSnapshot] into a [DetectionResult].
 * Uses ONLY package names, class names, and resource view IDs defined in [DetectionConfig].
 */
class DetectionEngine {

    fun evaluate(snapshot: UiSnapshot): DetectionResult {
        return when (snapshot.packageName) {
            DetectionConfig.INSTAGRAM_PACKAGE -> evaluateInstagram(snapshot)
            DetectionConfig.YOUTUBE_PACKAGE -> evaluateYouTube(snapshot)
            else -> DetectionResult(
                detectedApp = null,
                isPlayerActive = false,
                isNewVideoSwipe = false,
                reason = "Non-target package (${snapshot.packageName})"
            )
        }
    }

    private fun evaluateInstagram(snapshot: UiSnapshot): DetectionResult {
        val exactPlayerMatches = snapshot.viewIds.filter { it in DetectionConfig.Reels.PLAYER_VIEW_IDS }
        val substringMatches = snapshot.viewIds.filter { id ->
            id !in exactPlayerMatches &&
                DetectionConfig.Reels.PLAYER_ID_SUBSTRINGS.any { id.contains(it, ignoreCase = true) }
        }
        val matched = (exactPlayerMatches + substringMatches).distinct()
        val excluded = snapshot.viewIds.filter { it in DetectionConfig.Reels.EXCLUDED_SURFACE_VIEW_IDS }
        val classHintMatch = snapshot.className?.let { cls ->
            DetectionConfig.Reels.PLAYER_CLASS_HINTS.any { cls.contains(it, ignoreCase = true) }
        } ?: false

        val hasCorePager = snapshot.viewIds.any { id ->
            id == "com.instagram.android:id/clips_viewer_view_pager" ||
                id.contains("clips_viewer_view_pager", ignoreCase = true)
        }
        val isComposerOrFeedBlocking = excluded.isNotEmpty() && !hasCorePager
        val isChatOrCommentOpen = excluded.any {
            it.contains("comment_thread_edittext") ||
                it.contains("row_thread_composer_edittext") ||
                it.contains("search_edit_text")
        }

        val isActive = when {
            isChatOrCommentOpen -> false
            isComposerOrFeedBlocking -> false
            matched.isNotEmpty() -> true
            classHintMatch && excluded.isEmpty() -> true
            else -> false
        }

        val isSwipe = if (isActive && snapshot.isScrollEvent) {
            isReelsSwipeEvent(snapshot)
        } else {
            false
        }

        val reason = when {
            isChatOrCommentOpen -> "Excluded: Instagram chat/comment/search input active"
            isComposerOrFeedBlocking -> "Excluded: Non-Reels Instagram screen (${excluded.firstOrNull()?.substringAfterLast('/')})"
            matched.isNotEmpty() -> "Matched Reels player ID (${matched.first().substringAfterLast('/')})"
            classHintMatch -> "Matched Reels class hint (${snapshot.className?.substringAfterLast('.')})"
            else -> "Instagram non-Reels screen"
        }

        return DetectionResult(
            detectedApp = if (isActive) TrackedApp.REELS else null,
            isPlayerActive = isActive,
            isNewVideoSwipe = isSwipe,
            reason = reason,
            matchedViewIds = matched,
            excludedViewIds = excluded
        )
    }

    private fun evaluateYouTube(snapshot: UiSnapshot): DetectionResult {
        val exactPlayerMatches = snapshot.viewIds.filter { it in DetectionConfig.Shorts.PLAYER_VIEW_IDS }
        val substringMatches = snapshot.viewIds.filter { id ->
            id !in exactPlayerMatches &&
                DetectionConfig.Shorts.PLAYER_ID_SUBSTRINGS.any { id.contains(it, ignoreCase = true) }
        }
        val matched = (exactPlayerMatches + substringMatches).distinct()
        val excluded = snapshot.viewIds.filter { it in DetectionConfig.Shorts.EXCLUDED_SURFACE_VIEW_IDS }
        val classHintMatch = snapshot.className?.let { cls ->
            DetectionConfig.Shorts.PLAYER_CLASS_HINTS.any { cls.contains(it, ignoreCase = true) }
        } ?: false

        val hasStrongShortsContainer = snapshot.viewIds.any { id ->
            DetectionConfig.Shorts.STRONG_PLAYER_SUBSTRINGS.any { id.contains(it, ignoreCase = true) }
        }
        val hasSearchOpen = excluded.any {
            it.contains("search_edit_text") || it.contains("results")
        }
        val hasCommentComposer = excluded.any {
            it.contains("simple_box_edit_text")
        }
        val hasLongFormPlayer = excluded.any {
            it.contains("watch_while_time_bar_view") ||
                it.contains("player_control_play_pause_replay_button") ||
                it.contains("next_gen_watch_layout") ||
                it.contains("watch_panel")
        }

        // Priority: Search/comment composer stops tracking; visible strong Shorts container wins over
        // hidden persistent watch wrappers inside YouTube's single WatchWhileActivity.
        val isActive = when {
            hasSearchOpen -> false
            hasCommentComposer -> false
            hasStrongShortsContainer -> true
            hasLongFormPlayer -> false
            matched.isNotEmpty() -> true
            classHintMatch -> true
            else -> false
        }

        val isSwipe = if (isActive && snapshot.isScrollEvent) {
            isShortsSwipeEvent(snapshot)
        } else {
            false
        }

        val reason = when {
            hasSearchOpen -> "Excluded: YouTube search"
            hasCommentComposer -> "Excluded: YouTube comment input"
            hasStrongShortsContainer -> "Matched Shorts player (${matched.firstOrNull()?.substringAfterLast('/') ?: "container"})"
            hasLongFormPlayer -> "Excluded: YouTube long-form video player"
            matched.isNotEmpty() -> "Matched Shorts player ID (${matched.first().substringAfterLast('/')})"
            classHintMatch -> "Matched Shorts class hint (${snapshot.className?.substringAfterLast('.')})"
            else -> "YouTube non-Shorts screen"
        }

        return DetectionResult(
            detectedApp = if (isActive) TrackedApp.SHORTS else null,
            isPlayerActive = isActive,
            isNewVideoSwipe = isSwipe,
            reason = reason,
            matchedViewIds = matched,
            excludedViewIds = excluded
        )
    }

    private fun isReelsSwipeEvent(snapshot: UiSnapshot): Boolean {
        val sourceId = snapshot.eventSourceViewId ?: ""
        val sourceClass = snapshot.eventSourceClassName ?: ""
        val isHorizontal = snapshot.scrollDeltaX != 0 && abs(snapshot.scrollDeltaX) > abs(snapshot.scrollDeltaY)
        if (isHorizontal) return false
        val isCommentOrSheet = sourceId.contains("comment", ignoreCase = true) ||
            sourceId.contains("sheet", ignoreCase = true)
        if (isCommentOrSheet) return false
        val idMatches = sourceId in DetectionConfig.Reels.SWIPE_CONTAINER_IDS ||
            DetectionConfig.Reels.SWIPE_CONTAINER_SUBSTRINGS.any { sourceId.contains(it, ignoreCase = true) }
        val classLooksLikePager = sourceClass.contains("ViewPager", ignoreCase = true) ||
            sourceClass.contains("RecyclerView", ignoreCase = true)
        val hasSignificantMovement = snapshot.scrollToIndex != snapshot.scrollFromIndex ||
            snapshot.scrollIndex >= 0 ||
            snapshot.scrollY >= 0 ||
            abs(snapshot.scrollDeltaY) >= 60
        return (idMatches || (sourceId.isEmpty() && classLooksLikePager)) && hasSignificantMovement
    }

    private fun isShortsSwipeEvent(snapshot: UiSnapshot): Boolean {
        val sourceId = snapshot.eventSourceViewId ?: ""
        val sourceClass = snapshot.eventSourceClassName ?: ""
        // Ignore horizontal carousels, chip bars, or scrubbing gestures.
        val isHorizontal = snapshot.scrollDeltaX != 0 && abs(snapshot.scrollDeltaX) > abs(snapshot.scrollDeltaY)
        if (isHorizontal) return false

        // Ignore scrolling inside comments, description sheets, or chip bars.
        val lowerId = sourceId.lowercase()
        val isOverlayScroll = sourceId in DetectionConfig.Shorts.EXCLUDED_SURFACE_VIEW_IDS ||
            lowerId.contains("comment") ||
            lowerId.contains("engagement") ||
            lowerId.contains("bottom_sheet") ||
            lowerId.contains("caption") ||
            lowerId.contains("metadata") ||
            lowerId.contains("chip_") ||
            lowerId.contains("search")
        if (isOverlayScroll) return false

        val idMatches = sourceId in DetectionConfig.Shorts.SWIPE_CONTAINER_IDS ||
            DetectionConfig.Shorts.SWIPE_CONTAINER_SUBSTRINGS.any { sourceId.contains(it, ignoreCase = true) }
        val classLooksLikePager = sourceClass.contains("RecyclerView", ignoreCase = true) ||
            sourceClass.contains("ViewPager", ignoreCase = true) ||
            sourceClass.contains("ScrollView", ignoreCase = true) ||
            sourceClass.contains("ViewGroup", ignoreCase = true) ||
            sourceClass.contains("FrameLayout", ignoreCase = true)

        val hasMovement = snapshot.scrollToIndex != snapshot.scrollFromIndex ||
            snapshot.scrollIndex >= 0 ||
            snapshot.scrollY >= 0 ||
            abs(snapshot.scrollDeltaY) >= 40

        // While the Shorts player is confirmed active on screen, accept vertical scroll events
        // from either known Shorts containers, pager/RecyclerView classes, or null/anonymous Litho wrappers.
        return (idMatches || classLooksLikePager || sourceId.isEmpty()) && hasMovement
    }
}
