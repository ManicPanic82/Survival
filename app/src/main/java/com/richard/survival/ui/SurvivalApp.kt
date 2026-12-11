package com.richard.survival.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import com.richard.survival.ui.screens.MapNavigationScreen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.richard.survival.data.SurvivalDatabase
import com.richard.survival.data.SurvivalRepository
import com.richard.survival.data.ai.AiAssistantManager
import com.richard.survival.ui.components.ToolkitCard
import com.richard.survival.ui.screens.AssistantScreen
import com.richard.survival.ui.screens.EmergencyScreen
import com.richard.survival.ui.screens.FirstAidScreen
import com.richard.survival.ui.screens.KnowledgeScreen
import com.richard.survival.ui.screens.PreparednessScreen
import kotlinx.coroutines.launch

@Composable
fun SurvivalApp() {
    val context = LocalContext.current
    val repository = remember(context) {
        val db = SurvivalDatabase.getInstance(context)
        SurvivalRepository(db.knowledgeDao(), db.preparednessDao())
    }
    val scope = rememberCoroutineScope()
    LaunchedEffect(repository, context) {
        repository.ensureSeeded()
    }

    val knowledgeRecords by repository.observeDisplayableKnowledge()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val approvedKnowledgeRecords by repository.observeApprovedOnlyKnowledge()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var knowledgeQuery by remember { mutableStateOf("") }
    var debouncedKnowledgeQuery by remember { mutableStateOf("") }
    LaunchedEffect(knowledgeQuery) {
        kotlinx.coroutines.delay(150)
        debouncedKnowledgeQuery = knowledgeQuery
    }
    val searchedKnowledgeRecords by remember(debouncedKnowledgeQuery, repository) {
        repository.searchDisplayableKnowledge(debouncedKnowledgeQuery)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val knowledgeCategories = remember(knowledgeRecords) {
        knowledgeRecords.map { it.category }.distinct().sorted()
    }
    val preparednessItems by repository.observePreparednessItems()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedDestination by remember { mutableStateOf(AppDestination.HOME) }
    val isOnline = rememberNetworkStatus()

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Column(
                modifier = Modifier
                    .background(Color(0xFF161A1E))
                    .navigationBarsPadding()
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, thickness = 1.dp)
                NavigationBar(
                    containerColor = Color(0xFF161A1E),
                    tonalElevation = 0.dp
                ) {
                    AppDestination.primary.forEach { destination ->
                        NavigationBarItem(
                            modifier = Modifier.testTag("nav_${destination.name}"),
                            selected = selectedDestination == destination,
                            onClick = { selectedDestination = destination },
                            icon = { DestinationIcon(destination) },
                            label = { Text(destination.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = Color(0xFF7D8590),
                                unselectedTextColor = Color(0xFF7D8590)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AppHeader(isOnline = isOnline)
            when (selectedDestination) {
                AppDestination.HOME -> HomeScreen(onNavigate = { selectedDestination = it })
                AppDestination.EMERGENCY -> EmergencyScreen(
                    records = approvedKnowledgeRecords,
                    onOpenFirstAid = { selectedDestination = AppDestination.FIRST_AID }
                )
                AppDestination.ASSISTANT -> AssistantScreen(records = approvedKnowledgeRecords)
                AppDestination.KNOWLEDGE -> KnowledgeScreen(
                    records = searchedKnowledgeRecords,
                    allCategories = knowledgeCategories,
                    searchQuery = knowledgeQuery,
                    onSearchQueryChange = { knowledgeQuery = it }
                )
                AppDestination.MAP_NAVIGATION -> MapNavigationScreen()
                AppDestination.CORPUS_SEARCH -> CorpusSearchScreen()
                AppDestination.FIRST_AID -> FirstAidScreen(
                    records = approvedKnowledgeRecords,
                    onOpenEmergency = { selectedDestination = AppDestination.EMERGENCY }
                )
                AppDestination.PREPAREDNESS -> PreparednessScreen(
                    items = preparednessItems,
                    onToggle = { id, checked ->
                        scope.launch { repository.togglePreparednessItem(id, checked) }
                    }
                )
            }
        }
    }
}

@Composable
private fun AppHeader(isOnline: Boolean) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SURVIVAL AI",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Prepared. Informed. Resilient.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val badgeContainer = if (isOnline) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.tertiaryContainer
            val badgeContent = if (isOnline) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onTertiaryContainer
            val dotColor = if (isOnline) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.tertiary

            Surface(
                color = badgeContainer,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
                modifier = Modifier.semantics {
                    contentDescription = if (isOnline) "Network available" else "Offline mode"
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = if (isOnline) "ONLINE" else "OFFLINE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeContent
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onNavigate: (AppDestination) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Your safety starts here.",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Practical guidance for emergencies, preparation and everyday resilience.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BentoMetricTile(
                    label = "Local AI",
                    value = "Ask AI",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    containerColor = Color(0xFF95AA25),
                    contentColor = Color(0xFF121518),
                    iconBgColor = Color(0xFF121518).copy(alpha = 0.14f),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppDestination.ASSISTANT) }
                )
                BentoMetricTile(
                    label = "Offline",
                    value = "Library",
                    icon = Icons.Default.Book,
                    containerColor = Color(0xFFA67815),
                    contentColor = Color.White,
                    iconBgColor = Color.Black.copy(alpha = 0.22f),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppDestination.KNOWLEDGE) }
                )
                BentoMetricTile(
                    label = "Emergency",
                    value = "SOS",
                    icon = Icons.Default.Warning,
                    containerColor = Color(0xFFC9252C),
                    contentColor = Color.White,
                    iconBgColor = Color.Black.copy(alpha = 0.22f),
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppDestination.EMERGENCY) }
                )
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Essentials",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        EssentialSquareTile(
                            title = "Emergency",
                            icon = Icons.Default.Warning,
                            iconTint = Color(0xFFE05A5A),
                            onClick = { onNavigate(AppDestination.EMERGENCY) }
                        )
                    }
                    item {
                        EssentialSquareTile(
                            title = "First Aid",
                            icon = Icons.Default.MedicalServices,
                            iconTint = Color(0xFFD49A2A),
                            onClick = { onNavigate(AppDestination.FIRST_AID) }
                        )
                    }
                    item {
                        EssentialSquareTile(
                            title = "Knowledge",
                            icon = Icons.Default.Book,
                            iconTint = Color(0xFF95AA25),
                            onClick = { onNavigate(AppDestination.KNOWLEDGE) }
                        )
                    }
                    item {
                        EssentialSquareTile(
                            title = "Checklists",
                            icon = Icons.Default.Checklist,
                            iconTint = Color(0xFF4A9AD4),
                            onClick = { onNavigate(AppDestination.PREPAREDNESS) }
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = "Your toolkit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        item {
            ToolkitCard(
                title = "AI Assistant",
                description = "Ask questions and explore guidance with local AI when available.",
                icon = {
                    Icon(
                        Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { onNavigate(AppDestination.ASSISTANT) }
            )
        }
        item {
            ToolkitCard(
                title = "Knowledge Library",
                description = "Find practical information designed to work offline.",
                icon = {
                    Icon(
                        Icons.Default.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                },
                iconContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                onClick = { onNavigate(AppDestination.KNOWLEDGE) }
            )
        }
        item {
            ToolkitCard(
                title = "First Aid",
                description = "A dedicated home for reviewed first-aid guidance.",
                icon = {
                    Icon(
                        Icons.Default.MedicalServices,
                        contentDescription = null,
                        tint = Color(0xFFE05A5A)
                    )
                },
                iconContainerColor = Color(0xFF331C1E),
                onClick = { onNavigate(AppDestination.FIRST_AID) }
            )
        }
        item {
            ToolkitCard(
                title = "Preparedness",
                description = "Build household plans, contacts and supply checklists.",
                icon = {
                    Icon(
                        Icons.Default.Checklist,
                        contentDescription = null,
                        tint = Color(0xFF4A9AD4)
                    )
                },
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                onClick = { onNavigate(AppDestination.PREPAREDNESS) }
            )
        }
        item {
            ToolkitCard(
                title = "Corpus Search",
                description = "Keyword and semantic search over the bundled survival corpus.",
                icon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                onClick = { onNavigate(AppDestination.CORPUS_SEARCH) }
            )
        }
        item {
            Text(
                "CORE GUIDANCE WILL REMAIN AVAILABLE WITHOUT AI.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 0.7.sp
            )
        }
    }
}

@Composable
private fun BentoMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconBgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(112.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = containerColor,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EssentialSquareTile(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(width = 88.dp, height = 88.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DestinationIcon(destination: AppDestination) {
    val image = when (destination) {
        AppDestination.HOME -> Icons.Default.Home
        AppDestination.EMERGENCY -> Icons.Default.Warning
        AppDestination.ASSISTANT -> Icons.AutoMirrored.Filled.Chat
        AppDestination.KNOWLEDGE -> Icons.Default.Book
        AppDestination.FIRST_AID -> Icons.Default.MedicalServices
        AppDestination.PREPAREDNESS -> Icons.Default.Checklist
        AppDestination.MAP_NAVIGATION -> Icons.Default.Home
        AppDestination.CORPUS_SEARCH -> Icons.Default.Search
    }
    Icon(imageVector = image, contentDescription = null)
}

@Composable
private fun rememberNetworkStatus(): Boolean {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(readNetworkStatus(context)) }

    DisposableEffect(context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = readNetworkStatus(context)
            }

            override fun onLost(network: Network) {
                isOnline = readNetworkStatus(context)
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                isOnline = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose {
            runCatching { manager.unregisterNetworkCallback(callback) }
        }
    }
    return isOnline
}

private fun readNetworkStatus(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}
