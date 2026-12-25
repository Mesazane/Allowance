package com.allowance.budget.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.allowance.budget.MoneyInput

// ---------- icons (the same line icons as the web version) ----------

private fun lineIcon(name: String, width: Float = 2f, vararg paths: String): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for (p in paths) {
        b.addPath(
            pathData = addPathNodes(p), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }
    return b.build()
}

object AppIcons {
    val Plus = lineIcon("plus", 2.8f, "M12 5v14M5 12h14")
    val Bell = lineIcon("bell", 2f, "M6 8a6 6 0 0 1 12 0c0 7 3 8 3 8H3s3-1 3-8", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val Check = lineIcon("check", 3f, "M5 12.5l4.5 4.5L19 7.5")
    val Close = lineIcon("close", 2f, "M6 6l12 12M18 6L6 18")
    val Edit = lineIcon("edit", 2f, "M4 20h4L19 9l-4-4L4 16v4z", "M13.5 6.5l4 4")
    val Left = lineIcon("left", 2.2f, "M15 5l-7 7 7 7")
    val Right = lineIcon("right", 2.2f, "M9 5l7 7-7 7")
    val Del = lineIcon("del", 2f, "M21 5H9l-6 7 6 7h12a1 1 0 0 0 1-1V6a1 1 0 0 0-1-1z", "M17 9l-6 6M11 9l6 6")
}

// ---------- surfaces ----------

// What sits on the background has to stand out from it, in every theme. These are shared by all controls:
// the fill is a step lighter than what's behind it, and the line around it is the scheme's outline.

/** Inside of a control: a field, an option, a button that isn't filled. */
@Composable
fun controlFill(): Color {
    val cs = MaterialTheme.colorScheme
    return when {
        !LocalGlass.current -> cs.surfaceContainerHighest.copy(alpha = 0.6f)
        LocalDark.current -> cs.onSurface.copy(alpha = 0.12f)
        else -> Color.White.copy(alpha = 0.6f)
    }
}

/** Line around a control. */
@Composable
fun controlLine(): Color = MaterialTheme.colorScheme.outline

/** Line between rows, and unfilled tracks. */
@Composable
fun dividerLine(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (LocalDark.current) 0.18f else 0.16f)

/** Glass colour of a card. */
@Composable
fun cardTint(): Color {
    val cs = MaterialTheme.colorScheme
    return if (LocalDark.current) cs.surfaceContainerHigh.copy(alpha = 0.72f) else cs.surfaceContainerLowest.copy(alpha = 0.68f)
}

/** A card: glass over the background in the Liquid Glass style, a Material surface otherwise. */
@Composable
fun AppCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val glass = LocalGlass.current
    val cs = MaterialTheme.colorScheme
    GlassBox(
        backdrop = LocalCardBackdrop.current, radius = if (glass) 24.dp else 20.dp,
        tint = cardTint(), solid = cs.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().border(1.dp, dividerLine(), RoundedCornerShape(if (glass) 24.dp else 20.dp)), blur = 18.dp, refraction = 10.dp,
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(bottom = 8.dp))

@Composable
fun Label(text: String, modifier: Modifier = Modifier) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier, size: Int = 13, align: TextAlign? = null, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(text, fontSize = size.sp, lineHeight = (size * 1.4).sp, color = color, modifier = modifier, textAlign = align)

/** A label / value row, as in the web's .row. */
@Composable
fun KV(k: String, v: String, vColor: Color = Color.Unspecified, total: Boolean = false, sub: String? = null, divider: Boolean = true) {
    val cs = MaterialTheme.colorScheme
    if (total) HorizontalDivider(color = cs.onSurface, thickness = 1.dp, modifier = Modifier.padding(top = 4.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(k, color = if (total) cs.onSurface else cs.onSurfaceVariant, fontWeight = if (total) FontWeight.SemiBold else FontWeight.Normal, fontSize = 15.sp)
            if (sub != null) Muted(sub, size = 12)
        }
        Spacer(Modifier.width(12.dp))
        Text(v, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = vColor, textAlign = TextAlign.End)
    }
    if (divider && !total) HorizontalDivider(color = dividerLine())
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Text(
        text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(bg).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

// ---------- buttons ----------

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = if (color == MaterialTheme.colorScheme.primary) MaterialTheme.colorScheme.onPrimary else Color.White),
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, small: Boolean = false, color: Color = LocalAccentInk.current, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, modifier = modifier.height(if (small) 38.dp else 50.dp), shape = RoundedCornerShape(if (small) 12.dp else 16.dp),
        border = BorderStroke(1.dp, controlLine()),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (LocalGlass.current) controlFill() else Color.Transparent, contentColor = color,
        ),
        contentPadding = if (small) androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp) else ButtonDefaults.ContentPadding,
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = if (small) 13.5.sp else 15.sp) }
}

@Composable
fun TwoButtons(left: String, right: String, onLeft: () -> Unit, rightColor: Color = MaterialTheme.colorScheme.primary, onRight: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GhostButton(left, Modifier.weight(1f), onClick = onLeft)
        PrimaryButton(right, Modifier.weight(1f), color = rightColor, onClick = onRight)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(content: @Composable RowScope.() -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) { content() }
}

