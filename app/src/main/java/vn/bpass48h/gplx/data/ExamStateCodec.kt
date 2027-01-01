package vn.bpass48h.gplx.data

import org.json.JSONArray
import org.json.JSONObject
import vn.bpass48h.gplx.model.ExamAttempt
import vn.bpass48h.gplx.model.ExamInProgress

/**
 * Pure JVM codec & restoration logic shared by AppDatabase and JUnit tests.
 */
object ExamStateCodec {

    fun encodeAnswers(answers: Map<Int, Int>): String {
        val obj = JSONObject()
        answers.forEach { (qid, optionIdx) -> obj.put(qid.toString(), optionIdx) }
        return obj.toString()
    }

    fun decodeAnswers(json: String?): LinkedHashMap<Int, Int> {
        val map = LinkedHashMap<Int, Int>()
        if (json.isNullOrBlank()) return map
        val obj = JSONObject(json)
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            k.toIntOrNull()?.let { qid -> map[qid] = obj.getInt(k) }
        }
        return map
    }

    fun encodeIntList(ids: Collection<Int>): String = JSONArray(ids.toList()).toString()

    fun decodeIntList(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = JSONArray(json)
        return List(arr.length()) { idx -> arr.getInt(idx) }
    }

    fun buildInProgress(
        examId: Int,
        title: String,
        isOfficial: Boolean,
        isPracticeMode: Boolean,
        questionIdsJson: String,
        answersJson: String,
        flaggedIdsJson: String,
        currentIndex: Int,
        remainingSeconds: Int,
        updatedAtMs: Long
    ): ExamInProgress {
        val qIds = decodeIntList(questionIdsJson)
        val safeIdx = if (qIds.isEmpty()) 0 else currentIndex.coerceIn(0, qIds.lastIndex)
        return ExamInProgress(
            examId = examId,
            title = title,
            isOfficial = isOfficial,
            isPracticeMode = isPracticeMode,
            questionIds = qIds,
            answers = decodeAnswers(answersJson),
            flaggedIds = decodeIntList(flaggedIdsJson).toSet(),
            currentIndex = safeIdx,
            remainingSeconds = remainingSeconds.coerceAtLeast(0),
            updatedAtMs = updatedAtMs
        )
    }

    /**
     * Filters a restored draft against active question IDs (safe for dynamic drills like "câu sai").
     */
    fun filterAnswersForQuestions(
        savedAnswers: Map<Int, Int>,
        activeQuestionIds: List<Int>
    ): LinkedHashMap<Int, Int> {
        val activeSet = activeQuestionIds.toSet()
        val out = LinkedHashMap<Int, Int>()
        for ((qid, idx) in savedAnswers) {
            if (qid in activeSet) out[qid] = idx
        }
        return out
    }

    /**
     * Builds wrong_ids list from saved attempt when migrating legacy rows without wrong_ids_json.
     */
    fun computeWrongIds(
        questionIds: List<Int>,
        answers: Map<Int, Int>,
        correctIndexByQid: Map<Int, Int>
    ): List<Int> {
        return questionIds.filter { qid ->
            val expected = correctIndexByQid[qid] ?: return@filter false
            answers[qid] != expected
        }
    }

    fun buildHistoryAttempt(
        rowId: Long,
        examId: Int,
        isRandom: Boolean,
        score: Int,
        total: Int,
        passed: Boolean,
        failedCritical: Boolean,
        failedCriticalIdsRaw: String?,
        durationSec: Int,
        timestampMs: Long,
        questionIdsJson: String,
        answersJson: String,
        wrongIdsJson: String?
    ): ExamAttempt {
        val critIds = if (failedCriticalIdsRaw.isNullOrBlank()) {
            emptyList()
        } else {
            failedCriticalIdsRaw.split(",").mapNotNull { it.toIntOrNull() }
        }
        return ExamAttempt(
            rowId = rowId,
            examId = examId,
            isRandom = isRandom,
            score = score,
            total = total,
            passed = passed,
            failedCritical = failedCritical,
            failedCriticalIds = critIds,
            durationSec = durationSec,
            timestampMs = timestampMs,
            questionIds = decodeIntList(questionIdsJson),
            answers = decodeAnswers(answersJson),
            wrongIds = decodeIntList(wrongIdsJson)
        )
    }
}
