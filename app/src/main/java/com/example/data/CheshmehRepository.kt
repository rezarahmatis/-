package com.example.data

import android.content.Context
import com.example.R
import com.example.util.PersianFormatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CheshmehRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("کاربر باید ابتدا با حساب گوگل وارد شود.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("حساب کاربری تغییر کرده است.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun habitsCol(uid: String) = userDoc(uid).collection("habits")
    private fun dailyLogsCol(uid: String) = userDoc(uid).collection("dailyLogs")
    private fun remindersCol(uid: String) = userDoc(uid).collection("reminders")

    fun observeUserSettings(userId: String): Flow<UserSettings> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: UserSettings(id = uid, userId = uid)
                    } else {
                        UserSettings(id = uid, userId = uid)
                    }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeHabits(userId: String): Flow<List<Habit>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/habits"
        emitAll(
            habitsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Habit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { !it.archived }
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDailyLogs(userId: String): Flow<List<DailyLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/dailyLogs"
        emitAll(
            dailyLogsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DailyLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.dateKey }
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeReminders(userId: String): Flow<List<ReminderSchedule>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/reminders"
        emitAll(
            remindersCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReminderSchedule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<ReminderSchedule> { it.hour }.thenBy { it.minute })
                }
                .catch { error ->
                    logStreamErrorIfSignedIn(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfSignedIn(
        error: Throwable,
        uid: String,
        op: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun saveHydrationGoal(userId: String, goalMl: Long, defaultCupMl: Long = 250L): Result<Unit> {
        val boundedGoal = goalMl.coerceIn(500L, 6000L)
        val boundedCup = defaultCupMl.coerceIn(50L, 1500L)
        var path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "hydrationGoalMl" to boundedGoal,
                        "defaultCupMl" to boundedCup,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "hydrationGoalMl" to boundedGoal,
                        "defaultCupMl" to boundedCup,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Also update today's DailyLog goal snapshot if it already exists
            val todayKey = PersianFormatters.dateKeyOffset(0)
            val todayRef = dailyLogsCol(uid).document(todayKey)
            val todaySnap = todayRef.get().await()
            if (todaySnap.exists()) {
                todayRef.update(
                    mapOf(
                        "hydrationGoalMl" to boundedGoal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addHabit(
        userId: String,
        title: String,
        category: HabitCategory,
        icon: HabitIcon,
        color: HabitColor,
        targetDaysPerWeek: Long,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("عنوان عادت نمی‌تواند خالی باشد."))
        }
        val boundedTarget = targetDaysPerWeek.coerceIn(1L, 7L)
        var path = "users/$userId/habits"
        return try {
            val uid = requireUserId(userId)
            val docRef = habitsCol(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "iconKey" to icon.name,
                    "colorKey" to color.name,
                    "targetDaysPerWeek" to boundedTarget,
                    "archived" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHabit(
        userId: String,
        habitId: String,
        title: String,
        category: HabitCategory,
        icon: HabitIcon,
        color: HabitColor,
        targetDaysPerWeek: Long,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isEmpty() || habitId.isBlank()) {
            return Result.failure(IllegalArgumentException("اطلاعات عادت نامعتبر است."))
        }
        val boundedTarget = targetDaysPerWeek.coerceIn(1L, 7L)
        var path = "users/$userId/habits/$habitId"
        return try {
            val uid = requireUserId(userId)
            val docRef = habitsCol(uid).document(habitId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "category" to category.name,
                    "iconKey" to icon.name,
                    "colorKey" to color.name,
                    "targetDaysPerWeek" to boundedTarget,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(userId: String, habitId: String): Result<Unit> {
        if (habitId.isBlank()) return Result.failure(IllegalArgumentException("شناسه نامعتبر"))
        var path = "users/$userId/habits/$habitId"
        return try {
            val uid = requireUserId(userId)
            val docRef = habitsCol(uid).document(habitId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addStarterHabits(userId: String): Result<Unit> {
        val starters = listOf(
            Triple("پیاده‌روی ۲۰ دقیقه‌ای", HabitCategory.FITNESS, Pair(HabitIcon.WALK, HabitColor.BOTANICAL)),
            Triple("مطالعه ۱۵ صفحه کتاب", HabitCategory.LEARNING, Pair(HabitIcon.BOOK, HabitColor.COBALT)),
            Triple("تنفس عمیق و آرامش ذهن", HabitCategory.MINDFULNESS, Pair(HabitIcon.MEDITATE, HabitColor.PLUM)),
            Triple("خواب منظم پیش از نیمه‌شب", HabitCategory.SLEEP, Pair(HabitIcon.SLEEP, HabitColor.AMBER)),
        )
        for ((title, cat, visual) in starters) {
            val result = addHabit(
                userId = userId,
                title = title,
                category = cat,
                icon = visual.first,
                color = visual.second,
                targetDaysPerWeek = 7L,
            )
            if (result.isFailure) return result
        }
        return Result.success(Unit)
    }

    suspend fun toggleHabitCheckIn(
        userId: String,
        dateKey: String,
        habitId: String,
        hydrationGoalMl: Long,
    ): Result<Unit> {
        if (habitId.isBlank() || dateKey.length != 10) {
            return Result.failure(IllegalArgumentException("پارامتر نامعتبر"))
        }
        var path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val docRef = dailyLogsCol(uid).document(dateKey)
            path = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val log = snap.toObject(DailyLog::class.java)
                val current = log?.completedHabitIds.orEmpty().toMutableList()
                if (current.contains(habitId)) {
                    current.remove(habitId)
                } else if (current.size < 50) {
                    current.add(habitId)
                }
                docRef.update(
                    mapOf(
                        "completedHabitIds" to current,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "completedHabitIds" to listOf(habitId),
                        "hydrationMl" to 0L,
                        "hydrationGoalMl" to hydrationGoalMl.coerceIn(500L, 6000L),
                        "hydrationEntries" to emptyList<Map<String, Any>>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logHydration(
        userId: String,
        dateKey: String,
        amountMl: Long,
        label: String,
        hydrationGoalMl: Long,
    ): Result<Unit> {
        val safeAmount = amountMl.coerceIn(50L, 2000L)
        val safeGoal = hydrationGoalMl.coerceIn(500L, 6000L)
        val timeLabel = PersianFormatters.formatCurrentTime()
        val entryMap = mapOf(
            "amountMl" to safeAmount,
            "label" to label.trim().take(32).ifEmpty { "لیوان آب" },
            "timeLabel" to timeLabel,
        )
        var path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val docRef = dailyLogsCol(uid).document(dateKey)
            path = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(DailyLog::class.java)
                val currentMl = existing?.hydrationMl ?: 0L
                val newTotal = (currentMl + safeAmount).coerceAtMost(15000L)
                val updatedEntries = existing?.hydrationEntries.orEmpty().map {
                    mapOf("amountMl" to it.amountMl, "label" to it.label, "timeLabel" to it.timeLabel)
                }.toMutableList()
                if (updatedEntries.size < 40) {
                    updatedEntries.add(entryMap)
                }
                docRef.update(
                    mapOf(
                        "hydrationMl" to newTotal,
                        "hydrationGoalMl" to safeGoal,
                        "hydrationEntries" to updatedEntries,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "completedHabitIds" to emptyList<String>(),
                        "hydrationMl" to safeAmount,
                        "hydrationGoalMl" to safeGoal,
                        "hydrationEntries" to listOf(entryMap),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun undoLastHydration(
        userId: String,
        dateKey: String,
        hydrationGoalMl: Long,
    ): Result<Unit> {
        var path = "users/$userId/dailyLogs/$dateKey"
        return try {
            val uid = requireUserId(userId)
            val docRef = dailyLogsCol(uid).document(dateKey)
            path = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val existing = snap.toObject(DailyLog::class.java) ?: return Result.success(Unit)
            if (existing.hydrationEntries.isEmpty()) return Result.success(Unit)
            val last = existing.hydrationEntries.last()
            val remainingEntries = existing.hydrationEntries.dropLast(1).map {
                mapOf("amountMl" to it.amountMl, "label" to it.label, "timeLabel" to it.timeLabel)
            }
            val newTotal = (existing.hydrationMl - last.amountMl).coerceAtLeast(0L)
            docRef.update(
                mapOf(
                    "hydrationMl" to newTotal,
                    "hydrationGoalMl" to hydrationGoalMl.coerceIn(500L, 6000L),
                    "hydrationEntries" to remainingEntries,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addReminder(
        userId: String,
        title: String,
        type: ReminderType,
        hour: Long,
        minute: Long,
        repeatIntervalHours: Long,
        activeDays: List<Long>,
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("عنوان یادآور نمی‌تواند خالی باشد."))
        }
        val cleanDays = activeDays.distinct().filter { it in 1L..7L }.sorted().ifEmpty { listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) }
        val safeInterval = if (repeatIntervalHours in listOf(0L, 2L, 3L)) repeatIntervalHours else 0L
        var path = "users/$userId/reminders"
        return try {
            val uid = requireUserId(userId)
            val docRef = remindersCol(uid).document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "reminderType" to type.name,
                    "hour" to hour.coerceIn(0L, 23L),
                    "minute" to minute.coerceIn(0L, 59L),
                    "repeatIntervalHours" to safeInterval,
                    "activeDays" to cleanDays,
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReminder(
        userId: String,
        reminderId: String,
        title: String,
        type: ReminderType,
        hour: Long,
        minute: Long,
        repeatIntervalHours: Long,
        activeDays: List<Long>,
        enabled: Boolean,
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty() || reminderId.isBlank()) {
            return Result.failure(IllegalArgumentException("اطلاعات یادآور نامعتبر است."))
        }
        val cleanDays = activeDays.distinct().filter { it in 1L..7L }.sorted().ifEmpty { listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L) }
        val safeInterval = if (repeatIntervalHours in listOf(0L, 2L, 3L)) repeatIntervalHours else 0L
        var path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireUserId(userId)
            val docRef = remindersCol(uid).document(reminderId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "reminderType" to type.name,
                    "hour" to hour.coerceIn(0L, 23L),
                    "minute" to minute.coerceIn(0L, 59L),
                    "repeatIntervalHours" to safeInterval,
                    "activeDays" to cleanDays,
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(userId: String, reminderId: String, enabled: Boolean): Result<Unit> {
        if (reminderId.isBlank()) return Result.failure(IllegalArgumentException("شناسه نامعتبر"))
        var path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireUserId(userId)
            val docRef = remindersCol(uid).document(reminderId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit> {
        if (reminderId.isBlank()) return Result.failure(IllegalArgumentException("شناسه نامعتبر"))
        var path = "users/$userId/reminders/$reminderId"
        return try {
            val uid = requireUserId(userId)
            val docRef = remindersCol(uid).document(reminderId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addStarterReminders(userId: String): Result<Unit> {
        val allDays = listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
        val presets = listOf(
            Triple("لیوان اول صبح را فراموش نکن!", ReminderType.HYDRATION, Triple(8L, 30L, 2L)),
            Triple("وقت نوشیدن آب عصرگاهی", ReminderType.HYDRATION, Triple(16L, 0L, 3L)),
            Triple("مرور و ثبت عادت‌های شبانه", ReminderType.HABIT, Triple(21L, 30L, 0L)),
        )
        for ((title, type, timing) in presets) {
            val res = addReminder(
                userId = userId,
                title = title,
                type = type,
                hour = timing.first,
                minute = timing.second,
                repeatIntervalHours = timing.third,
                activeDays = allDays,
            )
            if (res.isFailure) return Result.failure(res.exceptionOrNull() ?: Exception("خطا در ذخیره یادآور"))
        }
        return Result.success(Unit)
    }
}
