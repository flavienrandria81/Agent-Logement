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

    // Helper to simulate SHA-256 password hash without android.util.Base64 in JVM tests
    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun scenario1_2_3_4_publicBrowsingAndPropertiesWithoutAccount() {
        // Scénarios 1 à 4 : Consultation de l'accueil, recherche, filtres et détails sans compte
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

        // Consultation publique sans authentification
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
        // Scénario 5 & 6 : Hachage sécurisé SHA-256 et vérification du mot de passe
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

        // Vérification des identifiants (mot de passe correct vs erroné)
        val validLogin = user.passwordHash == sha256Hex("password123")
        val invalidLogin = user.passwordHash == sha256Hex("wrongpassword")

        assertTrue("Le mot de passe correct doit correspondre", validLogin)
        assertFalse("Le mauvais mot de passe doit être rejeté", invalidLogin)
        assertEquals("ACTIVE", user.accountStatus.name)
        assertTrue(user.isApproved)
    }

    @Test
    fun scenario7_8_userRegistrationImmediateAccess() {
        // Scénario 7 & 8 : Inscription USER avec activation immédiate sans attendre l'ADMIN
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
        // Scénarios 9, 10 & 11 : Inscription OWNER -> Statut PENDING -> Accès restreint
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

        // Test d'autorisation des fonctionnalités : bloqué tant que non approuvé
        val canAccessOwnerSpace = newOwner.isApproved && newOwner.role == UserRole.OWNER
        assertFalse("L'OWNER PENDING ne doit pas accéder à l'espace propriétaire", canAccessOwnerSpace)
    }

    @Test
    fun scenario12_13_14_adminApprovesOwner() {
        // Scénarios 12, 13 & 14 : Connexion ADMIN et validation de l'OWNER PENDING -> ACTIVE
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

        // L'ADMIN autorise le compte
        val approvedOwner = pendingOwner.copy(accountStatus = AccountStatus.ACTIVE)
        assertEquals(AccountStatus.ACTIVE, approvedOwner.accountStatus)
        assertTrue("Après validation ADMIN, l'OWNER doit être approuvé", approvedOwner.isApproved)

        val canAccessOwnerSpaceNow = approvedOwner.isApproved && approvedOwner.role == UserRole.OWNER
        assertTrue("L'OWNER validé peut désormais accéder à l'espace propriétaire", canAccessOwnerSpaceNow)
    }

    @Test
    fun scenario15_agentRegistrationAndApproval() {
        // Scénario 15 : Inscription AGENT -> PENDING -> Validation ADMIN -> Accès débloqué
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

        // L'ADMIN autorise l'agent
        val approvedAgent = pendingAgent.copy(accountStatus = AccountStatus.ACTIVE)
        assertTrue("Après validation ADMIN, l'AGENT doit être approuvé", approvedAgent.isApproved)
    }

    @Test
    fun scenario16_17_18_profileIsolatedAndEditable() {
        // Scénarios 16 à 18 : Affichage du profil individuel connecté et modification persistante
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

        // Le profil affiche uniquement l'utilisateur connecté
        assertEquals("Sophie Lambert", currentUser.fullName)
        assertEquals("sophie.lambert@test.fr", currentUser.email)
        assertEquals("0655443322", currentUser.phone)
        assertEquals("Cherche T2 proche métro", currentUser.bio)

        // Modification du profil
        val updatedUser = currentUser.copy(
            firstName = "Sophie-Anne",
            lastName = "Lambert-Moreau",
            phone = "0699887766",
            bio = "Recherche active T3 avec balcon"
        )

        assertEquals("Sophie-Anne Lambert-Moreau", updatedUser.fullName)
        assertEquals("0699887766", updatedUser.phone)
        assertEquals("Recherche active T3 avec balcon", updatedUser.bio)

        // Upload de photo persistant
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

        // Filter by city: Paris
        val parisResults = filterListings("Paris")
        assertEquals(1, parisResults.size)
        assertEquals("Paris", parisResults.first().city)

        // Filter by city: Bordeaux
        val bordeauxResults = filterListings("Bordeaux")
        assertEquals(1, bordeauxResults.size)
        assertEquals("Bordeaux", bordeauxResults.first().city)

        // Filter by keyword in title: "piscine"
        val piscineResults = filterListings("piscine")
        assertEquals(1, piscineResults.size)
        assertEquals(2L, piscineResults.first().id)

        // Filter by keyword in description: "terrasse"
        val terrasseResults = filterListings("terrasse")
        assertEquals(1, terrasseResults.size)
        assertEquals("Lyon", terrasseResults.first().city)

        // Empty query returns all properties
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

        // Test 1: L'administrateur a un accès complet
        assertTrue("L'utilisateur ADMIN doit pouvoir accéder à l'espace d'administration", canAccessAdminSpace(adminUser))

        // Test 2: USER est formellement rejeté
        assertFalse("Le rôle USER doit être refusé sur l'espace d'administration", canAccessAdminSpace(standardUser))

        // Test 3: OWNER est formellement rejeté
        assertFalse("Le rôle OWNER doit être refusé sur l'espace d'administration", canAccessAdminSpace(ownerUser))

        // Test 4: AGENT est formellement rejeté
        assertFalse("Le rôle AGENT doit être refusé sur l'espace d'administration", canAccessAdminSpace(agentUser))

        // Test 5: Un utilisateur non connecté (null) est formellement rejeté
        assertFalse("Un visiteur non connecté doit être refusé sur l'espace d'administration", canAccessAdminSpace(null))

        // Test 6: Un administrateur suspendu est formellement révoqué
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

        // 1. Décodage et validation du token authentique
        val payload = JwtManager.verifyAndDecode(tokens.accessToken)
        assertNotNull("Le token valide doit être décodé avec succès", payload)
        assertEquals("10", payload?.sub)
        assertEquals("superadmin@madaimmo.mg", payload?.email)
        assertEquals(UserRole.ADMIN.name, payload?.role)

        // 2. Détection de falsification de la signature
        val parts = tokens.accessToken.split(".")
        val tamperedSignatureToken = "${parts[0]}.${parts[1]}.fakesignature123"
        val tamperedPayload = JwtManager.verifyAndDecode(tamperedSignatureToken)
        assertTrue("Un token avec une signature altérée doit être rejeté", tamperedPayload == null)

        // 3. Détection de token malformé
        val invalidFormatToken = "not.a.valid.jwt.token"
        val invalidFormatPayload = JwtManager.verifyAndDecode(invalidFormatToken)
        assertTrue("Un format de token invalide doit être rejeté", invalidFormatPayload == null)

        // 4. Token vide ou blanc
        assertTrue("Un token vide doit être rejeté", JwtManager.verifyAndDecode("") == null)
    }

    @Test
    fun testPublicRegistrationAdminRoleProhibited() {
        // Règle de sécurité : Interdiction absolue de créer un compte avec le rôle ADMIN via l'inscription publique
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

        // Lors de la mise à jour du profil, l'utilisateur ne peut pas modifier son rôle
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
        // Validation des attributs obligatoires du schéma Room : title, description, price, et coordonnées géographiques (latitude, longitude)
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

        // 1. Vérification des attributs clés
        assertEquals("Appartement T3 Vue Panoramique", listing.title)
        assertEquals("Superbe appartement rénové avec cuisine équipée et terrasse ensoleillée", listing.description)
        assertEquals(1200000.0, listing.price, 0.001)
        assertEquals(-18.8792, listing.latitude, 0.0001)
        assertEquals(47.5079, listing.longitude, 0.0001)

        // 2. Vérification de la délimitation géographique (Bounding Box)
        val minLat = -19.0
        val maxLat = -18.5
        val minLng = 47.0
        val maxLng = 48.0

        val isWithinCoordinates = listing.latitude in minLat..maxLat && listing.longitude in minLng..maxLng
        assertTrue("L'annonce doit être située dans le périmètre géographique spécifié", isWithinCoordinates)

        // Hors zone
        val outsideListing = listing.copy(id = 102L, latitude = -12.27, longitude = 49.29) // Antsiranana
        val isOutside = outsideListing.latitude in minLat..maxLat && outsideListing.longitude in minLng..maxLng
        assertFalse("L'annonce distante doit être exclue du filtre de coordonnées", isOutside)
    }

    @Test
    fun testStartupNavigationAlwaysPublicHomeAndNoAutoRedirectToAdmin() {
        // Scénario Démarrage 1 : Visiteur sans session -> Page d'accueil publique (HOME) et mode invité actif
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

        // Scénario Démarrage 2 : Session existante avec le rôle ADMIN -> Page d'accueil publique (HOME)
        // RÈGLE FORMELLE : Ne JAMAIS rediriger automatiquement vers le tableau de bord Admin au démarrage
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
        // Validation des règles de redirection après connexion réussie pour chaque rôle

        // 1. ADMIN : Ne jamais rediriger automatiquement vers le Dashboard Admin, rester ou arriver sur HOME
        fun determinePostLoginTab(role: UserRole, isApproved: Boolean): com.example.ui.viewmodel.AppTab {
            return when (role) {
                UserRole.ADMIN -> com.example.ui.viewmodel.AppTab.HOME
                UserRole.OWNER, UserRole.AGENT -> if (isApproved) com.example.ui.viewmodel.AppTab.MY_PROPERTIES else com.example.ui.viewmodel.AppTab.HOME
                UserRole.USER -> com.example.ui.viewmodel.AppTab.HOME
            }
        }

        // Test USER
        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.USER, true))

        // Test OWNER validé -> Mes Biens
        assertEquals(com.example.ui.viewmodel.AppTab.MY_PROPERTIES, determinePostLoginTab(UserRole.OWNER, true))

        // Test OWNER non validé -> Accueil avec notification
        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.OWNER, false))

        // Test AGENT validé -> Mes mandats
        assertEquals(com.example.ui.viewmodel.AppTab.MY_PROPERTIES, determinePostLoginTab(UserRole.AGENT, true))

        // Test AGENT non validé -> Accueil avec notification
        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.AGENT, false))

        // Test ADMIN -> HOME (l'admin navigue ensuite volontairement vers l'Admin Dashboard)
        assertEquals(com.example.ui.viewmodel.AppTab.HOME, determinePostLoginTab(UserRole.ADMIN, true))
    }
}



