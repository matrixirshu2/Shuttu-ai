package com.shuttu.ai.voice

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import java.io.File

/** Audio voice notes, kept in the app's private storage. */
class Recorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private val dir = File(context.filesDir, "voice").apply { mkdirs() }

    fun notes(): List<File> = dir.listFiles()?.sortedBy { it.name }.orEmpty()

    fun start(): Boolean {
        WakeService.pause()
        val file = File(dir, "${System.currentTimeMillis()}.m4a")
        @Suppress("DEPRECATION")
        val r = MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            true
        } catch (e: Exception) {
            r.release()
            file.delete()
            WakeService.resume()
            false
        }
    }

    fun stop() {
        val r = recorder ?: return
        recorder = null
        // stop() throws if nothing was captured; drop that empty file.
        runCatching { r.stop() }.onFailure { notes().lastOrNull()?.delete() }
        r.release()
        WakeService.resume()
    }

    fun play(file: File) {
        player?.release()
        player = runCatching {
            MediaPlayer().apply { setDataSource(file.absolutePath); prepare(); start() }
        }.getOrNull()
    }

    fun close() {
        stop()
        player?.release()
        player = null
    }
}
