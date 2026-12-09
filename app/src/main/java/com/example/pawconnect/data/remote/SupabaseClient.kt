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

    // Used by the tables: null fields are left out when inserting, so the database fills in
    // IDs (PR0001, O0001 ...), default values and calculated columns.
    @OptIn(ExperimentalSerializationApi::class)
    private val tableJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    // Table queries (same style as BiteSavers): SupabaseClient.client.from("products").select { ... }
    val client by lazy {
        createSupabaseClient(
            supabaseUrl = SUPABASE_URL,
            supabaseKey = SUPABASE_KEY
        ) {
            defaultSerializer = KotlinXSerializer(tableJson)
            // Send the logged-in person's token, so the database security rules (RLS) know who is asking.
            // Refreshed automatically shortly before it expires (about every hour).
            accessToken = { AuthTokenRefresher.validAccessToken() ?: SUPABASE_KEY }
            install(Postgrest) // Postgrest is the engine that handles table queries
            install(Storage)
        }
    }

    // ---- Used by Member 1's login / register (Supabase Auth) ----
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
