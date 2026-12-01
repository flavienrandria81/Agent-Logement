package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class DocumentVerificationStatus(val label: String) {
    MISSING("Manquant"),
    PENDING("En attente"),
    VERIFIED("Vérifié"),
    REJECTED("Refusé"),
    EXPIRED("Expiré")
}

enum class LegalTenureRegime(val label: String) {
    TITRE_FONCIER("Bien titré et borné"),
    CERTIFICAT_FONCIER("Bien non titré (Certificat foncier)"),
    COPROPRIETE("Lot de copropriété"),
    CONSTRUCTION_EN_COURS("Construction neuve / En cours")
}

enum class LegalDocumentCategoryKey(
    val code: String,
    val label: String,
    val description: String,
    val defaultRequiresExpiration: Boolean,
    val displayOrder: Int
) {
    TITRE_FONCIER(
        code = "TITRE_FONCIER",
        label = "Titre foncier",
        description = "Duplicata ou copie officielle du titre foncier délivrée par la Conservation Foncière.",
        defaultRequiresExpiration = false,
        displayOrder = 1
    ),
    CERTIFICAT_FONCIER(
        code = "CERTIFICAT_FONCIER",
        label = "Certificat foncier",
        description = "Certificat foncier délivré par le Guichet Foncier communal pour terrain ou propriété non titrée.",
        defaultRequiresExpiration = false,
        displayOrder = 2
    ),
    ACTE_VENTE(
        code = "ACTE_VENTE",
        label = "Acte de vente",
        description = "Acte authentique notarié ou acte sous seing privé enregistré constatant la vente.",
        defaultRequiresExpiration = false,
        displayOrder = 3
    ),
    ACTE_ACQUISITION(
        code = "ACTE_ACQUISITION",
        label = "Acte d'acquisition",
        description = "Titre d'acquisition antérieur, donation, partage ou acte de notoriété successorale.",
        defaultRequiresExpiration = false,
        displayOrder = 4
    ),
    CERTIFICAT_SITUATION_JURIDIQUE(
        code = "CERTIFICAT_SITUATION_JURIDIQUE",
        label = "Certificat de situation juridique",
        description = "Certificat récent attestant l'absence d'hypothèque, saisie ou opposition sur le bien.",
        defaultRequiresExpiration = true,
        displayOrder = 5
    ),
    PLAN_CADASTRAL(
        code = "PLAN_CADASTRAL",
        label = "Plan cadastral",
        description = "Extrait du plan cadastral ou plan officiel de repérage délivré par le service topographique.",
        defaultRequiresExpiration = false,
        displayOrder = 6
    ),
    PLAN_BORNAGE(
        code = "PLAN_BORNAGE",
        label = "Plan de bornage",
        description = "Plan régulier de bornage et de délimitation établi par un géomètre expert assermenté.",
        defaultRequiresExpiration = false,
        displayOrder = 7
    ),
    PROCES_VERBAL_BORNAGE(
        code = "PROCES_VERBAL_BORNAGE",
        label = "Procès-verbal de bornage",
        description = "Procès-verbal contradictoire de délimitation et de pose des bornes.",
        defaultRequiresExpiration = false,
        displayOrder = 8
    ),
    PERMIS_CONSTRUIRE(
        code = "PERMIS_CONSTRUIRE",
        label = "Permis de construire",
        description = "Autorisation administrative d'urbanisme délivrée par la commune.",
        defaultRequiresExpiration = true,
        displayOrder = 9
    ),
    CERTIFICAT_CONFORMITE(
        code = "CERTIFICAT_CONFORMITE",
        label = "Certificat de conformité",
        description = "Attestation administrative confirmant la conformité et l'habitabilité des constructions.",
        defaultRequiresExpiration = false,
        displayOrder = 10
    ),
    DOCUMENTS_COPROPRIETE(
        code = "DOCUMENTS_COPROPRIETE",
        label = "Documents de copropriété",
        description = "Règlement de copropriété, état descriptif de division et derniers procès-verbaux d'AG.",
        defaultRequiresExpiration = false,
        displayOrder = 11
    ),
    JUSTIFICATIFS_FISCAUX_FONCIERS(
        code = "JUSTIFICATIFS_FISCAUX_FONCIERS",
        label = "Justificatifs fiscaux et fonciers",
        description = "Quittances d'Impôt Foncier sur la Propriété Bâtie / Terrains (IFPB/IFT) à jour.",
        defaultRequiresExpiration = true,
        displayOrder = 12
    ),
    AUTRES_DOCUMENTS_JURIDIQUES(
        code = "AUTRES_DOCUMENTS_JURIDIQUES",
        label = "Autres documents juridiques",
        description = "Mandat de gestion, procuration légalisée, autorisation spéciale ou pièce complémentaire.",
        defaultRequiresExpiration = true,
        displayOrder = 13
    );

    companion object {
        fun fromCode(code: String): LegalDocumentCategoryKey? = entries.firstOrNull { it.code == code }
    }
}

