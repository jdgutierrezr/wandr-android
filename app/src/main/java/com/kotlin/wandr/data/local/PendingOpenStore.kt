package com.kotlin.wandr.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Local storage: remembers that an app open still has to be sent to the server. */
interface PendingOpenStore {
    var isPending: Boolean
}

@Singleton
class PreferencesPendingOpenStore @Inject constructor(
    @ApplicationContext context: Context,
) : PendingOpenStore {

    private val preferences = context.getSharedPreferences("app_open", Context.MODE_PRIVATE)

    override var isPending: Boolean
        get() = preferences.getBoolean(KEY, false)
        set(value) = preferences.edit().putBoolean(KEY, value).apply()

    private companion object {
        const val KEY = "pending_app_open"
    }
}
