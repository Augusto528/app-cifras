package com.augusto.cifras.data.sync

import com.augusto.cifras.data.backup.BackupException
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SetlistShareTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun onlyWhoReadTheCodeGetsTheFile() {
        val source = tmp.newFile().apply { writeBytes(ByteArray(300_000) { it.toByte() }) }
        val target = File(tmp.root, "recebido.zip")
        SetlistShare(source, "127.0.0.1").use { share ->
            SetlistShare.receive(share.code, target)
            assertArrayEquals(source.readBytes(), target.readBytes())
            assertThrows(BackupException::class.java) { SetlistShare.receive(share.code + "x", target) }
            assertFalse(target.exists())
        }
        assertThrows(BackupException::class.java) { SetlistShare.receive("https://exemplo.com", target) }
    }
}
