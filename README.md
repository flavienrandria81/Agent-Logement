<div align="center">

<img src="app/src/main/res/drawable/madaimmo_logo.png" alt="Logo MadaImmo" width="112" />

# MadaImmo

**Application mobile immobilière native pour Madagascar (vente, location, gestion locative et suivi juridique)**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Room](https://img.shields.io/badge/Room-2.7.0-4CAF50?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![OpenStreetMap](https://img.shields.io/badge/OpenStreetMap-osmdroid%206.1.20-7EBC6F?logo=openstreetmap&logoColor=white)](https://www.openstreetmap.org/)
[![Android SDK](https://img.shields.io/badge/Android%20SDK-24%E2%80%9336-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)

</div>

---

## Sommaire

- [Présentation](#présentation)
- [Fonctionnalités principales](#fonctionnalités-principales)
- [Pile technique](#pile-technique)
- [Architecture du projet](#architecture-du-projet)
- [Base de données locale](#base-de-données-locale)
- [Installation et démarrage](#installation-et-démarrage)
- [Tests](#tests)

---

## Présentation

**MadaImmo** est une application Android développée en **Kotlin** et **Jetpack Compose** (Material Design 3), conçue pour le marché immobilier malgache. Elle centralise la publication d'annonces (maisons, villas, appartements, terrains), la recherche géolocalisée avec tarification en **Ariary (`MGA`)**, la prise de rendez-vous, la messagerie entre acteurs, le suivi des dossiers juridiques, ainsi que la gestion des contrats, loyers, quittances et commissions.

L'interface s'appuie sur la typographie **Inter** et **Plus Jakarta Sans** et s'adapte aux formats smartphones et tablettes avec support edge-to-edge.

---

## Fonctionnalités principales

### Catalogue, recherche et cartographie
- Consultation des biens immobiliers en vente ou en location avec filtrage avancé (catégorie, type de transaction, budget en Ariary, surface, pièces, statut).
- Autocomplétion géographique couvrant le découpage territorial de Madagascar (**régions, districts, communes, fokontany et quartiers**).
- Cartographie interactive propulsée par **OpenStreetMap (`osmdroid`)**, sans clé API requise.
- Gestion des favoris, alertes immobilières et suivi des vues.

### Cycle de vie des biens et dossiers juridiques
- Publication multi-étapes d'annonces avec galeries d'images locales et archivage des biens vendus ou loués.
- Gestion des dossiers juridiques immobiliers (`PropertyLegalProfile`, pièces justificatives par catégorie, vérification documentaire et historique de validation).
- Demandes de visite planifiées, demandes de renseignements et messagerie temps réel par conversation.

### Gestion locative, financière et administration
- Gestion des contrats de vente et de location, échéanciers de loyers (`RentSchedule`), transactions de paiement, quittances (`PaymentReceipt`) et commissions d'agents.
- Contrôle d'accès basé sur 4 rôles : **USER**, **OWNER**, **AGENT** et **ADMIN**.
- Vérification d'identité **KYC** (`IdentityDocument`, `IdentityReviewLog`), journalisation des audits de sécurité et audits financiers, et espace d'administration dédié.

---

## Pile technique

| Domaine | Technologie / Bibliothèque | Version |
| :--- | :--- | :--- |
| Langage | Kotlin | `2.2.10` |
| Interface UI | Jetpack Compose (`Material 3`) | BOM `2024.09.00` |
| Typographie | Inter & Plus Jakarta Sans (`.ttf` locaux) | — |
| Navigation | Navigation Compose | `2.8.9` |
| Persistance structurée | Room (`KSP 2.3.6`) | `2.7.0` |
| Préférences | Jetpack DataStore Preferences | `1.1.1` |
| Chargement d'images | Coil Compose | `2.7.0` |
| Cartographie | osmdroid (OpenStreetMap) | `6.1.20` |
| Build & Secrets | AGP `9.1.1` / Secrets Gradle Plugin | `2.0.1` |
| Tests unitaires | JUnit 4 | `4.13.2` |

---

## Architecture du projet

L'application suit une architecture **MVVM** avec séparation entre la couche de données, l'injection de dépendances manuelle et les écrans Jetpack Compose :

```text
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── LogementApplication.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── data/
│       │   │   │   ├── auth/         # Gestion de session et sécurité serveur locale
│       │   │   │   ├── geo/          # Référentiel géographique de Madagascar
│       │   │   │   ├── legal/        # Règles et validation des dossiers juridiques
│       │   │   │   ├── local/        # AppDatabase, migrations et 7 DAOs Room
│       │   │   │   ├── model/        # Modèles et 39 entités Room
│       │   │   │   └── repository/   # Repositories métier, finance, KYC et cycle de vie
│       │   │   ├── di/               # Conteneur de dépendances (DatabaseModule)
│       │   │   ├── ui/
│       │   │   │   ├── components/   # Composants réutilisables (cartes, sélecteurs, cartes OSM)
│       │   │   │   ├── screens/      # Home, Search, PropertyDetail, Publish, Visits, Messages, Admin...
│       │   │   │   ├── theme/        # Couleurs, typographie Inter/Plus Jakarta Sans et formes
│       │   │   │   └── viewmodel/    # ViewModels & StateFlow
│       │   │   └── util/             # Formatage MGA et utilitaires
│       │   └── res/
│       │       ├── drawable/         # Logo et ressources graphiques
│       │       ├── font/             # inter.ttf, plus_jakarta_sans.ttf
│       │       └── values/           # Chaînes et thèmes
│       └── test/java/com/example/    # Suites de tests unitaires JUnit
├── gradle/
│   └── libs.versions.toml            # Catalogue de versions Gradle
├── publc/                            # Ressources statiques annexes
├── .env.example                      # Modèle de configuration locale
└── settings.gradle.kts
```

---

## Base de données locale

La base Room (`AppDatabase`, schéma version `14`) regroupe **39 entités** organisées autour de **7 DAOs** (`UserDao`, `PropertyDao`, `InteractionDao`, `SecurityDao`, `GeoDao`, `LegalDocumentDao`, `ExtensionDao`) :

- **Utilisateurs & Agences** : `User`, `Agency`, `IdentityDocument`, `IdentityReviewLog`, `SecurityAuditLog`.
- **Biens & Médias** : `Property`, `PropertyImage`, `PropertyView`, `PropertyChangeLog`, `Favorite`, `PropertyAlert`, `Report`.
- **Référentiel Madagascar** : `GeoRegion`, `GeoDistrict`, `GeoCommune`, `GeoFokontany`, `GeoQuartier`, `MadagascarLocation`, `GeoSyncMetadata`.
- **Interactions** : `VisitRequest`, `PropertyInquiry`, `Conversation`, `ConversationParticipant`, `Message`, `Notification`.
- **Juridique & Finance** : `DocumentCategory`, `PropertyLegalProfile`, `PropertyLegalRequirement`, `PropertyDocument`, `DocumentVerification`, `DocumentVerificationHistory`, `PropertyContract`, `ContractEvent`, `RentSchedule`, `PaymentTransaction`, `PaymentReceipt`, `FinancialAuditLog`, `CommissionConfig`, `CommissionRecord`.

---

## Installation et démarrage

### Prérequis
- **JDK 11** ou supérieur
- **Android SDK** (`compileSdk = 36`, `minSdk = 24`)
- **Gradle** (`9.3.1` compatible avec AGP `9.1.1`)

### Configuration

1. Copier le fichier modèle d'environnement à la racine du projet :

```bash
cp .env.example .env
```

2. Compiler l'application en version Debug :

```bash
gradle assembleDebug
```

Le fichier APK généré est disponible dans `app/build/outputs/apk/debug/`.

---

## Tests

L'ensemble des tests unitaires (validation du référentiel géographique, cycle de vie des biens, messagerie, dossiers juridiques, gestion financière et architecture globale) s'exécute via :

```bash
gradle :app:testDebugUnitTest
```
