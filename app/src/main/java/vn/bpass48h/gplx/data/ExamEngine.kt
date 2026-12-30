package vn.bpass48h.gplx.data

import vn.bpass48h.gplx.model.ExamResult
import vn.bpass48h.gplx.model.Question
import vn.bpass48h.gplx.model.WeakPatternStat
import kotlin.random.Random

/**
 * Pure JVM exam generator, validator, grader, and weakness-map analyzer.
 * Implements official Hạng B rules (Bộ Công an, 01/06/2025):
 *   8 Ch1 non-critical + 1 Critical + 1 Ch2 + 1 Ch3 + 1 Ch4 + 9 Ch5 + 9 Ch6 = 30 questions.
 *   20 minutes | Pass >= 27/30 | Wrong critical question = immediate FAIL.
 */
object ExamEngine {

    const val EXAM_TOTAL_QUESTIONS = 30
    const val EXAM_PASS_SCORE = 27
    const val EXAM_DURATION_SECONDS = 20 * 60

    const val QUOTA_CH1 = 8
    const val QUOTA_CRITICAL = 1
    const val QUOTA_CH2 = 1
    const val QUOTA_CH3 = 1
    const val QUOTA_CH4 = 1
    const val QUOTA_CH5 = 9
    const val QUOTA_CH6 = 9

    fun generateRandomExam(
        allQuestions: List<Question>,
        random: Random = Random.Default
    ): List<Int> {
        val ch1 = allQuestions.filter { it.chapter == 1 && !it.isCritical }.shuffled(random)
        val crit = allQuestions.filter { it.isCritical }.shuffled(random)
        val ch2 = allQuestions.filter { it.chapter == 2 && !it.isCritical }.shuffled(random)
        val ch3 = allQuestions.filter { it.chapter == 3 && !it.isCritical }.shuffled(random)
        val ch4 = allQuestions.filter { it.chapter == 4 }.shuffled(random)
        val ch5 = allQuestions.filter { it.chapter == 5 }.shuffled(random)
        val ch6 = allQuestions.filter { it.chapter == 6 }.shuffled(random)

        require(ch1.size >= QUOTA_CH1) { "Not enough Ch1 questions" }
        require(crit.size >= QUOTA_CRITICAL) { "Not enough critical questions" }
        require(ch2.size >= QUOTA_CH2) { "Not enough Ch2 questions" }
        require(ch3.size >= QUOTA_CH3) { "Not enough Ch3 questions" }
        require(ch4.size >= QUOTA_CH4) { "Not enough Ch4 questions" }
        require(ch5.size >= QUOTA_CH5) { "Not enough Ch5 questions" }
        require(ch6.size >= QUOTA_CH6) { "Not enough Ch6 questions" }

        val picked = ArrayList<Int>(EXAM_TOTAL_QUESTIONS)
        picked.addAll(ch1.take(QUOTA_CH1).map { it.id })
        picked.addAll(crit.take(QUOTA_CRITICAL).map { it.id })
        picked.addAll(ch2.take(QUOTA_CH2).map { it.id })
        picked.addAll(ch3.take(QUOTA_CH3).map { it.id })
        picked.addAll(ch4.take(QUOTA_CH4).map { it.id })
        picked.addAll(ch5.take(QUOTA_CH5).map { it.id })
        picked.addAll(ch6.take(QUOTA_CH6).map { it.id })
        return picked
    }

    fun matchesHangBStructure(questions: List<Question>): Boolean {
        if (questions.size != EXAM_TOTAL_QUESTIONS) return false
        if (questions.map { it.id }.toSet().size != EXAM_TOTAL_QUESTIONS) return false
        val crit = questions.count { it.isCritical }
        val ch1 = questions.count { it.chapter == 1 && !it.isCritical }
        val ch2 = questions.count { it.chapter == 2 && !it.isCritical }
        val ch3 = questions.count { it.chapter == 3 && !it.isCritical }
        val ch4 = questions.count { it.chapter == 4 }
        val ch5 = questions.count { it.chapter == 5 }
        val ch6 = questions.count { it.chapter == 6 }
        return crit == QUOTA_CRITICAL &&
            ch1 == QUOTA_CH1 &&
            ch2 == QUOTA_CH2 &&
            ch3 == QUOTA_CH3 &&
            ch4 == QUOTA_CH4 &&
            ch5 == QUOTA_CH5 &&
            ch6 == QUOTA_CH6
    }

    fun grade(
        examId: Int,
        title: String,
        questions: List<Question>,
        answers: Map<Int, Int>,
        durationSec: Int,
        isOfficialExam: Boolean = true
    ): ExamResult {
        val total = questions.size
        val passThreshold = if (isOfficialExam && total == EXAM_TOTAL_QUESTIONS) {
            EXAM_PASS_SCORE
        } else {
            // Drill mode: 80% threshold
            ((total * 4) + 4) / 5
        }

        var correct = 0
        var unanswered = 0
        val failedCritIds = ArrayList<Int>()
        val wrongIds = ArrayList<Int>()
        val weakMap = LinkedHashMap<String, MutableList<Question>>()

        for (q in questions) {
            val chosen = answers[q.id]
            if (chosen == null) {
                unanswered++
                wrongIds.add(q.id)
                if (q.isCritical) failedCritIds.add(q.id)
                weakMap.getOrPut(q.patternId) { ArrayList() }.add(q)
            } else if (chosen == q.correctIndex) {
                correct++
            } else {
                wrongIds.add(q.id)
                if (q.isCritical) failedCritIds.add(q.id)
                weakMap.getOrPut(q.patternId) { ArrayList() }.add(q)
            }
        }

        val failedCritical = isOfficialExam && failedCritIds.isNotEmpty()
        val passed = correct >= passThreshold && !failedCritical

        val weakPatterns = weakMap.entries.map { (pid, list) ->
            val first = list.first()
            WeakPatternStat(
                patternId = pid,
                patternName = first.patternName,
                wrongCount = list.size,
                frameworkRef = first.frameworkRef,
                questionIds = list.map { it.id }
            )
        }.sortedByDescending { it.wrongCount }

        return ExamResult(
            examId = examId,
            title = title,
            score = correct,
            total = total,
            passThreshold = passThreshold,
            passed = passed,
            failedCritical = failedCritical,
            failedCriticalIds = failedCritIds,
            unansweredCount = unanswered,
            durationSec = durationSec,
            weakPatterns = weakPatterns,
            wrongQuestionIds = wrongIds
        )
    }

    fun pickQuickTest5(
        allQuestions: List<Question>,
        frameworkRef: String,
        random: Random = Random.Default
    ): List<Int> {
        val exact = allQuestions.filter { it.frameworkRef == frameworkRef }
        if (exact.size >= 5) return exact.shuffled(random).take(5).map { it.id }
        return allQuestions.shuffled(random).take(5).map { it.id }
    }
}
