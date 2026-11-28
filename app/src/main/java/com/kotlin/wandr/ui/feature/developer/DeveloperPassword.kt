package com.kotlin.wandr.ui.feature.developer

/** With no password configured (missing in `local.properties`) nobody can enter. */
fun isDeveloperPassword(typed: String, configured: String): Boolean =
    configured.isNotBlank() && typed == configured
