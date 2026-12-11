package com.richard.survival.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.richard.survival.data.SurvivalRepository
import com.richard.survival.data.ai.AiAssistantManager
import com.richard.survival.data.ai.AssistantChat
import com.richard.survival.data.ai.AssistantRag
import com.richard.survival.data.ai.ChatTurn
import com.richard.survival.data.ai.LlamaEngine
import com.richard.survival.data.knowledge.KnowledgeEntity
import com.richard.survival.data.preparedness.PreparednessItemEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun EmergencyScreen(
    records: List<KnowledgeEntity>,
    onOpenFirstAid: () -> Unit
) {
    val emergencyRecords = remember(records) {
        records.filter {
            it.category.equals("Emergency", ignoreCase = true) ||
                it.category.equals("Signaling", ignoreCase = true) ||
                it.priority == "CRITICAL"
        }
    }
    val prioritySteps = remember {
        listOf(
            "1. Assess Immediate Danger" to "Check for fire, structural collapse, downed power lines, traffic, or rising water before acting.",
            "2. Contact UK Emergency Services (999 / 112)" to "Call 999 or 112 for immediate danger. Use NHS 111 for urgent non-emergency medical advice.",
            "3. Stabilise Life Threats" to "Control severe bleeding with firm direct pressure, protect airways, and shelter from extreme cold or heat.",
            "4. Signal & Conserve Energy" to "Use 6 whistle blasts or 6 torch flashes per minute (1-minute pause) to signal UK Mountain Rescue."
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White)
                            }
                        }
                        Column {
                            Text(
                                "Immediate Danger? (UK: 999 / 112)",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "Prioritise scene safety and contact local emergency services.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Button(
                        onClick = onOpenFirstAid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.MedicalServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Open First Aid Guidance", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                "Priority Escalation Steps",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(prioritySteps) { (title, body) ->
            DarkInfoCard(title = title, body = body, badge = "PRIORITY · UK", badgeColor = MaterialTheme.colorScheme.error)
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "While waiting for emergency services",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "1. Keep the person calm and reassure them help is on the way.\n2. If trained, control any severe bleeding with firm direct pressure.\n3. Ensure the airway is clear; if unconscious and not breathing, begin CPR if you are trained.\n4. Keep the person warm with a blanket or clothing.\n5. Monitor breathing and pulse continuously.\n6. If the condition worsens (e.g., becomes unresponsive, stops breathing), call 999 again immediately.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (emergencyRecords.isNotEmpty()) {
            item {
                Text(
                    "Offline Emergency References",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(emergencyRecords, key = { it.id }) { record ->
                ExpandableKnowledgeCard(record = record, isSaved = false, onToggleSave = null)
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Text(
                    text = "Regional scope: Emergency numbers shown (999 / 112 / NHS 111) apply to the United Kingdom. Outside the UK, use your local official emergency number.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class ChatMessage(
    val id: Int,
    val isUser: Boolean,
    val text: String,
    val sources: List<String> = emptyList()
)

/** Matches a reasoning block; the tags may or may not carry a trailing '>'. */
private val THINK_BLOCK = Regex("\u003Cthink>?[\\s\\S]*?\u003C/think>?")

/** Removes Qwen reasoning blocks from streamed text. */
internal fun stripReasoning(raw: String): String {
    var text = raw.replace(THINK_BLOCK, "")
    val open = text.lastIndexOf("\u003Cthink")
    if (open >= 0 && text.indexOf("\u003C/think", open) < 0) text = text.substring(0, open)
    return text.trimStart()
}

@Composable
fun AssistantScreen(records: List<KnowledgeEntity>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var modelAvailable by remember { mutableStateOf(LlamaEngine.isModelAvailable(context)) }
    var aiStatus by remember {
        mutableStateOf(
            when {
                LlamaEngine.isLoaded() -> "Local AI: ACTIVE (ready)"
                modelAvailable -> "Local AI: model installed"
                else -> "Local AI: OFF – offline knowledge only"
            }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var nextId by remember { mutableStateOf(2) }
    var chatHistory by remember { mutableStateOf(listOf<ChatTurn>()) }
    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                id = 1,
                isUser = false,
                text = "Offline Survival Assistant ready (UK reviewed library). Ask about 999/111, water purification, shelter, fire, bleeding, burns, hypothermia, heatstroke, or distress signalling."
            )
        )
    }
    val quickPrompts = remember {
        listOf("Purify water", "Severe bleeding", "UK 999", "Hypothermia", "Distress signal")
    }
    val listState = rememberLazyListState()
    LaunchedEffect(messages.lastOrNull()?.text, messages.size) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }
    val importModel = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            aiStatus = "Local AI: importing model…"
            val imported = withContext(Dispatchers.IO) { LlamaEngine.importModel(context, uri) }
            if (imported == null) {
                aiStatus = "Local AI: import failed"
            } else {
                modelAvailable = true
                aiStatus = "Local AI: loading model…"
                val loaded = withContext(Dispatchers.Default) { LlamaEngine.load(context) }
                aiStatus = if (loaded) {
                    "Local AI: ACTIVE (${AiAssistantManager.deviceTier()} tier)"
                } else {
                    "Local AI: failed to load"
                }
            }
            busy = false
        }
    }

    fun updateMessage(id: Int, text: String, sources: List<String>? = null) {
        val index = messages.indexOfFirst { it.id == id }
        if (index >= 0) {
            val message = messages[index]
            messages[index] = message.copy(text = text, sources = sources ?: message.sources)
        }
    }

    fun sendQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || busy) return
        busy = true
        input = ""
        val grounding = AssistantRag.ground(trimmed, records)
        val turns = AssistantChat.build(chatHistory, grounding)
        messages.add(ChatMessage(id = nextId++, isUser = true, text = trimmed))
        val replyId = nextId++
        messages.add(
            ChatMessage(
                id = replyId,
                isUser = false,
                text = "…",
                sources = grounding.passages.map { it.source }.distinct(),
            )
        )
        scope.launch {
            val reply = StringBuilder()
            val channel = Channel<String>(Channel.UNLIMITED)
            val worker = launch(Dispatchers.Default) {
                try {
                    val ready = LlamaEngine.isLoaded() || LlamaEngine.load(context)
                    if (ready) {
                        LlamaEngine.generate(turns) { piece ->
                            channel.trySend(piece)
                            true
                        }
                    }
                } finally {
                    channel.close()
                }
            }
            for (piece in channel) {
                reply.append(piece)
                val shown = stripReasoning(reply.toString())
                if (shown.isNotEmpty()) {
                    aiStatus = if (grounding.passages.isEmpty()) {
                        "Local AI: ACTIVE (ungrounded)"
                    } else {
                        "Local AI: grounded in ${grounding.passages.size} guide(s)"
                    }
                    updateMessage(replyId, shown)
                }
            }
            worker.join()
            val shown = stripReasoning(reply.toString())
            val finalText = shown.ifEmpty { AiAssistantManager.answerOffline(trimmed, records) }
            val cited = Regex("\\[(\\d+)\\]").findAll(finalText)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..grounding.passages.size }
                .toSet()
            val finalSources = when {
                finalText.contains("No reviewed source matched", ignoreCase = true) -> emptyList()
                cited.isNotEmpty() -> cited.map { grounding.passages[it - 1].source }.distinct()
                else -> grounding.passages.map { it.source }.distinct()
            }
            updateMessage(replyId, finalText, finalSources)
            chatHistory = chatHistory + ChatTurn("user", trimmed) + ChatTurn("assistant", finalText)
            busy = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "Offline Retrieval · ${records.size} UK guides (${records.count { it.reviewStatus == "APPROVED" }} approved)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            color = if (modelAvailable) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, if (modelAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (modelAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Text(
                    text = aiStatus,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (modelAvailable) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!modelAvailable) {
                    TextButton(
                        onClick = { importModel.launch(arrayOf("*/*")) },
                        enabled = !busy
                    ) {
                        Text("Import model", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                FilterChip(
                    selected = false,
                    onClick = { sendQuery(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = false,
                        borderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        border = if (msg.isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            if (msg.sources.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Sources: ${msg.sources.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask offline survival guidance...") },
                singleLine = true,
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
            )
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                IconButton(onClick = {
                    if (busy) {
                        LlamaEngine.cancel()
                    } else {
                        sendQuery(input)
                    }
                }) {
                    Icon(
                        imageVector = if (busy) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                        contentDescription = if (busy) "Stop" else "Send",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun KnowledgeScreen(
    records: List<KnowledgeEntity>,
    allCategories: List<String>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var savedIds by remember { mutableStateOf(setOf<String>()) }

    val categories = remember(allCategories) {
        listOf("All") + allCategories
    }

    val filtered = remember(records, selectedCategory) {
        if (selectedCategory == "All") records
        else records.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Survival Guidance",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search offline guides (FTS)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { category ->
                    val isSelected = selectedCategory == category
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline
                        )
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                DarkInfoCard(
                    title = "No matching guides",
                    body = "Try clearing your search or selecting \"All\" categories.",
                    badge = "OFFLINE FTS",
                    badgeColor = MaterialTheme.colorScheme.tertiary
                )
            }
        } else {
            items(filtered, key = { it.id }) { record ->
                ExpandableKnowledgeCard(
                    record = record,
                    isSaved = record.id in savedIds,
                    onToggleSave = {
                        savedIds = if (record.id in savedIds) savedIds - record.id else savedIds + record.id
                    }
                )
            }
        }
    }
}

@Composable
fun FirstAidScreen(
    records: List<KnowledgeEntity>,
    onOpenEmergency: () -> Unit
) {
    val firstAidRecords = remember(records) {
        records.filter { it.category.equals("First Aid", ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "First Aid",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Reviewed offline first-aid procedures (UK). Tap any card to expand.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Surface(
                color = Color(0xFF331C1E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenEmergency)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFE05A5A))
                    Text(
                        text = "Unresponsive, not breathing, or severe bleeding? Call 999 / 112 immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
        }
        items(firstAidRecords, key = { it.id }) { record ->
            ExpandableKnowledgeCard(record = record, isSaved = false, onToggleSave = null)
        }
    }
}

@Composable
fun PreparednessScreen(
    items: List<PreparednessItemEntity>,
    onToggle: (String, Boolean) -> Unit
) {
    val readyCount = items.count { it.isChecked }
    val progress = if (items.isEmpty()) 0f else readyCount.toFloat() / items.size.toFloat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Preparedness",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Household Readiness",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$readyCount / ${items.size} ready",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
        items(items, key = { it.id }) { item ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(item.id, !item.isChecked) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (item.isChecked) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = if (item.isChecked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (item.isChecked) "Checked" else "Unchecked",
                        tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableKnowledgeCard(
    record: KnowledgeEntity,
    isSaved: Boolean,
    onToggleSave: (() -> Unit)?
) {
    var expanded by remember { mutableStateOf(false) }
    val priorityBg = when (record.priority) {
        "CRITICAL" -> Color(0xFF441A1D)
        "URGENT" -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val priorityFg = when (record.priority) {
        "CRITICAL" -> Color(0xFFFF8A8A)
        "URGENT" -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = record.category.uppercase(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        color = priorityBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = record.priority,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = priorityFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleSave != null) {
                        IconButton(onClick = onToggleSave, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = if (isSaved) "Remove bookmark" else "Bookmark",
                                tint = if (isSaved) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = record.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (expanded) record.content else record.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis
            )
            if (expanded) {
                if (record.warnings.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Warning: ${record.warnings}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (record.escalation.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "When to escalate: ${record.escalation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF8A8A)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val isApproved = record.reviewStatus == "APPROVED"
                val statusLabel = if (isApproved) "APPROVED" else "PENDING REVIEW · UNVERIFIED"
                val reviewDateLabel = record.reviewedAtEpochDay?.let { day ->
                    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply {
                        timeZone = TimeZone.getDefault()
                    }.format(Date(day * 86400000))
                } ?: "not reviewed"
                Text(
                    text = "${record.jurisdiction} · $statusLabel · v${record.version} · reviewed $reviewDateLabel · ${record.sourceTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isApproved) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                )
            }
        }
    }
}

@Composable
private fun DarkInfoCard(
    title: String,
    body: String,
    badge: String,
    badgeColor: Color
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
