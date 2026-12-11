package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.AccountStatus
import com.example.data.model.PaymentReceipt
import com.example.data.model.PaymentTransactionStatus
import com.example.data.model.PropertyContract
import com.example.data.model.RentSchedule
import com.example.data.model.RentScheduleStatus
import com.example.data.model.UserRole
import com.example.ui.components.AvatarWithBadge
import com.example.ui.components.ContractCard
import com.example.ui.components.ContractDetailDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.IdentitySecureDocumentViewerDialog
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.PaymentsSummaryBanner
import com.example.ui.components.PropertyCard
import com.example.ui.components.RentScheduleCard
import com.example.ui.components.RentScheduleStatusChips
import com.example.ui.components.SubmitPaymentDialog
import com.example.ui.components.UserIdentityVerificationCard
import com.example.ui.components.madaOutlinedTextFieldColors
import com.example.ui.theme.BorderWidth
import com.example.ui.theme.ButtonHeight
import com.example.ui.theme.CornerRadius
import com.example.ui.theme.DesignColors
import com.example.ui.theme.Elevation
import com.example.ui.theme.IconSize
import com.example.ui.theme.Spacing
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()
    val isUploadingPhoto by viewModel.isUploadingPhoto.collectAsStateWithLifecycle()
    val photoUploadError by viewModel.photoUploadError.collectAsStateWithLifecycle()
    val myFavorites by viewModel.myFavorites.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val agency by viewModel.agencyForCurrentAgent.collectAsStateWithLifecycle()
    val myIdentityDocuments by viewModel.myIdentityDocuments.collectAsStateWithLifecycle()
    val identityReviewLogs by viewModel.identityReviewLogs.collectAsStateWithLifecycle()
    val openedPrivateIdentityDoc by viewModel.openedPrivateIdentityDoc.collectAsStateWithLifecycle()
    val isIdentityBusy by viewModel.isIdentityBusy.collectAsStateWithLifecycle()
    val contracts by viewModel.contracts.collectAsStateWithLifecycle()
    val rentSchedules by viewModel.rentSchedules.collectAsStateWithLifecycle()
    val paymentTransactions by viewModel.paymentTransactions.collectAsStateWithLifecycle()
    val paymentReceipts by viewModel.paymentReceipts.collectAsStateWithLifecycle()
    val allProperties by viewModel.allProperties.collectAsStateWithLifecycle()

    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showPhotoUploadDialog by remember { mutableStateOf(false) }
    var selectedSectionTab by remember { mutableIntStateOf(0) }
    val userAlerts by viewModel.userAlerts.collectAsStateWithLifecycle()
    var showCreateAlertDialog by remember { mutableStateOf(false) }
    var selectedContractForDetail by remember { mutableStateOf<PropertyContract?>(null) }
    var scheduleFilter by remember { mutableStateOf<RentScheduleStatus?>(null) }
    var scheduleToPay by remember { mutableStateOf<RentSchedule?>(null) }
    var receiptToView by remember { mutableStateOf<PaymentReceipt?>(null) }
    var showLegalDialog by remember { mutableStateOf(false) }
    var showEmailVerificationDialog by remember { mutableStateOf(false) }

    if (!isAuthenticated || currentUser == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(Spacing.xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(
                text = "Mon Profil",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = "Connectez-vous pour voir vos informations personnelles, gérer vos biens, vos visites et vos favoris.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            Spacer(modifier = Modifier.height(Spacing.xl))

            Button(
                onClick = { viewModel.setGuestMode(false) },
                shape = RoundedCornerShape(CornerRadius.md),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(48.dp)
                    .testTag("profile_login_btn")
            ) {
                Text("Se connecter / S'inscrire", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            OutlinedButton(
                onClick = { viewModel.requestAuth("ADMIN_LOGIN") },
                shape = RoundedCornerShape(CornerRadius.md),
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(48.dp)
                    .testTag("profile_admin_login_btn")
            ) {
                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text("Portail Administrateur", fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(Spacing.md))

            TextButton(
                onClick = { showLegalDialog = true },
                modifier = Modifier.testTag("profile_guest_legal_btn")
            ) {
                Text(
                    text = "Confidentialité & CGU",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (showLegalDialog) {
            com.example.ui.components.LegalNoticeDialog(onDismiss = { showLegalDialog = false })
        }
        return
    }

    val user = currentUser!!

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_screen_scroll"),
        contentPadding = PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mon profil",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Gérez vos informations personnelles et votre compte",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { showEditProfileDialog = true },
                    shape = RoundedCornerShape(CornerRadius.md),
                    border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs),
                    modifier = Modifier
                        .heightIn(min = ButtonHeight.compact)
                        .testTag("edit_profile_button")
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(IconSize.sm)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = "Modifier",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (user.accountStatus == AccountStatus.PENDING_APPROVAL) {
            item {
                Card(
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = DesignColors.WarningContainer.copy(alpha = 0.85f)),
                    border = BorderStroke(BorderWidth.emphasis, DesignColors.Warning),
                    elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                    modifier = Modifier.fillMaxWidth().testTag("pending_approval_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = DesignColors.Warning,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(IconSize.lg)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(Spacing.md))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Compte en attente de validation",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Votre compte ${user.role.name} nécessite l'autorisation d'un administrateur avant de pouvoir publier ou gérer des mandats.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.xl),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                modifier = Modifier.fillMaxWidth().testTag("my_profile_card")
            ) {
                Column(modifier = Modifier.padding(Spacing.xl)) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box {
                            AvatarWithBadge(
                                photoUrl = user.photoUrl,
                                fullName = user.fullName,
                                isVerified = user.emailVerified,
                                size = 80.dp
                            )

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(30.dp)
                                    .clickable { showPhotoUploadDialog = true }
                                    .testTag("change_avatar_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Changer la photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(Spacing.lg))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    color = when (user.role) {
                                        UserRole.ADMIN -> DesignColors.Primary
                                        UserRole.AGENT -> DesignColors.Secondary
                                        UserRole.OWNER -> DesignColors.Accent
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                ) {
                                    Text(
                                        text = when (user.role) {
                                            UserRole.ADMIN -> "ADMINISTRATEUR"
                                            UserRole.AGENT -> "AGENT IMMOBILIER"
                                            UserRole.OWNER -> "PROPRIÉTAIRE"
                                            else -> "CHERCHEUR (USER)"
                                        },
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = 3.dp)
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(CornerRadius.pill),
                                    color = when (user.accountStatus) {
                                        AccountStatus.ACTIVE -> DesignColors.Success.copy(alpha = 0.15f)
                                        AccountStatus.PENDING_APPROVAL -> DesignColors.Warning.copy(alpha = 0.2f)
                                        AccountStatus.REJECTED -> DesignColors.Error.copy(alpha = 0.15f)
                                    }
                                ) {
                                    Text(
                                        text = user.accountStatus.label,
                                        color = when (user.accountStatus) {
                                            AccountStatus.ACTIVE -> DesignColors.Success
                                            AccountStatus.PENDING_APPROVAL -> DesignColors.Warning
                                            AccountStatus.REJECTED -> DesignColors.Error
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))

                    Surface(
                        shape = RoundedCornerShape(CornerRadius.md),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Email", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(user.email, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (user.emailVerified) {
                                    Surface(
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        color = DesignColors.Success.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "Vérifié",
                                            color = DesignColors.Success,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 3.dp)
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = { showEmailVerificationDialog = true },
                                        shape = RoundedCornerShape(CornerRadius.pill),
                                        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.primary),
                                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 2.dp),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .testTag("verify_email_otp_btn")
                                    ) {
                                        Text(
                                            text = "Vérifier (OTP)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(Spacing.sm))
                                Column {
                                    Text("Téléphone", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        if (user.phone.isNotBlank()) user.phone else "Non renseigné",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (user.bio.isNotBlank()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.sm))
                                    Column {
                                        Text("À propos de moi", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(user.bio, fontSize = 13.sp)
                                    }
                                }
                            }

                            if (user.role == UserRole.AGENT && agency != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Business,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.sm))
                                    Column {
                                        Text("Agence partenaire", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("${agency?.name} (${agency?.address})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Button(
                        onClick = { showEditProfileDialog = true },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ButtonHeight.standard)
                            .testTag("modify_my_profile_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text("Modifier mon profil", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                when (user.role) {
                    UserRole.OWNER, UserRole.AGENT -> {
                        Button(
                            onClick = {
                                if (user.isApproved) {
                                    viewModel.navigateToTab(AppTab.MY_PROPERTIES)
                                } else {
                                    viewModel.triggerPendingNotice()
                                }
                            },
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (user.isApproved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.weight(1f).height(ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text(
                                if (user.role == UserRole.AGENT) "Mes Mandats" else "Mes Biens",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (user.isApproved) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    UserRole.ADMIN -> {
                        Button(
                            onClick = { viewModel.navigateToTab(AppTab.ADMIN) },
                            shape = RoundedCornerShape(CornerRadius.md),
                            colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Primary),
                            modifier = Modifier.weight(1f).height(ButtonHeight.standard)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text("Espace Admin", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    else -> {}
                }

                Button(
                    onClick = { viewModel.navigateToTab(AppTab.VISITS) },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Secondary),
                    modifier = Modifier.weight(1f).height(ButtonHeight.standard)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(IconSize.sm))
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Mes Visites", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (user.role != UserRole.ADMIN) {
            item {
                UserIdentityVerificationCard(
                    user = user,
                    documents = myIdentityDocuments,
                    reviewLogs = identityReviewLogs.filter { it.targetUserId == user.id },
                    isBusy = isIdentityBusy,
                    onSubmitDocument = { docType, docNumber, proRef, uri ->
                        viewModel.submitIdentityDocumentFromUri(docType, docNumber, proRef, uri, context)
                    },
                    onOpenPrivateDocument = { docId ->
                        viewModel.openPrivateIdentityDocument(docId)
                    }
                )
            }
        }

        item {
            ScrollableTabRow(
                selectedTabIndex = selectedSectionTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                edgePadding = Spacing.xs,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedSectionTab]),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier.clip(RoundedCornerShape(CornerRadius.md))
            ) {
                Tab(
                    selected = selectedSectionTab == 0,
                    onClick = { selectedSectionTab = 0 },
                    text = {
                        Text(
                            text = "Favoris (${myFavorites.size})",
                            fontSize = 12.sp,
                            fontWeight = if (selectedSectionTab == 0) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
                Tab(
                    selected = selectedSectionTab == 1,
                    onClick = { selectedSectionTab = 1 },
                    text = {
                        Text(
                            text = "Alertes (${userAlerts.size})",
                            fontSize = 12.sp,
                            fontWeight = if (selectedSectionTab == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
                Tab(
                    selected = selectedSectionTab == 2,
                    onClick = { selectedSectionTab = 2 },
                    text = {
                        Text(
                            text = "Notifications (${notifications.size})",
                            fontSize = 12.sp,
                            fontWeight = if (selectedSectionTab == 2) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
                Tab(
                    selected = selectedSectionTab == 3,
                    onClick = { selectedSectionTab = 3 },
                    modifier = Modifier.testTag("profile_contracts_tab"),
                    text = {
                        Text(
                            text = "Contrats (${contracts.size})",
                            fontSize = 12.sp,
                            fontWeight = if (selectedSectionTab == 3) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
                Tab(
                    selected = selectedSectionTab == 4,
                    onClick = { selectedSectionTab = 4 },
                    modifier = Modifier.testTag("profile_payments_tab"),
                    text = {
                        Text(
                            text = "Loyers MGA (${rentSchedules.size})",
                            fontSize = 12.sp,
                            fontWeight = if (selectedSectionTab == 4) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                )
            }
        }

        when (selectedSectionTab) {
            0 -> {
                if (myFavorites.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Favorite,
                            title = "Aucun favori enregistré",
                            description = "Appuyez sur le cœur sur un bien pour le retrouver ici.",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(myFavorites, key = { it.property.id }) { item ->
                        PropertyCard(
                            propertyDetails = item,
                            onClick = { viewModel.openPropertyDetail(item.property.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(item.property.id) }
                        )
                    }
                }
            }
            1 -> {

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mes critères de veille automatique",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showCreateAlertDialog = true },
                            shape = RoundedCornerShape(CornerRadius.md),
                            contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = 4.dp),
                            modifier = Modifier.height(ButtonHeight.compact).testTag("profile_create_alert_btn")
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(IconSize.xs))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nouvelle alerte", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (userAlerts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Notifications,
                            title = "Aucune alerte personnalisée",
                            description = "Créez une alerte pour recevoir des notifications dès qu'un bien correspondant à votre budget ou zone est publié.",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(userAlerts, key = { it.id }) { alert ->
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (alert.isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = if (alert.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(Spacing.md))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = alert.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = buildString {
                                            append(alert.city ?: "Madagascar")
                                            alert.propertyType?.let { append(" • ${it.label}") }
                                            alert.transactionType?.let { append(" • ${it.label}") }
                                            alert.maxPrice?.let { append(" • Max ${com.example.util.CurrencyFormatter.formatAriary(it)}") }
                                        },
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                androidx.compose.material3.Switch(
                                    checked = alert.isActive,
                                    onCheckedChange = { viewModel.toggleAlertActive(alert.id, it) },
                                    modifier = Modifier.padding(horizontal = Spacing.xs)
                                )

                                IconButton(onClick = { viewModel.deleteAlert(alert.id) }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Supprimer alerte",
                                        tint = DesignColors.Error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

            }
            2 -> {
                item {
                    if (notifications.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { viewModel.markAllNotificationsRead() }) {
                                Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text("Tout marquer comme lu", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (notifications.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.Notifications,
                            title = "Aucune alerte reçue",
                            description = "Vos mises à jour de statut, visites et messages apparaîtront ici.",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(notifications, key = { it.id }) { notif ->
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(
                                containerColor = if (!notif.isRead) DesignColors.PrimaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.markNotificationRead(notif.id) }
                        ) {
                            Row(modifier = Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (!notif.isRead) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = if (!notif.isRead) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(Spacing.md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = notif.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(text = notif.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                if (contracts.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.ReceiptLong,
                            title = "Aucun contrat associé",
                            description = "Vos baux de location et actes de vente officiels apparaîtront ici dès qu'un contrat sera établi.",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(contracts, key = { it.id }) { contract ->
                        val matchedProp = allProperties.find { it.property.id == contract.propertyId }?.property
                        ContractCard(
                            contract = contract,
                            propertyTitle = matchedProp?.title ?: "Bien #${contract.propertyId}",
                            onClick = { selectedContractForDetail = contract }
                        )
                    }
                }
            }
            4 -> {
                val filteredSchedules = rentSchedules.filter { sched ->
                    when (scheduleFilter) {
                        null -> true
                        RentScheduleStatus.DUE -> sched.status == RentScheduleStatus.DUE || sched.status == RentScheduleStatus.LATE
                        else -> sched.status == scheduleFilter
                    }
                }
                item {
                    PaymentsSummaryBanner(schedules = rentSchedules)
                }
                item {
                    RentScheduleStatusChips(
                        selectedFilter = scheduleFilter,
                        schedules = rentSchedules,
                        onSelect = { scheduleFilter = it }
                    )
                }
                if (filteredSchedules.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Default.AccountBalanceWallet,
                            title = "Aucune échéance en Ariary",
                            description = "Les loyers mensuels et acomptes liés à vos contrats actifs apparaîtront ici.",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(filteredSchedules, key = { it.id }) { schedule ->
                        val contract = contracts.find { it.id == schedule.contractId }
                        val property = allProperties.find { it.property.id == schedule.propertyId }?.property
                        val pendingTx = paymentTransactions.firstOrNull {
                            it.scheduleId == schedule.id && it.status == PaymentTransactionStatus.PENDING_CONFIRMATION
                        }
                        val receipt = paymentReceipts.firstOrNull { it.scheduleId == schedule.id }
                        val isClientPayer = contract?.let {
                            it.clientUserId == user.id || it.clientEmail.equals(user.email, ignoreCase = true)
                        } ?: (user.role == UserRole.USER)
                        RentScheduleCard(
                            schedule = schedule,
                            contract = contract,
                            property = property,
                            pendingTransaction = pendingTx,
                            receipt = receipt,
                            canDeclarePayment = isClientPayer,
                            canConfirmPayment = false,
                            onDeclarePaymentClick = { scheduleToPay = schedule },
                            onConfirmOrRejectClick = {},
                            onOpenReceiptClick = { receiptToView = it }
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(CornerRadius.lg),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(BorderWidth.hairline, DesignColors.Error.copy(alpha = 0.28f)),
                elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(Spacing.lg)) {
                    Text(
                        text = "Session & Déconnexion",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Met fin à la session JWT sécurisée sur cet appareil.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.md))
                    Button(
                        onClick = { viewModel.logout() },
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = ButtonDefaults.buttonColors(containerColor = DesignColors.Error),
                        modifier = Modifier.fillMaxWidth().height(ButtonHeight.standard).testTag("logout_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Déconnexion",
                            tint = Color.White,
                            modifier = Modifier.size(IconSize.md)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(
                            text = "Se déconnecter",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(Spacing.sm))
                    TextButton(
                        onClick = { showLegalDialog = true },
                        modifier = Modifier.fillMaxWidth().testTag("profile_legal_notice_btn")
                    ) {
                        Text(
                            text = "Confidentialité & CGU (Loi 2014-038)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showEditProfileDialog) {
        var editFirstName by remember { mutableStateOf(user.firstName) }
        var editLastName by remember { mutableStateOf(user.lastName) }
        var editPhone by remember { mutableStateOf(user.phone) }
        var editBio by remember { mutableStateOf(user.bio) }
        var editError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    text = "Modifier mon profil",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (editError != null) {
                        Text(editError!!, color = DesignColors.Error, fontSize = 12.sp)
                    }

                    Text("Prénom", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = editFirstName,
                        onValueChange = { editFirstName = it; editError = null },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_firstname")
                    )

                    Text("Nom", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = editLastName,
                        onValueChange = { editLastName = it; editError = null },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_lastname")
                    )

                    Text("Téléphone", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = editPhone,
                        onValueChange = { editPhone = it },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_phone")
                    )

                    Text("Bio / Présentation", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = editBio,
                        onValueChange = { editBio = it },
                        maxLines = 3,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_bio")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editFirstName.isBlank() || editLastName.isBlank()) {
                            editError = "Le prénom et le nom sont obligatoires."
                            return@Button
                        }
                        viewModel.updateUserProfile(editFirstName, editLastName, editPhone, editBio)
                        showEditProfileDialog = false
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("save_profile_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text("Enregistrer", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showPhotoUploadDialog) {
        var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri: Uri? ->
            selectedImageUri = uri
        }

        AlertDialog(
            onDismissRequest = { showPhotoUploadDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    text = "Photo de profil",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedImageUri != null) {
                            AsyncImage(
                                model = selectedImageUri,
                                contentDescription = "Prévisualisation",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (user.photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = user.photoUrl,
                                contentDescription = "Actuelle",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (photoUploadError != null) {
                        Text(photoUploadError!!, color = DesignColors.Error, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.fillMaxWidth().testTag("pick_device_photo_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(Spacing.xs))
                        Text(
                            text = if (selectedImageUri != null) "Changer d'image" else "Choisir une image depuis l'appareil",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (user.photoUrl.isNotBlank() && selectedImageUri == null) {
                        TextButton(
                            onClick = {
                                viewModel.removeProfilePhoto()
                                showPhotoUploadDialog = false
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = DesignColors.Error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(Spacing.xs))
                            Text("Supprimer ma photo actuelle", color = DesignColors.Error, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = selectedImageUri
                        if (uri != null) {
                            viewModel.uploadProfilePhoto(uri, context)
                            showPhotoUploadDialog = false
                        }
                    },
                    enabled = selectedImageUri != null && !isUploadingPhoto,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_upload_photo_btn")
                ) {
                    if (isUploadingPhoto) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Enregistrer la photo", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPhotoUploadDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    if (showCreateAlertDialog) {
        com.example.ui.components.CreateAlertDialog(
            initialCity = "",
            initialQuery = "",
            initialPropertyType = null,
            initialTransactionType = null,
            initialMaxPrice = null,
            onDismiss = { showCreateAlertDialog = false },
            onConfirm = { title, query, city, type, trans, maxPrice, minArea ->
                viewModel.createSearchAlert(title, query, city, type, trans, maxPrice, minArea)
                showCreateAlertDialog = false
            }
        )
    }

    if (openedPrivateIdentityDoc != null) {
        IdentitySecureDocumentViewerDialog(
            content = openedPrivateIdentityDoc!!,
            onDismiss = { viewModel.closePrivateIdentityDocumentPreview() }
        )
    }

    if (selectedContractForDetail != null) {
        val c = selectedContractForDetail!!
        val matchedProp = allProperties.find { it.property.id == c.propertyId }?.property
        val contractEvents by viewModel.getContractEvents(c.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val isClient = c.clientUserId == user.id || c.clientEmail.equals(user.email, ignoreCase = true)
        ContractDetailDialog(
            contract = c,
            propertyTitle = matchedProp?.title ?: "Bien #${c.propertyId}",
            contractEvents = contractEvents,
            canManageStatus = user.role != UserRole.USER,
            canConfirmAsClient = isClient && c.clientConfirmedAt == null,
            onConfirmAsClient = {
                viewModel.confirmContractAsClient(c.id)
                selectedContractForDetail = null
            },
            onOpenPayments = {
                selectedContractForDetail = null
                selectedSectionTab = 4
            },
            onStatusChange = { newStatus, reason ->
                viewModel.updateContractStatus(c.id, newStatus, reason)
                selectedContractForDetail = null
            },
            onDismiss = { selectedContractForDetail = null }
        )
    }

    if (scheduleToPay != null) {
        val target = scheduleToPay!!
        SubmitPaymentDialog(
            schedule = target,
            onConfirm = { amountMga, method, refCode, note ->
                viewModel.submitPaymentDeclaration(target.id, amountMga, method, refCode, note)
                scheduleToPay = null
            },
            onDismiss = { scheduleToPay = null }
        )
    }

    if (receiptToView != null) {
        PaymentReceiptDialog(
            receipt = receiptToView!!,
            onDismiss = { receiptToView = null }
        )
    }

    if (showLegalDialog) {
        com.example.ui.components.LegalNoticeDialog(onDismiss = { showLegalDialog = false })
    }

    if (showEmailVerificationDialog) {
        var otpCode by remember { mutableStateOf("") }
        var otpStatus by remember { mutableStateOf<String?>(null) }
        var otpSuccess by remember { mutableStateOf(false) }
        var otpBusy by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!otpBusy) showEmailVerificationDialog = false },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = {
                Text(
                    text = "Vérification de l'email",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Validez votre adresse ${user.email} grâce au code OTP envoyé par email ou SMS.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (otpStatus != null) {
                        Surface(
                            color = if (otpSuccess) DesignColors.SuccessContainer else DesignColors.ErrorContainer,
                            shape = RoundedCornerShape(CornerRadius.sm),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = otpStatus!!,
                                color = if (otpSuccess) DesignColors.Success else DesignColors.Error,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(Spacing.sm)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            otpBusy = true
                            viewModel.requestEmailVerification { ok, msg ->
                                otpBusy = false
                                otpSuccess = ok
                                otpStatus = msg
                            }
                        },
                        enabled = !otpBusy,
                        shape = RoundedCornerShape(CornerRadius.md),
                        modifier = Modifier.fillMaxWidth().testTag("send_email_otp_btn")
                    ) {
                        Text("Envoyer / Renvoyer le code OTP", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it; otpStatus = null },
                        label = { Text("Code OTP à 6 chiffres") },
                        singleLine = true,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("email_otp_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (otpCode.isBlank()) {
                            otpSuccess = false
                            otpStatus = "Veuillez saisir le code OTP reçu."
                            return@Button
                        }
                        otpBusy = true
                        viewModel.confirmEmailVerification(otpCode) { ok, msg ->
                            otpBusy = false
                            otpSuccess = ok
                            otpStatus = msg
                            if (ok) {
                                showEmailVerificationDialog = false
                            }
                        }
                    },
                    enabled = !otpBusy,
                    shape = RoundedCornerShape(CornerRadius.md),
                    modifier = Modifier.testTag("confirm_email_otp_btn")
                ) {
                    Text(if (otpBusy) "Validation..." else "Valider le code", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEmailVerificationDialog = false },
                    enabled = !otpBusy
                ) {
                    Text("Fermer")
                }
            }
        )
    }
}
