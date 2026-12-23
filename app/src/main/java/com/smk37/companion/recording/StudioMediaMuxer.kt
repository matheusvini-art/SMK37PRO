package com.smk37.companion.recording

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.util.Locale

/** Encodes the engine's PCM WAV to AAC and merges it with the camera's silent H.264 MP4. */
object StudioMediaMuxer {
    fun createVideoWithInternalAudio(
        videoOnlyMp4: File,
        internalAudioWav: File,
        outputMp4: File,
        audioOffsetUs: Long
    ) {
        require(videoOnlyMp4.exists() && videoOnlyMp4.length() > 0) { "Vídeo da câmera não encontrado" }
        require(internalAudioWav.exists() && internalAudioWav.length() > 44) { "Áudio digital não encontrado" }

        val aacFile = File(outputMp4.parentFile, outputMp4.nameWithoutExtension + "_audio.m4a")
        try {
            encodeWavToAac(internalAudioWav, aacFile, audioOffsetUs.coerceAtLeast(0))
            mergeTracks(videoOnlyMp4, aacFile, outputMp4)
        } finally {
            aacFile.delete()
        }
    }

    private fun readWavFormat(file: File): Pair<Int, Int> {
        RandomAccessFile(file, "r").use { wav ->
            val header = ByteArray(44)
            wav.readFully(header)
            fun intAt(offset: Int): Int =
                (header[offset].toInt() and 0xff) or
                    ((header[offset + 1].toInt() and 0xff) shl 8) or
                    ((header[offset + 2].toInt() and 0xff) shl 16) or
                    ((header[offset + 3].toInt() and 0xff) shl 24)
            val channels = (header[22].toInt() and 0xff) or ((header[23].toInt() and 0xff) shl 8)
            val sampleRate = intAt(24)
            require(channels == 2) { "A engine precisa gerar áudio estéreo" }
            require(sampleRate in 8_000..192_000) { "Taxa de áudio inválida" }
            return sampleRate to channels
        }
    }

