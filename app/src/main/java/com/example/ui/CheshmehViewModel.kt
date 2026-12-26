package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CheshmehRepository
import com.example.data.DailyLog
import com.example.data.Habit
import com.example.data.HabitCategory
import com.example.data.HabitColor
import com.example.data.HabitIcon
import com.example.data.ReminderSchedule
import com.example.data.ReminderType
import com.example.data.UserSettings
import com.example.reminders.ReminderScheduler
import com.example.util.PersianFormatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CheshmehUiState {
    data object Loading : CheshmehUiState
    data class Success(val data: DashboardData) : CheshmehUiState
    data class Error(val message: String) : CheshmehUiState
}

data class DayRingStatus(
    val dayInfo: PersianFormatters.WeekDayInfo,
    val habitProgress: Float,       // 0f..1f
    val hydrationProgress: Float,   // 0f..1f
    val completedHabitsCount: Int,
    val totalHabitsCount: Int,
    val hydrationMl: Long,
    val hydrationGoalMl: Long,
) {
    val isPerfectDay: Boolean
        get() = !dayInfo.isFuture && hydrationProgress >= 1f && (totalHabitsCount == 0 || habitProgress >= 1f)
}

data class HabitWeeklySummary(
    val habit: Habit,
    val completedThisWeek: Int,
    val completedToday: Boolean,
    val weekChecks: List<Boolean>, // 7 booleans Sat..Fri
)

data class DashboardData(
    val todayDateKey: String,
    val todayJalaliLabel: String,
    val settings: UserSettings,
    val habits: List<Habit>,
    val todayLog: DailyLog,
    val weeklyRings: List<DayRingStatus>,
    val habitSummaries: List<HabitWeeklySummary>,
    val reminders: List<ReminderSchedule>,
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val weeklyOverallPercent: Float,
)

