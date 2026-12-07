package ro.akop.openflow.core.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InMemoryTranscriptRepositoryTest {

    @Test
    fun `keeps newest transcripts first`() = runTest {
        val repository = InMemoryTranscriptRepository()

        repository.add(transcript(id = "older", createdAt = 1_000))
        repository.add(transcript(id = "newer", createdAt = 2_000))

        assertEquals(listOf("newer", "older"), repository.transcripts.first().map { it.id })
    }

    @Test
    fun `deletes by id`() = runTest {
        val repository = InMemoryTranscriptRepository()
        repository.add(transcript(id = "a", createdAt = 1))
        repository.add(transcript(id = "b", createdAt = 2))

        repository.delete("b")

        assertEquals(listOf("a"), repository.transcripts.first().map { it.id })
        assertNull(repository.observe("b").first())
    }

    @Test
    fun `applying a remote text keeps the draft and marks the transcript enhanced`() = runTest {
        val repository = InMemoryTranscriptRepository()
        repository.add(transcript(id = "a", createdAt = 1))

        repository.applyRemote(
            id = "a",
            text = "refined text",
            engineId = "cloud-large",
            latencyMs = 900,
            bytesUp = 2048,
            bytesDown = 512,
        )

        val updated = repository.transcripts.first().single()
        assertEquals("text a", updated.text)
        assertEquals("refined text", updated.refinedText)
        assertEquals("refined text", updated.displayText)
        assertEquals(SyncState.ENHANCED, updated.syncState)
        assertEquals(2048, updated.bytesUp)
    }

    private fun transcript(id: String, createdAt: Long) = Transcript(
        id = id,
        text = "text $id",
        createdAt = createdAt,
        durationMs = 1_000,
    )
}
