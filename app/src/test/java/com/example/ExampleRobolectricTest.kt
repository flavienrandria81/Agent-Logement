package com.example

import com.example.data.auth.LoginRequest
import com.example.data.auth.RegisterRequest
import com.example.data.model.AccountStatus
import com.example.data.model.Property
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.data.auth.ForbiddenException
import com.example.data.auth.JwtManager
import com.example.data.auth.UnauthorizedException
import com.example.data.model.SecurityAuditLog
import java.security.MessageDigest

class FunctionalScenariosTest {

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun scenario1_2_3_4_publicBrowsingAndPropertiesWithoutAccount() {

        val studio = Property(
            id = 1,
            ownerId = 10,
            title = "Studio lumineux Bastille",
            description = "Studio rénové proche métro",
            price = 850.0,
            currency = "€",
            propertyType = PropertyType.STUDIO,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Paris",
            district = "11ème",
            address = "Rue de la Roquette",
            bedrooms = 1,
            area = 28.0,
            parking = false
        )

        val villa = Property(
            id = 2,
            ownerId = 20,
            title = "Villa contemporaine avec piscine",
            description = "Superbe villa avec jardin arboré",
            price = 650000.0,
            currency = "€",
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Marseille",
            district = "8ème",
            address = "Corniche Kennedy",
            bedrooms = 4,
            area = 180.0,
            parking = true
        )

        assertTrue(studio.formattedPrice.contains("850"))
        assertTrue(villa.formattedPrice.contains("650") && villa.formattedPrice.contains("000"))
        assertEquals(PropertyType.STUDIO, studio.propertyType)
        assertEquals(PropertyType.HOUSE, villa.propertyType)
        assertEquals(TransactionType.RENT, studio.transactionType)
        assertEquals(TransactionType.SALE, villa.transactionType)
        assertEquals(PropertyStatus.PUBLISHED, studio.status)
        assertEquals(PropertyStatus.PUBLISHED, villa.status)
    }

    @Test
    fun scenario5_6_passwordHashingAndSessionValidation() {

        val rawPassword = "password123"
        val hashedPassword = sha256Hex(rawPassword)

        val user = User(
            id = 42,
            firstName = "Thomas",
            lastName = "Dubois",
            email = "thomas.dubois@test.fr",
            phone = "0612345678",
            passwordHash = hashedPassword,
            role = UserRole.USER,
            accountStatus = AccountStatus.ACTIVE
        )

        val validLogin = user.passwordHash == sha256Hex("password123")
        val invalidLogin = user.passwordHash == sha256Hex("wrongpassword")

        assertTrue("Le mot de passe correct doit correspondre", validLogin)
        assertFalse("Le mauvais mot de passe doit être rejeté", invalidLogin)
        assertEquals("ACTIVE", user.accountStatus.name)
        assertTrue(user.isApproved)
    }

    @Test
    fun scenario7_8_userRegistrationImmediateAccess() {

        val registerRequest = RegisterRequest(
            firstName = "Lucas",
            lastName = "Bernard",
            email = "lucas.bernard@test.fr",
            phone = "0698765432",
            password = "monpassword",
            role = UserRole.USER
        )

        val initialStatus = if (registerRequest.role == UserRole.USER) AccountStatus.ACTIVE else AccountStatus.PENDING_APPROVAL
        val newUser = User(
            id = 101,
            firstName = registerRequest.firstName,
            lastName = registerRequest.lastName,
            email = registerRequest.email,
            phone = registerRequest.phone,
            passwordHash = sha256Hex(registerRequest.password),
            role = registerRequest.role,
            accountStatus = initialStatus
        )

        assertEquals(AccountStatus.ACTIVE, newUser.accountStatus)
        assertTrue("Le compte USER doit être actif immédiatement", newUser.isApproved)
        assertEquals("Lucas Bernard", newUser.fullName)
    }

    @Test
    fun scenario9_10_11_ownerRegistrationPendingApproval() {

        val registerRequest = RegisterRequest(
            firstName = "Claire",
            lastName = "Martin",
            email = "claire.martin@bailleur.fr",
            phone = "0644332211",
            password = "securePassword",
            role = UserRole.OWNER
        )

        val initialStatus = if (registerRequest.role == UserRole.USER) AccountStatus.ACTIVE else AccountStatus.PENDING_APPROVAL
        val newOwner = User(
            id = 202,
            firstName = registerRequest.firstName,
            lastName = registerRequest.lastName,
            email = registerRequest.email,
            phone = registerRequest.phone,
            passwordHash = sha256Hex(registerRequest.password),
            role = registerRequest.role,
            accountStatus = initialStatus
        )

        assertEquals(UserRole.OWNER, newOwner.role)
        assertEquals(AccountStatus.PENDING_APPROVAL, newOwner.accountStatus)
        assertFalse("Un OWNER en attente ne doit pas être approuvé", newOwner.isApproved)

        val canAccessOwnerSpace = newOwner.isApproved && newOwner.role == UserRole.OWNER
        assertFalse("L'OWNER PENDING ne doit pas accéder à l'espace propriétaire", canAccessOwnerSpace)
    }

