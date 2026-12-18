package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ChallengeProgress
import com.example.data.model.FriendActivityEntry
import com.example.data.model.FriendLinkDoc
import com.example.data.model.FriendRequestDoc
import com.example.data.model.FriendRequestStatus
import com.example.data.model.LevelSystem
import com.example.data.model.PeriodKeys
import com.example.data.model.PublicBirdProfile
import com.example.ui.components.BirdAvatarView
import com.example.ui.components.RarityBadge
import com.example.ui.theme.CrownGold
import com.example.ui.theme.CrownGoldContainer
import com.example.ui.theme.EmeraldDarkContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.ForestElevated
import com.example.ui.theme.ForestOutline
import com.example.ui.theme.ForestSurface
import com.example.ui.theme.MintOnContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSage
import com.example.ui.theme.TextWhite
import com.example.ui.viewmodel.LeaderboardScope
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val APP_INVITE_URL = "https://ais-pre-vjdjf6srj76elvci3z3qsw-1044140114537.europe-west2.run.app"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsLeaderboardScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicBirdProfile>>,
    friendsState: UiState<List<FriendLinkDoc>>,
    friendRequests: List<FriendRequestDoc>,
    friendActivities: List<FriendActivityEntry>,
    sharedChallenges: List<ChallengeProgress>,
    weeklyChampion: PublicBirdProfile?,
    monthlyChampion: PublicBirdProfile?,
    yearlyChampion: PublicBirdProfile?,
    onSendFriendRequest: (PublicBirdProfile) -> Unit,
    onAcceptFriendRequest: (String, String) -> Unit,
    onDeclineFriendRequest: (String) -> Unit,
    onRemoveFriend: (String, String) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    var scopeFilter by remember { mutableStateOf(LeaderboardScope.ALL_USERS) }
    var friendSearchQuery by remember { mutableStateOf("") }
    var selectedProfile by remember { mutableStateOf<PublicBirdProfile?>(null) }

    val allProfiles = (profilesState as? UiState.Success)?.data ?: emptyList()
    val friendLinks = (friendsState as? UiState.Success)?.data ?: emptyList()
    val friendUids = remember(friendLinks) { friendLinks.map { it.friendUid }.toSet() }
    val incomingRequests = remember(friendRequests, currentUserId) {
        friendRequests.filter { it.toUserId == currentUserId && it.status == FriendRequestStatus.PENDING }
    }
    val outgoingTargetUids = remember(friendRequests, currentUserId) {
        friendRequests.filter { it.fromUserId == currentUserId && it.status == FriendRequestStatus.PENDING }
            .map { it.toUserId }.toSet()
    }

    val rankLookup = remember(allProfiles) {
        allProfiles.mapIndexed { idx, p -> p.userId to (idx + 1) }.toMap()
    }

    val displayedProfiles = remember(allProfiles, friendUids, scopeFilter, currentUserId) {
        when (scopeFilter) {
            LeaderboardScope.ALL_USERS -> allProfiles
            LeaderboardScope.FRIENDS_ONLY -> allProfiles.filter {
                it.userId == currentUserId || friendUids.contains(it.userId)
            }
        }
    }

    val searchResults = remember(friendSearchQuery, allProfiles, currentUserId) {
        val q = friendSearchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allProfiles.filter {
            it.userId != currentUserId && it.usernameLower.contains(q)
        }.take(6)
    }

    val weekKey = remember { PeriodKeys.currentWeekKey() }
    val monthKey = remember { PeriodKeys.currentMonthKey() }
    val yearKey = remember { PeriodKeys.currentYearKey() }
    val activityFmt = remember { SimpleDateFormat("dd.MM · HH:mm", Locale.GERMANY) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Freunde & Bestenliste",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextWhite
                    )
                    Text(
                        text = "Anfragen, gemeinsame Herausforderungen & Aktivitäten",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSage
                    )
                }
            }

            // Freunde zu VogelKing einladen
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestSurface),
                    border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = CrownGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Freunde zu VogelKing einladen",
                                style = MaterialTheme.typography.titleSmall,
                                color = CrownGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Teile den Einladungslink mit deinen Freunden, damit ihr gemeinsam Vögel zählt und euch in der Bestenliste messt.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                        Surface(
                            color = ForestElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ForestOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = APP_INVITE_URL,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val text = "Entdecke Vögel mit mir in VogelKing! Hier kannst du die App öffnen:\n$APP_INVITE_URL"
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Einladung zu VogelKing")
                                        putExtra(Intent.EXTRA_TEXT, text)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "VogelKing teilen"))
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = ForestDeep
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("invite_share_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Link teilen", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("VogelKing Einladungslink", APP_INVITE_URL))
                                    Toast.makeText(context, "Einladungslink kopiert!", Toast.LENGTH_SHORT).show()
                                },
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("invite_copy_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kopieren", color = EmeraldPrimary)
                            }
                        }
                    }
                }
            }

            // Offene Freundschaftsanfragen
            if (incomingRequests.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Offene Freundschaftsanfragen (${incomingRequests.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = CrownGold
                            )
                            incomingRequests.forEach { req ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ForestElevated)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = req.fromUsername,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextWhite,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onDeclineFriendRequest(req.id) },
                                            border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Ablehnen", tint = ErrorCoral)
                                        }
                                        Button(
                                            onClick = { onAcceptFriendRequest(req.id, req.fromUsername) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldPrimary,
                                                contentColor = ForestDeep
                                            ),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = null)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Annehmen")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Gemeinsame Herausforderungen
            if (sharedChallenges.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        sharedChallenges.forEach { ch ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = ForestSurface),
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Flag, contentDescription = null, tint = EmeraldPrimary)
                                            Text(ch.title, style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                        }
                                        Text("+${ch.rewardXp} XP", style = MaterialTheme.typography.labelMedium, color = CrownGold)
                                    }
                                    Text(ch.description, style = MaterialTheme.typography.bodySmall, color = TextSage)
                                    LinearProgressIndicator(
                                        progress = { ch.fraction },
                                        color = EmeraldPrimary,
                                        trackColor = ForestElevated,
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50))
                                    )
                                    Text(
                                        text = "${ch.currentValue} / ${ch.targetValue} gemeinsame Sichtungen",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3 Perioden-Champions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PeriodChampionCard(
                        title = "Bester Zähler der Woche",
                        champion = weeklyChampion,
                        birdsCount = weeklyChampion?.activeWeekBirds(weekKey) ?: 0,
                        icon = Icons.Rounded.Today,
                        accent = EmeraldPrimary,
                        onClick = { weeklyChampion?.let { selectedProfile = it } }
                    )
                    PeriodChampionCard(
                        title = "Bester Zähler des Monats",
                        champion = monthlyChampion,
                        birdsCount = monthlyChampion?.activeMonthBirds(monthKey) ?: 0,
                        icon = Icons.Rounded.CalendarMonth,
                        accent = Color(0xFF38BDF8),
                        onClick = { monthlyChampion?.let { selectedProfile = it } }
                    )
                    PeriodChampionCard(
                        title = "Bester Zähler des Jahres",
                        champion = yearlyChampion,
                        birdsCount = yearlyChampion?.activeYearBirds(yearKey) ?: 0,
                        icon = Icons.Rounded.DateRange,
                        accent = CrownGold,
                        onClick = { yearlyChampion?.let { selectedProfile = it } }
                    )
                }
            }

            // Freunde suchen & Anfrage senden
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = ForestSurface),
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Freunde suchen & einladen",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextWhite
                            )
                        }

                        OutlinedTextField(
                            value = friendSearchQuery,
                            onValueChange = { friendSearchQuery = it },
                            placeholder = { Text("Benutzername eingeben...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = EmeraldPrimary)
                            },
                            trailingIcon = {
                                if (friendSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { friendSearchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Suche leeren", tint = TextSage)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldPrimary,
                                unfocusedBorderColor = ForestOutline,
                                focusedContainerColor = ForestDeep,
                                unfocusedContainerColor = ForestDeep,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("friend_search_input")
                        )

                        if (friendSearchQuery.trim().isNotEmpty() && searchResults.isEmpty()) {
                            Text(
                                text = "Kein passender Benutzer gefunden.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }

                        searchResults.forEach { candidate ->
                            val isFriend = friendUids.contains(candidate.userId)
                            val isPending = outgoingTargetUids.contains(candidate.userId)
                            val candLevel = LevelSystem.computeProgress(candidate.effectiveXp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ForestElevated)
                                    .clickable { selectedProfile = candidate }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    BirdAvatarView(
                                        avatarId = candidate.avatarId,
                                        avatarBase64 = candidate.avatarBase64,
                                        size = 38.dp
                                    )
                                    Column {
                                        Text(
                                            text = candidate.username,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Lv. ${candLevel.level} · ${candidate.totalBirds} Vögel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSage
                                        )
                                    }
                                }

                                when {
                                    isFriend -> {
                                        OutlinedButton(
                                            onClick = { onRemoveFriend(candidate.userId, candidate.username) },
                                            border = BorderStroke(1.dp, ForestOutline),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Befreundet", color = EmeraldPrimary)
                                        }
                                    }
                                    isPending -> {
                                        OutlinedButton(
                                            onClick = {},
                                            enabled = false,
                                            border = BorderStroke(1.dp, ForestOutline),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Angefragt", color = CrownGold)
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onSendFriendRequest(candidate) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = EmeraldPrimary,
                                                contentColor = ForestDeep
                                            ),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Anfragen")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Freundesaktivitäten ohne private Koordinaten
            if (friendActivities.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = ForestSurface),
                        border = BorderStroke(1.dp, ForestOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Aktivitäten deiner Freunde",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            friendActivities.take(6).forEach { act ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(ForestElevated)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    BirdAvatarView(
                                        avatarId = act.avatarId,
                                        avatarBase64 = act.avatarBase64,
                                        size = 34.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${act.username}: ${act.count}× ${act.speciesName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextWhite
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = activityFmt.format(Date(act.observedAtMillis)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSage
                                            )
                                            if (act.sharedLocationLabel != null) {
                                                Text(
                                                    text = "· ${act.sharedLocationLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldPrimary
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Fundort privat",
                                                    tint = TextMuted,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    RarityBadge(rarity = act.rarity, compact = true)
                                }
                            }
                        }
                    }
                }
            }

            // Filter-Umschalter: Gesamtliste vs. Nur Freunde
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bestenliste",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LeaderboardScope.entries.forEach { scope ->
                            FilterChip(
                                selected = scopeFilter == scope,
                                onClick = { scopeFilter = scope },
                                label = { Text(scope.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldDarkContainer,
                                    selectedLabelColor = MintOnContainer,
                                    containerColor = ForestSurface,
                                    labelColor = TextSage
                                )
                            )
                        }
                    }
                }
            }

            when (profilesState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = EmeraldPrimary)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = ErrorContainerDark,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = profilesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextWhite,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    item {
                        Surface(
                            color = ForestElevated,
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                            border = BorderStroke(1.dp, ForestOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSage,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    text = "Beobachter",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSage,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Vögel",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSage,
                                    modifier = Modifier.width(56.dp)
                                )
                                Text(
                                    text = "Punkte",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrownGold,
                                    modifier = Modifier.width(64.dp)
                                )
                            }
                        }
                    }

                    if (displayedProfiles.isEmpty()) {
                        item {
                            Surface(
                                color = ForestSurface,
                                shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                                border = BorderStroke(1.dp, ForestOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Group,
                                        contentDescription = null,
                                        tint = TextSage,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "Noch keine Freunde in der Liste. Sende oben eine Freundschaftsanfrage!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSage
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(displayedProfiles, key = { _, p -> p.userId }) { index, profile ->
                            val globalRank = rankLookup[profile.userId] ?: (index + 1)
                            val isMe = profile.userId == currentUserId
                            LeaderboardTableRow(
                                rank = globalRank,
                                profile = profile,
                                isCurrentUser = isMe,
                                isFriend = friendUids.contains(profile.userId),
                                onClick = { selectedProfile = profile }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedProfile?.let { profile ->
        val rank = rankLookup[profile.userId] ?: 0
        val isSelf = profile.userId == currentUserId
        val isFriend = friendUids.contains(profile.userId)
        val isPending = outgoingTargetUids.contains(profile.userId)
        FriendProfileSheet(
            profile = profile,
            globalRank = rank,
            isSelf = isSelf,
            isFriend = isFriend,
            isRequestPending = isPending,
            onSendFriendRequest = { onSendFriendRequest(profile) },
            onRemoveFriend = { onRemoveFriend(profile.userId, profile.username) },
            onDismiss = { selectedProfile = null }
        )
    }
}

@Composable
private fun PeriodChampionCard(
    title: String,
    champion: PublicBirdProfile?,
    birdsCount: Int,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = champion != null) { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ForestSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                    Text(
                        text = champion?.username ?: "Noch keine Sichtung",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (champion != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$birdsCount Vögel",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrownGold,
                        fontWeight = FontWeight.Bold
                    )
                    BirdAvatarView(
                        avatarId = champion.avatarId,
                        avatarBase64 = champion.avatarBase64,
                        size = 34.dp,
                        borderColor = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun LeaderboardTableRow(
    rank: Int,
    profile: PublicBirdProfile,
    isCurrentUser: Boolean,
    isFriend: Boolean,
    onClick: () -> Unit
) {
    val rankColor = when (rank) {
        1 -> CrownGold
        2 -> Color(0xFFE2E8F0)
        3 -> Color(0xFFD97706)
        else -> TextSage
    }
    val levelInfo = remember(profile.effectiveXp) { LevelSystem.computeProgress(profile.effectiveXp) }

    Surface(
        color = if (isCurrentUser) EmeraldDarkContainer.copy(alpha = 0.55f) else ForestSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrentUser) EmeraldPrimary.copy(alpha = 0.65f) else ForestOutline
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(34.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (rank <= 3) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Platz $rank",
                        tint = rankColor,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = "$rank.",
                        style = MaterialTheme.typography.titleSmall,
                        color = rankColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                BirdAvatarView(
                    avatarId = profile.avatarId,
                    avatarBase64 = profile.avatarBase64,
                    size = 36.dp,
                    borderColor = if (rank == 1) CrownGold else EmeraldPrimary
                )
                Column {
                    Text(
                        text = if (isCurrentUser) "${profile.username} (Du)" else profile.username,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Lv.${levelInfo.level} · ${levelInfo.title}")
                            if (isFriend && !isCurrentUser) append(" · Freund")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFriend && !isCurrentUser) EmeraldPrimary else TextSage,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = profile.totalBirds.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = TextWhite,
                modifier = Modifier.width(56.dp)
            )

            Text(
                text = profile.totalPoints.toString(),
                style = MaterialTheme.typography.titleSmall,
                color = CrownGold,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(64.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FriendProfileSheet(
    profile: PublicBirdProfile,
    globalRank: Int,
    isSelf: Boolean,
    isFriend: Boolean,
    isRequestPending: Boolean,
    onSendFriendRequest: () -> Unit,
    onRemoveFriend: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val levelInfo = remember(profile.effectiveXp) { LevelSystem.computeProgress(profile.effectiveXp) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ForestSurface,
        contentColor = TextWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BirdAvatarView(
                avatarId = profile.avatarId,
                avatarBase64 = profile.avatarBase64,
                size = 84.dp,
                borderColor = CrownGold
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = profile.username,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextWhite
                )
                Text(
                    text = "Level ${levelInfo.level} · ${levelInfo.title}",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = CrownGoldContainer,
                    border = BorderStroke(1.dp, CrownGold.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = CrownGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (globalRank > 0) "Rang #$globalRank · ${profile.totalPoints} Punkte" else "${profile.totalPoints} Punkte",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrownGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = ForestElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${profile.totalBirds}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrownGold
                        )
                        Text(
                            text = "Gezählte Vögel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                    }
                }

                Surface(
                    color = ForestElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ForestOutline),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${profile.totalSpecies}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = EmeraldPrimary
                        )
                        Text(
                            text = "Verschiedene Arten",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSage
                        )
                    }
                }
            }

            Surface(
                color = ForestElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ForestOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Entdeckungen nach Seltenheit",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextWhite
                    )
                    HorizontalDivider(color = ForestOutline)
                    (1..5).forEach { rarity ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RarityBadge(rarity = rarity, compact = false)
                            Text(
                                text = "${profile.speciesCountForRarity(rarity)} Arten · ${profile.birdsCountForRarity(rarity)} Vögel",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextWhite
                            )
                        }
                    }
                }
            }

            if (!isSelf) {
                when {
                    isFriend -> {
                        OutlinedButton(
                            onClick = onRemoveFriend,
                            border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.PersonRemove, contentDescription = null, tint = ErrorCoral)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Aus Freunden entfernen", color = ErrorCoral)
                        }
                    }
                    isRequestPending -> {
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            border = BorderStroke(1.dp, ForestOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text("Freundschaftsanfrage gesendet", color = CrownGold)
                        }
                    }
                    else -> {
                        Button(
                            onClick = onSendFriendRequest,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldPrimary,
                                contentColor = ForestDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Freundschaftsanfrage senden", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}
