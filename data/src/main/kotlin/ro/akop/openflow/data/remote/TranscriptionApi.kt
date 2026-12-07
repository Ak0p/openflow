package ro.akop.openflow.data.remote

import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.POST

/**
 * The OpenAI-compatible transcription endpoint. The same call works against OpenAI and against
 * a local faster-whisper server that exposes `/v1/audio/transcriptions`.
 */
interface TranscriptionApi {

    @POST("v1/audio/transcriptions")
    suspend fun transcribe(@Body body: MultipartBody): TranscriptionResponse
}

@Serializable
data class TranscriptionResponse(
    val text: String = "",
)
