package vn.bpass48h.gplx.data

import org.json.JSONArray
import org.json.JSONObject
import vn.bpass48h.gplx.model.ExamTemplate
import vn.bpass48h.gplx.model.ImportValidationResult
import vn.bpass48h.gplx.model.Question

/**
 * Pure JVM JSON parser & strict schema validator for questions_600.json and exams_30.json.
 * Zero Android dependencies so it can be unit-tested directly with JUnit.
 */
object SchemaValidator {

    fun parseAndValidateQuestions(
        jsonString: String,
        requireMinimumCount: Int = 10
    ): ImportValidationResult {
        if (jsonString.isBlank()) {
            return ImportValidationResult(valid = false, errorMessage = "Tệp JSON rỗng.")
        }
        val array = try {
            JSONArray(jsonString)
        } catch (e: Exception) {
            return ImportValidationResult(
                valid = false,
                errorMessage = "JSON không hợp lệ: ${e.message ?: "Lỗi cú pháp"}"
            )
        }

        if (array.length() < requireMinimumCount) {
            return ImportValidationResult(
                valid = false,
                errorMessage = "Số lượng câu hỏi quá ít (${array.length()}), cần tối thiểu $requireMinimumCount câu."
            )
        }

        val seenIds = HashSet<Int>(array.length())
        val parsed = ArrayList<Question>(array.length())
        var criticalCount = 0

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i)
                ?: return ImportValidationResult(false, errorMessage = "Phần tử #$i không phải đối tượng JSON.")

            val id = obj.optInt("id", -1)
            if (id <= 0) {
                return ImportValidationResult(false, errorMessage = "Câu vị trí #$i thiếu trường 'id' hợp lệ (> 0).")
            }
            if (!seenIds.add(id)) {
                return ImportValidationResult(false, errorMessage = "Trùng ID câu hỏi: $id.")
            }

            val chapter = obj.optInt("chapter", -1)
            if (chapter !in 1..6) {
                return ImportValidationResult(false, errorMessage = "Câu #$id có 'chapter'=$chapter không hợp lệ (chỉ 1..6).")
            }

            val questionText = obj.optString("question", "").trim()
            if (questionText.isEmpty()) {
                return ImportValidationResult(false, errorMessage = "Câu #$id bị trống nội dung 'question'.")
            }

            val optionsJson = obj.optJSONArray("options")
                ?: return ImportValidationResult(false, errorMessage = "Câu #$id thiếu mảng 'options'.")
            if (optionsJson.length() < 2) {
                return ImportValidationResult(false, errorMessage = "Câu #$id phải có ít nhất 2 đáp án.")
            }
            val options = ArrayList<String>(optionsJson.length())
            for (j in 0 until optionsJson.length()) {
                val opt = optionsJson.optString(j, "").trim()
                if (opt.isEmpty()) {
                    return ImportValidationResult(false, errorMessage = "Câu #$id có đáp án #$j rỗng.")
                }
                options.add(opt)
            }

            val correctIndex = obj.optInt("correct_index", -1)
            if (correctIndex !in 0 until options.size) {
                return ImportValidationResult(
                    false,
                    errorMessage = "Câu #$id có 'correct_index'=$correctIndex ngoài phạm vi 0..${options.size - 1}."
                )
            }

            val isCritical = obj.optBoolean("is_critical", false)
            if (isCritical) criticalCount++

            val rawImage = if (obj.isNull("image")) null else obj.optString("image", "").trim()
            val image = rawImage?.takeIf { it.isNotEmpty() }

            val patternId = obj.optString("pattern_id", "").trim().ifEmpty { "GENERAL_CH$chapter" }
            val patternName = obj.optString("pattern_name", "").trim().ifEmpty { "Chương $chapter" }
            val quickSolve = obj.optString("quick_solve", "").trim().ifEmpty {
                "Chốt đáp án: **${options[correctIndex]}**"
            }
            val hackTip = obj.optString("hack_tip", "").trim().ifEmpty {
                "Đọc kỹ từ khóa chính trong câu hỏi và loại trừ phương án sai."
            }
            val frameworkRef = obj.optString("framework_ref", "").trim().ifEmpty {
                when (chapter) {
                    5 -> "TAB2_SHAPES"
                    6 -> "TAB1_SAHINH"
                    3, 4 -> "TAB1_TECH"
                    else -> "TAB1_KEYWORDS"
                }
            }

            parsed.add(
                Question(
                    id = id,
                    chapter = chapter,
                    isCritical = isCritical,
                    question = questionText,
                    image = image,
                    options = options,
                    correctIndex = correctIndex,
                    patternId = patternId,
                    patternName = patternName,
                    quickSolve = quickSolve,
                    hackTip = hackTip,
                    frameworkRef = frameworkRef
                )
            )
        }

        return ImportValidationResult(
            valid = true,
            questions = parsed,
            criticalCount = criticalCount
        )
    }

    fun parseExamTemplates(jsonString: String): List<ExamTemplate> {
        val array = JSONArray(jsonString)
        val result = ArrayList<ExamTemplate>(array.length())
        for (i in 0 until array.length()) {
            val obj: JSONObject = array.getJSONObject(i)
            val id = obj.getInt("id")
            val title = obj.getString("title")
            val qidsJson = obj.getJSONArray("question_ids")
            val qids = ArrayList<Int>(qidsJson.length())
            for (j in 0 until qidsJson.length()) {
                qids.add(qidsJson.getInt(j))
            }
            result.add(ExamTemplate(id = id, title = title, questionIds = qids))
        }
        return result
    }
}
