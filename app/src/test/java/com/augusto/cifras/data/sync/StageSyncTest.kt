package com.augusto.cifras.data.sync

import android.app.Application
import com.augusto.cifras.domain.model.CommentLine
import com.augusto.cifras.domain.model.Section
import com.augusto.cifras.domain.model.SectionType
import com.augusto.cifras.domain.model.SongContent
import java.net.Socket
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class StageSyncTest {
    @Test
    fun parsesTypedAddress() {
        assertEquals("192.168.0.12" to 40123, StageSync.parseAddress(" 192.168.0.12:40123 "))
        assertNull(StageSync.parseAddress("192.168.0.12"))
        assertNull(StageSync.parseAddress("tablet:40123"))
        assertNull(StageSync.parseAddress("192.168.0.12:99999"))
    }

    @Test
    fun aStuckFollowerDoesNotHoldTheOthers() = runBlocking {
        val leader = StageSync(RuntimeEnvironment.getApplication())
        val follower = StageSync(RuntimeEnvironment.getApplication())
        leader.startLeading()
        val port = leader.port!!
        // Conectado mas sem ler nada, como um aparelho que saiu do Wi-Fi: a conexão dele enche.
        val stuck = Socket("127.0.0.1", port).apply { receiveBufferSize = 1024 }
        withTimeout(5_000) { leader.followers.first { it == 1 } }
        follower.follow("127.0.0.1", port)
        withTimeout(5_000) { leader.followers.first { it == 2 } }

        val big = SongContent(sections = listOf(Section(SectionType.OTHER, null, listOf(CommentLine("x".repeat(2_000_000))))))
        for (i in 1..20) {
            leader.publish(StageMessage(title = "Música $i", content = big))
            withTimeout(5_000) { follower.received.first { it?.title == "Música $i" } }
        }

        follower.stop()
        assertNull(follower.received.value)
        withTimeout(10_000) { leader.followers.first { it == 1 } }
        stuck.close()
        leader.stop()
    }
}
