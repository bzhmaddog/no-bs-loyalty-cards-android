package com.brokenpipe.myloyaltycards

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.brokenpipe.myloyaltycards.ui.theme.NoBSLoyaltyCardsTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LoyaltyCardsApplication : Application() {
    val store by lazy { CardStore(this) }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            store.cards.filterNotNull()
                // A higher count alone changes nothing on the widget.
                .map { cards -> mostUsed(cards, WIDGET_CARDS).map { it.copy(uses = 0) } }
                .distinctUntilChanged()
                .collect { updateWidgets(this@LoyaltyCardsApplication, it) }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = (application as LoyaltyCardsApplication).store
        setContent {
            NoBSLoyaltyCardsTheme {
                LoyaltyCardsApp(store)
            }
        }
    }
}
