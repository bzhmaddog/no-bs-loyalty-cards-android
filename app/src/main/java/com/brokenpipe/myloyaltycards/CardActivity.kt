package com.brokenpipe.myloyaltycards

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brokenpipe.myloyaltycards.ui.theme.NoBSLoyaltyCardsTheme
import kotlinx.coroutines.launch

/** Shows one card over the lock screen. View only: whoever holds the phone may not be its owner. */
class CardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LoyaltyCardsApplication
        val id = intent.getLongExtra(EXTRA_ID, -1)
        app.scope.launch { if (savedInstanceState == null) app.store.recordUse(id) else app.store.load() }
        setContent {
            NoBSLoyaltyCardsTheme {
                Surface(Modifier.fillMaxSize()) {
                    val cards by app.store.cards.collectAsStateWithLifecycle()
                    val loaded = cards ?: return@Surface
                    val card = loaded.find { it.id == id }
                    if (card != null) {
                        CardView(card, onBack = ::finish)
                    } else {
                        LaunchedEffect(Unit) { finish() }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Otherwise the card would still cover the lock screen when the phone is next woken.
        if (!isChangingConfigurations) finish()
    }

    companion object {
        private const val EXTRA_ID = "id"

        fun intent(context: Context, id: Long): Intent =
            Intent(context, CardActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
