package cn.satinau.plus17wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import cn.satinau.plus17wear.data.ClassModifyConfig
import cn.satinau.plus17wear.ui.screens.AccountScreen
import cn.satinau.plus17wear.ui.screens.ClassListScreen
import cn.satinau.plus17wear.ui.screens.DashboardScreen
import cn.satinau.plus17wear.ui.screens.LoginScreen
import cn.satinau.plus17wear.ui.screens.StudentManageScreen
import cn.satinau.plus17wear.ui.theme.Plus17WearTheme
import cn.satinau.plus17wear.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Plus17WearTheme {
                val vm: MainViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                AppScaffold {
                    when {
                        uiState.isCheckingAuth -> {
                            // 校验本地登录态期间保持纯黑过渡，避免已登录冷启动闪现粒子云
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF04060A))
                            )
                        }
                        !uiState.isLoggedIn -> {
                            val loginNavController = rememberSwipeDismissableNavController()
                            SwipeDismissableNavHost(
                                navController = loginNavController,
                                startDestination = "login"
                            ) {
                                composable("login") {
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
                        else -> {
                            val navController = rememberSwipeDismissableNavController()
                            SwipeDismissableNavHost(
                                navController = navController,
                                startDestination = "dashboard"
                            ) {
                                composable("dashboard") {
                                    DashboardScreen(
                                        uiState = uiState,
                                        onToggleEnable = { vm.toggleEnableCustom(it) },
                                        onSwitchMode = { vm.switchMode(it) },
                                        onOpenClasses = { navController.navigate("classes") },
                                        onOpenAccount = { navController.navigate("account") },
                                        onSyncNow = { vm.syncNow() }
                                    )
                                }
                                composable("classes") {
                                    ClassListScreen(
                                        classes = uiState.rosterState.originalClasses,
                                        onSelectClass = { classId ->
                                            navController.navigate("students/$classId")
                                        }
                                    )
                                }
                                composable("students/{classId}") { entry ->
                                    val classId = entry.arguments?.getString("classId").orEmpty()
                                    val cls = uiState.rosterState.originalClasses.find { it.classId == classId }
                                    if (cls != null) {
                                        StudentManageScreen(
                                            classInfo = cls,
                                            modifyConfig = uiState.rosterState.modifyConfig[classId]
                                                ?: ClassModifyConfig(),
                                            onToggleDelete = { vm.toggleDeleteStudent(classId, it) },
                                            onAddStudent = { vm.addStudent(classId, it) },
                                            onResetClass = { vm.resetClass(classId) }
                                        )
                                    }
                                }
                                composable("account") {
                                    AccountScreen(
                                        user = uiState.user,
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
