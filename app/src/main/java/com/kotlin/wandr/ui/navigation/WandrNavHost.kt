package com.kotlin.wandr.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.kotlin.wandr.ui.components.MainTab
import com.kotlin.wandr.ui.feature.auth.LoginRoute
import com.kotlin.wandr.ui.feature.developer.DeveloperScreen
import com.kotlin.wandr.ui.feature.auth.SignUpRoute
import com.kotlin.wandr.ui.feature.events.ExploreRoute
import com.kotlin.wandr.ui.feature.home.HomeRoute
import com.kotlin.wandr.ui.feature.profile.MyStatsRoute
import com.kotlin.wandr.ui.feature.profile.ProfileRoute
import com.kotlin.wandr.ui.components.map.WandrMap
import com.kotlin.wandr.ui.feature.map.MapRoute
import com.kotlin.wandr.ui.feature.analytics.ActivityInsightsRoute
import com.kotlin.wandr.ui.feature.analytics.JournalPhotoLoadRoute
import com.kotlin.wandr.ui.feature.analytics.LoadTimeRoute
import com.kotlin.wandr.ui.feature.analytics.QuestDropoffRoute
import com.kotlin.wandr.ui.feature.analytics.StepResponseRoute
import com.kotlin.wandr.ui.feature.analytics.LowUseCategoriesRoute
import com.kotlin.wandr.ui.feature.journal.PhotoJournalRoute
import com.kotlin.wandr.ui.feature.quest.ActiveQuestRoute
import com.kotlin.wandr.ui.feature.quest.ActiveQuestsRoute
import com.kotlin.wandr.ui.feature.quest.QuestDetailRoute
import com.kotlin.wandr.ui.feature.session.SessionViewModel
import com.kotlin.wandr.ui.feature.session.SplashRoute
import com.kotlin.wandr.domain.model.SessionState
import kotlinx.serialization.Serializable
import com.kotlin.wandr.ui.feature.sponsoredquest.SponsoredQuestRoute


// =============================================================
// DESTINATIONS
// =============================================================

@Serializable
data object SplashDestination

@Serializable
data object LoginDestination

@Serializable
data object SignUpDestination

@Serializable
data object HomeDestination

@Serializable
data object ExploreDestination

@Serializable
data object MapDestination

@Serializable
data object ProfileDestination

@Serializable
data object MyStatsDestination

@Serializable
data object SponsoredQuestDestination

// =============================================================
// QUEST / PROGRESS
// =============================================================

@Serializable
data class QuestDetailDestination(
    val questId: String,
)

@Serializable
data class ActiveQuestDestination(
    val questId: String,
)

@Serializable
data object ActiveQuestsDestination

@Serializable
data object QuestDropoffDestination

@Serializable
data object LoadTimeDestination

@Serializable
data object JournalPhotoLoadDestination

@Serializable
data object ActivityInsightsDestination

@Serializable
data object DeveloperDestination

@Serializable
data object StepResponseDestination

@Serializable
data object LowUseCategoriesDestination

@Serializable
data object PhotoJournalDestination

// =============================================================
// NAV HOST
// =============================================================

