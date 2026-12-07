package ro.akop.openflow.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ro.akop.openflow.core.stt.remote.RemoteFailure
import java.io.File

class OpenAiRemoteTranscriberTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `sends a multipart request and returns the trimmed text`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"text":"  salut lume  "}"""),
        )

        val transcriber = RemoteTier.create(server.url("/").toString())
        val audio = tempWav()
        val result = transcriber.transcribe(audio, "ro").getOrThrow()

        assertEquals("salut lume", result.text)
        assertEquals("cloud-whisper-1", result.engineId)
        assertEquals(audio.length(), result.bytesUp)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v1/audio/transcriptions", request.path)

        val body = request.body.readUtf8()
        assertTrue(body.contains("name=\"file\""))
        assertTrue(body.contains("name=\"model\""))
        assertTrue(body.contains("whisper-1"))
        assertTrue(body.contains("name=\"language\""))
        assertTrue(body.contains("ro"))
    }

    @Test
    fun `omits the language part when no language is known`() = runTest {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "application/json")
                .setBody("""{"text":"hello"}"""),
        )

        RemoteTier.create(server.url("/").toString()).transcribe(tempWav(), null).getOrThrow()

        val body = server.takeRequest().body.readUtf8()
        assertFalse(body.contains("name=\"language\""))
    }

    @Test
    fun `maps a rejected key to Unauthorized`() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":"bad key"}"""))

        val failure = RemoteTier.create(server.url("/").toString())
            .transcribe(tempWav(), null)
            .exceptionOrNull()

        assertTrue(failure is RemoteFailure.Unauthorized)
    }

    @Test
    fun `maps a 503 to a retryable server error`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).setBody("busy"))

        val failure = RemoteTier.create(server.url("/").toString())
            .transcribe(tempWav(), null)
            .exceptionOrNull()

        assertTrue(failure is RemoteFailure.ServerError)
        assertEquals(503, (failure as RemoteFailure.ServerError).code)
    }

    @Test
    fun `maps a 400 to a terminal rejection`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"bad audio"}"""))

        val failure = RemoteTier.create(server.url("/").toString())
            .transcribe(tempWav(), null)
            .exceptionOrNull()

        assertTrue(failure is RemoteFailure.Rejected)
    }

    private fun tempWav(): File = File.createTempFile("openflow-clip", ".wav").apply {
        deleteOnExit()
        writeBytes(ByteArray(2_048) { 1 })
    }
}
