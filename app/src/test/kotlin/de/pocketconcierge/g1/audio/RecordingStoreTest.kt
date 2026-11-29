package de.pocketconcierge.g1.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecordingStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun finishedRecordingsAreQueuedUntilDeleted() {
        val st = RecordingStore(tmp.root)
        val w = st.start("g1-aaaaaaaaaaaa")
        w.write(ShortArray(16000) { it.toShort() })
        st.finish(w)
        assertEquals(listOf("g1-aaaaaaaaaaaa"), st.pending())
        assertEquals(32000, st.data("g1-aaaaaaaaaaaa").size)
        st.delete("g1-aaaaaaaaaaaa")
        assertTrue(st.pending().isEmpty())
    }

    @Test fun littleEndianPcm() {
        val st = RecordingStore(tmp.root)
        val w = st.start("g1-bbbbbbbbbbbb")
        w.write(shortArrayOf(0x0102))
        st.finish(w)
        val d = st.data("g1-bbbbbbbbbbbb")
        assertEquals(0x02, d[0].toInt()); assertEquals(0x01, d[1].toInt())
    }

    @Test fun ids() {
        assertTrue(Regex("^g1-[0-9a-f]{12}$").matches(RecordingStore.newId()))
        assertEquals(1, RecordingStore.chunks(0))
        assertEquals(1, RecordingStore.chunks(64000))
        assertEquals(2, RecordingStore.chunks(64001))
        assertEquals(0, RecordingStore.CHUNK % 2)
    }
}
