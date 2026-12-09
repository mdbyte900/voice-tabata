package com.voicetabata.app

import com.voicetabata.app.speech.TranscriptAccumulator
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptAccumulatorTest {

    @Test
    fun accumulatesMultipleFinalSegmentsAcrossPauses() {
        val acc = TranscriptAccumulator()
        acc.onPartial("give me an 8 minute")
        assertEquals("give me an 8 minute", acc.currentTranscript())

        acc.commitSegment("give me an 8 minute core tabata")
        assertEquals("give me an 8 minute core tabata", acc.currentTranscript())

        acc.onPartial("with planks and")
        assertEquals("give me an 8 minute core tabata with planks and", acc.currentTranscript())

        acc.commitSegment("with planks and mountain climbers")
        assertEquals(
            "give me an 8 minute core tabata with planks and mountain climbers",
            acc.currentTranscript()
        )
    }

    @Test
    fun flushPartialPreservesWordsWhenTimeoutOccurs() {
        val acc = TranscriptAccumulator()
        acc.commitSegment("20 on 10 off")
        acc.onPartial("8 rounds burpees and squats")

        acc.flushPartial()
        assertEquals("20 on 10 off 8 rounds burpees and squats", acc.currentTranscript())
    }

    @Test
    fun ignoresDuplicateConsecutiveSegmentsAndResetsCleanly() {
        val acc = TranscriptAccumulator()
        acc.commitSegment("burpees")
        acc.commitSegment("burpees")
        acc.commitSegment("   ")
        assertEquals("burpees", acc.currentTranscript())

        acc.reset()
        assertEquals("", acc.currentTranscript())
    }
}
