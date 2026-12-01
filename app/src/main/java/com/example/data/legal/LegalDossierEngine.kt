package com.example.data.legal

import com.example.data.model.DocumentCategory
import com.example.data.model.DocumentVerification
import com.example.data.model.DocumentVerificationHistory
import com.example.data.model.DocumentVerificationStatus
import com.example.data.model.LegalCategorySlot
import com.example.data.model.LegalDocumentCategoryKey
import com.example.data.model.LegalDossierPublicSummary
import com.example.data.model.LegalDossierSummaryItem
import com.example.data.model.LegalTenureRegime
import com.example.data.model.Property
import com.example.data.model.PropertyDocument
import com.example.data.model.PropertyLegalDossierDetail
import com.example.data.model.PropertyLegalProfile
import com.example.data.model.PropertyLegalRequirement
import com.example.data.model.PropertyType
import com.example.data.model.User

/**
 * Moteur métier pur Kotlin pour la configuration des dossiers juridiques selon le type de bien
 * (MAISON, APPARTEMENT, TERRAIN, COMMERCIAL) et son statut juridique, ainsi que pour le calcul
 * des statuts (MISSING, PENDING, VERIFIED, REJECTED, EXPIRED).
 */
object LegalDossierEngine {

    fun defaultCatalogCategories(): List<DocumentCategory> {
        return LegalDocumentCategoryKey.entries.map { key ->
            val applicableCsv = when (key) {
                LegalDocumentCategoryKey.TITRE_FONCIER -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.CERTIFICAT_FONCIER -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.ACTE_VENTE -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.ACTE_ACQUISITION -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.CERTIFICAT_SITUATION_JURIDIQUE -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.PLAN_CADASTRAL -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.PLAN_BORNAGE -> "HOUSE,VILLA,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.PROCES_VERBAL_BORNAGE -> "HOUSE,VILLA,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.PERMIS_CONSTRUIRE -> "HOUSE,VILLA,APARTMENT,STUDIO,COMMERCIAL"
                LegalDocumentCategoryKey.CERTIFICAT_CONFORMITE -> "HOUSE,VILLA,APARTMENT,STUDIO,COMMERCIAL"
                LegalDocumentCategoryKey.DOCUMENTS_COPROPRIETE -> "APARTMENT,STUDIO,COMMERCIAL"
                LegalDocumentCategoryKey.JUSTIFICATIFS_FISCAUX_FONCIERS -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
                LegalDocumentCategoryKey.AUTRES_DOCUMENTS_JURIDIQUES -> "HOUSE,VILLA,APARTMENT,STUDIO,LAND,COMMERCIAL"
            }
            val defaultRequired = when (key) {
                LegalDocumentCategoryKey.TITRE_FONCIER,
                LegalDocumentCategoryKey.CERTIFICAT_SITUATION_JURIDIQUE,
                LegalDocumentCategoryKey.JUSTIFICATIFS_FISCAUX_FONCIERS -> true
                else -> false
            }
            DocumentCategory(
                code = key.code,
                label = key.label,
                description = key.description,
                applicablePropertyTypesCsv = applicableCsv,
                defaultRequired = defaultRequired,
                requiresExpirationDate = key.defaultRequiresExpiration,
                displayOrder = key.displayOrder
            )
        }
    }

    fun defaultProfileForProperty(property: Property): PropertyLegalProfile {
        val isApartment = property.propertyType == PropertyType.APARTMENT || property.propertyType == PropertyType.STUDIO
        val isLand = property.propertyType == PropertyType.LAND
        val inferredRegime = when {
            isApartment -> LegalTenureRegime.COPROPRIETE
            else -> LegalTenureRegime.TITRE_FONCIER
        }
        return PropertyLegalProfile(
            propertyId = property.id,
            tenureRegime = inferredRegime,
            isCoOwnership = isApartment,
            isExistingConstruction = !isLand
        )
    }