@Composable
fun WandrNavHost(
    map: WandrMap,
    navController: NavHostController = rememberNavController(),
    sessionViewModel: SessionViewModel = hiltViewModel(),
) {

    val sessionState by sessionViewModel.sessionState
        .collectAsStateWithLifecycle()


    // =========================================================
    // SESSION GATE
    // =========================================================

    LaunchedEffect(sessionState) {
        if (
            sessionState == SessionState.SignedOut &&
            navController.isInsideApp()
        ) {
            navController.leaveToLogin()
        }
    }


    NavHost(
        navController = navController,
        startDestination = SplashDestination,
        enterTransition = { fadeIn() },
        exitTransition = { ExitTransition.KeepUntilTransitionsFinished },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { fadeOut() },
    ) {


        // =====================================================
        // SPLASH
        // =====================================================

        composable<SplashDestination> {

            SplashRoute(
                sessionState = sessionState,

                onSignedIn = {
                    navController.leaveSplashTo(
                        HomeDestination
                    )
                },

                onSignedOut = {
                    navController.leaveSplashTo(
                        LoginDestination
                    )
                },
            )
        }


        // =====================================================
        // LOGIN
        // =====================================================

        composable<LoginDestination> {

            LoginRoute(

                onLoggedIn = {
                    navController.leaveAuthTo()
                },

                onGoToSignUp = {
                    navController.navigate(
                        SignUpDestination
                    )
                },
            )
        }


        // =====================================================
        // SIGN UP
        // =====================================================

        composable<SignUpDestination> {

            SignUpRoute(

                onSignedUp = {
                    navController.leaveAuthTo()
                },

                onGoToLogin = {
                    navController.popBackStack()
                },
            )
        }


        // =====================================================
        // MAP
        // =====================================================

        composable<MapDestination> {

            MapRoute(
                map = map,
                onSelectTab = { tab ->
                    navController.openTab(tab)
                },
                onOpenTracker = { questId ->
                    navController.navigate(ActiveQuestDestination(questId))
                },
            )
        }


        // =====================================================
        // HOME
        // =====================================================

        composable<HomeDestination> {

            HomeRoute(
                onSelectTab = { tab ->
                    navController.openTab(tab)
                },
                onOpenTracker = { questId ->
                    navController.navigate(ActiveQuestDestination(questId))
                },
            )
        }


        // =====================================================
        // EXPLORE
        // =====================================================

        composable<ExploreDestination> {

            ExploreRoute(
                onSelectTab = { tab ->
                    navController.openTab(tab)
                },
                onOpenTracker = { questId ->
                    navController.navigate(ActiveQuestDestination(questId))
                },
            )
        }

        // =====================================================
        // PROFILE
        // =====================================================

        composable<ProfileDestination> {

            ProfileRoute(

                onSignedOut = {
                    navController.leaveToLogin()
                },

                onSelectTab = { tab ->
                    navController.openTab(tab)
                },

                onOpenMyStats = {
                    navController.navigate(MyStatsDestination)
                },

                onOpenTeamAnalytics =
                    if (BuildConfig.DEBUG) {
                        {
                            navController.navigate(
                                QuestDropoffDestination
                            )
                        }
                    } else {
                        null
                    },

                onOpenLoadTime =
                    if (BuildConfig.DEBUG) {
                        {
                            navController.navigate(
                                LoadTimeDestination
                            )
                        }
                    } else {
                        null
                    },

                onOpenStepResponse =
                    if (BuildConfig.DEBUG) {
                        {
                            navController.navigate(
                                StepResponseDestination
                            )
                        }
                    } else {
                        null
                    },
                onOpenLowUseCategories =
                    if (BuildConfig.DEBUG) {
                        {
                            navController.navigate(
                                LowUseCategoriesDestination
                            )
                        }
                    } else {
                        null
                    },

                onOpenPhotoJournal = {
                    navController.navigate(PhotoJournalDestination)
                onOpenDeveloperView = {
                    navController.navigate(DeveloperDestination)
                },

                onOpenSponsoredQuest = {
                    navController.navigate(SponsoredQuestDestination)
                },
            )
        }


        // =====================================================
        // QUEST DETAIL
        // =====================================================

        composable<QuestDetailDestination> {

            QuestDetailRoute(

                onBack = {
                    navController.popBackStack()
                },

                onOpenTracker = { questId ->

                    navController.navigate(
                        ActiveQuestDestination(
                            questId
                        )
                    ) {

                        popUpTo<QuestDetailDestination> {
                            inclusive = true
                        }
                    }
                },
            )
        }


        // =====================================================
        // ACTIVE QUEST
        // =====================================================

        composable<ActiveQuestDestination> { entry ->

            ActiveQuestRoute(

                questId =
                    entry
                        .toRoute<ActiveQuestDestination>()
                        .questId,

                onBack = {
                    navController.popBackStack()
                },
            )
        }


        // =====================================================
        // ACTIVE QUESTS
        // =====================================================

        composable<ActiveQuestsDestination> {

            ActiveQuestsRoute(

                onSelectTab = { tab ->
                    navController.openTab(tab)
                },

                onOpenQuest = { questId ->

                    navController.navigate(
                        ActiveQuestDestination(
                            questId
                        )
                    )
                },
            )
        }


        // =====================================================
        // QUEST DROPOFF
        // =====================================================

        composable<LoadTimeDestination> {
            LoadTimeRoute(onBack = { navController.popBackStack() })
        }

        composable<JournalPhotoLoadDestination> {
            JournalPhotoLoadRoute(onBack = { navController.popBackStack() })
        }

        composable<MyStatsDestination> {
            MyStatsRoute(onBack = { navController.popBackStack() })
        }

        composable<SponsoredQuestDestination> {
            SponsoredQuestRoute(
                onBack = {
                    navController.popBackStack()
                },
                onOpenQuest = { questId ->
                    navController.navigate(
                        QuestDetailDestination(questId)
                    )
                },
            )
        }

        composable<DeveloperDestination> {
            DeveloperScreen(
                onBack = { navController.popBackStack() },
                onOpenLoadTime = { navController.navigate(LoadTimeDestination) },
                onOpenStepResponse = { navController.navigate(StepResponseDestination) },
                onOpenLowUseCategories = { navController.navigate(LowUseCategoriesDestination) },
                onOpenQuestDropoff = { navController.navigate(QuestDropoffDestination) },
                onOpenActivityInsights = { navController.navigate(ActivityInsightsDestination) },
                onOpenJournalPhotoLoad = { navController.navigate(JournalPhotoLoadDestination) },
            )
        }

        composable<ActivityInsightsDestination> {
            ActivityInsightsRoute(onBack = { navController.popBackStack() })
        }

        composable<StepResponseDestination> {
            StepResponseRoute(onBack = { navController.popBackStack() })
        }

        composable<QuestDropoffDestination> {

            QuestDropoffRoute(

                onBack = {
                    navController.popBackStack()
                },

                onOpenQuest = { questId ->

                    navController.navigate(
                        QuestDetailDestination(
                            questId
                        )
                    )
                },
            )
        }

        composable<PhotoJournalDestination> {
            PhotoJournalRoute(onBack = { navController.popBackStack() })
        }

        composable<LowUseCategoriesDestination> {
            LowUseCategoriesRoute(
                onBack = {
                    navController.popBackStack()
                },
            )
        }
    }
}


// =============================================================
// AUTH NAVIGATION
// =============================================================

private fun NavHostController.leaveAuthTo() {

    navigate(HomeDestination) {

        popUpTo(
            LoginDestination
        ) {
            inclusive = true
        }
    }
}


// =============================================================
// SPLASH NAVIGATION
// =============================================================

private fun NavHostController.leaveSplashTo(
    destination: Any,
) {

    navigate(destination) {

        popUpTo(
            SplashDestination
        ) {
            inclusive = true
        }
    }
}


// =============================================================
// SESSION CHECK
// =============================================================

private fun NavHostController.isInsideApp(): Boolean {

    val current =
        currentBackStackEntry
            ?.destination
            ?: return false

    return !current.hasRoute<SplashDestination>() &&
            !current.hasRoute<LoginDestination>() &&
            !current.hasRoute<SignUpDestination>()
}


// =============================================================
// LOGOUT
// =============================================================

private fun NavHostController.leaveToLogin() {

    navigate(LoginDestination) {

        popUpTo(
            graph.id
        ) {
            inclusive = true
        }
    }
}


// =============================================================
// BOTTOM NAVIGATION
// =============================================================

private fun NavHostController.openTab(
    tab: MainTab,
) {
    val target: Any =
        when (tab) {

            MainTab.HOME ->
                HomeDestination

            MainTab.EXPLORE ->
                ExploreDestination

            MainTab.MAP ->
                MapDestination

            // Side quests in progress (Quest / Progress)
            MainTab.SAVED ->
                ActiveQuestsDestination

            MainTab.PROFILE ->
                ProfileDestination
        }

    navigate(target) {
        launchSingleTop = true

        popUpTo(HomeDestination) {
            saveState = true
        }

        restoreState = true
    }
}
