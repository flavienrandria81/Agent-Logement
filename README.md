<div align="center">

<img src="app/src/main/res/drawable/madaimmo_logo.png" alt="Logo MadaImmo" width="104" />

# MadaImmo

**Application Android immobilière pour Madagascar**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Room](https://img.shields.io/badge/Room-2.7.0-4CAF50?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![SDK](https://img.shields.io/badge/Android%20SDK-24%E2%80%9336-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)

</div>

Application Android native en Kotlin et Jetpack Compose dédiée à la location et à la vente de biens immobiliers à Madagascar (maisons, villas, appartements et terrains) avec tarification en **Ariary (`MGA`)**, référentiel territorial complet (24 régions et 120 districts), cartographie **OpenStreetMap**, persistance locale **Room** / **DataStore**, vérification d'identité KYC, dossiers juridiques, gestion des contrats, loyers, commissions et administration sécurisée par rôles (**USER**, **OWNER**, **AGENT**, **ADMIN**).

```bash
cp .env.example .env
gradle assembleDebug
gradle :app:testDebugUnitTest
```
