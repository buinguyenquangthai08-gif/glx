package vn.bpass48h.gplx.ui.exam

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.databinding.ActivityExamBinding
import vn.bpass48h.gplx.databinding.DialogImageZoomBinding
import vn.bpass48h.gplx.databinding.ItemAnswerOptionBinding
import vn.bpass48h.gplx.databinding.ItemQuestionSlotBinding
import vn.bpass48h.gplx.model.ChapterMeta
import vn.bpass48h.gplx.model.ExamAttempt
import vn.bpass48h.gplx.model.Question
import vn.bpass48h.gplx.ui.MainActivity
import vn.bpass48h.gplx.ui.review.ResultReviewActivity
import vn.bpass48h.gplx.util.AssetImageLoader
import vn.bpass48h.gplx.util.TextFormatter

class ExamActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExamBinding
    private lateinit var questions: List<Question>
    private lateinit var slotAdapter: SlotAdapter

    private var examId: Int = -1
    private var examTitle: String = "Bài thi"
    private var isOfficial: Boolean = true
    private var isPracticeMode: Boolean = false
    private var clearWrongOnCorrect: Boolean = false

    private var currentIndex: Int = 0
    private val answers = LinkedHashMap<Int, Int>()
    private val flaggedIds = HashSet<Int>()
    private var timer: CountDownTimer? = null
    private var remainingSec: Int = ExamEngine.EXAM_DURATION_SECONDS
    private var startedAtMs: Long = 0L
    private var submitted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExamBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val repo = BPassApp.repo(this)
        examTitle = intent.getStringExtra(EXTRA_TITLE) ?: "Phòng thi Hạng B"
        examId = intent.getIntExtra(EXTRA_EXAM_ID, -1)
        isOfficial = intent.getBooleanExtra(EXTRA_IS_OFFICIAL, true)
        isPracticeMode = intent.getBooleanExtra(EXTRA_START_PRACTICE_MODE, false)
        clearWrongOnCorrect = intent.getBooleanExtra(EXTRA_CLEAR_WRONG_ON_CORRECT, false)

        val ids = intent.getIntegerArrayListExtra(EXTRA_QUESTION_IDS) ?: arrayListOf()
        questions = repo.getQuestionsByIds(ids)
        if (questions.isEmpty()) {
            finish()
            return
        }

        startedAtMs = System.currentTimeMillis()
        binding.tvExamHeaderTitle.text = examTitle

        setupModeToggle()
        setupSlots()
        setupNavButtons()
        setupBackHandling()

        if (isOfficial) {
            startCountdown()
        } else {
            binding.tvTimer.text = "${questions.size} câu"
        }

        renderCurrentQuestion()
    }

    private fun setupModeToggle() {
        binding.modeToggleGroup.check(if (isPracticeMode) R.id.btnModePractice else R.id.btnModeReal)
        binding.modeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            isPracticeMode = checkedId == R.id.btnModePractice
            renderCurrentQuestion()
            slotAdapter.notifyDataSetChanged()
        }
    }

    private fun setupSlots() {
        slotAdapter = SlotAdapter { idx ->
            currentIndex = idx
            renderCurrentQuestion()
        }
        binding.rvQuickSlots.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvQuickSlots.adapter = slotAdapter

        binding.btnOpenGrid.setOnClickListener { showFullGridSheet() }
    }

    private fun setupNavButtons() {
        binding.btnBack.setOnClickListener { confirmExit() }
        binding.btnSubmitTop.setOnClickListener { confirmSubmit() }
        binding.btnPrev.setOnClickListener {
            if (currentIndex > 0) {
                currentIndex--
                renderCurrentQuestion()
            }
        }
        binding.btnFlag.setOnClickListener {
            val q = questions[currentIndex]
            if (!flaggedIds.add(q.id)) flaggedIds.remove(q.id)
            updateFlagButton(q)
            slotAdapter.notifyItemChanged(currentIndex)
        }
        binding.btnNext.setOnClickListener {
            if (currentIndex < questions.lastIndex) {
                currentIndex++
                renderCurrentQuestion()
            } else {
                confirmSubmit()
            }
        }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    confirmExit()
                }
            }
        )
    }

    private fun startCountdown() {
        timer?.cancel()
        remainingSec = ExamEngine.EXAM_DURATION_SECONDS
        timer = object : CountDownTimer(remainingSec * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                remainingSec = (millisUntilFinished / 1000L).toInt()
                binding.tvTimer.text = TextFormatter.formatTimer(remainingSec)
                when {
                    remainingSec < 60 -> {
                        binding.tvTimer.setBackgroundResource(R.drawable.bg_pill_crimson)
                        binding.tvTimer.setTextColor(
                            ContextCompat.getColor(this@ExamActivity, R.color.accent_crimson_text)
                        )
                    }
                    remainingSec < 180 -> {
                        binding.tvTimer.setBackgroundResource(R.drawable.bg_pill_amber)
                        binding.tvTimer.setTextColor(
                            ContextCompat.getColor(this@ExamActivity, R.color.accent_amber_text)
                        )
                    }
                }
            }

            override fun onFinish() {
                remainingSec = 0
                binding.tvTimer.text = "00:00"
                if (!submitted) submitAndFinish()
            }
        }.start()
    }

    private fun renderCurrentQuestion() {
        val q = questions[currentIndex]
        val chosen = answers[q.id]

        binding.tvProgressCounter.text = "Câu ${currentIndex + 1}/${questions.size} • Đã chọn ${answers.size}"
        binding.tvQuestionIdBadge.text = "Câu ${currentIndex + 1} • ID #${q.id}"
        binding.tvChapterBadge.text = ChapterMeta.shortName(q.chapter)
        // Show critical badge during Practice/Drill mode; hide in Real Exam simulation until graded
        binding.tvCriticalBadge.visibility =
            if (q.isCritical && (isPracticeMode || !isOfficial)) View.VISIBLE else View.GONE
        binding.tvQuestionText.text = q.question

        if (!q.image.isNullOrBlank()) {
            binding.imageContainer.visibility = View.VISIBLE
            AssetImageLoader.load(this, q.image, binding.ivQuestionImage)
            binding.imageContainer.setOnClickListener { openZoomDialog(q.image) }
        } else {
            binding.imageContainer.visibility = View.GONE
        }

        // Answer options
        binding.optionsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        q.options.forEachIndexed { idx, optText ->
            val ob = ItemAnswerOptionBinding.inflate(inflater, binding.optionsContainer, false)
            ob.tvOptionNumber.text = "${idx + 1}"
            ob.tvOptionText.text = optText

            val bgRes = when {
                isPracticeMode && chosen != null && idx == q.correctIndex -> R.drawable.bg_option_correct
                isPracticeMode && chosen == idx && idx != q.correctIndex -> R.drawable.bg_option_wrong
                chosen == idx -> R.drawable.bg_option_selected
                else -> R.drawable.bg_option_default
            }
            ob.optionRoot.setBackgroundResource(bgRes)
            ob.tvOptionNumber.setBackgroundResource(
                when {
                    isPracticeMode && chosen != null && idx == q.correctIndex -> R.drawable.bg_pill_emerald
                    isPracticeMode && chosen == idx && idx != q.correctIndex -> R.drawable.bg_pill_crimson
                    chosen == idx -> R.drawable.bg_pill_sky
                    else -> R.drawable.bg_pill_elevated
                }
            )

            ob.optionRoot.setOnClickListener {
                // Allow changing choice in Real Exam mode; record outcome immediately in Practice Mode
                if (isPracticeMode && chosen != null) return@setOnClickListener
                answers[q.id] = idx
                if (isPracticeMode) {
                    val repo = BPassApp.repo(this)
                    repo.db.recordAnswerOutcome(
                        questionId = q.id,
                        patternId = q.patternId,
                        isCritical = q.isCritical,
                        isCorrect = idx == q.correctIndex,
                        isDrillClearing = clearWrongOnCorrect
                    )
                }
                renderCurrentQuestion()
                slotAdapter.notifyItemChanged(currentIndex)
            }
            binding.optionsContainer.addView(ob.root)
        }

        // Instant 3-tier tip in Practice Mode after selecting
        if (isPracticeMode && chosen != null) {
            binding.instantTipCard.visibility = View.VISIBLE
            binding.tvTipPattern.text = "🏷️ DẠNG CÂU: ${q.patternName}"
            binding.tvTipCritical.visibility = if (q.isCritical) View.VISIBLE else View.GONE
            val emerald = ContextCompat.getColor(this, R.color.accent_emerald)
            val amber = ContextCompat.getColor(this, R.color.accent_amber)
            binding.tvTipQuickSolve.text = TextFormatter.formatBold(
                "🎯 CÁCH CHỐT: ${q.quickSolve}",
                emerald
            )
            binding.tvTipHack.text = TextFormatter.formatBold(
                "💡 MẸO 3 GIÂY: ${q.hackTip}",
                amber
            )
            binding.btnTipOpenFramework.setOnClickListener {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(MainActivity.EXTRA_OPEN_FRAMEWORK_REF, q.frameworkRef)
                }
                startActivity(intent)
            }
        } else {
            binding.instantTipCard.visibility = View.GONE
        }

        updateFlagButton(q)
        binding.btnPrev.isEnabled = currentIndex > 0
        binding.btnNext.text = if (currentIndex == questions.lastIndex) {
            getString(R.string.submit_exam)
        } else {
            getString(R.string.btn_next)
        }
        binding.questionScroll.scrollTo(0, 0)
        slotAdapter.notifyDataSetChanged()
        binding.rvQuickSlots.scrollToPosition(currentIndex)
    }

    private fun updateFlagButton(q: Question) {
        val flagged = flaggedIds.contains(q.id)
        binding.btnFlag.text = if (flagged) getString(R.string.btn_flagged) else getString(R.string.btn_flag)
        binding.btnFlag.setTextColor(
            ContextCompat.getColor(this, if (flagged) R.color.accent_amber else R.color.text_primary)
        )
    }

    private fun openZoomDialog(imageName: String) {
        val bmp = AssetImageLoader.loadBitmapSync(this, imageName) ?: return
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val zb = DialogImageZoomBinding.inflate(layoutInflater)
        zb.zoomImageView.setImageBitmap(bmp)
        zb.btnCloseZoom.setOnClickListener { dialog.dismiss() }
        dialog.setContentView(zb.root)
        dialog.show()
    }

    private fun showFullGridSheet() {
        val sheet = BottomSheetDialog(this)
        val rv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@ExamActivity, 6)
            setPadding(24, 28, 24, 36)
            adapter = SlotAdapter { idx ->
                currentIndex = idx
                renderCurrentQuestion()
                sheet.dismiss()
            }
        }
        sheet.setContentView(rv)
        sheet.show()
    }

    private fun confirmExit() {
        if (answers.isEmpty()) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Thoát khỏi bài làm?")
            .setMessage("Bạn đã trả lời ${answers.size}/${questions.size} câu. Nộp bài để xem chữa bài hay thoát?")
            .setPositiveButton("Nộp & Chấm") { _, _ -> submitAndFinish() }
            .setNegativeButton("Thoát", { _, _ -> finish() })
            .setNeutralButton("Làm tiếp", null)
            .show()
    }

    private fun confirmSubmit() {
        val unanswered = questions.size - answers.size
        if (unanswered == 0) {
            submitAndFinish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Nộp bài ngay?")
            .setMessage("Còn $unanswered câu chưa chọn đáp án (sẽ tính sai). Bạn muốn nộp bài?")
            .setPositiveButton("Nộp bài") { _, _ -> submitAndFinish() }
            .setNegativeButton("Kiểm tra lại", null)
            .show()
    }

    private fun submitAndFinish() {
        if (submitted) return
        submitted = true
        timer?.cancel()

        val elapsedSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).toInt()
            .coerceAtLeast(1)
        val result = ExamEngine.grade(
            examId = examId,
            title = examTitle,
            questions = questions,
            answers = answers,
            durationSec = elapsedSec,
            isOfficialExam = isOfficial
        )

        val repo = BPassApp.repo(this)
        // Record every question outcome into wrong-question notebook & critical progress
        for (q in questions) {
            val chosen = answers[q.id]
            val correct = chosen != null && chosen == q.correctIndex
            if (!(isPracticeMode && chosen != null)) {
                // Avoid double-incrementing wrong count if already recorded live in practice mode
                repo.db.recordAnswerOutcome(
                    questionId = q.id,
                    patternId = q.patternId,
                    isCritical = q.isCritical,
                    isCorrect = correct,
                    isDrillClearing = clearWrongOnCorrect
                )
            }
        }

        val attemptRowId = repo.db.saveExamAttempt(
            ExamAttempt(
                examId = examId,
                isRandom = examId == 0,
                score = result.score,
                total = result.total,
                passed = result.passed,
                failedCritical = result.failedCritical,
                failedCriticalIds = result.failedCriticalIds,
                durationSec = elapsedSec,
                timestampMs = System.currentTimeMillis(),
                questionIds = questions.map { it.id },
                answers = HashMap(answers)
            )
        )

        val intent = Intent(this, ResultReviewActivity::class.java).apply {
            putExtra(ResultReviewActivity.EXTRA_ATTEMPT_ROW_ID, attemptRowId)
            putExtra(ResultReviewActivity.EXTRA_TITLE, examTitle)
            putExtra(ResultReviewActivity.EXTRA_IS_OFFICIAL, isOfficial)
        }
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private inner class SlotAdapter(
        private val onPick: (Int) -> Unit
    ) : RecyclerView.Adapter<SlotAdapter.VH>() {

        inner class VH(val b: ItemQuestionSlotBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemQuestionSlotBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun getItemCount(): Int = questions.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val q = questions[position]
            val chosen = answers[q.id]
            val isCurrent = position == currentIndex
            val flagged = flaggedIds.contains(q.id)
            val tv = holder.b.tvSlotNumber
            tv.text = "${position + 1}"

            val bg = when {
                isCurrent -> R.drawable.bg_option_selected
                isPracticeMode && chosen != null && chosen == q.correctIndex -> R.drawable.bg_option_correct
                isPracticeMode && chosen != null && chosen != q.correctIndex -> R.drawable.bg_option_wrong
                flagged -> R.drawable.bg_card_amber_outline
                chosen != null -> R.drawable.bg_pill_sky
                else -> R.drawable.bg_slot_circle
            }
            tv.setBackgroundResource(bg)
            tv.setTextColor(
                ContextCompat.getColor(
                    this@ExamActivity,
                    when {
                        isCurrent -> R.color.accent_sky_text
                        flagged -> R.color.accent_amber_text
                        else -> R.color.text_primary
                    }
                )
            )
            tv.setOnClickListener { onPick(position) }
        }
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_EXAM_ID = "extra_exam_id"
        const val EXTRA_IS_OFFICIAL = "extra_is_official"
        const val EXTRA_START_PRACTICE_MODE = "extra_start_practice_mode"
        const val EXTRA_CLEAR_WRONG_ON_CORRECT = "extra_clear_wrong_on_correct"
        const val EXTRA_QUESTION_IDS = "extra_question_ids"
    }
}
