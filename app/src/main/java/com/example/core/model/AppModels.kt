package com.example.core.model

import androidx.compose.runtime.Immutable

enum class CurrencyCode(val symbol: String, val label: String) {
    RUB("₽", "RUB"),
    USD("$", "USD")
}

enum class WishlistType(val label: String) {
    TRAVEL("Путешествия"),
    PURCHASE("Покупки"),
    EVENT("События"),
    PLACE("Места"),
    ACHIEVEMENT("Достижения")
}

enum class ArchiveItemType(val label: String) {
    FOCUS("Фокус"),
    PROJECT("Проект"),
    IDEA("My Timeline"),
    NOTE("База знаний"),
    CHALLENGE("Вызов"),
    BOOK("Книга"),
    ACHIEVEMENT("Достижение")
}

enum class RepeatMode {
    OFF, ONE, ALL
}

@Immutable
data class UserProfile(
    val name: String = "Вова",
    val weightKg: String = "",
    val targetWeightKg: String = "",
    val heightCm: String = "",
    val age: String = "",
    val gender: String = "",
    val telegramChannel: String = ""
)

@Immutable
data class NotificationSettings(
    val enabled: Boolean = false,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val soundUri: String? = null
)

@Immutable
data class FocusSettings(
    val dailyGoalMinutes: Int = 90,
    val stopOnMinimize: Boolean = true,
    val gradientBrightness: Float = 0.15f,
    val focusFlashBoostPercent: Int = 50
)

enum class AiProviderMode(val id: String, val label: String) {
    GEMINI("GEMINI", "Gemini"),
    CHATGPT("CHATGPT", "ChatGPT")
}

@Immutable
data class ArchiveTimelineItem(
    val id: String,
    val type: ArchiveItemType,
    val title: String,
    val subtitle: String,
    val timestampMillis: Long
)

object DefaultExpenseCategories {
    val defaults = listOf("Еда", "Жильё", "Карманные", "Связь", "Транспорт", "Проекты")
}

object DefaultIncomeCategories {
    val defaults = listOf("Зарплата", "Проекты", "Фриланс", "Инвестиции", "Подарки", "Прочее")
}

object DefaultHabitCategories {
    val defaults = listOf("Здоровье", "Интеллект", "Дисциплина", "Энергия", "Порядок")
}

object DefaultTimelineCategories {
    val builtIn = listOf(
        "Знакомства",
        "Переезды",
        "Достижения",
        "Важные события",
        "Личные заметки"
    )
}
