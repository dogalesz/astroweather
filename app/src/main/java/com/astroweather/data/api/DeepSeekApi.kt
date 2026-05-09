package com.astroweather.data.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface DeepSeekApi {
    @POST("v1/chat/completions")
    suspend fun complete(
        @Header("Authorization") auth: String,
        @Body request: DeepSeekRequest
    ): DeepSeekResponse
}

@JsonClass(generateAdapter = false)
data class DeepSeekRequest(
    val model: String = "deepseek-chat",
    val messages: List<DeepSeekMessage>,
    @Json(name = "max_tokens") val maxTokens: Int = 1200,
    val temperature: Double = 0.3,
    @Json(name = "response_format") val responseFormat: Map<String, String> = mapOf("type" to "json_object")
)

@JsonClass(generateAdapter = false)
data class DeepSeekMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = false)
data class DeepSeekResponse(
    val choices: List<DeepSeekChoice> = emptyList()
)

@JsonClass(generateAdapter = false)
data class DeepSeekChoice(
    val message: DeepSeekMessage? = null
)