class CheshmehViewModel(
    private val repository: CheshmehRepository,
    private val currentUserId: String,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val uiState: StateFlow<CheshmehUiState> = combine(
        repository.observeUserSettings(currentUserId),
        repository.observeHabits(currentUserId),
        repository.observeDailyLogs(currentUserId),
        repository.observeReminders(currentUserId).onEach { schedules ->
            reminderScheduler.syncSchedules(schedules)
        },
    ) { settings, habits, dailyLogs, reminders ->
        CheshmehUiState.Success(
            buildDashboardData(
                settings = settings,
                habits = habits,
                dailyLogs = dailyLogs,
                reminders = reminders,
            )
        ) as CheshmehUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing user data", rootError)
            emit(CheshmehUiState.Error(rootError.localizedMessage ?: "خطا در ارتباط با سرور"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CheshmehUiState.Loading,
        )

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun toggleHabitToday(habitId: String) {
        val data = (uiState.value as? CheshmehUiState.Success)?.data ?: return
        viewModelScope.launch {
            val result = repository.toggleHabitCheckIn(
                userId = currentUserId,
                dateKey = data.todayDateKey,
                habitId = habitId,
                hydrationGoalMl = data.settings.hydrationGoalMl,
            )
            if (result.isFailure) {
                _snackbarMessage.value = "ثبت وضعیت عادت انجام نشد. لطفاً دوباره تلاش کنید."
            }
        }
    }

    fun logWater(amountMl: Long, label: String) {
        val data = (uiState.value as? CheshmehUiState.Success)?.data ?: return
        viewModelScope.launch {
            val result = repository.logHydration(
                userId = currentUserId,
                dateKey = data.todayDateKey,
                amountMl = amountMl,
                label = label,
                hydrationGoalMl = data.settings.hydrationGoalMl,
            )
            if (result.isFailure) {
                _snackbarMessage.value = "ثبت نوشیدن آب انجام نشد."
            }
        }
    }

    fun undoLastWater() {
        val data = (uiState.value as? CheshmehUiState.Success)?.data ?: return
        viewModelScope.launch {
            val result = repository.undoLastHydration(
                userId = currentUserId,
                dateKey = data.todayDateKey,
                hydrationGoalMl = data.settings.hydrationGoalMl,
            )
            if (result.isFailure) {
                _snackbarMessage.value = "لغو آخرین ثبت انجام نشد."
            }
        }
    }

    fun updateHydrationGoal(goalMl: Long) {
        viewModelScope.launch {
            val result = repository.saveHydrationGoal(currentUserId, goalMl)
            _snackbarMessage.value = if (result.isSuccess) {
                "هدف روزانه آب ذخیره شد"
            } else {
                "ذخیره هدف روزانه ناموفق بود"
            }
        }
    }

    fun saveHabit(
        existingHabitId: String?,
        title: String,
        category: HabitCategory,
        icon: HabitIcon,
        color: HabitColor,
        targetDaysPerWeek: Long,
    ) {
        viewModelScope.launch {
            val result = if (existingHabitId.isNullOrBlank()) {
                repository.addHabit(
                    userId = currentUserId,
                    title = title,
                    category = category,
                    icon = icon,
                    color = color,
                    targetDaysPerWeek = targetDaysPerWeek,
                )
            } else {
                repository.updateHabit(
                    userId = currentUserId,
                    habitId = existingHabitId,
                    title = title,
                    category = category,
                    icon = icon,
                    color = color,
                    targetDaysPerWeek = targetDaysPerWeek,
                )
            }
            if (result.isFailure) {
                _snackbarMessage.value = "ذخیره عادت با خطا مواجه شد"
            }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            val result = repository.deleteHabit(currentUserId, habitId)
            if (result.isFailure) {
                _snackbarMessage.value = "حذف عادت انجام نشد"
            }
        }
    }

    fun addStarterHabits() {
        viewModelScope.launch {
            val result = repository.addStarterHabits(currentUserId)
            if (result.isFailure) {
                _snackbarMessage.value = "افزودن عادت‌های پیشنهادی ناموفق بود"
            }
        }
    }

    fun saveReminder(
        existingReminderId: String?,
        title: String,
        type: ReminderType,
        hour: Long,
        minute: Long,
        repeatIntervalHours: Long,
        activeDays: List<Long>,
        enabled: Boolean,
    ) {
        viewModelScope.launch {
            val result = if (existingReminderId.isNullOrBlank()) {
                repository.addReminder(
                    userId = currentUserId,
                    title = title,
                    type = type,
                    hour = hour,
                    minute = minute,
                    repeatIntervalHours = repeatIntervalHours,
                    activeDays = activeDays,
                ).map { }
            } else {
                repository.updateReminder(
                    userId = currentUserId,
                    reminderId = existingReminderId,
                    title = title,
                    type = type,
                    hour = hour,
                    minute = minute,
                    repeatIntervalHours = repeatIntervalHours,
                    activeDays = activeDays,
                    enabled = enabled,
                )
            }
            if (result.isFailure) {
                _snackbarMessage.value = "ذخیره یادآور ناموفق بود"
            }
        }
    }

    fun toggleReminder(reminderId: String, enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                reminderScheduler.cancelReminder(reminderId)
            }
            val result = repository.toggleReminder(currentUserId, reminderId, enabled)
            if (result.isFailure) {
                _snackbarMessage.value = "تغییر وضعیت یادآور ناموفق بود"
            }
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(reminderId)
            val result = repository.deleteReminder(currentUserId, reminderId)
            if (result.isFailure) {
                _snackbarMessage.value = "حذف یادآور ناموفق بود"
            }
        }
    }

    fun addStarterReminders() {
        viewModelScope.launch {
            val result = repository.addStarterReminders(currentUserId)
            if (result.isFailure) {
                _snackbarMessage.value = "افزودن یادآورهای پیشنهادی ناموفق بود"
            }
        }
    }

    fun sendTestNotification(title: String, type: ReminderType) {
        reminderScheduler.sendTestNotification(title, type)
        _snackbarMessage.value = "اعلان آزمایشی ارسال شد"
    }

    private fun buildDashboardData(
        settings: UserSettings,
        habits: List<Habit>,
        dailyLogs: List<DailyLog>,
        reminders: List<ReminderSchedule>,
    ): DashboardData {
        val todayKey = PersianFormatters.dateKeyOffset(0)
        val logsByDate = dailyLogs.associateBy { it.dateKey }
        val todayLog = logsByDate[todayKey] ?: DailyLog(
            id = todayKey,
            userId = currentUserId,
            dateKey = todayKey,
            hydrationGoalMl = settings.hydrationGoalMl,
        )
        val habitIds = habits.map { it.id }.toSet()
        val weekDays = PersianFormatters.currentIranianWeekDays()

        val weeklyRings = weekDays.map { dayInfo ->
            val log = logsByDate[dayInfo.dateKey]
            val goal = (log?.hydrationGoalMl ?: settings.hydrationGoalMl).coerceAtLeast(500L)
            val waterMl = log?.hydrationMl ?: 0L
            val completedCount = log?.completedHabitIds?.count { it in habitIds } ?: 0
            val habitProgress = if (habits.isEmpty()) {
                0f
            } else {
                (completedCount.toFloat() / habits.size.toFloat()).coerceIn(0f, 1f)
            }
            val hydrationProgress = (waterMl.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
            DayRingStatus(
                dayInfo = dayInfo,
                habitProgress = habitProgress,
                hydrationProgress = hydrationProgress,
                completedHabitsCount = completedCount,
                totalHabitsCount = habits.size,
                hydrationMl = waterMl,
                hydrationGoalMl = goal,
            )
        }

        val habitSummaries = habits.map { habit ->
            val checks = weekDays.map { day ->
                logsByDate[day.dateKey]?.completedHabitIds?.contains(habit.id) == true
            }
            HabitWeeklySummary(
                habit = habit,
                completedThisWeek = checks.count { it },
                completedToday = todayLog.completedHabitIds.contains(habit.id),
                weekChecks = checks,
            )
        }

        // Compute current and best active streaks across past 60 days
        val (currentStreak, bestStreak) = computeStreaks(logsByDate, habitIds, settings.hydrationGoalMl)

        val elapsedDays = weeklyRings.filter { !it.dayInfo.isFuture }
        val weeklyOverall = if (elapsedDays.isEmpty()) {
            0f
        } else {
            elapsedDays.map { ring ->
                if (habits.isEmpty()) ring.hydrationProgress
                else (ring.habitProgress * 0.55f + ring.hydrationProgress * 0.45f)
            }.average().toFloat().coerceIn(0f, 1f)
        }

        return DashboardData(
            todayDateKey = todayKey,
            todayJalaliLabel = PersianFormatters.todayJalaliFormatted(),
            settings = settings,
            habits = habits,
            todayLog = todayLog,
            weeklyRings = weeklyRings,
            habitSummaries = habitSummaries,
            reminders = reminders,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            weeklyOverallPercent = weeklyOverall,
        )
    }

    private fun computeStreaks(
        logsByDate: Map<String, DailyLog>,
        activeHabitIds: Set<String>,
        defaultGoalMl: Long,
    ): Pair<Int, Int> {
        fun isDayActive(log: DailyLog?): Boolean {
            if (log == null) return false
            val completedAnyHabit = log.completedHabitIds.any { it in activeHabitIds }
            val metHalfWater = log.hydrationMl >= (log.hydrationGoalMl.coerceAtLeast(defaultGoalMl) / 2L)
            return completedAnyHabit || metHalfWater
        }

        var currentStreak = 0
        var offset = 0
        // If today hasn't started yet, check starting from yesterday so streak isn't prematurely 0 in the morning
        if (!isDayActive(logsByDate[PersianFormatters.dateKeyOffset(0)])) {
            offset = -1
        }
        while (offset >= -60) {
            val key = PersianFormatters.dateKeyOffset(offset)
            if (isDayActive(logsByDate[key])) {
                currentStreak++
                offset--
            } else {
                break
            }
        }

        var bestStreak = currentStreak
        var running = 0
        for (dayOffset in -60..0) {
            val key = PersianFormatters.dateKeyOffset(dayOffset)
            if (isDayActive(logsByDate[key])) {
                running++
                if (running > bestStreak) bestStreak = running
            } else {
                running = 0
            }
        }

        return Pair(currentStreak, bestStreak)
    }

    private companion object {
        const val TAG = "CheshmehVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
