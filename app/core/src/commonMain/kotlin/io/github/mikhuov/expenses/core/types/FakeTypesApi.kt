package io.github.mikhuov.expenses.core.types

import io.github.mikhuov.expenses.core.api.ApiResult
import io.github.mikhuov.expenses.core.api.FAKE_DELAY_MS
import io.github.mikhuov.expenses.core.api.answerAfter

class FakeTypesApi(private val delayMs: Long = FAKE_DELAY_MS) : TypesApi {
    override suspend fun types(): ApiResult<List<ExpenseType>> = answerAfter(delayMs, SEEDED_TYPES)

    override suspend fun create(type: TypeInput): ApiResult<String> = answerAfter(delayMs, CREATED_ID)

    override suspend fun update(id: String, type: TypeInput): ApiResult<Unit> = answerAfter(delayMs, Unit)

    override suspend fun delete(id: String): ApiResult<Unit> = answerAfter(delayMs, Unit)

    companion object {
        const val CREATED_ID = "00000000-0000-0000-0000-0000000000f1"

        val SEEDED_TYPES = listOf(
            ExpenseType("00000000-0000-0000-0000-0000000000a2", "Food", "green", isBuiltin = false, isIndulgence = false, 10),
            ExpenseType("00000000-0000-0000-0000-0000000000a3", "Beer", "yellow", isBuiltin = false, isIndulgence = true, 3),
            ExpenseType("00000000-0000-0000-0000-0000000000a1", "Home", "orange", isBuiltin = false, isIndulgence = false, 1),
            ExpenseType("00000000-0000-0000-0000-0000000000a4", "Sport", "blue", isBuiltin = false, isIndulgence = false, 1),
            ExpenseType("00000000-0000-0000-0000-0000000000a5", "Phone", "violet", isBuiltin = false, isIndulgence = false, 0),
            ExpenseType("157aa445-ad4c-4125-9c3c-61deddf65f27", "Other", "neutral", isBuiltin = true, isIndulgence = false, 1),
        )
    }
}
