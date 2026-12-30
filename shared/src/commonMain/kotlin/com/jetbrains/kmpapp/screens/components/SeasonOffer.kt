package com.jetbrains.kmpapp.screens.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SeasonOffer(
    newYear: Boolean,
    onLater: () -> Unit,
    onEnable: () -> Unit,
    onSnowOnly: (() -> Unit)?,
    onSkip: () -> Unit
) {
    DialogCard(onLater) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            SeasonPostcard(newYear)
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                Spacer(Modifier.height(18.dp))
                Text(if (newYear) "Новогодняя тема" else "Тыквы на парах?",
                    Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val description = if (newYear) {
                    val snow = when {
                        onSnowOnly != null -> "Можно оставить свои цвета и включить только снежинки."
                        !LocalAppMotion.current.effectsAllowed -> "Пока анимации на паузе, снежинок не будет."
                        else -> "Снежинки у тебя уже включены."
                    }
                    "Примерим праздничные цвета? 12 января вернём прежнюю тему. $snow"
                } else {
                    "До 3 ноября можно включить тему Хэллоуина. Потом вернётся прежнее оформление."
                }
                Text(description,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(18.dp))
                Button(onClick = onEnable, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Включить тему")
                }
                if (onSnowOnly != null) {
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = onSnowOnly, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text("Только снежинки")
                    }
                }
                TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Позже")
                }
            }
            TextButton(onClick = onSkip) {
                Text("Не предлагать в этом сезоне", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SeasonPostcard(winter: Boolean) {
    val sky = if (winter) listOf(Color(0xFF254480), Color(0xFF72C9EC))
        else listOf(Color(0xFF32245A), Color(0xFFB271AB))
    Canvas(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(19.dp))) {
        val w = size.width
        val h = size.height
        val u = h / 112
        val ink = Color(0xFF28274D)
        val orange = Color(0xFFFF9438)
        drawRect(Brush.linearGradient(sky))
        drawCircle(Color(0xFFFFE6A3), 15*u, Offset(.8f*w, 29*u))
        repeat(24) { i ->
            drawCircle(Color.White.copy(alpha = .8f), (1 + i % 3 * .45f)*u,
                Offset((i*37 % 97 + 2)*w/100, (i*23 % 73 + 5)*u))
        }
        drawOval(if (winter) Color(0xFFA9D7FD) else Color(0xFF644588), Offset(-w*.26f, 76*u), Size(w, h))
        drawOval(if (winter) Color(0xFFE2F5FF) else ink, Offset(-w*.1f, 88*u), Size(w*1.6f, h))
        translate(w / 2, 65*u) {
            if (winter) {
                drawCircle(Color.White, 33*u, Offset(0f, 39*u))
                drawLine(Color(0xFFCE4565), Offset(11*u, 19*u), Offset(22*u, 38*u), 11*u, StrokeCap.Round)
                drawCircle(Color.White, 26*u, Offset.Zero)
                drawLine(Color(0xFFFA6179), Offset(-20*u, 19*u), Offset(20*u, 19*u), 10*u, StrokeCap.Round)
                drawArc(Color(0xFFFA6179), 180f, 180f, true, Offset(-23*u, -40*u), Size(46*u, 56*u))
                drawLine(Color(0xFFFF8496), Offset(-24*u, -12*u), Offset(24*u, -12*u), 10*u, StrokeCap.Round)
                drawCircle(Color.White, 7*u, Offset(-6*u, -42*u))
                drawCircle(orange, 3*u, Offset(0f, 3*u))
            } else {
                drawLine(Color(0xFF97CE94), Offset(0f, -18*u), Offset(5*u, -34*u), 8*u, StrokeCap.Round)
                for (x in listOf(-15, 15, 0)) drawOval(if (x == 0) orange else Color(0xFFF57930),
                    Offset((x-21)*u, -24*u), Size(42*u, 55*u))
            }
            for (x in listOf(-1, 1)) {
                drawCircle(ink, 2.6f*u, Offset(x*11*u, 0f))
                drawCircle(Color(0xFFFFA1A7), 3*u, Offset(x*16*u, 6*u))
            }
            drawArc(ink, 20f, 140f, false, Offset(-6*u, 3*u), Size(12*u, 8*u), style = Stroke(2*u))
        }
    }
}
