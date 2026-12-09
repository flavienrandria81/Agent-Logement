package com.madaimmo.backend.services

import com.madaimmo.backend.config.BadRequestException
import com.madaimmo.backend.config.ConflictException
import com.madaimmo.backend.config.ForbiddenException
import com.madaimmo.backend.config.NotFoundException
import com.madaimmo.backend.db.tables.CommissionRecordsTable
import com.madaimmo.backend.db.tables.DocumentCategoriesTable
import com.madaimmo.backend.db.tables.DocumentVerificationHistoryTable
import com.madaimmo.backend.db.tables.DocumentVerificationsTable
import com.madaimmo.backend.db.tables.GeoCommunesTable
import com.madaimmo.backend.db.tables.GeoDistrictsTable
import com.madaimmo.backend.db.tables.GeoFokontanyTable
import com.madaimmo.backend.db.tables.GeoQuartiersTable
import com.madaimmo.backend.db.tables.GeoRegionsTable
import com.madaimmo.backend.db.tables.GeoSyncMetadataTable
import com.madaimmo.backend.db.tables.MadagascarLocationsTable
import com.madaimmo.backend.db.tables.NotificationsTable
import com.madaimmo.backend.db.tables.PaymentReceiptsTable
import com.madaimmo.backend.db.tables.PaymentTransactionsTable
import com.madaimmo.backend.db.tables.PropertiesTable
import com.madaimmo.backend.db.tables.PropertyContractsTable
import com.madaimmo.backend.db.tables.PropertyDocumentsTable
import com.madaimmo.backend.db.tables.PropertyInquiriesTable
import com.madaimmo.backend.db.tables.PropertyLegalConfigsTable
import com.madaimmo.backend.db.tables.PropertyLegalProfilesTable
import com.madaimmo.backend.db.tables.RentSchedulesTable
import com.madaimmo.backend.db.tables.ReportsTable
import com.madaimmo.backend.db.tables.UsersTable
import com.madaimmo.backend.db.tables.VisitRequestsTable
import com.madaimmo.backend.models.dto.AdminAnalyticsDto
import com.madaimmo.backend.models.dto.AgentAnalyticsDto
import com.madaimmo.backend.models.dto.CreateMadagascarLocationRequestDto
import com.madaimmo.backend.models.dto.DocumentCategoryDto
import com.madaimmo.backend.models.dto.GeoCommuneDto
import com.madaimmo.backend.models.dto.GeoCoverageDto
import com.madaimmo.backend.models.dto.GeoDistrictDto
import com.madaimmo.backend.models.dto.GeoFokontanyDto
import com.madaimmo.backend.models.dto.GeoQuartierDto
import com.madaimmo.backend.models.dto.GeoRegionDto
import com.madaimmo.backend.models.dto.LegalCategoryChecklistItemDto
import com.madaimmo.backend.models.dto.LegalDossierPublicSummaryDto
import com.madaimmo.backend.models.dto.MadagascarLocationDto
import com.madaimmo.backend.models.dto.OwnerAnalyticsDto
import com.madaimmo.backend.models.dto.PropertyDocumentDto
import com.madaimmo.backend.models.dto.PropertyLegalDossierDto
import com.madaimmo.backend.models.dto.PropertyLegalProfileDto
import com.madaimmo.backend.models.dto.ReviewLegalDocumentRequestDto
import com.madaimmo.backend.models.dto.SyncPullResponseDto
import com.madaimmo.backend.models.dto.UpdateLegalConfigRequestDto
import com.madaimmo.backend.models.dto.UpdateLegalProfileRequestDto
import com.madaimmo.backend.models.dto.UploadLegalDocumentRequestDto
import com.madaimmo.backend.security.AuthPrincipal
import com.madaimmo.backend.security.PrivateFileStorage
import com.madaimmo.backend.services.DateTimeUtils.toEpochMillis
import org.jetbrains.exposed.sql.ResultRow
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.insertAndGetId
import org.jetbrains.exposed.sql.or
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import java.math.BigDecimal
import java.util.Base64

