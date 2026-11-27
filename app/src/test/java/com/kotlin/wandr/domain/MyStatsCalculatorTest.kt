package com.kotlin.wandr.domain

import com.kotlin.wandr.domain.model.CategoryShare
import com.kotlin.wandr.domain.model.GeoPoint
import com.kotlin.wandr.domain.model.MonthCount
import com.kotlin.wandr.domain.model.StatsCompletion
import com.kotlin.wandr.domain.model.StatsPlace
import com.kotlin.wandr.domain.model.TimeSlot
import com.kotlin.wandr.domain.model.TimeSlotShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** The numbers of the "My stats" screen, calculated on the phone. */
class MyStatsCalculatorTest {

    private val now = Instant.parse("2026-11-27T20:00:00Z")

    private val plazaBolivar = StatsPlace("plaza", "culture", GeoPoint(4.5981, -74.0760))
    private val museoDelOro = StatsPlace("museo", "museum", GeoPoint(4.6018, -74.0720))
    private val park = StatsPlace("park", "park", GeoPoint(4.6580, -74.0937))
    private val bar = StatsPlace("bar", "bar", GeoPoint(4.6670, -74.0530))
    private val places = listOf(plazaBolivar, museoDelOro, park, bar)

    /** Quest "q-museo" happens in place "museo", and so on. */
    private val questPlaces = places.associate { "q-${it.id}" to it.id }

    private fun done(place: String, at: String) = StatsCompletion("q-$place", true, Instant.parse(at))

    private fun abandoned(place: String) = StatsCompletion("q-$place", false, null)

    private fun stats(vararg completions: StatsCompletion) =
        calculateMyStats(completions.toList(), questPlaces, places, now)

    @Test
    fun `a new user has everything in zero and no rate`() {
        val result = stats()

        assertEquals(0, result.completed)
        assertEquals(0, result.abandoned)
        assertNull(result.completionRate)
        assertNull(result.mainTimeSlot)
        assertEquals(emptyList<CategoryShare>(), result.topCategories)
        assertEquals(0.0, result.distanceKm, 0.001)
        assertEquals(6, result.months.size)
    }

    @Test
    fun `completion rate compares completed with abandoned quests`() {
        val result = stats(
            done("plaza", "2026-11-01T15:00:00Z"),
            done("museo", "2026-11-02T15:00:00Z"),
            done("park", "2026-11-03T15:00:00Z"),
            abandoned("bar"),
        )

        assertEquals(3, result.completed)
        assertEquals(1, result.abandoned)
        assertEquals(75, result.completionRate)
        assertEquals(3, result.distinctPlaces)
    }

    @Test
    fun `hours are read in Bogota time`() {
        // 16:30 UTC is 11:30 in Bogota: morning, not afternoon
        val result = stats(done("plaza", "2026-11-01T16:30:00Z"))

        assertEquals(TimeSlot.MORNING, result.mainTimeSlot)
    }

    @Test
    fun `time slots change at 6, 12 and 18`() {
        val result = stats(
            done("plaza", "2026-11-01T11:00:00Z"), // 06:00 morning
            done("museo", "2026-11-01T17:00:00Z"), // 12:00 afternoon
            done("park", "2026-11-01T22:59:00Z"), //  17:59 afternoon
            done("bar", "2026-11-01T23:00:00Z"), //   18:00 night
        )

        assertEquals(TimeSlot.AFTERNOON, result.mainTimeSlot)
        assertEquals(
            listOf(
                TimeSlotShare(TimeSlot.MORNING, 25),
                TimeSlotShare(TimeSlot.AFTERNOON, 50),
                TimeSlotShare(TimeSlot.NIGHT, 25),
            ),
            result.timeSlots,
        )
    }

    @Test
    fun `shows the last six months with zeros and ignores older ones`() {
        val result = stats(
            done("plaza", "2026-01-10T15:00:00Z"), // too old
            done("museo", "2026-07-10T15:00:00Z"),
            // 03:00 UTC on November 1st is still October in Bogota
            done("park", "2026-11-01T03:00:00Z"),
        )

        assertEquals(
            listOf(
                MonthCount("2026-06", 0),
                MonthCount("2026-07", 1),
                MonthCount("2026-08", 0),
                MonthCount("2026-09", 0),
                MonthCount("2026-10", 1),
                MonthCount("2026-11", 0),
            ),
            result.months,
        )
    }

    @Test
    fun `distance follows the order in which the quests were completed`() {
        // Given in the wrong order on purpose: plaza → museo → plaza is about 605 m twice
        val secondPlaza = StatsCompletion("q-plaza-2", true, Instant.parse("2026-11-03T15:00:00Z"))
        val result = calculateMyStats(
            listOf(
                secondPlaza,
                done("museo", "2026-11-02T15:00:00Z"),
                done("plaza", "2026-11-01T15:00:00Z"),
            ),
            questPlaces + ("q-plaza-2" to "plaza"),
            places,
            now,
        )

        assertEquals(1.21, result.distanceKm, 0.05)
        assertEquals(2, result.distinctPlaces)
    }

    @Test
    fun `keeps the top three categories and breaks ties by name`() {
        val result = stats(
            done("plaza", "2026-11-01T15:00:00Z"),
            done("museo", "2026-11-02T15:00:00Z"),
            done("park", "2026-11-03T15:00:00Z"),
            done("bar", "2026-11-04T15:00:00Z"),
        )

        assertEquals(
            listOf(CategoryShare("bar", 25), CategoryShare("culture", 25), CategoryShare("museum", 25)),
            result.topCategories,
        )
    }
}
