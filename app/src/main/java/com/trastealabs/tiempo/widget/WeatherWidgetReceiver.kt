package com.trastealabs.tiempo.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()
}

/** Misma pantalla que [WeatherWidgetReceiver], pero con otra entrada en el selector: nace en 4×2 (grande). */
class WeatherWidgetLargeReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()
}

/** 025: la misma pantalla con su entrada en el selector, que nace en 4×3 y enseña los próximos días. */
class WeatherWidgetDaysReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()
}