    private fun encodeWavToAac(wavFile: File, aacFile: File, offsetUs: Long) {
        val (sampleRate, channels) = readWavFormat(wavFile)
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, sampleRate, channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfoCompat.AAC_PROFILE_LC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024)
        }
        val encoder = MediaCodec.createEncoderByType(mime)
        val muxer = MediaMuxer(aacFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val info = MediaCodec.BufferInfo()
        var audioTrack = -1
        var muxerStarted = false
        var inputEos = false
        var outputEos = false
        var totalFramesSubmitted = 0L
        val pcmBytesPerFrame = channels * 2

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()
            RandomAccessFile(wavFile, "r").use { wav ->
                val pcmRemaining = (wav.length() - 44L).coerceAtLeast(0L)
                wav.seek(44L)
                var bytesFed = 0L
                while (!outputEos) {
                    if (!inputEos) {
                        val inputIndex = encoder.dequeueInputBuffer(10_000)
                        if (inputIndex >= 0) {
                            val inputBuffer = encoder.getInputBuffer(inputIndex)
                                ?: throw IllegalStateException("Buffer de entrada AAC indisponível")
                            inputBuffer.clear()
                            val remaining = pcmRemaining - bytesFed
                            if (remaining <= 0L) {
                                val pts = offsetUs + totalFramesSubmitted * 1_000_000L / sampleRate
                                encoder.queueInputBuffer(inputIndex, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputEos = true
                            } else {
                                val wanted = minOf(inputBuffer.remaining().toLong(), remaining).toInt()
                                val aligned = wanted - (wanted % pcmBytesPerFrame)
                                if (aligned <= 0) {
                                    encoder.queueInputBuffer(inputIndex, 0, 0, 0L, 0)
                                } else {
                                    val chunk = ByteArray(aligned)
                                    wav.readFully(chunk)
                                    inputBuffer.put(chunk)
                                    val frames = aligned / pcmBytesPerFrame
                                    val pts = offsetUs + totalFramesSubmitted * 1_000_000L / sampleRate
                                    encoder.queueInputBuffer(inputIndex, 0, aligned, pts, 0)
                                    bytesFed += aligned
                                    totalFramesSubmitted += frames
                                }
                            }
                        }
                    }

                    val outputIndex = encoder.dequeueOutputBuffer(info, 10_000)
                    when {
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) throw IllegalStateException("Formato AAC mudou mais de uma vez")
                            audioTrack = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outputIndex >= 0 -> {
                            val outputBuffer = encoder.getOutputBuffer(outputIndex)
                                ?: throw IllegalStateException("Buffer AAC de saída indisponível")
                            if (info.size > 0 && muxerStarted &&
                                (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                outputBuffer.position(info.offset)
                                outputBuffer.limit(info.offset + info.size)
                                muxer.writeSampleData(audioTrack, outputBuffer, info)
                            }
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputEos = true
                            encoder.releaseOutputBuffer(outputIndex, false)
                        }
                    }
                }
            }
        } finally {
            runCatching { encoder.stop() }
            encoder.release()
            if (muxerStarted) runCatching { muxer.stop() }
            muxer.release()
        }
    }

    private fun mergeTracks(videoFile: File, audioFile: File, outputFile: File) {
        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var started = false
        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)
            val videoTrackIn = findTrack(videoExtractor, "video/")
            val audioTrackIn = findTrack(audioExtractor, "audio/")
            require(videoTrackIn >= 0) { "O vídeo não contém uma faixa de imagem" }
            require(audioTrackIn >= 0) { "O áudio não foi codificado em AAC" }
            videoExtractor.selectTrack(videoTrackIn)
            audioExtractor.selectTrack(audioTrackIn)
            val videoTrackOut = muxer.addTrack(videoExtractor.getTrackFormat(videoTrackIn))
            val audioTrackOut = muxer.addTrack(audioExtractor.getTrackFormat(audioTrackIn))
            muxer.start()
            started = true

            val videoBuffer = ByteBuffer.allocate(4 * 1024 * 1024)
            val audioBuffer = ByteBuffer.allocate(256 * 1024)
            var videoHasSample = videoExtractor.sampleTime >= 0
            var audioHasSample = audioExtractor.sampleTime >= 0
            while (videoHasSample || audioHasSample) {
                val takeVideo = videoHasSample && (!audioHasSample ||
                    videoExtractor.sampleTime <= audioExtractor.sampleTime)
                val extractor = if (takeVideo) videoExtractor else audioExtractor
                val buffer = if (takeVideo) videoBuffer else audioBuffer
                val trackOut = if (takeVideo) videoTrackOut else audioTrackOut
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) {
                    if (takeVideo) videoHasSample = false else audioHasSample = false
                } else {
                    val extractorFlags = extractor.sampleFlags
                    require((extractorFlags and MediaExtractor.SAMPLE_FLAG_ENCRYPTED) == 0) {
                        "Não é possível mesclar uma faixa de mídia criptografada"
                    }
                    var bufferFlags = 0
                    if ((extractorFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        bufferFlags = bufferFlags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                    }
                    if ((extractorFlags and MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
                        bufferFlags = bufferFlags or MediaCodec.BUFFER_FLAG_PARTIAL_FRAME
                    }
                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                    val sampleInfo = MediaCodec.BufferInfo().apply {
                        set(0, size, pts, bufferFlags)
                    }
                    buffer.position(0)
                    buffer.limit(size)
                    muxer.writeSampleData(trackOut, buffer, sampleInfo)
                    if (takeVideo) videoHasSample = videoExtractor.advance() else audioHasSample = audioExtractor.advance()
                }
            }
        } finally {
            if (started) runCatching { muxer.stop() }
            muxer.release()
            videoExtractor.release()
            audioExtractor.release()
        }
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.lowercase(Locale.US).startsWith(prefix)) return i
        }
        return -1
    }

    private object MediaCodecInfoCompat {
        const val AAC_PROFILE_LC = 2
    }
}