class ExposedLegalGeoAnalyticsService(
    private val fileStorage: PrivateFileStorage,
    private val propertyService: PropertyService,
    private val interactionService: InteractionService,
    private val financeService: FinanceService
) : LegalGeoAnalyticsService {

    companion object {
        private val ALLOWED_TENURE = setOf("TITRE_FONCIER", "CERTIFICAT_FONCIER", "COPROPRIETE", "CONSTRUCTION_EN_COURS")
        private val ALLOWED_REVIEW_STATUS = setOf("VERIFIED", "REJECTED", "EXPIRED")
    }

    override fun listDocumentCategories(): List<DocumentCategoryDto> = transaction {
        DocumentCategoriesTable.selectAll()
            .orderBy(DocumentCategoriesTable.displayOrder, SortOrder.ASC)
            .map(::mapCategory)
    }

    override fun getLegalDossier(principal: AuthPrincipal, propertyId: Long): PropertyLegalDossierDto = transaction {
        val prop = loadPropertyOrThrow(propertyId)
        assertLegalDossierAccess(principal, prop)
        buildDossier(propertyId, prop[PropertiesTable.propertyType])
    }

    override fun getPublicLegalSummary(propertyId: Long): LegalDossierPublicSummaryDto = transaction {
        val prop = loadPropertyOrThrow(propertyId)
        val dossier = buildDossier(propertyId, prop[PropertiesTable.propertyType])
        val hasVerifiedTitle = dossier.items.any {
            it.category.code in setOf("TITRE_FONCIER", "CERTIFICAT_FONCIER") && it.verificationStatus == "VERIFIED"
        }
        val badgeLabel = when {
            dossier.overallStatus == "COMPLETE" && hasVerifiedTitle -> "Dossier juridique complet & vérifié"
            hasVerifiedTitle -> "Titre foncier vérifié"
            dossier.verifiedRequiredCount > 0 -> "Dossier en cours de vérification"
            else -> "Dossier juridique à compléter"
        }
        LegalDossierPublicSummaryDto(
            propertyId = propertyId,
            overallStatus = dossier.overallStatus,
            verifiedRequiredCount = dossier.verifiedRequiredCount,
            requiredCount = dossier.requiredCount,
            hasVerifiedTitle = hasVerifiedTitle,
            badgeLabel = badgeLabel
        )
    }

    override fun updateLegalProfile(
        principal: AuthPrincipal,
        propertyId: Long,
        request: UpdateLegalProfileRequestDto
    ): PropertyLegalDossierDto = transaction {
        val prop = loadPropertyOrThrow(propertyId)
        assertLegalDossierAccess(principal, prop)

        val tenure = request.tenureRegime.trim().uppercase()
        if (tenure !in ALLOWED_TENURE) {
            throw BadRequestException("Régime foncier invalide : $tenure.")
        }
        val now = DateTimeUtils.nowUtc()
        val exists = PropertyLegalProfilesTable.selectAll()
            .where { PropertyLegalProfilesTable.propertyId eq propertyId }
            .any()
        if (exists) {
            PropertyLegalProfilesTable.update({ PropertyLegalProfilesTable.propertyId eq propertyId }) {
                it[tenureRegime] = tenure
                it[isCoOwnership] = request.isCoOwnership
                it[isExistingConstruction] = request.isExistingConstruction
                it[updatedByUserId] = principal.userId
                it[updatedAt] = now
            }
        } else {
            PropertyLegalProfilesTable.insert {
                it[PropertyLegalProfilesTable.propertyId] = propertyId
                it[tenureRegime] = tenure
                it[isCoOwnership] = request.isCoOwnership
                it[isExistingConstruction] = request.isExistingConstruction
                it[updatedByUserId] = principal.userId
                it[updatedAt] = now
            }
        }
        buildDossier(propertyId, prop[PropertiesTable.propertyType])
    }

    override fun updateLegalConfig(
        principal: AuthPrincipal,
        propertyId: Long,
        request: UpdateLegalConfigRequestDto
    ): PropertyLegalDossierDto = transaction {
        val prop = loadPropertyOrThrow(propertyId)
        assertLegalDossierAccess(principal, prop)
        if (request.requestedByAdmin && principal.role != "ADMIN") {
            throw ForbiddenException("Seul l'administrateur peut exiger une pièce complémentaire.")
        }
        val catCode = request.categoryCode.trim().uppercase()
        if (!DocumentCategoriesTable.selectAll().where { DocumentCategoriesTable.code eq catCode }.any()) {
            throw NotFoundException("Catégorie de document '$catCode' introuvable.")
        }

        val now = DateTimeUtils.nowUtc()
        val exists = PropertyLegalConfigsTable.selectAll().where {
            (PropertyLegalConfigsTable.propertyId eq propertyId) and (PropertyLegalConfigsTable.categoryCode eq catCode)
        }.any()
        if (exists) {
            PropertyLegalConfigsTable.update({
                (PropertyLegalConfigsTable.propertyId eq propertyId) and (PropertyLegalConfigsTable.categoryCode eq catCode)
            }) {
                it[isApplicable] = request.isApplicable
                it[isRequired] = request.isRequired
                it[requestedByAdmin] = request.requestedByAdmin
                it[adminRequestNote] = request.adminRequestNote?.trim()
                it[updatedAt] = now
            }
        } else {
            PropertyLegalConfigsTable.insert {
                it[PropertyLegalConfigsTable.propertyId] = propertyId
                it[categoryCode] = catCode
                it[isApplicable] = request.isApplicable
                it[isRequired] = request.isRequired
                it[requestedByAdmin] = request.requestedByAdmin
                it[adminRequestNote] = request.adminRequestNote?.trim()
                it[updatedAt] = now
            }
        }
        buildDossier(propertyId, prop[PropertiesTable.propertyType])
    }

    override fun uploadLegalDocument(
        principal: AuthPrincipal,
        propertyId: Long,
        request: UploadLegalDocumentRequestDto
    ): PropertyDocumentDto = transaction {
        val prop = loadPropertyOrThrow(propertyId)
        assertLegalDossierAccess(principal, prop)

        val catCode = request.categoryCode.trim().uppercase()
        if (!DocumentCategoriesTable.selectAll().where { DocumentCategoriesTable.code eq catCode }.any()) {
            throw NotFoundException("Catégorie '$catCode' introuvable.")
        }
        val bytes = runCatching { Base64.getDecoder().decode(request.contentBase64.trim()) }
            .getOrElse { throw BadRequestException("Encodage Base64 du document invalide.") }
        val stored = fileStorage.storePrivateDocument(
            subDirectory = "legal/property_$propertyId/$catCode",
            originalFileName = request.fileName,
            bytes = bytes
        )

        val now = DateTimeUtils.nowUtc()
        val issuedAt = request.issuedAtMillis?.let(DateTimeUtils::fromMillis) ?: now
        val expiresAt = request.expiresAtMillis?.let(DateTimeUtils::fromMillis)
        if (expiresAt != null && expiresAt.isBefore(issuedAt)) {
            throw BadRequestException("La date d'expiration doit être postérieure à la date d'émission.")
        }

        val currentMaxVersion = PropertyDocumentsTable.selectAll().where {
            (PropertyDocumentsTable.propertyId eq propertyId) and (PropertyDocumentsTable.categoryCode eq catCode)
        }.maxOfOrNull { it[PropertyDocumentsTable.version] } ?: 0

        PropertyDocumentsTable.update({
            (PropertyDocumentsTable.propertyId eq propertyId) and
                (PropertyDocumentsTable.categoryCode eq catCode) and
                (PropertyDocumentsTable.isActive eq true)
        }) {
            it[isActive] = false
            it[updatedAt] = now
        }

        val docId = PropertyDocumentsTable.insertAndGetId {
            it[PropertyDocumentsTable.propertyId] = propertyId
            it[categoryCode] = catCode
            it[uploadedByUserId] = principal.userId
            it[title] = request.title.trim().ifBlank { stored.originalFileName }
            it[description] = request.description.trim()
            it[fileName] = stored.originalFileName
            it[mimeType] = stored.mimeType
            it[fileSizeBytes] = stored.fileSizeBytes
            it[sha256Checksum] = stored.sha256Checksum
            it[privateStoragePath] = stored.relativePath
            it[PropertyDocumentsTable.issuedAt] = issuedAt
            it[PropertyDocumentsTable.expiresAt] = expiresAt
            it[version] = currentMaxVersion + 1
            it[isActive] = true
            it[createdAt] = now
            it[updatedAt] = now
        }.value

        val existingVerif = DocumentVerificationsTable.selectAll().where {
            (DocumentVerificationsTable.propertyId eq propertyId) and (DocumentVerificationsTable.categoryCode eq catCode)
        }.singleOrNull()
        val prevVerifStatus = existingVerif?.get(DocumentVerificationsTable.status)

        if (existingVerif != null) {
            DocumentVerificationsTable.update({ DocumentVerificationsTable.id eq existingVerif[DocumentVerificationsTable.id].value }) {
                it[documentId] = docId
                it[status] = "PENDING"
                it[rejectionReason] = null
                it[verifiedAt] = null
                it[updatedAt] = now
            }
        } else {
            DocumentVerificationsTable.insert {
                it[DocumentVerificationsTable.propertyId] = propertyId
                it[documentId] = docId
                it[categoryCode] = catCode
                it[status] = "PENDING"
                it[updatedAt] = now
            }
        }

        DocumentVerificationHistoryTable.insert {
            it[DocumentVerificationHistoryTable.propertyId] = propertyId
            it[documentId] = docId
            it[categoryCode] = catCode
            it[actorUserId] = principal.userId
            it[actorName] = loadUserFullName(principal.userId)
            it[actorRole] = principal.role
            it[action] = "UPLOADED"
            it[previousStatus] = prevVerifStatus
            it[newStatus] = "PENDING"
            it[comment] = "Téléversement version ${currentMaxVersion + 1}"
            it[timestamp] = now
        }

        val docRow = PropertyDocumentsTable.selectAll().where { PropertyDocumentsTable.id eq docId }.single()
        val verifRow = DocumentVerificationsTable.selectAll().where {
            (DocumentVerificationsTable.propertyId eq propertyId) and (DocumentVerificationsTable.categoryCode eq catCode)
        }.single()
        mapDocument(docRow, verifRow)
    }

    override fun downloadLegalDocument(principal: AuthPrincipal, docId: Long): BinaryDownloadResult = transaction {
        val doc = PropertyDocumentsTable.selectAll().where { PropertyDocumentsTable.id eq docId }.singleOrNull()
            ?: throw NotFoundException("Document juridique #$docId introuvable.")
        val prop = loadPropertyOrThrow(doc[PropertyDocumentsTable.propertyId].value)
        assertLegalDossierAccess(principal, prop)

        val (_, bytes) = fileStorage.readPrivateFile(doc[PropertyDocumentsTable.privateStoragePath])
            ?: throw NotFoundException("Fichier physique introuvable.")
        BinaryDownloadResult(
            fileName = doc[PropertyDocumentsTable.fileName],
            mimeType = doc[PropertyDocumentsTable.mimeType],
            bytes = bytes
        )
    }

    override fun reviewLegalDocument(
        principal: AuthPrincipal,
        docId: Long,
        request: ReviewLegalDocumentRequestDto
    ): PropertyDocumentDto = transaction {
        if (principal.role != "ADMIN") {
            throw ForbiddenException("Seul l'administrateur peut valider ou rejeter une pièce juridique.")
        }
        val newStatus = request.status.trim().uppercase()
        if (newStatus !in ALLOWED_REVIEW_STATUS) {
            throw BadRequestException("Statut de vérification juridique invalide : $newStatus.")
        }
        val doc = PropertyDocumentsTable.selectAll().where { PropertyDocumentsTable.id eq docId }.singleOrNull()
            ?: throw NotFoundException("Document juridique #$docId introuvable.")
        val propertyId = doc[PropertyDocumentsTable.propertyId].value
        val catCode = doc[PropertyDocumentsTable.categoryCode]
        val now = DateTimeUtils.nowUtc()

        val verif = DocumentVerificationsTable.selectAll().where {
            (DocumentVerificationsTable.propertyId eq propertyId) and (DocumentVerificationsTable.categoryCode eq catCode)
        }.singleOrNull()
        val prevStatus = verif?.get(DocumentVerificationsTable.status)

        if (verif != null) {
            DocumentVerificationsTable.update({ DocumentVerificationsTable.id eq verif[DocumentVerificationsTable.id].value }) {
                it[documentId] = docId
                it[status] = newStatus
                it[reviewedByAdminId] = principal.userId
                it[rejectionReason] = if (newStatus == "REJECTED") request.reason?.trim() else null
                it[verifiedAt] = if (newStatus == "VERIFIED") now else null
                it[updatedAt] = now
            }
        } else {
            DocumentVerificationsTable.insert {
                it[DocumentVerificationsTable.propertyId] = propertyId
                it[documentId] = docId
                it[categoryCode] = catCode
                it[status] = newStatus
                it[reviewedByAdminId] = principal.userId
                it[rejectionReason] = if (newStatus == "REJECTED") request.reason?.trim() else null
                it[verifiedAt] = if (newStatus == "VERIFIED") now else null
                it[updatedAt] = now
            }
        }

        DocumentVerificationHistoryTable.insert {
            it[DocumentVerificationHistoryTable.propertyId] = propertyId
            it[documentId] = docId
            it[categoryCode] = catCode
            it[actorUserId] = principal.userId
            it[actorName] = loadUserFullName(principal.userId)
            it[actorRole] = principal.role
            it[action] = "ADMIN_REVIEW_$newStatus"
            it[previousStatus] = prevStatus
            it[DocumentVerificationHistoryTable.newStatus] = newStatus
            it[comment] = request.reason?.trim().orEmpty()
            it[timestamp] = now
        }

        val updatedVerif = DocumentVerificationsTable.selectAll().where {
            (DocumentVerificationsTable.propertyId eq propertyId) and (DocumentVerificationsTable.categoryCode eq catCode)
        }.single()
        mapDocument(doc, updatedVerif)
    }

    override fun deleteLegalDocument(principal: AuthPrincipal, docId: Long): com.madaimmo.backend.models.dto.MessageResponseDto = transaction {
        val doc = PropertyDocumentsTable.selectAll().where { PropertyDocumentsTable.id eq docId }.singleOrNull()
            ?: throw NotFoundException("Document juridique #$docId introuvable.")
        val propertyId = doc[PropertyDocumentsTable.propertyId].value
        val prop = loadPropertyOrThrow(propertyId)
        assertLegalDossierAccess(principal, prop)

        val now = DateTimeUtils.nowUtc()
        PropertyDocumentsTable.update({ PropertyDocumentsTable.id eq docId }) {
            it[isActive] = false
            it[updatedAt] = now
        }
        fileStorage.deletePrivateFile(doc[PropertyDocumentsTable.privateStoragePath])
        com.madaimmo.backend.models.dto.MessageResponseDto("Document juridique #$docId archivé.")
    }

    override fun listRegions(): List<GeoRegionDto> = transaction {
        GeoRegionsTable.selectAll().orderBy(GeoRegionsTable.name, SortOrder.ASC).map {
            GeoRegionDto(
                id = it[GeoRegionsTable.id].value,
                code = it[GeoRegionsTable.code],
                name = it[GeoRegionsTable.name],
                province = it[GeoRegionsTable.province],
                chefLieu = it[GeoRegionsTable.chefLieu],
                latitude = it[GeoRegionsTable.latitude],
                longitude = it[GeoRegionsTable.longitude],
                source = it[GeoRegionsTable.dataSource]
            )
        }
    }

    override fun listDistricts(regionId: Long?): List<GeoDistrictDto> = transaction {
        val q = if (regionId != null) {
            GeoDistrictsTable.selectAll().where { GeoDistrictsTable.regionId eq regionId }
        } else GeoDistrictsTable.selectAll()
        q.orderBy(GeoDistrictsTable.name, SortOrder.ASC).map {
            GeoDistrictDto(
                id = it[GeoDistrictsTable.id].value,
                regionId = it[GeoDistrictsTable.regionId].value,
                code = it[GeoDistrictsTable.code],
                name = it[GeoDistrictsTable.name],
                chefLieu = it[GeoDistrictsTable.chefLieu],
                latitude = it[GeoDistrictsTable.latitude],
                longitude = it[GeoDistrictsTable.longitude],
                source = it[GeoDistrictsTable.dataSource]
            )
        }
    }

    override fun listCommunes(districtId: Long?): List<GeoCommuneDto> = transaction {
        val q = if (districtId != null) {
            GeoCommunesTable.selectAll().where { GeoCommunesTable.districtId eq districtId }
        } else GeoCommunesTable.selectAll()
        q.orderBy(GeoCommunesTable.name, SortOrder.ASC).map {
            GeoCommuneDto(
                id = it[GeoCommunesTable.id].value,
                districtId = it[GeoCommunesTable.districtId].value,
                code = it[GeoCommunesTable.code],
                name = it[GeoCommunesTable.name],
                communeType = it[GeoCommunesTable.communeType],
                latitude = it[GeoCommunesTable.latitude],
                longitude = it[GeoCommunesTable.longitude],
                source = it[GeoCommunesTable.dataSource]
            )
        }
    }

    override fun listFokontany(communeId: Long?): List<GeoFokontanyDto> = transaction {
        val q = if (communeId != null) {
            GeoFokontanyTable.selectAll().where { GeoFokontanyTable.communeId eq communeId }
        } else GeoFokontanyTable.selectAll()
        q.orderBy(GeoFokontanyTable.name, SortOrder.ASC).map {
            GeoFokontanyDto(
                id = it[GeoFokontanyTable.id].value,
                communeId = it[GeoFokontanyTable.communeId].value,
                code = it[GeoFokontanyTable.code],
                name = it[GeoFokontanyTable.name],
                source = it[GeoFokontanyTable.dataSource]
            )
        }
    }

    override fun listQuartiers(communeId: Long?, fokontanyId: Long?): List<GeoQuartierDto> = transaction {
        val q = when {
            fokontanyId != null -> GeoQuartiersTable.selectAll().where { GeoQuartiersTable.fokontanyId eq fokontanyId }
            communeId != null -> GeoQuartiersTable.selectAll().where { GeoQuartiersTable.communeId eq communeId }
            else -> GeoQuartiersTable.selectAll()
        }
        q.orderBy(GeoQuartiersTable.name, SortOrder.ASC).map {
            GeoQuartierDto(
                id = it[GeoQuartiersTable.id].value,
                communeId = it[GeoQuartiersTable.communeId].value,
                fokontanyId = it[GeoQuartiersTable.fokontanyId]?.value,
                fokontanyName = it[GeoQuartiersTable.fokontanyName],
                name = it[GeoQuartiersTable.name],
                source = it[GeoQuartiersTable.dataSource]
            )
        }
    }

    override fun getGeoCoverage(): GeoCoverageDto = transaction {
        val meta = GeoSyncMetadataTable.selectAll().where { GeoSyncMetadataTable.id eq 1 }.singleOrNull()
        GeoCoverageDto(
            regionsCount = GeoRegionsTable.selectAll().count().toInt(),
            districtsCount = GeoDistrictsTable.selectAll().count().toInt(),
            communesCount = GeoCommunesTable.selectAll().count().toInt(),
            fokontanyCount = GeoFokontanyTable.selectAll().count().toInt(),
            quartiersCount = GeoQuartiersTable.selectAll().count().toInt(),
            dataSource = meta?.get(GeoSyncMetadataTable.dataSource) ?: "Référentiel local MadaImmo",
            statusMessage = meta?.get(GeoSyncMetadataTable.statusMessage) ?: "Prêt",
            lastSyncAtMillis = meta?.get(GeoSyncMetadataTable.lastSyncAt)?.toEpochMillis()
        )
    }

    override fun listLocations(): List<MadagascarLocationDto> = transaction {
        MadagascarLocationsTable.selectAll().orderBy(MadagascarLocationsTable.city, SortOrder.ASC).map(::mapLocation)
    }

    override fun createLocation(
        principal: AuthPrincipal,
        request: CreateMadagascarLocationRequestDto
    ): MadagascarLocationDto = transaction {
        if (principal.role != "ADMIN") throw ForbiddenException("Seul l'administrateur peut gérer les localités.")
        val id = MadagascarLocationsTable.insertAndGetId {
            it[province] = request.province.trim()
            it[region] = request.region.trim()
            it[city] = request.city.trim()
            it[districts] = request.districts.trim()
            it[isEnabled] = request.isEnabled
            it[updatedAt] = DateTimeUtils.nowUtc()
        }.value
        mapLocation(MadagascarLocationsTable.selectAll().where { MadagascarLocationsTable.id eq id }.single())
    }

    override fun toggleLocation(principal: AuthPrincipal, locationId: Long, isEnabled: Boolean): MadagascarLocationDto = transaction {
        if (principal.role != "ADMIN") throw ForbiddenException("Seul l'administrateur peut activer/désactiver une localité.")
        MadagascarLocationsTable.selectAll().where { MadagascarLocationsTable.id eq locationId }.singleOrNull()
            ?: throw NotFoundException("Localité #$locationId introuvable.")
        MadagascarLocationsTable.update({ MadagascarLocationsTable.id eq locationId }) {
            it[MadagascarLocationsTable.isEnabled] = isEnabled
            it[updatedAt] = DateTimeUtils.nowUtc()
        }
        mapLocation(MadagascarLocationsTable.selectAll().where { MadagascarLocationsTable.id eq locationId }.single())
    }

    override fun getAdminAnalytics(principal: AuthPrincipal): AdminAnalyticsDto = transaction {
        if (principal.role != "ADMIN") throw ForbiddenException("Statistiques globales réservées à l'administrateur.")

        val users = UsersTable.selectAll().where { UsersTable.deletedAt.isNull() }.toList()
        val props = PropertiesTable.selectAll().where { PropertiesTable.deletedAt.isNull() }.toList()
        val contracts = PropertyContractsTable.selectAll().toList()
        val payments = PaymentTransactionsTable.selectAll().where { PaymentTransactionsTable.status eq "CONFIRMED" }.toList()
        val commissions = CommissionRecordsTable.selectAll().where { CommissionRecordsTable.status neq "CANCELLED" }.toList()

        val confirmedByContract = payments.groupBy { it[PaymentTransactionsTable.contractId].value }
        val finalizedContracts = contracts.filter { c ->
            val prop = props.firstOrNull { it[PropertiesTable.id].value == c[PropertyContractsTable.propertyId].value }
            val propStatus = prop?.get(PropertiesTable.status)
            val confirmed = confirmedByContract[c[PropertyContractsTable.id].value].orEmpty()
            val paidSum = confirmed.fold(BigDecimal.ZERO) { acc, r -> acc.add(r[PaymentTransactionsTable.amountMga]) }
            c[PropertyContractsTable.clientConfirmedAt] != null && confirmed.isNotEmpty() && when (c[PropertyContractsTable.contractType]) {
                "SALE" -> c[PropertyContractsTable.status] == "COMPLETED" && propStatus == "SOLD" && paidSum >= c[PropertyContractsTable.amount]
                "RENT" -> c[PropertyContractsTable.status] in setOf("ACTIVE", "COMPLETED") && propStatus == "RENTED"
                else -> false
            }
        }

        val finalizedRevenue = finalizedContracts.sumOf {
            confirmedByContract[it[PropertyContractsTable.id].value].orEmpty()
                .fold(BigDecimal.ZERO) { acc, p -> acc.add(p[PaymentTransactionsTable.amountMga]) }
                .toDouble()
        }

        AdminAnalyticsDto(
            totalUsers = users.size,
            ownersCount = users.count { it[UsersTable.role] == "OWNER" },
            agentsCount = users.count { it[UsersTable.role] == "AGENT" },
            standardUsersCount = users.count { it[UsersTable.role] == "USER" },
            pendingApprovalsCount = users.count { it[UsersTable.accountStatus] == "PENDING_APPROVAL" },
            suspendedUsersCount = users.count { it[UsersTable.isSuspended] },
            totalProperties = props.size,
            publishedProperties = props.count { it[PropertiesTable.status] == "PUBLISHED" },
            pendingProperties = props.count { it[PropertiesTable.status] == "PENDING" },
            reservedProperties = props.count { it[PropertiesTable.status] == "RESERVED" },
            rentedProperties = props.count { it[PropertiesTable.status] == "RENTED" },
            soldProperties = props.count { it[PropertiesTable.status] == "SOLD" },
            archivedProperties = props.count { it[PropertiesTable.status] == "ARCHIVED" },
            finalizedRentalsCount = finalizedContracts.count { it[PropertyContractsTable.contractType] == "RENT" },
            finalizedSalesCount = finalizedContracts.count { it[PropertyContractsTable.contractType] == "SALE" },
            finalizedRevenueMga = finalizedRevenue,
            confirmedPaymentsCount = payments.size,
            confirmedPaymentsMga = payments.sumOf { it[PaymentTransactionsTable.amountMga].toDouble() },
            totalCommissionsMga = commissions.sumOf { it[CommissionRecordsTable.totalCommissionMga].toDouble() },
            validatedCommissionsMga = commissions.filter { it[CommissionRecordsTable.status] in setOf("VALIDATED", "PAID") }
                .sumOf { it[CommissionRecordsTable.totalCommissionMga].toDouble() },
            paidCommissionsMga = commissions.filter { it[CommissionRecordsTable.status] == "PAID" }
                .sumOf { it[CommissionRecordsTable.totalCommissionMga].toDouble() },
            totalVisits = VisitRequestsTable.selectAll().count().toInt(),
            pendingReports = ReportsTable.selectAll().where { ReportsTable.status eq "PENDING" }.count().toInt(),
            openInquiries = PropertyInquiriesTable.selectAll().where {
                PropertyInquiriesTable.deletedAt.isNull() and
                    (PropertyInquiriesTable.status inList listOf("PENDING", "NEGOTIATION"))
            }.count().toInt()
        )
    }

    override fun getOwnerAnalytics(principal: AuthPrincipal): OwnerAnalyticsDto = transaction {
        if (principal.role !in setOf("OWNER", "ADMIN")) throw ForbiddenException("Statistiques propriétaire refusées.")
        val props = PropertiesTable.selectAll().where {
            (PropertiesTable.ownerId eq principal.userId) and PropertiesTable.deletedAt.isNull()
        }.toList()
        val contracts = PropertyContractsTable.selectAll().where { PropertyContractsTable.ownerId eq principal.userId }.toList()
        val payments = PaymentTransactionsTable.selectAll().where {
            (PaymentTransactionsTable.beneficiaryUserId eq principal.userId) and (PaymentTransactionsTable.status eq "CONFIRMED")
        }.toList()
        val schedules = RentSchedulesTable.selectAll().where {
            (RentSchedulesTable.ownerId eq principal.userId) and (RentSchedulesTable.status inList listOf("DUE", "LATE", "UPCOMING"))
        }.toList()

        val propIds = props.map { it[PropertiesTable.id].value }.toSet()
        OwnerAnalyticsDto(
            ownerId = principal.userId,
            totalProperties = props.size,
            publishedProperties = props.count { it[PropertiesTable.status] == "PUBLISHED" },
            rentedProperties = props.count { it[PropertiesTable.status] == "RENTED" },
            soldProperties = props.count { it[PropertiesTable.status] == "SOLD" },
            finalizedRentalsCount = countFinalizedForContracts(contracts, props, payments, "RENT"),
            finalizedSalesCount = countFinalizedForContracts(contracts, props, payments, "SALE"),
            collectedPaymentsMga = payments.sumOf { it[PaymentTransactionsTable.amountMga].toDouble() },
            pendingSchedulesMga = schedules.sumOf { it[RentSchedulesTable.amountMga].toDouble() },
            activeContractsCount = contracts.count { it[PropertyContractsTable.status] == "ACTIVE" },
            completedContractsCount = contracts.count { it[PropertyContractsTable.status] == "COMPLETED" },
            openInquiriesCount = if (propIds.isEmpty()) 0 else PropertyInquiriesTable.selectAll().where {
                (PropertyInquiriesTable.propertyId inList propIds) and
                    PropertyInquiriesTable.deletedAt.isNull() and
                    (PropertyInquiriesTable.status inList listOf("PENDING", "NEGOTIATION"))
            }.count().toInt(),
            totalVisitsCount = if (propIds.isEmpty()) 0 else VisitRequestsTable.selectAll().where {
                VisitRequestsTable.propertyId inList propIds
            }.count().toInt()
        )
    }

    override fun getAgentAnalytics(principal: AuthPrincipal): AgentAnalyticsDto = transaction {
        if (principal.role !in setOf("AGENT", "ADMIN")) throw ForbiddenException("Statistiques agent refusées.")
        val props = PropertiesTable.selectAll().where {
            (PropertiesTable.managedByAgentId eq principal.userId) and PropertiesTable.deletedAt.isNull()
        }.toList()
        val contracts = PropertyContractsTable.selectAll().where { PropertyContractsTable.agentId eq principal.userId }.toList()
        val contractIds = contracts.map { it[PropertyContractsTable.id].value }
        val payments = if (contractIds.isEmpty()) emptyList() else PaymentTransactionsTable.selectAll().where {
            (PaymentTransactionsTable.contractId inList contractIds) and (PaymentTransactionsTable.status eq "CONFIRMED")
        }.toList()
        val commissions = CommissionRecordsTable.selectAll().where {
            (CommissionRecordsTable.agentId eq principal.userId) and (CommissionRecordsTable.status neq "CANCELLED")
        }.toList()
        val propIds = props.map { it[PropertiesTable.id].value }.toSet()

        AgentAnalyticsDto(
            agentId = principal.userId,
            managedPropertiesCount = props.size,
            publishedProperties = props.count { it[PropertiesTable.status] == "PUBLISHED" },
            finalizedRentalsCount = countFinalizedForContracts(contracts, props, payments, "RENT"),
            finalizedSalesCount = countFinalizedForContracts(contracts, props, payments, "SALE"),
            totalAgentCommissionsMga = commissions.sumOf { it[CommissionRecordsTable.agentAmountMga].toDouble() },
            validatedAgentCommissionsMga = commissions.filter { it[CommissionRecordsTable.status] in setOf("VALIDATED", "PAID") }
                .sumOf { it[CommissionRecordsTable.agentAmountMga].toDouble() },
            paidAgentCommissionsMga = commissions.filter { it[CommissionRecordsTable.status] == "PAID" }
                .sumOf { it[CommissionRecordsTable.agentAmountMga].toDouble() },
            collectedManagedPaymentsMga = payments.sumOf { it[PaymentTransactionsTable.amountMga].toDouble() },
            openInquiriesCount = if (propIds.isEmpty()) 0 else PropertyInquiriesTable.selectAll().where {
                (PropertyInquiriesTable.propertyId inList propIds) and
                    PropertyInquiriesTable.deletedAt.isNull() and
                    (PropertyInquiriesTable.status inList listOf("PENDING", "NEGOTIATION"))
            }.count().toInt(),
            totalVisitsCount = if (propIds.isEmpty()) 0 else VisitRequestsTable.selectAll().where {
                VisitRequestsTable.propertyId inList propIds
            }.count().toInt()
        )
    }

    override fun pullSync(principal: AuthPrincipal, sinceMillis: Long): SyncPullResponseDto {
        val nowMillis = System.currentTimeMillis()
        val properties = if (principal.role == "ADMIN") {
            propertyService.searchProperties(principal, limit = 500)
        } else {
            (propertyService.searchProperties(principal, limit = 500) + propertyService.listMyProperties(principal))
                .distinctBy { it.id }
        }.filter { it.updatedAtMillis >= sinceMillis }

        val inquiries = interactionService.listInquiries(principal).filter { it.updatedAtMillis >= sinceMillis }
        val visits = interactionService.listVisits(principal).filter { it.updatedAtMillis >= sinceMillis }
        val contracts = financeService.listContracts(principal).filter { it.updatedAtMillis >= sinceMillis }
        val schedules = financeService.listRentSchedules(principal).filter { it.createdAtMillis >= sinceMillis }
        val payments = financeService.listPayments(principal).filter {
            (it.confirmedAtMillis ?: it.submittedAtMillis) >= sinceMillis
        }
        val receipts = financeService.listReceipts(principal).filter { it.issuedAtMillis >= sinceMillis }
        val commissions = if (principal.role in setOf("ADMIN", "AGENT", "OWNER")) {
            financeService.listCommissions(principal).filter { it.createdAtMillis >= sinceMillis }
        } else emptyList()
        val notifications = interactionService.listNotifications(principal).filter { it.createdAtMillis >= sinceMillis }

        return SyncPullResponseDto(
            serverTimestampMillis = nowMillis,
            properties = properties,
            inquiries = inquiries,
            visits = visits,
            contracts = contracts,
            rentSchedules = schedules,
            payments = payments,
            receipts = receipts,
            commissions = commissions,
            notifications = notifications
        )
    }

    private fun countFinalizedForContracts(
        contracts: List<ResultRow>,
        props: List<ResultRow>,
        payments: List<ResultRow>,
        type: String
    ): Int {
        val byContract = payments.groupBy { it[PaymentTransactionsTable.contractId].value }
        return contracts.count { c ->
            if (c[PropertyContractsTable.contractType] != type) return@count false
            val prop = props.firstOrNull { it[PropertiesTable.id].value == c[PropertyContractsTable.propertyId].value }
                ?: return@count false
            val confirmed = byContract[c[PropertyContractsTable.id].value].orEmpty()
            val paid = confirmed.fold(BigDecimal.ZERO) { acc, p -> acc.add(p[PaymentTransactionsTable.amountMga]) }
            c[PropertyContractsTable.clientConfirmedAt] != null && confirmed.isNotEmpty() && when (type) {
                "SALE" -> c[PropertyContractsTable.status] == "COMPLETED" && prop[PropertiesTable.status] == "SOLD" && paid >= c[PropertyContractsTable.amount]
                "RENT" -> c[PropertyContractsTable.status] in setOf("ACTIVE", "COMPLETED") && prop[PropertiesTable.status] == "RENTED"
                else -> false
            }
        }
    }

    private fun buildDossier(propertyId: Long, propertyType: String): PropertyLegalDossierDto {
        val now = DateTimeUtils.nowUtc()
        val profileRow = PropertyLegalProfilesTable.selectAll()
            .where { PropertyLegalProfilesTable.propertyId eq propertyId }
            .singleOrNull() ?: run {
            PropertyLegalProfilesTable.insert {
                it[PropertyLegalProfilesTable.propertyId] = propertyId
                it[tenureRegime] = "TITRE_FONCIER"
                it[isCoOwnership] = propertyType in setOf("APARTMENT", "STUDIO")
                it[isExistingConstruction] = true
                it[updatedAt] = now
            }
            PropertyLegalProfilesTable.selectAll().where { PropertyLegalProfilesTable.propertyId eq propertyId }.single()
        }

        val categories = DocumentCategoriesTable.selectAll()
            .orderBy(DocumentCategoriesTable.displayOrder, SortOrder.ASC)
            .toList()
        val configs = PropertyLegalConfigsTable.selectAll()
            .where { PropertyLegalConfigsTable.propertyId eq propertyId }
            .associateBy { it[PropertyLegalConfigsTable.categoryCode] }
        val activeDocs = PropertyDocumentsTable.selectAll().where {
            (PropertyDocumentsTable.propertyId eq propertyId) and (PropertyDocumentsTable.isActive eq true)
        }.associateBy { it[PropertyDocumentsTable.categoryCode] }
        val verifs = DocumentVerificationsTable.selectAll()
            .where { DocumentVerificationsTable.propertyId eq propertyId }
            .associateBy { it[DocumentVerificationsTable.categoryCode] }

        val items = categories.map { cat ->
            val code = cat[DocumentCategoriesTable.code]
            val cfg = configs[code]
            val isApplicable = cfg?.get(PropertyLegalConfigsTable.isApplicable)
                ?: (propertyType in cat[DocumentCategoriesTable.applicablePropertyTypesCsv].split(","))
            val isRequired = cfg?.get(PropertyLegalConfigsTable.isRequired) ?: cat[DocumentCategoriesTable.defaultRequired]
            val doc = activeDocs[code]
            val verif = verifs[code]
            LegalCategoryChecklistItemDto(
                category = mapCategory(cat),
                isApplicable = isApplicable,
                isRequired = isRequired,
                requestedByAdmin = cfg?.get(PropertyLegalConfigsTable.requestedByAdmin) ?: false,
                adminRequestNote = cfg?.get(PropertyLegalConfigsTable.adminRequestNote),
                verificationStatus = verif?.get(DocumentVerificationsTable.status) ?: "MISSING",
                activeDocument = doc?.let { mapDocument(it, verif) }
            )
        }

        val requiredItems = items.filter { it.isApplicable && it.isRequired }
        val verifiedCount = requiredItems.count { it.verificationStatus == "VERIFIED" }
        val completionPercent = if (requiredItems.isEmpty()) 100 else (verifiedCount * 100) / requiredItems.size
        val overallStatus = when {
            requiredItems.isNotEmpty() && verifiedCount == requiredItems.size -> "COMPLETE"
            items.any { it.verificationStatus == "REJECTED" } -> "ACTION_REQUIRED"
            items.any { it.verificationStatus == "PENDING" } -> "IN_REVIEW"
            verifiedCount > 0 -> "PARTIAL"
            else -> "INCOMPLETE"
        }

        return PropertyLegalDossierDto(
            propertyId = propertyId,
            profile = PropertyLegalProfileDto(
                propertyId = propertyId,
                tenureRegime = profileRow[PropertyLegalProfilesTable.tenureRegime],
                isCoOwnership = profileRow[PropertyLegalProfilesTable.isCoOwnership],
                isExistingConstruction = profileRow[PropertyLegalProfilesTable.isExistingConstruction],
                updatedByUserId = profileRow[PropertyLegalProfilesTable.updatedByUserId]?.value,
                updatedAtMillis = profileRow[PropertyLegalProfilesTable.updatedAt].toEpochMillis()
            ),
            items = items,
            requiredCount = requiredItems.size,
            verifiedRequiredCount = verifiedCount,
            completionPercent = completionPercent,
            overallStatus = overallStatus
        )
    }

    private fun loadPropertyOrThrow(propertyId: Long): ResultRow =
        PropertiesTable.selectAll()
            .where { (PropertiesTable.id eq propertyId) and PropertiesTable.deletedAt.isNull() }
            .singleOrNull() ?: throw NotFoundException("Bien immobilier #$propertyId introuvable.")

    private fun assertLegalDossierAccess(principal: AuthPrincipal, prop: ResultRow) {
        if (principal.role == "ADMIN") return
        val allowed = prop[PropertiesTable.ownerId].value == principal.userId ||
            prop[PropertiesTable.managedByAgentId]?.value == principal.userId
        if (!allowed) throw ForbiddenException("Accès refusé aux pièces juridiques privées de ce bien.")
    }

    private fun loadUserFullName(userId: Long): String {
        val row = UsersTable.selectAll().where { UsersTable.id eq userId }.singleOrNull() ?: return "Utilisateur"
        return "${row[UsersTable.firstName]} ${row[UsersTable.lastName]}".trim()
    }

    private fun mapCategory(row: ResultRow): DocumentCategoryDto = DocumentCategoryDto(
        id = row[DocumentCategoriesTable.id].value,
        code = row[DocumentCategoriesTable.code],
        label = row[DocumentCategoriesTable.label],
        description = row[DocumentCategoriesTable.description],
        applicablePropertyTypesCsv = row[DocumentCategoriesTable.applicablePropertyTypesCsv],
        defaultRequired = row[DocumentCategoriesTable.defaultRequired],
        requiresExpirationDate = row[DocumentCategoriesTable.requiresExpirationDate],
        displayOrder = row[DocumentCategoriesTable.displayOrder]
    )

    private fun mapDocument(doc: ResultRow, verif: ResultRow?): PropertyDocumentDto = PropertyDocumentDto(
        id = doc[PropertyDocumentsTable.id].value,
        propertyId = doc[PropertyDocumentsTable.propertyId].value,
        categoryCode = doc[PropertyDocumentsTable.categoryCode],
        uploadedByUserId = doc[PropertyDocumentsTable.uploadedByUserId]?.value,
        title = doc[PropertyDocumentsTable.title],
        description = doc[PropertyDocumentsTable.description],
        fileName = doc[PropertyDocumentsTable.fileName],
        mimeType = doc[PropertyDocumentsTable.mimeType],
        fileSizeBytes = doc[PropertyDocumentsTable.fileSizeBytes],
        sha256Checksum = doc[PropertyDocumentsTable.sha256Checksum],
        version = doc[PropertyDocumentsTable.version],
        isActive = doc[PropertyDocumentsTable.isActive],
        issuedAtMillis = doc[PropertyDocumentsTable.issuedAt].toEpochMillis(),
        expiresAtMillis = doc[PropertyDocumentsTable.expiresAt]?.toEpochMillis(),
        verificationStatus = verif?.get(DocumentVerificationsTable.status) ?: "PENDING",
        rejectionReason = verif?.get(DocumentVerificationsTable.rejectionReason),
        requestedAdditionalInfo = verif?.get(DocumentVerificationsTable.requestedAdditionalInfo),
        createdAtMillis = doc[PropertyDocumentsTable.createdAt].toEpochMillis()
    )

    private fun mapLocation(row: ResultRow): MadagascarLocationDto = MadagascarLocationDto(
        id = row[MadagascarLocationsTable.id].value,
        province = row[MadagascarLocationsTable.province],
        region = row[MadagascarLocationsTable.region],
        city = row[MadagascarLocationsTable.city],
        districts = row[MadagascarLocationsTable.districts],
        activePropertyCount = row[MadagascarLocationsTable.activePropertyCount],
        isEnabled = row[MadagascarLocationsTable.isEnabled]
    )
}
