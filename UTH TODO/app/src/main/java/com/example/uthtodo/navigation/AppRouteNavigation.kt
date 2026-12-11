package com.example.uthtodo.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.uthtodo.auth.AuthManager
import com.example.uthtodo.features.*
import com.example.uthtodo.model.OnboardingRepository
import com.example.uthtodo.model.TodoRepository
import com.example.uthtodo.model.TodoTask
import com.example.uthtodo.screens.*
import com.example.uthtodo.services.AnalyticsService
import com.example.uthtodo.services.NotificationService
import com.example.uthtodo.viewmodel.TasksViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    repository: OnboardingRepository = remember { OnboardingRepository() }
) {
    val metaData = repository.getMetaData()
    val tasksViewModel: TasksViewModel = viewModel()
    val tasksState by tasksViewModel.state.collectAsState()
    val featureState by FeatureGraph.store.state.collectAsState()
    val externalDestination by FeatureGraph.destination.collectAsState()
    val permissionsController = rememberPermissionController()
    val coroutineScope = rememberCoroutineScope()
    val currentContext = LocalContext.current

    var activeEditorTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var taskDraftPayload by rememberSaveable { mutableStateOf("") }
    var draftOriginalPhotoIds by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var photoTargetTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var photoOwnerUid by rememberSaveable { mutableStateOf<String?>(null) }

    fun openTaskEditor(taskId: String) {
        val existingTask = tasksState.tasks.find { it.id == taskId }
            ?: TodoTask(
                id = "",
                title = "",
                category = "Học tập",
                time = "09:00",
                date = tasksViewModel.clock.today()
            )

        val taskExtras = featureState.tasks[taskId]
        draftOriginalPhotoIds = taskExtras?.photos.orEmpty().map { it.id }

        val localData = LocalTaskData(
            task = existingTask,
            identity = taskExtras?.identity ?: UUID.randomUUID().toString(),
            location = taskExtras?.location,
            photos = taskExtras?.photos.orEmpty()
        )
        taskDraftPayload = FeatureCodec.encode(localData)

        tasksViewModel.dismissError()
        FeatureGraph.store.dismissError()
        activeEditorTaskId = taskId
    }

    fun handleIncomingPhoto(photo: TaskPhoto) {
        val currentUid = TodoRepository.currentUser.value.uid
        if (photoOwnerUid != currentUid || photoOwnerUid.isNullOrBlank()) {
            FeatureGraph.store.safeDelete(photo.path)
            return
        }

        if (photoTargetTaskId == "draft" && activeEditorTaskId != null) {
            val decodedData = FeatureCodec.decode(taskDraftPayload)
            if (decodedData.photos.size < 5) {
                val updatedPhotos = decodedData.photos + photo
                taskDraftPayload = FeatureCodec.encode(decodedData.copy(photos = updatedPhotos))
            } else {
                FeatureGraph.store.safeDelete(photo.path)
            }
        } else {
            val targetTask = tasksViewModel.state.value.tasks.find { it.id == photoTargetTaskId }
            if (targetTask == null) {
                FeatureGraph.store.safeDelete(photo.path)
                return
            }

            coroutineScope.launch {
                FeatureGraph.store.guard {
                    val currentExtras = FeatureGraph.store.state.value.tasks[targetTask.id]
                    val updatedPhotos = currentExtras?.photos.orEmpty() + photo
                    FeatureGraph.store.setExtras(targetTask, currentExtras?.location, updatedPhotos)
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { selectedUri ->
        if (selectedUri != null) {
            coroutineScope.launch {
                try {
                    val importedPhoto = PhotoFiles.import(currentContext, selectedUri)
                    handleIncomingPhoto(importedPhoto)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (ex: Exception) {
                    Toast.makeText(
                        currentContext,
                        "Không nhập được ảnh. Kiểm tra file và bộ nhớ rồi thử lại.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    fun launchPhotoPicker(target: String) {
        photoTargetTaskId = target
        photoOwnerUid = TodoRepository.currentUser.value.uid
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        photoPickerLauncher.launch(request)
    }

    fun dismissTaskEditor() {
        val originalIdsSet = draftOriginalPhotoIds.toSet()
        val decodedDraft = runCatching { FeatureCodec.decode(taskDraftPayload) }.getOrNull()

        decodedDraft?.photos
            ?.filterNot { it.id in originalIdsSet }
            ?.forEach { FeatureGraph.store.safeDelete(it.path) }

        activeEditorTaskId = null
        taskDraftPayload = ""
        tasksViewModel.dismissError()
        FeatureGraph.store.dismissError()
    }

    val initialRoute = remember {
        AuthManager.initAuthState()
        if (AuthManager.isUserLoggedIn()) "home" else "start"
    }

    val currentBackStack by navController.currentBackStackEntryAsState()
    val isInboxRequested = NotificationService.openInbox.value
    val activeUserUid = TodoRepository.currentUser.value.uid
    var previousOwnerUid by rememberSaveable { mutableStateOf(activeUserUid) }

    LaunchedEffect(activeUserUid) {
        if (previousOwnerUid != activeUserUid) {
            if (activeEditorTaskId != null) {
                dismissTaskEditor()
            }
            permissionsController.cancel()
            photoTargetTaskId = null
        }
        previousOwnerUid = activeUserUid
    }

    LaunchedEffect(externalDestination, activeUserUid, currentBackStack?.destination?.route) {
        val dest = externalDestination ?: return@LaunchedEffect
        if (activeUserUid.isBlank() || currentBackStack == null) return@LaunchedEffect

        if (dest.owner == activeUserUid) {
            val recordSnapshot = FeatureGraph.store.find(activeUserUid, dest.taskId)
            if (recordSnapshot?.identity == dest.identity && !recordSnapshot.deleted) {
                tasksViewModel.load()
                withContext(Dispatchers.Main.immediate) {
                    navController.navigate("task/${dest.taskId}?source=home") {
                        launchSingleTop = true
                    }
                }
            } else {
                Toast.makeText(
                    currentContext,
                    "Công việc trong thông báo không còn tồn tại.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(
                currentContext,
                "Thông báo này thuộc tài khoản khác.",
                Toast.LENGTH_LONG
            ).show()
        }
        FeatureGraph.destination.value = null
    }

    LaunchedEffect(currentBackStack?.destination?.route, activeUserUid) {
        val activeRoute = currentBackStack?.destination?.route
        if (activeRoute in listOf("home", "tasks?category={category}")) {
            tasksViewModel.load(force = true)
        }
    }

    fun handleTabNavigation(selectedTab: String) {
        when (selectedTab) {
            "home" -> {
                val popped = navController.popBackStack("home", false)
                if (!popped) {
                    navController.navigate("home") { launchSingleTop = true }
                }
            }
            "list" -> {
                if (currentBackStack?.destination?.route != "tasks?category={category}") {
                    navController.navigate("tasks?category=all") { launchSingleTop = true }
                }
            }
            else -> {
                navController.navigate(selectedTab) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(currentBackStack?.destination?.route) {
        permissionsController.cancel()
        currentBackStack?.destination?.route?.let { routeName ->
            AnalyticsService.logScreen(routeName)
        }
    }

    LaunchedEffect(isInboxRequested, currentBackStack?.destination?.route) {
        if (isInboxRequested && TodoRepository.currentUser.value.uid.isNotBlank() && currentBackStack != null) {
            NotificationService.openInbox.value = false
            navController.navigate("notifications") { launchSingleTop = true }
        }
    }

    NavHost(
        navController = navController,
        startDestination = initialRoute,
        modifier = modifier
    ) {
        // Màn hình khởi đầu (StartScreen - Splash)
        composable("start") {
            StartScreen(
                metaData = metaData,
                onNavigateNext = {
                    navController.navigate("login") {
                        popUpTo("start") { inclusive = true }
                    }
                }
            )
        }

        // 1. Màn hình Đăng nhập (LoginScreen)
        composable("login") {
            LoginScreen(
                onLoginSuccess = {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            )
        }

        // 2. Màn hình Trang chủ (HomeScreen)
        composable("home") {
            HomeScreen(
                state = tasksState,
                clock = tasksViewModel.clock,
                user = TodoRepository.currentUser.value,
                onTab = ::handleTabNavigation,
                onAdd = { openTaskEditor("new") },
                onTask = { navController.navigate("task/$it?source=home") },
                onToggle = tasksViewModel::toggle,
                onCategory = { categoryName ->
                    navController.navigate("tasks?category=${Uri.encode(categoryName)}")
                },
                onProfile = { navController.navigate("profile") },
                onRetry = { tasksViewModel.load(force = true) }
            )
        }

        // Danh sách công việc theo nhóm
        composable(
            route = "tasks?category={category}",
            arguments = listOf(navArgument("category") { defaultValue = "all" })
        ) { backStackEntry ->
            val category = backStackEntry.arguments?.getString("category") ?: "all"
            TaskListScreen(
                state = tasksState,
                clock = tasksViewModel.clock,
                initialCategory = category,
                onTab = ::handleTabNavigation,
                onAdd = { openTaskEditor("new") },
                onTask = { navController.navigate("task/$it?source=list") },
                onToggle = tasksViewModel::toggle,
                onRetry = { tasksViewModel.load(force = true) }
            )
        }

        // Chi tiết công việc
        composable(
            route = "task/{id}?source={source}",
            arguments = listOf(navArgument("source") { defaultValue = "home" })
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getString("id").orEmpty()
            val source = backStackEntry.arguments?.getString("source") ?: "home"

            LaunchedEffect(taskId, activeUserUid) {
                tasksViewModel.detail(taskId)
            }

            TaskDetailScreen(
                id = taskId,
                source = source,
                state = tasksState,
                clock = tasksViewModel.clock,
                onBack = { navController.popBackStack() },
                onEdit = { openTaskEditor(it.id) },
                onRetry = { tasksViewModel.detail(taskId) },
                onSave = tasksViewModel::save,
                onDelete = {
                    tasksViewModel.delete(taskId) {
                        navController.popBackStack()
                    }
                },
                additionalContent = { task ->
                    TaskExtrasPanel(task, permissionsController)
                }
            )
        }

        // Quyền ứng dụng
        composable("permissions") {
            AppPermissionsScreen(permissionsController) {
                navController.popBackStack()
            }
        }

        // Thông báo
        composable("notifications") {
            NotificationsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        // Cài đặt
        composable("settings") {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onProfile = { navController.navigate("profile") },
                onTaskRefresh = { tasksViewModel.load(force = true) },
                onPermissions = { navController.navigate("permissions") }
            )
        }

        // 3. Màn hình Hồ sơ (ProfileScreen)
        composable("profile") {
            ProfileScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onLogoutSuccess = {
                    navController.navigate("login") {
                        popUpTo("home") { inclusive = true }
                    }
                }
            )
        }
    }

    activeEditorTaskId?.let { currentId ->
        val existingTask = tasksState.tasks.find { it.id == currentId }
        val isOperationBusy = currentId in tasksState.busy || featureState.busy
        val currentError = featureState.error ?: tasksState.error

        TaskEditorDialog(
            initialTask = existingTask,
            today = tasksViewModel.clock.today(),
            busy = isOperationBusy,
            error = currentError,
            onDismiss = ::dismissTaskEditor,
            onSave = { taskToSave ->
                tasksViewModel.save(taskToSave) {
                    val savedTaskId = tasksViewModel.state.value.lastSavedId
                    val savedTask = tasksViewModel.state.value.tasks.find { it.id == savedTaskId }
                    if (savedTask != null) {
                        activeEditorTaskId = savedTask.id
                        coroutineScope.launch {
                            val decoded = FeatureCodec.decode(taskDraftPayload)
                            val isSaved = FeatureGraph.store.guard {
                                FeatureGraph.store.setExtras(savedTask, decoded.location, decoded.photos)
                            }
                            if (isSaved) {
                                activeEditorTaskId = null
                                taskDraftPayload = ""
                            }
                        }
                    }
                }
            },
            reminderAvailable = permissionsController.snapshot.granted(PermissionKind.NOTIFICATIONS),
            requestReminderPermission = { onGranted ->
                permissionsController.request(PermissionKind.NOTIFICATIONS, onGranted = onGranted)
            }
        )
    }

    val currentRoute = currentBackStack?.destination?.route
    val isMainOverlayRoute = currentRoute in listOf("login", "home", "settings")
    if (isMainOverlayRoute && activeEditorTaskId == null) {
        PermissionIntroOverlay(permissionsController)
    }
}
