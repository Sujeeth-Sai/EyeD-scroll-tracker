package com.example

import com.example.tracking.DetectionConfig
import com.example.tracking.DetectionEngine
import com.example.tracking.TrackedApp
import com.example.tracking.UiSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionEngineTest {

    private val engine = DetectionEngine()

    @Test
    fun `detects Instagram Reels player and swipe event`() {
        val snapshot = UiSnapshot(
            packageName = DetectionConfig.INSTAGRAM_PACKAGE,
            viewIds = setOf("com.instagram.android:id/clips_viewer_view_pager"),
            eventSourceViewId = "com.instagram.android:id/clips_viewer_view_pager",
            isScrollEvent = true,
            scrollFromIndex = 2,
            scrollToIndex = 3
        )
        val result = engine.evaluate(snapshot)
        assertTrue(result.isPlayerActive)
        assertEquals(TrackedApp.REELS, result.detectedApp)
        assertTrue(result.isNewVideoSwipe)
    }

    @Test
    fun `excludes Instagram home feed and direct messages`() {
        val feed = UiSnapshot(
            packageName = DetectionConfig.INSTAGRAM_PACKAGE,
            viewIds = setOf("com.instagram.android:id/feed_timeline_recycler_view")
        )
        assertFalse(engine.evaluate(feed).isPlayerActive)
        assertNull(engine.evaluate(feed).detectedApp)

        val dm = UiSnapshot(
            packageName = DetectionConfig.INSTAGRAM_PACKAGE,
            viewIds = setOf(
                "com.instagram.android:id/clips_viewer_view_pager",
                "com.instagram.android:id/row_thread_composer_edittext"
            )
        )
        assertFalse(engine.evaluate(dm).isPlayerActive)
    }

    @Test
    fun `detects YouTube Shorts player and excludes long form video`() {
        val shorts = UiSnapshot(
            packageName = DetectionConfig.YOUTUBE_PACKAGE,
            viewIds = setOf("com.google.android.youtube:id/reel_player_page_container"),
            eventSourceViewId = "com.google.android.youtube:id/reel_recycler",
            isScrollEvent = true,
            scrollFromIndex = 0,
            scrollToIndex = 1
        )
        val shortsResult = engine.evaluate(shorts)
        assertTrue(shortsResult.isPlayerActive)
        assertEquals(TrackedApp.SHORTS, shortsResult.detectedApp)
        assertTrue(shortsResult.isNewVideoSwipe)

        val longForm = UiSnapshot(
            packageName = DetectionConfig.YOUTUBE_PACKAGE,
            viewIds = setOf(
                "com.google.android.youtube:id/watch_while_time_bar_view",
                "com.google.android.youtube:id/next_gen_watch_layout"
            )
        )
        val longResult = engine.evaluate(longForm)
        assertFalse(longResult.isPlayerActive)
        assertNull(longResult.detectedApp)
    }

    @Test
    fun `detects YouTube Shorts even when engagement_panel_content and watch_panel persist in tree`() {
        val shorts = UiSnapshot(
            packageName = DetectionConfig.YOUTUBE_PACKAGE,
            viewIds = setOf(
                "com.google.android.youtube:id/reel_player_overlay_container",
                "com.google.android.youtube:id/engagement_panel_content",
                "com.google.android.youtube:id/watch_panel"
            ),
            eventSourceViewId = "com.google.android.youtube:id/generic_litho_wrapper",
            eventSourceClassName = "androidx.recyclerview.widget.RecyclerView",
            isScrollEvent = true,
            scrollFromIndex = 0,
            scrollToIndex = 1
        )
        val result = engine.evaluate(shorts)
        assertTrue(result.isPlayerActive)
        assertEquals(TrackedApp.SHORTS, result.detectedApp)
        assertTrue(result.isNewVideoSwipe)
    }

    @Test
    fun `counts Shorts vertical swipe even with null source and ignores horizontal or comment scrolls`() {
        val nullSourceSwipe = UiSnapshot(
            packageName = DetectionConfig.YOUTUBE_PACKAGE,
            viewIds = setOf("com.google.android.youtube:id/reel_player_page_container"),
            eventSourceViewId = null,
            eventSourceClassName = null,
            isScrollEvent = true,
            scrollY = 2340
        )
        assertTrue(engine.evaluate(nullSourceSwipe).isNewVideoSwipe)

        val horizontalScroll = nullSourceSwipe.copy(scrollDeltaX = 320, scrollDeltaY = 10, scrollY = -1)
        assertFalse(engine.evaluate(horizontalScroll).isNewVideoSwipe)

        val commentScroll = nullSourceSwipe.copy(
            eventSourceViewId = "com.google.android.youtube:id/comments_recycler_view"
        )
        assertFalse(engine.evaluate(commentScroll).isNewVideoSwipe)
    }

    @Test
    fun `rejects non-target packages`() {
        val result = engine.evaluate(
            UiSnapshot(packageName = "com.android.settings", viewIds = emptySet())
        )
        assertFalse(result.isPlayerActive)
        assertNull(result.detectedApp)
    }
}