@Entity(
    tableName = "document_categories",
    indices = [Index(value = ["code"], unique = true)]
)
data class DocumentCategory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val code: String,
    val label: String,
    val description: String,
    val applicablePropertyTypesCsv: String,
    val defaultRequired: Boolean = false,
    val requiresExpirationDate: Boolean = false,
    val displayOrder: Int = 0
)

@Entity(
    tableName = "property_legal_profiles",
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyLegalProfile(
    @PrimaryKey
    val propertyId: Long,
    val tenureRegime: LegalTenureRegime = LegalTenureRegime.TITRE_FONCIER,
    val isCoOwnership: Boolean = false,
    val isExistingConstruction: Boolean = true,
    val updatedByUserId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "property_legal_configs",
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["propertyId", "categoryCode"], unique = true)
    ],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class PropertyLegalRequirement(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val propertyId: Long,
    val categoryCode: String,
    val isApplicable: Boolean = true,
    val isRequired: Boolean = false,
    val requestedByAdmin: Boolean = false,
    val adminRequestNote: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "property_documents",
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["propertyId", "categoryCode"]),
        Index(value = ["uploadedByUserId"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["uploadedByUserId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class PropertyDocument(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val propertyId: Long,
    val categoryCode: String,
    val uploadedByUserId: Long?,
    val title: String,
    val description: String = "",
    val fileName: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val sha256Checksum: String,
    val privateStoragePath: String,
    val issuedAt: Long,
    val expiresAt: Long? = null,
    val version: Int = 1,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "document_verifications",
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["documentId"]),
        Index(value = ["propertyId", "categoryCode"], unique = true),
        Index(value = ["status"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PropertyDocument::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class DocumentVerification(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val propertyId: Long,
    val documentId: Long? = null,
    val categoryCode: String,
    val status: DocumentVerificationStatus = DocumentVerificationStatus.MISSING,
    val reviewedByAdminId: Long? = null,
    val rejectionReason: String? = null,
    val requestedAdditionalInfo: String? = null,
    val verifiedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "document_verification_history",
    indices = [
        Index(value = ["propertyId"]),
        Index(value = ["documentId"]),
        Index(value = ["timestamp"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = Property::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class DocumentVerificationHistory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val propertyId: Long,
    val documentId: Long? = null,
    val categoryCode: String,
    val actorUserId: Long? = null,
    val actorName: String = "",
    val actorRole: String = "",
    val action: String,
    val previousStatus: DocumentVerificationStatus? = null,
    val newStatus: DocumentVerificationStatus? = null,
    val comment: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class LegalCategorySlot(
    val category: DocumentCategory,
    val isApplicable: Boolean,
    val isRequired: Boolean,
    val requestedByAdmin: Boolean,
    val adminRequestNote: String?,
    val activeDocument: PropertyDocument?,
    val uploader: User?,
    val verification: DocumentVerification?,
    val effectiveStatus: DocumentVerificationStatus
)

data class PropertyLegalDossierDetail(
    val property: Property,
    val owner: User?,
    val agent: User?,
    val legalProfile: PropertyLegalProfile,
    val overallStatus: DocumentVerificationStatus,
    val slots: List<LegalCategorySlot>,
    val history: List<DocumentVerificationHistory>,
    val verifiedCount: Int,
    val pendingCount: Int,
    val rejectedCount: Int,
    val expiredCount: Int,
    val missingRequiredCount: Int,
    val totalApplicableCount: Int
)

data class LegalDossierSummaryItem(
    val property: Property,
    val owner: User?,
    val agent: User?,
    val overallStatus: DocumentVerificationStatus,
    val verifiedCount: Int,
    val pendingCount: Int,
    val rejectedCount: Int,
    val expiredCount: Int,
    val missingRequiredCount: Int,
    val totalApplicableCount: Int,
    val lastUpdatedAt: Long
)

/**
 * Résumé strictement public affiché aux visiteurs non privilégiés sur la fiche détail d'un bien.
 * Ne contient JAMAIS aucun chemin de fichier, nom de document, ni lien de téléchargement.
 */
data class LegalDossierPublicSummary(
    val propertyId: Long,
    val overallStatus: DocumentVerificationStatus,
    val verifiedCount: Int,
    val requiredCount: Int,
    val isCertifiedVerified: Boolean,
    val publicStatusLabel: String,
    val publicStatusDescription: String
)

data class SecureDocumentContent(
    val document: PropertyDocument,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SecureDocumentContent) return false
        return document == other.document && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = document.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}
