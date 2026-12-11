package com.example.data.auth

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.model.AccountStatus
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.remote.ApiHttpException
import com.example.data.remote.AuthResponseDto
import com.example.data.remote.MadaImmoApiClient
import com.example.data.remote.ProfileUpdateRequestDto
import com.example.data.remote.RegisterRequestDto
import com.example.data.remote.UserDto
import com.example.di.DatabaseModule
import com.example.notifications.FcmTokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class AuthRepository(
    context: Context,
    private val apiClient: MadaImmoApiClient = DatabaseModule.provideApiClient(context),
    private val fcmTokenManager: FcmTokenManager = DatabaseModule.provideFcmTokenManager(context)
) {
    private val database: AppDatabase = DatabaseModule.provideDatabase(context)
    private val userDao = database.userDao()
    private val securityDao = database.securityDao()
    val securityManager = ServerSecurityManager(userDao, securityDao)
    private val dataStoreStorage: DataStoreTokenStorage = DatabaseModule.provideTokenStorage(context)

    private val _authenticatedUser = MutableStateFlow<User?>(null)
    val authenticatedUser: Flow<User?> = _authenticatedUser.asStateFlow()

    private val _isSessionInitialized = MutableStateFlow(false)
    val isSessionInitialized: Flow<Boolean> = _isSessionInitialized.asStateFlow()

    suspend fun initializeSession(): User? = withContext(Dispatchers.IO) {
        val accessToken = dataStoreStorage.getAccessToken()
        val refreshToken = dataStoreStorage.getRefreshToken()
        val savedUserId = dataStoreStorage.getSavedUserId()

        if (savedUserId != null && !accessToken.isNullOrBlank()) {
            val remoteMe = apiClient.getMe()
            if (remoteMe.isSuccess) {
                val dto = remoteMe.getOrThrow()
                val syncedUser = upsertUserFromDto(dto)
                if (!syncedUser.isSuspended) {
                    _authenticatedUser.value = syncedUser
                    _isSessionInitialized.value = true
                    val accountKey = syncedUser.toFcmAccountKey()
                    runCatching { fcmTokenManager.flushPendingRevocation(currentAccountKey = accountKey) }
                    runCatching { fcmTokenManager.syncTokenIfAuthenticated(accountKey) }
                    return@withContext syncedUser
                }
            } else {
                val err = remoteMe.exceptionOrNull()
                if (err is ApiHttpException && (err.statusCode == 401 || err.statusCode == 403)) {
                    dataStoreStorage.clearSession()
                    _authenticatedUser.value = null
                    _isSessionInitialized.value = true
                    runCatching { fcmTokenManager.flushPendingRevocation(currentAccountKey = null) }
                    return@withContext null
                }

                if (MadaImmoApiClient.isConnectivityFailure(err)) {
                    val accessPayload = JwtManager.verifyAndDecode(accessToken)
                    val cachedUser = userDao.getUserByIdSync(savedUserId)
                    if (cachedUser != null && !cachedUser.isSuspended && (accessPayload != null || !refreshToken.isNullOrBlank())) {
                        _authenticatedUser.value = cachedUser
                        _isSessionInitialized.value = true
                        return@withContext cachedUser
                    }
                }
            }
        }

        if (!refreshToken.isNullOrBlank()) {
            val refreshResult = refreshToken(refreshToken)
            if (refreshResult.isSuccess) {
                val user = refreshResult.getOrNull()?.user
                if (user != null) {
                    _authenticatedUser.value = user
                    _isSessionInitialized.value = true
                    val accountKey = user.toFcmAccountKey()
                    runCatching { fcmTokenManager.flushPendingRevocation(currentAccountKey = accountKey) }
                    runCatching { fcmTokenManager.syncTokenIfAuthenticated(accountKey) }
                    return@withContext user
                }
            }
        }

        dataStoreStorage.clearSession()
        _authenticatedUser.value = null
        _isSessionInitialized.value = true
        runCatching { fcmTokenManager.flushPendingRevocation(currentAccountKey = null) }
        null
    }

    suspend fun login(request: LoginRequest): Result<AuthResult> = withContext(Dispatchers.IO) {
        val cleanEmail = request.email.trim().lowercase()
        if (cleanEmail.isBlank() || request.password.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Email et mot de passe requis."))
        }

        val previousUserId = dataStoreStorage.getSavedUserId()
        val remoteResult = apiClient.login(cleanEmail, request.password)
        if (remoteResult.isSuccess) {
            val authDto = remoteResult.getOrThrow()
            val syncedUser = upsertUserFromDto(authDto.user, rawPasswordForOfflineCache = request.password)
            val tokens = authDto.toLocalTokens()
            dataStoreStorage.saveTokens(tokens, syncedUser)
            if (previousUserId != null && previousUserId != syncedUser.id) {
                dataStoreStorage.saveLastSyncAtMillis(0L)
            }
            _authenticatedUser.value = syncedUser
            val accountKey = syncedUser.toFcmAccountKey()
            runCatching { fcmTokenManager.flushPendingRevocation(currentAccountKey = accountKey) }
            runCatching { fcmTokenManager.syncTokenIfAuthenticated(accountKey) }
            return@withContext Result.success(AuthResult(user = syncedUser, tokens = tokens))
        }

        val remoteError = remoteResult.exceptionOrNull()
        if (!MadaImmoApiClient.isConnectivityFailure(remoteError)) {
            return@withContext Result.failure(remoteError ?: IllegalStateException("Échec de connexion"))
        }

        // Fallback hors-ligne uniquement en cas d'indisponibilité réseau
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("Identifiants incorrects. Aucun compte avec cet email."))

        if (user.isSuspended) {
            return@withContext Result.failure(IllegalStateException("Ce compte a été suspendu par un administrateur."))
        }

        val passwordMatches = JwtManager.verifyPassword(request.password, user.passwordHash)

        if (!passwordMatches) {
            return@withContext Result.failure(IllegalArgumentException("Mot de passe incorrect."))
        }

        val tokens = JwtManager.generateTokens(user)
        dataStoreStorage.saveTokens(tokens, user)
        if (previousUserId != null && previousUserId != user.id) {
            dataStoreStorage.saveLastSyncAtMillis(0L)
        }
        _authenticatedUser.value = user

        Result.success(AuthResult(user = user, tokens = tokens))
    }

    suspend fun register(request: RegisterRequest): Result<User> = withContext(Dispatchers.IO) {
        val cleanEmail = request.email.trim().lowercase()

        if (request.firstName.isBlank() || request.lastName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez renseigner votre prénom et nom."))
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            return@withContext Result.failure(IllegalArgumentException("Adresse email invalide."))
        }
        if (request.password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Le mot de passe doit comporter au moins 6 caractères."))
        }
        if (request.role == UserRole.ADMIN) {
            securityManager.recordSecurityLog(
                userId = null,
                userEmail = cleanEmail,
                userRole = "ADMIN",
                action = "ROLE_ESCALATION_ATTEMPT_REGISTER",
                resource = "/api/v1/auth/register",
                statusCode = 403,
                details = "Tentative d'inscription publique interdite avec le rôle ADMIN.",
                isThreat = true
            )
            return@withContext Result.failure(
                ForbiddenException("Accès refusé : la création publique d'un compte avec le rôle ADMIN est strictement interdite.", 403, UserRole.ADMIN)
            )
        }

        val remoteResult = apiClient.register(
            RegisterRequestDto(
                firstName = request.firstName.trim(),
                lastName = request.lastName.trim(),
                email = cleanEmail,
                phone = request.phone.trim(),
                password = request.password,
                role = request.role.name,
                agencyId = if (request.role == UserRole.AGENT) 1L else null
            )
        )
        if (remoteResult.isSuccess) {
            val synced = upsertUserFromDto(remoteResult.getOrThrow(), rawPasswordForOfflineCache = request.password)
            return@withContext Result.success(synced)
        }

        val remoteError = remoteResult.exceptionOrNull()
        if (!MadaImmoApiClient.isConnectivityFailure(remoteError)) {
            return@withContext Result.failure(remoteError ?: IllegalStateException("Échec d'inscription"))
        }

        val existing = userDao.getUserByEmail(cleanEmail)
        if (existing != null) {
            return@withContext Result.failure(IllegalArgumentException("Un compte existe déjà avec cette adresse email."))
        }

        val passwordHash = JwtManager.hashPasswordSalted(request.password)
        val initialStatus = if (request.role == UserRole.USER) AccountStatus.ACTIVE else AccountStatus.PENDING_APPROVAL
        val newUser = User(
            id = 0,
            firstName = request.firstName.trim(),
            lastName = request.lastName.trim(),
            email = cleanEmail,
            phone = request.phone.trim(),
            passwordHash = passwordHash,
            role = request.role,
            accountStatus = initialStatus,
            photoUrl = "",
            emailVerified = true,
            isSuspended = false,
            agencyId = if (request.role == UserRole.AGENT) 1L else null,
            syncStatus = "PENDING_CREATE"
        )

        val newId = userDao.insertUser(newUser)
        val persistedUser = newUser.copy(id = newId)

        Result.success(persistedUser)
    }

    suspend fun updateUserProfile(userId: Long, firstName: String, lastName: String, phone: String, bio: String): Result<User> = withContext(Dispatchers.IO) {
        if (firstName.isBlank() || lastName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Le prénom et le nom sont requis."))
        }

        val token = dataStoreStorage.getAccessToken()
        if (!token.isNullOrBlank()) {
            val remoteUpdate = apiClient.updateMe(
                ProfileUpdateRequestDto(
                    firstName = firstName.trim(),
                    lastName = lastName.trim(),
                    phone = phone.trim(),
                    bio = bio.trim()
                )
            )
            if (remoteUpdate.isSuccess) {
                val synced = upsertUserFromDto(remoteUpdate.getOrThrow())
                if (_authenticatedUser.value?.id == synced.id) {
                    _authenticatedUser.value = synced
                }
                return@withContext Result.success(synced)
            }
            val err = remoteUpdate.exceptionOrNull()
            if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Échec de mise à jour du profil."))
            }
        }

        userDao.updateUserProfile(userId, firstName.trim(), lastName.trim(), phone.trim(), bio.trim())
        val updated = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(IllegalStateException("Utilisateur introuvable."))
        if (_authenticatedUser.value?.id == userId) {
            _authenticatedUser.value = updated
        }
        Result.success(updated)
    }

    suspend fun updateUserPhoto(userId: Long, photoUrl: String): Result<User> = withContext(Dispatchers.IO) {
        val token = dataStoreStorage.getAccessToken()
        val current = userDao.getUserByIdSync(userId)
        if (!token.isNullOrBlank() && current != null && !photoUrl.startsWith("file://")) {
            val remoteUpdate = apiClient.updateMe(
                ProfileUpdateRequestDto(
                    firstName = current.firstName,
                    lastName = current.lastName,
                    phone = current.phone,
                    bio = current.bio,
                    photoUrl = photoUrl
                )
            )
            if (remoteUpdate.isSuccess) {
                val synced = upsertUserFromDto(remoteUpdate.getOrThrow())
                if (_authenticatedUser.value?.id == synced.id) {
                    _authenticatedUser.value = synced
                }
                return@withContext Result.success(synced)
            }
            val err = remoteUpdate.exceptionOrNull()
            if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Échec de mise à jour de la photo."))
            }
        }
        userDao.updateUserPhoto(userId, photoUrl)
        val updated = userDao.getUserByIdSync(userId) ?: return@withContext Result.failure(IllegalStateException("Utilisateur introuvable."))
        if (_authenticatedUser.value?.id == userId) {
            _authenticatedUser.value = updated
        }
        Result.success(updated)
    }

    suspend fun uploadProfilePhotoBytes(
        userId: Long,
        fileName: String,
        bytes: ByteArray,
        localFallbackUrl: String
    ): Result<User> = withContext(Dispatchers.IO) {
        val token = dataStoreStorage.getAccessToken()
        if (!token.isNullOrBlank()) {
            val remote = apiClient.uploadMyPhoto(fileName, bytes)
            if (remote.isSuccess) {
                val dto = remote.getOrThrow()
                val resolvedDto = dto.copy(photoUrl = apiClient.resolveMediaUrl(dto.photoUrl))
                val synced = upsertUserFromDto(resolvedDto)
                if (_authenticatedUser.value?.id == synced.id) {
                    _authenticatedUser.value = synced
                }
                return@withContext Result.success(synced)
            }
            val err = remote.exceptionOrNull()
            if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur lors du téléversement."))
            }
        }
        updateUserPhoto(userId, localFallbackUrl)
    }

    suspend fun approveUser(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank() && JwtManager.verifyAndDecode(token) != null) {
            securityManager.verifyAdminAccess(token, "APPROVE_USER", "/api/admin/users/approve")
        } else {
            val dbAdmin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(dbAdmin, "APPROVE_USER", "/api/admin/users/approve")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }

        val target = userDao.getUserByIdSync(targetUserId)
        val serverId = target?.serverId
        if (serverId != null && !dataStoreStorage.getAccessToken().isNullOrBlank()) {
            val remote = apiClient.approveUser(serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur."))
            }
        }

        userDao.updateUserStatus(targetUserId, AccountStatus.ACTIVE)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "ADMIN_USER_APPROVED",
            resource = "/api/admin/users/approve",
            statusCode = 200,
            details = "Compte utilisateur ID=$targetUserId validé avec succès par l'administrateur ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun rejectUser(adminId: Long, targetUserId: Long, token: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        val check = if (!token.isNullOrBlank() && JwtManager.verifyAndDecode(token) != null) {
            securityManager.verifyAdminAccess(token, "REJECT_USER", "/api/admin/users/reject")
        } else {
            val dbAdmin = userDao.getUserByIdSync(adminId)
            securityManager.verifyAdminUser(dbAdmin, "REJECT_USER", "/api/admin/users/reject")
        }
        if (check.isFailure) {
            return@withContext Result.failure(check.exceptionOrNull() ?: ForbiddenException())
        }

        val target = userDao.getUserByIdSync(targetUserId)
        val serverId = target?.serverId
        if (serverId != null && !dataStoreStorage.getAccessToken().isNullOrBlank()) {
            val remote = apiClient.rejectUser(serverId)
            val err = remote.exceptionOrNull()
            if (remote.isFailure && !MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Erreur serveur."))
            }
        }

        userDao.updateUserStatus(targetUserId, AccountStatus.REJECTED)
        securityManager.recordSecurityLog(
            userId = adminId,
            userEmail = check.getOrNull()?.email,
            userRole = "ADMIN",
            action = "ADMIN_USER_REJECTED",
            resource = "/api/admin/users/reject",
            statusCode = 200,
            details = "Compte utilisateur ID=$targetUserId rejeté par l'administrateur ID=$adminId.",
            isThreat = false
        )
        Result.success(Unit)
    }

    suspend fun refreshToken(refreshToken: String): Result<AuthResult> = withContext(Dispatchers.IO) {
        val remoteRefresh = apiClient.refresh(refreshToken)
        if (remoteRefresh.isSuccess) {
            val dto = remoteRefresh.getOrThrow()
            val syncedUser = upsertUserFromDto(dto.user)
            val tokens = dto.toLocalTokens()
            dataStoreStorage.saveTokens(tokens, syncedUser)
            _authenticatedUser.value = syncedUser
            return@withContext Result.success(AuthResult(user = syncedUser, tokens = tokens))
        }
        val err = remoteRefresh.exceptionOrNull()
        if (!MadaImmoApiClient.isConnectivityFailure(err)) {
            return@withContext Result.failure(err ?: IllegalArgumentException("Refresh token invalide ou expiré."))
        }

        val payload = JwtManager.verifyAndDecode(refreshToken)
            ?: return@withContext Result.failure(IllegalArgumentException("Refresh token invalide ou expiré."))

        if (payload.type != "refresh") {
            return@withContext Result.failure(IllegalArgumentException("Jeton non valide pour le rafraîchissement."))
        }

        val userId = payload.sub.toLongOrNull()
            ?: return@withContext Result.failure(IllegalArgumentException("Identifiant utilisateur invalide."))

        val user = userDao.getUserByIdSync(userId)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur introuvable."))

        if (user.isSuspended) {
            return@withContext Result.failure(IllegalStateException("Ce compte a été suspendu."))
        }

        val newTokens = JwtManager.generateTokens(user)
        dataStoreStorage.saveTokens(newTokens, user)
        _authenticatedUser.value = user

        Result.success(AuthResult(user = user, tokens = newTokens))
    }

    suspend fun getCurrentUser(): User? = withContext(Dispatchers.IO) {
        val token = dataStoreStorage.getAccessToken() ?: return@withContext null
        val savedUserId = dataStoreStorage.getSavedUserId()

        val localPayload = JwtManager.verifyAndDecode(token)
        if (localPayload != null) {
            val uid = localPayload.sub.toLongOrNull() ?: return@withContext null
            return@withContext userDao.getUserByIdSync(uid)?.takeIf { !it.isSuspended }
        }

        val remoteMe = apiClient.getMe()
        if (remoteMe.isSuccess) {
            val synced = upsertUserFromDto(remoteMe.getOrThrow())
            return@withContext synced.takeIf { !it.isSuspended }
        }

        val err = remoteMe.exceptionOrNull()
        if (MadaImmoApiClient.isConnectivityFailure(err) && savedUserId != null) {
            val cached = userDao.getUserByIdSync(savedUserId)
            if (cached != null && !cached.isSuspended && _authenticatedUser.value?.id == savedUserId) {
                return@withContext cached
            }
        }
        null
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val refreshToken = dataStoreStorage.getRefreshToken()
        val activeUser = _authenticatedUser.value ?: runCatching { getCurrentUser() }.getOrNull()
        val accountKey = activeUser?.toFcmAccountKey()
        val fcmRevoked = runCatching {
            fcmTokenManager.unregisterCurrentToken(
                accountKey = accountKey,
                refreshToken = refreshToken
            )
        }.getOrDefault(false)
        val cachedFcmToken = if (!fcmRevoked) fcmTokenManager.getCachedFcmToken() else null
        val deviceId = if (!fcmRevoked) fcmTokenManager.getOrCreateDeviceId() else null
        val logoutResult = runCatching {
            apiClient.logout(
                refreshToken = refreshToken,
                fcmToken = cachedFcmToken,
                deviceId = deviceId
            )
        }.getOrNull()
        if (!fcmRevoked && logoutResult?.isSuccess == true) {
            runCatching { fcmTokenManager.markPendingRevocationProcessed(accountKey) }
        }
        dataStoreStorage.clearSession()
        _authenticatedUser.value = null
    }

    suspend fun syncFcmToken(): Boolean = withContext(Dispatchers.IO) {
        val accountKey = _authenticatedUser.value?.toFcmAccountKey()
        fcmTokenManager.syncTokenIfAuthenticated(accountKey)
    }

    suspend fun flushPendingFcmRevocation(): Boolean = withContext(Dispatchers.IO) {
        val accountKey = _authenticatedUser.value?.toFcmAccountKey()
        fcmTokenManager.flushPendingRevocation(currentAccountKey = accountKey)
    }

    private fun User.toFcmAccountKey(): String = "${serverId ?: id}:${email.trim().lowercase()}"

    suspend fun requestEmailVerification(email: String? = null): Result<String> = withContext(Dispatchers.IO) {
        val targetEmail = email?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            ?: _authenticatedUser.value?.email
        val remote = apiClient.requestEmailVerification(targetEmail)
        if (remote.isSuccess) {
            Result.success(remote.getOrThrow().message)
        } else {
            Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Impossible d'envoyer le code de vérification."))
        }
    }

    suspend fun confirmEmailVerification(email: String, code: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val cleanCode = code.trim()
        if (cleanEmail.isBlank() || cleanCode.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Email et code OTP requis."))
        }
        val remote = apiClient.confirmEmailVerification(cleanEmail, cleanCode)
        if (remote.isSuccess) {
            val localUser = userDao.getUserByEmail(cleanEmail)
            if (localUser != null) {
                val updated = localUser.copy(emailVerified = true)
                userDao.updateUser(updated)
                if (_authenticatedUser.value?.id == updated.id) {
                    _authenticatedUser.value = updated
                }
            }
            Result.success(remote.getOrThrow().message)
        } else {
            Result.failure(remote.exceptionOrNull() ?: IllegalStateException("Code OTP invalide ou expiré."))
        }
    }

    suspend fun getAccessToken(): String? = dataStoreStorage.getAccessToken()

    suspend fun requestPasswordReset(email: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Veuillez saisir votre adresse email."))
        }

        val remote = apiClient.requestPasswordReset(cleanEmail)
        if (remote.isSuccess) {
            return@withContext Result.success(remote.getOrThrow().message)
        }
        val err = remote.exceptionOrNull()
        if (!MadaImmoApiClient.isConnectivityFailure(err)) {
            return@withContext Result.failure(err ?: IllegalStateException("Échec de réinitialisation."))
        }

        val user = userDao.getUserByEmail(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("Aucun compte n'est associé à cette adresse email."))

        if (user.isSuspended) {
            return@withContext Result.failure(IllegalStateException("Ce compte est suspendu. Contactez un administrateur."))
        }

        Result.success("Un code de réinitialisation sécurisé a été généré pour $cleanEmail.")
    }

    suspend fun resetPassword(email: String, newPassword: String, resetCode: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Le mot de passe doit comporter au moins 6 caractères."))
        }
        if (resetCode.isNotBlank()) {
            val remote = apiClient.confirmPasswordReset(cleanEmail, resetCode.trim(), newPassword)
            if (remote.isSuccess) {
                val user = userDao.getUserByEmail(cleanEmail)
                if (user != null) {
                    userDao.updateUserPassword(user.id, JwtManager.hashPasswordSalted(newPassword))
                }
                return@withContext Result.success(Unit)
            }
            val err = remote.exceptionOrNull()
            if (!MadaImmoApiClient.isConnectivityFailure(err)) {
                return@withContext Result.failure(err ?: IllegalStateException("Code de réinitialisation invalide."))
            }
        }

        val user = userDao.getUserByEmail(cleanEmail)
            ?: return@withContext Result.failure(IllegalArgumentException("Utilisateur introuvable."))

        val newHash = JwtManager.hashPasswordSalted(newPassword)
        userDao.updateUserPassword(user.id, newHash)
        Result.success(Unit)
    }

    private suspend fun upsertUserFromDto(
        dto: UserDto,
        rawPasswordForOfflineCache: String? = null
    ): User {
        val now = System.currentTimeMillis()
        val cleanEmail = dto.email.trim().lowercase()
        val existing = userDao.getUserByServerIdSync(dto.id) ?: userDao.getUserByEmail(cleanEmail)
        val cachedPasswordHash = when {
            !rawPasswordForOfflineCache.isNullOrBlank() -> JwtManager.hashPasswordSalted(rawPasswordForOfflineCache)
            else -> existing?.passwordHash.orEmpty()
        }
        val mapped = User(
            id = existing?.id ?: 0L,
            firstName = dto.firstName,
            lastName = dto.lastName,
            email = cleanEmail,
            phone = dto.phone,
            passwordHash = cachedPasswordHash,
            role = runCatching { UserRole.valueOf(dto.role) }.getOrDefault(UserRole.USER),
            accountStatus = runCatching { AccountStatus.valueOf(dto.accountStatus) }.getOrDefault(AccountStatus.ACTIVE),
            photoUrl = dto.photoUrl,
            bio = dto.bio,
            emailVerified = dto.emailVerified,
            isSuspended = dto.isSuspended,
            agencyId = dto.agencyId,
            idCardNumber = dto.idCardNumber,
            professionalLicense = dto.professionalLicense,
            verificationDocumentUrl = existing?.verificationDocumentUrl.orEmpty(),
            verificationStatus = dto.verificationStatus,
            verificationNotes = dto.verificationNotes,
            createdAt = if (dto.createdAtMillis > 0L) dto.createdAtMillis else (existing?.createdAt ?: now),
            serverId = dto.id,
            syncStatus = "SYNCED",
            lastSyncedAt = now
        )
        return if (existing == null) {
            val insertedId = userDao.insertUser(mapped)
            mapped.copy(id = insertedId)
        } else {
            userDao.updateUser(mapped)
            mapped
        }
    }

    private fun AuthResponseDto.toLocalTokens(): AuthTokens = AuthTokens(
        accessToken = tokens.accessToken,
        refreshToken = tokens.refreshToken,
        tokenType = tokens.tokenType,
        expiresIn = tokens.expiresIn
    )
}
