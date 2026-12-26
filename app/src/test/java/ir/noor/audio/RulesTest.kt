package ir.noor.audio

import ir.noor.audio.catalog.CatalogException
import ir.noor.audio.catalog.CatalogParser
import ir.noor.audio.core.Format
import ir.noor.audio.data.AudioFileTypes
import ir.noor.audio.data.LocalTrack
import ir.noor.audio.data.TrackCodec
import ir.noor.audio.download.DownloadCodec
import ir.noor.audio.download.DownloadKind
import ir.noor.audio.download.DownloadRecord
import ir.noor.audio.download.DownloadStatus
import ir.noor.audio.download.FileNames
import ir.noor.audio.download.ResumeRules
import ir.noor.audio.player.QueueCodec
import ir.noor.audio.player.QueueItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private fun catalog(items: String) = """{"version":1,"updatedAt":"2026-12-26","items":[$items]}"""

    @Test
    fun parsesValidItemsAndSkipsUnsafeOnes() {
        val parsed = CatalogParser.parse(
            catalog(
                """{"id":"a","title":"A","type":"audio","url":"https://example.org/a.mp3","future":true},
                   {"id":"b","title":"B","type":"audio","url":"http://example.org/b.mp3"},
                   {"id":"c","title":"C","type":"page","content":"متن"},
                   {"id":"a","title":"duplicate","type":"page","content":"x"},
                   {"id":"d","title":"draft","type":"page","content":"x","published":false},
                   {"id":"e","title":"unknown","type":"video","url":"https://example.org/v"}"""
            )
        )
        assertEquals(listOf("a", "c"), parsed.items.map { it.id })
        assertEquals(3, parsed.skipped)
    }

    @Test
    fun ordersItemsAndMapsCategoryIds() {
        val parsed = CatalogParser.parse(
            """{"version":1,"categories":[{"id":"k","title":"کتاب","order":1}],"items":[
                {"id":"2","title":"two","type":"page","content":"x","order":2,"category":"k"},
                {"id":"1","title":"one","type":"page","content":"x","order":1}]}"""
        )
        assertEquals(listOf("1", "2"), parsed.items.map { it.id })
        assertEquals(listOf("کتاب"), parsed.categories)
    }

    @Test
    fun rejectsBrokenCatalogs() {
        listOf(
            "not json",
            """{"items":[]}""",
            """{"version":1}""",
            catalog("""{"id":"b","title":"B","url":"http://insecure"}""")
        ).forEach { raw -> assertThrows(CatalogException::class.java) { CatalogParser.parse(raw) } }
        assertTrue(CatalogParser.parse(catalog("")).items.isEmpty())
    }

    @Test
    fun audioDetectionHandlesProvidersWithMissingMimeTypes() {
        assertTrue(AudioFileTypes.isAudio("audio/mpeg", "track.bin"))
        assertTrue(AudioFileTypes.isAudio("", "lecture.MP3"))
        assertTrue(AudioFileTypes.isAudio("application/octet-stream", "voice.m4a"))
        assertTrue(AudioFileTypes.isAudio("", "recording.flac"))
        assertTrue(!AudioFileTypes.isAudio("", "cover.jpg"))
        assertTrue(!AudioFileTypes.isAudio("video/mp4", "clip.mp4"))
    }

    @Test
    fun fileNamesAreSafeAndUnique() {
        assertEquals("passwd", FileNames.sanitize("../../etc/passwd"))
        assertEquals("a_b.mp3", FileNames.sanitize("a:b.mp3"))
        assertEquals("درس اول.mp3", FileNames.forDownload("", "درس اول", "https://x.org/f/abc.mp3?k=1", DownloadKind.AUDIO))
        assertEquals("book.pdf", FileNames.forDownload("book", "t", "https://x.org/get", DownloadKind.PDF))
        assertEquals("a (3).mp3", FileNames.unique("a.mp3", listOf("A.mp3", "a (2).mp3")))
        assertTrue(FileNames.sanitize("x".repeat(300) + ".mp3").length <= 100)
    }

    @Test
    fun resumeDecisions() {
        assertEquals(ResumeRules.Action.Append(1000), ResumeRules.decide(100, 206, "bytes 100-999/1000", 900))
        assertEquals(ResumeRules.Action.Discard, ResumeRules.decide(100, 206, "bytes 0-999/1000", 1000))
        assertEquals(ResumeRules.Action.Restart(1000), ResumeRules.decide(100, 200, null, 1000))
        assertEquals(ResumeRules.Action.AlreadyComplete, ResumeRules.decide(1000, 416, "bytes */1000", 0))
        assertEquals(ResumeRules.Action.ServerError, ResumeRules.decide(0, 404, null, 0))
    }

    @Test
    fun savedDataRoundTrips() {
        val track = LocalTrack("content://a", "عنوان", "گوینده", 1000, 2000, 3, "file:///a.jpg")
        assertEquals(listOf(track), TrackCodec.decode(TrackCodec.encode(listOf(track))))
        val item = QueueItem("id", "https://x/a.mp3", "t")
        assertEquals(listOf(item), QueueCodec.decode(QueueCodec.encode(listOf(item))))
        val record = DownloadRecord("1", "s", "https://x/a", "t", DownloadKind.PDF, "a.pdf", status = DownloadStatus.PAUSED, downloaded = 5)
        assertEquals(listOf(record), DownloadCodec.decode(DownloadCodec.encode(listOf(record))))
        assertTrue(TrackCodec.decode("broken").isEmpty())
    }

    @Test
    fun persianFormatting() {
        assertEquals("۰۱:۰۵", Format.time(65_000))
        assertEquals("۱:۰۰:۰۰", Format.time(3_600_000))
        assertEquals("۱٫۵ مگابایت", Format.size(1_572_864))
        assertEquals(Format.searchKey("كتاب علي"), Format.searchKey("کتاب علی"))
    }
}
