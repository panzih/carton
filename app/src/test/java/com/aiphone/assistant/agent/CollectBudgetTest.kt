package com.aiphone.assistant.agent

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * collect 的 20 秒预算要扣除暂停时间（#12），以及 pagesDone → executed 的判定（#10）。
 */
class CollectBudgetTest {

    @Test
    fun `暂停时间从 collect 预算里扣除`() {
        assertFalse(AgentLimits.collectBudgetExceeded(elapsedMs = 25_000, pausedMs = 20_000))
        assertTrue(AgentLimits.collectBudgetExceeded(elapsedMs = 41_000, pausedMs = 20_000))
        assertTrue(AgentLimits.collectBudgetExceeded(elapsedMs = 20_001, pausedMs = 0))
        assertFalse(AgentLimits.collectBudgetExceeded(elapsedMs = 20_000, pausedMs = 0))
    }

    @Test
    fun `只有真的滚动了页面才算 collect 执行过`() {
        assertTrue(CollectOutcome(text = "", pagesDone = 1).executed)
        assertFalse(CollectOutcome(text = "", pagesDone = 0).executed)
    }
}
