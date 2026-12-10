package com.familytracker.app.ui.navigation

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.familytracker.app.data.remote.AppUpdateInfo
import com.familytracker.app.data.remote.AuthRepository
import com.familytracker.app.data.remote.UpdateRepository
import com.familytracker.app.ui.archive.ArchiveScreen
import com.familytracker.app.ui.detail.TaskDetailScreen
import com.familytracker.app.ui.edit.EditTaskScreen
import com.familytracker.app.ui.feed.FeedScreen
import com.familytracker.app.ui.groups.GroupsScreen
import com.familytracker.app.ui.login.LoginScreen
import com.familytracker.app.ui.profile.ProfileScreen
import com.familytracker.app.ui.statuses.StatusesScreen

@Composable
fun AppNavGraph(authRepository: AuthRepository = AuthRepository()) {
    val navController = rememberNavController()
    val startDestination = if (authRepository.currentUser != null) Routes.FEED else Routes.LOGIN

    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.LOGIN) {
            LoginScreen(onLoggedIn = {
                navController.navigate(Routes.FEED) {
                    popUpTo(Routes.LOGIN) { inclusive = true }
                }
            })
        }
        composable(Routes.FEED) {
            HomeScreen(navController = navController, authRepository = authRepository)
        }
        composable(
            route = "${Routes.EDIT}?${Routes.EDIT_TASK_ID_ARG}={${Routes.EDIT_TASK_ID_ARG}}",
            arguments = listOf(
                navArgument(Routes.EDIT_TASK_ID_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getString(Routes.EDIT_TASK_ID_ARG)
            EditTaskScreen(taskId = taskId, onDone = { navController.popBackStack() })
        }
        composable(Routes.PROFILE) {
            ProfileScreen(onDone = { navController.popBackStack() })
        }
        composable(Routes.STATUSES) {
            StatusesScreen(onDone = { navController.popBackStack() })
        }
        composable(Routes.GROUPS) {
            GroupsScreen(onDone = { navController.popBackStack() })
        }
        composable(Routes.ARCHIVE) {
            ArchiveHostScreen(onBack = { navController.popBackStack() })
        }
        composable(
            route = "${Routes.DETAIL}/{${Routes.DETAIL_TASK_ID_ARG}}",
            arguments = listOf(navArgument(Routes.DETAIL_TASK_ID_ARG) { type = NavType.StringType }),
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getString(Routes.DETAIL_TASK_ID_ARG) ?: return@composable
            TaskDetailScreen(
                taskId = taskId,
                onBack = { navController.popBackStack() },
                onEditTask = { editId -> navController.navigate(Routes.editTask(editId)) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(navController: NavHostController, authRepository: AuthRepository) {
    var menuExpanded by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        val currentVersionCode = runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrDefault(0L)
        val remote = runCatching { UpdateRepository().fetchLatestUpdate() }.getOrNull()
        if (remote != null && remote.versionCode > currentVersionCode && remote.apkUrl.isNotBlank()) {
            availableUpdate = remote
        }
    }

    availableUpdate?.let { update ->
        val versionSuffix = if (update.versionName.isNotBlank()) " (${update.versionName})" else ""
        val notes = if (update.releaseNotes.isNotBlank()) "\n\n${update.releaseNotes}" else ""
        AlertDialog(
            onDismissRequest = { availableUpdate = null },
            title = { Text("Доступно обновление") },
            text = { Text("Есть новая версия$versionSuffix, скачать и установить?$notes") },
            confirmButton = {
                TextButton(onClick = {
                    availableUpdate = null
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.apkUrl)))
                    }
                }) {
                    Text("Скачать и установить")
                }
            },
            dismissButton = {
                TextButton(onClick = { availableUpdate = null }) {
                    Text("Позже")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Лента дел") },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(imageVector = Icons.Filled.Settings, contentDescription = "Меню")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Профиль") },
                            leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                navController.navigate(Routes.PROFILE)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Группы") },
                            leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                navController.navigate(Routes.GROUPS)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Статусы") },
                            leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                navController.navigate(Routes.STATUSES)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Архив") },
                            leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                navController.navigate(Routes.ARCHIVE)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Выйти") },
                            leadingIcon = { Icon(Icons.Filled.ExitToApp, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                authRepository.signOut()
                                navController.navigate(Routes.LOGIN) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { navController.navigate(Routes.editNew()) }) {
                Icon(Icons.Filled.Add, contentDescription = "Добавить дело")
            }
        },
    ) { padding ->
        FeedScreen(
            onOpenTask = { taskId -> navController.navigate(Routes.detailTask(taskId)) },
            onEditTask = { taskId -> navController.navigate(Routes.editTask(taskId)) },
            modifier = Modifier.padding(padding),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveHostScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Лента архивных дел") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        ArchiveScreen(modifier = Modifier.padding(padding))
    }
}
