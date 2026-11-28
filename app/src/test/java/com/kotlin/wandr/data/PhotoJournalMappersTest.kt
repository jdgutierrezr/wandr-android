package com.kotlin.wandr.data

import com.kotlin.wandr.data.mapper.categoryName
import com.kotlin.wandr.data.mapper.toCachedJournal
import com.kotlin.wandr.data.mapper.toJournal
import com.kotlin.wandr.data.remote.dto.JournalCompletionDto
import com.kotlin.wandr.data.remote.dto.JournalPlaceDto
import com.kotlin.wandr.data.remote.dto.JournalProofDto
import com.kotlin.wandr.data.remote.dto.JournalQuestDto
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoJournalMappersTest {

    private fun completion(questId: String, category: String?, vararg photos: String?) = JournalCompletionDto(
        questId = questId,
        completedAt = "2026-11-27T20:34:00+00:00",
        quests = JournalQuestDto(title = "Quest $questId", places = JournalPlaceDto(name = "Place", category = category)),
        proofs = photos.mapIndexed { i, path -> JournalProofDto(objectiveId = "o$i", proofPhoto = path) },
    )

    @Test
    fun `a quest with two photos counts once but adds two photos`() {
        val journal = listOf(
            completion("q1", "park", "u/q1/o1.jpg", "u/q1/o2.jpg"),
            completion("q2", "park"),
        ).toCachedJournal("u", 0L).toJournal()

        assertEquals(2, journal.completedQuests)
        assertEquals(1, journal.documentedQuests)
        assertEquals(2, journal.photos.size)
        assertEquals(50, journal.percent)
    }

    @Test
    fun `blank paths are not photos and repeated paths count once`() {
        val journal = listOf(
            completion("q1", "event", "   ", null),
            completion("q2", "event", "u/q2/o1.jpg", "u/q2/o1.jpg"),
        ).toCachedJournal("u", 0L).toJournal()

        assertEquals(1, journal.documentedQuests)
        assertEquals(1, journal.photos.size)
    }

    @Test
    fun `categories are normalized and missing ones are Other`() {
        assertEquals("Food", categoryName("food"))
        assertEquals("Food", categoryName("Food"))
        assertEquals("Other", categoryName(null))
        assertEquals("Other", categoryName("  "))
    }

    @Test
    fun `the most documented category comes first`() {
        val journal = listOf(
            completion("q1", "park", "a.jpg"),
            completion("q2", "museum", "b.jpg"),
            completion("q3", "museum", "c.jpg"),
        ).toCachedJournal("u", 0L).toJournal()

        assertEquals("Museum", journal.topCategory?.name)
        assertEquals(2, journal.categories.first().documented)
    }
}
