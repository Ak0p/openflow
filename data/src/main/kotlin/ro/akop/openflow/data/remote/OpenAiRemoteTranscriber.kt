package ro.akop.openflow.data.remote

import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import ro.akop.openflow.core.stt.remote.RemoteFailure
import ro.akop.openflow.core.stt.remote.RemoteTranscriber
import ro.akop.openflow.core.stt.remote.RemoteTranscription
import java.io.File
import java.io.IOException

class OpenAiRemoteTranscriber(
    private val api: TranscriptionApi,
    private val model: String,
) : RemoteTranscriber {

    override suspend fun transcribe(audio: File, language: String?): Result<RemoteTranscription> {
        val startedAt = System.nanoTime()

        return try {
            val response = api.transcribe(buildBody(audio, language))
            Result.success(
                RemoteTranscription(
                    text = response.text.trim(),
                    engineId = "cloud-$model",
                    latencyMs = (System.nanoTime() - startedAt) / 1_000_000,
                    bytesUp = audio.length(),
                    bytesDown = response.text.toByteArray().size.toLong(),
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Throwable) {
            Result.failure(failure.toRemoteFailure())
        }
    }

    private fun buildBody(audio: File, language: String?): MultipartBody {
        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", audio.name, audio.asRequestBody("audio/wav".toMediaType()))
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "json")

        // Omitting the field means "detect the language"; an empty string is not the same thing.
        if (!language.isNullOrBlank()) {
            builder.addFormDataPart("language", language)
        }
        return builder.build()
    }

    private fun Throwable.toRemoteFailure(): RemoteFailure = when (this) {
        is RemoteFailure -> this
        is HttpException -> when {
            code() == 401 || code() == 403 -> RemoteFailure.Unauthorized()
            code() in 400..499 -> RemoteFailure.Rejected(
                code = code(),
                detail = runCatching { response()?.errorBody()?.string() }.getOrNull(),
            )

            else -> RemoteFailure.ServerError(code())
        }

        is IOException -> RemoteFailure.Network(this)
        else -> RemoteFailure.Network(this)
    }
}
