package com.example.pawconnect.data.remote

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json

object SupabaseClient {
    const val SUPABASE_URL = "https://qwqoikjsrkyafwkxsjin.supabase.co"
    const val SUPABASE_KEY = "sb_publishable_H3oLP35j4v91Cc6RqyzJ1Q_yk7Dgt6p"

    @OptIn(ExperimentalSerializationApi::class)
    private val tableJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    val client by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_KEY
        ) {
            defaultSerializer = KotlinXSerializer(tableJson)

            accessToken = { AuthTokenRefresher.validAccessToken() ?: SUPABASE_KEY }
            install(Postgrest)
            install(Storage)
        }
    }

    val jsonConfig = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    val httpClient = HttpClient(Android) {
        install(ContentNegotiation) {
            json(jsonConfig)
        }
        defaultRequest {
            header("apikey", SUPABASE_KEY)
            contentType(ContentType.Application.Json)
        }
    }
}
