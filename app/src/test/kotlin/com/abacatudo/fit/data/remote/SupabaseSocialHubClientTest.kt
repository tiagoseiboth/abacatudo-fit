package com.abacatudo.fit.data.remote

import com.abacatudo.fit.data.local.StoredSupabaseSession
import com.abacatudo.fit.data.local.SupabaseRuntimeConfig
import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.EmailInviteOutcome
import com.abacatudo.fit.domain.model.InviteRelationshipState
import com.abacatudo.fit.domain.model.NotificationPreferences
import com.abacatudo.fit.domain.model.PrivacyConsentSettings
import com.abacatudo.fit.domain.model.WorkoutCategory
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SupabaseSocialHubClientTest {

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

    private fun buildClient(): SupabaseSocialHubClient {
        val transport = SupabaseFitClient(
            configProvider = {
                SupabaseRuntimeConfig(server.url("/").toString().trimEnd('/'), "sb_pub_test")
            },
            sessionProvider = {
                StoredSupabaseSession("jwt-1", "ref-1", 9999999999L, "u-1", "ana@abacatudo.com", "Ana")
            },
            okHttpClient = OkHttpClient.Builder().build(),
            requireHttps = false,
            nowEpochSecProvider = { 1000L },
        )
        return SupabaseSocialHubClient(transport)
    }

    @Test
    fun `fetchSocialSnapshot falls back when share_meals and meals_json columns are missing`() = runTest {
        val recordedPaths = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                synchronized(recordedPaths) { recordedPaths += p }
                return when {
                    p.startsWith("/rest/v1/social_profiles") && "share_meals" in p ->
                        MockResponse().setResponseCode(400).setBody("""{"code":"42703","message":"column share_meals does not exist"}""")
                    p.startsWith("/rest/v1/social_profiles") ->
                        MockResponse().setResponseCode(200).setBody("""[{"user_id":"u-1","display_name":"Ana","invite_code":"ABAC-111"}]""")
                    p.startsWith("/rest/v1/shared_results") && "meals_json" in p ->
                        MockResponse().setResponseCode(400).setBody("""{"code":"42703","message":"column meals_json does not exist"}""")
                    p.startsWith("/rest/v1/shared_results") ->
                        MockResponse().setResponseCode(200).setBody("""[{"user_id":"u-1","result_date":"2026-12-10","kcal_consumed":2000}]""")
                    p.startsWith("/rest/v1/") ->
                        MockResponse().setResponseCode(200).setBody("[]")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val res = buildClient().fetchSocialSnapshot()
        assertTrue(res is RemoteResult.Success)
        val snap = (res as RemoteResult.Success).data
        assertEquals(1, snap.profiles.size)
        assertEquals("Ana", snap.profiles.first().displayName)
        assertEquals(2000, snap.sharedResults.first().kcalConsumed)
        assertTrue(recordedPaths.any { it.startsWith("/rest/v1/social_profiles") && "share_meals" !in it })
        assertTrue(recordedPaths.any { it.startsWith("/rest/v1/shared_results") && "meals_json" !in it })
    }

    @Test
    fun `fetchWorkoutSnapshot parses workout_details_json and checkin groups`() = runTest {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val p = request.path.orEmpty()
                return when {
                    p.startsWith("/rest/v1/workout_checkins") -> MockResponse().setResponseCode(200).setBody(
                        """[{"id":"chk-1","user_id":"u-2","workout_date":"2026-12-10","category":"cardio","duration_min":35,"caption":"Esteira","photo_path":"u-2/chk-1.jpg","photo_source":"camera","is_retroactive":false,"workout_details_json":{"title":"Cardio HIIT","total_sets":4,"hide_loads":true,"exercises":[{"name":"Esteira","muscle_group":"Cardio","tracking_type":"duration_distance","sets":[{"duration_sec":600,"distance_km":1.8}]}]}}]""",
                    )
                    p.startsWith("/rest/v1/workout_checkin_groups") -> MockResponse().setResponseCode(200).setBody(
                        """[{"checkin_id":"chk-1","group_id":"grp-1","created_at":"2026-12-10T10:00:00Z"}]""",
                    )
                    p.startsWith("/rest/v1/") -> MockResponse().setResponseCode(200).setBody("[]")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val res = buildClient().fetchWorkoutSnapshot()
        assertTrue(res is RemoteResult.Success)
        val chk = (res as RemoteResult.Success).data.checkins.first()
        assertEquals(listOf("grp-1"), chk.groupIds)
        assertEquals("Cardio HIIT", chk.workoutDetails?.title)
        assertEquals(true, chk.workoutDetails?.hideLoads)
        assertEquals(1, chk.workoutDetails?.exercises?.size)
    }

    @Test
    fun `updateProfile handles legacy p_share_meals 404 cleanly`() = runTest {
        val client = buildClient()
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"code":"PGRST202","message":"Could not find the function"}"""))
        val blocked = client.updateProfile(
            "Ana",
            "Foco",
            null,
            PrivacyConsentSettings(shareMeals = false),
            NotificationPreferences(),
        )
        assertTrue(blocked is RemoteResult.Error)
        assertEquals(RemoteErrorKind.NOT_FOUND, (blocked as RemoteResult.Error).kind)
    }

    @Test
    fun `rpc actions, avatar storage, and error mapping work cleanly`() = runTest {
        val client = buildClient()

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"user_id":"u-2","display_name":"Bruno","relationship_state":"NONE"}"""))
        val preview = client.previewInviteCode("ABAC-99")
        assertEquals(InviteRelationshipState.NONE, (preview as RemoteResult.Success).data.relationshipState)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"outcome":"request_sent","masked_email":"b***@x.com"}"""))
        val emailRes = client.requestOrInviteByEmail("b@x.com")
        assertEquals(EmailInviteOutcome.REQUEST_SENT, (emailRes as RemoteResult.Success).data.outcome)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"g1","name":"Fit Club","invite_code":"GRP-1"}"""))
        val grpRes = client.createGroup("Fit Club", "Desc", "fitness")
        assertEquals("Fit Club", (grpRes as RemoteResult.Success).data.name)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"ch1","group_id":"g1","created_by":"u-1","title":"20 dias","target_count":20,"count_mode":"unique_days","start_date":"2026-12-01","end_date":"2026-12-30"}"""))
        val chRes = client.createGroupChallenge("g1", "20 dias", 20, ChallengeCountMode.UNIQUE_DAYS, "2026-12-01", "2026-12-30")
        assertEquals(20, (chRes as RemoteResult.Success).data.targetCount)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"m1","group_id":"g1","creator_id":"u-1","title":"Pernas","scheduled_date":"2026-12-10","scheduled_time":"19:00"}"""))
        val meetupRes = client.createWorkoutMeetup("g1", "Pernas", "2026-12-10", "19:00", "Smart", listOf("u-2"))
        assertEquals("Pernas", (meetupRes as RemoteResult.Success).data.title)

        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"message":"already_nudged_today"}"""))
        val nudgeErr = client.sendWorkoutNudge("g1", "u-2", "2026-12-10")
        assertTrue(nudgeErr is RemoteResult.Error)
        assertTrue((nudgeErr as RemoteResult.Error).messagePtBr.contains("cutucada hoje"))

        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"message":"invite_not_found"}"""))
        val invErr = client.previewInviteCode("BAD")
        assertFalse(invErr is RemoteResult.Success)
        assertEquals(RemoteErrorKind.NOT_FOUND, (invErr as RemoteResult.Error).kind)

        server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
        val upRes = client.uploadAvatar("users/u-1.jpg", byteArrayOf(1, 2, 3))
        assertEquals("users/u-1.jpg", (upRes as RemoteResult.Success).data)
        assertEquals("/storage/v1/object/avatars/users/u-1.jpg", server.takeRequest().let {
            server.takeRequest(); server.takeRequest(); server.takeRequest(); server.takeRequest(); server.takeRequest(); server.takeRequest(); server.takeRequest().path
        })

        server.enqueue(MockResponse().setResponseCode(200).setBody("ABC"))
        val dlRes = client.downloadAvatarBytes("users/u-1.jpg")
        assertArrayEquals("ABC".toByteArray(), (dlRes as RemoteResult.Success).data)
        assertEquals("/storage/v1/object/authenticated/avatars/users/u-1.jpg", server.takeRequest().path)
    }
}
