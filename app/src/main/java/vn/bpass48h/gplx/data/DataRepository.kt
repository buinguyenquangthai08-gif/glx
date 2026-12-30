package vn.bpass48h.gplx.data

import android.content.Context
import android.net.Uri
import vn.bpass48h.gplx.model.ExamTemplate
import vn.bpass48h.gplx.model.ImportValidationResult
import vn.bpass48h.gplx.model.Question
import vn.bpass48h.gplx.model.WeakPatternStat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

class DataRepository(private val context: Context) {

    val db: AppDatabase = AppDatabase(context)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val importedQuestionsFile = File(context.filesDir, "imported_questions_600.json")
    val importedImagesDir = File(context.filesDir, "imported_images")

    @Volatile
    private var cachedQuestions: List<Question>? = null

    @Volatile
    private var cachedQuestionMap: Map<Int, Question>? = null

    @Volatile
    private var cachedExams: List<ExamTemplate>? = null

    fun getQuestions(): List<Question> {
        cachedQuestions?.let { return it }
        synchronized(this) {
            cachedQuestions?.let { return it }
            val json = if (importedQuestionsFile.exists()) {
                importedQuestionsFile.readText(Charsets.UTF_8)
            } else {
                context.assets.open("data/questions_600.json").bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
            }
            val result = SchemaValidator.parseAndValidateQuestions(json, requireMinimumCount = 1)
            val list = if (result.valid) {
                result.questions
            } else {
                // Fallback to bundled asset if imported file became corrupted
                val fallback = context.assets.open("data/questions_600.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                SchemaValidator.parseAndValidateQuestions(fallback, requireMinimumCount = 1).questions
            }
            cachedQuestions = list
            cachedQuestionMap = list.associateBy { it.id }
            return list
        }
    }

    fun getQuestionMap(): Map<Int, Question> {
        if (cachedQuestionMap == null) getQuestions()
        return cachedQuestionMap ?: emptyMap()
    }

    fun getQuestionsByIds(ids: List<Int>): List<Question> {
        val map = getQuestionMap()
        return ids.mapNotNull { map[it] }
    }

    fun getCriticalQuestions(): List<Question> = getQuestions().filter { it.isCritical }

    fun getExamTemplates(): List<ExamTemplate> {
        cachedExams?.let { return it }
        synchronized(this) {
            cachedExams?.let { return it }
            val json = context.assets.open("data/exams_30.json")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            val list = SchemaValidator.parseExamTemplates(json)
            cachedExams = list
            return list
        }
    }

    fun getWrongPatternGroups(): List<WeakPatternStat> {
        val counts = db.getActiveWrongQuestionCounts()
        if (counts.isEmpty()) return emptyList()
        val map = getQuestionMap()
        val groups = LinkedHashMap<String, MutableList<Question>>()
        for (qid in counts.keys) {
            val q = map[qid] ?: continue
            groups.getOrPut(q.patternId) { ArrayList() }.add(q)
        }
        return groups.entries.map { (pid, list) ->
            val first = list.first()
            WeakPatternStat(
                patternId = pid,
                patternName = first.patternName,
                wrongCount = list.size,
                frameworkRef = first.frameworkRef,
                questionIds = list.map { it.id }
            )
        }.sortedByDescending { it.wrongCount }
    }

    fun isUsingImportedPack(): Boolean = importedQuestionsFile.exists()

    fun importPackFromUri(uri: Uri): ImportValidationResult {
        val name = uri.lastPathSegment?.lowercase() ?: ""
        val mime = context.contentResolver.getType(uri)?.lowercase() ?: ""
        val isZip = name.endsWith(".zip") || mime.contains("zip")

        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                if (isZip) {
                    importFromZip(stream)
                } else {
                    val jsonBytes = readLimited(stream, MAX_JSON_BYTES)
                        ?: return ImportValidationResult(false, errorMessage = "Tệp JSON vượt quá giới hạn 15 MB.")
                    val jsonStr = String(jsonBytes, Charsets.UTF_8)
                    val validation = SchemaValidator.parseAndValidateQuestions(jsonStr, requireMinimumCount = 10)
                    if (!validation.valid) return validation
                    importedQuestionsFile.writeText(jsonStr, Charsets.UTF_8)
                    invalidateCache()
                    validation
                }
            } ?: ImportValidationResult(false, errorMessage = "Không mở được tệp đã chọn.")
        } catch (e: Exception) {
            ImportValidationResult(false, errorMessage = "Lỗi nhập dữ liệu: ${e.message ?: "Không xác định"}")
        }
    }

    private fun importFromZip(inputStream: InputStream): ImportValidationResult {
        var foundJson: String? = null
        val tempImgDir = File(context.cacheDir, "import_imgs_tmp").apply {
            deleteRecursively()
            mkdirs()
        }
        var totalExtracted = 0L
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val cleanName = entry.name.replace('\\', '/')
                // Reject path traversal ("zip slip")
                if (cleanName.contains("..") || cleanName.startsWith("/")) {
                    tempImgDir.deleteRecursively()
                    return ImportValidationResult(false, errorMessage = "Tệp ZIP chứa đường dẫn không an toàn: $cleanName")
                }
                if (!entry.isDirectory) {
                    val baseName = File(cleanName).name.lowercase()
                    when {
                        baseName == "questions_600.json" || (foundJson == null && baseName.endsWith(".json")) -> {
                            val bytes = readLimited(zis, MAX_JSON_BYTES)
                                ?: run {
                                    tempImgDir.deleteRecursively()
                                    return ImportValidationResult(false, errorMessage = "Tệp JSON trong ZIP quá lớn.")
                                }
                            totalExtracted += bytes.size
                            foundJson = String(bytes, Charsets.UTF_8)
                        }
                        baseName.endsWith(".webp") || baseName.endsWith(".png") || baseName.endsWith(".jpg") -> {
                            val bytes = readLimited(zis, 2 * 1024 * 1024)
                            if (bytes != null) {
                                totalExtracted += bytes.size
                                if (totalExtracted > MAX_ZIP_TOTAL_BYTES) {
                                    tempImgDir.deleteRecursively()
                                    return ImportValidationResult(false, errorMessage = "Tổng dung lượng ZIP vượt giới hạn 40 MB.")
                                }
                                FileOutputStream(File(tempImgDir, File(cleanName).name)).use { out ->
                                    out.write(bytes)
                                }
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val jsonStr = foundJson
            ?: run {
                tempImgDir.deleteRecursively()
                return ImportValidationResult(false, errorMessage = "Không tìm thấy tệp questions_600.json bên trong ZIP.")
            }
        val validation = SchemaValidator.parseAndValidateQuestions(jsonStr, requireMinimumCount = 10)
        if (!validation.valid) {
            tempImgDir.deleteRecursively()
            return validation
        }
        importedQuestionsFile.writeText(jsonStr, Charsets.UTF_8)
        importedImagesDir.deleteRecursively()
        if (tempImgDir.listFiles()?.isNotEmpty() == true) {
            importedImagesDir.mkdirs()
            tempImgDir.listFiles()?.forEach { f ->
                f.copyTo(File(importedImagesDir, f.name), overwrite = true)
            }
        }
        tempImgDir.deleteRecursively()
        invalidateCache()
        return validation
    }

    private fun readLimited(stream: InputStream, maxBytes: Long): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = stream.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun restoreBundledPack() {
        importedQuestionsFile.delete()
        importedImagesDir.deleteRecursively()
        invalidateCache()
    }

    private fun invalidateCache() {
        synchronized(this) {
            cachedQuestions = null
            cachedQuestionMap = null
        }
    }

    // ---- Preferences ----
    fun isDarkModeEnabled(): Boolean = prefs.getBoolean(KEY_DARK_MODE, true) // Dark mode DEFAULT

    fun setDarkModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    fun isRoadmapStepDone(step: Int): Boolean = prefs.getBoolean("roadmap_step_$step", false)

    fun setRoadmapStepDone(step: Int, done: Boolean) {
        prefs.edit().putBoolean("roadmap_step_$step", done).apply()
    }

    fun getBestReflexScore(): Int = prefs.getInt(KEY_BEST_REFLEX, 0)

    fun updateBestReflexScore(score: Int) {
        if (score > getBestReflexScore()) {
            prefs.edit().putInt(KEY_BEST_REFLEX, score).apply()
        }
    }

    fun resetAll() {
        db.resetAllProgress()
        val dark = isDarkModeEnabled()
        prefs.edit().clear().putBoolean(KEY_DARK_MODE, dark).apply()
    }

    companion object {
        private const val PREFS_NAME = "bpass48h_prefs"
        private const val KEY_DARK_MODE = "dark_mode_enabled"
        private const val KEY_BEST_REFLEX = "best_reflex_score"
        private const val MAX_JSON_BYTES = 15L * 1024 * 1024
        private const val MAX_ZIP_TOTAL_BYTES = 40L * 1024 * 1024
    }
}
