package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.ConversationWithDetails
import com.example.data.model.Message
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import com.example.ui.components.AvatarWithBadge
import com.example.ui.components.EmptyStateView
import com.example.ui.components.VisitRequestDialog
import com.example.ui.components.madaChipBorder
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
import com.example.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()

    var messageInput by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var filterOnlyUnread by remember { mutableStateOf(false) }
    var conversationToDeleteId by remember { mutableStateOf<Long?>(null) }
    var messageToEdit by remember { mutableStateOf<Message?>(null) }
    var messageToDelete by remember { mutableStateOf<Message?>(null) }
    var showVisitRequestFromChat by remember { mutableStateOf(false) }

    val activeConv = conversations.firstOrNull { it.conversation.id == activeConversationId }
    val listState = rememberLazyListState()

    // Auto-scroll en bas de discussion dès l'arrivée d'un message
    LaunchedEffect(activeMessages.size) {
        if (activeMessages.isNotEmpty()) {
            listState.animateScrollToItem(activeMessages.size - 1)
        }
    }

    if (activeConversationId != null && activeConv != null) {
        BackHandler {
            viewModel.closeConversation()
        }

        // Vue détaillée de la conversation instantanée
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Barre supérieure du chat
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = Elevation.low,
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarWithBadge(
                                photoUrl = activeConv.otherUser.photoUrl,
                                fullName = activeConv.otherUser.fullName,
                                isVerified = activeConv.otherUser.emailVerified,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = activeConv.otherUser.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.xs))
                                    Surface(
                                        color = when (activeConv.otherUser.role) {
                                            UserRole.OWNER -> DesignColors.PrimaryContainer
                                            UserRole.AGENT -> DesignColors.SecondaryContainer
                                            UserRole.ADMIN -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(CornerRadius.pill)
                                    ) {
                                        Text(
                                            text = when (activeConv.otherUser.role) {
                                                UserRole.OWNER -> "Propriétaire"
                                                UserRole.AGENT -> "Agent immobilier"
                                                UserRole.ADMIN -> "Administrateur"
                                                else -> "Client"
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = when (activeConv.otherUser.role) {
                                                UserRole.OWNER -> MaterialTheme.colorScheme.primary
                                                UserRole.AGENT -> DesignColors.Secondary
                                                UserRole.ADMIN -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "En ligne • Répond généralement rapidement",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DesignColors.Success,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { viewModel.closeConversation() },
                            modifier = Modifier.testTag("chat_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { conversationToDeleteId = activeConv.conversation.id },
                            modifier = Modifier.testTag("delete_conversation_btn")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Supprimer la conversation",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }

            // Bandeau contextuel du bien immobilier concerné + actions rapides
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.openPropertyDetail(activeConv.property.id) }
                    .testTag("chat_property_banner")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val propertyPhoto = activeConv.propertyImageUrl
                        val imageRequest = remember(propertyPhoto) {
                            ImageRequest.Builder(context)
                                .data(propertyPhoto)
                                .crossfade(true)
                                .error(R.drawable.hero_real_estate)
                                .build()
                        }
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = activeConv.property.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(CornerRadius.sm))
                        )

                        Spacer(modifier = Modifier.width(Spacing.sm))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = if (activeConv.property.transactionType == TransactionType.RENT) DesignColors.PrimaryLight else DesignColors.Secondary,
                                    shape = RoundedCornerShape(CornerRadius.xs)
                                ) {
                                    Text(
                                        text = activeConv.property.transactionType.label.uppercase(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text(
                                    text = activeConv.property.formattedPrice,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = activeConv.property.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(11.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "${activeConv.property.district}, ${activeConv.property.city}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(Spacing.xs))

                        Icon(
                            Icons.Default.OpenInNew,
                            contentDescription = "Voir le logement",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        val isManagerOfProp = activeConv.property.ownerId == currentUserId ||
                            activeConv.property.managedByAgentId == currentUserId
                        if (!isManagerOfProp) {
                            AssistChip(
                                onClick = { showVisitRequestFromChat = true },
                                shape = RoundedCornerShape(CornerRadius.pill),
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        modifier = Modifier.size(IconSize.sm)
                                    )
                                },
                                label = { Text("Demander une visite", fontSize = 11.sp) },
                                modifier = Modifier.testTag("chat_request_visit_chip")
                            )
                        }
                        AssistChip(
                            onClick = { viewModel.openPropertyDetail(activeConv.property.id) },
                            shape = RoundedCornerShape(CornerRadius.pill),
                            leadingIcon = {
                                Icon(
                                    Icons.Default.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(IconSize.sm)
                                )
                            },
                            label = { Text("Voir fiche bien", fontSize = 11.sp) },
                            modifier = Modifier.testTag("chat_open_property_chip")
                        )
                    }
                }
            }

            if (showVisitRequestFromChat) {
                VisitRequestDialog(
                    propertyTitle = activeConv.property.title,
                    onConfirm = { date, time, msg ->
                        viewModel.requestVisit(activeConv.property.id, date, time, msg)
                        showVisitRequestFromChat = false
                    },
                    onDismiss = { showVisitRequestFromChat = false }
                )
            }

            // Historique des bulles de messages
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.md),
                contentPadding = PaddingValues(vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                if (activeMessages.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = Spacing.xl),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Début de votre échange instantané",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(Spacing.xs))
                                Text(
                                    text = "Envoyez votre message ci-dessous pour contacter le propriétaire.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                items(activeMessages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUserId
                    InstantMessageBubble(
                        message = msg,
                        isMe = isMe,
                        onEdit = { messageToEdit = it },
                        onDelete = { messageToDelete = it }
                    )
                }
            }

            // Suggestions de messages instantanés en 1 clic
            val suggestions = listOf(
                "Bonjour, le bien est-il toujours disponible ?",
                "Je souhaite organiser une visite.",
                "Quelles sont les conditions de location ?",
                "Les charges sont-elles comprises ?"
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(suggestions) { text ->
                    AssistChip(
                        onClick = {
                            viewModel.sendMessage(text)
                        },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        label = { Text(text, fontSize = 11.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            labelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                    )
                }
            }

            // Barre de saisie de message
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = Elevation.medium,
                border = BorderStroke(BorderWidth.hairline, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = { Text("Écrivez votre message...", fontSize = 13.sp) },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                        ),
                        maxLines = 4,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )

                    Spacer(modifier = Modifier.width(Spacing.xs))

                    Surface(
                        shape = CircleShape,
                        color = if (messageInput.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(ButtonHeight.standard)
                    ) {
                        IconButton(
                            onClick = {
                                if (messageInput.isNotBlank()) {
                                    viewModel.sendMessage(messageInput)
                                    messageInput = ""
                                }
                            },
                            enabled = messageInput.isNotBlank(),
                            modifier = Modifier.testTag("send_message_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Envoyer",
                                tint = if (messageInput.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(IconSize.md)
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Vue d'ensemble de la liste des conversations
        val filteredConversations = conversations.filter { conv ->
            val matchesQuery = searchQuery.isBlank() ||
                conv.otherUser.fullName.contains(searchQuery, ignoreCase = true) ||
                conv.property.title.contains(searchQuery, ignoreCase = true) ||
                conv.property.city.contains(searchQuery, ignoreCase = true)

            val matchesUnread = !filterOnlyUnread || conv.unreadCount > 0
            matchesQuery && matchesUnread
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                Text(
                    text = "Messagerie instantanée",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(Spacing.xxs))
                Text(
                    text = "Discutez en direct avec les propriétaires, agents et clients intéressés.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Spacing.md))

                // Barre de recherche de conversation
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Rechercher par contact, titre ou ville...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(IconSize.md))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer", modifier = Modifier.size(IconSize.sm))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(CornerRadius.lg),
                    colors = madaOutlinedTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_conversations_input")
                )

                Spacer(modifier = Modifier.height(Spacing.xs))

                // Filtres de discussions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !filterOnlyUnread,
                        onClick = { filterOnlyUnread = false },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(!filterOnlyUnread),
                        label = { Text("Toutes (${conversations.size})", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )

                    val unreadTotal = conversations.count { it.unreadCount > 0 }
                    FilterChip(
                        selected = filterOnlyUnread,
                        onClick = { filterOnlyUnread = true },
                        shape = RoundedCornerShape(CornerRadius.pill),
                        border = madaChipBorder(filterOnlyUnread),
                        label = { Text("Non lues ($unreadTotal)", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            if (filteredConversations.isEmpty()) {
                if (conversations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(Spacing.xl),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Chat,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(Spacing.md))
                            Text(
                                text = "Aucune discussion active",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(Spacing.xs))
                            Text(
                                text = "Contactez directement un propriétaire ou agent depuis une fiche logement pour échanger en direct.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = Spacing.md)
                            )
                            Spacer(modifier = Modifier.height(Spacing.lg))
                            Button(
                                onClick = { viewModel.navigateToTab(AppTab.HOME) },
                                shape = RoundedCornerShape(CornerRadius.md),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("explore_properties_from_chat_btn")
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(Spacing.xs))
                                Text("Découvrir les logements", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    EmptyStateView(
                        icon = Icons.Default.Search,
                        title = "Aucune discussion trouvée",
                        description = "Aucune conversation ne correspond à vos critères de recherche.",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("conversations_list")
                ) {
                    items(filteredConversations, key = { it.conversation.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(CornerRadius.lg),
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.unreadCount > 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                BorderWidth.hairline,
                                if (item.unreadCount > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = Elevation.none),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.openConversation(item.conversation.id) }
                                .testTag("conversation_item_${item.conversation.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(Spacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarWithBadge(
                                    photoUrl = item.otherUser.photoUrl,
                                    fullName = item.otherUser.fullName,
                                    isVerified = item.otherUser.emailVerified,
                                    size = 50.dp
                                )

                                Spacer(modifier = Modifier.width(Spacing.md))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = item.otherUser.fullName,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.width(Spacing.xs))
                                            Surface(
                                                color = when (item.otherUser.role) {
                                                    UserRole.OWNER -> DesignColors.PrimaryContainer
                                                    UserRole.AGENT -> DesignColors.SecondaryContainer
                                                    UserRole.ADMIN -> MaterialTheme.colorScheme.errorContainer
                                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                shape = RoundedCornerShape(CornerRadius.pill)
                                            ) {
                                                Text(
                                                    text = when (item.otherUser.role) {
                                                        UserRole.OWNER -> "Bailleur"
                                                        UserRole.AGENT -> "Agent"
                                                        UserRole.ADMIN -> "Admin"
                                                        else -> "Client"
                                                    },
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = when (item.otherUser.role) {
                                                        UserRole.OWNER -> MaterialTheme.colorScheme.primary
                                                        UserRole.AGENT -> DesignColors.Secondary
                                                        UserRole.ADMIN -> MaterialTheme.colorScheme.error
                                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        val formattedDate = item.lastMessage?.let { formatConversationDate(it.createdAt) } ?: formatConversationDate(item.conversation.updatedAt)
                                        Text(
                                            text = formattedDate,
                                            fontSize = 11.sp,
                                            color = if (item.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (item.unreadCount > 0) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Text(
                                        text = "${item.property.title} • ${item.property.city}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val lastText = item.lastMessage?.content ?: "Commencez à échanger..."
                                        Text(
                                            text = lastText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (item.unreadCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (item.unreadCount > 0) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        if (item.unreadCount > 0) {
                                            Spacer(modifier = Modifier.width(Spacing.xs))
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${item.unreadCount}",
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(Spacing.xs))

                                IconButton(
                                    onClick = { conversationToDeleteId = item.conversation.id },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Supprimer",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Boîte de dialogue de confirmation de suppression de conversation
    if (conversationToDeleteId != null) {
        AlertDialog(
            onDismissRequest = { conversationToDeleteId = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            title = { Text("Supprimer la conversation ?", fontWeight = FontWeight.Bold) },
            text = { Text("Tous les messages échangés avec ce contact seront définitivement supprimés.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = conversationToDeleteId
                        if (id != null) {
                            viewModel.deleteConversation(id)
                        }
                        conversationToDeleteId = null
                    }
                ) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationToDeleteId = null }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Boîte de dialogue de confirmation avant suppression d'un message
    messageToDelete?.let { msg ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Supprimer le message ?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Voulez-vous vraiment supprimer ce message ? Cette action est irréversible.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = msg.id
                        messageToDelete = null
                        viewModel.deleteMessage(id)
                    },
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_message_btn")
                ) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { messageToDelete = null },
                    modifier = Modifier.testTag("cancel_delete_message_btn")
                ) {
                    Text("Annuler")
                }
            }
        )
    }

    // Boîte de dialogue de modification d'un message
    messageToEdit?.let { msg ->
        var editedContent by remember(msg.id) { mutableStateOf(msg.content) }

        AlertDialog(
            onDismissRequest = { messageToEdit = null },
            shape = RoundedCornerShape(CornerRadius.xl),
            icon = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Modifier le message",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Modifiez votre message ci-dessous :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    OutlinedTextField(
                        value = editedContent,
                        onValueChange = { editedContent = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_message_input_field"),
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(CornerRadius.md),
                        colors = madaOutlinedTextFieldColors(),
                        placeholder = { Text("Votre message...") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = msg.id
                        val newText = editedContent.trim()
                        messageToEdit = null
                        viewModel.editMessage(id, newText)
                    },
                    enabled = editedContent.isNotBlank() && editedContent.trim() != msg.content,
                    shape = RoundedCornerShape(CornerRadius.md),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("save_edit_message_btn")
                ) {
                    Text("Enregistrer")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { messageToEdit = null },
                    modifier = Modifier.testTag("cancel_edit_message_btn")
                ) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun InstantMessageBubble(
    message: Message,
    isMe: Boolean,
    onEdit: (Message) -> Unit,
    onDelete: (Message) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMe) 16.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 16.dp
            ),
            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Column(modifier = Modifier.padding(start = Spacing.md, end = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = message.content,
                        color = if (isMe) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = if (isMe) 4.dp else 0.dp)
                    )

                    // Menu d'actions réservé exclusivement à l'expéditeur du message
                    if (isMe) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier
                                    .size(24.dp)
                                    .testTag("message_actions_btn_${message.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Options du message",
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.width(Spacing.xs))
                                            Text("Modifier", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onEdit(message)
                                    },
                                    modifier = Modifier.testTag("edit_message_option_${message.id}")
                                )
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                            Spacer(modifier = Modifier.width(Spacing.xs))
                                            Text(
                                                "Supprimer",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDelete(message)
                                    },
                                    modifier = Modifier.testTag("delete_message_option_${message.id}")
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (message.isEdited) {
                        Text(
                            text = "(modifié)",
                            fontSize = 10.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = if (isMe) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }

                    Text(
                        text = formatMessageTime(message.createdAt),
                        fontSize = 10.sp,
                        color = if (isMe) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    )

                    if (isMe) {
                        Icon(
                            imageVector = if (message.isRead) Icons.Default.DoneAll else Icons.Default.Check,
                            contentDescription = if (message.isRead) "Lu" else "Envoyé",
                            tint = if (message.isRead) Color.White else Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatMessageTime(timestamp: Long): String {
    val messageCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val nowCal = Calendar.getInstance()

    return if (messageCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        messageCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    ) {
        SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(timestamp))
    } else if (messageCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        messageCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) - 1
    ) {
        "Hier " + SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(timestamp))
    } else {
        SimpleDateFormat("dd MMM HH:mm", Locale.FRANCE).format(Date(timestamp))
    }
}

private fun formatConversationDate(timestamp: Long): String {
    val messageCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val nowCal = Calendar.getInstance()

    return if (messageCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        messageCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    ) {
        SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(timestamp))
    } else if (messageCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
        messageCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR) - 1
    ) {
        "Hier"
    } else {
        SimpleDateFormat("dd/MM", Locale.FRANCE).format(Date(timestamp))
    }
}
