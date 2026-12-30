package com.brokenpipe.myloyaltycards

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import kotlinx.coroutines.launch

private val ScannedCodeSaver = listSaver<ScannedCode?, String>(
    save = { code -> if (code == null) emptyList() else listOf(code.content, code.format.name) },
    restore = { (content, format) -> ScannedCode(content, BarcodeFormat.valueOf(format)) },
)

@Composable
fun LoyaltyCardsApp(store: CardStore) {
    val cards by store.cards.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    var openCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var scanned by rememberSaveable(stateSaver = ScannedCodeSaver) { mutableStateOf<ScannedCode?>(null) }

    LaunchedEffect(store) { store.load() }

    BackHandler(enabled = scanning || openCardId != null) {
        scanning = false
        openCardId = null
    }

    Surface(Modifier.fillMaxSize()) {
        val loaded = cards ?: return@Surface
        val openCard = loaded.find { it.id == openCardId }
        when {
            scanning -> ScanScreen(
                onScanned = {
                    scanned = it
                    scanning = false
                },
                onBack = { scanning = false },
            )

            openCard != null -> CardScreen(
                card = openCard,
                onRename = { name -> scope.launch { store.rename(openCard.id, name) } },
                onDelete = {
                    openCardId = null
                    scope.launch { store.delete(openCard.id) }
                },
                onPicture = { uri ->
                    scope.launch {
                        if (!store.setPicture(openCard.id, uri)) {
                            Toast.makeText(context, R.string.picture_error, Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onRemovePicture = { scope.launch { store.removePicture(openCard.id) } },
                onBack = { openCardId = null },
            )

            else -> ListScreen(
                cards = loaded,
                onOpen = {
                    openCardId = it.id
                    scope.launch { store.recordUse(it.id) }
                },
                onScan = { scanning = true },
                onSaveBackup = { uri ->
                    scope.launch {
                        val saved = store.saveBackup(uri)
                        val message = if (saved) R.string.backup_saved else R.string.backup_error
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                },
                onRestoreBackup = { uri ->
                    scope.launch {
                        val added = store.restoreBackup(uri)
                        val message = if (added != null) {
                            resources.getString(R.string.cards_added, added)
                        } else {
                            resources.getString(R.string.restore_error)
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                },
            )
        }
    }

    scanned?.let { code ->
        NameDialog(
            title = stringResource(R.string.new_card),
            initialName = "",
            supportingText = displayText(code.content),
            onSave = { name ->
                scanned = null
                scope.launch { store.add(name, code) }
            },
            onDismiss = { scanned = null },
        )
    }
}
