package com.kotlin.wandr.ui.feature.developer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.kotlin.wandr.BuildConfig
import com.kotlin.wandr.ui.components.PasswordTextField
import com.kotlin.wandr.ui.components.PrimaryButton
import com.kotlin.wandr.ui.components.SecondaryButton
import com.kotlin.wandr.ui.components.SectionLabel
import com.kotlin.wandr.ui.components.WandrTopBar
import com.kotlin.wandr.ui.theme.WandrTheme

/**
 * Team views (business questions), hidden behind a password. This only keeps them out of the
 * user's way: the password travels inside the APK, so it is not real security.
 */
@Composable
fun DeveloperScreen(
    onBack: () -> Unit,
    onOpenLoadTime: () -> Unit,
    onOpenStepResponse: () -> Unit,
    onOpenLowUseCategories: () -> Unit,
    onOpenQuestDropoff: () -> Unit,
    onOpenActivityInsights: () -> Unit,
    onOpenJournalPhotoLoad: () -> Unit = {},
) {
    // Saveable: coming back from a report does not ask for the password again
    var isUnlocked by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { WandrTopBar(title = "Developer view", onBack = onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(WandrTheme.spacing.md),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(WandrTheme.spacing.screen),
        ) {
            if (isUnlocked) {
                SectionLabel("Business questions")
                SecondaryButton(text = "BQ1 · Load time", onClick = onOpenLoadTime)
                SecondaryButton(text = "BQ2 · Step response time", onClick = onOpenStepResponse)
                SecondaryButton(text = "BQ7 · Low-use categories", onClick = onOpenLowUseCategories)
                SecondaryButton(text = "BQ8 · Drop-off funnel", onClick = onOpenQuestDropoff)
                SecondaryButton(text = "BQ9 · Inactive users", onClick = onOpenActivityInsights)
                SecondaryButton(text = "BQ16 · Photo journal load", onClick = onOpenJournalPhotoLoad)
            } else {
                PasswordForm(onUnlock = { isUnlocked = true })
            }
        }
    }
}

@Composable
private fun PasswordForm(onUnlock: () -> Unit) {
    var password by rememberSaveable { mutableStateOf("") }
    var isWrong by rememberSaveable { mutableStateOf(false) }

    fun submit() {
        if (isDeveloperPassword(password, BuildConfig.DEV_PASSWORD)) onUnlock() else isWrong = true
    }

    Text("Only for the Wandr team.", style = MaterialTheme.typography.bodyMedium)
    PasswordTextField(
        value = password,
        onValueChange = {
            password = it
            isWrong = false
        },
        label = "Developer password",
        onImeAction = ::submit,
        error = if (isWrong) "Wrong password" else null,
    )
    PrimaryButton(text = "Enter", onClick = ::submit, enabled = password.isNotEmpty())
}

@Preview(showBackground = true)
@Composable
private fun DeveloperScreenPreview() {
    WandrTheme { DeveloperScreen({}, {}, {}, {}, {}, {}) }
}
