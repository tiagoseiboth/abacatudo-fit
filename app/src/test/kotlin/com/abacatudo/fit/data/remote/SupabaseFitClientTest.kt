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

    @Test
    fun `signUp stores session and displayName on immediate signup and invokes ensure_my_profile`() = runTest {
        var saved: StoredSupabaseSession? = null
        val client = SupabaseFitClient(
            configProvider = { SupabaseRuntimeConfig(server.url("/").toString().trimEnd('/'), "sb_pub_test") },
            sessionProvider = { saved },
            onSessionUpdated = { saved = it },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
            nowEpochSecProvider = { 1000L },
        )

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"access_token":"jwt-new","refresh_token":"ref-new","expires_in":3600,"user":{"id":"u-99","email":"novo@abacatudo.com","user_metadata":{"display_name":"Tiago"}}}""",
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"u-99"}"""))

        val res = client.signUp("novo@abacatudo.com", "123456", "Tiago")
        assertTrue(res is RemoteResult.Success)
        val outcome = (res as RemoteResult.Success).data
        assertFalse(outcome.requiresEmailConfirmation)
        assertEquals("Tiago", outcome.session.displayName)
        assertEquals("jwt-new", saved?.accessToken)

        val signupReq = server.takeRequest()
        assertEquals("/auth/v1/signup", signupReq.path)
        assertTrue(signupReq.body.readUtf8().contains("display_name"))

        val profileReq = server.takeRequest()
        assertEquals("/rest/v1/rpc/ensure_my_profile", profileReq.path)
    }

    @Test
    fun `signUp handles email confirmation mode when access_token is absent`() = runTest {
        var saved: StoredSupabaseSession? = null
        val client = SupabaseFitClient(
            configProvider = { SupabaseRuntimeConfig(server.url("/").toString().trimEnd('/'), "sb_pub_test") },
            sessionProvider = { saved },
            onSessionUpdated = { saved = it },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
        )

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"u-confirm","email":"conf@abacatudo.com"}"""))
        val res = client.signUp("conf@abacatudo.com", "123456", "Maria")
        assertTrue(res is RemoteResult.Success)
        val outcome = (res as RemoteResult.Success).data
        assertTrue(outcome.requiresEmailConfirmation)
        assertEquals("u-confirm", outcome.session.userId)
        assertEquals(null, saved)
    }

    @Test
    fun `refreshSessionIfNeeded rotates expiring token and ignores 500 while signaling 400 expiry`() = runTest {
        var current = StoredSupabaseSession("expiring-jwt", "ref-1", 1200L, "u-1", "a@b.com", "Tiago")
        var expiredCalled = 0
        val client = SupabaseFitClient(
            configProvider = { SupabaseRuntimeConfig(server.url("/").toString().trimEnd('/'), "sb_pub_test") },
            sessionProvider = { current },
            onSessionUpdated = { current = it },
            onSessionExpired = { expiredCalled += 1 },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
            nowEpochSecProvider = { 1000L },
        )

        // 1) 500 transiente não dispara expiração
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":"temp"}"""))
        assertFalse(client.refreshSessionIfNeeded(minRemainingSec = 600L))
        assertEquals(0, expiredCalled)

        // 2) Refresh OK preserva displayName e atualiza token
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"access_token":"rotated-jwt","refresh_token":"ref-2","expires_in":3600,"user":{"id":"u-1","email":"a@b.com"}}""",
            ),
        )
        assertTrue(client.refreshSessionIfNeeded(minRemainingSec = 600L))
        assertEquals("rotated-jwt", current.accessToken)
        assertEquals("Tiago", current.displayName)
        assertEquals(0, expiredCalled)

        // 3) 400 sinaliza expiração para flag de reautenticação sem desconectar automaticamente
        current = current.copy(expiresAtEpochSec = 1100L)
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"invalid_grant"}"""))
        assertFalse(client.refreshSessionIfNeeded(minRemainingSec = 600L))
        assertEquals(1, expiredCalled)
    }

    @Test
    fun `sendPasswordRecovery posts email to auth recover endpoint`() = runTest {
        val client = buildClient(session = null)
        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))

        val res = client.sendPasswordRecovery("atleta@abacatudo.com")
        assertTrue(res is RemoteResult.Success)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/auth/v1/recover", req.path)
        assertTrue(req.body.readUtf8().contains("atleta@abacatudo.com"))
    }

    @Test
    fun `resendSignupConfirmation posts signup type to auth resend endpoint`() = runTest {
        val client = buildClient(session = null)
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"messageId":"m-1"}"""))

        val res = client.resendSignupConfirmation("novo@abacatudo.com")
        assertTrue(res is RemoteResult.Success)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/auth/v1/resend", req.path)
        val body = req.body.readUtf8()
        assertTrue(body.contains("\"type\":\"signup\""))
        assertTrue(body.contains("novo@abacatudo.com"))
    }
}
