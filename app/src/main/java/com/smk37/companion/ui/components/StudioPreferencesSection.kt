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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smk37.companion.data.FaderCurve
import com.smk37.companion.data.PedalAction
import com.smk37.companion.data.StudioPreferences
import com.smk37.companion.ui.theme.GraphiteBorder
import com.smk37.companion.ui.theme.GraphiteCard
import com.smk37.companion.ui.theme.LimeAccent
import com.smk37.companion.ui.theme.PureWhite
import com.smk37.companion.ui.theme.SoftGray

private val preShowItems = listOf(
    "audio_output" to "Confirmar a saída P2 do SMK-37",
    "midi" to "Conectar o controlador MIDI",
    "presets" to "Conferir repertório e timbres",
    "pads" to "Testar os 16 pads",
    "faders" to "Testar os quatro faders e o banco 5–8",
    "pedal" to "Testar pedal de sustain/expressão",
    "backup" to "Confirmar backup recente"
)

@Composable
fun StudioPreferencesSection(
    preferences: StudioPreferences,
    onChange: (StudioPreferences) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxWidth(), color = GraphiteCard, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, GraphiteBorder)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("PREFERÊNCIAS DE PERFORMANCE", color = LimeAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Configurações salvas no aparelho e aplicadas ao fluxo MIDI.", color = SoftGray, fontSize = 12.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("INTERFACE", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Modo simples mantém o palco principal; modo avançado libera as ferramentas musicais.", color = SoftGray, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onChange(preferences.copy(interfaceMode = "SIMPLE")) }, enabled = preferences.interfaceMode != "SIMPLE", modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("SIMPLES") }
                    OutlinedButton(onClick = { onChange(preferences.copy(interfaceMode = "ADVANCED")) }, enabled = preferences.interfaceMode != "ADVANCED", modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("AVANÇADO") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = preferences.showModeLocked, onCheckedChange = { onChange(preferences.copy(showModeLocked = it)) })
                    Column(Modifier.weight(1f)) {
                        Text("Bloquear toques no modo palco", color = PureWhite, fontSize = 13.sp)
                        Text("Uma tela de bloqueio impede alterações acidentais; use o botão de desbloqueio para voltar.", color = SoftGray, fontSize = 11.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Checkbox(checked = preferences.energySaver, onCheckedChange = { onChange(preferences.copy(energySaver = it)) })
                    Column(Modifier.weight(1f)) {
                        Text("Economia de energia", color = PureWhite, fontSize = 13.sp)
                        Text("Interrompe animações RGB automáticas para reduzir atividade visual e tráfego MIDI.", color = SoftGray, fontSize = 11.sp)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("CURVAS DOS FADERS", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Toque em cada botão para alternar a curva linear, logarítmica, exponencial e suave. A curva afeta o valor recebido do fader físico correspondente.", color = SoftGray, fontSize = 11.sp)
                (0..3).forEach { index ->
                    val current = preferences.faderCurves.getOrNull(index) ?: FaderCurve.LINEAR
                    val next = when (current) {
                        FaderCurve.LINEAR -> FaderCurve.LOGARITHMIC
                        FaderCurve.LOGARITHMIC -> FaderCurve.EXPONENTIAL
                        FaderCurve.EXPONENTIAL -> FaderCurve.S_CURVE
                        else -> FaderCurve.LINEAR
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("F\${index + 1}", color = PureWhite, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.25f))
                        OutlinedButton(onClick = {
                            val values = preferences.faderCurves.toMutableList().also {
                                while (it.size < 4) it.add(FaderCurve.LINEAR)
                                it[index] = next
                            }
                            onChange(preferences.copy(faderCurves = values))
                        }, modifier = Modifier.weight(1f).heightIn(min = 44.dp)) { Text(current.replace('_', ' '), fontSize = 11.sp) }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("PEDAL CONFIGURÁVEL", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("CC \${preferences.pedalCcNumber} · \${preferences.pedalAction.replace('_', ' ')}", color = LimeAccent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Slider(value = preferences.pedalCcNumber.toFloat(), onValueChange = { onChange(preferences.copy(pedalCcNumber = it.toInt())) }, valueRange = 0f..119f)
                val actions = listOf(PedalAction.SUSTAIN, PedalAction.MASTER_VOLUME, PedalAction.MODULATION, PedalAction.AMBIENCE, PedalAction.LAYER_VOLUME)
                val actionIndex = actions.indexOf(preferences.pedalAction).coerceAtLeast(0)
                OutlinedButton(onClick = { onChange(preferences.copy(pedalAction = actions[(actionIndex + 1) % actions.size])) }, modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)) { Text("Alternar função do pedal", fontSize = 12.sp) }
                Text("Sustain envia CC64; as demais funções controlam volume master, modulação, ambiência ou volume da camada selecionada.", color = SoftGray, fontSize = 11.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("CALIBRAÇÃO DE VELOCIDADE", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Sensibilidade: " + String.format(java.util.Locale.US, "%.2f", preferences.velocitySensitivity) + "×", color = LimeAccent, fontSize = 12.sp)
                Slider(value = preferences.velocitySensitivity, onValueChange = { onChange(preferences.copy(velocitySensitivity = it)) }, valueRange = 0.5f..2f)
                Text("Compensação: \${preferences.velocityOffset}", color = LimeAccent, fontSize = 12.sp)
                Slider(value = preferences.velocityOffset.toFloat(), onValueChange = { onChange(preferences.copy(velocityOffset = it.toInt())) }, valueRange = -24f..24f)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("AFINAÇÃO DE REFERÊNCIA", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("A4 = \${preferences.tuningReferenceHz.toInt()} Hz", color = LimeAccent, fontSize = 12.sp)
                Slider(value = preferences.tuningReferenceHz, onValueChange = { onChange(preferences.copy(tuningReferenceHz = it)) }, valueRange = 420f..460f)
                Text("A referência é aplicada ao pitch bend recebido, mantendo o centro MIDI neutro em 440 Hz.", color = SoftGray, fontSize = 11.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("CHECKLIST PRÉ-SHOW", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Marque cada teste depois de confirmar o resultado no equipamento.", color = SoftGray, fontSize = 11.sp)
                preShowItems.forEach { (id, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(checked = id in preferences.preShowChecklist, onCheckedChange = { checked ->
                            val updated = preferences.preShowChecklist.toMutableSet().also { if (checked) it.add(id) else it.remove(id) }
                            onChange(preferences.copy(preShowChecklist = updated))
                        })
                        Text(label, color = PureWhite, fontSize = 12.sp)
                    }
                }
                Text("\${preferences.preShowChecklist.intersect(preShowItems.map { it.first }.toSet()).size}/\${preShowItems.size} itens confirmados", color = LimeAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("AJUDA OFFLINE", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Sem áudio: confira a rota de saída e reinicie o motor de áudio. Sem MIDI: reconecte o USB e confirme se o dispositivo aparece no diagnóstico. Sem LED: teste a comunicação MIDI e verifique o perfil do controlador. Exporte um backup antes de importar ou atualizar presets.", color = SoftGray, fontSize = 11.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("PREPARAR O ANDROID PARA O SHOW", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("O modo Não perturbe pode reduzir interrupções de notificações durante a apresentação. A ativação é sempre manual e fica sob seu controle.", color = SoftGray, fontSize = 11.sp)
                Text("1. Abra as Configurações rápidas do Android deslizando do topo da tela.\\n2. Toque em Não perturbe. Se não aparecer, edite os botões das Configurações rápidas.\\n3. Confira exceções para chamadas ou alarmes importantes.\\n4. Desative Não perturbe ao terminar o show.", color = PureWhite, fontSize = 12.sp)
                Text("A disponibilidade e os nomes das opções variam conforme a versão do Android e o fabricante. Este guia não altera notificações nem permissões automaticamente.", color = SoftGray, fontSize = 10.sp)
            }
        }
    }
}
