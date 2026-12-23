package com.smk37.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.smk37.companion.ui.theme.DeepBlack
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

fun midiNoteToLabel(note: Int): String {
    val name = NOTE_NAMES[((note % 12) + 12) % 12]
    val octave = (note / 12) - 1
    return "$name$octave"
}

/**
 * Visualização interativa de 37 teclas (3 oitavas C..C) espelhando o teclado do SMK-37 Pro.
 */
@Composable
fun PianoKeyboardPreview(
    baseMidiNote: Int,
    activeNotes: Set<Int>,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyCount = 37
    val allNotes = (0 until keyCount).map { baseMidiNote + it }
    val whiteNotes = allNotes.filter { !isBlackKey(it) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
    ) {
        val activeLabels = activeNotes.sorted().joinToString(" ") { midiNoteToLabel(it) }
        Text(
            text = if (activeLabels.isBlank()) "Notas ativas: —" else "Notas ativas: $activeLabels",
            style = MaterialTheme.typography.labelMedium,
            color = if (activeLabels.isBlank()) SoftGray else LimeAccent
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp))
        ) {
            val totalWidth = maxWidth
            val whiteWidth = totalWidth / whiteNotes.size.coerceAtLeast(1)
            val blackWidth = whiteWidth * 0.62f
            val blackHeight = maxHeight * 0.58f

            Row(modifier = Modifier.fillMaxSize()) {
                whiteNotes.forEach { note ->
                    val pressed = activeNotes.contains(note)
                    Box(
                        modifier = Modifier
                            .width(whiteWidth)
                            .fillMaxHeight()
                            .background(if (pressed) LimeAccent else PureWhite)
                            .border(0.5.dp, DeepBlack)
                            .pointerInput(note) {
                                detectTapGestures(
                                    onPress = {
                                        onKeyDown(note)
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            onKeyUp(note)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (note % 12 == 0) {
                            Text(
                                text = midiNoteToLabel(note),
                                style = MaterialTheme.typography.labelSmall,
                                color = DeepBlack,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                }
            }

            // Black keys overlay
            var whiteIndexSoFar = 0
            allNotes.forEach { note ->
                if (!isBlackKey(note)) {
                    whiteIndexSoFar++
                } else {
                    val pressed = activeNotes.contains(note)
                    val xOffset = (whiteWidth * whiteIndexSoFar) - (blackWidth / 2f)
                    Box(
                        modifier = Modifier
                            .offset(x = xOffset, y = 0.dp)
                            .width(blackWidth)
                            .height(blackHeight)
                            .background(
                                if (pressed) LimeAccent else Color(0xFF141618),
                                RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp)
                            )
                            .border(0.5.dp, Color(0xFF3A4048))
                            .pointerInput(note) {
                                detectTapGestures(
                                    onPress = {
                                        onKeyDown(note)
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            onKeyUp(note)
                                        }
                                    }
                                )
                            }
                    )
                }
            }
        }
    }
}

private fun isBlackKey(midiNote: Int): Boolean {
    return when (((midiNote % 12) + 12) % 12) {
        1, 3, 6, 8, 10 -> true
        else -> false
    }
}
