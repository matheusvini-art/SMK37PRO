package com.smk37.companion.data

import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Núcleo determinístico das 50 operações de performance do SMK37 Companion. */
object StudioFeaturePack50 {
    data class Song(val id:String,val title:String,val key:String="C",val bpm:Int=120,val transpose:Int=0,val parts:List<SongPart> = emptyList())
    data class SongPart(val name:String,val chordText:String,val layer:Int,val padKit:String?=null)
    data class Control(val port:Int,val channel:Int,val number:Int,val kind:String)
    data class Midi(val status:Int,val data1:Int,val data2:Int,val timeNanos:Long)
    data class Rhythm(val accuracy:Int,val meanErrorMs:Long,val samples:Int)
    data class AudioRoute(val preferred:String,val connected:Set<String>,val active:String?)
    data class Backup(val schema:Int,val payload:ByteArray,val sha256:String)
    data class Snapshot(val values:Map<String,Float>)
    data class Loop(val startMs:Long,val endMs:Long,val speed:Float)
    data class RemoteSetlist(val session:String,val revision:Long,val songIds:List<String>)
    data class Stem(val layer:Int,val fileName:String,val sampleRate:Int,val channels:Int)

    private val chordNames=listOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")
    private val chordTypes=listOf(listOf(0,4,7) to "",listOf(0,3,7) to "m",listOf(0,3,6) to "dim",listOf(0,4,8) to "aug",listOf(0,2,7) to "sus2",listOf(0,5,7) to "sus4",listOf(0,4,7,10) to "7",listOf(0,4,7,11) to "maj7",listOf(0,3,7,10) to "m7")

