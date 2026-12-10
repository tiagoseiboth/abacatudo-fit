package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.ChallengeCountMode
import com.abacatudo.fit.domain.model.GroupChallenge
import com.abacatudo.fit.domain.model.GroupMemberItem
import com.abacatudo.fit.domain.model.GroupRole
import com.abacatudo.fit.domain.model.RankingCriterion
import com.abacatudo.fit.domain.model.RankingPeriod
import com.abacatudo.fit.domain.model.SharedDailyResult
import com.abacatudo.fit.domain.model.SocialProfile
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutCheckin
import com.abacatudo.fit.domain.model.WorkoutOverrideStatus
import com.abacatudo.fit.domain.model.WorkoutRankingCriterion
import com.abacatudo.fit.domain.model.WorkoutSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SocialCalculatorsTest {

    private fun member(uid: String, name: String) = GroupMemberItem(
        groupId = "g1",
        profile = SocialProfile(userId = uid, displayName = name),
        role = GroupRole.MEMBER,
        joinedAtIso = "2026-12-01T00:00:00Z",
    )

    @Test
    fun `GroupRankingCalculator ranks across criteria, nulls rank for members without data, and aggregates stats`() {
        val today = LocalDate.of(2026, 12, 10)
        val members = listOf(
            member("u1", "Ana"),
            member("u2", "Bruno"),
            member("u3", "Carlos"),
        )
        val results = listOf(
            // Ana: janela atual (Dec 4..10) 2 dias, media 85%, streak 2d; anterior (Nov 27..Dec 3) 60% -> evolucao +25
            SharedDailyResult("u1", "2026-12-01", kcalConsumed = 2000, waterConsumedMl = 2000, adherencePercent = 60.0, goalsMetCount = 1, goalsEvaluatedCount = 2, mealEntryCount = 2, updatedAtEpochMs = 100L),
            SharedDailyResult("u1", "2026-12-09", kcalConsumed = 1900, waterConsumedMl = 2500, adherencePercent = 80.0, goalsMetCount = 2, goalsEvaluatedCount = 2, mealEntryCount = 3, updatedAtEpochMs = 200L),
            SharedDailyResult("u1", "2026-12-10", kcalConsumed = 1950, waterConsumedMl = 2500, adherencePercent = 90.0, goalsMetCount = 3, goalsEvaluatedCount = 3, mealEntryCount = 4, updatedAtEpochMs = 300L),
            // Bruno: janela atual 1 dia 100%, streak 1d, 6 metas, 10 registros
            SharedDailyResult("u2", "2026-12-10", kcalConsumed = 2100, waterConsumedMl = 3000, adherencePercent = 100.0, goalsMetCount = 6, goalsEvaluatedCount = 6, mealEntryCount = 10, updatedAtEpochMs = 400L),
        )

        val (bestRows, stats) = GroupRankingCalculator.calculateRanking(
            members = members,
            results = results,
            period = RankingPeriod.WEEKLY,
            criterion = RankingCriterion.BEST_RESULT,
            today = today,
        )
        assertEquals(1, bestRows[0].rank)
        assertEquals("u1", bestRows[0].member.profile.userId)
        assertEquals(2, bestRows[1].rank)
        assertEquals("u2", bestRows[1].member.profile.userId)
        assertNull(bestRows[2].rank)
        assertFalse(bestRows[2].hasRealData)

        assertEquals(2, stats.activeMembersCount)
        assertEquals(3, stats.totalMembersCount)
        assertEquals(3, stats.totalLoggedDays)
        assertEquals(11, stats.totalGoalsMet)
        assertEquals(8000, stats.totalWaterMl)

        val (accRows, _) = GroupRankingCalculator.calculateRanking(members, results, RankingPeriod.WEEKLY, RankingCriterion.ACCUMULATED, today)
        assertEquals("u2", accRows.first().member.profile.userId)

        val (evoRows, _) = GroupRankingCalculator.calculateRanking(members, results, RankingPeriod.WEEKLY, RankingCriterion.EVOLUTION, today)
        assertEquals("u1", evoRows.first().member.profile.userId)
        assertEquals(25.0, evoRows.first().evolutionDeltaPercent ?: 0.0, 0.01)

        val (recRows, _) = GroupRankingCalculator.calculateRanking(members, results, RankingPeriod.WEEKLY, RankingCriterion.RECORD_COUNT, today)
        assertEquals("u1", recRows.first().member.profile.userId)
    }

    @Test
    fun `WorkoutStreakCalculator preserves streak across REST override and ranks workout criteria`() {
        val today = LocalDate.of(2026, 12, 10) // Thursday (dayOfWeek = 4)
        // Mon=1, Tue=2, Wed=3 (REST), Thu=4
        val schedule = WorkoutSchedule(userId = "u1", plannedWeekdays = setOf(1, 2, 3, 4))
        val overrides = mapOf("2026-12-09" to WorkoutOverrideStatus.REST)
        val dates = setOf("2026-12-07", "2026-12-08", "2026-12-10")

        val streak = WorkoutStreakCalculator.computeLongestStreak(dates, schedule, overrides, today)
        assertEquals(3, streak)

        val members = listOf(member("u1", "Ana"), member("u2", "Bruno"), member("u3", "Carlos"))
        val checkins = listOf(
            WorkoutCheckin("c1", "u1", "2026-12-07", WorkoutCategory.STRENGTH),
            WorkoutCheckin("c2", "u1", "2026-12-08", WorkoutCategory.CARDIO),
            WorkoutCheckin("c3", "u1", "2026-12-10", WorkoutCategory.STRENGTH),
            WorkoutCheckin("c4", "u2", "2026-12-10", WorkoutCategory.RUNNING),
            WorkoutCheckin("c5", "u2", "2026-12-10", WorkoutCategory.MOBILITY),
            WorkoutCheckin("c6", "u2", "2026-12-10", WorkoutCategory.STRENGTH),
            WorkoutCheckin("c7", "u2", "2026-12-10", WorkoutCategory.SPORT),
        )
        val schedules = mapOf(
            "u1" to schedule,
            "u2" to WorkoutSchedule("u2", plannedWeekdays = setOf(1, 2, 3, 4)),
        )
        val ovMap = mapOf("u1" to overrides)

        val byTrainedDays = WorkoutStreakCalculator.computeGroupWorkoutRanking(
            members, checkins, schedules, ovMap, RankingPeriod.WEEKLY, WorkoutRankingCriterion.TRAINED_DAYS, today,
        )
        assertEquals("u1", byTrainedDays[0].member.profile.userId)
        assertEquals(3, byTrainedDays[0].trainedDays)
        assertEquals(100.0, byTrainedDays[0].scheduleAdherencePercent ?: 0.0, 0.01)
        assertNull(byTrainedDays[2].rank)

        val byTotalCheckins = WorkoutStreakCalculator.computeGroupWorkoutRanking(
            members, checkins, schedules, ovMap, RankingPeriod.WEEKLY, WorkoutRankingCriterion.TOTAL_CHECKINS, today,
        )
        assertEquals("u2", byTotalCheckins[0].member.profile.userId)
        assertEquals(4, byTotalCheckins[0].totalCheckins)

        val byAdherence = WorkoutStreakCalculator.computeGroupWorkoutRanking(
            members, checkins, schedules, ovMap, RankingPeriod.WEEKLY, WorkoutRankingCriterion.SCHEDULE_ADHERENCE, today,
        )
        assertEquals("u1", byAdherence[0].member.profile.userId)
    }

    @Test
    fun `computeChallengeProgress distinguishes UNIQUE_DAYS and TOTAL_CHECKINS`() {
        val members = listOf(member("u1", "Ana"), member("u2", "Bruno"))
        val checkins = listOf(
            WorkoutCheckin("c1", "u1", "2026-12-08", WorkoutCategory.STRENGTH),
            WorkoutCheckin("c2", "u1", "2026-12-08", WorkoutCategory.CARDIO),
            WorkoutCheckin("c3", "u1", "2026-12-09", WorkoutCategory.STRENGTH),
            WorkoutCheckin("c4", "u2", "2026-12-09", WorkoutCategory.RUNNING),
        )
        val uniqueCh = GroupChallenge("ch1", "g1", "u1", "Desafio", 2, ChallengeCountMode.UNIQUE_DAYS, "2026-12-01", "2026-12-31")
        val uniqueRes = WorkoutStreakCalculator.computeChallengeProgress(uniqueCh, members, checkins)
        assertEquals(2, uniqueRes[0].currentCount)
        assertTrue(uniqueRes[0].completed)

        val totalCh = uniqueCh.copy(countMode = ChallengeCountMode.TOTAL_CHECKINS, targetCount = 3)
        val totalRes = WorkoutStreakCalculator.computeChallengeProgress(totalCh, members, checkins)
        assertEquals(3, totalRes[0].currentCount)
        assertTrue(totalRes[0].completed)
    }
}
