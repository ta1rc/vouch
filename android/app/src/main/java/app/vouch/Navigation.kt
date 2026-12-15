package app.vouch

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.vouch.data.DemoStore
import app.vouch.feature.CaptureScreen
import app.vouch.feature.CheckInScreen
import app.vouch.feature.CircleScreen
import app.vouch.feature.GoalDetailScreen
import app.vouch.feature.RepCounterScreen
import app.vouch.feature.TodayScreen
import app.vouch.feature.YouScreen
import app.vouch.feature.mentor.MentorEngine
import app.vouch.feature.mentor.MentorScreen
import app.vouch.feature.NewPromiseSheet
import app.vouch.ui.Motion
import app.vouch.ui.glass
import app.vouch.ui.oceanColors
import app.vouch.ui.pressable

object Routes {
    const val TODAY = "today"
    const val CIRCLE = "circle"
    const val YOU = "you"
    const val MENTOR = "mentor"
    fun goal(id: String) = "goal/$id"
    fun capture(id: String) = "capture/$id"
    fun reps(id: String) = "reps/$id"
    fun checkIn(id: String) = "checkin/$id"
}

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Marks a view as one end of a zoom transition between two screens. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.zoomSource(key: String): Modifier {
    val shared = LocalSharedScope.current ?: return this
    val nav = LocalNavScope.current ?: return this
    return with(shared) {
        this@zoomSource.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = nav,
            boundsTransform = { _, _ -> Motion.smooth() },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun VouchNavHost(store: DemoStore, mentor: MentorEngine) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showTabs = route == Routes.TODAY || route == Routes.CIRCLE || route == Routes.YOU
    var newPromise by remember { mutableStateOf(false) }

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedScope provides this) {
            Box {
                NavHost(
                    navController = nav,
                    startDestination = Routes.TODAY,
                    enterTransition = { fadeIn(tween(320)) },
                    exitTransition = { fadeOut(tween(260)) },
                    popEnterTransition = { fadeIn(tween(320)) },
                    popExitTransition = { fadeOut(tween(260)) },
                ) {
                    screen(Routes.TODAY) { TodayScreen(store, nav, onNewPromise = { newPromise = true }) }
                    screen(
                        Routes.MENTOR,
                        enter = { slideInVertically(Motion.smooth()) { it / 4 } + fadeIn() },
                        exit = { slideOutVertically(Motion.smooth()) { it / 4 } + fadeOut() },
                    ) { MentorScreen(store, mentor, nav) }
                    screen(Routes.CIRCLE) { CircleScreen(store, nav) }
                    screen(Routes.YOU) { YouScreen(store, nav) }
                    screen("goal/{id}") { GoalDetailScreen(store, nav, it.arg("id")) }
                    screen("checkin/{id}") { CheckInScreen(store, nav, it.arg("id")) }
                    screen(
                        "capture/{id}",
                        enter = { slideInVertically(Motion.smooth()) { it / 3 } + fadeIn() },
                        exit = { slideOutVertically(Motion.smooth()) { it / 3 } + fadeOut() },
                    ) { CaptureScreen(store, nav, it.arg("id")) }
                    screen(
                        "reps/{id}",
                        enter = { slideInVertically(Motion.smooth()) { it / 3 } + fadeIn() },
                        exit = { slideOutVertically(Motion.smooth()) { it / 3 } + fadeOut() },
                    ) { RepCounterScreen(store, nav, it.arg("id")) }
                }

                AnimatedVisibility(
                    visible = showTabs,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(Motion.snappy()) { it } + fadeIn(),
                    exit = slideOutVertically(Motion.snappy()) { it } + fadeOut(),
                ) {
                    TabBar(route, nav)
                }
                if (newPromise) NewPromiseSheet(store) { newPromise = false }
            }
        }
    }
}

private fun NavBackStackEntry.arg(name: String): String = arguments?.getString(name).orEmpty()

private fun androidx.navigation.NavGraphBuilder.screen(
    route: String,
    enter: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> androidx.compose.animation.EnterTransition)? = null,
    exit: (AnimatedContentTransitionScope<NavBackStackEntry>.() -> androidx.compose.animation.ExitTransition)? = null,
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(
        route,
        enterTransition = enter,
        popExitTransition = exit,
    ) { backStack ->
        CompositionLocalProvider(LocalNavScope provides this) {
            content(backStack)
        }
    }
}

@Composable
private fun TabBar(route: String?, nav: NavHostController) {
    val c = oceanColors
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(bottom = 14.dp)
            .glass(c, CircleShape, 18.dp)
            .background(c.surface.copy(alpha = 0.9f))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TabItem("Today", Icons.Rounded.WbSunny, route == Routes.TODAY) {
            nav.navigate(Routes.TODAY) { popUpTo(Routes.TODAY) { inclusive = true }; launchSingleTop = true }
        }
        TabItem("Circle", Icons.Rounded.Groups, route == Routes.CIRCLE) {
            nav.navigate(Routes.CIRCLE) { popUpTo(Routes.TODAY); launchSingleTop = true }
        }
        TabItem("You", Icons.Rounded.Person, route == Routes.YOU) {
            nav.navigate(Routes.YOU) { popUpTo(Routes.TODAY); launchSingleTop = true }
        }
    }
}

@Composable
private fun TabItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit) {
    val c = oceanColors
    Row(
        Modifier
            .clip(CircleShape)
            .background(if (selected) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent)
            .pressable(onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = if (selected) c.accent else c.inkSoft, modifier = Modifier.size(20.dp))
        Box(Modifier.width(8.dp))
        Text(label, color = if (selected) c.accent else c.inkSoft, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}
