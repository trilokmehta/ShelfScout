package com.shelfscout.domain.freebooks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeMoodTest {
    @Test
    fun `every mood has a non-blank lowercase topic`() {
        FreeMood.values().forEach { mood ->
            assertTrue("${mood.name} topic", mood.topic.isNotBlank())
            assertEquals(mood.topic, mood.topic.lowercase())
        }
    }

    @Test
    fun `mood topics are distinct`() {
        val topics = FreeMood.values().map { it.topic }
        assertEquals(topics.size, topics.toSet().size)
    }

    @Test
    fun `romantic maps to the romance topic`() {
        assertEquals("romance", FreeMood.Romantic.topic)
    }

    @Test
    fun `fromKey round trips and rejects unknown names`() {
        FreeMood.values().forEach { assertEquals(it, FreeMood.fromKey(it.name)) }
        assertNull(FreeMood.fromKey("Gloomy"))
        assertNull(FreeMood.fromKey(null))
    }
}
