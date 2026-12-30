package com.brokenpipe.myloyaltycards

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.launch

private val ROWS = listOf(R.id.row_1, R.id.row_2, R.id.row_3)
private val TILES = listOf(R.id.tile_1, R.id.tile_2, R.id.tile_3, R.id.tile_4, R.id.tile_5, R.id.tile_6)
private val COLUMNS = TILES.size / ROWS.size

val WIDGET_CARDS = TILES.size

/** The most used cards, for the home screen and the lock screen. */
class CardsWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as LoyaltyCardsApplication
        val result = goAsync()
        app.scope.launch {
            try {
                app.store.load()
                updateWidgets(app, mostUsed(app.store.cards.value.orEmpty(), WIDGET_CARDS))
            } finally {
                result.finish()
            }
        }
    }
}

fun updateWidgets(context: Context, cards: List<Card>) {
    // Null on devices without widgets.
    val manager: AppWidgetManager = AppWidgetManager.getInstance(context) ?: return
    val widget = ComponentName(context, CardsWidget::class.java)
    if (manager.getAppWidgetIds(widget).isNotEmpty()) manager.updateAppWidget(widget, widgetViews(context, cards))
}

/** Shows up to [WIDGET_CARDS] of [cards], in the given order. */
fun widgetViews(context: Context, cards: List<Card>): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.cards_widget)
    views.setViewVisibility(R.id.empty, if (cards.isEmpty()) View.VISIBLE else View.GONE)
    views.setOnClickPendingIntent(R.id.empty, open(context, 0, Intent(context, MainActivity::class.java)))
    ROWS.forEachIndexed { row, view ->
        views.setViewVisibility(view, if (cards.size > row * COLUMNS) View.VISIBLE else View.GONE)
    }
    TILES.forEachIndexed { index, view ->
        val card = cards.getOrNull(index)
        views.setViewVisibility(view, if (card != null) View.VISIBLE else View.INVISIBLE)
        if (card != null) {
            views.setImageViewBitmap(view, drawTile(context, card))
            views.setContentDescription(view, card.name)
            views.setOnClickPendingIntent(view, open(context, card.id.toInt(), CardActivity.intent(context, card.id)))
        }
    }
    return views
}

private fun open(context: Context, requestCode: Int, intent: Intent): PendingIntent =
    PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
