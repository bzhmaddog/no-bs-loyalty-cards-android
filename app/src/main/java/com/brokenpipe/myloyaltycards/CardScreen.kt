package com.brokenpipe.myloyaltycards

import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun CardScreen(
    card: Card,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onPicture: (Uri) -> Unit,
    onRemovePicture: () -> Unit,
    onBack: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    val pickPicture = rememberLauncherForActivityResult(PickVisualMedia()) {
        if (it != null) onPicture(it)
    }

    CardView(card, onBack) {
        IconButton(onClick = { menuOpen = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename)) },
                onClick = {
                    menuOpen = false
                    renaming = true
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.change_picture)) },
                onClick = {
                    menuOpen = false
                    pickPicture.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                },
            )
            if (card.picture != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.remove_picture)) },
                    onClick = {
                        menuOpen = false
                        onRemovePicture()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete)) },
                onClick = {
                    menuOpen = false
                    deleting = true
                },
            )
        }
    }

    if (renaming) {
        NameDialog(
            title = stringResource(R.string.rename),
            initialName = card.name,
            onSave = {
                renaming = false
                onRename(it)
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.delete_title, card.name)) },
            text = { Text(stringResource(R.string.delete_message)) },
            confirmButton = {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** The card itself: its code, ready to be scanned. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardView(card: Card, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    BrightAndAwake()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(card.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onBack) },
                actions = actions,
            )
        },
    ) { innerPadding ->
        // Always black on white, also in dark theme: scanners need the contrast.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.White),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Code(card.code, Modifier.weight(1f, fill = false))
            SelectionContainer {
                Text(
                    text = displayText(card.code.content),
                    modifier = Modifier.padding(16.dp),
                    color = Color.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    // Also in right-to-left languages, or groups of digits would swap places.
                    style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr),
                )
            }
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
    }
}

@Composable
private fun Code(code: ScannedCode, modifier: Modifier = Modifier) {
    val matrix = remember(code) { encode(code) }
    val linear = matrix.height == 1
    val quietZone = if (linear) 10 else 4
    val description = stringResource(R.string.code_description)

    BoxWithConstraints(modifier.fillMaxWidth(), Alignment.Center) {
        val density = LocalDensity.current
        val columns = matrix.width + 2 * quietZone
        val rows = matrix.height + 2 * quietZone
        // Whole pixels per module keep every bar exactly as wide as it should be.
        val module = with(density) {
            val fit = constraints.maxWidth / columns
            if (linear) fit else minOf(fit, constraints.maxHeight / rows, 360.dp.roundToPx() / columns)
        }.coerceAtLeast(1)
        val width = with(density) { (matrix.width * module).toDp() }
        val height = if (linear) minOf(180.dp, maxHeight) else with(density) { (matrix.height * module).toDp() }

        Canvas(Modifier.size(width, height).semantics { contentDescription = description }) {
            val cell = module.toFloat()
            val cellHeight = if (linear) size.height else cell
            for (y in 0 until matrix.height) {
                var x = 0
                while (x < matrix.width) {
                    val start = x
                    while (x < matrix.width && matrix[x, y]) x++
                    if (x > start) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset(start * cell, y * cellHeight),
                            size = Size((x - start) * cell, cellHeight),
                        )
                    } else {
                        x++
                    }
                }
            }
        }
    }
}

/** Full brightness and no screen timeout for as long as this is shown. */
@Composable
private fun BrightAndAwake() {
    val window = LocalActivity.current?.window
    DisposableEffect(window) {
        fun setBrightness(value: Float) {
            window?.attributes = window?.attributes?.apply { screenBrightness = value }
        }
        setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
