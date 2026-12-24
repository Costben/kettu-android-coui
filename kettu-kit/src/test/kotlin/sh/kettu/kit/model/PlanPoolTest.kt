package sh.kettu.kit.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PlanPoolTest {
    private val claude = PlanLimit("seven_day_claude", "7-day · Claude", 100.0, resetsAt = 200.0)
    private val gemini = PlanLimit("seven_day_gemini", "7-day · Gemini", 40.0, resetsAt = 200.0)

    private fun summary(vararg limits: PlanLimit) =
        FullestPlanLimit("pro1", limits.toList().poolReadings(100.0), limits.any { it.usedPercent == null })

    @Test
    fun partialExhaustionKeepsIndependentPools() {
        val result = summary(claude, gemini, PlanLimit("five_hour_gemini", "5-hour · Gemini", 60.0))
        assertEquals(mapOf("Claude" to 100, "Gemini" to 60), result.pools.associate { it.name to it.window.percent })
        assertFalse(result.allReached)
        assertEquals("Claude", result.alertScope)
        assertEquals("pro1 · Claude", result.alertLabel)
    }

    @Test
    fun antigravityPoolVariantsMergeWithinPoolAndKeepDistinctPoolsSeparate() {
        val result = summary(
            PlanLimit("seven_day_gemini", "7-day · Gemini Models", 40.0, resetsAt = 200.0),
            PlanLimit("five_hour_gemini", "5-hour · Gemini", 65.0, resetsAt = 200.0),
            PlanLimit("antigravity:seven_day_claude_gpt", "Weekly · Claude and GPT models", 100.0, resetsAt = 200.0),
            PlanLimit("five_hour_claude_gpt", "5-hour · Claude and GPT", 25.0, resetsAt = 200.0),
        )
        assertEquals(
            mapOf("Gemini" to 65, "Claude and GPT" to 100),
            result.pools.associate { it.name to it.window.percent },
        )
        assertFalse(result.allReached)
        assertEquals("Claude and GPT", result.alertScope)
    }

    @Test
    fun distinctVersionedAndCustomPoolsDoNotCollapseOrLeakModelIds() {
        val versioned = listOf(
            PlanLimit("seven_day_gemini_2_5", "7-day · Gemini 2.5", 40.0, resetsAt = 200.0),
            PlanLimit("seven_day_gemini_3", "7-day · Gemini 3", 90.0, resetsAt = 200.0),
        ).poolReadings(100.0)
        assertEquals(mapOf("Gemini 2.5" to 40, "Gemini 3" to 90), versioned.associate { it.name to it.window.percent })

        val labeledCustom = listOf(
            PlanLimit("claude_gpt_seven_day", "Claude and GPT · Weekly", 100.0, resetsAt = 200.0),
            PlanLimit("custom_gemini", "Gemini", 35.0, resetsAt = 200.0, models = listOf("gemini-2.5-pro")),
            PlanLimit("seven_day_alt", "Claude and GPT", 75.0, resetsAt = 200.0),
        ).poolReadings(100.0)
        assertEquals(
            mapOf("Claude and GPT" to 100, "Gemini" to 35),
            labeledCustom.associate { it.name to it.window.percent },
        )

        val barePeriodModels = listOf(
            PlanLimit("pool_a", "7-day", 45.0, resetsAt = 200.0, models = listOf("gemini-2.5-pro")),
            PlanLimit("pool_b", "7-day", 85.0, resetsAt = 200.0, models = listOf("claude-sonnet-4", "gpt-oss")),
        ).poolReadings(100.0)
        assertEquals(2, barePeriodModels.size)
        assertEquals(setOf(45, 85), barePeriodModels.map { it.window.percent }.toSet())
    }

    @Test
    fun multiplePartialExhaustedPoolsNameAllReachedPools() {
        val gpt = PlanLimit("seven_day_gpt", "7-day · GPT", 100.0, resetsAt = 200.0)
        val result = summary(claude, gemini, gpt)
        assertFalse(result.allReached)
        assertEquals("Claude, GPT", result.alertScope)

        val withUnknown = summary(claude, gemini.copy(usedPercent = null), gpt)
        assertFalse(withUnknown.allReached)
        assertEquals("Claude, GPT", withUnknown.alertScope)
    }

    @Test
    fun onlyKnownExhaustedPoolsTriggerPlanAlert() {
        val full = summary(claude, gemini.copy(state = PlanLimit.State.REACHED))
        assertTrue(full.allReached)
        assertNull(full.alertScope)
        assertFalse(summary(claude, gemini.copy(usedPercent = null)).allReached)
        assertFalse(summary(claude, gemini.copy(usedPercent = 100.0, resetsAt = null)).allReached)
        val reset = summary(claude, gemini.copy(usedPercent = 100.0, resetsAt = 99.0))
        assertFalse(reset.allReached)
        assertEquals("Claude", reset.alertScope)
    }

    @Test
    fun sharedPeriodsAndShorthandsRemainOnePool() {
        val result = summary(PlanLimit("five_hour", "5-hour", 70.0), PlanLimit("seven_day", "Weekly", 40.0))
        assertEquals(70, result.pools.single().window.percent)
        assertNull(result.alertScope)

        val shorthand = summary(PlanLimit("5h", "5-hour", 70.0), PlanLimit("7d", "7-day", 40.0))
        assertEquals(70, shorthand.pools.single().window.percent)
        assertNull(shorthand.alertScope)
    }

    @Test
    fun pickFullestPlanLimitPrefersFullyExhaustedAccountOnTie() {
        val partial = HostPlanSnapshot(
            hostId = "h1",
            agents = listOf(
                AgentStatus(
                    id = "antigravity~pro1",
                    name = "pro1",
                    state = "ready",
                    limits = listOf(claude, gemini),
                ),
            ),
        )
        val exhausted = HostPlanSnapshot(
            hostId = "h2",
            agents = listOf(
                AgentStatus(
                    id = "antigravity~pro2",
                    name = "pro2",
                    state = "ready",
                    limits = listOf(
                        claude,
                        gemini.copy(usedPercent = 100.0, state = PlanLimit.State.REACHED),
                    ),
                ),
            ),
        )
        val picked = pickFullestPlanLimit(listOf(partial, exhausted), nowMs = 100.0)
        assertEquals("pro2", picked?.label)
        assertTrue(picked?.allReached == true)
        assertNull(picked?.alertScope)
    }
}
