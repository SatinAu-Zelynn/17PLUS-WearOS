package cn.satinau.plus17wear.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cn.satinau.plus17wear.data.ClassModifyConfig
import cn.satinau.plus17wear.data.NextRollCallTarget
import cn.satinau.plus17wear.data.Plus17PatchRequest
import cn.satinau.plus17wear.data.Plus17Repository
import cn.satinau.plus17wear.data.Plus17State
import cn.satinau.plus17wear.data.SatinAuApi
import cn.satinau.plus17wear.data.SatinAuUser
import cn.satinau.plus17wear.data.TokenStore
import cn.satinau.plus17wear.data.UnauthorizedException
import cn.satinau.plus17wear.ui.particle.CloudRenderState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val isCheckingAuth: Boolean = true,
    val isLoggedIn: Boolean = false,
    val user: SatinAuUser? = null,
    // 粒子云登录态
    val qrSid: String? = null,
    val qrProof: String? = null,
    val cloudState: CloudRenderState = CloudRenderState.LOADING,
    val qrPrompt: String = "正在生成粒子云...",
    // 17PLUS 远程名单状态
    val rosterState: Plus17State = Plus17State(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository by lazy {
        Plus17Repository(SatinAuApi(), TokenStore(getApplication()))
    }
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var qrPollJob: Job? = null
    private var realtimeSyncJob: Job? = null

    init {
        bootstrap()
    }

    private fun bootstrap() {
        viewModelScope.launch {
            // 将 OkHttpClient/TokenStore 首次构建与本地会话检查移至后台 IO 线程，避免冷启动首帧阻塞
            val valid = withContext(Dispatchers.IO) {
                repository.hasValidSession()
            }
            launch {
                repository.userFlow.collect { user ->
                    _uiState.update { it.copy(user = user) }
                }
            }
            launch {
                repository.cachedStateFlow.collect { state ->
                    _uiState.update { it.copy(rosterState = state) }
                }
            }
            _uiState.update { it.copy(isCheckingAuth = false, isLoggedIn = valid) }
            if (valid) {
                syncNow()
                startRealtimeSyncLoop()
            } else {
                startQrLoginSession()
            }
        }
    }

    private fun startRealtimeSyncLoop() {
        if (realtimeSyncJob?.isActive == true) return
        realtimeSyncJob = viewModelScope.launch {
            while (isActive && _uiState.value.isLoggedIn) {
                try {
                    val since = _uiState.value.rosterState.updatedAt
                    val remote = repository.waitForStateUpdate(since)
                    if (remote.changed && remote.updatedAt > _uiState.value.rosterState.updatedAt) {
                        _uiState.update {
                            it.copy(
                                rosterState = remote,
                                statusMessage = "实时已同步"
                            )
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: UnauthorizedException) {
                    handleUnauthorized()
                    return@launch
                } catch (_: Exception) {
                    delay(3000)
                }
            }
        }
    }

    fun startQrLoginSession() {
        realtimeSyncJob?.cancel()
        qrPollJob?.cancel()
        qrPollJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    qrSid = null,
                    qrProof = null,
                    cloudState = CloudRenderState.LOADING,
                    qrPrompt = "正在连接账号中心..."
                )
            }
            try {
                val session = repository.createQrSession()
                _uiState.update {
                    it.copy(
                        qrSid = session.sid,
                        qrProof = session.opticalProof,
                        cloudState = CloudRenderState.PENDING,
                        qrPrompt = "手机端打开 account.satinau.cn，点击「扫码登录」对准上方粒子云"
                    )
                }

                var lastStatus = "pending"
                while (isActive) {
                    val res = runCatching {
                        repository.pollQrStatus(session.sid, session.pollSecret, lastStatus)
                    }.getOrNull()

                    if (res == null) {
                        delay(1000)
                        continue
                    }

                    when (res.status) {
                        "scanned" -> {
                            lastStatus = "scanned"
                            val nick = res.user?.nickname.orEmpty()
                            _uiState.update {
                                it.copy(
                                    cloudState = CloudRenderState.SCANNED,
                                    qrPrompt = if (nick.isNotBlank()) "已扫描 · $nick" else "请在手机确认"
                                )
                            }
                        }
                        "confirmed" -> {
                            val token = res.token ?: continue
                            _uiState.update {
                                it.copy(
                                    cloudState = CloudRenderState.CONFIRMED,
                                    qrPrompt = "扫码成功"
                                )
                            }
                            repository.completeLogin(token, res.user)
                            delay(1200) // 展示完整 3D 立体勾动画后进入主控台
                            _uiState.update { it.copy(isLoggedIn = true) }
                            syncNow()
                            startRealtimeSyncLoop()
                            return@launch
                        }
                        "cancelled", "expired" -> {
                            _uiState.update {
                                it.copy(
                                    qrPrompt = if (res.status == "cancelled") "已取消，刷新中..." else "已过期，刷新中..."
                                )
                            }
                            delay(800)
                            startQrLoginSession()
                            return@launch
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cloudState = CloudRenderState.LOADING,
                        qrPrompt = "网络异常，点按重试"
                    )
                }
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, statusMessage = null) }
            try {
                val state = repository.syncState()
                _uiState.update {
                    it.copy(
                        rosterState = state,
                        isSyncing = false,
                        statusMessage = "已同步"
                    )
                }
            } catch (e: UnauthorizedException) {
                handleUnauthorized()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSyncing = false, statusMessage = e.message ?: "同步失败")
                }
            }
        }
    }

    fun toggleEnableCustom(enabled: Boolean) {
        patchRemote(Plus17PatchRequest(enableCustom = enabled))
    }

    fun switchMode(mode: String) {
        patchRemote(Plus17PatchRequest(mode = mode))
    }

    fun toggleDeleteStudent(classId: String, studentName: String) {
        val currentMap = _uiState.value.rosterState.modifyConfig.toMutableMap()
        val cfg = currentMap[classId] ?: ClassModifyConfig()
        val nextDel = cfg.del.toMutableList()
        if (nextDel.contains(studentName)) {
            nextDel.remove(studentName)
        } else {
            nextDel.add(studentName)
        }
        currentMap[classId] = cfg.copy(del = nextDel)
        patchRemote(Plus17PatchRequest(modifyConfig = currentMap))
    }

    fun renameStudent(classId: String, originalName: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val currentMap = _uiState.value.rosterState.modifyConfig.toMutableMap()
        val cfg = currentMap[classId] ?: ClassModifyConfig()
        val nextRename = cfg.rename.toMutableMap()
        if (trimmed == originalName) {
            nextRename.remove(originalName)
        } else {
            nextRename[originalName] = trimmed
        }
        currentMap[classId] = cfg.copy(rename = nextRename)
        patchRemote(Plus17PatchRequest(modifyConfig = currentMap))
    }

    fun addStudent(classId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val currentMap = _uiState.value.rosterState.modifyConfig.toMutableMap()
        val cfg = currentMap[classId] ?: ClassModifyConfig()
        currentMap[classId] = cfg.copy(add = cfg.add + trimmed)
        patchRemote(Plus17PatchRequest(modifyConfig = currentMap))
    }

    fun resetClass(classId: String) {
        val currentMap = _uiState.value.rosterState.modifyConfig.toMutableMap()
        currentMap[classId] = ClassModifyConfig()
        patchRemote(Plus17PatchRequest(modifyConfig = currentMap))
    }

    fun setNextRollCall(classId: String, studentName: String) {
        val trimmed = studentName.trim()
        if (trimmed.isEmpty()) return
        patchRemote(
            patch = Plus17PatchRequest(
                nextRollCall = NextRollCallTarget(
                    classId = classId,
                    name = trimmed,
                    updatedAt = System.currentTimeMillis()
                )
            ),
            successMessage = "已锁定：$trimmed"
        )
    }

    fun clearNextRollCall() {
        patchRemote(
            patch = Plus17PatchRequest(clearNextRollCall = true),
            successMessage = "已恢复随机"
        )
    }

    private fun patchRemote(
        patch: Plus17PatchRequest,
        successMessage: String = "已实时下发"
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            try {
                val updated = repository.updateState(patch)
                _uiState.update {
                    it.copy(rosterState = updated, isSyncing = false, statusMessage = successMessage)
                }
            } catch (e: UnauthorizedException) {
                handleUnauthorized()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSyncing = false, statusMessage = e.message ?: "下发失败")
                }
            }
        }
    }

    fun logout() {
        realtimeSyncJob?.cancel()
        qrPollJob?.cancel()
        viewModelScope.launch {
            repository.logout()
            _uiState.update { it.copy(isLoggedIn = false, user = null) }
            startQrLoginSession()
        }
    }

    private fun handleUnauthorized() {
        realtimeSyncJob?.cancel()
        _uiState.update { it.copy(isLoggedIn = false, isSyncing = false, statusMessage = "登录已过期") }
        startQrLoginSession()
    }

    override fun onCleared() {
        realtimeSyncJob?.cancel()
        qrPollJob?.cancel()
        super.onCleared()
    }
}
