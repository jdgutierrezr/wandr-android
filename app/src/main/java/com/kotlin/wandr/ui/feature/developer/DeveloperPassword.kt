package com.kotlin.wandr.ui.feature.developer

fun isDeveloperPassword(typed: String, configured: String): Boolean =
    configured.isNotBlank() && typed == configured
