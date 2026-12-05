package cn.satinau.wear17plus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import cn.satinau.wear17plus.data.ClassModifyConfig
import cn.satinau.wear17plus.ui.screens.AccountScreen
import cn.satinau.wear17plus.ui.screens.ClassListScreen
import cn.satinau.wear17plus.ui.screens.DashboardScreen
import cn.satinau.wear17plus.ui.screens.LoginScreen
import cn.satinau.wear17plus.ui.screens.RollCallTargetScreen
import cn.satinau.wear17plus.ui.screens.StudentManageScreen
import cn.satinau.wear17plus.ui.theme.Plus17WearTheme
import cn.satinau.wear17plus.viewmodel.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private enum class AuthStage { CHECKING, LOGIN, MAIN }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            Plus17WearTheme {
                val vm: MainViewModel = viewModel()
                // 根部仅订阅登录阶段，避免任意子状态变化触发整个 AppScaffold 与 NavHost 重组
                val authStageFlow = remember(vm) {
                    vm.uiState
                        .map {
                            when {
                                it.isCheckingAuth -> AuthStage.CHECKING
                                !it.isLoggedIn -> AuthStage.LOGIN
                                else -> AuthStage.MAIN
                            }
                        }
                        .distinctUntilChanged()
                }
                val authStage by authStageFlow.collectAsStateWithLifecycle(initialValue = AuthStage.CHECKING)

                AppScaffold {
                    when (authStage) {
                        AuthStage.CHECKING -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF04060A))
                            )
                        }
                        AuthStage.LOGIN -> {
                            val loginNavController = rememberSwipeDismissableNavController()
                            SwipeDismissableNavHost(
                                navController = loginNavController,
                                startDestination = "login"
                            ) {
                                composable("login") {
                                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                                    LoginScreen(
                                        sidHex = uiState.qrSid,
                                        proofHex = uiState.qrProof,
                                        cloudState = uiState.cloudState,
                                        prompt = uiState.qrPrompt,
                                        onRetry = { vm.startQrLoginSession() }
                                    )
                                }
                            }
                        }
                        AuthStage.MAIN -> {
                            val navController = rememberSwipeDismissableNavController()
                            SwipeDismissableNavHost(
                                navController = navController,
                                startDestination = "dashboard"
                            ) {
                                composable("dashboard") {
                                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                                    DashboardScreen(
                                        uiState = uiState,
                                        onToggleEnable = { vm.toggleEnableCustom(it) },
                                        onSwitchMode = { vm.switchMode(it) },
                                        onOpenRollCall = {
                                            val roster = uiState.rosterState
                                            val classes = roster.originalClasses
                                            when {
                                                roster.enableCustom && roster.mode == "replace" && roster.customList.isNotEmpty() -> {
                                                    navController.navigate("rollcall_students/_replace")
                                                }
                                                classes.size == 1 -> {
                                                    navController.navigate("rollcall_students/${classes[0].classId}")
                                                }
                                                else -> {
                                                    navController.navigate("rollcall_classes")
                                                }
                                            }
                                        },
                                        onOpenClasses = { navController.navigate("classes") },
                                        onOpenAccount = { navController.navigate("account") }
                                    )
                                }
                                composable("classes") {
                                    val classesFlow = remember(vm) {
                                        vm.uiState.map { it.rosterState.originalClasses }.distinctUntilChanged()
                                    }
                                    val classes by classesFlow.collectAsStateWithLifecycle(initialValue = vm.uiState.value.rosterState.originalClasses)
                                    ClassListScreen(
                                        classes = classes,
                                        onSelectClass = { classId ->
                                            navController.navigate("students/$classId")
                                        }
                                    )
                                }
                                composable("rollcall_classes") {
                                    val classesFlow = remember(vm) {
                                        vm.uiState.map { it.rosterState.originalClasses }.distinctUntilChanged()
                                    }
                                    val classes by classesFlow.collectAsStateWithLifecycle(initialValue = vm.uiState.value.rosterState.originalClasses)
                                    ClassListScreen(
                                        classes = classes,
                                        title = "选择点名班级",
                                        onSelectClass = { classId ->
                                            navController.navigate("rollcall_students/$classId")
                                        }
                                    )
                                }
                                composable("rollcall_students/{classId}") { entry ->
                                    val classId = entry.arguments?.getString("classId").orEmpty()
                                    val rosterFlow = remember(vm) {
                                        vm.uiState.map { it.rosterState }.distinctUntilChanged()
                                    }
                                    val roster by rosterFlow.collectAsStateWithLifecycle(initialValue = vm.uiState.value.rosterState)
                                    val cls = remember(roster.originalClasses, classId) {
                                        if (classId == "_replace") null else roster.originalClasses.find { it.classId == classId }
                                    }
                                    RollCallTargetScreen(
                                        classInfo = cls,
                                        rosterState = roster,
                                        onSelectTarget = { targetClassId, name ->
                                            vm.setNextRollCall(targetClassId, name)
                                        },
                                        onClearTarget = { vm.clearNextRollCall() }
                                    )
                                }
                                composable("students/{classId}") { entry ->
                                    val classId = entry.arguments?.getString("classId").orEmpty()
                                    val rosterFlow = remember(vm) {
                                        vm.uiState.map { it.rosterState }.distinctUntilChanged()
                                    }
                                    val roster by rosterFlow.collectAsStateWithLifecycle(initialValue = vm.uiState.value.rosterState)
                                    val cls = remember(roster.originalClasses, classId) {
                                        roster.originalClasses.find { it.classId == classId }
                                    }
                                    if (cls != null) {
                                        StudentManageScreen(
                                            classInfo = cls,
                                            modifyConfig = roster.modifyConfig[classId]
                                                ?: ClassModifyConfig(),
                                            onToggleDelete = { vm.toggleDeleteStudent(classId, it) },
                                            onAddStudent = { vm.addStudent(classId, it) },
                                            onResetClass = { vm.resetClass(classId) }
                                        )
                                    }
                                }
                                composable("account") {
                                    val userFlow = remember(vm) {
                                        vm.uiState.map { it.user }.distinctUntilChanged()
                                    }
                                    val user by userFlow.collectAsStateWithLifecycle(initialValue = vm.uiState.value.user)
                                    AccountScreen(
                                        user = user,
                                        onLogout = { vm.logout() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
