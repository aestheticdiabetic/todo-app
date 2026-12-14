package app.todo.adhd.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** The contour-line pattern from Topo, drawn behind a screen's header. */
@Composable
fun ContourLines(modifier: Modifier, color: Color = C.Contour) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.3.dp.toPx())
        for (i in 0 until 6) {
            val y = h * (0.16f + i * 0.14f)
            val amp = h * 0.16f
            val shift = i * w * 0.03f
            val p = Path().apply {
                moveTo(-20f, y)
                cubicTo(w * 0.18f + shift, y - amp, w * 0.34f + shift, y + amp, w * 0.54f + shift, y)
                cubicTo(w * 0.72f + shift, y - amp, w * 0.88f, y - amp * 0.6f, w + 20f, y + amp * 0.3f)
            }
            drawPath(p, color, style = stroke)
        }
    }
}

/** Small outlined label, e.g. Run or Gym. */
@Composable
fun Tag(text: String, small: Boolean = false) {
    Text(
        text, color = C.Accent, fontSize = if (small) 11.sp else 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.border(1.dp, C.Accent, RoundedCornerShape(6.dp))
            .padding(horizontal = if (small) 6.dp else 8.dp, vertical = if (small) 1.dp else 2.dp),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = modifier)
}

@Composable
fun BackHeader(title: String, subtitle: String? = null, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack, modifier = Modifier.size(44.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = C.Surface2, contentColor = C.Ink),
        ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = C.Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = C.Muted, fontSize = 12.sp)
        }
        trailing()
    }
}

fun fmtKg(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else String.format(Locale.getDefault(), "%.1f", kg).trimEnd('0').trimEnd('.', ',')

fun parseNumber(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()

/** Big − value + control, sized for use mid-set. The value can also be typed. */
@Composable
fun Stepper(label: String, value: String, onValue: (String) -> Unit, step: Double, decimals: Boolean) {
    Column {
        SectionLabel(label, Modifier.padding(bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StepButton("−", "Less $label") {
                val v = (parseNumber(value) ?: 0.0) - step
                onValue(if (decimals) fmtKg(maxOf(0.0, v)) else maxOf(0, v.toInt()).toString())
            }
            BasicTextField(
                value = value, onValueChange = { onValue(it.filter { c -> c.isDigit() || c == '.' || c == ',' }) },
                singleLine = true,
                textStyle = TextStyle(color = C.Ink, fontSize = 40.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, fontFamily = Lexend),
                cursorBrush = SolidColor(C.Accent),
                keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
            StepButton("+", "More $label") {
                val v = (parseNumber(value) ?: 0.0) + step
                onValue(if (decimals) fmtKg(v) else v.toInt().toString())
            }
        }
    }
}

@Composable
private fun StepButton(symbol: String, description: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(C.Surface2)
            .semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp),
    ) { Text(symbol, color = C.Ink, fontSize = 28.sp) }
}

/** Asks for today's weight. onSkip is hidden when null. */
@Composable
fun WeighInDialog(onSave: (Double) -> Unit, onSkip: (() -> Unit)?, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val kg = parseNumber(text)?.takeIf { it in 20.0..400.0 }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = C.Surface,
        title = { Text("Today's weight", color = C.Ink) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                suffix = { Text("kg") }, placeholder = { Text("e.g. 78.4") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(onClick = { kg?.let(onSave) }, enabled = kg != null) { Text("Save", color = if (kg != null) C.Accent else C.Muted) }
        },
        dismissButton = {
            Row {
                if (onSkip != null) TextButton(onClick = onSkip) { Text("Skip", color = C.Muted) }
                TextButton(onClick = onCancel) { Text("Cancel", color = C.Muted) }
            }
        },
    )
}

/** Dots for each value and a line for the trend. xs are 0..1 positions. */
@Composable
fun TrendChart(
    xs: List<Float>, dots: List<Double>, line: List<Double>, modifier: Modifier, height: Dp = 160.dp,
) {
    val dotColor = C.Muted
    val lineColor = C.Accent
    val gridColor = C.Track
    Canvas(modifier.fillMaxWidth().height(height)) {
        if (xs.isEmpty()) return@Canvas
        val all = dots + line
        var lo = all.min()
        var hi = all.max()
        if (hi - lo < 1.0) { val mid = (hi + lo) / 2; lo = mid - 0.5; hi = mid + 0.5 }
        val pad = 8.dp.toPx()
        fun y(v: Double) = (pad + (1 - (v - lo) / (hi - lo)) * (size.height - 2 * pad)).toFloat()
        fun x(f: Float) = pad + f * (size.width - 2 * pad)
        for (g in listOf(0.25f, 0.75f)) {
            drawLine(gridColor, Offset(0f, size.height * g), Offset(size.width, size.height * g), strokeWidth = 1f)
        }
        dots.forEachIndexed { i, v -> drawCircle(dotColor.copy(alpha = 0.6f), 3.dp.toPx(), Offset(x(xs[i]), y(v))) }
        if (line.size > 1) {
            val p = Path()
            line.forEachIndexed { i, v -> if (i == 0) p.moveTo(x(xs[i]), y(v)) else p.lineTo(x(xs[i]), y(v)) }
            drawPath(p, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else if (line.size == 1) {
            drawCircle(lineColor, 4.dp.toPx(), Offset(x(xs[0]), y(line[0])))
        }
    }
}

/** A round tick box, 44 dp touch target. */
@Composable
fun TickCircle(done: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.size(44.dp), shape = CircleShape,
        contentPadding = PaddingValues(0.dp)) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (done) C.Accent else Color.Transparent)
                .border(2.dp, if (done) C.Accent else C.Muted, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, contentDescription = "Done", tint = C.OnAccent, modifier = Modifier.size(16.dp))
            else Box(Modifier.semantics { contentDescription = "Mark done" })
        }
    }
}

@Composable
fun Gap(w: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.width(w))
