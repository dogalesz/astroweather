package com.astroweather.widget

import androidx.glance.appwidget.GlanceAppWidgetReceiver

class AstroWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = AstroWidget()
}
