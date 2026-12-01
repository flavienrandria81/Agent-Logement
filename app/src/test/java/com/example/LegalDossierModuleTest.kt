package com.example

import com.example.data.auth.ForbiddenException
import com.example.data.auth.UnauthorizedException
import com.example.data.legal.LegalDocumentSecurityValidator
import com.example.data.legal.LegalDossierEngine
import com.example.data.legal.LegalDossierRepository
import com.example.data.legal.LegalFileValidationException
import com.example.data.local.InteractionDao
import com.example.data.local.LegalDocumentDao
import com.example.data.local.PropertyDao
import com.example.data.local.SecurityDao
import com.example.data.local.UserDao
import com.example.data.model.AccountStatus
import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerification
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.LegalDocumentCategoryKey
import com.example.data.model.LegalTenureRegime
import com.example.data.model.Notification
import com.example.data.model.Property
import com.example.data.model.PropertyDocument
import com.example.data.model.PropertyLegalProfile
import com.example.data.model.PropertyLegalRequirement
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.SecurityAuditLog
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicLong

class LegalDossierModuleTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var privateDocsRoot: File
    private lateinit var repository: LegalDossierRepository
    private var currentNow = 1_750_000_000_000L

    private val users = mutableListOf<User>()
    private val properties = mutableListOf<Property>()
    private val notifications = mutableListOf<Notification>()
    private val securityLogs = mutableListOf<SecurityAuditLog>()

    private val categoriesFlow = MutableStateFlow<List<DocumentCategory>>(emptyList())
    private val profilesFlow = MutableStateFlow<List<PropertyLegalProfile>>(emptyList())
    private val requirementsFlow = MutableStateFlow<List<PropertyLegalRequirement>>(emptyList())
    private val documentsFlow = MutableStateFlow<List<PropertyDocument>>(emptyList())
    private val verificationsFlow = MutableStateFlow<List<DocumentVerification>>(emptyList())
    private val historyFlow = MutableStateFlow<List<DocumentVerificationHistory>>(emptyList())

    private val idGen = AtomicLong(100L)

    private val validPdfBytes = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF".toByteArray()
    private val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
    private val validPngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    )

    private lateinit var ownerUser: User
    private lateinit var otherOwner: User
    private lateinit var assignedAgent: User
    private lateinit var unassignedAgent: User
    private lateinit var pendingOwner: User
    private lateinit var adminUser: User
    private lateinit var publicVisitor: User

    private lateinit var houseProp: Property
    private lateinit var apartmentProp: Property
    private lateinit var landProp: Property

    @Before
    fun setUp() {
        privateDocsRoot = tempFolder.newFolder("private_legal_docs")
        users.clear()
        properties.clear()
        notifications.clear()
        securityLogs.clear()
        categoriesFlow.value = emptyList()
        profilesFlow.value = emptyList()
        requirementsFlow.value = emptyList()
        documentsFlow.value = emptyList()
        verificationsFlow.value = emptyList()
        historyFlow.value = emptyList()
        currentNow = 1_750_000_000_000L

        ownerUser = User(id = 2L, firstName = "Claire", lastName = "Rasoa", email = "claire@madaimmo.mg", role = UserRole.OWNER, accountStatus = AccountStatus.ACTIVE)
        otherOwner = User(id = 20L, firstName = "Hery", lastName = "Ravelo", email = "hery@madaimmo.mg", role = UserRole.OWNER, accountStatus = AccountStatus.ACTIVE)
        assignedAgent = User(id = 3L, firstName = "Marc", lastName = "Andria", email = "marc@agence.mg", role = UserRole.AGENT, accountStatus = AccountStatus.ACTIVE, professionalLicense = "CPI-MDG-001")
        unassignedAgent = User(id = 30L, firstName = "Luc", lastName = "Rajaona", email = "luc@agence.mg", role = UserRole.AGENT, accountStatus = AccountStatus.ACTIVE)
        pendingOwner = User(id = 5L, firstName = "Thomas", lastName = "Rabe", email = "thomas@madaimmo.mg", role = UserRole.OWNER, accountStatus = AccountStatus.PENDING_APPROVAL)
        adminUser = User(id = 4L, firstName = "Sophie", lastName = "Bernard", email = "admin@madaimmo.mg", role = UserRole.ADMIN, accountStatus = AccountStatus.ACTIVE)
        publicVisitor = User(id = 1L, firstName = "Jean", lastName = "Rakoto", email = "jean@email.mg", role = UserRole.USER, accountStatus = AccountStatus.ACTIVE)

        users.addAll(listOf(publicVisitor, ownerUser, otherOwner, assignedAgent, unassignedAgent, pendingOwner, adminUser))

        houseProp = Property(
            id = 101L,
            ownerId = ownerUser.id,
            managedByAgentId = assignedAgent.id,
            title = "Villa Ambatobe",
            description = "Villa familiale",
            price = 550_000_000.0,
            propertyType = PropertyType.HOUSE,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )
        apartmentProp = Property(
            id = 102L,
            ownerId = ownerUser.id,
            managedByAgentId = assignedAgent.id,
            title = "Appartement Ivandry",
            description = "T3 standing",
            price = 2_800_000.0,
            propertyType = PropertyType.APARTMENT,
            transactionType = TransactionType.RENT,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )
        landProp = Property(
            id = 103L,
            ownerId = ownerUser.id,
            managedByAgentId = null,
            title = "Terrain Ambohibao",
            description = "Terrain constructible 1500m2",
            price = 120_000_000.0,
            propertyType = PropertyType.LAND,
            transactionType = TransactionType.SALE,
            status = PropertyStatus.PUBLISHED,
            city = "Antananarivo"
        )
        properties.addAll(listOf(houseProp, apartmentProp, landProp))

        repository = LegalDossierRepository(
            userDao = createFakeUserDao(),
            propertyDao = createFakePropertyDao(),
            interactionDao = createFakeInteractionDao(),
            securityDao = createFakeSecurityDao(),
            legalDocumentDao = createFakeLegalDocumentDao(),
            privateStorageRootDir = privateDocsRoot,
            clock = { currentNow }
        )
    }

    @Test
    fun testDocumentUploadAndAdaptabilityForMaisonAppartementTerrain() = runBlocking {
        repository.ensureCategoriesSeeded()
        assertEquals(13, categoriesFlow.value.size)

        // 1. MAISON : upload Titre foncier PDF + Permis de construire PNG
        val houseDetailBefore = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        val houseCopro = houseDetailBefore.slots.first { it.category.code == LegalDocumentCategoryKey.DOCUMENTS_COPROPRIETE.code }
        assertFalse("DOCUMENTS_COPROPRIETE ne doit pas être imposé à une maison individuelle", houseCopro.isApplicable)

        val houseTitre = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "titre_villa_ambatobe.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes,
            title = "Titre foncier N°1234-T",
            description = "Duplicata Conservation Foncière Antananarivo",
            issuedAt = currentNow - 86_400_000L * 30,
            expiresAt = null
        ).getOrThrow()
        assertEquals("application/pdf", houseTitre.mimeType)
        assertTrue(File(houseTitre.privateStoragePath).exists())

        // 2. APPARTEMENT : Documents de copropriété applicables et obligatoires, Plan de bornage non imposé
        val aptDetail = repository.getDossierDetailSync(apartmentProp.id, assignedAgent.id).getOrThrow()
        val aptCopro = aptDetail.slots.first { it.category.code == LegalDocumentCategoryKey.DOCUMENTS_COPROPRIETE.code }
        val aptBornage = aptDetail.slots.first { it.category.code == LegalDocumentCategoryKey.PLAN_BORNAGE.code }
        assertTrue("DOCUMENTS_COPROPRIETE doit être obligatoire pour un appartement", aptCopro.isApplicable && aptCopro.isRequired)
        assertFalse("PLAN_BORNAGE ne doit pas être imposé par défaut à un appartement", aptBornage.isApplicable)

        val aptDoc = repository.uploadOrReplaceDocument(
            actorUserId = assignedAgent.id,
            propertyId = apartmentProp.id,
            categoryCode = LegalDocumentCategoryKey.DOCUMENTS_COPROPRIETE.code,
            originalFileName = "reglement_copro.jpg",
            declaredMimeType = "image/jpeg",
            fileBytes = validJpegBytes,
            title = "Règlement de copropriété",
            description = "État descriptif de division",
            issuedAt = currentNow - 86_400_000L * 10,
            expiresAt = null
        ).getOrThrow()
        assertEquals("image/jpeg", aptDoc.mimeType)

        // 3. TERRAIN : Permis de construire et copropriété non imposés, passage en Certificat foncier configurable
        val landDetailDefault = repository.getDossierDetailSync(landProp.id, ownerUser.id).getOrThrow()
        val landPermis = landDetailDefault.slots.first { it.category.code == LegalDocumentCategoryKey.PERMIS_CONSTRUIRE.code }
        assertFalse("PERMIS_CONSTRUIRE ne doit pas être imposé à un terrain nu", landPermis.isApplicable)

        repository.updatePropertyLegalProfile(
            actorUserId = ownerUser.id,
            propertyId = landProp.id,
            tenureRegime = LegalTenureRegime.CERTIFICAT_FONCIER,
            isCoOwnership = false,
            isExistingConstruction = false
        ).getOrThrow()

        val landDetailCert = repository.getDossierDetailSync(landProp.id, ownerUser.id).getOrThrow()
        val landCertSlot = landDetailCert.slots.first { it.category.code == LegalDocumentCategoryKey.CERTIFICAT_FONCIER.code }
        assertTrue("CERTIFICAT_FONCIER doit devenir requis en régime certificat foncier", landCertSlot.isRequired)

        val landCertDoc = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = landProp.id,
            categoryCode = LegalDocumentCategoryKey.CERTIFICAT_FONCIER.code,
            originalFileName = "certificat_foncier.png",
            declaredMimeType = "image/png",
            fileBytes = validPngBytes,
            title = "Certificat foncier communal",
            description = "Guichet foncier Ambohibao",
            issuedAt = currentNow - 86_400_000L * 5,
            expiresAt = null
        ).getOrThrow()
        assertEquals("image/png", landCertDoc.mimeType)
    }

    @Test
    fun testPermissionsOwnerAgentAdminUserAndAnonymous() = runBlocking {
        repository.ensureCategoriesSeeded()

        val doc = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "titre.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes,
            title = "Titre privé",
            description = "Confidentiel",
            issuedAt = currentNow - 10_000L,
            expiresAt = null
        ).getOrThrow()

        // OWNER autorisé & AGENT mandaté autorisé & ADMIN peuvent consulter
        val ownerRead = repository.openSecureDocumentContent(ownerUser.id, doc.id).getOrThrow()
        assertArrayEquals(validPdfBytes, ownerRead.bytes)
        assertTrue(repository.openSecureDocumentContent(assignedAgent.id, doc.id).isSuccess)
        assertTrue(repository.openSecureDocumentContent(adminUser.id, doc.id).isSuccess)

        // Visiteur anonyme bloqué (UnauthorizedException) + journalisation sécurité
        val anonResult = repository.openSecureDocumentContent(null, doc.id)
        assertTrue(anonResult.isFailure)
        assertTrue(anonResult.exceptionOrNull() is UnauthorizedException)

        // Utilisateur public (USER) bloqué (ForbiddenException)
        val userResult = repository.openSecureDocumentContent(publicVisitor.id, doc.id)
        assertTrue(userResult.isFailure)
        assertTrue(userResult.exceptionOrNull() is ForbiddenException)

        // Autre OWNER bloqué
        val otherOwnerResult = repository.uploadOrReplaceDocument(
            actorUserId = otherOwner.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.ACTE_VENTE.code,
            originalFileName = "acte.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes,
            title = "Acte",
            description = "Tentative non autorisée",
            issuedAt = currentNow,
            expiresAt = null
        )
        assertTrue(otherOwnerResult.exceptionOrNull() is ForbiddenException)

        // AGENT non mandaté bloqué
        val unassignedAgentResult = repository.openSecureDocumentContent(unassignedAgent.id, doc.id)
        assertTrue(unassignedAgentResult.exceptionOrNull() is ForbiddenException)

        // OWNER en attente d'approbation bloqué même s'il possédait un bien
        val pendingProp = houseProp.copy(id = 199L, ownerId = pendingOwner.id)
        properties.add(pendingProp)
        val pendingResult = repository.getDossierDetailSync(pendingProp.id, pendingOwner.id)
        assertTrue(pendingResult.exceptionOrNull() is ForbiddenException)

        // Résumé public ne contient aucune fuite de fichier confidentiel
        val detail = repository.getDossierDetailSync(houseProp.id, adminUser.id).getOrThrow()
        val publicSummary = LegalDossierEngine.toPublicSummary(detail)
        assertEquals(DocumentVerificationStatus.MISSING, publicSummary.overallStatus)
        assertEquals(1, detail.pendingCount)
        assertFalse(publicSummary.publicStatusDescription.contains("titre.pdf"))
        assertTrue(securityLogs.any { it.isThreat && it.statusCode in listOf(401, 403) })
    }

    @Test
    fun testAdminApprovalRejectionMandatoryReasonAndExtraDocRequest() = runBlocking {
        repository.ensureCategoriesSeeded()

        repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "titre.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes,
            title = "Titre Foncier",
            description = "Original",
            issuedAt = currentNow - 1000L,
            expiresAt = null
        ).getOrThrow()

        // Non-admin ne peut ni approuver ni refuser
        val nonAdminApprove = repository.approveDocument(ownerUser.id, houseProp.id, LegalDocumentCategoryKey.TITRE_FONCIER.code)
        assertTrue(nonAdminApprove.exceptionOrNull() is ForbiddenException)

        // Refus sans motif doit échouer
        val emptyReject = repository.rejectDocument(adminUser.id, houseProp.id, LegalDocumentCategoryKey.TITRE_FONCIER.code, "   ")
        assertTrue(emptyReject.isFailure)

        // Refus avec motif valide
        repository.rejectDocument(
            adminUserId = adminUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            rejectionReason = "Cachet du conservateur illisible"
        ).getOrThrow()

        val afterReject = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        assertEquals(DocumentVerificationStatus.REJECTED, afterReject.overallStatus)
        val rejectedSlot = afterReject.slots.first { it.category.code == LegalDocumentCategoryKey.TITRE_FONCIER.code }
        assertEquals("Cachet du conservateur illisible", rejectedSlot.verification?.rejectionReason)
        assertTrue(notifications.any { it.userId == ownerUser.id && it.message.contains("Cachet du conservateur illisible") })

        // Admin demande une pièce complémentaire
        repository.requestAdditionalDocument(
            adminUserId = adminUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.PROCES_VERBAL_BORNAGE.code,
            requestNote = "Fournir le PV de bornage signé par les voisins riverains"
        ).getOrThrow()
        val afterRequest = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        val pvSlot = afterRequest.slots.first { it.category.code == LegalDocumentCategoryKey.PROCES_VERBAL_BORNAGE.code }
        assertTrue(pvSlot.requestedByAdmin && pvSlot.isRequired)

        // Propriétaire ne peut pas désactiver une pièce expressément exigée par l'Admin
        val disableAdminReq = repository.updateCategoryApplicability(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.PROCES_VERBAL_BORNAGE.code,
            isApplicable = false,
            isRequired = false
        )
        assertTrue(disableAdminReq.exceptionOrNull() is ForbiddenException)

        // Approbation par l'admin
        repository.approveDocument(adminUser.id, houseProp.id, LegalDocumentCategoryKey.TITRE_FONCIER.code, "Conforme").getOrThrow()
        val afterApprove = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        val titreSlot = afterApprove.slots.first { it.category.code == LegalDocumentCategoryKey.TITRE_FONCIER.code }
        assertEquals(DocumentVerificationStatus.VERIFIED, titreSlot.effectiveStatus)
    }

    @Test
    fun testFileSecurityMagicBytesSizeAndPathConfinement() = runBlocking {
        repository.ensureCategoriesSeeded()

        // 1. Fichier texte déguisé en .pdf rejeté
        val spoofedPdf = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "malicious.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = "MZ_FAKE_EXECUTABLE_CONTENT".toByteArray(),
            title = "Faux PDF",
            description = "",
            issuedAt = currentNow,
            expiresAt = null
        )
        assertTrue(spoofedPdf.exceptionOrNull() is LegalFileValidationException)

        // 2. Fichier PNG avec extension .jpg rejeté (mismatch signature)
        val mismatchExt = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "photo.jpg",
            declaredMimeType = "image/jpeg",
            fileBytes = validPngBytes,
            title = "Mismatch",
            description = "",
            issuedAt = currentNow,
            expiresAt = null
        )
        assertTrue(mismatchExt.exceptionOrNull() is LegalFileValidationException)

        // 3. Fichier vide rejeté
        val emptyFile = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "empty.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = ByteArray(0),
            title = "Vide",
            description = "",
            issuedAt = currentNow,
            expiresAt = null
        )
        assertTrue(emptyFile.exceptionOrNull() is LegalFileValidationException)

        // 4. Fichier > 15 Mo rejeté
        val oversized = ByteArray((LegalDocumentSecurityValidator.MAX_DOCUMENT_SIZE_BYTES + 10).toInt())
        validPdfBytes.copyInto(oversized)
        val tooBig = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.TITRE_FONCIER.code,
            originalFileName = "huge.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = oversized,
            title = "Trop lourd",
            description = "",
            issuedAt = currentNow,
            expiresAt = null
        )
        assertTrue(tooBig.exceptionOrNull() is LegalFileValidationException)

        // 5. Confinement chemin privé (jamais URL publique ni traversée)
        assertFalse(LegalDocumentSecurityValidator.isConfinedPrivatePath(privateDocsRoot, "https://cdn.example.com/titre.pdf"))
        assertFalse(LegalDocumentSecurityValidator.isConfinedPrivatePath(privateDocsRoot, "/sdcard/Download/titre.pdf"))
        val safePath = LegalDocumentSecurityValidator.resolveConfinedPropertyFile(privateDocsRoot, 101L, "../../etc/passwd.pdf")
        assertTrue(safePath.canonicalPath.startsWith(privateDocsRoot.canonicalPath + File.separator))
    }

    @Test
    fun testDocumentReplacementDeletionAndHistoryTracking() = runBlocking {
        repository.ensureCategoriesSeeded()

        val v1 = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.PLAN_CADASTRAL.code,
            originalFileName = "plan_v1.png",
            declaredMimeType = "image/png",
            fileBytes = validPngBytes,
            title = "Plan cadastral v1",
            description = "Premier scan",
            issuedAt = currentNow - 10_000L,
            expiresAt = null
        ).getOrThrow()
        assertEquals(1, v1.version)
        assertTrue(File(v1.privateStoragePath).exists())

        // Admin approuve v1
        repository.approveDocument(adminUser.id, houseProp.id, LegalDocumentCategoryKey.PLAN_CADASTRAL.code).getOrThrow()

        // Propriétaire remplace par v2 -> statut repasse à PENDING et ancien fichier privé supprimé
        val v2 = repository.uploadOrReplaceDocument(
            actorUserId = ownerUser.id,
            propertyId = houseProp.id,
            categoryCode = LegalDocumentCategoryKey.PLAN_CADASTRAL.code,
            originalFileName = "plan_v2.pdf",
            declaredMimeType = "application/pdf",
            fileBytes = validPdfBytes,
            title = "Plan cadastral v2 certifié",
            description = "Version haute définition",
            issuedAt = currentNow,
            expiresAt = null
        ).getOrThrow()
        assertEquals(2, v2.version)
        assertFalse("L'ancien fichier remplacé doit être nettoyé du coffre privé", File(v1.privateStoragePath).exists())
        assertTrue(File(v2.privateStoragePath).exists())

        val detailAfterReplace = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        val slot = detailAfterReplace.slots.first { it.category.code == LegalDocumentCategoryKey.PLAN_CADASTRAL.code }
        assertEquals(DocumentVerificationStatus.PENDING, slot.effectiveStatus)

        // Suppression par l'agent mandaté -> statut repasse à MISSING et fichier supprimé
        repository.deleteDocument(assignedAgent.id, v2.id).getOrThrow()
        assertFalse(File(v2.privateStoragePath).exists())

        val detailAfterDelete = repository.getDossierDetailSync(houseProp.id, ownerUser.id).getOrThrow()
        val slotAfterDelete = detailAfterDelete.slots.first { it.category.code == LegalDocumentCategoryKey.PLAN_CADASTRAL.code }
        assertNull(slotAfterDelete.activeDocument)
        assertEquals(DocumentVerificationStatus.MISSING, slotAfterDelete.effectiveStatus)

        val actions = detailAfterDelete.history.map { it.action }
        assertTrue(actions.containsAll(listOf("UPLOADED", "APPROVED", "REPLACED", "DELETED")))
    }

    @Test
    fun testMissingExpiredAndFullVerifiedOverallStatusComputation() = runBlocking {
        repository.ensureCategoriesSeeded()

        // Terrain avec ses documents obligatoires par défaut :
        // TITRE_FONCIER, CERTIFICAT_SITUATION_JURIDIQUE, PLAN_CADASTRAL, PLAN_BORNAGE, JUSTIFICATIFS_FISCAUX_FONCIERS
        val initialDetail = repository.getDossierDetailSync(landProp.id, ownerUser.id).getOrThrow()
        assertEquals(DocumentVerificationStatus.MISSING, initialDetail.overallStatus)
        assertTrue(initialDetail.missingRequiredCount >= 4)

        val requiredCats = initialDetail.slots.filter { it.isRequired }.map { it.category.code }
        val futureExpiry = currentNow + 86_400_000L * 90

        // Dépose tous les documents requis sauf un avec une date d'expiration proche
        requiredCats.forEach { catCode ->
            val exp = if (catCode == LegalDocumentCategoryKey.CERTIFICAT_SITUATION_JURIDIQUE.code) {
                currentNow + 86_400_000L * 5 // Expire dans 5 jours
            } else {
                futureExpiry
            }
            repository.uploadOrReplaceDocument(
                actorUserId = ownerUser.id,
                propertyId = landProp.id,
                categoryCode = catCode,
                originalFileName = "${catCode.lowercase()}.pdf",
                declaredMimeType = "application/pdf",
                fileBytes = validPdfBytes,
                title = catCode,
                description = "Pièce conforme",
                issuedAt = currentNow - 86_400_000L,
                expiresAt = exp
            ).getOrThrow()
            repository.approveDocument(adminUser.id, landProp.id, catCode).getOrThrow()
        }

        // Tous validés -> Dossier VERIFIED !
        val verifiedDetail = repository.getDossierDetailSync(landProp.id, ownerUser.id).getOrThrow()
        assertEquals(DocumentVerificationStatus.VERIFIED, verifiedDetail.overallStatus)

        // Avançons le temps de 10 jours -> le Certificat de situation juridique expire automatiquement !
        currentNow += 86_400_000L * 10
        val expiredDetail = repository.getDossierDetailSync(landProp.id, ownerUser.id).getOrThrow()
        assertEquals(DocumentVerificationStatus.EXPIRED, expiredDetail.overallStatus)
        assertEquals(1, expiredDetail.expiredCount)

        // Un administrateur ne peut pas approuver un document déjà expiré
        val approveExpired = repository.approveDocument(
            adminUser.id,
            landProp.id,
            LegalDocumentCategoryKey.CERTIFICAT_SITUATION_JURIDIQUE.code
        )
        assertTrue(approveExpired.isFailure)
    }

    // =========================================================================
    // Fake DAOs en mémoire pour tests unitaires JVM rapides et déterministes
    // =========================================================================

    private fun createFakeUserDao(): UserDao {
        val usersFlow = MutableStateFlow(users.toList())
        return Proxy.newProxyInstance(
            UserDao::class.java.classLoader,
            arrayOf(UserDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getUserByIdSync" -> users.firstOrNull { it.id == args[0] as Long }
                "getUserById" -> usersFlow.map { list -> list.firstOrNull { it.id == args[0] as Long } }
                "getAllUsers" -> usersFlow
                else -> null
            }
        } as UserDao
    }

    private fun createFakePropertyDao(): PropertyDao {
        val propsFlow = MutableStateFlow(properties.toList())
        return Proxy.newProxyInstance(
            PropertyDao::class.java.classLoader,
            arrayOf(PropertyDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "getPropertyByIdSync" -> properties.firstOrNull { it.id == args[0] as Long }
                "getPropertyById" -> propsFlow.map { list -> list.firstOrNull { it.id == args[0] as Long } }
                "getAllProperties" -> propsFlow
                else -> null
            }
        } as PropertyDao
    }

    private fun createFakeInteractionDao(): InteractionDao {
        return Proxy.newProxyInstance(
            InteractionDao::class.java.classLoader,
            arrayOf(InteractionDao::class.java)
        ) { _, method, args ->
            when (method.name) {
                "insertNotification" -> {
                    val notif = args[0] as Notification
                    val nextId = idGen.incrementAndGet()
                    notifications.add(notif.copy(id = nextId))
                    nextId
                }
                else -> null
            }
        } as InteractionDao
    }

    private fun createFakeSecurityDao(): SecurityDao {
        return object : SecurityDao {
            override suspend fun insertLog(log: SecurityAuditLog): Long {
                val id = idGen.incrementAndGet()
                securityLogs.add(log.copy(id = id))
                return id
            }
            override fun getAllLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(securityLogs.toList())
            override fun getThreatLogs(): Flow<List<SecurityAuditLog>> = MutableStateFlow(securityLogs.filter { it.isThreat })
            override fun getThreatCount(): Flow<Int> = MutableStateFlow(securityLogs.count { it.isThreat })
            override suspend fun getRecentLogsSync(limit: Int): List<SecurityAuditLog> = securityLogs.takeLast(limit)
            override suspend fun clearAllLogs() {
                securityLogs.clear()
            }
        }
    }

    private fun createFakeLegalDocumentDao(): LegalDocumentDao {
        return object : LegalDocumentDao {
            override fun getAllCategories(): Flow<List<DocumentCategory>> = categoriesFlow
            override suspend fun getAllCategoriesSync(): List<DocumentCategory> = categoriesFlow.value.sortedBy { it.displayOrder }
            override suspend fun getCategoryByCode(code: String): DocumentCategory? = categoriesFlow.value.firstOrNull { it.code == code }
            override suspend fun insertCategoriesIgnore(categories: List<DocumentCategory>) {
                val current = categoriesFlow.value.toMutableList()
                categories.forEach { cat ->
                    if (current.none { it.code == cat.code }) {
                        current.add(cat.copy(id = if (cat.id == 0L) idGen.incrementAndGet() else cat.id))
                    }
                }
                categoriesFlow.value = current
            }
            override suspend fun insertCategories(categories: List<DocumentCategory>) {
                val current = categoriesFlow.value.toMutableList()
                categories.forEach { cat ->
                    current.removeAll { it.code == cat.code }
                    current.add(cat.copy(id = if (cat.id == 0L) idGen.incrementAndGet() else cat.id))
                }
                categoriesFlow.value = current
            }

            override fun getAllLegalProfiles(): Flow<List<PropertyLegalProfile>> = profilesFlow
            override suspend fun getLegalProfileForPropertySync(propertyId: Long): PropertyLegalProfile? =
                profilesFlow.value.firstOrNull { it.propertyId == propertyId }
            override suspend fun upsertLegalProfile(profile: PropertyLegalProfile) {
                val current = profilesFlow.value.toMutableList()
                current.removeAll { it.propertyId == profile.propertyId }
                current.add(profile)
                profilesFlow.value = current
            }

            override fun getAllRequirements(): Flow<List<PropertyLegalRequirement>> = requirementsFlow
            override fun getRequirementsForProperty(propertyId: Long): Flow<List<PropertyLegalRequirement>> =
                requirementsFlow.map { list -> list.filter { it.propertyId == propertyId } }
            override suspend fun getRequirementsForPropertySync(propertyId: Long): List<PropertyLegalRequirement> =
                requirementsFlow.value.filter { it.propertyId == propertyId }
            override suspend fun getRequirementSync(propertyId: Long, categoryCode: String): PropertyLegalRequirement? =
                requirementsFlow.value.firstOrNull { it.propertyId == propertyId && it.categoryCode == categoryCode }
            override suspend fun upsertRequirement(requirement: PropertyLegalRequirement): Long {
                val current = requirementsFlow.value.toMutableList()
                val existing = current.firstOrNull { it.propertyId == requirement.propertyId && it.categoryCode == requirement.categoryCode }
                val assignedId = if (requirement.id != 0L) requirement.id else existing?.id ?: idGen.incrementAndGet()
                current.removeAll { it.propertyId == requirement.propertyId && it.categoryCode == requirement.categoryCode }
                current.add(requirement.copy(id = assignedId))
                requirementsFlow.value = current
                return assignedId
            }
            override suspend fun upsertRequirements(requirements: List<PropertyLegalRequirement>) {
                requirements.forEach { upsertRequirement(it) }
            }

            override fun getAllActiveDocuments(): Flow<List<PropertyDocument>> =
                documentsFlow.map { list -> list.filter { it.isActive } }
            override suspend fun getAllActiveDocumentsSync(): List<PropertyDocument> =
                documentsFlow.value.filter { it.isActive }
            override fun getActiveDocumentsForProperty(propertyId: Long): Flow<List<PropertyDocument>> =
                documentsFlow.map { list -> list.filter { it.propertyId == propertyId && it.isActive } }
            override suspend fun getActiveDocumentsForPropertySync(propertyId: Long): List<PropertyDocument> =
                documentsFlow.value.filter { it.propertyId == propertyId && it.isActive }
            override suspend fun getActiveDocumentForCategorySync(propertyId: Long, categoryCode: String): PropertyDocument? =
                documentsFlow.value.firstOrNull { it.propertyId == propertyId && it.categoryCode == categoryCode && it.isActive }
            override suspend fun getMaxVersionForCategorySync(propertyId: Long, categoryCode: String): Int? =
                documentsFlow.value.filter { it.propertyId == propertyId && it.categoryCode == categoryCode }.maxOfOrNull { it.version }
            override suspend fun getDocumentByIdSync(documentId: Long): PropertyDocument? =
                documentsFlow.value.firstOrNull { it.id == documentId }
            override suspend fun insertDocument(document: PropertyDocument): Long {
                val id = if (document.id != 0L) document.id else idGen.incrementAndGet()
                val current = documentsFlow.value.toMutableList()
                current.removeAll { it.id == id }
                current.add(document.copy(id = id))
                documentsFlow.value = current
                return id
            }
            override suspend fun deactivateActiveDocumentsForCategory(propertyId: Long, categoryCode: String, updatedAt: Long) {
                documentsFlow.value = documentsFlow.value.map {
                    if (it.propertyId == propertyId && it.categoryCode == categoryCode && it.isActive) {
                        it.copy(isActive = false, updatedAt = updatedAt)
                    } else it
                }
            }
            override suspend fun deactivateDocumentById(documentId: Long, updatedAt: Long) {
                documentsFlow.value = documentsFlow.value.map {
                    if (it.id == documentId) it.copy(isActive = false, updatedAt = updatedAt) else it
                }
            }
            override suspend fun deleteDocumentById(documentId: Long) {
                documentsFlow.value = documentsFlow.value.filterNot { it.id == documentId }
            }

            override fun getAllVerifications(): Flow<List<DocumentVerification>> = verificationsFlow
            override suspend fun getAllVerificationsSync(): List<DocumentVerification> = verificationsFlow.value
            override fun getVerificationsForProperty(propertyId: Long): Flow<List<DocumentVerification>> =
                verificationsFlow.map { list -> list.filter { it.propertyId == propertyId } }
            override suspend fun getVerificationsForPropertySync(propertyId: Long): List<DocumentVerification> =
                verificationsFlow.value.filter { it.propertyId == propertyId }
            override suspend fun getVerificationSync(propertyId: Long, categoryCode: String): DocumentVerification? =
                verificationsFlow.value.firstOrNull { it.propertyId == propertyId && it.categoryCode == categoryCode }
            override suspend fun getVerificationByDocumentIdSync(documentId: Long): DocumentVerification? =
                verificationsFlow.value.firstOrNull { it.documentId == documentId }
            override suspend fun upsertVerification(verification: DocumentVerification): Long {
                val current = verificationsFlow.value.toMutableList()
                val existing = current.firstOrNull { it.propertyId == verification.propertyId && it.categoryCode == verification.categoryCode }
                val id = if (verification.id != 0L) verification.id else existing?.id ?: idGen.incrementAndGet()
                current.removeAll { it.propertyId == verification.propertyId && it.categoryCode == verification.categoryCode }
                current.add(verification.copy(id = id))
                verificationsFlow.value = current
                return id
            }
            override suspend fun updateVerificationStatus(verificationId: Long, status: DocumentVerificationStatus, updatedAt: Long) {
                verificationsFlow.value = verificationsFlow.value.map {
                    if (it.id == verificationId) it.copy(status = status, updatedAt = updatedAt) else it
                }
            }

            override fun getHistoryForProperty(propertyId: Long): Flow<List<DocumentVerificationHistory>> =
                historyFlow.map { list -> list.filter { it.propertyId == propertyId }.sortedByDescending { it.timestamp } }
            override suspend fun getHistoryForPropertySync(propertyId: Long): List<DocumentVerificationHistory> =
                historyFlow.value.filter { it.propertyId == propertyId }.sortedByDescending { it.timestamp }
            override fun getRecentHistory(limit: Int): Flow<List<DocumentVerificationHistory>> =
                historyFlow.map { it.sortedByDescending { e -> e.timestamp }.take(limit) }
            override suspend fun insertHistory(entry: DocumentVerificationHistory): Long {
                val id = if (entry.id != 0L) entry.id else idGen.incrementAndGet()
                val current = historyFlow.value.toMutableList()
                current.add(entry.copy(id = id))
                historyFlow.value = current
                return id
            }
        }
    }
}
