package sh.kettu.android.ui.composer

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import sh.kettu.android.app.KettuStrings

class ComposerVideoAttachmentValidationTest {

    private lateinit var prevLocale: String

    @BeforeEach
    fun setUp() {
        prevLocale = KettuStrings.currentLocale
        KettuStrings.currentLocale = "en"
    }

    @AfterEach
    fun tearDown() {
        KettuStrings.currentLocale = prevLocale
    }

    @Test
    fun `media mode accepts mp4 video without transcoding`() {
        val mp4Header = byteArrayOf(
            0x00, 0x00, 0x00, 0x18,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00, 0x00, 0x02, 0x00,
        )
        validatePickedAttachmentMetadata(
            fileName = "demo.mp4",
            reportedMime = "video/mp4",
            reportedSizeBytes = mp4Header.size.toLong(),
            mode = AttachmentPickMode.MEDIA,
        )
        val (bytes, mime, name) = preparePickedAttachmentBytes(
            bytes = mp4Header,
            reportedMime = "video/mp4",
            fileName = "demo.mp4",
            mode = AttachmentPickMode.MEDIA,
        )
        assertArrayEquals(mp4Header, bytes)
        assertEquals("video/mp4", mime)
        assertEquals("demo.mp4", name)
    }

    @Test
    fun `media mode infers video mime from extension and magic bytes when provider reports octet-stream`() {
        val raw = byteArrayOf(1, 2, 3, 4)
        assertEquals(
            "video/quicktime",
            resolveAttachmentMimeType(raw, "application/octet-stream", "clip.MOV", "application/octet-stream"),
        )
        assertEquals(
            "video/webm",
            resolveAttachmentMimeType(raw, null, "clip.webm", "application/octet-stream"),
        )
        assertEquals(
            "video/x-matroska",
            resolveAttachmentMimeType(raw, "application/octet-stream", "clip.mkv", "application/octet-stream"),
        )

        val mp4NoExt = byteArrayOf(
            0x00, 0x00, 0x00, 0x14,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            'm'.code.toByte(), 'p'.code.toByte(), '4'.code.toByte(), '2'.code.toByte(),
        )
        val (_, mime, _) = preparePickedAttachmentBytes(
            bytes = mp4NoExt,
            reportedMime = "application/octet-stream",
            fileName = "100001234",
            mode = AttachmentPickMode.MEDIA,
        )
        assertEquals("video/mp4", mime)
    }

    @Test
    fun `media mode rejects non-media files and oversized videos`() {
        val pdfErr = assertThrows(AttachmentValidationException::class.java) {
            validatePickedAttachmentMetadata(
                fileName = "report.pdf",
                reportedMime = "application/pdf",
                reportedSizeBytes = 1024L,
                mode = AttachmentPickMode.MEDIA,
            )
        }
        assertEquals(AttachmentFailureReason.UNSUPPORTED_TYPE, pdfErr.reason)

        val unknownErr = assertThrows(AttachmentValidationException::class.java) {
            preparePickedAttachmentBytes(
                bytes = "hello".toByteArray(),
                reportedMime = "application/octet-stream",
                fileName = "notes.bin",
                mode = AttachmentPickMode.MEDIA,
            )
        }
        assertEquals(AttachmentFailureReason.UNSUPPORTED_TYPE, unknownErr.reason)

        val sizeErr = assertThrows(AttachmentValidationException::class.java) {
            validatePickedAttachmentMetadata(
                fileName = "huge.mp4",
                reportedMime = "video/mp4",
                reportedSizeBytes = MAX_ATTACHMENT_BYTES.toLong() + 1L,
                mode = AttachmentPickMode.MEDIA,
            )
        }
        assertEquals(AttachmentFailureReason.TOO_LARGE, sizeErr.reason)
    }

    @Test
    fun `image mode still rejects videos`() {
        val err = assertThrows(AttachmentValidationException::class.java) {
            validatePickedAttachmentMetadata(
                fileName = "clip.mp4",
                reportedMime = "video/mp4",
                reportedSizeBytes = 1024L,
                mode = AttachmentPickMode.IMAGE,
            )
        }
        assertEquals(AttachmentFailureReason.UNSUPPORTED_TYPE, err.reason)
    }
}