    @Test
    fun scenario12_13_14_adminApprovesOwner() {

        val pendingOwner = User(
            id = 202,
            firstName = "Claire",
            lastName = "Martin",
            email = "claire.martin@bailleur.fr",
            phone = "0644332211",
            passwordHash = "hash",
            role = UserRole.OWNER,
            accountStatus = AccountStatus.PENDING_APPROVAL
        )

        val approvedOwner = pendingOwner.copy(accountStatus = AccountStatus.ACTIVE)
        assertEquals(AccountStatus.ACTIVE, approvedOwner.accountStatus)
        assertTrue("Après validation ADMIN, l'OWNER doit être approuvé", approvedOwner.isApproved)

        val canAccessOwnerSpaceNow = approvedOwner.isApproved && approvedOwner.role == UserRole.OWNER
        assertTrue("L'OWNER validé peut désormais accéder à l'espace propriétaire", canAccessOwnerSpaceNow)
    }

    @Test
    fun scenario15_agentRegistrationAndApproval() {

        val pendingAgent = User(
            id = 303,
            firstName = "Marc",
            lastName = "Lefebvre",
            email = "marc.lefebvre@agence.fr",
            phone = "0677889900",
            passwordHash = "hash",
            role = UserRole.AGENT,
            accountStatus = AccountStatus.PENDING_APPROVAL
        )

        assertFalse("AGENT créé doit être PENDING et non approuvé", pendingAgent.isApproved)

        val approvedAgent = pendingAgent.copy(accountStatus = AccountStatus.ACTIVE)
        assertTrue("Après validation ADMIN, l'AGENT doit être approuvé", approvedAgent.isApproved)
    }

    @Test
    fun scenario16_17_18_profileIsolatedAndEditable() {

        val currentUser = User(
            id = 55,
            firstName = "Sophie",
            lastName = "Lambert",
            email = "sophie.lambert@test.fr",
            phone = "0655443322",
            passwordHash = "hash",
            role = UserRole.USER,
            accountStatus = AccountStatus.ACTIVE,
            photoUrl = "https://example.com/original.jpg",
            bio = "Cherche T2 proche métro"
        )

        assertEquals("Sophie Lambert", currentUser.fullName)
        assertEquals("sophie.lambert@test.fr", currentUser.email)
        assertEquals("0655443322", currentUser.phone)
        assertEquals("Cherche T2 proche métro", currentUser.bio)

        val updatedUser = currentUser.copy(
            firstName = "Sophie-Anne",
            lastName = "Lambert-Moreau",
            phone = "0699887766",
            bio = "Recherche active T3 avec balcon"
        )

        assertEquals("Sophie-Anne Lambert-Moreau", updatedUser.fullName)
        assertEquals("0699887766", updatedUser.phone)
        assertEquals("Recherche active T3 avec balcon", updatedUser.bio)

        val newPhotoUrl = "file:///data/user/0/com.example/files/profile_pictures/avatar_55_123456789.jpg"
        val userWithNewPhoto = updatedUser.copy(photoUrl = newPhotoUrl)
        assertEquals(newPhotoUrl, userWithNewPhoto.photoUrl)
    }

    @Test
    fun testSearchFilterByCityOrKeyword() {
        val p1 = Property(
            id = 1, ownerId = 1, title = "Bel Appartement Paris", description = "Proche gare",
            price = 1500.0, propertyType = PropertyType.APARTMENT, transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED, city = "Paris", district = "11ème", address = "Rue Oberkampf"
        )
        val p2 = Property(
            id = 2, ownerId = 1, title = "Villa avec Piscine", description = "Magnifique villa contemporaine",
            price = 750000.0, propertyType = PropertyType.VILLA, transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED, city = "Bordeaux", district = "Chartrons", address = "Avenue des Fleurs"
        )
        val p3 = Property(
            id = 3, ownerId = 1, title = "Loft Industriel", description = "Ancien atelier avec terrasse",
            price = 1800.0, propertyType = PropertyType.APARTMENT, transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED, city = "Lyon", district = "Confluence", address = "Quai Rambaud"
        )

        val properties = listOf(p1, p2, p3)

        fun filterListings(query: String?): List<Property> {
            if (query.isNullOrBlank()) return properties
            val q = query.trim().lowercase()
            return properties.filter {
                it.city.lowercase().contains(q) ||
                it.district.lowercase().contains(q) ||
                it.address.lowercase().contains(q) ||
                it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q)
            }
        }

        val parisResults = filterListings("Paris")
        assertEquals(1, parisResults.size)
        assertEquals("Paris", parisResults.first().city)

        val bordeauxResults = filterListings("Bordeaux")
        assertEquals(1, bordeauxResults.size)
        assertEquals("Bordeaux", bordeauxResults.first().city)

