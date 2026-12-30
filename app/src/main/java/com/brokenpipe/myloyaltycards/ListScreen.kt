package com.brokenpipe.myloyaltycards

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    cards: List<Card>,
    onOpen: (Card) -> Unit,
    onScan: () -> Unit,
    onSaveBackup: (Uri) -> Unit,
    onRestoreBackup: (Uri) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.list_title)) },
                actions = { BackupMenu(canSave = cards.isNotEmpty(), onSaveBackup, onRestoreBackup) },
            )
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            // Two columns on a phone, more on wider screens.
            columns = GridCells.Adaptive(minSize = 150.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = innerPadding.calculateTopPadding(),
                end = 12.dp,
                bottom = innerPadding.calculateBottomPadding() + 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (cards.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.list_empty),
                        modifier = Modifier.padding(vertical = 32.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            items(cards, key = { it.id }) { card -> CardTile(card, onClick = { onOpen(card) }) }
            item(key = "add") { AddTile(onScan) }
        }
    }
}

@Composable
private fun BackupMenu(canSave: Boolean, onSave: (Uri) -> Unit, onRestore: (Uri) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val pickTarget = rememberLauncherForActivityResult(CreateDocument("application/zip")) {
        if (it != null) onSave(it)
    }
    val pickSource = rememberLauncherForActivityResult(OpenDocument()) {
        if (it != null) onRestore(it)
    }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more))
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.save_backup)) },
            enabled = canSave,
            onClick = {
                open = false
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                pickTarget.launch("loyalty-cards-$date.zip")
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.restore_backup)) },
            onClick = {
                open = false
                // Any type: some storage apps don't recognise zip files.
                pickSource.launch(arrayOf("*/*"))
            },
        )
    }
}
