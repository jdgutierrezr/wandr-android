package com.kotlin.wandr.domain

import com.kotlin.wandr.domain.model.CommonValue
import com.kotlin.wandr.domain.model.UserActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

/** BQ9: inactive users compared with active ones. */
class ActivityInsightsCalculatorTest {

    private val now = Instant.parse("2026-11-27T20:00:00Z")

    private fun user(
        daysAgo: Long?,
        ageRange: String? = "18-24",
        notificationsOn: Boolean = true,
        completed: Int = 0,
        abandoned: Int = 0,
    ) = UserActivity(
        lastOpened = daysAgo?.let { now.minus(Duration.ofDays(it)) },
        ageRange = ageRange,
        occupation = null,
        notificationsEnabled = notificationsOn,
        completedQuests = completed,
        abandonedQuests = abandoned,
        topCategory = null,
    )

    @Test
    fun `inactive means more than 14 days or never opened`() {
        val report = calculateActivityInsights(listOf(user(1), user(14), user(15), user(null)), now)

        assertEquals(2, report.active.users)
        assertEquals(2, report.inactive.users)
    }

    @Test
    fun `summarizes what each group has in common`() {
        val report = calculateActivityInsights(
            listOf(
                user(20, ageRange = "25-34", notificationsOn = false, completed = 1),
                user(30, ageRange = "25-34", notificationsOn = false, abandoned = 2),
                user(40, ageRange = "18-24"),
                user(1, completed = 6),
            ),
            now,
        )

        assertEquals(CommonValue("25-34", 67), report.inactive.ageRange)
        assertEquals(67, report.inactive.notificationsOffPercent)
        assertEquals(0.33, report.inactive.averageCompleted, 0.01)
        assertEquals(6.0, report.active.averageCompleted, 0.001)
        assertEquals(67, report.inactive.neverFinishedPercent)
        assertEquals(33, report.inactive.abandonMorePercent)
        assertEquals(0, report.active.neverFinishedPercent)
        assertNull(report.inactive.occupation)
    }

    @Test
    fun `an empty group has no common values`() {
        val report = calculateActivityInsights(emptyList(), now)

        assertEquals(0, report.inactive.users)
        assertNull(report.inactive.ageRange)
        assertEquals(0.0, report.inactive.averageCompleted, 0.001)
    }
}
