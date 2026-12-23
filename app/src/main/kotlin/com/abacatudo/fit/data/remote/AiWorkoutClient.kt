package com.abacatudo.fit.data.remote

import com.abacatudo.fit.domain.calc.GeneratedWorkoutPlan
import com.abacatudo.fit.domain.calc.OfflineWorkoutGenerator
import com.abacatudo.fit.domain.calc.WorkoutGeneratorRequest
import com.abacatudo.fit.domain.model.Exercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** Cliente híbrido: chama o Worker Cloudflare `/api/ai/generate-workout` com timeout de 12s e fallback offline automático. */
class AiWorkoutClient(
    private val endpointUrl: String = DEFAULT_ENDPOINT,
    private val isOnline: () -> Boolean = { true },
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun generatePlan(
        request: WorkoutGeneratorRequest,
        catalog: List<Exercise>,
        accessToken: String?,
    ): GeneratedWorkoutPlan = withContext(Dispatchers.IO) {
        if (!isOnline()) {
            return@withContext OfflineWorkoutGenerator.generate(
                request,
                catalog,
                "Sem internet — ficha gerada no modo offline inteligente.",
            )
        }
        if (accessToken.isNullOrBlank()) {
            return@withContext OfflineWorkoutGenerator.generate(request, catalog)
        }
        runCatching {
            val body = json.encodeToString(request).toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url(endpointUrl)
                .post(body)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    503 -> OfflineWorkoutGenerator.generate(
                        request,
                        catalog,
                        "IA em nuvem aguardando chave Gemini — gerado no modo offline inteligente.",
                    )
                    429 -> OfflineWorkoutGenerator.generate(
                        request,
                        catalog,
                        "Limite diário da IA atingido — gerado no modo offline inteligente.",
                    )
                    in 200..299 -> {
                        val raw = resp.body.string()
                        val parsed = json.decodeFromString(GeneratedWorkoutPlan.serializer(), raw)
                        if (parsed.days.isEmpty()) OfflineWorkoutGenerator.generate(request, catalog) else parsed
                    }
                    else -> OfflineWorkoutGenerator.generate(
                        request,
                        catalog,
                        "Serviço de IA indisponível agora — gerado no modo offline inteligente.",
                    )
                }
            }
        }.getOrElse {
            OfflineWorkoutGenerator.generate(
                request,
                catalog,
                "Falha de conexão ou timeout — gerado no modo offline inteligente.",
            )
        }
    }

    companion object {
        const val DEFAULT_ENDPOINT = "https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout"

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
