package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.HabitColorAmber
import com.example.ui.theme.HabitColorBotanical
import com.example.ui.theme.HabitColorCobalt
import com.example.ui.theme.HabitColorPlum
import com.example.ui.theme.HabitColorPomegranate
import com.example.ui.theme.HabitColorTurquoise
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val hydrationGoalMl: Long = 2000L,
    val defaultCupMl: Long = 250L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Habit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = HabitCategory.HEALTH.name,
    val iconKey: String = HabitIcon.STAR.name,
    val colorKey: String = HabitColor.TURQUOISE.name,
    val targetDaysPerWeek: Long = 7L,
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HydrationEntry(
    val amountMl: Long = 250L,
    val label: String = "لیوان آب",
    val timeLabel: String = "",
)

@Keep
@IgnoreExtraProperties
data class DailyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val completedHabitIds: List<String> = emptyList(),
    val hydrationMl: Long = 0L,
    val hydrationGoalMl: Long = 2000L,
    val hydrationEntries: List<HydrationEntry> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReminderSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val reminderType: String = ReminderType.HYDRATION.name,
    val hour: Long = 9L,
    val minute: Long = 0L,
    val repeatIntervalHours: Long = 0L,
    val activeDays: List<Long> = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L),
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class HabitCategory(val persianLabel: String) {
    HEALTH("سلامت"),
    MINDFULNESS("آرامش ذهن"),
    FITNESS("ورزش"),
    LEARNING("یادگیری"),
    NUTRITION("تغذیه"),
    SLEEP("خواب");

    companion object {
        fun fromRaw(raw: String): HabitCategory =
            entries.firstOrNull { it.name == raw } ?: HEALTH
    }
}

enum class HabitIcon(val persianLabel: String) {
    WATER("آب"),
    WALK("پیاده‌روی"),
    BOOK("مطالعه"),
    MEDITATE("مدیتیشن"),
    RUN("ورزش"),
    SLEEP("خواب"),
    LEAF("طبیعت"),
    STAR("هدف");

    companion object {
        fun fromRaw(raw: String): HabitIcon =
            entries.firstOrNull { it.name == raw } ?: STAR
    }
}

enum class HabitColor(val persianLabel: String, val color: Color) {
    TURQUOISE("فیروزه‌ای", HabitColorTurquoise),
    BOTANICAL("سبز چمنی", HabitColorBotanical),
    AMBER("کهربایی", HabitColorAmber),
    POMEGRANATE("اناری", HabitColorPomegranate),
    COBALT("لاجوردی", HabitColorCobalt),
    PLUM("ارغوانی", HabitColorPlum);

    companion object {
        fun fromRaw(raw: String): HabitColor =
            entries.firstOrNull { it.name == raw } ?: TURQUOISE
    }
}

enum class ReminderType(val persianLabel: String) {
    HYDRATION("آبرسانی"),
    HABIT("عادت روزانه");

    companion object {
        fun fromRaw(raw: String): ReminderType =
            entries.firstOrNull { it.name == raw } ?: HYDRATION
    }
}