    // 01
    fun normalizeSong(song:Song):Song=song.copy(id=song.id.trim().ifBlank { "song-" + song.title.hashCode() },title=song.title.trim().ifBlank { "Música sem título" },bpm=song.bpm.coerceIn(30,300),transpose=song.transpose.coerceIn(-24,24),parts=song.parts.map { it.copy(name=it.name.trim().ifBlank { "Parte" },layer=it.layer.coerceIn(0,7)) })
    // 02
    fun preserveHeldNotes(held:Set<Int>,validNotes:Set<Int>):Set<Int> = held.intersect(validNotes)
    // 03
    fun balanceLayerGains(gains:List<Float>,ceiling:Float=1f):List<Float>{val safe=gains.map{if(it.isFinite())it.coerceAtLeast(0f) else 0f};val limit=ceiling.takeIf{it.isFinite()}?.coerceIn(0.1f,1f)?:1f;val peak=safe.sum();return if(peak<=limit||peak==0f)safe else safe.map{it*limit/peak}}
    // 04
    fun parseChordSheet(text:String):List<String> = Regex("(?<![A-Za-z])(?:[A-G](?:#|b)?(?:m|min|maj|dim|aug|sus)?[0-9]*(?:/[A-G](?:#|b)?)?)(?![A-Za-z])").findAll(text).map{it.value}.distinct().toList()
    // 05
    fun metronomeIntervalNanos(bpm:Int,subdivision:Int=1):Long=60_000_000_000L/bpm.coerceIn(30,300)/subdivision.coerceIn(1,16)
    // 06
    fun showModeAllowsAction(locked:Boolean,action:String):Boolean = !locked||action in setOf("UNLOCK","EMERGENCY_AUDIO_STOP","NEXT_SONG","PREVIOUS_SONG")
    // 07
    fun nextSongIndex(current:Int,size:Int,delta:Int=1):Int?=if(size<=0)null else Math.floorMod(current+delta,size)
    // 08
    fun transposeNote(note:Int,semitones:Int):Int=(note.coerceIn(0,127)+semitones.coerceIn(-24,24)).coerceIn(0,127)
    // 09
    fun normalizeControl(control:Control):Control?=if(control.port !in 0..15||control.channel !in 0..15||control.number !in 0..127||control.kind !in setOf("CC","NOTE","PITCH","AT","PAT"))null else control
    // 10
    fun resolveSplitLayer(note:Int,splitPoint:Int,lowerLayer:Int,upperLayer:Int):Int=if(note.coerceIn(0,127)<splitPoint.coerceIn(0,127))lowerLayer.coerceIn(0,7) else upperLayer.coerceIn(0,7)
    // 11
    fun visibleControlGroups(simpleMode:Boolean,groups:List<String>):List<String> =if(!simpleMode)groups else groups.filter{it in setOf("PLAY","SOUNDS","PADS","MIXER","CONNECTION")}
    // 12
    fun normalizeTheme(theme:String):String=theme.uppercase().takeIf{it in setOf("STAGE","DARK","LIGHT")}?:"STAGE"
    // 13
    fun nextTutorialStep(step:Int,total:Int):Int=if(total<=0)0 else(step+1).coerceIn(0,total-1)
    // 14
    fun calibrateVelocity(raw:Int,sensitivity:Float,offset:Int):Int{val s=sensitivity.takeIf{it.isFinite()}?.coerceIn(0.25f,3f)?:1f;return(raw.coerceIn(1,127)*s+offset.coerceIn(-48,48)).roundToInt().coerceIn(1,127)}
    // 15
    fun learningAccuracy(expected:List<Int>,played:List<Int>):Int=if(expected.isEmpty())0 else(expected.zip(played).count{(a,b)->a==b}*100f/expected.size).roundToInt().coerceIn(0,100)
    // 16
    fun validMidiNote(note:Int,channel:Int):Boolean=note in 0..127&&channel in 0..15
    // 17
    fun sustainNotes(noteOffs:Set<Int>,pedalDown:Boolean):Set<Int> =if(pedalDown)noteOffs.toSet() else emptySet()
    // 18
    fun pitchBendSemitones(value14:Int,range:Float=2f):Float{val r=range.takeIf{it.isFinite()}?.coerceIn(1f,12f)?:2f;return((value14.coerceIn(0,16383)-8192)/8192f)*r}
    // 19
    fun normalizeAftertouch(value:Int):Float=value.coerceIn(0,127)/127f
    // 20
    fun isMidiDuplicate(previous:Midi?,current:Midi,windowNanos:Long=2_000_000L):Boolean=previous!=null&&previous.status==current.status&&previous.data1==current.data1&&previous.data2==current.data2&&abs(current.timeNanos-previous.timeNanos)<=windowNanos.coerceAtLeast(0L)
    // 21
    fun midiLatencyMillis(inputNanos:Long,outputNanos:Long):Long=(outputNanos-inputNanos).coerceAtLeast(0L)/1_000_000L
    // 22
    fun recognizeChord(notes:Collection<Int>):String?{val pcs=notes.map{Math.floorMod(it,12)}.toSet();if(pcs.size<3)return null;for(root in 0..11){val intervals=pcs.map{Math.floorMod(it-root,12)}.sorted();val quality=chordTypes.firstOrNull{it.first==intervals}?.second;if(quality!=null)return chordNames[root]+quality};return null}
    // 23
    fun assessRhythm(tapsMs:List<Long>,bpm:Int):Rhythm?{if(bpm !in 30..300||tapsMs.size<3)return null;val beat=60_000.0/bpm;val errors=tapsMs.sorted().zipWithNext{a,b->abs((b-a)-beat)};val mean=errors.average();return Rhythm((100.0-mean/beat*100.0).coerceIn(0.0,100.0).roundToInt(),mean.roundToInt().toLong(),errors.size)}
    // 24
    fun firmwareProfile(version:String?):String=when{version.isNullOrBlank()->"GENERIC_MIDI";version.contains("15")->"SMK37_V15";else->"GENERIC_MIDI"}
    // 25
    fun audioLoadTier(cpuPercent:Int,underruns:Int):String=when{cpuPercent>=90||underruns>=5->"CRITICAL";cpuPercent>=75||underruns>=2->"REDUCED";else->"NORMAL"}
    // 26
    fun voiceBudget(baseVoices:Int,cpuPercent:Int,underruns:Int):Int{val factor=when(audioLoadTier(cpuPercent,underruns)){"CRITICAL"->0.25f;"REDUCED"->0.6f;else->1f};return(baseVoices.coerceIn(8,256)*factor).roundToInt().coerceAtLeast(8)}
    // 27
    fun selectAudioRoute(route:AudioRoute):String?=route.preferred.takeIf{it in route.connected}?:route.active?.takeIf{it in route.connected}?:route.connected.firstOrNull()
    // 28
    fun recoveryRoute(connected:Set<String>,userFallback:String?):String?=userFallback?.takeIf{it in connected}?:connected.firstOrNull()
    // 29
    fun createBackup(schema:Int,payload:ByteArray):Backup{require(schema>0);val digest=MessageDigest.getInstance("SHA-256").digest(payload).joinToString(""){"%02x".format(it)};return Backup(schema,payload.copyOf(),digest)}
    // 30
    fun validateBackup(backup:Backup,supportedSchema:Int):Boolean=backup.schema in 1..supportedSchema&&createBackup(backup.schema,backup.payload).sha256==backup.sha256
    // 31
    fun pendingShowChecks(required:Set<String>,checked:Set<String>):Set<String> =required-checked
    // 32
    fun doNotDisturbGuide():List<String> = listOf("Abra Configurações do Android","Entre em Notificações ou Modos e Rotinas","Ative Não perturbe durante a apresentação","Permita chamadas e alertas importantes","Desative Não perturbe ao terminar")
    // 33
    fun batteryWarning(percent:Int?,charging:Boolean):String?=when{percent==null||charging->null;percent<=10->"Bateria crítica";percent<=20->"Bateria baixa";else->null}
    // 34
    fun energySaverEnabled(percent:Int?,userEnabled:Boolean):Boolean=userEnabled||(percent!=null&&percent in 0..15)
    // 35
    fun pushUndo(history:List<Snapshot>,snapshot:Snapshot,limit:Int=30):List<Snapshot> =(history+snapshot).takeLast(limit.coerceIn(1,100))
    // 36
    fun selectAbSnapshot(useB:Boolean,a:Snapshot,b:Snapshot):Snapshot=if(useB)b else a
    // 37
    fun applyFaderCurve(raw:Int,curve:String):Float{val x=raw.coerceIn(0,127)/127f;return when(curve){"LOGARITHMIC"->sqrt(x);"EXPONENTIAL"->x*x;"S_CURVE"->x*x*(3f-2f*x);else->x}.coerceIn(0f,1f)}
    // 38
    fun faderIndex(bank:Int,fader:Int):Int?=if(bank !in 1..2||fader !in 1..4)null else(bank-1)*4+fader-1
    // 39
    fun interpolateScene(from:Float,to:Float,fraction:Float):Float{val t=fraction.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:0f;val smooth=t*t*(3f-2f*t);return from+(to-from)*smooth}
    // 40
    fun pedalDestination(action:String):String=action.takeIf{it in setOf("SUSTAIN","MASTER_VOLUME","MODULATION","AMBIENCE","LAYER_VOLUME")}?:"SUSTAIN"
    // 41
    fun padEffects(padIndex:Int,effects:List<LayerFxPreset>):LayerFxPreset?=effects.getOrNull(padIndex.coerceIn(0,15))?.normalized()
    // 42
    fun boundedMidiCapture(events:List<Midi>,maxEvents:Int=100_000):List<Midi> =events.takeLast(maxEvents.coerceIn(1,100_000)).toList()
    // 43
    fun normalizePcm(samples:FloatArray,targetPeak:Float=0.92f):FloatArray{val peak=samples.maxOfOrNull{abs(it)}?:0f;if(peak<=0.000001f)return samples.copyOf();val target=targetPeak.takeIf{it.isFinite()}?.coerceIn(0.1f,1f)?:0.92f;val gain=target/peak;return FloatArray(samples.size){(samples[it]*gain).coerceIn(-1f,1f)}}
    // 44
    fun normalizeLoop(startMs:Long,endMs:Long,speed:Float):Loop?{if(startMs<0L||endMs<=startMs)return null;return Loop(startMs,endMs,speed.takeIf{it.isFinite()}?.coerceIn(0.5f,2f)?:1f)}
    // 45
    fun tuningOffsetSemitones(referenceHz:Float):Float{val hz=referenceHz.takeIf{it.isFinite()}?.coerceIn(420f,460f)?:440f;return(12.0*(ln(hz.toDouble()/440.0)/ln(2.0))).toFloat()}
    // 46
    fun leftHandOrder(items:List<String>,leftHanded:Boolean):List<String> =if(leftHanded)items.reversed() else items.toList()
    // 47
    fun remoteSetlist(session:String,revision:Long,ids:List<String>):RemoteSetlist=RemoteSetlist(session.take(64),revision.coerceAtLeast(0L),ids.distinct().take(500))
    // 48
    fun stemExportPlan(layerCount:Int,sampleRate:Int,channels:Int):List<Stem>{val count=layerCount.coerceIn(1,8);val rate=sampleRate.takeIf{it in setOf(44100,48000,88200,96000)}?:48000;val ch=channels.coerceIn(1,2);return(0 until count).map{Stem(it,"SMK37-stem-${it+1}.wav",rate,ch)}}
    // 49
    fun searchOfflineHelp(query:String,entries:Map<String,String>):List<Pair<String,String>>{val q=query.trim().lowercase();if(q.isBlank())return emptyList();return entries.filter{(title,body)->q in title.lowercase()||q in body.lowercase()}.entries.map{it.key to it.value}.take(20)}
    // 50
    fun mayApplyUpdate(currentSchema:Int,targetSchema:Int,backupVerified:Boolean):Boolean=targetSchema<=currentSchema||backupVerified
}