@Composable
fun Chip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(text, fontWeight = FontWeight.SemiBold) },
        shape = RoundedCornerShape(99.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (LocalGlass.current) controlFill() else Color.Transparent, labelColor = cs.onSurface,
            selectedContainerColor = cs.primary, selectedLabelColor = cs.onPrimary,
        ),
        border = BorderStroke(1.dp, if (selected) cs.primary else controlLine()),
    )
}

/** A choice with a title and a line of explanation; highlighted when picked. */
@Composable
fun OptionCard(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val border by animateColorAsState(if (selected) LocalAccentInk.current else controlLine(), label = "opt")
    val bg = if (selected) cs.primary.copy(alpha = if (LocalDark.current) 0.24f else 0.2f) else controlFill()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Muted(sub, color = if (selected) cs.onSurface else cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .then(if (selected) Modifier.background(cs.primary) else Modifier.border(1.5.dp, controlLine(), CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(AppIcons.Check, null, tint = cs.onPrimary, modifier = Modifier.size(14.dp)) }
    }
}

/** The list-of-options card from the Appearance section: the picked row is tinted with a check at the end. */
@Composable
fun OptionList(options: List<Triple<String, String?, String?>>, selected: Int, onPick: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(controlFill()).border(1.dp, controlLine(), RoundedCornerShape(20.dp)),
    ) {
        options.forEachIndexed { i, (title, badge, sub) ->
            if (i > 0) HorizontalDivider(color = dividerLine())
            val on = i == selected
            val s by animateFloatAsState(if (on) 1f else 0.4f, spring(dampingRatio = 0.5f), label = "ck")
            Row(Modifier.fillMaxWidth().clickable { onPick(i) }.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = if (on) LocalAccentInk.current else cs.onSurface)
                        if (badge != null) { Spacer(Modifier.width(10.dp)); Pill(badge, cs.primaryContainer, cs.onPrimaryContainer) }
                    }
                    if (sub != null) Muted(sub)
                }
                Box(
                    Modifier.size(28.dp).scale(s).clip(CircleShape).background(if (on) cs.primary else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(AppIcons.Check, null, tint = cs.onPrimary, modifier = Modifier.size(16.dp)) }
            }
        }
    }
}

// ---------- inputs ----------

/** A money field typed with the phone's own number keyboard. Shows "Rp" and thousands dots while typing. */
@Composable
fun MoneyField(label: String, input: MoneyInput, hint: String? = null, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = input.value?.takeIf { it > 0 }?.toString() ?: "",
            onValueChange = { v ->
                input.value = v.filter { it.isDigit() }.trimStart('0').take(12).toLongOrNull()
                input.error = null
            },
            singleLine = true,
            prefix = { Text("Rp ", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant) },
            placeholder = { Text("0", fontSize = 27.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant.copy(alpha = 0.6f)) },
            textStyle = TextStyle(fontSize = 27.sp, fontWeight = FontWeight.SemiBold),
            visualTransformation = ThousandsDots,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            isError = input.error != null,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = controlFill(),
                focusedContainerColor = controlFill(), errorContainerColor = controlFill(), focusedBorderColor = LocalAccentInk.current, cursorColor = LocalAccentInk.current,
                unfocusedBorderColor = controlLine(),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        val err = input.error
        if (err != null) Muted(err, color = LocalStateColors.current.debt.ink)
        else if (!hint.isNullOrEmpty()) Muted(hint)
    }
}

/** Shows "1250000" as "1.250.000". The text itself stays plain digits, so the cursor never lands on a dot. */
private object ThousandsDots : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val n = raw.length
        val out = StringBuilder()
        raw.forEachIndexed { i, c -> if (i > 0 && (n - i) % 3 == 0) out.append('.'); out.append(c) }
        // Dots before character i (i in 0..n).
        fun dotsBefore(i: Int) = if (n == 0) 0 else (1..minOf(i, n - 1)).count { (n - it) % 3 == 0 }
        val map = object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset + dotsBefore(offset)
            override fun transformedToOriginal(offset: Int): Int {
                var o = 0
                while (o < n && originalToTransformed(o + 1) <= offset) o++
                return o
            }
        }
        return TransformedText(AnnotatedString(out.toString()), map)
    }
}

@Composable
fun TextInput(label: String, value: String, onChange: (String) -> Unit, placeholder: String = "", modifier: Modifier = Modifier, number: Boolean = false, singleLine: Boolean = true, minLines: Int = 1, mono: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty()) Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = value, onValueChange = onChange, singleLine = singleLine, minLines = minLines,
            placeholder = { Text(placeholder, color = cs.onSurfaceVariant.copy(alpha = 0.7f)) },
            shape = RoundedCornerShape(14.dp),
            textStyle = if (mono) TextStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 12.sp) else TextStyle(fontSize = 16.sp),
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = controlFill(),
                focusedContainerColor = controlFill(), errorContainerColor = controlFill(), focusedBorderColor = LocalAccentInk.current, cursorColor = LocalAccentInk.current,
                unfocusedBorderColor = controlLine(),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A tappable field that shows a value and opens something (a date picker, a dialog) when tapped. */
@Composable
fun PickField(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Box(
            Modifier.fillMaxWidth().clip(shape)
                .background(controlFill())
                .border(1.dp, controlLine(), shape).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 15.dp),
        ) { Text(value, fontSize = 16.sp) }
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))
