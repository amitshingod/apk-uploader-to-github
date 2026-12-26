package com.example

import com.example.data.ApkMetadataExtractor
import com.example.data.github.GitHubUploader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class ApkUploaderUnitTest {

    @Test
    fun normalizeRepoPath_validAndInvalidCases() {
        assertEquals("apps/MyApp.apk", GitHubUploader.normalizeRepoPath("/apps/MyApp.apk"))
        assertEquals("apps/MyApp.apk", GitHubUploader.normalizeRepoPath("apps//MyApp.apk/"))
        assertEquals("releases/v1/My App.apk", GitHubUploader.normalizeRepoPath("  releases\\v1\\My App.apk  "))
        assertEquals("MyApp.apk", GitHubUploader.normalizeRepoPath("MyApp.apk"))
        assertNull(GitHubUploader.normalizeRepoPath(""))
        assertNull(GitHubUploader.normalizeRepoPath("   ///  "))
        assertNull(GitHubUploader.normalizeRepoPath("../secret/MyApp.apk"))
        assertNull(GitHubUploader.normalizeRepoPath("apps/./MyApp.apk"))
    }

    @Test
    fun formatFileSize_formatsKbAndMbCleanly() {
        assertEquals("Unknown size", ApkMetadataExtractor.formatFileSize(0L))
        assertEquals("10.0 KB", ApkMetadataExtractor.formatFileSize(10_240L))
        assertEquals("1.00 MB", ApkMetadataExtractor.formatFileSize(1_048_576L))
        assertEquals("24.50 MB", ApkMetadataExtractor.formatFileSize((24.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun chunkedBase64_matchesSingleShotEncodingExactly() {
        val chunkSize = 3 * 16 * 1024 // Exact same 48 KB chunk size as StreamingGitHubPutBody
        val testSizes = listOf(1, 2, 3, 4, 49_151, 49_152, 49_153, 120_005)
        for (size in testSizes) {
            val data = ByteArray(size) { ((it * 31 + 7) and 0xFF).toByte() }
            val expected = Base64.getEncoder().encodeToString(data)

            val streamed = StringBuilder()
            var offset = 0
            while (offset < data.size) {
                val len = minOf(chunkSize, data.size - offset)
                val slice = data.copyOfRange(offset, offset + len)
                streamed.append(Base64.getEncoder().encodeToString(slice))
                offset += len
            }

            assertEquals("Mismatch for size $size", expected, streamed.toString())
            val expectedLength = ((size.toLong() + 2L) / 3L) * 4L
            assertEquals("Length formula mismatch for size $size", expectedLength, streamed.length.toLong())
        }
    }
}
