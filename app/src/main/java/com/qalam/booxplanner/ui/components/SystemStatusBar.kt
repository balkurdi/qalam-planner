package com.qalam.booxplanner.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qalam.booxplanner.date.HijriCalendar
import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.ui.theme.BooxColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Crisp E-Ink top status strip showing Live Date (Gregorian + Hijri), Live Clock (updates once
 * per minute via ACTION_TIME_TICK with zero E-Ink flicker), and Live Battery % + charging indicator.
 */
@Composable
fun TopSystemStatusRow(
    hijriOffsetDays: Int,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var nowTime by remember { mutableStateOf(LocalTime.now()) }
    var todayDate by remember { mutableStateOf(LocalDate.now()) }
    var batteryPct by remember { mutableIntStateOf(readBatteryPercent(context)) }
    var isCharging by remember { mutableStateOf(readBatteryCharging(context)) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_TIME_TICK,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED,
                    Intent.ACTION_DATE_CHANGED -> {
                        nowTime = LocalTime.now()
                        todayDate = LocalDate.now()
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                        if (level >= 0 && scale > 0) {
                            batteryPct = ((level * 100) / scale).coerceIn(0, 100)
                        }
                        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                            status == BatteryManager.BATTERY_STATUS_FULL
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        context.registerReceiver(receiver, filter)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val timeFormatted = remember(nowTime, lang) {
        val pattern = if (lang == AppLanguage.AR) "hh:mm a" else "hh:mm a"
        val loc = if (lang == AppLanguage.AR) Locale("ar", "JO") else Locale.US
        nowTime.format(DateTimeFormatter.ofPattern(pattern, loc))
    }

    val dateFormatted = remember(todayDate, hijriOffsetDays, lang) {
        "${HijriCalendar.formatGregorianFull(todayDate, lang)}  •  ${HijriCalendar.formatHijriFull(todayDate, hijriOffsetDays, lang)}"
    }

    val batteryColor = when {
        isCharging -> BooxColors.Forest
        batteryPct <= 15 -> BooxColors.Crimson
        else -> BooxColors.InkBlack
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BooxColors.SubtleTint)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Date (Gregorian + Hijri)
        Text(
            text = "📅 $dateFormatted",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = BooxColors.Navy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        // Clock & Battery badges
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "🕒 $timeFormatted",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = BooxColors.InkBlack,
                modifier = Modifier
                    .background(BooxColors.PaperWhite, RoundedCornerShape(4.dp))
                    .border(1.dp, BooxColors.SlateBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = if (isCharging) "⚡ $batteryPct%" else "🔋 $batteryPct%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = batteryColor,
                modifier = Modifier
                    .background(BooxColors.PaperWhite, RoundedCornerShape(4.dp))
                    .border(1.dp, batteryColor, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    if (cap in 0..100) return cap
    val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    return if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 100
}

private fun readBatteryCharging(context: Context): Boolean {
    val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
}
