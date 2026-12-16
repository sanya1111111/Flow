package io.github.aedev.flow

import io.github.aedev.flow.data.network.YouTubeClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowCoreUnitTest {
    @Test
    fun fallbackFeedsHaveUniqueIds() {
        val home = YouTubeClient.fallbackVideos("All")
        assertEquals(home.size, home.map { it.id }.toSet().size)
        assertTrue(home.isNotEmpty())

        val shorts = YouTubeClient.fallbackShorts()
        assertEquals(shorts.size, shorts.map { it.id }.toSet().size)
        assertTrue(shorts.isNotEmpty())

        val music = YouTubeClient.fallbackMusicTracks()
        assertEquals(music.size, music.map { it.videoId }.toSet().size)
        assertTrue(music.isNotEmpty())
    }
}
