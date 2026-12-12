package io.github.mikhuov.expenses.core.types

enum class TypeColour {
    Orange, Violet, Green, Blue, Yellow, Pink, Neutral;

    companion object {
        fun fromName(name: String): TypeColour =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: Neutral
    }
}
