package io.github.mikhuov.expenses.features.forms

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@OptIn(ExperimentalUuidApi::class)
internal fun newFormId(): String = Uuid.random().toString()
