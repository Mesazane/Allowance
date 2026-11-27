package com.allowance.budget.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.AppVM
import com.allowance.budget.R

/** The number pad for money fields. Fills the field it was opened for; the phone keyboard never shows. */
@Composable
fun Keypad(vm: AppVM, backdrop: Backdrop?, modifier: Modifier) {
    val t = LocalTxt.current
    val cs = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val haptic = LocalHapticFeedback.current
    val target = vm.keypad
    var last by remember { mutableStateOf(target) }
    if (target != null) last = target
    AnimatedVisibility(
        target != null, modifier = modifier,
        enter = slideInVertically(tween(250)) { it }, exit = slideOutVertically(tween(220)) { it },
    ) {
        val tg = last ?: return@AnimatedVisibility
        fun press(k: String) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            val d = tg.input.value?.takeIf { it > 0 }?.toString() ?: ""
            val nd = when (k) {
                "del" -> d.dropLast(1)
                "000" -> if (d.isEmpty()) d else d + "000"
                else -> d + k
            }.trimStart('0').take(12)
            tg.input.value = nd.toLongOrNull()
            tg.input.error = null
        }
        GlassBox(
            backdrop, 28.dp, cs.surfaceContainerLow.copy(alpha = 0.72f), solid = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null) {}, blur = 18.dp,
        ) {
            Column(
                Modifier.navigationBarsPadding().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp).widthIn(max = 520.dp)
                    .align(Alignment.TopCenter),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tg.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Button(onClick = { vm.keypad = null }, shape = RoundedCornerShape(12.dp)) { Text(t.s(R.string.kp_done), fontWeight = FontWeight.Bold) }
                }
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("000", "0", "del")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k ->
                            Box(
                                Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(14.dp))
                                    .background(if (glass) cs.surface.copy(alpha = 0.45f) else cs.surfaceContainerHighest)
                                    .clickable { press(k) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (k == "del") Icon(AppIcons.Del, t.s(R.string.kp_del), Modifier.size(26.dp), tint = cs.onSurface)
                                else Text(k, fontSize = if (k == "000") 19.sp else 24.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
