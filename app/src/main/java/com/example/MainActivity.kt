package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CalculatorScreen()
            }
        }
    }
}

// Represents key styles & attributes
enum class KeyType {
    NUMBER, OPERATOR, ACTION, EQUAL
}

data class CalcKey(
    val label: String,
    val type: KeyType
)

data class HistoryItem(
    val expression: String,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CalculatorScreen() {
    // Calculator States
    var expression by remember { mutableStateOf("") }
    var resultPreview by remember { mutableStateOf("") }
    var isEvaluated by remember { mutableStateOf(false) }
    var historyList by remember { mutableStateOf(listOf<HistoryItem>()) }
    var showHistory by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Real-time evaluation updates on expression changes
    LaunchedEffect(expression) {
        if (expression.isNotEmpty()) {
            val cleaned = cleanTrailingOperators(expression)
            if (cleaned.isNotEmpty()) {
                try {
                    val evalResult = CalculatorEngine().evaluate(cleaned)
                    resultPreview = "= " + formatResult(evalResult)
                } catch (e: Exception) {
                    resultPreview = ""
                }
            } else {
                resultPreview = ""
            }
        } else {
            resultPreview = ""
        }
        // Auto horizontal scroll to keep display cursor in focus
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    // Interactive Key Click handler
    val onKeyClick: (String, KeyType) -> Unit = { label, type ->
        when (type) {
            KeyType.NUMBER -> {
                if (label == "+/-") {
                    expression = toggleSign(expression)
                } else if (label == ".") {
                    if (canAddDecimal(expression)) {
                        if (expression.isEmpty() || isLastCharOperatorOrParen(expression)) {
                            expression += "0."
                        } else {
                            expression += "."
                        }
                    }
                } else {
                    if (isEvaluated) {
                        expression = label
                        isEvaluated = false
                    } else {
                        expression += label
                    }
                }
            }
            KeyType.OPERATOR -> {
                isEvaluated = false
                if (expression.isEmpty()) {
                    if (label == "-") {
                        expression = "-"
                    }
                } else {
                    val lastChar = expression.trim().last()
                    if (lastChar == '+' || lastChar == '-' || lastChar == '×' || lastChar == '÷') {
                        // Replace the operator with the new one
                        expression = expression.substring(0, expression.length - 1) + label
                    } else {
                        expression += label
                    }
                }
            }
            KeyType.ACTION -> {
                if (label == "C") {
                    expression = ""
                    resultPreview = ""
                    isEvaluated = false
                } else if (label == "( )") {
                    if (isEvaluated) {
                        expression = "("
                        isEvaluated = false
                    } else {
                        expression = toggleParentheses(expression)
                    }
                } else if (label == "%") {
                    if (expression.isNotEmpty() && !isLastCharOperatorOrParen(expression)) {
                        expression += "%"
                    }
                }
            }
            KeyType.EQUAL -> {
                if (expression.isNotEmpty()) {
                    val cleaned = cleanTrailingOperators(expression)
                    if (cleaned.isNotEmpty()) {
                        try {
                            val computedValue = CalculatorEngine().evaluate(cleaned)
                            val finalResult = formatResult(computedValue)
                            
                            // Log history
                            historyList = listOf(HistoryItem(expression, finalResult)) + historyList
                            
                            expression = finalResult
                            resultPreview = ""
                            isEvaluated = true
                        } catch (e: ArithmeticException) {
                            resultPreview = "Error: Division by 0"
                        } catch (e: Exception) {
                            resultPreview = "Error"
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize().testTag("calculator_screen"),
        containerColor = Color(0xFF0F0E15) // Sleek Velvet Obsidian Space background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars) // Strict Edge-To-Edge navigation bar padding
        ) {
            // Screen Top Bar (History Control)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CALCULATOR",
                    style = TextStyle(
                        color = Color(0xFF807A99), // Re-styled muted light grey for dark background
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.SansSerif
                    )
                )

                // Custom Canvas Drawn History icon button
                IconButton(
                    onClick = { showHistory = true },
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("history_button")
                ) {
                    CustomHistoryIcon(color = Color(0xFFAFA2FF)) // Glow neon accent
                }
            }

            // Math Expression & Real-time result visual panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                // Large scrollable text holding live expression
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (expression.isEmpty()) "0" else expression,
                        style = TextStyle(
                            color = if (expression.isEmpty()) Color(0xFF5A5575).copy(alpha = 0.5f) else Color(0xFFF7F5FF),
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Light,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.End
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.testTag("expression_display")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Real-time Preview Result or Backspace
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tactile backspace displayed if expression holds edits
                    if (expression.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = { 
                                        if (expression.isNotEmpty()) {
                                            expression = expression.substring(0, expression.length - 1)
                                        }
                                    },
                                    onLongClick = { 
                                        expression = ""
                                        resultPreview = ""
                                        isEvaluated = false
                                    }
                                )
                                .testTag("backspace_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            CustomBackspaceIcon(color = Color(0xFFFF7E67)) // Soft elegant alert coral/red
                        }
                    } else {
                        Spacer(modifier = Modifier.width(44.dp))
                    }

                    // live auto-calculated solution
                    Text(
                        text = resultPreview,
                        style = TextStyle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.9f), // Vibrant Cyan real-time preview result
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.End
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("result_display")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                // Aesthetic design indicator line
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF8166D4)) // Deep amethyst indicator accent
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Keyboard grid backing container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp))
                    .background(Color(0xFF1B1924)) // Dark Velvet keyboard backdrop container
                    .padding(top = 20.dp, bottom = 12.dp, start = 12.dp, end = 12.dp)
            ) {
                // Key Definitions layout mapper
                val calculatorRows = listOf(
                    listOf(CalcKey("C", KeyType.ACTION), CalcKey("( )", KeyType.ACTION), CalcKey("%", KeyType.ACTION), CalcKey("÷", KeyType.OPERATOR)),
                    listOf(CalcKey("7", KeyType.NUMBER), CalcKey("8", KeyType.NUMBER), CalcKey("9", KeyType.NUMBER), CalcKey("×", KeyType.OPERATOR)),
                    listOf(CalcKey("4", KeyType.NUMBER), CalcKey("5", KeyType.NUMBER), CalcKey("6", KeyType.NUMBER), CalcKey("-", KeyType.OPERATOR)),
                    listOf(CalcKey("1", KeyType.NUMBER), CalcKey("2", KeyType.NUMBER), CalcKey("3", KeyType.NUMBER), CalcKey("+", KeyType.OPERATOR)),
                    listOf(CalcKey("+/-", KeyType.NUMBER), CalcKey("0", KeyType.NUMBER), CalcKey(".", KeyType.NUMBER), CalcKey("=", KeyType.EQUAL))
                )

                Column(
                    modifier = Modifier.fillMaxWidth().wrapContentHeight()
                ) {
                    for (row in calculatorRows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (key in row) {
                                PulsatingKey(
                                    key = key,
                                    onClick = { onKeyClick(key.label, key.type) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Calculation History Sheet Overlay
        if (showHistory) {
            ModalBottomSheet(
                onDismissRequest = { showHistory = false },
                containerColor = Color(0xFF1B1924), // Matches the sophisticated dark keyboard backdrop
                scrimColor = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.testTag("history_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "History",
                            color = Color(0xFFF7F5FF), // Crisp clean text
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif
                        )
                        if (historyList.isNotEmpty()) {
                            IconButton(
                                onClick = { historyList = emptyList() },
                                modifier = Modifier.testTag("clear_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Clear calculation history list",
                                    tint = Color(0xFFFF7E67) // Elegant alert coral/red
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    if (historyList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No calculations recorded yet.",
                                color = Color(0xFF807A99).copy(alpha = 0.6f),
                                fontSize = 16.sp,
                                fontFamily = FontFamily.SansSerif
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 350.dp)
                        ) {
                            items(historyList) { item ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expression = item.expression
                                            isEvaluated = false
                                            showHistory = false
                                        }
                                        .padding(vertical = 14.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = item.expression,
                                        color = Color(0xFFB3ADDB), // soft lavender gray
                                        fontSize = 16.sp,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.End
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "= " + item.result,
                                        color = Color(0xFF00E5FF), // Neon Cyan accent
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.End
                                    )
                                }
                                HorizontalDivider(color = Color(0xFFF7F5FF).copy(alpha = 0.08f))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

// Custom animated interactive scale widget key buttons
@Composable
fun PulsatingKey(
    key: CalcKey,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()

    // Key Type style selectors
    val containerColor = when (key.type) {
        KeyType.EQUAL -> Color(0xFF8166D4) // Radiant Premium Violet Accent key
        KeyType.OPERATOR -> Color(0xFF2C253B) // Dark Amethyst indigo operator backdrop
        KeyType.ACTION -> Color(0xFF352F44) // Slate carbon auxiliary actions action background
        KeyType.NUMBER -> Color(0xFF23212E) // Elegant dark graphite buttons
    }

    val contentColor = when (key.type) {
        KeyType.EQUAL -> Color.White
        KeyType.OPERATOR -> Color(0xFFD4C9FF) // Light lavender icon/text color
        KeyType.ACTION -> Color(0xFFAFA2FF) // Refined lavender button text labels
        KeyType.NUMBER -> Color(0xFFF0EFFF) // Gleaming metallic platinum white text styles
    }

    val tagName = when (key.label) {
        "C" -> "key_clear"
        "( )" -> "key_parenthesis"
        "%" -> "key_percent"
        "÷" -> "key_divide"
        "×" -> "key_multiply"
        "-" -> "key_minus"
        "+" -> "key_plus"
        "=" -> "key_equal"
        "+/-" -> "key_sign"
        "." -> "key_dot"
        else -> "key_${key.label}"
    }

    Box(
        modifier = modifier
            .padding(4.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(containerColor)
            .clickable {
                coroutineScope.launch {
                    scale.animateTo(0.82f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    scale.animateTo(1f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
                }
                onClick()
            }
            .testTag(tagName),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = key.label,
            style = TextStyle(
                color = contentColor,
                fontSize = if (key.label.length >= 3) 16.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif
            ),
            textAlign = TextAlign.Center
        )
    }
}

// 100% bug-free canvas graphics drawings of backspace delete icon
@Composable
fun CustomBackspaceIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height

        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.15f, h * 0.5f)
            lineTo(w * 0.4f, h * 0.2f)
            lineTo(w * 0.85f, h * 0.2f)
            lineTo(w * 0.85f, h * 0.8f)
            lineTo(w * 0.4f, h * 0.8f)
            close()
        }
        drawPath(
            path = path, 
            color = color, 
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
        )

        // Draw an 'X' inside
        drawLine(
            color = color,
            start = Offset(w * 0.48f, h * 0.38f),
            end = Offset(w * 0.72f, h * 0.62f),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            color = color,
            start = Offset(w * 0.72f, h * 0.38f),
            end = Offset(w * 0.48f, h * 0.62f),
            strokeWidth = 2.dp.toPx()
        )
    }
}

// Pixel perfect canvas graphics drawings clock representation
@Composable
fun CustomHistoryIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val r = w * 0.4f

        drawCircle(
            color = color,
            radius = r,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
        )

        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - r * 0.55f),
            strokeWidth = 2.dp.toPx()
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + r * 0.4f, center.y),
            strokeWidth = 2.dp.toPx()
        )
    }
}

// Smart parenthetical toggle appender
fun toggleParentheses(expr: String): String {
    if (expr.isEmpty()) return "("
    val openCount = expr.count { it == '(' }
    val closeCount = expr.count { it == ')' }
    val lastChar = expr.trim().last()

    return if (lastChar == '(' || lastChar == '+' || lastChar == '-' || lastChar == '×' || lastChar == '÷') {
        expr + "("
    } else if (openCount > closeCount) {
        expr + ")"
    } else {
        expr + "×("
    }
}

// Evaluates last segment for decimal safety
fun canAddDecimal(expr: String): Boolean {
    if (expr.isEmpty()) return true
    val lastTokens = expr.split('+', '-', '×', '÷', '(', ')')
    val lastToken = lastTokens.lastOrNull() ?: ""
    return !lastToken.contains(".")
}

// Sign negation toggle inversion
fun toggleSign(expr: String): String {
    if (expr.isEmpty()) return "-"
    val operators = listOf('+', '-', '×', '÷', '(')
    var lastOpIndex = -1
    for (op in operators) {
        val idx = expr.lastIndexOf(op)
        if (idx > lastOpIndex) {
            lastOpIndex = idx
        }
    }

    if (lastOpIndex == -1) {
        return if (expr.startsWith("-")) {
            expr.substring(1)
        } else {
            "-$expr"
        }
    } else {
        val prefix = expr.substring(0, lastOpIndex + 1)
        val suffix = expr.substring(lastOpIndex + 1)

        if (suffix.isEmpty()) {
            return if (expr.endsWith("-")) {
                expr.substring(0, expr.length - 1)
            } else {
                expr + "-"
            }
        }

        return if (suffix.startsWith("-")) {
            prefix + suffix.substring(1)
        } else {
            prefix + "-$suffix"
        }
    }
}

fun isLastCharOperatorOrParen(expr: String): Boolean {
    if (expr.isEmpty()) return false
    val c = expr.trim().last()
    return c == '+' || c == '-' || c == '×' || c == '÷' || c == '('
}

// Clean tail operator segments
fun cleanTrailingOperators(expr: String): String {
    var s = expr.trim()
    while (s.isNotEmpty() && (s.endsWith("+") || s.endsWith("-") || s.endsWith("×") || s.endsWith("÷") || s.endsWith("("))) {
        s = s.substring(0, s.length - 1).trim()
    }
    return s
}

// Truncates redundant floats & round values precisely
fun formatResult(value: Double): String {
    if (value.isNaN()) return "Error"
    if (value.isInfinite()) return "Error: Overflow"

    val longVal = value.toLong()
    if (value == longVal.toDouble()) {
        return longVal.toString()
    }

    val df = java.text.DecimalFormat("#.##########")
    df.roundingMode = java.math.RoundingMode.HALF_UP
    return df.format(value)
}

// Recursive mathematical precedence stack engine
class CalculatorEngine {
    fun evaluate(expression: String): Double {
        val cleaned = expression.replace("×", "*").replace("÷", "/").replace(" ", "")
        val tokens = tokenize(cleaned)
        return parseExpression(tokens)
    }

    private fun tokenize(expr: String): List<String> {
        val tokens = mutableListOf<String>()
        var i = 0
        while (i < expr.length) {
            val c = expr[i]
            when {
                c.isDigit() || c == '.' -> {
                    val sb = StringBuilder()
                    while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                        sb.append(expr[i])
                        i++
                    }
                    tokens.add(sb.toString())
                }
                c == '+' || c == '-' || c == '*' || c == '/' || c == '(' || c == ')' || c == '%' -> {
                    val isUnary = c == '-' && (tokens.isEmpty() || isOperator(tokens.last()) || tokens.last() == "(")
                    if (isUnary) {
                        if (i + 1 < expr.length && (expr[i + 1].isDigit() || expr[i + 1] == '.')) {
                            val sb = StringBuilder()
                            sb.append('-')
                            i++
                            while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                                sb.append(expr[i])
                                i++
                            }
                            tokens.add(sb.toString())
                            continue
                        }
                    }
                    tokens.add(c.toString())
                    i++
                }
                else -> {
                    i++
                }
            }
        }
        return tokens
    }

    private fun isOperator(token: String): Boolean {
        return token == "+" || token == "-" || token == "*" || token == "/"
    }

    private fun parseExpression(tokens: List<String>): Double {
        if (tokens.isEmpty()) return 0.0
        val values = mutableListOf<Double>()
        val ops = mutableListOf<String>()

        fun applyOp() {
            if (values.size < 2 || ops.isEmpty()) return
            val b = values.removeAt(values.size - 1)
            val a = values.removeAt(values.size - 1)
            val op = ops.removeAt(ops.size - 1)
            val result = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> {
                    if (b == 0.0) throw ArithmeticException("Error: Div by 0")
                    a / b
                }
                else -> 0.0
            }
            values.add(result)
        }

        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            when {
                t.toDoubleOrNull() != null -> {
                    var value = t.toDouble()
                    if (i + 1 < tokens.size && tokens[i + 1] == "%") {
                        value /= 100.0
                        i++
                    }
                    values.add(value)
                }
                t == "(" -> {
                    ops.add(t)
                }
                t == ")" -> {
                    while (ops.isNotEmpty() && ops.last() != "(") {
                        applyOp()
                    }
                    if (ops.isNotEmpty() && ops.last() == "(") {
                        ops.removeAt(ops.size - 1)
                    }
                }
                t == "%" -> {
                    if (values.isNotEmpty()) {
                        val top = values.removeAt(values.size - 1)
                        values.add(top / 100.0)
                    }
                }
                isOperator(t) -> {
                    while (ops.isNotEmpty() && hasPrecedence(t, ops.last())) {
                        applyOp()
                    }
                    ops.add(t)
                }
            }
            i++
        }

        while (ops.isNotEmpty()) {
            if (ops.last() == "(" || ops.last() == ")") {
                ops.removeAt(ops.size - 1)
                continue
            }
            applyOp()
        }

        return if (values.isNotEmpty()) values.first() else 0.0
    }

    private fun hasPrecedence(op1: String, op2: String): Boolean {
        if (op2 == "(" || op2 == ")") return false
        if ((op1 == "*" || op1 == "/") && (op2 == "+" || op2 == "-")) return false
        return true
    }
}
