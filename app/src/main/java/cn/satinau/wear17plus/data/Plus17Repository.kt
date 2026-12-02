package cn.satinau.wear17plus.data

class Plus17Repository(
    private val api: SatinAuApi,
    private val store: TokenStore
) {
    val userFlow = store.userFlow
    val cachedStateFlow = store.cachedStateFlow

    suspend fun hasValidSession(): Boolean = store.getValidToken() != null

    suspend fun createQrSession(): QrCreateResponse = api.createQrSession()

    suspend fun pollQrStatus(sid: String, pollSecret: String, lastStatus: String): QrStatusResponse =
        api.pollQrStatus(sid, pollSecret, lastStatus)

    suspend fun completeLogin(token: String, initialUser: SatinAuUser?): SatinAuUser {
        val freshUser = runCatching { api.fetchUserInfo(token) }.getOrNull() ?: initialUser
            ?: SatinAuUser(nickname = "缎金用户")
        store.saveAuth(token, freshUser)
        return freshUser
    }

    suspend fun logout() {
        store.clearAuth()
    }

    suspend fun syncState(): Plus17State {
        val token = store.getValidToken() ?: throw UnauthorizedException()
        val remote = try {
            api.fetch17PlusState(token, since = 0L, wait = false)
        } catch (e: UnauthorizedException) {
            store.clearAuth()
            throw e
        }
        if (remote.changed && remote.updatedAt > 0L) {
            store.saveCachedState(remote)
            return remote
        }
        return remote
    }

    suspend fun waitForStateUpdate(since: Long): Plus17State {
        val token = store.getValidToken() ?: throw UnauthorizedException()
        val remote = try {
            api.fetch17PlusState(token, since = since, wait = true)
        } catch (e: UnauthorizedException) {
            store.clearAuth()
            throw e
        }
        if (remote.changed && remote.updatedAt > 0L) {
            store.saveCachedState(remote)
        }
        return remote
    }

    suspend fun updateState(patch: Plus17PatchRequest): Plus17State {
        val token = store.getValidToken() ?: throw UnauthorizedException()
        val resp = try {
            api.patch17PlusState(token, patch)
        } catch (e: UnauthorizedException) {
            store.clearAuth()
            throw e
        }
        val next = resp.state ?: syncState()
        store.saveCachedState(next)
        return next
    }
}