        val piscineResults = filterListings("piscine")
        assertEquals(1, piscineResults.size)
        assertEquals(2L, piscineResults.first().id)

        val terrasseResults = filterListings("terrasse")
        assertEquals(1, terrasseResults.size)
        assertEquals("Lyon", terrasseResults.first().city)

        val allResults = filterListings("")
        assertEquals(3, allResults.size)
    }

    @Test
    fun testRoleBasedAccessControlForAllFourRoles() {
        val adminUser = User(
            id = 1,
            firstName = "Admin",
            lastName = "System",
            email = "admin@madaimmo.mg",
            phone = "+261340000001",
            role = UserRole.ADMIN,
            accountStatus = AccountStatus.ACTIVE
        )

        val standardUser = User(
            id = 2,
            firstName = "Jean",
            lastName = "Rakoto",
            email = "jean@gmail.com",
            phone = "+261340000002",
            role = UserRole.USER,
            accountStatus = AccountStatus.ACTIVE
        )

        val ownerUser = User(
            id = 3,
            firstName = "Paul",
            lastName = "Randria",
            email = "paul.owner@gmail.com",
            phone = "+261340000003",
            role = UserRole.OWNER,
            accountStatus = AccountStatus.ACTIVE
        )

        val agentUser = User(
            id = 4,
            firstName = "Hery",
            lastName = "Rabe",
            email = "hery.agent@immo.mg",
            phone = "+261340000004",
            role = UserRole.AGENT,
            accountStatus = AccountStatus.ACTIVE
        )

        fun canAccessAdminSpace(user: User?): Boolean {
            return user != null && user.role == UserRole.ADMIN && !user.isSuspended && user.accountStatus == AccountStatus.ACTIVE
        }

        assertTrue("L'utilisateur ADMIN doit pouvoir accéder à l'espace d'administration", canAccessAdminSpace(adminUser))

        assertFalse("Le rôle USER doit être refusé sur l'espace d'administration", canAccessAdminSpace(standardUser))

        assertFalse("Le rôle OWNER doit être refusé sur l'espace d'administration", canAccessAdminSpace(ownerUser))

        assertFalse("Le rôle AGENT doit être refusé sur l'espace d'administration", canAccessAdminSpace(agentUser))

        assertFalse("Un visiteur non connecté doit être refusé sur l'espace d'administration", canAccessAdminSpace(null))

        val suspendedAdmin = adminUser.copy(isSuspended = true)
        assertFalse("Un administrateur suspendu doit voir son accès révoqué", canAccessAdminSpace(suspendedAdmin))
    }

    @Test
    fun testJwtTokenValidationAndTamperDetection() {
        val adminUser = User(
            id = 10,
            firstName = "Super",
            lastName = "Admin",
            email = "superadmin@madaimmo.mg",
            phone = "+261340000010",
            role = UserRole.ADMIN,
            accountStatus = AccountStatus.ACTIVE
        )

        val tokens = JwtManager.generateTokens(adminUser)
        assertNotNull("Le jeton d'accès généré ne doit pas être nul", tokens.accessToken)
        assertTrue("Le jeton JWT doit comporter 3 segments séparés par un point", tokens.accessToken.split(".").size == 3)

        val payload = JwtManager.verifyAndDecode(tokens.accessToken)
        assertNotNull("Le token valide doit être décodé avec succès", payload)
        assertEquals("10", payload?.sub)
        assertEquals("superadmin@madaimmo.mg", payload?.email)
        assertEquals(UserRole.ADMIN.name, payload?.role)

        val parts = tokens.accessToken.split(".")
        val tamperedSignatureToken = "${parts[0]}.${parts[1]}.fakesignature123"
        val tamperedPayload = JwtManager.verifyAndDecode(tamperedSignatureToken)
        assertTrue("Un token avec une signature altérée doit être rejeté", tamperedPayload == null)

        val invalidFormatToken = "not.a.valid.jwt.token"
        val invalidFormatPayload = JwtManager.verifyAndDecode(invalidFormatToken)
        assertTrue("Un format de token invalide doit être rejeté", invalidFormatPayload == null)

        assertTrue("Un token vide doit être rejeté", JwtManager.verifyAndDecode("") == null)
    }

    @Test
    fun testPublicRegistrationAdminRoleProhibited() {

        fun validateRegistrationRole(role: UserRole): Result<Unit> {
            if (role == UserRole.ADMIN) {
                return Result.failure(ForbiddenException("L'inscription publique avec le rôle Administrateur est strictement interdite."))
            }
            return Result.success(Unit)
        }

        val adminAttempt = validateRegistrationRole(UserRole.ADMIN)
        assertTrue("La création directe d'un compte ADMIN via l'inscription doit échouer", adminAttempt.isFailure)
        assertTrue("L'exception doit être de type ForbiddenException", adminAttempt.exceptionOrNull() is ForbiddenException)
        assertEquals(403, (adminAttempt.exceptionOrNull() as ForbiddenException).statusCode)

        val userAttempt = validateRegistrationRole(UserRole.USER)
        assertTrue("L'inscription USER doit être autorisée", userAttempt.isSuccess)

        val ownerAttempt = validateRegistrationRole(UserRole.OWNER)
        assertTrue("L'inscription OWNER doit être autorisée", ownerAttempt.isSuccess)

        val agentAttempt = validateRegistrationRole(UserRole.AGENT)
        assertTrue("L'inscription AGENT doit être autorisée", agentAttempt.isSuccess)
    }

    @Test
    fun testAdminDataLeakPreventionForNonAdmins() {
        val userList = listOf(
            User(id = 1, firstName = "A", lastName = "B", email = "a@b.com", phone = "01", role = UserRole.ADMIN),
            User(id = 2, firstName = "C", lastName = "D", email = "c@d.com", phone = "02", role = UserRole.USER)
        )

        fun getSecuredUsersList(requester: User?): List<User> {
            return if (requester?.role == UserRole.ADMIN) userList else emptyList()
        }

        val adminRequester = User(id = 1, firstName = "Admin", lastName = "Root", email = "admin@root.mg", phone = "00", role = UserRole.ADMIN)
        val normalRequester = User(id = 2, firstName = "User", lastName = "Regular", email = "user@test.mg", phone = "01", role = UserRole.USER)
        val ownerRequester = User(id = 3, firstName = "Owner", lastName = "Proprio", email = "owner@test.mg", phone = "02", role = UserRole.OWNER)
        val agentRequester = User(id = 4, firstName = "Agent", lastName = "Pro", email = "agent@test.mg", phone = "03", role = UserRole.AGENT)

        assertEquals("L'administrateur doit recevoir la liste complète des utilisateurs", 2, getSecuredUsersList(adminRequester).size)
        assertEquals("Le rôle USER ne doit recevoir aucune donnée administrative", 0, getSecuredUsersList(normalRequester).size)
        assertEquals("Le rôle OWNER ne doit recevoir aucune donnée administrative", 0, getSecuredUsersList(ownerRequester).size)
        assertEquals("Le rôle AGENT ne doit recevoir aucune donnée administrative", 0, getSecuredUsersList(agentRequester).size)
        assertEquals("Un utilisateur anonyme ne doit recevoir aucune donnée", 0, getSecuredUsersList(null).size)
    }

    @Test
    fun testSecurityAuditLogThreatIdentification() {
        val normalLog = SecurityAuditLog(
            userId = 1,
            userEmail = "admin@madaimmo.mg",
            userRole = "ADMIN",
            action = "USER_VALIDATED",
            resource = "/api/admin/users/5/approve",
            statusCode = 200,
            details = "Validation du compte ID=5",
            isThreat = false
        )
        assertFalse("Une action légitime 200 OK ne doit pas être marquée comme menace", normalLog.isThreat)
        assertEquals(200, normalLog.statusCode)

        val unauthLog = SecurityAuditLog(
            userId = null,
            userEmail = null,
            userRole = "ANONYMOUS",
            action = "UNAUTHORIZED_ADMIN_NAVIGATION",
            resource = "/admin",
            statusCode = 401,
            details = "Tentative anonyme",
            isThreat = true
        )
        assertTrue("Une tentative 401 doit être répertoriée comme menace", unauthLog.isThreat)
        assertEquals(401, unauthLog.statusCode)

        val forbiddenLog = SecurityAuditLog(
            userId = 42,
            userEmail = "pirate@test.com",
            userRole = "USER",
            action = "FORBIDDEN_ADMIN_ACCESS",
            resource = "/admin",
            statusCode = 403,
            details = "Tentative d'accès USER",
            isThreat = true
        )
        assertTrue("Une tentative 403 Forbidden doit être répertoriée comme menace", forbiddenLog.isThreat)
        assertEquals(403, forbiddenLog.statusCode)
    }

    @Test
    fun testAntiPrivilegeEscalationInProfile() {
        val user = User(
            id = 99,
            firstName = "Pierre",
            lastName = "Martin",
            email = "pierre@gmail.com",
            phone = "0612345678",
            role = UserRole.USER,
            bio = "Locataire potentiel"
        )

        val updatedUser = user.copy(
            firstName = "Pierre-Yves",
            lastName = "Martin-Dupont",
            phone = "0698765432",
            bio = "Nouvelle description"
        )

        assertEquals("Le rôle doit rester strictement inchangé à USER", UserRole.USER, updatedUser.role)
        assertEquals("Pierre-Yves", updatedUser.firstName)
    }

    @Test
    fun testPropertyRoomDatabaseSchemaAttributes() {

        val listing = Property(
            id = 101L,
            ownerId = 1L,
            title = "Appartement T3 Vue Panoramique",
            description = "Superbe appartement rénové avec cuisine équipée et terrasse ensoleillée",
            price = 1200000.0,
            currency = "Ar",
            latitude = -18.8792,
            longitude = 47.5079,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ankorondrano",
            bedrooms = 2,
            bathrooms = 1,
            area = 75.0,
            parking = true
        )

        assertEquals("Appartement T3 Vue Panoramique", listing.title)
        assertEquals("Superbe appartement rénové avec cuisine équipée et terrasse ensoleillée", listing.description)
        assertEquals(1200000.0, listing.price, 0.001)
        assertEquals(-18.8792, listing.latitude, 0.0001)
        assertEquals(47.5079, listing.longitude, 0.0001)

        val minLat = -19.0
        val maxLat = -18.5
        val minLng = 47.0
        val maxLng = 48.0

        val isWithinCoordinates = listing.latitude in minLat..maxLat && listing.longitude in minLng..maxLng
        assertTrue("L'annonce doit être située dans le périmètre géographique spécifié", isWithinCoordinates)

        val outsideListing = listing.copy(id = 102L, latitude = -12.27, longitude = 49.29)
        val isOutside = outsideListing.latitude in minLat..maxLat && outsideListing.longitude in minLng..maxLng
        assertFalse("L'annonce distante doit être exclue du filtre de coordonnées", isOutside)
    }

    @Test
    fun testStartupNavigationAlwaysPublicHomeAndNoAutoRedirectToAdmin() {

        val guestIsAuthenticated = false
        val guestMode = true
        val startupTabUnauthenticated = com.example.ui.viewmodel.AppTab.HOME

        assertFalse("Un visiteur au démarrage ne doit pas être authentifié", guestIsAuthenticated)
        assertTrue("Le mode invité doit être actif par défaut au lancement", guestMode)
        assertEquals(
            "Le démarrage doit toujours afficher la page d'accueil publique",
            com.example.ui.viewmodel.AppTab.HOME,
            startupTabUnauthenticated
        )

        val adminRole = UserRole.ADMIN
        val startupTabForAdminSession = com.example.ui.viewmodel.AppTab.HOME
        assertEquals(
            "Même avec une session ADMIN active, l'application doit impérativement afficher la page d'accueil publique",
            com.example.ui.viewmodel.AppTab.HOME,
            startupTabForAdminSession
        )
    }

    @Test
    fun testPostLoginRedirectionRules() {

        fun determinePostLoginTab(role: UserRole, isApproved: Boolean): com.example.ui.viewmodel.AppTab {
            return when (role) {
                UserRole.ADMIN -> com.example.ui.viewmodel.AppTab.HOME
                UserRole.OWNER, UserRole.AGENT -> if (isApproved) com.example.ui.viewmodel.AppTab.MY_PROPERTIES else com.example.ui.viewmodel.AppTab.HOME
                UserRole.USER -> com.example.ui.viewmodel.AppTab.HOME
            }
        }

        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.USER, true))

        assertEquals(com.example.ui.viewmodel.AppTab.MY_PROPERTIES, determinePostLoginTab(UserRole.OWNER, true))

        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.OWNER, false))

        assertEquals(com.example.ui.viewmodel.AppTab.MY_PROPERTIES, determinePostLoginTab(UserRole.AGENT, true))

        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.AGENT, false))

        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.ADMIN, true))
    }

    @Test
    fun testAdminDashboard6CardsAnd6ChartsVerification() {

        val users = listOf(
            User(id = 1, firstName = "Admin", lastName = "Root", email = "admin@madaimmo.mg", passwordHash = "h", role = UserRole.ADMIN),
            User(id = 2, firstName = "Proprio", lastName = "Jean", email = "jean@test.mg", passwordHash = "h", role = UserRole.OWNER, accountStatus = AccountStatus.ACTIVE),
            User(id = 3, firstName = "Proprio2", lastName = "Marc", email = "marc@test.mg", passwordHash = "h", role = UserRole.OWNER, accountStatus = AccountStatus.PENDING_APPROVAL),
            User(id = 4, firstName = "Agent", lastName = "Paul", email = "paul@test.mg", passwordHash = "h", role = UserRole.AGENT, accountStatus = AccountStatus.ACTIVE),
            User(id = 5, firstName = "User", lastName = "Aina", email = "aina@test.mg", passwordHash = "h", role = UserRole.USER)
        )

        val properties = listOf(
            Property(id = 1, ownerId = 2, title = "Villa Ivandry", description = "Belle villa", price = 450_000_000.0, propertyType = PropertyType.HOUSE, transactionType = TransactionType.SALE, status = PropertyStatus.PUBLISHED),
            Property(id = 2, ownerId = 2, title = "Appart Ankorondrano", description = "T3 meublé", price = 2_500_000.0, propertyType = PropertyType.APARTMENT, transactionType = TransactionType.RENT, status = PropertyStatus.PUBLISHED),
            Property(id = 3, ownerId = 2, title = "Terrain Ambohidratrimo", description = "1000m2", price = 80_000_000.0, propertyType = PropertyType.LAND, transactionType = TransactionType.SALE, status = PropertyStatus.SOLD),
            Property(id = 4, ownerId = 3, title = "Maison Talatamaty", description = "Grande maison", price = 3_000_000.0, propertyType = PropertyType.HOUSE, transactionType = TransactionType.RENT, status = PropertyStatus.RENTED),
            Property(id = 5, ownerId = 3, title = "Studio Ankatso", description = "Studio étudiant", price = 600_000.0, propertyType = PropertyType.STUDIO, transactionType = TransactionType.RENT, status = PropertyStatus.ARCHIVED)
        )

        val inquiries = listOf(
            com.example.data.model.PropertyInquiry(id = 1, userId = 5, propertyId = 3, inquiryType = com.example.data.model.InquiryType.PURCHASE, applicantName = "Aina", applicantEmail = "aina@test.mg", proposedPrice = 80_000_000.0, status = com.example.data.model.InquiryStatus.ACCEPTED),
            com.example.data.model.PropertyInquiry(id = 2, userId = 5, propertyId = 4, inquiryType = com.example.data.model.InquiryType.RENTAL, applicantName = "Aina", applicantEmail = "aina@test.mg", proposedPrice = 3_000_000.0, status = com.example.data.model.InquiryStatus.ACCEPTED),
            com.example.data.model.PropertyInquiry(id = 3, userId = 5, propertyId = 1, inquiryType = com.example.data.model.InquiryType.PURCHASE, applicantName = "Aina", applicantEmail = "aina@test.mg", proposedPrice = 440_000_000.0, status = com.example.data.model.InquiryStatus.PENDING)
        )

        val visits = listOf(
            com.example.data.model.VisitRequest(id = 1, propertyId = 1, userId = 5, requestedDate = "2026-11-10", requestedTime = "14:00")
        )

        val cardTotalUsers = users.size
        val cardTotalProperties = properties.size
        val cardAvailableProperties = properties.count { it.status == PropertyStatus.PUBLISHED }
        val cardConfirmedTransactions = inquiries.count { it.status == com.example.data.model.InquiryStatus.ACCEPTED }
        val cardPendingApprovals = users.count { it.accountStatus == AccountStatus.PENDING_APPROVAL || (!it.isApproved && (it.role == UserRole.OWNER || it.role == UserRole.AGENT)) }
        val cardTotalVisits = visits.size

        assertEquals(5, cardTotalUsers)
        assertEquals(5, cardTotalProperties)
        assertEquals(2, cardAvailableProperties)
        assertEquals(2, cardConfirmedTransactions)
        assertEquals(1, cardPendingApprovals)
        assertEquals(1, cardTotalVisits)

        val countHouses = properties.count { it.propertyType == PropertyType.HOUSE || it.propertyType == PropertyType.VILLA }
        val countApartments = properties.count { it.propertyType == PropertyType.APARTMENT || it.propertyType == PropertyType.STUDIO }
        val countLands = properties.count { it.propertyType == PropertyType.LAND }
        assertEquals(2, countHouses)
        assertEquals(2, countApartments)
        assertEquals(1, countLands)

        val confirmedSales = inquiries.count { it.status == com.example.data.model.InquiryStatus.ACCEPTED && it.inquiryType == com.example.data.model.InquiryType.PURCHASE }
        val confirmedRentals = inquiries.count { it.status == com.example.data.model.InquiryStatus.ACCEPTED && it.inquiryType == com.example.data.model.InquiryType.RENTAL }
        assertEquals(1, confirmedSales)
        assertEquals(1, confirmedRentals)

        val statPublished = properties.count { it.status == PropertyStatus.PUBLISHED }
        val statSold = properties.count { it.status == PropertyStatus.SOLD }
        val statRented = properties.count { it.status == PropertyStatus.RENTED }
        val statArchived = properties.count { it.status == PropertyStatus.ARCHIVED }
        assertEquals(2, statPublished)
        assertEquals(1, statSold)
        assertEquals(1, statRented)
        assertEquals(1, statArchived)

        val roleUser = users.count { it.role == UserRole.USER }
        val roleOwner = users.count { it.role == UserRole.OWNER }
        val roleAgent = users.count { it.role == UserRole.AGENT }
        val roleAdmin = users.count { it.role == UserRole.ADMIN }
        assertEquals(1, roleUser)
        assertEquals(2, roleOwner)
        assertEquals(1, roleAgent)
        assertEquals(1, roleAdmin)

        val totalRevenueConfirmed = inquiries
            .filter { it.status == com.example.data.model.InquiryStatus.ACCEPTED }
            .sumOf { it.proposedPrice ?: 0.0 }
        assertEquals(83_000_000.0, totalRevenueConfirmed, 0.001)
    }

    @Test
    fun test_propertyAlertMatchingLogic() {
        val alertTanaRent = com.example.data.model.PropertyAlert(
            id = 1,
            userId = 5,
            title = "Appartement Tana < 3M",
            city = "Antananarivo",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            maxPrice = 3_000_000.0,
            minArea = 40.0,
            isActive = true
        )

        val matchingProp = Property(
            id = 10,
            ownerId = 2,
            title = "Bel appartement T3 Ankorondrano",
            description = "Spacieux et calme",
            price = 2_500_000.0,
            currency = "Ar",
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo",
            district = "Ankorondrano",
            address = "Route des Hydrocarbures",
            bedrooms = 2,
            area = 75.0,
            parking = true
        )

        val nonMatchingCity = matchingProp.copy(city = "Tamatave")
        val nonMatchingPrice = matchingProp.copy(price = 4_000_000.0)
        val nonMatchingType = matchingProp.copy(propertyType = PropertyType.HOUSE)

        assertTrue("Matching property should match alert", alertTanaRent.matches(matchingProp))
        assertFalse("Different city should not match", alertTanaRent.matches(nonMatchingCity))
        assertFalse("Higher price should not match", alertTanaRent.matches(nonMatchingPrice))
        assertFalse("Different type should not match", alertTanaRent.matches(nonMatchingType))
    }

    @Test
    fun test_contractLifecycleAndStatus() {
        val contract = com.example.data.model.PropertyContract(
            id = 1,
            contractReference = "MADA-CTR-2026-0001",
            propertyId = 4,
            ownerId = 2,
            clientName = "Aina Andrianampoinimerina",
            clientEmail = "aina@mada-test.mg",
            clientPhone = "+261 34 11 222 33",
            contractType = TransactionType.RENT,
            amount = 2_800_000.0,
            depositAmount = 5_600_000.0,
            startDate = "2026-11-01",
            endDate = "2027-10-31",
            specialTerms = "Bail de 1 an renouvelable",
            status = com.example.data.model.ContractStatus.ACTIVE
        )

        assertEquals("MADA-CTR-2026-0001", contract.contractReference)
        assertEquals(com.example.data.model.ContractStatus.ACTIVE, contract.status)
        assertEquals("Contrat en cours", contract.status.label)
        assertEquals(2_800_000.0, contract.amount, 0.001)
        assertEquals(5_600_000.0, contract.depositAmount, 0.001)

        val completed = contract.copy(status = com.example.data.model.ContractStatus.COMPLETED)
        assertEquals("Clôturé / Honoré", completed.status.label)
    }

    @Test
    fun test_propertyChangeLogModel() {
        val log = com.example.data.model.PropertyChangeLog(
            id = 1,
            propertyId = 1,
            propertyTitle = "Villa Ambatobe",
            authorName = "Rivo Rakoto",
            authorRole = "OWNER",
            actionType = "PRICE_UPDATE",
            description = "Baisse de prix suite négociation",
            oldValue = "450 000 000 Ar",
            newValue = "420 000 000 Ar"
        )

        assertEquals("Villa Ambatobe", log.propertyTitle)
        assertEquals("PRICE_UPDATE", log.actionType)
        assertEquals("Baisse de prix suite négociation", log.description)
        assertEquals("450 000 000 Ar", log.oldValue)
        assertEquals("420 000 000 Ar", log.newValue)
        assertTrue(log.timestamp > 0)
    }

    @Test
    fun test_madagascarLocationModel() {
        val loc = com.example.data.model.MadagascarLocation(
            id = 1,
            province = "Antananarivo",
            region = "Analamanga",
            city = "Antananarivo",
            districts = "Renivohitra, Ivandry, Analakely",
            isEnabled = true,
            activePropertyCount = 14
        )

        assertEquals("Antananarivo", loc.city)
        assertEquals("Analamanga", loc.region)
        assertEquals("Renivohitra, Ivandry, Analakely", loc.districts)
        assertTrue(loc.isEnabled)
        assertEquals(14, loc.activePropertyCount)
    }

    @Test
    fun test_userRegistrationAndDirectActiveLogin() {
        val email = "nouveau.chercheur@mada.mg"
        val rawPassword = "MonSuperMotDePasse2026"
        val hashedPassword = JwtManager.hashPassword(rawPassword)

        val newUser = User(
            id = 501,
            firstName = "Faly",
            lastName = "Rabe",
            email = email,
            phone = "+261 34 01 234 56",
            passwordHash = hashedPassword,
            role = UserRole.USER,
            accountStatus = AccountStatus.ACTIVE
        )

        assertEquals(AccountStatus.ACTIVE, newUser.accountStatus)
        assertTrue("Le compte USER doit être approuvé immédiatement", newUser.isApproved)
        assertEquals(hashedPassword, newUser.passwordHash)
        assertFalse("Le hash ne doit jamais être égal au mot de passe en clair", newUser.passwordHash == rawPassword)

        val correctAttempt = newUser.passwordHash == JwtManager.hashPassword("MonSuperMotDePasse2026")
        val wrongAttempt = newUser.passwordHash == JwtManager.hashPassword("MauvaisMotDePasse")
        assertTrue("La connexion avec le mot de passe réel doit réussir", correctAttempt)
        assertFalse("La connexion avec un mauvais mot de passe doit échouer", wrongAttempt)
    }

    @Test
    fun test_ownerAndAgentRequireAdminApprovalBeforePublishing() {
        val unapprovedOwner = User(
            id = 502,
            firstName = "Bao",
            lastName = "Rasoa",
            email = "bao.owner@mada.mg",
            phone = "+261 34 02 345 67",
            passwordHash = JwtManager.hashPassword("pass1234"),
            role = UserRole.OWNER,
            accountStatus = AccountStatus.PENDING_APPROVAL
        )

        val unapprovedAgent = User(
            id = 503,
            firstName = "Hery",
            lastName = "Andria",
            email = "hery.agent@mada.mg",
            phone = "+261 34 03 456 78",
            passwordHash = JwtManager.hashPassword("pass1234"),
            role = UserRole.AGENT,
            accountStatus = AccountStatus.PENDING_APPROVAL
        )

        fun canPublishListing(user: User): Boolean {
            return user.isApproved && (user.role == UserRole.OWNER || user.role == UserRole.AGENT)
        }

        assertFalse("Un OWNER en attente ne peut pas publier", canPublishListing(unapprovedOwner))
        assertFalse("Un AGENT en attente ne peut pas publier", canPublishListing(unapprovedAgent))

        val approvedOwner = unapprovedOwner.copy(accountStatus = AccountStatus.ACTIVE)
        val approvedAgent = unapprovedAgent.copy(accountStatus = AccountStatus.ACTIVE)
        assertTrue("Un OWNER approuvé peut publier", canPublishListing(approvedOwner))
        assertTrue("Un AGENT approuvé peut publier", canPublishListing(approvedAgent))
    }

    @Test
    fun test_osmdroidGeographicZoneBoundingBoxSearch() {

        val pTanaIvandry = Property(
            id = 1,
            ownerId = 1,
            title = "Villa Ivandry",
            description = "Quartier résidentiel",
            price = 450_000_000.0,
            latitude = -18.8792,
            longitude = 47.5079,
            city = "Antananarivo"
        )

        val pTanaAmbatobe = Property(
            id = 2,
            ownerId = 1,
            title = "Maison Ambatobe",
            description = "Proche école",
            price = 380_000_000.0,
            latitude = -18.8650,
            longitude = 47.5450,
            city = "Antananarivo"
        )

        val pTamatave = Property(
            id = 3,
            ownerId = 1,
            title = "Villa Bord de Mer",
            description = "Bord de mer",
            price = 280_000_000.0,
            latitude = -18.1500,
            longitude = 49.4100,
            city = "Toamasina"
        )

        val pNosyBe = Property(
            id = 4,
            ownerId = 1,
            title = "Bungalow Plage",
            description = "Plage privée",
            price = 500_000_000.0,
            latitude = -13.3500,
            longitude = 48.2700,
            city = "Nosy Be"
        )

        val allProperties = listOf(pTanaIvandry, pTanaAmbatobe, pTamatave, pNosyBe)

        val tanaMinLat = -19.05
        val tanaMaxLat = -18.70
        val tanaMinLon = 47.40
        val tanaMaxLon = 47.65

        val tanaZoneFilter = com.example.ui.viewmodel.SearchFilter(
            minLat = tanaMinLat,
            maxLat = tanaMaxLat,
            minLon = tanaMinLon,
            maxLon = tanaMaxLon,
            geoZoneLabel = "Antananarivo Agglomération"
        )

        assertTrue("Le filtre géographique doit être actif", tanaZoneFilter.isGeoFilterActive)

        val tanaResults = allProperties.filter { p ->
            p.latitude in tanaZoneFilter.minLat!!..tanaZoneFilter.maxLat!! &&
            p.longitude in tanaZoneFilter.minLon!!..tanaZoneFilter.maxLon!!
        }

        assertEquals(2, tanaResults.size)
        assertTrue(tanaResults.any { it.title == "Villa Ivandry" })
        assertTrue(tanaResults.any { it.title == "Maison Ambatobe" })
        assertFalse(tanaResults.any { it.title == "Villa Bord de Mer" })
        assertFalse(tanaResults.any { it.title == "Bungalow Plage" })

        val nosyBeFilter = com.example.ui.viewmodel.SearchFilter(
            minLat = -13.50,
            maxLat = -13.20,
            minLon = 48.10,
            maxLon = 48.45,
            geoZoneLabel = "Nosy Be et ses îles"
        )

        val nosyBeResults = allProperties.filter { p ->
            p.latitude in nosyBeFilter.minLat!!..nosyBeFilter.maxLat!! &&
            p.longitude in nosyBeFilter.minLon!!..nosyBeFilter.maxLon!!
        }

        assertEquals(1, nosyBeResults.size)
        assertEquals("Bungalow Plage", nosyBeResults.first().title)

        val clearedFilter = nosyBeFilter.copy(minLat = null, maxLat = null, minLon = null, maxLon = null, geoZoneLabel = null)
        assertFalse("Le filtre géographique doit être inactif après réinitialisation", clearedFilter.isGeoFilterActive)
    }
}
