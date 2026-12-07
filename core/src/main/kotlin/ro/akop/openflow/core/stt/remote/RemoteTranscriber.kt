package ro.akop.openflow.core.stt.remote

import java.io.File

data class RemoteTranscription(
    val text: String,
    val engineId: String,
    val latencyMs: Long,
    val bytesUp: Long,
    val bytesDown: Long,
)

/**
 * The cloud tier. Separate from [ro.akop.openflow.core.stt.TranscriptionEngine] because the
 * transport is different: a file goes out, text comes back, and the call can fail in ways the
 * sync worker has to classify (retry vs give up).
 */
interface RemoteTranscriber {
    suspend fun transcribe(audio: File, language: String?): Result<RemoteTranscription>
}

sealed class RemoteFailure(message: String, cause: Throwable? = null) : Exception(message, cause) {

    /** DNS, timeouts, no route — worth retrying later. */
    class Network(cause: Throwable) : RemoteFailure("The server is unreachable", cause)

    /** Bad or missing key — retrying with the same credentials is pointless. */
    class Unauthorized : RemoteFailure("The server rejected the credentials")

    /** 4xx: the audio or the request is wrong; a retry will fail the same way. */
    class Rejected(val code: Int, val detail: String?) :
        RemoteFailure("The server rejected the audio ($code)")

    /** 5xx: the server is having a bad day; retry with backoff. */
    class ServerError(val code: Int) : RemoteFailure("The server failed ($code)")
}
