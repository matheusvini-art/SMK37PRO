package com.smk37.companion.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

@Composable
fun RhythmTrainingSection(
    bpm: Int,
    tapCount: Int,
    accuracyPercent: Int?,
    averageErrorMs: Long?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), color = GraphiteCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("TREINO DE RITMO", color = LimeAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("\${bpm} BPM · \${tapCount} batidas", color = PureWhite, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(if (accuracyPercent == null) "Toque quatro vezes no pulso para medir sua regularidade." else "Precisão \${accuracyPercent}% · desvio médio \${averageErrorMs ?: 0} ms", color = SoftGray, fontSize = 11.sp)
            }
            Button(onClick = onTap, modifier = Modifier.heightIn(min = 56.dp)) { Text("TAP", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
        }
    }
}
