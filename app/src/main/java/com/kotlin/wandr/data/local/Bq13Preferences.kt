
package com.kotlin.wandr.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Bq13Preferences @Inject constructor(
    @ApplicationContext context: Context,
    private val clock: Clock,
) {

    private val preferences =
        context.getSharedPreferences(
            "bq13_preferences",
            Context.MODE_PRIVATE,
        )

    fun isEnabled(userId: String): Boolean {

        return preferences.getBoolean(
            enabledKey(userId),
            true,
        )
    }

    fun setEnabled(
        userId: String,
        enabled: Boolean,
    ) {

        preferences.edit()
            .putBoolean(
                enabledKey(userId),
                enabled,
            )
            .apply()
    }

    fun canCreateNotification(
        userId: String,
    ): Boolean {

        if (!isEnabled(userId)) {
            return false
        }

        val lastCreatedAt =
            preferences.getLong(
                lastCreatedKey(userId),
                0L,
            )

        if (lastCreatedAt == 0L) {
            return true
        }

        val elapsed =
            clock.millis() - lastCreatedAt

        return elapsed >= NOTIFICATION_COOLDOWN
    }

    fun recordNotificationCreated(
        userId: String,
    ) {

        preferences.edit()
            .putLong(
                lastCreatedKey(userId),
                clock.millis(),
            )
            .apply()
    }

    private fun enabledKey(
        userId: String,
    ): String =
        "bq13_enabled_$userId"

    private fun lastCreatedKey(
        userId: String,
    ): String =
        "bq13_last_created_$userId"

    private companion object {

        val NOTIFICATION_COOLDOWN =
            Duration.ofDays(7).toMillis()
    }
}

