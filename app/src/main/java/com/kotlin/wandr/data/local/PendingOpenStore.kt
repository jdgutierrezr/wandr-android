package com.kotlin.wandr.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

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
