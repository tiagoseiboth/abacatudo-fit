package com.abacatudo.fit.data.remote

import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.SupabaseRuntimeConfig
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SharedWorkoutExerciseDetail
import com.abacatudo.fit.domain.model.SharedWorkoutSetDetail
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SupabaseFitClientTest {

    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    private fun buildClient(
        session: StoredSupabaseSession? = StoredSupabaseSession("jwt-1", "ref-1", 9999999999L, "u-1", "a@b.com"),
        onSessionUpdated: (StoredSupabaseSession) -> Unit = {},
    ): SupabaseFitClient {
        return SupabaseFitClient(
            configProvider = {
                SupabaseRuntimeConfig("${server.url("/").toString().trimEnd('/')}/rest/v1/", "sb_pub_test")
            },
            sessionProvider = { session },
            onSessionUpdated = { onSessionUpdated(it) },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
            nowEpochSecProvider = { 1000L },
        )
    }

    @Test
    fun `createWorkoutCheckin refreshes JWT on 401 and falls back cleanly on PGRST202`() = runTest {
        var current = StoredSupabaseSession("expired-jwt", "ref-1", 9999999999L, "u-1", "a@b.com")
        val client = SupabaseFitClient(
            configProvider = { SupabaseRuntimeConfig(server.url("/").toString().trimEnd('/'), "sb_pub_test") },
            sessionProvider = { current },
            onSessionUpdated = { current = it },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
        )

        // 1) 401 -> 2) refresh token -> 3) RPC 11 args retorna PGRST202 -> 4) fallback 10 args 200
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"JWT expired"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"access_token":"fresh-jwt","refresh_token":"ref-2","expires_in":3600,"user":{"id":"u-1","email":"a@b.com"}}"""))
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"code":"PGRST202","message":"Could not find function"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"chk-1"}"""))

        val res = client.createWorkoutCheckin(
            id = "chk-1",
            workoutDate = "2026-12-10",
            category = WorkoutCategory.STRENGTH,
            durationMin = 45,
            caption = "Treino A",
            photoPath = "u-1/chk-1.jpg",
            photoSource = WorkoutPhotoSource.CAMERA,
            exifTakenAtIso = null,
            isRetroactive = false,
            groupIds = listOf("g-1"),
            workoutDetails = SharedWorkoutDetails(
                title = "Treino A",
                totalSets = 1,
                exercises = listOf(SharedWorkoutExerciseDetail("Supino", sets = listOf(SharedWorkoutSetDetail(weightKg = 60.0, reps = 10)))),
            ),
        )
        assertTrue(res is RemoteResult.Success)
        assertTrue((res as RemoteResult.Success).data.usedLegacyFallback)
        assertEquals("fresh-jwt", current.accessToken)
    }

    @Test
    fun `createWorkoutCheckin sends p_workout_details on 11-arg RPC and uploads backup objects with apikey`() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"chk-2"}"""))
        val client = buildClient()
        val res = client.createWorkoutCheckin(
            id = "chk-2",
            workoutDate = "2026-12-10",
            category = WorkoutCategory.MOBILITY,
            durationMin = 20,
            caption = "Mobilidade",
            photoPath = "u-1/chk-2.jpg",
            photoSource = WorkoutPhotoSource.GALLERY,
            exifTakenAtIso = null,
            isRetroactive = false,
            groupIds = listOf("g-1"),
            workoutDetails = SharedWorkoutDetails(
                title = "Mobilidade",
                totalSets = 1,
                exercises = listOf(SharedWorkoutExerciseDetail("Gato-Vaca", sets = listOf(SharedWorkoutSetDetail(reps = 10)))),
            ),
        )
        assertTrue(res is RemoteResult.Success)
        assertFalse((res as RemoteResult.Success).data.usedLegacyFallback)
        val req1 = server.takeRequest()
        assertEquals("sb_pub_test", req1.getHeader("apikey"))
        assertTrue(req1.body.readUtf8().contains("p_workout_details"))

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"Key":"fit-user-backups/u-1/manifest.json"}"""))
        val upRes = client.uploadBackupObject("u-1/manifest.json", "{}".toByteArray(), "application/json")
        assertTrue(upRes is RemoteResult.Success)
        val req2 = server.takeRequest()
        assertEquals("/storage/v1/object/fit-user-backups/u-1/manifest.json", req2.path)
        assertEquals("true", req2.getHeader("x-upsert"))
    }
}
