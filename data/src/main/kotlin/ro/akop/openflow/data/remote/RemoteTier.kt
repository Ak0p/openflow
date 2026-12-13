package ro.akop.openflow.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import ro.akop.openflow.core.stt.remote.RemoteTranscriber
import java.util.concurrent.TimeUnit

object RemoteTier {

    const val DEFAULT_MODEL = "whisper-1"

    /**
     * The base URL is injected, never hard-coded: the demo points it at Tailscale or the home
     * server, while CI and unit tests point it at MockWebServer.
     */
    fun create(
        baseUrl: String,
        apiKey: String? = null,
        model: String = DEFAULT_MODEL,
    ): RemoteTranscriber {
        val json = Json { ignoreUnknownKeys = true }

        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .apply {
                        if (!apiKey.isNullOrBlank()) {
                            header("Authorization", "Bearer $apiKey")
                        }
                    }
                    .build()
                chain.proceed(request)
            }
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl.ensureTrailingSlash())
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        return OpenAiRemoteTranscriber(
            api = retrofit.create(TranscriptionApi::class.java),
            model = model,
        )
    }

    private fun String.ensureTrailingSlash(): String = if (endsWith("/")) this else "$this/"
}
