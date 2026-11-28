package com.kotlin.wandr.domain

import com.kotlin.wandr.data.remote.dto.JournalPhotoLoadDayDto
import com.kotlin.wandr.data.repository.toDomain
import com.kotlin.wandr.domain.model.JournalPhotoLoadReport
import com.kotlin.wandr.domain.model.JournalPhotoSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class JournalPhotoLoadReportTest {

    private val report = JournalPhotoLoadReport(
        sources = listOf(
            JournalPhotoSource("memory", "thumbnail", 20, 0, 0, 25.0),
            JournalPhotoSource("disk", "thumbnail", 40, 20, 40, 50.0),
            JournalPhotoSource("network", "thumbnail", 20, 1000, 3000, 25.0),
            JournalPhotoSource("network", "full", 5, 200, 400, 100.0),
        ),
        days = emptyList(),
    )

    @Test
    fun `cache share only counts thumbnails from memory or disk`() {
        assertEquals(75.0, report.cachePct!!, 0.001)
        assertEquals(80, report.thumbnailLoads)
        assertEquals(85, report.loads)
    }

    @Test
    fun `average is weighted by loads`() {
        assertEquals(260, report.avgMs)
    }

    @Test
    fun `no thumbnails means no answer`() {
        val empty = JournalPhotoLoadReport(emptyList(), emptyList())
        assertNull(empty.cachePct)
        assertNull(empty.avgMs)
    }

    @Test
    fun `day accepts a plain date or a timestamp`() {
        assertEquals(LocalDate.of(2026, 11, 28), JournalPhotoLoadDayDto(day = "2026-11-28").toDomain().day)
        assertEquals(LocalDate.of(2026, 11, 28), JournalPhotoLoadDayDto(day = "2026-11-28T00:00:00").toDomain().day)
    }
}
