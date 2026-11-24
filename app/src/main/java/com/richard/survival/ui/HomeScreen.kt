package com.richard.survival.ui.screens

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.richard.survival.R
import com.richard.survival.data.HybridSearch
import com.richard.survival.data.SearchHit

/**
 * Search-first Home screen (works without the LLM).
 * Phase 1: keyword search over the vetted corpus.
 * Phase 2: hybrid retrieval (keyword + embeddings).
 * Phase 4: first-aid checklist buttons land here.
 */
@Composable
fun HomeScreen(
    onNavigateChat: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }

    LaunchedEffect(query) {
        val q = query.trim()
        hits = try {
            if (q.length >= 2) HybridSearch.search(q) else emptyList()
        } catch (t: Throwable) {
            Log.e("HomeScreen", "search failed", t)
            Toast.makeText(ctx, "Search failed, try again", Toast.LENGTH_SHORT).show()
            emptyList()
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hits.isEmpty()) {
                item(key = "empty") {
                    Text(stringResource(R.string.no_results), style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                items(hits.size, key = { "h${hits[it].id}" }) { idx ->
                    val h = hits[idx]
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(h.title, style = MaterialTheme.typography.titleSmall)
                            Text(SearchHit.sourceLabel(h.source, h.title), style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(h.body.take(200) + if (h.body.length > 200) "…" else "",
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        if (onNavigateChat != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onNavigateChat) { Text("Ask in chat") }
            }
        }
    }
}
