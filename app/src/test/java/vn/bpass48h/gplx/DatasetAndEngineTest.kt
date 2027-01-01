package vn.bpass48h.gplx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.data.SchemaValidator
import vn.bpass48h.gplx.model.FrameworkRefs
import vn.bpass48h.gplx.model.Question
import java.io.File
import kotlin.random.Random

class DatasetAndEngineTest {

    private fun resolveAssetFile(relative: String): File {
        val candidates = listOf(
            File("src/main/assets/$relative"),
            File("app/src/main/assets/$relative")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot find asset $relative from cwd=${File(".").absolutePath}")
    }

    private fun loadBundledQuestions(): List<Question> {
        val json = resolveAssetFile("data/questions_600.json").readText(Charsets.UTF_8)
        val res = SchemaValidator.parseAndValidateQuestions(json, requireMinimumCount = 600)
        assertTrue("Bundled questions_600.json invalid: ${res.errorMessage}", res.valid)
        return res.questions
    }

    @Test
    fun bundledDataset_matchesOfficial2025StructureAndImages() {
        val qs = loadBundledQuestions()
        assertEquals(600, qs.size)

        // Exact chapter distribution (01/06/2025 Bộ Công an)
        assertEquals(180, qs.count { it.chapter == 1 })
        assertEquals(25, qs.count { it.chapter == 2 })
        assertEquals(58, qs.count { it.chapter == 3 })
        assertEquals(37, qs.count { it.chapter == 4 })
        assertEquals(185, qs.count { it.chapter == 5 })
        assertEquals(115, qs.count { it.chapter == 6 })

        // Exact 60 critical questions: 47 Ch1 + 2 Ch2 + 11 Ch3
        val crits = qs.filter { it.isCritical }
        assertEquals(60, crits.size)
        assertEquals(47, crits.count { it.chapter == 1 })
        assertEquals(2, crits.count { it.chapter == 2 })
        assertEquals(11, crits.count { it.chapter == 3 })

        // Verify all 318 referenced images exist on disk
        val withImage = qs.filter { it.image != null }
        assertEquals(318, withImage.size)
        for (q in withImage) {
            val f = resolveAssetFile("images/${q.image}")
            assertTrue("Missing image file ${q.image}", f.exists() && f.length() > 100L)
        }

        // Verify every question has non-empty tip & framework fields
        val validRefs = setOf(
            FrameworkRefs.TAB1_CRITICAL,
            FrameworkRefs.TAB1_KEYWORDS,
            FrameworkRefs.TAB1_SPEED,
            FrameworkRefs.TAB1_TECH,
            FrameworkRefs.TAB1_SAHINH,
            FrameworkRefs.TAB2_SHAPES,
            FrameworkRefs.TAB2_HIERARCHY,
            FrameworkRefs.TAB2_PAIRS
        )
        for (q in qs) {
            assertTrue("Empty patternId on q${q.id}", q.patternId.isNotBlank())
            assertTrue("Empty patternName on q${q.id}", q.patternName.isNotBlank())
            assertTrue("Empty quickSolve on q${q.id}", q.quickSolve.isNotBlank())
            assertTrue("Empty hackTip on q${q.id}", q.hackTip.isNotBlank())
            assertTrue("Unknown frameworkRef ${q.frameworkRef} on q${q.id}", q.frameworkRef in validRefs)
        }
    }

    @Test
    fun bundled30Exams_allMatchExactHangBQuota() {
        val qs = loadBundledQuestions()
        val map = qs.associateBy { it.id }
        val examsJson = resolveAssetFile("data/exams_30.json").readText(Charsets.UTF_8)
        val exams = SchemaValidator.parseExamTemplates(examsJson)

        assertEquals(30, exams.size)
        val covered = HashSet<Int>()
        for (exam in exams) {
            val examQs = exam.questionIds.mapNotNull { map[it] }
            assertEquals("Exam ${exam.id} has missing IDs", 30, examQs.size)
            assertTrue("Exam ${exam.id} violates 8+1+1+1+1+9+9", ExamEngine.matchesHangBStructure(examQs))
            covered.addAll(exam.questionIds)
        }
        assertTrue("30 exams should cover >= 500 unique questions, got ${covered.size}", covered.size >= 500)
    }

    @Test
    fun randomExamGenerator_producesValidExamsAcrossSeeds() {
        val qs = loadBundledQuestions()
        val map = qs.associateBy { it.id }
        for (seed in 1..20) {
            val ids = ExamEngine.generateRandomExam(qs, Random(seed))
            val picked = ids.map { map.getValue(it) }
            assertTrue("Random exam seed=$seed failed quota check", ExamEngine.matchesHangBStructure(picked))
        }
    }

    @Test
    fun grade_passFailAndCriticalFailRules() {
        val qs = loadBundledQuestions()
        val map = qs.associateBy { it.id }
        val examIds = ExamEngine.generateRandomExam(qs, Random(42))
        val examQs = examIds.map { map.getValue(it) }
        val critQ = examQs.first { it.isCritical }
        val nonCrits = examQs.filter { !it.isCritical }

        // Case 1: 27/30 with critical correct -> PASS
        val ansPass = HashMap<Int, Int>()
        examQs.forEach { ansPass[it.id] = it.correctIndex }
        nonCrits.take(3).forEach { ansPass[it.id] = (it.correctIndex + 1) % it.options.size }
        val resPass = ExamEngine.grade(1, "Test Pass", examQs, ansPass, 400, true)
        assertEquals(27, resPass.score)
        assertTrue(resPass.passed)
        assertFalse(resPass.failedCritical)

        // Case 2: 26/30 with critical correct -> FAIL (score < 27)
        val ansLow = HashMap(ansPass)
        ansLow[nonCrits[3].id] = (nonCrits[3].correctIndex + 1) % nonCrits[3].options.size
        val resLow = ExamEngine.grade(1, "Test Low", examQs, ansLow, 400, true)
        assertEquals(26, resLow.score)
        assertFalse(resLow.passed)
        assertFalse(resLow.failedCritical)

        // Case 3: 29/30 with critical WRONG -> IMMEDIATE FAIL
        val ansCritWrong = HashMap<Int, Int>()
        examQs.forEach { ansCritWrong[it.id] = it.correctIndex }
        ansCritWrong[critQ.id] = (critQ.correctIndex + 1) % critQ.options.size
        val resCrit = ExamEngine.grade(1, "Test Crit", examQs, ansCritWrong, 300, true)
        assertEquals(29, resCrit.score)
        assertFalse(resCrit.passed)
        assertTrue(resCrit.failedCritical)
        assertEquals(listOf(critQ.id), resCrit.failedCriticalIds)

        // Case 4: Critical UNANSWERED -> IMMEDIATE FAIL
        val ansCritBlank = HashMap(ansCritWrong)
        ansCritBlank.remove(critQ.id)
        val resBlank = ExamEngine.grade(1, "Test Blank", examQs, ansCritBlank, 300, true)
        assertFalse(resBlank.passed)
        assertTrue(resBlank.failedCritical)
        assertEquals(1, resBlank.unansweredCount)
    }

    @Test
    fun grade_weaknessMapGroupsAndSortsDescending() {
        val qs = loadBundledQuestions()
        val sampleSign = qs.filter { it.patternId == "SIGN_TURN_UTURN" }.take(2)
        val sampleSpeed = qs.filter { it.patternId == "RULE_DISTANCE" }.take(1)
        val testQs = sampleSign + sampleSpeed
        val res = ExamEngine.grade(
            examId = -1,
            title = "Weakness Test",
            questions = testQs,
            answers = emptyMap(),
            durationSec = 30,
            isOfficialExam = false
        )
        assertEquals(2, res.weakPatterns.size)
        assertEquals("SIGN_TURN_UTURN", res.weakPatterns[0].patternId)
        assertEquals(2, res.weakPatterns[0].wrongCount)
        assertEquals("RULE_DISTANCE", res.weakPatterns[1].patternId)
        assertEquals(1, res.weakPatterns[1].wrongCount)
    }

    @Test
    fun pickQuickTest5_returns5ValidQuestionsForAllRefs() {
        val qs = loadBundledQuestions()
        val refs = listOf(
            FrameworkRefs.TAB1_CRITICAL,
            FrameworkRefs.TAB1_KEYWORDS,
            FrameworkRefs.TAB1_SPEED,
            FrameworkRefs.TAB1_TECH,
            FrameworkRefs.TAB1_SAHINH,
            FrameworkRefs.TAB2_SHAPES,
            FrameworkRefs.TAB2_HIERARCHY,
            FrameworkRefs.TAB2_PAIRS
        )
        for (ref in refs) {
            val picked = ExamEngine.pickQuickTest5(qs, ref, Random(7))
            assertEquals("Expected 5 questions for $ref", 5, picked.size)
            assertEquals("Expected 5 unique questions for $ref", 5, picked.toSet().size)
        }
    }

    @Test
    fun schemaValidator_rejectsMalformedPacks() {
        assertFalse(SchemaValidator.parseAndValidateQuestions("").valid)
        assertFalse(SchemaValidator.parseAndValidateQuestions("not json").valid)
        assertFalse(SchemaValidator.parseAndValidateQuestions("[]", requireMinimumCount = 1).valid)

        val dupId = """[{"id":1,"chapter":1,"question":"A","options":["1","2"],"correct_index":0},{"id":1,"chapter":1,"question":"B","options":["1","2"],"correct_index":1}]"""
        assertFalse(SchemaValidator.parseAndValidateQuestions(dupId, requireMinimumCount = 1).valid)

        val badChapter = """[{"id":1,"chapter":7,"question":"A","options":["1","2"],"correct_index":0}]"""
        assertFalse(SchemaValidator.parseAndValidateQuestions(badChapter, requireMinimumCount = 1).valid)

        val badCorrect = """[{"id":1,"chapter":1,"question":"A","options":["1","2"],"correct_index":2}]"""
        assertFalse(SchemaValidator.parseAndValidateQuestions(badCorrect, requireMinimumCount = 1).valid)

        val oneOption = """[{"id":1,"chapter":1,"question":"A","options":["only"],"correct_index":0}]"""
        assertFalse(SchemaValidator.parseAndValidateQuestions(oneOption, requireMinimumCount = 1).valid)

        val valid = """[{"id":1,"chapter":1,"is_critical":true,"question":"A","options":["1","2"],"correct_index":1}]"""
        val res = SchemaValidator.parseAndValidateQuestions(valid, requireMinimumCount = 1)
        assertTrue(res.valid)
        assertEquals(1, res.criticalCount)
    }

    private fun countWords(text: String): Int {
        val cleaned = text.replace(Regex("[-–—→>+<=|:;,./()\\[\\]{}'\"!?🚨✅🧠👀💡•*]+"), " ")
        return cleaned.split(Regex("\\s+")).count { tok -> tok.any { it.isLetterOrDigit() } }
    }

    @Test
    fun bundledDataset_all600HaveUltraShort3BlocksWithoutLegalFluff() {
        val qs = loadBundledQuestions()
        val banned = listOf("theo luật", "căn cứ", "theo quy chuẩn", "theo quy định", "nghị định", "thông tư")
        for (q in qs) {
            val wp = countWords(q.patternName)
            val wq = countWords(q.quickSolve)
            val wh = countWords(q.hackTip)
            assertTrue("q${q.id} DẠNG too long ($wp): ${q.patternName}", wp in 1..6)
            assertTrue("q${q.id} CHỐT too long ($wq): ${q.quickSolve}", wq in 1..15)
            assertTrue("q${q.id} KHUNG too long ($wh): ${q.hackTip}", wh in 1..10)
            for (bp in banned) {
                assertFalse("q${q.id} quickSolve contains '$bp': ${q.quickSolve}", q.quickSolve.lowercase().contains(bp))
                assertFalse("q${q.id} hackTip contains '$bp': ${q.hackTip}", q.hackTip.lowercase().contains(bp))
            }
        }
    }

    @Test
    fun examInProgress_saveAndRestorePreservesAnswersIndexAndTimer() {
        val qIds = listOf(1, 2, 3, 4, 5)
        val answers = linkedMapOf(1 to 1, 3 to 0, 5 to 2)
        val flags = setOf(2, 5)

        val restored = vn.bpass48h.gplx.data.ExamStateCodec.buildInProgress(
            examId = 7,
            title = "Đề 07 — Hạng B",
            isOfficial = true,
            isPracticeMode = true,
            questionIdsJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeIntList(qIds),
            answersJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeAnswers(answers),
            flaggedIdsJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeIntList(flags),
            currentIndex = 3,
            remainingSeconds = 845,
            updatedAtMs = 1700000000000L
        )

        assertEquals(7, restored.examId)
        assertEquals(qIds, restored.questionIds)
        assertEquals(answers, restored.answers)
        assertEquals(flags, restored.flaggedIds)
        assertEquals(3, restored.currentIndex)
        assertEquals(845, restored.remainingSeconds)
        assertTrue(restored.isPracticeMode)

        // Filtering stale IDs keeps only active answers
        val filtered = vn.bpass48h.gplx.data.ExamStateCodec.filterAnswersForQuestions(
            restored.answers,
            listOf(1, 4, 5)
        )
        assertEquals(mapOf(1 to 1, 5 to 2), filtered)
    }

    @Test
    fun examHistory_roundTripPreservesWrongIdsAndAnswers() {
        val qs = loadBundledQuestions()
        val map = qs.associateBy { it.id }
        val examIds = ExamEngine.generateRandomExam(qs, Random(123))
        val examQs = examIds.map { map.getValue(it) }
        val nonCrits = examQs.filter { !it.isCritical }
        val critQ = examQs.first { it.isCritical }

        val answers = LinkedHashMap<Int, Int>()
        examQs.forEach { answers[it.id] = it.correctIndex }
        // Make 2 non-critical wrong and 1 unanswered
        val wrong1 = nonCrits[0]
        val wrong2 = nonCrits[1]
        val blank1 = nonCrits[2]
        answers[wrong1.id] = (wrong1.correctIndex + 1) % wrong1.options.size
        answers[wrong2.id] = (wrong2.correctIndex + 1) % wrong2.options.size
        answers.remove(blank1.id)
        // Ensure critical correct
        answers[critQ.id] = critQ.correctIndex

        val graded = ExamEngine.grade(12, "Đề 12", examQs, answers, 520, true)
        assertEquals(27, graded.score)
        assertTrue(graded.passed)
        assertEquals(setOf(wrong1.id, wrong2.id, blank1.id), graded.wrongQuestionIds.toSet())

        val reloaded = vn.bpass48h.gplx.data.ExamStateCodec.buildHistoryAttempt(
            rowId = 99L,
            examId = 12,
            isRandom = false,
            score = graded.score,
            total = graded.total,
            passed = graded.passed,
            failedCritical = graded.failedCritical,
            failedCriticalIdsRaw = graded.failedCriticalIds.joinToString(","),
            durationSec = graded.durationSec,
            timestampMs = 1700000010000L,
            questionIdsJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeIntList(examIds),
            answersJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeAnswers(answers),
            wrongIdsJson = vn.bpass48h.gplx.data.ExamStateCodec.encodeIntList(graded.wrongQuestionIds)
        )

        assertEquals(99L, reloaded.rowId)
        assertEquals(12, reloaded.examId)
        assertEquals(27, reloaded.score)
        assertTrue(reloaded.passed)
        assertEquals(answers, reloaded.answers)
        assertEquals(graded.wrongQuestionIds, reloaded.wrongIds)
    }
}
