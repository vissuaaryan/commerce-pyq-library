package com.commercepyq.library

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.commercepyq.library.data.local.entity.PaperType
import com.commercepyq.library.ui.admin.AdminScreen
import com.commercepyq.library.ui.admin.AdminViewModel
import com.commercepyq.library.ui.dashboard.DashboardScreen
import com.commercepyq.library.ui.dashboard.DashboardViewModel
import com.commercepyq.library.ui.library.LibraryPapersScreen
import com.commercepyq.library.ui.library.LibrarySubjectsScreen
import com.commercepyq.library.ui.library.LibraryViewModel
import com.commercepyq.library.ui.library.LibraryYearsScreen
import com.commercepyq.library.ui.navigation.NavRoutes
import com.commercepyq.library.ui.search.SearchScreen
import com.commercepyq.library.ui.search.SearchViewModel
import com.commercepyq.library.ui.theme.CommercePyqTheme
import com.commercepyq.library.ui.viewer.PdfViewerScreen
import com.commercepyq.library.ui.viewer.PdfViewerViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as CommercePyqApp).container

        setContent {
            val useSystemTheme by appContainer.preferences.useSystemTheme
                .collectAsStateWithLifecycle(initialValue = true)
            val storedDarkMode by appContainer.preferences.isDarkMode
                .collectAsStateWithLifecycle(initialValue = false)
            val isDark = if (useSystemTheme) isSystemInDarkTheme() else storedDarkMode
            val scope = rememberCoroutineScope()

            CommercePyqTheme(darkTheme = isDark) {
                CommercePyqNavHost(
                    app = application as CommercePyqApp,
                    isDarkTheme = isDark,
                    onToggleTheme = {
                        scope.launch { appContainer.preferences.setDarkMode(!isDark) }
                    }
                )
            }
        }
    }
}

@Composable
private fun CommercePyqNavHost(
    app: CommercePyqApp,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val container = app.container

    NavHost(navController = navController, startDestination = NavRoutes.DASHBOARD) {
        composable(NavRoutes.DASHBOARD) {
            val vm: DashboardViewModel = viewModel(
                factory = DashboardViewModel.factory(container.paperRepository)
            )
            DashboardScreen(
                viewModel = vm,
                isDarkTheme = isDarkTheme,
                onToggleTheme = onToggleTheme,
                onOpenSearch = { navController.navigate(NavRoutes.SEARCH) },
                onOpenAdmin = { navController.navigate(NavRoutes.ADMIN) },
                onOpenCategory = { type -> navController.navigate(NavRoutes.librarySubjects(type)) },
                onOpenSubject = { type, id, name ->
                    navController.navigate(NavRoutes.libraryYears(type, id, name))
                },
                onOpenPaper = { paperId -> navController.navigate(NavRoutes.pdfViewer(paperId)) }
            )
        }

        composable(NavRoutes.SEARCH) {
            val vm: SearchViewModel = viewModel(
                factory = SearchViewModel.factory(container.paperRepository)
            )
            SearchScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenPaper = { paperId -> navController.navigate(NavRoutes.pdfViewer(paperId)) }
            )
        }

        composable(NavRoutes.ADMIN) {
            val vm: AdminViewModel = viewModel(
                factory = AdminViewModel.factory(app, container.paperRepository, container.preferences)
            )
            AdminScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenPaper = { paperId -> navController.navigate(NavRoutes.pdfViewer(paperId)) }
            )
        }

        composable(
            route = NavRoutes.LIBRARY_SUBJECTS,
            arguments = listOf(navArgument("paperType") { type = NavType.StringType })
        ) { backStack ->
            val paperType = PaperType.fromNameOrDefault(backStack.arguments?.getString("paperType"))
            val vm: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(container.paperRepository)
            )
            LibrarySubjectsScreen(
                paperType = paperType,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSelectSubject = { subjectId, subjectName ->
                    navController.navigate(NavRoutes.libraryYears(paperType, subjectId, subjectName))
                }
            )
        }

        composable(
            route = NavRoutes.LIBRARY_YEARS,
            arguments = listOf(
                navArgument("paperType") { type = NavType.StringType },
                navArgument("subjectId") { type = NavType.LongType },
                navArgument("subjectName") { type = NavType.StringType }
            )
        ) { backStack ->
            val paperType = PaperType.fromNameOrDefault(backStack.arguments?.getString("paperType"))
            val subjectId = backStack.arguments?.getLong("subjectId") ?: 0L
            val subjectName = Uri.decode(backStack.arguments?.getString("subjectName").orEmpty())
            val vm: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(container.paperRepository)
            )
            LibraryYearsScreen(
                paperType = paperType,
                subjectId = subjectId,
                subjectName = subjectName,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onSelectYear = { year ->
                    navController.navigate(
                        NavRoutes.libraryPapers(paperType, subjectId, subjectName, year)
                    )
                }
            )
        }

        composable(
            route = NavRoutes.LIBRARY_PAPERS,
            arguments = listOf(
                navArgument("paperType") { type = NavType.StringType },
                navArgument("subjectId") { type = NavType.LongType },
                navArgument("subjectName") { type = NavType.StringType },
                navArgument("year") { type = NavType.IntType }
            )
        ) { backStack ->
            val paperType = PaperType.fromNameOrDefault(backStack.arguments?.getString("paperType"))
            val subjectId = backStack.arguments?.getLong("subjectId") ?: 0L
            val subjectName = Uri.decode(backStack.arguments?.getString("subjectName").orEmpty())
            val year = backStack.arguments?.getInt("year") ?: 0
            val vm: LibraryViewModel = viewModel(
                factory = LibraryViewModel.factory(container.paperRepository)
            )
            LibraryPapersScreen(
                paperType = paperType,
                subjectId = subjectId,
                subjectName = subjectName,
                year = year,
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenPaper = { paperId -> navController.navigate(NavRoutes.pdfViewer(paperId)) }
            )
        }

        composable(
            route = NavRoutes.PDF_VIEWER,
            arguments = listOf(navArgument("paperId") { type = NavType.LongType })
        ) { backStack ->
            val paperId = backStack.arguments?.getLong("paperId") ?: 0L
            val vm: PdfViewerViewModel = viewModel(
                factory = PdfViewerViewModel.factory(paperId, container.paperRepository)
            )
            PdfViewerScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
