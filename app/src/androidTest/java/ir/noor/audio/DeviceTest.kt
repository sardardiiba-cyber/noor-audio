package ir.noor.audio

import android.content.ComponentName
import android.net.Uri
import android.os.SystemClock
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ir.noor.audio.download.DownloadKind
import ir.noor.audio.download.DownloadRequest
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.download.PublicStorage
import ir.noor.audio.player.NoorPlaybackService
import ir.noor.audio.player.PlaybackStore
import ir.noor.audio.player.QueueItem
import ir.noor.audio.player.SleepTimer
import ir.noor.audio.player.toMediaItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Runs on an emulator in CI: real playback, background playback, sleep timer and downloading. */
@RunWith(AndroidJUnit4::class)
class DeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app get() = instrumentation.targetContext.applicationContext as NoorApplication

    private fun silentWav(name: String, seconds: Int): File {
        val rate = 8000
        val data = rate * 2 * seconds
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray())
        header.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(data)
        return File(app.cacheDir, name).apply { writeBytes(header.array() + ByteArray(data)) }
    }

    private fun <T> onMain(block: () -> T): T {
        var value: T? = null
        instrumentation.runOnMainSync { value = block() }
        @Suppress("UNCHECKED_CAST")
        return value as T
    }

    private fun waitFor(what: String, timeoutMs: Long = 15_000, condition: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < end) {
            if (condition()) return
            SystemClock.sleep(200)
        }
        throw AssertionError("Timed out waiting for: $what")
    }

    @Test
    fun playsInBackgroundHonoursSleepTimerAndRemembersQueue() {
        val items = listOf(silentWav("one.wav", 60), silentWav("two.wav", 60)).map {
            val uri = Uri.fromFile(it).toString()
            QueueItem(uri, uri, it.name)
        }
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        val future = onMain {
            MediaController.Builder(app, SessionToken(app, ComponentName(app, NoorPlaybackService::class.java))).buildAsync()
        }
        val controller = future.get()
        SystemClock.sleep(1500) // let the service finish restoring
        onMain {
            controller.setMediaItems(items.map { it.toMediaItem() })
            controller.prepare()
            controller.play()
        }
        waitFor("playback starts") { onMain { controller.isPlaying } }

        onMain { controller.seekToNext() }
        waitFor("next track") { onMain { controller.currentMediaItemIndex == 1 && controller.isPlaying } }

        scenario.close() // screen gone
        SystemClock.sleep(2000)
        assertTrue("audio must continue without the screen", onMain { controller.isPlaying })
        assertTrue(onMain { controller.currentPosition } > 1000)

        SleepTimer.startMillis(2000)
        waitFor("sleep timer pauses") { onMain { !controller.playWhenReady } }

        waitFor("queue saved") { runBlocking { PlaybackStore(app).load() }.queue.size == 2 }
        assertEquals(1, runBlocking { PlaybackStore(app).load() }.index)
        onMain { controller.clearMediaItems(); MediaController.releaseFuture(future) }
    }

    @Test
    fun playlistsCanBeCreatedEditedAndDeleted() = runBlocking {
        val repository = app.playlists
        val suffix = System.currentTimeMillis()
        val name = "NOOR CI $suffix"
        val firstTracks = listOf("content://noor.test/one", "content://noor.test/two")
        val editedTracks = listOf("content://noor.test/two", "content://noor.test/three")

        assertTrue(repository.create(name, firstTracks))
        try {
            assertTrue(!repository.create(name.uppercase(), firstTracks))
            val concurrentName = "$name concurrent"
            val concurrentResults = coroutineScope {
                (0 until 5).map { async { repository.create(concurrentName, firstTracks) } }.awaitAll()
            }
            assertEquals(1, concurrentResults.count { it })
            val created = repository.playlists.first().first { it.name == name }
            assertEquals(firstTracks, created.trackUris)
            assertTrue(repository.update(created.id, "$name edited", editedTracks))
            val edited = repository.playlists.first().first { it.id == created.id }
            assertEquals("$name edited", edited.name)
            assertEquals(editedTracks, edited.trackUris)
            assertTrue(!repository.update(created.id, " ", editedTracks))
        } finally {
            repository.playlists.first()
                .filter { it.name == name || it.name == "$name edited" || it.name == "$name concurrent" }
                .forEach { repository.delete(it.id) }
        }
    }

    @Test
    fun downloadsOverHttpsIntoPublicFolder() {
        val request = DownloadRequest(
            "device-test", "https://raw.githubusercontent.com/sardardiiba-cyber/noor-audio/main/catalog.json",
            "device test", DownloadKind.FILE, "noor-device-test.json", 1
        )
        runBlocking { app.downloads.enqueue(request) }
        var status = DownloadStatus.QUEUED
        waitFor("download completes", 90_000) {
            val record = runBlocking { app.downloads.records.first() }.first { it.sourceId == "device-test" }
            status = record.status
            status == DownloadStatus.COMPLETED || status == DownloadStatus.FAILED
        }
        assertEquals(DownloadStatus.COMPLETED, status)
        val record = runBlocking { app.downloads.records.first() }.first { it.sourceId == "device-test" }
        assertTrue(PublicStorage.exists(app, record.localUri))
        runBlocking { app.downloads.delete(record.id) }
        assertTrue(!PublicStorage.exists(app, record.localUri))
    }
}
