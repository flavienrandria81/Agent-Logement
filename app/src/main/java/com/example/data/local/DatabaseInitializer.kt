package com.example.data.local

import com.example.data.model.AccountStatus
import com.example.data.model.Agency
import com.example.data.model.Conversation
import com.example.data.model.ConversationParticipant
import com.example.data.model.Favorite
import com.example.data.model.Message
import com.example.data.model.Notification
import com.example.data.model.NotificationType
import com.example.data.model.Property
import com.example.data.model.PropertyImage
import com.example.data.model.PropertyStatus
import com.example.data.model.PropertyType
import com.example.data.model.Report
import com.example.data.model.ReportStatus
import com.example.data.model.TransactionType
import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.auth.JwtManager
import com.example.data.model.VisitRequest
import com.example.data.model.VisitStatus
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DatabaseInitializer {
    suspend fun seedDatabaseIfEmpty(database: AppDatabase) = withContext(Dispatchers.IO) {
        val userDao = database.userDao()
        val existing = userDao.getUserByIdSync(1)
        if (existing != null) return@withContext

        database.withTransaction {

        // 1. Agencies (Madagascar)
        val agencies = listOf(
            Agency(id = 1, name = "MadaImmo Prestige Antananarivo", address = "Immeuble ARO, Ampefiloha, Antananarivo 101", phone = "+261 20 22 200 10"),
            Agency(id = 2, name = "Agence Immobilière Nosy Be & Côtes", address = "Route de Hell-Ville, 207 Nosy Be", phone = "+261 34 02 123 45")
        )
        userDao.insertAgencies(agencies)

        // 2. Initial Platform Accounts (Hashés selon la norme de production SHA-256)
        val defaultHash = JwtManager.hashPassword("password123")
        val adminHash = JwtManager.hashPassword("admin123")

        val users = listOf(
            User(
                id = 1,
                firstName = "Jean",
                lastName = "Rakoto",
                email = "jean.dupont@email.fr",
                phone = "+261 34 12 345 67",
                passwordHash = defaultHash,
                role = UserRole.USER,
                photoUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=300&q=80",
                emailVerified = true
            ),
            User(
                id = 2,
                firstName = "Claire",
                lastName = "Rasoa",
                email = "claire.martin@proprietaire.fr",
                phone = "+261 33 98 765 43",
                passwordHash = defaultHash,
                role = UserRole.OWNER,
                photoUrl = "https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?auto=format&fit=crop&w=300&q=80",
                emailVerified = true
            ),
            User(
                id = 3,
                firstName = "Marc",
                lastName = "Andria",
                email = "marc.lefebvre@agence-horizon.fr",
                phone = "+261 32 45 678 90",
                passwordHash = defaultHash,
                role = UserRole.AGENT,
                photoUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?auto=format&fit=crop&w=300&q=80",
                agencyId = 1,
                emailVerified = true
            ),
            User(
                id = 4,
                firstName = "Sophie",
                lastName = "Bernard",
                email = "sophie.bernard@logement-admin.fr",
                phone = "+261 20 80 900 11",
                passwordHash = adminHash,
                role = UserRole.ADMIN,
                photoUrl = "https://images.unsplash.com/photo-1580489944761-15a19d654956?auto=format&fit=crop&w=300&q=80",
                emailVerified = true
            ),
            User(
                id = 5,
                firstName = "Thomas",
                lastName = "Rabe",
                email = "thomas.roussel@proprietaire.fr",
                phone = "+261 34 77 889 90",
                passwordHash = defaultHash,
                role = UserRole.OWNER,
                accountStatus = AccountStatus.PENDING_APPROVAL,
                idCardNumber = "CIN 101 234 567 890",
                professionalLicense = "NIF: 3004567890 / STAT: 68201",
                verificationDocumentUrl = "https://images.unsplash.com/photo-1554224155-8d04cb21cd6c?auto=format&fit=crop&w=600&q=80",
                verificationStatus = "EN_ATTENTE",
                photoUrl = "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?auto=format&fit=crop&w=300&q=80",
                emailVerified = true
            ),
            User(
                id = 6,
                firstName = "Julien",
                lastName = "Randria",
                email = "julien.mercier@cabinet-immo.fr",
                phone = "+261 33 55 443 32",
                passwordHash = defaultHash,
                role = UserRole.AGENT,
                accountStatus = AccountStatus.PENDING_APPROVAL,
                idCardNumber = "CIN 201 987 654 321",
                professionalLicense = "Carte Pro Transaction N° CPI-MDG-2024-042",
                verificationDocumentUrl = "https://images.unsplash.com/photo-1450133064473-71024230f91b?auto=format&fit=crop&w=600&q=80",
                verificationStatus = "EN_ATTENTE",
                photoUrl = "https://images.unsplash.com/photo-1472099645785-5658abf4ff4e?auto=format&fit=crop&w=300&q=80",
                agencyId = 2,
                emailVerified = true
            )
        )
        userDao.insertUsers(users)

        // 3. Properties (Madagascar: Appartements, Maisons/Villas, Terrains)
        val propertyDao = database.propertyDao()
        val properties = listOf(
            Property(
                id = 1,
                ownerId = 2,
                title = "Appartement Standing Ivandry",
                description = "Superbe appartement T3 sécurisé dans le quartier résidentiel d'Ivandry. Vue dégagée sur le lac, cuisine équipée, groupe électrogène de secours, cuve d'eau et ascenseur.",
                price = 2800000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Route des Hydrocarbures",
                city = "Antananarivo",
                district = "Ivandry",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ivandry",
                quartier = "Ambodivoanjo Ivandry",
                region = "Analamanga",
                adminDistrict = "Antananarivo V",
                latitude = -18.8780,
                longitude = 47.5310,
                area = 95.0,
                bedrooms = 2,
                bathrooms = 2,
                rooms = 3,
                floor = 3,
                parking = true,
                viewCount = 184
            ),
            Property(
                id = 2,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Villa Contemporaine avec Piscine à Ambatobe",
                description = "Magnifique villa d'architecte bâtie sur une propriété arborée de 1 200 m² à Ambatobe, proche Lycée Français. Séjour cathédrale, piscine à débordement, dépendance gardien et garage fermé.",
                price = 650000000.0,
                currency = "Ar",
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Chemin des Orchidées",
                city = "Antananarivo",
                district = "Ambatobe",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ambatobe",
                quartier = "Ambatobe Lycée",
                region = "Analamanga",
                adminDistrict = "Antananarivo V",
                latitude = -18.8650,
                longitude = 47.5520,
                area = 280.0,
                bedrooms = 4,
                bathrooms = 3,
                rooms = 6,
                floor = 0,
                parking = true,
                viewCount = 345
            ),
            Property(
                id = 3,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Loft Moderne à Ankorondrano",
                description = "Loft haut de gamme situé au cœur du quartier d'affaires d'Ankorondrano. Climatisation, terrasse privative, ascenseur, gardiennage 24/7 et parking en sous-sol.",
                price = 3500000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Avenue de l'OUA",
                city = "Antananarivo",
                district = "Ankorondrano",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ankorondrano Est",
                quartier = "Ankorondrano Galaxy",
                region = "Analamanga",
                adminDistrict = "Antananarivo III",
                latitude = -18.8920,
                longitude = 47.5230,
                area = 85.0,
                bedrooms = 1,
                bathrooms = 1,
                rooms = 2,
                floor = 2,
                parking = true,
                viewCount = 112
            ),
            Property(
                id = 4,
                ownerId = 2,
                title = "Studio Meublé Centre-Ville Analakely",
                description = "Studio rénové et meublé avec soin au cœur du centre-ville historique d'Analakely. Kitchenette équipée, eau chaude, sécurité permanente. Proche commerces et transports.",
                price = 950000.0,
                currency = "Ar",
                propertyType = PropertyType.STUDIO,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PENDING, // En attente de validation par Admin
                address = "Avenue de l'Indépendance",
                city = "Antananarivo",
                district = "Analakely",
                commune = "Antananarivo Renivohitra",
                fokontany = "Analakely",
                quartier = "Analakely Centre",
                region = "Analamanga",
                adminDistrict = "Antananarivo I",
                latitude = -18.9100,
                longitude = 47.5250,
                area = 28.0,
                bedrooms = 1,
                bathrooms = 1,
                rooms = 1,
                floor = 4,
                parking = false,
                viewCount = 28
            ),
            Property(
                id = 5,
                ownerId = 2,
                title = "Maison Familiale avec Jardin à Ilafy",
                description = "Belle maison traditionnelle avec varangue sur 600 m² de jardin clos et arboré. Calme absolu, 4 chambres, puits avec surpresseur, panneaux solaires et garage fermé.",
                price = 380000000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Allée des Jacarandas",
                city = "Antananarivo",
                district = "Ilafy",
                commune = "Antananarivo Avaradrano",
                fokontany = "Ankadikely Ilafy",
                quartier = "Ilafy Centre",
                region = "Analamanga",
                adminDistrict = "Antananarivo Avaradrano",
                latitude = -18.8540,
                longitude = 47.5610,
                area = 175.0,
                bedrooms = 4,
                bathrooms = 2,
                rooms = 5,
                floor = 0,
                parking = true,
                viewCount = 98
            ),
            Property(
                id = 6,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Villa Balnéaire Pieds dans l'Eau à Nosy Be",
                description = "Superbe villa tropicale les pieds dans l'eau sur la baie d'Ambatoloaka à Nosy Be. 3 chambres climatisées, terrasse avec vue imprenable sur le coucher de soleil et accès direct à la plage.",
                price = 4200000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Baie d'Ambatoloaka",
                city = "Nosy Be",
                district = "Ambatoloaka",
                commune = "Nosy Be",
                fokontany = "Ambatoloaka",
                quartier = "Baie d'Ambatoloaka",
                region = "Diana",
                adminDistrict = "Nosy Be",
                latitude = -13.4020,
                longitude = 48.2250,
                area = 160.0,
                bedrooms = 3,
                bathrooms = 2,
                rooms = 4,
                floor = 0,
                parking = true,
                viewCount = 142
            ),
            Property(
                id = 7,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Grand Terrain Constructible Titré et Borné",
                description = "Opportunité rare ! Beau terrain plat de 1 500 m² titré et borné (T&B), situé en bordure de route goudronnée à Ambohibao. Raccordements eau et électricité JIRAMA à proximité immédiate.",
                price = 120000000.0,
                currency = "Ar",
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Route Circulaire Ambohibao",
                city = "Antananarivo",
                district = "Ambohibao",
                commune = "Antehiroka",
                fokontany = "Ambohibao",
                quartier = "Ambohibao Route Circulaire",
                region = "Analamanga",
                adminDistrict = "Ambohidratrimo",
                latitude = -18.8450,
                longitude = 47.4780,
                area = 1500.0,
                bedrooms = 0,
                bathrooms = 0,
                rooms = 0,
                floor = 0,
                parking = false,
                viewCount = 156
            ),
            Property(
                id = 8,
                ownerId = 2,
                title = "Appartement T4 Vue Océan à Toamasina",
                description = "Appartement de grand standing dans un immeuble récent en front de mer à Tamatave. Salon lumineux ouvrant sur terrasse panoramique, 3 chambres, cuisine équipée, groupe et réserve d'eau.",
                price = 290000000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Boulevard des Dames",
                city = "Toamasina",
                district = "Bord de mer",
                commune = "Toamasina I",
                fokontany = "Tanambao V",
                quartier = "Boulevard des Dames",
                region = "Atsinanana",
                adminDistrict = "Toamasina I",
                latitude = -18.1500,
                longitude = 49.4120,
                area = 110.0,
                bedrooms = 3,
                bathrooms = 2,
                rooms = 4,
                floor = 2,
                parking = true,
                viewCount = 92
            ),
            Property(
                id = 9,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Villa Moderne Talatamaty (VENDU)",
                description = "Magnifique villa contemporaine clôturée avec jardin gazonné et garage double à Talatamaty. Vente finalisée avec succès par l'agence.",
                price = 450000000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.SOLD,
                address = "Route de l'Aéroport",
                city = "Antananarivo",
                district = "Talatamaty",
                commune = "Talatamaty",
                fokontany = "Talatamaty",
                quartier = "Talatamaty Aéroport",
                region = "Analamanga",
                adminDistrict = "Ambohidratrimo",
                latitude = -18.8150,
                longitude = 47.4580,
                area = 210.0,
                bedrooms = 4,
                bathrooms = 3,
                rooms = 5,
                floor = 0,
                parking = true,
                viewCount = 412
            ),
            Property(
                id = 10,
                ownerId = 2,
                title = "Appartement Confort Ankatso (LOUÉ)",
                description = "Appartement T2 entièrement meublé proche campus universitaire. Bail locatif d'un an signé, contrat en cours.",
                price = 1200000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.RENTED,
                address = "Cité Universitaire",
                city = "Antananarivo",
                district = "Ankatso",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ankatso",
                quartier = "Cité Universitaire Ankatso",
                region = "Analamanga",
                adminDistrict = "Antananarivo II",
                latitude = -18.9180,
                longitude = 47.5560,
                area = 48.0,
                bedrooms = 1,
                bathrooms = 1,
                rooms = 2,
                floor = 1,
                parking = true,
                viewCount = 230
            ),
            Property(
                id = 11,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Terrain Agricole & Bâtissable Imerintsiatosika (VENDU)",
                description = "Belle parcelle de 2 500 m² titrée et bornée à Imerintsiatosika sur la RN1. Vente notariée clôturée.",
                price = 85000000.0,
                currency = "Ar",
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.SOLD,
                address = "RN1 Kilomètre 22",
                city = "Imerintsiatosika",
                district = "Centre",
                commune = "Imerintsiatosika",
                fokontany = "Imerintsiatosika Centre",
                quartier = "Bord RN1",
                region = "Itasy",
                adminDistrict = "Arivonimamo",
                latitude = -18.9800,
                longitude = 47.3200,
                area = 2500.0,
                bedrooms = 0,
                bathrooms = 0,
                rooms = 0,
                floor = 0,
                parking = false,
                viewCount = 188
            ),
            Property(
                id = 12,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Maison Duplex Résidentielle Ivandry Alarobia",
                description = "Duplex sécurisé avec terrasse ombragée à Ivandry côté Alarobia, proche ambassades et écoles internationales.",
                price = 3200000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Rue Alarobia Ivandry",
                city = "Antananarivo",
                district = "Ivandry",
                commune = "Antananarivo Renivohitra",
                fokontany = "Ivandry",
                quartier = "Ivandry Alarobia",
                region = "Analamanga",
                adminDistrict = "Antananarivo V",
                latitude = -18.8745,
                longitude = 47.5270,
                area = 140.0,
                bedrooms = 3,
                bathrooms = 2,
                rooms = 4,
                floor = 0,
                parking = true,
                viewCount = 74
            ),
            Property(
                id = 13,
                ownerId = 2,
                title = "Appartement Récent Tanjombato Forello",
                description = "Appartement T3 moderne avec balcon et parking privé à deux pas de la zone commerciale Forello à Tanjombato.",
                price = 1650000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Boulevard Forello",
                city = "Antananarivo",
                district = "Tanjombato",
                commune = "Antananarivo Atsimondrano",
                fokontany = "Tanjombato",
                quartier = "Tanjombato Forello",
                region = "Analamanga",
                adminDistrict = "Antananarivo Atsimondrano",
                latitude = -18.9520,
                longitude = 47.5290,
                area = 78.0,
                bedrooms = 2,
                bathrooms = 1,
                rooms = 3,
                floor = 1,
                parking = true,
                viewCount = 65
            ),
            Property(
                id = 14,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Terrain Lotissement Viabilisé Ambohimangakely",
                description = "Parcelle plate de 800 m² prête à bâtir, titre foncier individuel, accès facile RN2 à Ambohimangakely.",
                price = 96000000.0,
                currency = "Ar",
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Lotissement RN2",
                city = "Antananarivo",
                district = "Ambohimangakely",
                commune = "Antananarivo Avaradrano",
                fokontany = "Ambohimangakely",
                quartier = "Ambohimangakely Centre",
                region = "Analamanga",
                adminDistrict = "Antananarivo Avaradrano",
                latitude = -18.9020,
                longitude = 47.6010,
                area = 800.0,
                bedrooms = 0,
                bathrooms = 0,
                rooms = 0,
                floor = 0,
                parking = false,
                viewCount = 81
            ),
            Property(
                id = 15,
                ownerId = 2,
                title = "Villa Familiale Mahazoarivo Antsirabe",
                description = "Maison de charme en briques traditionnelles sur grand terrain fleuri proche des thermes à Antsirabe, cheminée, dépendance et eau chaude solaire.",
                price = 260000000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Avenue des Thermes",
                city = "Antsirabe",
                district = "Mahazoarivo",
                commune = "Antsirabe I",
                fokontany = "Mahazoarivo",
                quartier = "Mahazoarivo Thermes",
                region = "Vakinankaratra",
                adminDistrict = "Antsirabe I",
                latitude = -19.8658,
                longitude = 47.0333,
                area = 185.0,
                bedrooms = 4,
                bathrooms = 2,
                rooms = 5,
                floor = 0,
                parking = true,
                viewCount = 63
            ),
            Property(
                id = 16,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Appartement Climatisé La Corniche Mahajanga",
                description = "Appartement T3 moderne avec terrasse donnant sur la baie de Bombetoka, à 2 minutes de la Corniche et du grand baobab.",
                price = 1900000.0,
                currency = "Ar",
                propertyType = PropertyType.APARTMENT,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Boulevard de la Corniche",
                city = "Mahajanga",
                district = "La Corniche",
                commune = "Mahajanga I",
                fokontany = "Mahabibo",
                quartier = "La Corniche Baobab",
                region = "Boeny",
                adminDistrict = "Mahajanga I",
                latitude = -15.7167,
                longitude = 46.3167,
                area = 92.0,
                bedrooms = 2,
                bathrooms = 2,
                rooms = 3,
                floor = 2,
                parking = true,
                viewCount = 77
            ),
            Property(
                id = 17,
                ownerId = 2,
                title = "Maison Haute-Ville Tsianolondroa Fianarantsoa",
                description = "Belle maison à étage lumineuse avec vue sur les collines du Betsileo, cour pavée et accès voiture à Tsianolondroa.",
                price = 1450000.0,
                currency = "Ar",
                propertyType = PropertyType.HOUSE,
                transactionType = TransactionType.RENT,
                status = PropertyStatus.PUBLISHED,
                address = "Route de Tsianolondroa",
                city = "Fianarantsoa",
                district = "Tsianolondroa",
                commune = "Fianarantsoa I",
                fokontany = "Tsianolondroa",
                quartier = "Tsianolondroa Haut",
                region = "Haute Matsiatra",
                adminDistrict = "Fianarantsoa I",
                latitude = -21.4536,
                longitude = 47.0858,
                area = 135.0,
                bedrooms = 3,
                bathrooms = 2,
                rooms = 4,
                floor = 0,
                parking = true,
                viewCount = 54
            ),
            Property(
                id = 18,
                ownerId = 2,
                managedByAgentId = 3,
                title = "Villa Tropicale Jardin & Piscine à Toliara",
                description = "Villa spacieuse climatisée à Sanfily Toliara avec piscine privée, panneaux solaires autonomes et forage d'eau.",
                price = 340000000.0,
                currency = "Ar",
                propertyType = PropertyType.VILLA,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Avenue de Sanfily",
                city = "Toliara",
                district = "Sanfily",
                commune = "Toliara I",
                fokontany = "Sanfily",
                quartier = "Sanfily Résidentiel",
                region = "Atsimo-Andrefana",
                adminDistrict = "Toliara I",
                latitude = -23.3500,
                longitude = 43.6667,
                area = 210.0,
                bedrooms = 4,
                bathrooms = 3,
                rooms = 5,
                floor = 0,
                parking = true,
                viewCount = 59
            ),
            Property(
                id = 19,
                ownerId = 2,
                title = "Terrain Commercial Proche Front de Mer Sambava",
                description = "Parcelle stratégique de 1 100 m² titrée et bornée à Sambava Centre, idéale pour résidence ou activité hôtelière.",
                price = 175000000.0,
                currency = "Ar",
                propertyType = PropertyType.LAND,
                transactionType = TransactionType.SALE,
                status = PropertyStatus.PUBLISHED,
                address = "Boulevard Maritime",
                city = "Sambava",
                district = "Sambava Centre",
                commune = "Sambava",
                fokontany = "Ambodisatrana",
                quartier = "Sambava Bord de Mer",
                region = "Sava",
                adminDistrict = "Sambava",
                latitude = -14.2667,
                longitude = 50.1667,
                area = 1100.0,
                bedrooms = 0,
                bathrooms = 0,
                rooms = 0,
                floor = 0,
                parking = false,
                viewCount = 46
            )
        )
        propertyDao.insertProperties(properties)

        // 4. Property Images
        val images = listOf(
            PropertyImage(propertyId = 1, imageUrl = "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 1, imageUrl = "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),
            PropertyImage(propertyId = 1, imageUrl = "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 2),

            PropertyImage(propertyId = 2, imageUrl = "https://images.unsplash.com/photo-1512917774080-9991f1c4c750?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 2, imageUrl = "https://images.unsplash.com/photo-1613977257363-707ba9348227?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),
            PropertyImage(propertyId = 2, imageUrl = "https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 2),

            PropertyImage(propertyId = 3, imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 3, imageUrl = "https://images.unsplash.com/photo-1560185007-cde436f6a4d0?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),

            PropertyImage(propertyId = 4, imageUrl = "https://images.unsplash.com/photo-1522708323590-d24dbb6b0267?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 4, imageUrl = "https://images.unsplash.com/photo-1502005229762-ee1b2b9ba0cb?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),

            PropertyImage(propertyId = 5, imageUrl = "https://images.unsplash.com/photo-1580587771525-78b9dba3b914?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 5, imageUrl = "https://images.unsplash.com/photo-1598228723793-52759bba239c?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),
            PropertyImage(propertyId = 5, imageUrl = "https://images.unsplash.com/photo-1600585154526-990dced4db0d?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 2),

            PropertyImage(propertyId = 6, imageUrl = "https://images.unsplash.com/photo-1568605117036-5fe5e7bab0b7?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 6, imageUrl = "https://images.unsplash.com/photo-1600566753376-12c8ab7fb75b?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),

            PropertyImage(propertyId = 7, imageUrl = "https://images.unsplash.com/photo-1500382017468-9049fed747ef?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 7, imageUrl = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),

            PropertyImage(propertyId = 8, imageUrl = "https://images.unsplash.com/photo-1545324418-cc1a3fa10c00?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 8, imageUrl = "https://images.unsplash.com/photo-1560448204-603b3fc33ddc?auto=format&fit=crop&w=800&q=80", isPrimary = false, displayOrder = 1),

            PropertyImage(propertyId = 9, imageUrl = "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 10, imageUrl = "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 11, imageUrl = "https://images.unsplash.com/photo-1500382017468-9049fed747ef?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 12, imageUrl = "https://images.unsplash.com/photo-1600585154526-990dced4db0d?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 13, imageUrl = "https://images.unsplash.com/photo-1502672260266-1c1ef2d93688?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 14, imageUrl = "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 15, imageUrl = "https://images.unsplash.com/photo-1580587771525-78b9dba3b914?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 16, imageUrl = "https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 17, imageUrl = "https://images.unsplash.com/photo-1598228723793-52759bba239c?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 18, imageUrl = "https://images.unsplash.com/photo-1512917774080-9991f1c4c750?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0),
            PropertyImage(propertyId = 19, imageUrl = "https://images.unsplash.com/photo-1500382017468-9049fed747ef?auto=format&fit=crop&w=800&q=80", isPrimary = true, displayOrder = 0)
        )
        propertyDao.insertPropertyImages(images)


        // 5. Interactions
        val interactionDao = database.interactionDao()
        interactionDao.insertFavorite(Favorite(userId = 1, propertyId = 1))
        interactionDao.insertFavorite(Favorite(userId = 1, propertyId = 2))

        // Visit Requests
        interactionDao.insertVisitRequest(
            VisitRequest(
                id = 1,
                userId = 1,
                propertyId = 1,
                requestedDate = "Samedi 11 Octobre",
                requestedTime = "14:30",
                message = "Bonjour Madame Rasoa, je suis très intéressé par votre appartement à Ivandry. Mon dossier de location est complet et solvable.",
                status = VisitStatus.PENDING
            )
        )
        interactionDao.insertVisitRequest(
            VisitRequest(
                id = 2,
                userId = 1,
                propertyId = 2,
                requestedDate = "Mardi 14 Octobre",
                requestedTime = "10:00",
                message = "Bonjour Marc, nous souhaitons planifier une contre-visite de la villa contemporaine d'Ambatobe avec notre architecte.",
                status = VisitStatus.ACCEPTED
            )
        )

        // Conversation & Messages
        val convId = interactionDao.insertConversation(Conversation(id = 1, propertyId = 1))
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = 1))
        interactionDao.insertParticipant(ConversationParticipant(conversationId = convId, userId = 2))

        interactionDao.insertMessage(Message(conversationId = convId, senderId = 1, content = "Bonjour Madame Rasoa, le bien à Ivandry est-il toujours disponible à la location ?"))
        interactionDao.insertMessage(Message(conversationId = convId, senderId = 2, content = "Bonjour Jean ! Oui tout à fait, nous organisons les visites ce week-end."))
        interactionDao.insertMessage(Message(conversationId = convId, senderId = 1, content = "Parfait, je viens de vous envoyer une demande de créneau via l'application MadaImmo."))

        // Notifications
        interactionDao.insertNotification(
            Notification(
                userId = 1,
                title = "Visite acceptée !",
                message = "L'agent Marc Andria a confirmé votre visite pour la Villa Contemporaine à Ambatobe.",
                type = NotificationType.VISIT_REQUEST
            )
        )
        interactionDao.insertNotification(
            Notification(
                userId = 2,
                title = "Nouvelle demande de visite",
                message = "Jean Rakoto souhaite visiter votre Appartement Standing à Ivandry.",
                type = NotificationType.VISIT_REQUEST
            )
        )

        // Report
        interactionDao.insertReport(
            Report(
                id = 1,
                userId = 1,
                propertyId = 4,
                reason = "Photos ou description non conformes",
                description = "Le studio à Analakely semble déjà loué sur d'autres annonces ou ne correspond pas aux photos publiées.",
                status = ReportStatus.PENDING
            )
        )

        // 6. Property Inquiries (Demandes réelles de Location et d'Achat)
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val inquiries = listOf(
            com.example.data.model.PropertyInquiry(
                id = 1,
                userId = 1,
                propertyId = 1,
                inquiryType = com.example.data.model.InquiryType.RENTAL,
                applicantName = "Jean Rakoto",
                applicantEmail = "jean.dupont@email.fr",
                applicantPhone = "+261 34 12 345 67",
                message = "Dossier CDI cadre bancaire complet (3x loyer net), garant disponible. Prise à bail immédiate.",
                monthlyIncome = 8500000.0,
                guarantorAvailable = true,
                status = com.example.data.model.InquiryStatus.PENDING,
                createdAt = now - (2 * dayMs)
            ),
            com.example.data.model.PropertyInquiry(
                id = 2,
                userId = 1,
                propertyId = 2,
                inquiryType = com.example.data.model.InquiryType.PURCHASE,
                applicantName = "Jean Rakoto",
                applicantEmail = "jean.dupont@email.fr",
                applicantPhone = "+261 34 12 345 67",
                message = "Offre ferme d'achat sans condition suspensive de prêt pour la villa d'Ambatobe (financement comptant validé par notaire).",
                proposedPrice = 630000000.0,
                status = com.example.data.model.InquiryStatus.ACCEPTED,
                processedByUserId = 3,
                createdAt = now - (5 * dayMs)
            ),
            com.example.data.model.PropertyInquiry(
                id = 3,
                userId = 1,
                propertyId = 3,
                inquiryType = com.example.data.model.InquiryType.RENTAL,
                applicantName = "Antoine Rakotomalala",
                applicantEmail = "antoine.rakoto@orange.mg",
                applicantPhone = "+261 32 33 221 10",
                message = "Cadre supérieur en mission professionnelle à Antananarivo Ankorondrano. Prise à bail rapide.",
                monthlyIncome = 7000000.0,
                guarantorAvailable = false,
                status = com.example.data.model.InquiryStatus.PENDING,
                createdAt = now - (1 * dayMs)
            ),
            com.example.data.model.PropertyInquiry(
                id = 4,
                userId = 1,
                propertyId = 5,
                inquiryType = com.example.data.model.InquiryType.PURCHASE,
                applicantName = "Famille Andriamihaja",
                applicantEmail = "famille.andria@moov.mg",
                applicantPhone = "+261 34 99 887 76",
                message = "Proposition d'acquisition pour notre résidence principale à Ilafy avec accord de principe bancaire.",
                proposedPrice = 365000000.0,
                status = com.example.data.model.InquiryStatus.PENDING,
                createdAt = now - (3 * dayMs)
            ),
            com.example.data.model.PropertyInquiry(
                id = 5,
                userId = 1,
                propertyId = 4,
                inquiryType = com.example.data.model.InquiryType.RENTAL,
                applicantName = "Lucas Razafy",
                applicantEmail = "lucas.razafy@univ-antananarivo.mg",
                applicantPhone = "+261 33 11 223 34",
                message = "Étudiant en master, recherche bail étudiant pour l'année universitaire.",
                monthlyIncome = 1500000.0,
                guarantorAvailable = true,
                status = com.example.data.model.InquiryStatus.REJECTED,
                processedByUserId = 2,
                rejectionReason = "Recherche profil bailleur longue durée 3 ans.",
                createdAt = now - (6 * dayMs)
            )
        )
        interactionDao.insertInquiries(inquiries)

        // 8. Localisations administratives de Madagascar
        val locations = listOf(
            com.example.data.model.MadagascarLocation(
                id = 1,
                province = "Antananarivo",
                region = "Analamanga",
                city = "Antananarivo",
                districts = "Ivandry, Ambatobe, Ankorondrano, Analakely, Ilafy, Talatamaty",
                activePropertyCount = 4,
                isEnabled = true
            ),
            com.example.data.model.MadagascarLocation(
                id = 2,
                province = "Antsiranana",
                region = "Diana",
                city = "Nosy Be",
                districts = "Hell-Ville, Ambatoloaka, Dzamandzar, Andilana",
                activePropertyCount = 1,
                isEnabled = true
            ),
            com.example.data.model.MadagascarLocation(
                id = 3,
                province = "Toamasina",
                region = "Atsinanana",
                city = "Toamasina",
                districts = "Bazarikely, Salazamay, Boulevard Maritime, Morarano",
                activePropertyCount = 0,
                isEnabled = true
            ),
            com.example.data.model.MadagascarLocation(
                id = 4,
                province = "Antananarivo",
                region = "Vakinankaratra",
                city = "Antsirabe",
                districts = "Centre-ville, Tsivatrinikamo, Mahazoarivo, Ivohitra",
                activePropertyCount = 0,
                isEnabled = true
            ),
            com.example.data.model.MadagascarLocation(
                id = 5,
                province = "Mahajanga",
                region = "Boeny",
                city = "Mahajanga",
                districts = "Bord de mer, La Corniche, Marovato, Amborovy",
                activePropertyCount = 0,
                isEnabled = true
            ),
            com.example.data.model.MadagascarLocation(
                id = 6,
                province = "Antsiranana",
                region = "Diana",
                city = "Antsiranana (Diego)",
                districts = "Place Kabary, Rue Colbert, Grand Pavois",
                activePropertyCount = 0,
                isEnabled = true
            )
        )
        interactionDao.insertLocations(locations)

        // 9. Contrats et transactions officielles (Baux de location et actes notariés)
        val contracts = listOf(
            com.example.data.model.PropertyContract(
                id = 1,
                contractReference = "CTR-MDG-2026-001",
                propertyId = 4,
                ownerId = 2,
                clientName = "Antoine Rakotomalala",
                clientEmail = "antoine.rakoto@orange.mg",
                clientPhone = "+261 32 33 221 10",
                contractType = com.example.data.model.TransactionType.RENT,
                amount = 2800000.0,
                depositAmount = 5600000.0, // 2 mois de caution
                startDate = "01/12/2026",
                endDate = "30/11/2027",
                specialTerms = "Bail d'habitation meublé 1 an renouvelable, charges de copropriété et gardiennage incluses.",
                status = com.example.data.model.ContractStatus.ACTIVE,
                createdAt = now - (10 * dayMs)
            ),
            com.example.data.model.PropertyContract(
                id = 2,
                contractReference = "CTR-MDG-2026-002",
                propertyId = 3,
                ownerId = 2,
                clientName = "Jean Rakoto",
                clientEmail = "jean.dupont@email.fr",
                clientPhone = "+261 34 12 345 67",
                contractType = com.example.data.model.TransactionType.SALE,
                amount = 450000000.0,
                depositAmount = 45000000.0, // Acompte notarié 10%
                startDate = "15/10/2026",
                endDate = "",
                specialTerms = "Acte authentique de vente définitif avec délivrance du certificat d'immatriculation et situation juridique nette.",
                status = com.example.data.model.ContractStatus.COMPLETED,
                createdAt = now - (20 * dayMs)
            )
        )
        interactionDao.insertContracts(contracts)

        // 10. Historique des modifications des annonces (Change Logs)
        val changeLogs = listOf(
            com.example.data.model.PropertyChangeLog(
                id = 1,
                propertyId = 1,
                propertyTitle = "Appartement T3 Ankorondrano",
                authorName = "Claire Rasoa",
                authorRole = "OWNER",
                actionType = "PRIX_MODIFIE",
                description = "Révision du loyer mensuel de 2 800 000 Ar à 2 500 000 Ar (-10%).",
                oldValue = "2 800 000 Ar",
                newValue = "2 500 000 Ar",
                timestamp = now - (4 * dayMs)
            ),
            com.example.data.model.PropertyChangeLog(
                id = 2,
                propertyId = 4,
                propertyTitle = "Maison de Ville Talatamaty",
                authorName = "Claire Rasoa",
                authorRole = "OWNER",
                actionType = "STATUT_MIS_A_JOUR",
                description = "Bien passé de 'Publié' à 'Loué' suite à la signature du bail CTR-MDG-2026-001.",
                oldValue = "PUBLISHED",
                newValue = "RENTED",
                timestamp = now - (10 * dayMs)
            ),
            com.example.data.model.PropertyChangeLog(
                id = 3,
                propertyId = 2,
                propertyTitle = "Villa d'Exception Ambatobe",
                authorName = "Marc Andria",
                authorRole = "AGENT",
                actionType = "DESCRIPTION_MAJ",
                description = "Ajout de la mention 'Groupe électrogène de secours et cuve d'eau 5000L'.",
                oldValue = "Villa 5 pièces",
                newValue = "Villa 5 pièces avec groupe et cuve",
                timestamp = now - (8 * dayMs)
            )
        )
        interactionDao.insertChangeLogs(changeLogs)

        // 11. Alertes personnalisées
        val alerts = listOf(
            com.example.data.model.PropertyAlert(
                id = 1,
                userId = 1,
                title = "Appartements T3 Antananarivo",
                city = "Antananarivo",
                propertyType = com.example.data.model.PropertyType.APARTMENT,
                transactionType = com.example.data.model.TransactionType.RENT,
                maxPrice = 3000000.0,
                minArea = 50.0,
                isActive = true,
                createdAt = now - (7 * dayMs)
            )
        )
        alerts.forEach { interactionDao.insertAlert(it) }

        // 12. Catégories des dossiers juridiques immobiliers (13 catégories MadaImmo)
        database.legalDocumentDao().insertCategoriesIgnore(
            com.example.data.legal.LegalDossierEngine.defaultCatalogCategories()
        )
        }
        ensureExtensionSeedData(database)
    }

    /**
     * Initialisation idempotente des données métier des modules d'extension (barème MGA,
     * contrat locatif client relié, échéancier, quittance confirmée et commission agent).
     */
    suspend fun ensureExtensionSeedData(database: AppDatabase) = withContext(Dispatchers.IO) {
        val extensionDao = database.extensionDao()
        if (extensionDao.getCommissionConfigSync() != null) return@withContext

        val interactionDao = database.interactionDao()
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        database.withTransaction {
            extensionDao.upsertCommissionConfig(
                com.example.data.model.CommissionConfig(
                    id = 1L,
                    saleRatePercent = 5.0,
                    rentRatePercent = 10.0,
                    agentSharePercent = 70.0,
                    platformSharePercent = 30.0,
                    updatedByAdminId = 4L,
                    updatedAt = now
                )
            )

            // Lier le contrat de bail #10 (Ankatso) / #1 (Ivandry) au compte client #1 Jean Rakoto
            val leaseContract = com.example.data.model.PropertyContract(
                contractReference = "CTR-MDG-2026-003",
                propertyId = 10L,
                ownerId = 2L,
                clientUserId = 1L,
                agentId = 3L,
                clientName = "Jean Rakoto",
                clientEmail = "jean.dupont@email.fr",
                clientPhone = "+261 34 12 345 67",
                contractType = TransactionType.RENT,
                amount = 1_200_000.0,
                depositAmount = 2_400_000.0,
                commissionRate = 10.0,
                startDate = "01/11/2026",
                endDate = "31/10/2027",
                specialTerms = "Bail d'habitation T2 Ankatso. Paiement mensuel avant le 5 du mois via MVola ou virement.",
                status = com.example.data.model.ContractStatus.ACTIVE,
                clientConfirmedAt = now - (15 * dayMs),
                createdAt = now - (16 * dayMs)
            )
            val leaseContractId = interactionDao.insertContract(leaseContract)

            extensionDao.insertContractEvent(
                com.example.data.model.ContractEvent(
                    contractId = leaseContractId,
                    propertyId = 10L,
                    actorUserId = 2L,
                    actorName = "Claire Rasoa",
                    actorRole = "OWNER",
                    eventType = "CREATED",
                    previousStatus = "",
                    newStatus = "ACTIVE",
                    description = "Contrat CTR-MDG-2026-003 activé pour Jean Rakoto (1 200 000 Ar/mois).",
                    timestamp = now - (16 * dayMs)
                )
            )
            extensionDao.insertContractEvent(
                com.example.data.model.ContractEvent(
                    contractId = leaseContractId,
                    propertyId = 10L,
                    actorUserId = 1L,
                    actorName = "Jean Rakoto",
                    actorRole = "USER",
                    eventType = "CLIENT_CONFIRMED",
                    previousStatus = "ACTIVE",
                    newStatus = "ACTIVE",
                    description = "Accord et signature électronique confirmés par Jean Rakoto.",
                    timestamp = now - (15 * dayMs)
                )
            )

            val scheduleIds = extensionDao.insertRentSchedules(
                listOf(
                    com.example.data.model.RentSchedule(
                        contractId = leaseContractId,
                        propertyId = 10L,
                        payerUserId = 1L,
                        payerEmail = "jean.dupont@email.fr",
                        ownerId = 2L,
                        agentId = 3L,
                        installmentNumber = 1,
                        periodLabel = "Loyer Novembre 2026",
                        dueDateMillis = now - (10 * dayMs),
                        dueDateLabel = "05/11/2026",
                        amountMga = 1_200_000.0,
                        status = com.example.data.model.RentScheduleStatus.PAID,
                        paidAt = now - (9 * dayMs),
                        createdAt = now - (16 * dayMs)
                    ),
                    com.example.data.model.RentSchedule(
                        contractId = leaseContractId,
                        propertyId = 10L,
                        payerUserId = 1L,
                        payerEmail = "jean.dupont@email.fr",
                        ownerId = 2L,
                        agentId = 3L,
                        installmentNumber = 2,
                        periodLabel = "Loyer Décembre 2026",
                        dueDateMillis = now + (7 * dayMs),
                        dueDateLabel = "05/12/2026",
                        amountMga = 1_200_000.0,
                        status = com.example.data.model.RentScheduleStatus.DUE,
                        createdAt = now - (16 * dayMs)
                    ),
                    com.example.data.model.RentSchedule(
                        contractId = leaseContractId,
                        propertyId = 10L,
                        payerUserId = 1L,
                        payerEmail = "jean.dupont@email.fr",
                        ownerId = 2L,
                        agentId = 3L,
                        installmentNumber = 3,
                        periodLabel = "Loyer Janvier 2027",
                        dueDateMillis = now + (38 * dayMs),
                        dueDateLabel = "05/01/2027",
                        amountMga = 1_200_000.0,
                        status = com.example.data.model.RentScheduleStatus.UPCOMING,
                        createdAt = now - (16 * dayMs)
                    )
                )
            )

            val paidScheduleId = scheduleIds.firstOrNull() ?: 1L
            val txId = extensionDao.insertPaymentTransaction(
                com.example.data.model.PaymentTransaction(
                    scheduleId = paidScheduleId,
                    contractId = leaseContractId,
                    propertyId = 10L,
                    payerUserId = 1L,
                    beneficiaryUserId = 3L,
                    amountMga = 1_200_000.0,
                    paymentMethod = com.example.data.model.PaymentMethod.MVOLA,
                    referenceCode = "MVL-20261105-8492",
                    note = "Règlement premier mois de loyer via MVola",
                    status = com.example.data.model.PaymentTransactionStatus.CONFIRMED,
                    submittedAt = now - (9 * dayMs),
                    confirmedByUserId = 2L,
                    confirmedAt = now - (9 * dayMs)
                )
            )

            extensionDao.insertPaymentReceipt(
                com.example.data.model.PaymentReceipt(
                    receiptNumber = "QUITT-MDG-2026-0001",
                    transactionId = txId,
                    scheduleId = paidScheduleId,
                    contractId = leaseContractId,
                    propertyId = 10L,
                    payerUserId = 1L,
                    payerName = "Jean Rakoto",
                    beneficiaryName = "Claire Rasoa",
                    propertyTitle = "Appartement Confort Ankatso (LOUÉ)",
                    periodLabel = "Loyer Novembre 2026",
                    amountMga = 1_200_000.0,
                    paymentMethod = com.example.data.model.PaymentMethod.MVOLA,
                    referenceCode = "MVL-20261105-8492",
                    issuedAt = now - (9 * dayMs)
                )
            )

            extensionDao.insertFinancialAuditLog(
                com.example.data.model.FinancialAuditLog(
                    contractId = leaseContractId,
                    scheduleId = paidScheduleId,
                    transactionId = txId,
                    actorUserId = 2L,
                    actorRole = "OWNER",
                    action = "PAYMENT_CONFIRMED",
                    details = "Paiement MVola MVL-20261105-8492 confirmé. Quittance QUITT-MDG-2026-0001 émise.",
                    amountMga = 1_200_000.0,
                    timestamp = now - (9 * dayMs)
                )
            )

            // Commission initiale pour l'agent Marc Andria (userId = 3)
            extensionDao.insertCommissionRecord(
                com.example.data.model.CommissionRecord(
                    contractId = leaseContractId,
                    propertyId = 10L,
                    paymentTransactionId = txId,
                    agentId = 3L,
                    ownerId = 2L,
                    transactionType = TransactionType.RENT,
                    baseAmountMga = 1_200_000.0,
                    ratePercent = 10.0,
                    totalCommissionMga = 120_000.0,
                    agentAmountMga = 84_000.0,
                    platformAmountMga = 36_000.0,
                    status = com.example.data.model.CommissionStatus.VALIDATED,
                    validatedByAdminId = 4L,
                    validatedAt = now - (8 * dayMs),
                    notes = "Commission sur loyer confirmé Novembre 2026 (CTR-MDG-2026-003).",
                    createdAt = now - (9 * dayMs)
                )
            )
        }
    }
}
