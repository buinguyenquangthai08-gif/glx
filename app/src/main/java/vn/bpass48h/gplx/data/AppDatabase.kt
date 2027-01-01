package vn.bpass48h.gplx.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import vn.bpass48h.gplx.model.ExamAttempt
import vn.bpass48h.gplx.model.ExamInProgress

/**
 * Lightweight SQLiteOpenHelper (v2) persisting:
 * - exam_in_progress: instant auto-save draft per exam/drill (answers, current_index, remaining_seconds)
 * - exam_history: complete submitted history (score, passed, answers_json, wrong_ids_json, timestamp)
 * - wrong_questions: cross-exam wrong notebook grouped by pattern_id
 * - critical_progress: 60 official critical-question mastery status
 */
class AppDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createCoreTables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive upgrade: create new tables and migrate any legacy exam_attempts rows
        createCoreTables(db)
        if (oldVersion < 2) {
            migrateLegacyAttemptsToHistory(db)
        }
    }

    private fun createCoreTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS exam_in_progress (
                exam_id INTEGER PRIMARY KEY,
                title TEXT NOT NULL,
                is_official INTEGER NOT NULL,
                is_practice_mode INTEGER NOT NULL,
                question_ids_json TEXT NOT NULL,
                answers_json TEXT NOT NULL,
                flagged_ids_json TEXT NOT NULL,
                current_index INTEGER NOT NULL,
                remaining_seconds INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS exam_history (
                row_id INTEGER PRIMARY KEY AUTOINCREMENT,
                exam_id INTEGER NOT NULL,
                is_random INTEGER NOT NULL,
                score INTEGER NOT NULL,
                total INTEGER NOT NULL,
                passed INTEGER NOT NULL,
                failed_critical INTEGER NOT NULL,
                failed_critical_ids TEXT NOT NULL,
                duration_sec INTEGER NOT NULL,
                timestamp INTEGER NOT NULL,
                question_ids_json TEXT NOT NULL,
                answers_json TEXT NOT NULL,
                wrong_ids_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_exam_id ON exam_history(exam_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_history_timestamp ON exam_history(timestamp DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wrong_questions (
                question_id INTEGER PRIMARY KEY,
                pattern_id TEXT NOT NULL,
                wrong_count INTEGER NOT NULL,
                last_wrong_at INTEGER NOT NULL,
                resolved INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS critical_progress (
                question_id INTEGER PRIMARY KEY,
                is_correct INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun migrateLegacyAttemptsToHistory(db: SQLiteDatabase) {
        val hasLegacy = db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='exam_attempts'",
            null
        ).use { it.moveToFirst() }
        if (!hasLegacy) return
        db.execSQL(
            """
            INSERT INTO exam_history (
                exam_id, is_random, score, total, passed, failed_critical,
                failed_critical_ids, duration_sec, timestamp, question_ids_json,
                answers_json, wrong_ids_json
            )
            SELECT
                exam_id, is_random, score, total, passed, failed_critical,
                failed_critical_ids, duration_sec, timestamp_ms, question_ids_json,
                answers_json, '[]'
            FROM exam_attempts
            """.trimIndent()
        )
    }

    // ---- In-progress auto-save ----
    fun saveInProgress(draft: ExamInProgress) {
        val values = ContentValues().apply {
            put("exam_id", draft.examId)
            put("title", draft.title)
            put("is_official", if (draft.isOfficial) 1 else 0)
            put("is_practice_mode", if (draft.isPracticeMode) 1 else 0)
            put("question_ids_json", ExamStateCodec.encodeIntList(draft.questionIds))
            put("answers_json", ExamStateCodec.encodeAnswers(draft.answers))
            put("flagged_ids_json", ExamStateCodec.encodeIntList(draft.flaggedIds))
            put("current_index", draft.currentIndex)
            put("remaining_seconds", draft.remainingSeconds)
            put("updated_at", draft.updatedAtMs)
        }
        writableDatabase.insertWithOnConflict(
            "exam_in_progress",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun getInProgress(examId: Int): ExamInProgress? {
        readableDatabase.rawQuery(
            "SELECT * FROM exam_in_progress WHERE exam_id = ?",
            arrayOf(examId.toString())
        ).use { c ->
            if (!c.moveToFirst()) return null
            return readInProgress(c)
        }
    }

    fun getAllInProgressByExam(): Map<Int, ExamInProgress> {
        val map = HashMap<Int, ExamInProgress>()
        readableDatabase.rawQuery(
            "SELECT * FROM exam_in_progress WHERE exam_id BETWEEN 1 AND 30",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val d = readInProgress(c)
                map[d.examId] = d
            }
        }
        return map
    }

    fun clearInProgress(examId: Int) {
        writableDatabase.delete("exam_in_progress", "exam_id = ?", arrayOf(examId.toString()))
    }

    // ---- History (submitted attempts) ----
    fun saveExamAttempt(attempt: ExamAttempt): Long {
        val values = ContentValues().apply {
            put("exam_id", attempt.examId)
            put("is_random", if (attempt.isRandom) 1 else 0)
            put("score", attempt.score)
            put("total", attempt.total)
            put("passed", if (attempt.passed) 1 else 0)
            put("failed_critical", if (attempt.failedCritical) 1 else 0)
            put("failed_critical_ids", attempt.failedCriticalIds.joinToString(","))
            put("duration_sec", attempt.durationSec)
            put("timestamp", attempt.timestampMs)
            put("question_ids_json", ExamStateCodec.encodeIntList(attempt.questionIds))
            put("answers_json", ExamStateCodec.encodeAnswers(attempt.answers))
            put("wrong_ids_json", ExamStateCodec.encodeIntList(attempt.wrongIds))
        }
        return writableDatabase.insert("exam_history", null, values)
    }

    fun getAttemptByRowId(rowId: Long): ExamAttempt? {
        readableDatabase.rawQuery(
            "SELECT * FROM exam_history WHERE row_id = ?",
            arrayOf(rowId.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return readAttempt(cursor)
        }
    }

    fun getLatestAttemptsByExam(): Map<Int, ExamAttempt> {
        val latest = HashMap<Int, ExamAttempt>()
        readableDatabase.rawQuery(
            "SELECT * FROM exam_history WHERE exam_id BETWEEN 1 AND 30 ORDER BY timestamp DESC, row_id DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val a = readAttempt(cursor)
                if (!latest.containsKey(a.examId)) {
                    latest[a.examId] = a
                }
            }
        }
        return latest
    }

    fun getPassedExamIds(): Set<Int> {
        val passed = HashSet<Int>()
        readableDatabase.rawQuery(
            "SELECT DISTINCT exam_id FROM exam_history WHERE exam_id BETWEEN 1 AND 30 AND passed = 1",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                passed.add(cursor.getInt(0))
            }
        }
        return passed
    }

    fun getTotalAttemptsCount(): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM exam_history WHERE exam_id >= 0",
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    // ---- Wrong notebook & critical mastery ----
    fun recordAnswerOutcome(
        questionId: Int,
        patternId: String,
        isCritical: Boolean,
        isCorrect: Boolean,
        isDrillClearing: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        val db = writableDatabase
        if (isCorrect) {
            if (isDrillClearing) {
                val cv = ContentValues().apply { put("resolved", 1) }
                db.update("wrong_questions", cv, "question_id = ?", arrayOf(questionId.toString()))
            }
        } else {
            db.rawQuery(
                "SELECT wrong_count FROM wrong_questions WHERE question_id = ?",
                arrayOf(questionId.toString())
            ).use { cursor ->
                val count = if (cursor.moveToFirst()) cursor.getInt(0) + 1 else 1
                val cv = ContentValues().apply {
                    put("question_id", questionId)
                    put("pattern_id", patternId)
                    put("wrong_count", count)
                    put("last_wrong_at", now)
                    put("resolved", 0)
                }
                db.insertWithOnConflict("wrong_questions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
        }

        if (isCritical) {
            val cv = ContentValues().apply {
                put("question_id", questionId)
                put("is_correct", if (isCorrect) 1 else 0)
                put("updated_at", now)
            }
            db.insertWithOnConflict("critical_progress", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getActiveWrongQuestionCounts(): Map<Int, Int> {
        val map = LinkedHashMap<Int, Int>()
        readableDatabase.rawQuery(
            "SELECT question_id, wrong_count FROM wrong_questions WHERE resolved = 0 ORDER BY wrong_count DESC, last_wrong_at DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                map[cursor.getInt(0)] = cursor.getInt(1)
            }
        }
        return map
    }

    fun getCriticalProgressMap(): Map<Int, Boolean> {
        val map = HashMap<Int, Boolean>()
        readableDatabase.rawQuery(
            "SELECT question_id, is_correct FROM critical_progress",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                map[cursor.getInt(0)] = cursor.getInt(1) == 1
            }
        }
        return map
    }

    fun clearAllWrongQuestions() {
        writableDatabase.delete("wrong_questions", null, null)
    }

    fun resetAllProgress() {
        val db = writableDatabase
        db.delete("exam_in_progress", null, null)
        db.delete("exam_history", null, null)
        db.delete("wrong_questions", null, null)
        db.delete("critical_progress", null, null)
    }

    private fun readInProgress(c: Cursor): ExamInProgress {
        return ExamStateCodec.buildInProgress(
            examId = c.getInt(c.getColumnIndexOrThrow("exam_id")),
            title = c.getString(c.getColumnIndexOrThrow("title")),
            isOfficial = c.getInt(c.getColumnIndexOrThrow("is_official")) == 1,
            isPracticeMode = c.getInt(c.getColumnIndexOrThrow("is_practice_mode")) == 1,
            questionIdsJson = c.getString(c.getColumnIndexOrThrow("question_ids_json")),
            answersJson = c.getString(c.getColumnIndexOrThrow("answers_json")),
            flaggedIdsJson = c.getString(c.getColumnIndexOrThrow("flagged_ids_json")),
            currentIndex = c.getInt(c.getColumnIndexOrThrow("current_index")),
            remainingSeconds = c.getInt(c.getColumnIndexOrThrow("remaining_seconds")),
            updatedAtMs = c.getLong(c.getColumnIndexOrThrow("updated_at"))
        )
    }

    private fun readAttempt(c: Cursor): ExamAttempt {
        return ExamStateCodec.buildHistoryAttempt(
            rowId = c.getLong(c.getColumnIndexOrThrow("row_id")),
            examId = c.getInt(c.getColumnIndexOrThrow("exam_id")),
            isRandom = c.getInt(c.getColumnIndexOrThrow("is_random")) == 1,
            score = c.getInt(c.getColumnIndexOrThrow("score")),
            total = c.getInt(c.getColumnIndexOrThrow("total")),
            passed = c.getInt(c.getColumnIndexOrThrow("passed")) == 1,
            failedCritical = c.getInt(c.getColumnIndexOrThrow("failed_critical")) == 1,
            failedCriticalIdsRaw = c.getString(c.getColumnIndexOrThrow("failed_critical_ids")),
            durationSec = c.getInt(c.getColumnIndexOrThrow("duration_sec")),
            timestampMs = c.getLong(c.getColumnIndexOrThrow("timestamp")),
            questionIdsJson = c.getString(c.getColumnIndexOrThrow("question_ids_json")),
            answersJson = c.getString(c.getColumnIndexOrThrow("answers_json")),
            wrongIdsJson = c.getString(c.getColumnIndexOrThrow("wrong_ids_json"))
        )
    }

    companion object {
        private const val DB_NAME = "bpass48h.db"
        private const val DB_VERSION = 2
    }
}
