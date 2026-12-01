package com.commercepyq.library

import com.commercepyq.library.data.storage.FileHashUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FileHashUtilsTest {

    @Test
    fun detectsIdenticalFilesBySha256Hash() {
        val bytesA = "%PDF-1.4 sample accountancy question paper".toByteArray()
        val bytesB = "%PDF-1.4 sample accountancy question paper".toByteArray()
        val bytesC = "%PDF-1.4 different economics question paper".toByteArray()

        assertEquals(FileHashUtils.computeSha256(bytesA), FileHashUtils.computeSha256(bytesB))
        assertNotEquals(FileHashUtils.computeSha256(bytesA), FileHashUtils.computeSha256(bytesC))
    }

    @Test
    fun preservesOriginalPdfExtensionAndSanitizesUnsafeChars() {
        assertEquals("Accountancy_2021.pdf", FileHashUtils.sanitizeFilename("Accountancy_2021.pdf"))
        assertEquals("paper_01.pdf", FileHashUtils.sanitizeFilename("folder/paper_01"))
        assertEquals("Business_Studies", FileHashUtils.sanitizePathSegment("Business Studies"))
    }
}
