package vn.bpass48h.gplx.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import vn.bpass48h.gplx.model.ExamAttempt

/**
 * Lightweight SQLiteOpenHelper persisting:
 * - Attempt history for all 30 fixed exams + random exams
 * - Wrong-question notebook (grouped by pattern_id in UI)
 * - 60 critical-question mastery status
 */
class AppDatabase(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE exam_attempts (
                row_id INTEGER PRIMARY KEY AUTOINCREMENT,
                exam_id INTEGER NOT NULL,
                is_random INTEGER NOT NULL,
                score INTEGER NOT NULL,
                total INTEGER NOT NULL,
                passed INTEGER NOT NULL,
                failed_critical INTEGER NOT NULL,
                failed_critical_ids TEXT NOT NULL,
                duration_sec INTEGER NOT NULL,
                timestamp_ms INTEGER NOT NULL,
                question_ids_json TEXT NOT NULL,
                answers_json TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_attempts_exam_id ON exam_attempts(exam_id)")

        db.execSQL(
            """
            CREATE TABLE wrong_questions (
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
            CREATE TABLE critical_progress (
                question_id INTEGER PRIMARY KEY,
                is_correct INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS exam_attempts")
        db.execSQL("DROP TABLE IF EXISTS wrong_questions")
        db.execSQL("DROP TABLE IF EXISTS critical_progress")
        onCreate(db)
    }

    fun saveExamAttempt(attempt: ExamAttempt): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put("exam_id", attempt.examId)
            put("is_random", if (attempt.isRandom) 1 else 0)
            put("score", attempt.score)
            put("total", attempt.total)
            put("passed", if (attempt.passed) 1 else 0)
            put("failed_critical", if (attempt.failedCritical) 1 else 0)
            put("failed_critical_ids", attempt.failedCriticalIds.joinToString(","))
            put("duration_sec", attempt.durationSec)
            put("timestamp_ms", attempt.timestampMs)
            put("question_ids_json", JSONArray(attempt.questionIds).toString())
            val ansObj = JSONObject()
            attempt.answers.forEach { (k, v) -> ansObj.put(k.toString(), v) }
            put("answers_json", ansObj.toString())
        }
        return db.insert("exam_attempts", null, values)
    }

    fun getAttemptByRowId(rowId: Long): ExamAttempt? {
        val db = readableDatabase
        db.rawQuery(
            "SELECT * FROM exam_attempts WHERE row_id = ?",
            arrayOf(rowId.toString())
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            return readAttempt(cursor)
        }
    }

    fun getBestAttemptsByExam(): Map<Int, ExamAttempt> {
        val db = readableDatabase
        val best = HashMap<Int, ExamAttempt>()
        db.rawQuery(
            "SELECT * FROM exam_attempts WHERE exam_id BETWEEN 1 AND 30 ORDER BY timestamp_ms DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val a = readAttempt(cursor)
                val existing = best[a.examId]
                if (existing == null || isBetter(a, existing)) {
                    best[a.examId] = a
                }
            }
        }
        return best
    }

    private fun isBetter(candidate: ExamAttempt, current: ExamAttempt): Boolean {
        if (candidate.passed != current.passed) return candidate.passed
        if (candidate.score != current.score) return candidate.score > current.score
        return candidate.timestampMs > current.timestampMs
    }

    fun getTotalAttemptsCount(): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM exam_attempts WHERE exam_id >= 0",
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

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
                val cv = ContentValues().apply {
                    put("resolved", 1)
                }
                db.update(
                    "wrong_questions",
                    cv,
                    "question_id = ?",
                    arrayOf(questionId.toString())
                )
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
                db.insertWithOnConflict(
                    "wrong_questions",
                    null,
                    cv,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
        }

        if (isCritical) {
            val cv = ContentValues().apply {
                put("question_id", questionId)
                put("is_correct", if (isCorrect) 1 else 0)
                put("updated_at", now)
            }
            db.insertWithOnConflict(
                "critical_progress",
                null,
                cv,
                SQLiteDatabase.CONFLICT_REPLACE
            )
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
        db.delete("exam_attempts", null, null)
        db.delete("wrong_questions", null, null)
        db.delete("critical_progress", null, null)
    }

    private fun readAttempt(c: android.database.Cursor): ExamAttempt {
        val critRaw = c.getString(c.getColumnIndexOrThrow("failed_critical_ids"))
        val critIds = if (critRaw.isNullOrBlank()) {
            emptyList()
        } else {
            critRaw.split(",").mapNotNull { it.toIntOrNull() }
        }
        val qArr = JSONArray(c.getString(c.getColumnIndexOrThrow("question_ids_json")))
        val qIds = List(qArr.length()) { idx -> qArr.getInt(idx) }
        val ansObj = JSONObject(c.getString(c.getColumnIndexOrThrow("answers_json")))
        val ansMap = HashMap<Int, Int>()
        val keys = ansObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            k.toIntOrNull()?.let { qid -> ansMap[qid] = ansObj.getInt(k) }
        }
        return ExamAttempt(
            rowId = c.getLong(c.getColumnIndexOrThrow("row_id")),
            examId = c.getInt(c.getColumnIndexOrThrow("exam_id")),
            isRandom = c.getInt(c.getColumnIndexOrThrow("is_random")) == 1,
            score = c.getInt(c.getColumnIndexOrThrow("score")),
            total = c.getInt(c.getColumnIndexOrThrow("total")),
            passed = c.getInt(c.getColumnIndexOrThrow("passed")) == 1,
            failedCritical = c.getInt(c.getColumnIndexOrThrow("failed_critical")) == 1,
            failedCriticalIds = critIds,
            durationSec = c.getInt(c.getColumnIndexOrThrow("duration_sec")),
            timestampMs = c.getLong(c.getColumnIndexOrThrow("timestamp_ms")),
            questionIds = qIds,
            answers = ansMap
        )
    }

    companion object {
        private const val DB_NAME = "bpass48h.db"
        private const val DB_VERSION = 1
    }
}