    fun defaultRequirementForCategory(
        property: Property,
        profile: PropertyLegalProfile,
        categoryCode: String
    ): PropertyLegalRequirement {
        val type = property.propertyType
        val isHouse = type == PropertyType.HOUSE || type == PropertyType.VILLA
        val isApartment = type == PropertyType.APARTMENT || type == PropertyType.STUDIO
        val isLand = type == PropertyType.LAND
        val isCommercial = type == PropertyType.COMMERCIAL

        val regime = profile.tenureRegime
        val isTitled = regime == LegalTenureRegime.TITRE_FONCIER || regime == LegalTenureRegime.COPROPRIETE || regime == LegalTenureRegime.CONSTRUCTION_EN_COURS
        val isCertificatFoncier = regime == LegalTenureRegime.CERTIFICAT_FONCIER
        val isCoOwn = profile.isCoOwnership || isApartment || regime == LegalTenureRegime.COPROPRIETE
        val hasConstruction = profile.isExistingConstruction && !isLand

        val (applicable, required) = when (LegalDocumentCategoryKey.fromCode(categoryCode)) {
            LegalDocumentCategoryKey.TITRE_FONCIER -> {
                // Non imposé si le bien est sous régime Certificat Foncier
                val app = !isCertificatFoncier || isTitled
                val req = !isCertificatFoncier
                app to req
            }
            LegalDocumentCategoryKey.CERTIFICAT_FONCIER -> {
                // Pertinent en priorité lorsque le terrain/maison est non titré (ou optionnel sinon)
                val app = isCertificatFoncier || isLand || isHouse
                val req = isCertificatFoncier
                app to req
            }
            LegalDocumentCategoryKey.ACTE_VENTE -> {
                true to false
            }
            LegalDocumentCategoryKey.ACTE_ACQUISITION -> {
                true to false
            }
            LegalDocumentCategoryKey.CERTIFICAT_SITUATION_JURIDIQUE -> {
                // Obligatoire pour un bien titré, utile sinon
                true to !isCertificatFoncier
            }
            LegalDocumentCategoryKey.PLAN_CADASTRAL -> {
                true to (isLand || isTitled)
            }
            LegalDocumentCategoryKey.PLAN_BORNAGE -> {
                val app = isLand || isHouse || isCommercial
                val req = isLand && !isCertificatFoncier
                app to req
            }
            LegalDocumentCategoryKey.PROCES_VERBAL_BORNAGE -> {
                val app = isLand || isHouse || isCommercial
                app to false
            }
            LegalDocumentCategoryKey.PERMIS_CONSTRUIRE -> {
                val app = hasConstruction && !isLand
                val req = (isHouse || isCommercial) && hasConstruction
                app to req
            }
            LegalDocumentCategoryKey.CERTIFICAT_CONFORMITE -> {
                val app = hasConstruction && !isLand && regime != LegalTenureRegime.CONSTRUCTION_EN_COURS
                app to false
            }
            LegalDocumentCategoryKey.DOCUMENTS_COPROPRIETE -> {
                val app = isCoOwn
                val req = isApartment || regime == LegalTenureRegime.COPROPRIETE
                app to req
            }
            LegalDocumentCategoryKey.JUSTIFICATIFS_FISCAUX_FONCIERS -> {
                true to true
            }
            LegalDocumentCategoryKey.AUTRES_DOCUMENTS_JURIDIQUES -> {
                true to false
            }
            null -> false to false
        }

        return PropertyLegalRequirement(
            propertyId = property.id,
            categoryCode = categoryCode,
            isApplicable = applicable,
            isRequired = required,
            requestedByAdmin = false
        )
    }

    fun resolveEffectiveStatus(
        document: PropertyDocument?,
        verification: DocumentVerification?,
        nowMillis: Long = System.currentTimeMillis()
    ): DocumentVerificationStatus {
        if (document == null || !document.isActive) {
            return DocumentVerificationStatus.MISSING
        }
        if (document.expiresAt != null && document.expiresAt <= nowMillis) {
            return DocumentVerificationStatus.EXPIRED
        }
        val storedStatus = verification?.status ?: DocumentVerificationStatus.PENDING
        return if (storedStatus == DocumentVerificationStatus.MISSING) {
            DocumentVerificationStatus.PENDING
        } else {
            storedStatus
        }
    }

    fun computeOverallDossierStatus(slots: List<LegalCategorySlot>): DocumentVerificationStatus {
        val relevant = slots.filter { it.isApplicable || it.activeDocument != null || it.requestedByAdmin }
        if (relevant.isEmpty()) return DocumentVerificationStatus.MISSING

        if (relevant.any { it.effectiveStatus == DocumentVerificationStatus.REJECTED }) {
            return DocumentVerificationStatus.REJECTED
        }
        if (relevant.any { it.effectiveStatus == DocumentVerificationStatus.EXPIRED }) {
            return DocumentVerificationStatus.EXPIRED
        }
        if (relevant.any { (it.isRequired || it.requestedByAdmin) && it.effectiveStatus == DocumentVerificationStatus.MISSING }) {
            return DocumentVerificationStatus.MISSING
        }
        if (relevant.any { it.effectiveStatus == DocumentVerificationStatus.PENDING }) {
            return DocumentVerificationStatus.PENDING
        }
        val hasAtLeastOneVerified = relevant.any { it.effectiveStatus == DocumentVerificationStatus.VERIFIED }
        return if (hasAtLeastOneVerified) DocumentVerificationStatus.VERIFIED else DocumentVerificationStatus.MISSING
    }

