<div align="center">

<img src="app/src/main/res/drawable/madaimmo_logo.png" alt="Logo MadaImmo" width="110" />

# MadaImmo

**Application Android immobilière conçue pour le marché de Madagascar**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09.00-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Material 3](https://img.shields.io/badge/Design-Material%203-0061A4?logo=materialdesign&logoColor=white)](https://m3.material.io/)
[![Room](https://img.shields.io/badge/Room-2.7.0-4CAF50?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/nougat)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/16)

*Plateforme mobile complète pour la location et la vente de maisons, villas, appartements et terrains à Madagascar, avec tarification en Ariary (MGA), cartographie OpenStreetMap, dossiers juridiques et gestion locative.*

</div>

---

## Sommaire

- [Présentation](#présentation)
- [Fonctionnalités principales](#fonctionnalités-principales)
- [Rôles et contrôle d'accès (RBAC)](#rôles-et-contrôle-daccès-rbac)
- [Architecture et stack technique](#architecture-et-stack-technique)
- [Structure du projet](#structure-du-projet)
- [Installation et démarrage rapide](#installation-et-démarrage-rapide)
- [Comptes de démonstration](#comptes-de-démonstration)
- [Tests automatisés](#tests-automatisés)
- [Permissions Android](#permissions-android)
- [Contribution](#contribution)

---

## Présentation

**MadaImmo** répond aux besoins spécifiques du marché immobilier malgache en réunissant sur une seule application Android native (Kotlin & Jetpack Compose) :

- **Consultation publique libre** : parcours des annonces, filtres multicritères, recherche géographique hiérarchique et carte interactive sans compte requis.
- **Monnaie locale native** : formatage et calculs financiers en **Ariary (`Ar` / `MGA`)** pour les loyers, cautions, offres d'achat, quittances et commissions.
- **Référentiel territorial complet de Madagascar** : couverture des **6 provinces, 24 régions et 120 districts**, complétée par les communes, fokontany et quartiers avec synchronisation API et import idempotent.
- **Cycle de vie complet des biens** : brouillon, validation administrative, publication, réservation, location/vente, archivage traçable et réactivation contrôlée.

---

## Fonctionnalités principales

### Découverte, recherche et cartographie
- **Accueil et catalogue** : biens en vedette, catégories (appartements, maisons, villas, terrains), badges de transaction (`LOCATION` / `VENTE`) et de disponibilité.
- **Recherche avancée et autocomplétion géographique** : filtrage par type de bien, budget en Ariary, surface, nombre de pièces/chambres et localisation hiérarchique (région, district, commune, fokontany, quartier).
- **Cartographie OpenStreetMap (`osmdroid`)** : visualisation des biens sur carte interactive sans clé API propriétaire requise.
- **Comparateur et alertes** : comparaison côte à côte de biens immobiliers et création d'alertes personnalisées.

### Parcours locataire / acquéreur (`USER`)
- **Favoris & demandes** : sauvegarde des biens, demandes de visite datées et dépôt de candidatures (location ou offre d'achat).
- **Messagerie intégrée** : conversations directes avec les propriétaires et agents mandatés, notifications temps réel.
- **Suivi contractuel & paiements MGA** : consultation des contrats, déclaration des paiements de loyer en deux étapes (référence de paiement puis validation) et accès aux reçus.
- **Vérification d'identité (KYC)** : soumission sécurisée de pièces justificatives (CIN, passeport, justificatifs) dans un stockage privé applicatif.

### Espace propriétaire (`OWNER`) & agent immobilier (`AGENT`)
- **Publication et édition de biens** : formulaire guidé avec prise de photo via `FileProvider` ou sélection via Android Photo Picker, géolocalisation et historique des modifications.
- **Tableaux de bord analytiques** : indicateurs clés (KPIs) et graphiques dédiés aux propriétaires bailleurs et aux agents mandatés.
- **Gestion locative et transactions** : traitement des candidatures et visites, création et suivi des contrats, validation des encaissements MGA, calcul automatique des commissions et consultation des archives.
- **Dossiers juridiques immobiliers** : suivi des pièces légales par bien (régime foncier, documents requis, statuts de vérification) avec ouverture sécurisée.

### Supervision et administration (`ADMIN`)
- **Tableau de bord global** : statistiques et graphiques analytiques sur les utilisateurs, annonces, visites, demandes et signalements.
- **Modération et validation** : approbation ou refus motivé des annonces, gestion des signalements, validation des comptes `OWNER`/`AGENT` et vérification des documents KYC.
- **Conformité juridique et financière** : vérification des dossiers juridiques immobiliers, contrôle des contrats/loyers, paramétrage du barème des commissions MGA et journal d'audit financier.
- **Sécurité & référentiel territorial** : journalisation des tentatives d'accès non autorisées (HTTP `401`/`403`) et administration du catalogue géographique de Madagascar.

---

## Rôles et contrôle d'accès (RBAC)

L'application applique un contrôle d'accès strict côté persistance et couche sécurité (`ServerSecurityManager` + `JwtManager`) :

| Rôle | Description | Capacités principales |
| :--- | :--- | :--- |
| **Invité (non connecté)** | Accès public direct | Consultation des annonces publiées, recherche, carte OSM et fiche détaillée (statut juridique anonymisé) |
| **`USER`** | Locataire / Acquéreur | Favoris, alertes, visites, candidatures, messagerie, suivi des loyers/contrats, soumission KYC |
| **`OWNER`** | Propriétaire bailleur | Publication/gestion de ses biens, dossiers juridiques, visites, candidatures, contrats, validation des loyers, KYC |
| **`AGENT`** | Agent immobilier mandaté | Gestion des mandats et biens rattachés à son agence, suivi des visites/contrats, commissions MGA, KYC |
| **`ADMIN`** | Administrateur plateforme | Modération annonces, approbation comptes & KYC, dossiers juridiques, commissions, géographie, audit sécurité |

> **Sécurité locale intégrée :**
> - Jeton de session JWT signé en **HMAC-SHA256** et stocké via **DataStore Preferences** (`DataStoreTokenStorage`).
> - Mots de passe hachés en **SHA-256** avec vérification systématique en base Room avant toute opération sensible ou d'administration.
> - Documents KYC et pièces juridiques copiés dans le stockage interne privé de l'application avec validation binaire et empreinte **SHA-256**.

---

## Architecture et stack technique

### Stack & versions (`gradle/libs.versions.toml`)

| Catégorie | Technologie / Bibliothèque | Version |
| :--- | :--- | :--- |
| **Langage** | Kotlin (JVM 11) | `2.2.10` |
| **Build System** | Android Gradle Plugin (AGP) + KSP | `9.1.1` / `2.3.6` |
| **UI & Design** | Jetpack Compose BOM + Material 3 + Material Icons Extended | `2024.09.00` |
| **Typographie** | Police locale **Inter** (`R.font.inter`) | Bundled |
| **Persistance** | Room (`room-runtime`, `room-ktx`, `room-compiler`) | `2.7.0` |
| **Préférences & Session** | Jetpack DataStore Preferences | `1.1.1` |
| **Navigation & Lifecycle** | Navigation Compose + Lifecycle ViewModel/Runtime Compose | `2.8.9` / `2.8.7` |
| **Images** | Coil Compose | `2.7.0` |
| **Cartographie** | OpenStreetMap (`osmdroid-android`) | `6.1.20` |
| **Configuration** | Secrets Gradle Plugin | `2.0.1` |
| **Tests** | JUnit 4 + AndroidX Test / Compose UI Test | `4.13.2` |

### Architecture applicative (MVVM + Repositories + Room)

```text
┌──────────────────────────────────────────────────────────────────────┐
│                        Couche Présentation                           │
│   Jetpack Compose (Material 3 • Inter • UI Adaptative Mobile/Tab)   │
│        MainActivity • Screens (13 écrans) • Components (28+)         │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ StateFlow / Événements UI
┌───────────────────────────────▼──────────────────────────────────────┐
│                         Couche ViewModel                             │
│                   MainViewModel • AdminViewModel                     │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ Coroutines & Flow
┌───────────────────────────────▼──────────────────────────────────────┐
│                   Couche Domaine, Auth & Repositories                │
│  AuthRepository • ServerSecurityManager • RealEstateRepository       │
│  PropertyRepository • PropertyLifecycleRepository                    │
│  FinanceAndContractRepository • IdentityVerificationRepository       │
│  LegalDossierRepository • MadagascarLocalizationImporter             │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ 7 DAOs Room • Transactions SQL
┌───────────────────────────────▼──────────────────────────────────────┐
│                   Couche Persistance & Ressources                    │
│   AppDatabase (Room v14 • 39 entités • logement_database.db)         │
│   DataStoreTokenStorage • Stockage interne privé • Assets JSON Mada  │
└──────────────────────────────────────────────────────────────────────┘
```

- **Base de données Room (`AppDatabase`, version `14`)** : regroupe **39 entités** et **7 DAOs** (`UserDao`, `PropertyDao`, `InteractionDao`, `SecurityDao`, `GeoDao`, `LegalDocumentDao`, `ExtensionDao`).
- **Interface adaptative** : `MainActivity` bascule dynamiquement entre une barre de navigation inférieure (`NavigationBar`) sur téléphone et un rail latéral (`NavigationRail`) sur tablette/grand écran via `BoxWithConstraints`.

---

## Structure du projet

```text
.
├── app/
│   ├── build.gradle.kts                     # Configuration Android (SDK 24 → 36, Compose, KSP, Secrets)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml          # Permissions, FileProvider & Deep Links (/admin/login)
│       │   ├── assets/
│       │   │   └── madagascar_geography.json # Référentiel territorial Madagascar (24 régions, 120 districts)
│       │   ├── java/com/example/
│       │   │   ├── LogementApplication.kt   # Point d'entrée Application & initialisation base/géo
│       │   │   ├── MainActivity.kt          # Hôte Compose Edge-to-Edge & navigation adaptative
│       │   │   ├── data/
│       │   │   │   ├── auth/                # AuthRepository, JwtManager, ServerSecurityManager, DataStore
│       │   │   │   ├── geo/                 # Importateur JSON & synchronisation API localisation
│       │   │   │   ├── legal/               # Moteur juridique, validation binaire & LegalDossierRepository
│       │   │   │   ├── local/               # AppDatabase (39 entités), 7 DAOs, migrations & DatabaseInitializer
│       │   │   │   ├── model/               # Entités Room, DTOs et énumérations métier
│       │   │   │   └── repository/          # Repositories immobiliers, cycle de vie, finances/contrats, KYC
│       │   │   ├── di/                      # AppModule & DatabaseModule (Singletons)
│       │   │   ├── ui/
│       │   │   │   ├── components/          # Cartes, graphiques, carte OSM, dialogues, design system
│       │   │   │   ├── screens/             # 13 écrans (Home, Search, Detail, Publish, MyProperties, Admin…)
│       │   │   │   ├── theme/               # Color.kt (tokens), Type.kt (Inter), Theme.kt (Shapes M3)
│       │   │   │   └── viewmodel/           # MainViewModel & AdminViewModel
│       │   │   └── util/                    # CurrencyFormatter (MGA) & LocationSuggestionEngine
│       │   └── res/
│       │       ├── drawable/                # Logo MadaImmo & visuels d'illustration
│       │       ├── font/                    # Police Inter (inter.ttf)
│       │       ├── mipmap-*/                # Icône adaptative personnalisée
│       │       └── xml/                     # Configuration FileProvider
│       └── test/java/com/example/           # 14 suites de tests unitaires et d'intégration
├── gradle/libs.versions.toml                # Catalogue centralisé des dépendances
├── build.gradle.kts                         # Configuration Gradle racine
├── settings.gradle.kts                      # Définition du projet MadaImmo
└── .env.example                             # Modèle de configuration d'environnement
```

---

## Installation et démarrage rapide

### Prérequis

- **Android Studio** (Meerkat / Narwhal ou version récente compatible AGP `9.1.1`)
- **JDK 11** ou supérieur
- **Android SDK 36** (avec Build-Tools associés)

### 1. Cloner le dépôt

```bash
git clone <url-du-depot>
cd MadaImmo
```

### 2. Configurer l'environnement

Copier le fichier modèle `.env.example` vers `.env` à la racine du projet :

```bash
cp .env.example .env
```

> La cartographie repose sur **OpenStreetMap (`osmdroid`)** et ne nécessite aucune clé API payante.

### 3. Compiler et exécuter

#### Via Android Studio
1. Ouvrir le dossier racine du projet dans Android Studio.
2. Laisser Gradle synchroniser les dépendances.
3. Lancer la configuration `app` sur un émulateur ou appareil Android (API 24+).

#### En ligne de commande

```bash
# Compiler l'APK de debug
gradle assembleDebug

# Lancer la suite complète de tests unitaires
gradle :app:testDebugUnitTest
```

> **Note de build / publication :** `app/build.gradle.kts` utilise `signingConfigs` (`debugConfig`) pointant vers `debug.keystore` à la racine. Pour une publication en production sur Google Play, configurez votre propre keystore de release sans versionner de secrets.

---

## Comptes de démonstration

Lors du premier démarrage sur une base vide, `DatabaseInitializer` pré-remplit des annonces à Madagascar ainsi que des comptes de démonstration pour tester chaque rôle :

| Rôle | Email | Mot de passe | État initial |
| :--- | :--- | :--- | :--- |
| **Chercheur (`USER`)** | `jean.dupont@email.fr` | `password123` | Actif |
| **Propriétaire (`OWNER`)** | `claire.martin@proprietaire.fr` | `password123` | Actif |
| **Agent (`AGENT`)** | `marc.lefebvre@agence-horizon.fr` | `password123` | Actif (Agence MadaImmo Prestige) |
| **Administrateur (`ADMIN`)** | `sophie.bernard@logement-admin.fr` | `admin123` | Actif (accès `/admin/login`) |
| **Propriétaire (`OWNER`)** | `thomas.roussel@proprietaire.fr` | `password123` | En attente d'approbation Admin |
| **Agent (`AGENT`)** | `julien.mercier@cabinet-immo.fr` | `password123` | En attente d'approbation Admin |

> *Ces identifiants sont destinés exclusivement au jeu de données de démonstration locale.*

---

## Tests automatisés

Le répertoire `app/src/test/java/com/example/` contient **14 suites de tests** couvrant l'architecture, la base Room, les modules métier, la sécurité et le référentiel géographique :

| Fichier de test | Périmètre vérifié |
| :--- | :--- |
| `DatabaseModuleTest.kt` | Singleton `DatabaseModule`, accès aux DAOs et cycle de vie |
| `PropertyListingRoomTest.kt` | Persistance Room des biens et requêtes DAO |
| `PropertyRepositoryTest.kt` | Flux réactifs `Flow`, CRUD et opérations suspendues |
| `PropertyStatusAndCategoriesTest.kt` | Statuts, catégories immobilières et filtres de disponibilité |
| `PropertyLifecycleArchiveTest.kt` | Transitions Vendu / Loué / Archivage manuel / Réactivation |
| `PublicListingsPublicationAndDisplayTest.kt` | Publication Admin et visibilité publique des annonces |
| `MadagascarGeographyCompletenessTest.kt` | Couverture des 6 provinces, 24 régions, 120 districts et idempotence |
| `GeographicSearchAndAutocompleteTest.kt` | Recherche multicritère et suggestions de localisation |
| `LegalDossierModuleTest.kt` | Dossiers juridiques, contrôle d'accès et résumé public anonymisé |
| `ExtensionModulesTest.kt` | KYC privé, échéanciers de loyers, paiements en 2 étapes et commissions MGA |
| `MessageManagementTest.kt` | Conversations, messagerie et gestion des échanges |
| `FullArchitectureIntegrationTest.kt` | Scénarios bout en bout multi-rôles, RBAC et sécurité |
| `ExampleRobolectricTest.kt` | Scénarios utilisateur de navigation publique |
| `ExampleUnitTest.kt` | Tests unitaires de base |

Exécuter tous les tests :

```bash
gradle :app:testDebugUnitTest
```

---

## Permissions Android

Les permissions déclarées dans `app/src/main/AndroidManifest.xml` respectent le principe du moindre privilège :

| Permission | Usage |
| :--- | :--- |
| `INTERNET` & `ACCESS_NETWORK_STATE` | Chargement des tuiles OpenStreetMap, images distantes et synchronisation géographique |
| `ACCESS_COARSE_LOCATION` & `ACCESS_FINE_LOCATION` | Centrage cartographique et localisation des biens immobiliers |
| `CAMERA` *(optionnelle)* | Prise de photo directe lors du dépôt d'une annonce via `FileProvider` |

> La sélection d'images depuis la galerie s'appuie sur le **Photo Picker Android**, sans demander de permission large d'accès au stockage média.

---

## Contribution

Les contributions sont les bienvenues :

1. Créer une branche dédiée depuis `main` (`git checkout -b feat/ma-fonctionnalite`).
2. Respecter l'architecture MVVM, les jetons du Design System (`Color.kt`, `Type.kt`, `Theme.kt`) et les tags de test (`Modifier.testTag`).
3. Ajouter ou mettre à jour les tests unitaires correspondants.
4. Vérifier que la compilation et les tests passent avant d'ouvrir une Pull Request :
   ```bash
   gradle assembleDebug :app:testDebugUnitTest
   ```
