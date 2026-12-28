package com.example.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Records studio-grade uncompressed PCM WAV voice samples for voice cloning,
 * analyzing loudness, duration, and clipping in real time so users get cleaner clones.
 */
class VoiceCloneRecorder(private val context: Context) {
    private val sampleDir = File(context.filesDir, "voice_samples").apply { mkdirs() }

    private var audioRecord: AudioRecord? = null
    private var recordingThread: Thread? = null
    @Volatile private var recordingFlag = false
    private var activeFile: File? = null
    private var activeIndex: Int = 0
    private var activeSampleRate: Int = 44_100
    private var startMillis: Long = 0L
    private var activePlayer: MediaPlayer? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingIndex = MutableStateFlow(-1)
    val recordingIndex: StateFlow<Int> = _recordingIndex.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _samples = MutableStateFlow<List<VoiceSampleTake>>(emptyList())
    val samples: StateFlow<List<VoiceSampleTake>> = _samples.asStateFlow()

    private val _playingIndex = MutableStateFlow(-1)
    val playingIndex: StateFlow<Int> = _playingIndex.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(takeIndex: Int, onError: (String) -> Unit) {
        stopPlayback()
        if (recordingFlag) {
            stopRecording()
        }

        val candidateRates = intArrayOf(44_100, 24_000, 16_000)
        var chosenRate = 16_000
        var minBuf = 0
        var recorder: AudioRecord? = null

        for (rate in candidateRates) {
            val bufSize = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (bufSize > 0) {
                val attempt = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        rate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        (bufSize * 2).coerceAtLeast(8192)
                    )
                }.getOrNull()
                if (attempt != null && attempt.state == AudioRecord.STATE_INITIALIZED) {
                    recorder = attempt
                    chosenRate = rate
                    minBuf = (bufSize * 2).coerceAtLeast(8192)
                    break
                } else {
                    attempt?.release()
                }
            }
        }

        if (recorder == null) {
            onError("Could not initialize microphone for voice sample recording.")
            return
        }

        val file = File(sampleDir, "aria_clone_take_${takeIndex}.wav")
        if (file.exists()) file.delete()

        activeFile = file
        activeIndex = takeIndex
        activeSampleRate = chosenRate
        audioRecord = recorder
        recordingFlag = true
        startMillis = System.currentTimeMillis()
        _isRecording.value = true
        _recordingIndex.value = takeIndex
        _elapsedMs.value = 0L
        _liveLevel.value = 0f

        recordingThread = Thread {
            var totalBytes = 0L
            var peakSample = 0
            var rmsSum = 0.0
            var rmsChunks = 0
            var clippedCount = 0

            try {
                FileOutputStream(file).use { fos ->
                    // Placeholder 44-byte WAV header, rewritten cleanly when stopped
                    fos.write(ByteArray(44))
                    val readBuf = ByteArray(minBuf)
                    recorder.startRecording()

                    while (recordingFlag) {
                        val read = recorder.read(readBuf, 0, readBuf.size)
                        if (read > 0) {
                            fos.write(readBuf, 0, read)
                            totalBytes += read

                            val shortCount = read / 2
                            var sumSq = 0.0
                            for (i in 0 until shortCount) {
                                val lo = readBuf[i * 2].toInt() and 0xFF
                                val hi = readBuf[i * 2 + 1].toInt()
                                val sample = (hi shl 8) or lo
                                val signed = sample.toShort().toInt()
                                val a = abs(signed)
                                if (a > peakSample) peakSample = a
                                if (a >= 32_200) clippedCount++
                                sumSq += signed.toDouble() * signed.toDouble()
                            }
                            if (shortCount > 0) {
                                val chunkRms = sqrt(sumSq / shortCount) / 32_768.0
                                rmsSum += chunkRms
                                rmsChunks++
                                _liveLevel.value = (chunkRms * 4.5).toFloat().coerceIn(0f, 1f)
                            }
                            _elapsedMs.value = System.currentTimeMillis() - startMillis
                        }
                    }
                    fos.flush()
                }
                writeWavHeader(file, activeSampleRate, totalBytes)
                val durationMs = (totalBytes.toDouble() / (activeSampleRate * 2.0) * 1000.0).toLong()
                val peak = (peakSample / 32_768f).coerceIn(0f, 1f)
                val avg = if (rmsChunks > 0) (rmsSum / rmsChunks).toFloat() else 0f
                val clipped = clippedCount > (totalBytes / 2) / 500 // > 0.2% clipped samples

                val take = VoiceSampleTake(
                    index = activeIndex,
                    filePath = file.absolutePath,
                    durationMs = durationMs,
                    peakLevel = peak,
                    avgLevel = avg,
                    clipped = clipped
                )
                _samples.value = (_samples.value.filterNot { it.index == activeIndex } + take)
                    .sortedBy { it.index }
            } catch (e: Exception) {
                Log.e(TAG, "Voice clone recording failed", e)
                file.delete()
                onError("Recording failed: ${e.localizedMessage ?: "Unknown audio error"}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                audioRecord = null
                recordingFlag = false
                _isRecording.value = false
                _recordingIndex.value = -1
                _liveLevel.value = 0f
            }
        }.also { it.start() }
    }

    fun stopRecording() {
        recordingFlag = false
    }

    fun playSample(take: VoiceSampleTake, onFinished: () -> Unit = {}) {
        stopPlayback()
        val f = File(take.filePath)
        if (!f.exists()) return
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(f.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onFinished()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onFinished()
                    true
                }
                prepare()
                start()
            }
            activePlayer = mp
            _playingIndex.value = take.index
        } catch (e: Exception) {
            Log.e(TAG, "Failed playing sample", e)
            stopPlayback()
        }
    }

    fun stopPlayback() {
        _playingIndex.value = -1
        runCatching { activePlayer?.stop() }
        runCatching { activePlayer?.release() }
        activePlayer = null
    }

    fun deleteSample(takeIndex: Int) {
        if (_playingIndex.value == takeIndex) stopPlayback()
        val existing = _samples.value.firstOrNull { it.index == takeIndex }
        if (existing != null) {
            runCatching { File(existing.filePath).delete() }
        }
        _samples.value = _samples.value.filterNot { it.index == takeIndex }
    }

    fun clearAllSamples() {
        stopPlayback()
        if (recordingFlag) stopRecording()
        _samples.value.forEach { runCatching { File(it.filePath).delete() } }
        sampleDir.listFiles()?.forEach { runCatching { it.delete() } }
        _samples.value = emptyList()
    }

    suspend fun getSampleFiles(): List<File> = withContext(Dispatchers.IO) {
        _samples.value.mapNotNull { take ->
            val f = File(take.filePath)
            if (f.exists() && f.length() > 1024L) f else null
        }
    }

    fun release() {
        stopRecording()
        stopPlayback()
    }

    private fun writeWavHeader(file: File, sampleRate: Int, pcmDataLength: Long) {
        val totalDataLen = pcmDataLength + 36L
        val channels = 1
        val byteRate = sampleRate * channels * 2
        val header = ByteArrayOutputStream(44)
        header.write("RIFF".toByteArray(Charsets.US_ASCII))
        header.write(intLE(totalDataLen.toInt()))
        header.write("WAVE".toByteArray(Charsets.US_ASCII))
        header.write("fmt ".toByteArray(Charsets.US_ASCII))
        header.write(intLE(16)) // PCM chunk size
        header.write(shortLE(1)) // PCM format = 1
        header.write(shortLE(channels.toShort()))
        header.write(intLE(sampleRate))
        header.write(intLE(byteRate))
        header.write(shortLE((channels * 2).toShort())) // block align
        header.write(shortLE(16)) // bits per sample
        header.write("data".toByteArray(Charsets.US_ASCII))
        header.write(intLE(pcmDataLength.toInt()))

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header.toByteArray())
        }
    }

    private fun intLE(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun shortLE(value: Short): ByteArray =
        ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()

    companion object {
        private const val TAG = "VoiceCloneRecorder"
    }
}