    fun assembleDossierDetail(
        property: Property,
        owner: User?,
        agent: User?,
        categories: List<DocumentCategory>,
        storedProfile: PropertyLegalProfile?,
        storedRequirements: List<PropertyLegalRequirement>,
        activeDocuments: List<PropertyDocument>,
        verifications: List<DocumentVerification>,
        usersById: Map<Long, User>,
        history: List<DocumentVerificationHistory>,
        nowMillis: Long = System.currentTimeMillis()
    ): PropertyLegalDossierDetail {
        val profile = storedProfile ?: defaultProfileForProperty(property)
        val reqByCode = storedRequirements.associateBy { it.categoryCode }
        val docByCode = activeDocuments.filter { it.isActive }.associateBy { it.categoryCode }
        val verifByCode = verifications.associateBy { it.categoryCode }

        val slots = categories.sortedBy { it.displayOrder }.map { category ->
            val req = reqByCode[category.code] ?: defaultRequirementForCategory(property, profile, category.code)
            val doc = docByCode[category.code]
            val verif = verifByCode[category.code]
            val uploader = doc?.uploadedByUserId?.let { usersById[it] }
            val effStatus = resolveEffectiveStatus(doc, verif, nowMillis)
            LegalCategorySlot(
                category = category,
                isApplicable = req.isApplicable || doc != null || req.requestedByAdmin,
                isRequired = req.isRequired || req.requestedByAdmin,
                requestedByAdmin = req.requestedByAdmin,
                adminRequestNote = req.adminRequestNote ?: verif?.requestedAdditionalInfo,
                activeDocument = doc,
                uploader = uploader,
                verification = verif,
                effectiveStatus = effStatus
            )
        }

        val applicableSlots = slots.filter { it.isApplicable }
        val overallStatus = computeOverallDossierStatus(slots)
        val verifiedCount = applicableSlots.count { it.effectiveStatus == DocumentVerificationStatus.VERIFIED }
        val pendingCount = applicableSlots.count { it.effectiveStatus == DocumentVerificationStatus.PENDING }
        val rejectedCount = applicableSlots.count { it.effectiveStatus == DocumentVerificationStatus.REJECTED }
        val expiredCount = applicableSlots.count { it.effectiveStatus == DocumentVerificationStatus.EXPIRED }
        val missingRequiredCount = applicableSlots.count {
            (it.isRequired || it.requestedByAdmin) && it.effectiveStatus == DocumentVerificationStatus.MISSING
        }

        return PropertyLegalDossierDetail(
            property = property,
            owner = owner,
            agent = agent,
            legalProfile = profile,
            overallStatus = overallStatus,
            slots = slots,
            history = history.sortedByDescending { it.timestamp },
            verifiedCount = verifiedCount,
            pendingCount = pendingCount,
            rejectedCount = rejectedCount,
            expiredCount = expiredCount,
            missingRequiredCount = missingRequiredCount,
            totalApplicableCount = applicableSlots.size
        )
    }

    fun toSummaryItem(detail: PropertyLegalDossierDetail): LegalDossierSummaryItem {
        val lastDocTs = detail.slots.mapNotNull { it.activeDocument?.updatedAt }.maxOrNull() ?: 0L
        val lastHistTs = detail.history.maxOfOrNull { it.timestamp } ?: 0L
        return LegalDossierSummaryItem(
            property = detail.property,
            owner = detail.owner,
            agent = detail.agent,
            overallStatus = detail.overallStatus,
            verifiedCount = detail.verifiedCount,
            pendingCount = detail.pendingCount,
            rejectedCount = detail.rejectedCount,
            expiredCount = detail.expiredCount,
            missingRequiredCount = detail.missingRequiredCount,
            totalApplicableCount = detail.totalApplicableCount,
            lastUpdatedAt = maxOf(lastDocTs, lastHistTs, detail.property.updatedAt)
        )
    }

    fun toPublicSummary(detail: PropertyLegalDossierDetail): LegalDossierPublicSummary {
        val requiredOrSubmitted = detail.slots.count {
            it.isApplicable && (it.isRequired || it.requestedByAdmin || it.activeDocument != null)
        }
        val (label, desc) = when (detail.overallStatus) {
            DocumentVerificationStatus.VERIFIED ->
                "Dossier juridique vérifié" to
                    "Les pièces foncières et légales requises pour ce bien ont été contrôlées et validées par l'administration MadaImmo. Les documents originaux restent confidentiels."
            DocumentVerificationStatus.PENDING ->
                "Vérification juridique en cours" to
                    "Des documents juridiques ont été déposés et sont en cours d'examen par les équipes de conformité MadaImmo."
            DocumentVerificationStatus.REJECTED ->
                "Dossier juridique à régulariser" to
                    "Certaines pièces juridiques doivent être complétées ou corrigées par le déposant."
            DocumentVerificationStatus.EXPIRED ->
                "Pièce juridique à renouveler" to
                    "Une ou plusieurs pièces du dossier ont dépassé leur date de validité."
            DocumentVerificationStatus.MISSING ->
                "Dossier juridique incomplet" to
                    "Le dépôt des pièces juridiques obligatoires est en attente par le propriétaire ou l'agent mandaté."
        }
        return LegalDossierPublicSummary(
            propertyId = detail.property.id,
            overallStatus = detail.overallStatus,
            verifiedCount = detail.verifiedCount,
            requiredCount = requiredOrSubmitted,
            isCertifiedVerified = detail.overallStatus == DocumentVerificationStatus.VERIFIED,
            publicStatusLabel = label,
            publicStatusDescription = desc
        )
    }
}
