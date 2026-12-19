package com.mousa.mizani.glance

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mousa.mizani.MainActivity
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException

/** What the plan widget shows; a null amount means there is no plan yet. */
data class SalaryPlanWidgetData(val free: Double?, val daysLeft: Int, val overspent: Int)

/** Home-screen widget (C7): "Free until salary: 18.6 JOD", from the Salary Plan. */
class SalaryPlanWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = load(context)
        provideContent { Content(context, data) }
    }

    private suspend fun load(context: Context): SalaryPlanWidgetData = try {
        val entryPoint = EntryPointAccessors.fromApplication(context.applicationContext, GlanceWidgetEntryPoint::class.java)
        val plan = entryPoint.loadSalaryPlan()()
        SalaryPlanWidgetData(
            free = plan.summary.free.takeUnless { plan.summary.isEmpty },
            daysLeft = plan.daysLeft,
            overspent = plan.summary.overspentCount
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Plan widget could not load", e)
        SalaryPlanWidgetData(free = null, daysLeft = 0, overspent = 0)
    }

    @Composable
    private fun Content(context: Context, data: SalaryPlanWidgetData) {
        val free = data.free
        val amountColor = when {
            free == null -> TEXT_SECONDARY
            free < 0 -> NEGATIVE
            else -> POSITIVE
        }
        Column(
            modifier = GlanceModifier.fillMaxSize().background(SURFACE).cornerRadius(18.dp).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Text(context.getString(R.string.widget_plan_free_label), style = TextStyle(color = TEXT_SECONDARY, fontSize = 12.sp))
            Text(
                text = free?.let { CurrencyUtils.formatCurrency(it) } ?: context.getString(R.string.widget_plan_none),
                style = TextStyle(color = amountColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            )
            if (free != null) {
                Text(
                    context.resources.getQuantityString(R.plurals.widget_plan_days_left, data.daysLeft, data.daysLeft),
                    style = TextStyle(color = TEXT_PRIMARY, fontSize = 12.sp)
                )
                if (data.overspent > 0) {
                    Text(
                        context.resources.getQuantityString(R.plurals.widget_plan_overspent, data.overspent, data.overspent),
                        style = TextStyle(color = NEGATIVE, fontSize = 12.sp)
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "SalaryPlanWidget"
        val SURFACE = ColorProvider(Color(0xFF1E293B))
        val TEXT_PRIMARY = ColorProvider(Color(0xFFF8FAFC))
        val TEXT_SECONDARY = ColorProvider(Color(0xFF94A3B8))
        val POSITIVE = ColorProvider(Color(0xFF22C55E))
        val NEGATIVE = ColorProvider(Color(0xFFEF4444))
    }
}

class SalaryPlanWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SalaryPlanWidget()
}
