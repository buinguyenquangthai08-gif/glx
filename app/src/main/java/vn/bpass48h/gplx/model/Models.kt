package vn.bpass48h.gplx.model

data class Question(
    val id: Int,
    val chapter: Int,
    val isCritical: Boolean,
    val question: String,
    val image: String?,
    val options: List<String>,
    val correctIndex: Int,
    val patternId: String,
    val patternName: String,
    val quickSolve: String,
    val hackTip: String,
    val frameworkRef: String
)

data class ExamTemplate(
    val id: Int,
    val title: String,
    val questionIds: List<Int>
)

data class ExamInProgress(
    val examId: Int,
    val title: String,
    val isOfficial: Boolean,
    val isPracticeMode: Boolean,
    val questionIds: List<Int>,
    val answers: Map<Int, Int>,
    val flaggedIds: Set<Int>,
    val currentIndex: Int,
    val remainingSeconds: Int,
    val updatedAtMs: Long
)

data class ExamAttempt(
    val rowId: Long = 0,
    val examId: Int, // 1..30 fixed, 0 random, negative keys for drills
    val isRandom: Boolean,
    val score: Int,
    val total: Int,
    val passed: Boolean,
    val failedCritical: Boolean,
    val failedCriticalIds: List<Int>,
    val durationSec: Int,
    val timestampMs: Long,
    val questionIds: List<Int>,
    val answers: Map<Int, Int>,
    val wrongIds: List<Int> = emptyList()
)

data class WeakPatternStat(
    val patternId: String,
    val patternName: String,
    val wrongCount: Int,
    val frameworkRef: String,
    val questionIds: List<Int>
)

data class ExamResult(
    val examId: Int,
    val title: String,
    val score: Int,
    val total: Int,
    val passThreshold: Int,
    val passed: Boolean,
    val failedCritical: Boolean,
    val failedCriticalIds: List<Int>,
    val unansweredCount: Int,
    val durationSec: Int,
    val weakPatterns: List<WeakPatternStat>,
    val wrongQuestionIds: List<Int>
)

data class ExamCardUi(
    val examId: Int,
    val title: String,
    val latestAttempt: ExamAttempt?,
    val hasPassedOnce: Boolean,
    val inProgress: ExamInProgress?
)

data class ImportValidationResult(
    val valid: Boolean,
    val questions: List<Question> = emptyList(),
    val criticalCount: Int = 0,
    val errorMessage: String? = null
)

object FrameworkRefs {
    const val TAB1_CRITICAL = "TAB1_CRITICAL"
    const val TAB1_KEYWORDS = "TAB1_KEYWORDS"
    const val TAB1_SPEED = "TAB1_SPEED"
    const val TAB1_TECH = "TAB1_TECH"
    const val TAB1_SAHINH = "TAB1_SAHINH"
    const val TAB2_SHAPES = "TAB2_SHAPES"
    const val TAB2_HIERARCHY = "TAB2_HIERARCHY"
    const val TAB2_PAIRS = "TAB2_PAIRS"

    fun tabIndexFor(ref: String): Int = if (ref.startsWith("TAB2_")) 1 else 0
}

object DrillIds {
    const val RANDOM_EXAM = 0
    const val CRITICAL_ALL = -101
    const val CRITICAL_REMAINING = -102
    const val WRONG_ALL = -103
    const val WRONG_PATTERN_BASE = -300
    const val CHAPTER_BASE = -200 // -201..-206
    const val QUICK_TEST_BASE = -400
    const val RETRY_WRONG = -500

    fun chapterId(chapter: Int): Int = CHAPTER_BASE - chapter
    fun quickTestId(ref: String): Int = QUICK_TEST_BASE - kotlin.math.abs(ref.hashCode() % 100)
}

object ChapterMeta {
    fun shortName(chapter: Int): String = when (chapter) {
        1 -> "Ch.1 Quy tắc"
        2 -> "Ch.2 Văn hóa/PCCC"
        3 -> "Ch.3 Kỹ thuật lái"
        4 -> "Ch.4 Cấu tạo xe"
        5 -> "Ch.5 Biển báo"
        6 -> "Ch.6 Sa hình"
        else -> "Ch.$chapter"
    }

    fun fullName(chapter: Int): String = when (chapter) {
        1 -> "Quy định chung & Quy tắc GT"
        2 -> "Văn hóa, Đạo đức, PCCC & Cứu hộ"
        3 -> "Kỹ thuật lái xe"
        4 -> "Cấu tạo & Sửa chữa"
        5 -> "Hệ thống biển báo đường bộ"
        6 -> "Giải thế sa hình & Tình huống"
        else -> "Chương $chapter"
    }
}
