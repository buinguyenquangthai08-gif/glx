package vn.bpass48h.gplx.ui.review

import android.app.Dialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.databinding.ActivityResultReviewBinding
import vn.bpass48h.gplx.databinding.DialogImageZoomBinding
import vn.bpass48h.gplx.databinding.ItemReviewQuestionBinding
import vn.bpass48h.gplx.databinding.ItemWrongPatternBinding
import vn.bpass48h.gplx.model.ExamAttempt
import vn.bpass48h.gplx.model.Question
import vn.bpass48h.gplx.ui.MainActivity
import vn.bpass48h.gplx.ui.exam.ExamActivity
import vn.bpass48h.gplx.util.AssetImageLoader
import vn.bpass48h.gplx.util.TextFormatter

data class ReviewItem(
    val displayIndex: Int,
    val question: Question,
    val chosenIndex: Int?
) {
    val isCorrect: Boolean get() = chosenIndex != null && chosenIndex == question.correctIndex
}

class ResultReviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityResultReviewBinding
    private lateinit var adapter: ReviewAdapter
    private var allItems: List<ReviewItem> = emptyList()
    private var attempt: ExamAttempt? = null
    private var title: String = "Kết quả"
    private var isOfficial: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResultReviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val rowId = intent.getLongExtra(EXTRA_ATTEMPT_ROW_ID, -1L)
        title = intent.getStringExtra(EXTRA_TITLE) ?: "Kết quả"
        isOfficial = intent.getBooleanExtra(EXTRA_IS_OFFICIAL, true)

        val repo = BPassApp.repo(this)
        attempt = repo.db.getAttemptByRowId(rowId)
        val att = attempt
        if (att == null) {
            finish()
            return
        }

        val qs = repo.getQuestionsByIds(att.questionIds)
        allItems = qs.mapIndexed { idx, q ->
            ReviewItem(displayIndex = idx + 1, question = q, chosenIndex = att.answers[q.id])
        }

        val result = ExamEngine.grade(
            examId = att.examId,
            title = title,
            questions = qs,
            answers = att.answers,
            durationSec = att.durationSec,
            isOfficialExam = isOfficial
        )

        binding.tvHeaderTitle.text = title
        binding.btnClose.setOnClickListener { finish() }

        // Banner
        binding.bannerResult.setBackgroundResource(
            if (result.passed) R.drawable.bg_banner_pass else R.drawable.bg_banner_fail
        )
        binding.tvVerdict.text = if (result.passed) "ĐẬU 🎉" else "TRƯỢT"
        binding.tvScoreLine.text =
            "${result.score}/${result.total} câu đúng • Thời gian: ${TextFormatter.formatDuration(result.durationSec)}"
        binding.tvVerdictReason.text = when {
            result.passed -> "Đạt chuẩn! Cần ≥ ${result.passThreshold}/${result.total} và không sai câu điểm liệt."
            result.failedCritical && result.score < result.passThreshold ->
                "Lý do: Dính câu ĐIỂM LIỆT (#${result.failedCriticalIds.joinToString(", #")}) và thiếu điểm (cần ≥ ${result.passThreshold}/${result.total})."
            result.failedCritical ->
                "Lý do: Dính câu ĐIỂM LIỆT (#${result.failedCriticalIds.joinToString(", #")}) — đủ điểm vẫn bị trượt!"
            else ->
                "Lý do: Thiếu điểm (${result.score}/${result.total}, cần tối thiểu ${result.passThreshold}/${result.total})."
        }

        // Weakness Map
        if (result.weakPatterns.isEmpty()) {
            binding.cardWeaknessMap.visibility = View.GONE
        } else {
            binding.cardWeaknessMap.visibility = View.VISIBLE
            binding.tvWeaknessSummary.text =
                "Bản đồ Lỗ Hổng: Bạn sai ${result.wrongQuestionIds.size} câu thuộc ${result.weakPatterns.size} dạng"
            binding.containerWeakPatterns.removeAllViews()
            val inflater = LayoutInflater.from(this)
            for (stat in result.weakPatterns) {
                val row = ItemWrongPatternBinding.inflate(inflater, binding.containerWeakPatterns, false)
                row.tvPatternCount.text = "${stat.wrongCount} câu"
                row.tvPatternLabel.text = stat.patternName
                row.tvPatternAction.text = "Xem mẹo →"
                row.root.setOnClickListener { openFramework(stat.frameworkRef) }
                binding.containerWeakPatterns.addView(row.root)
            }
        }

        // Action buttons
        if (result.wrongQuestionIds.isEmpty()) {
            binding.btnRetryWrong.visibility = View.GONE
        } else {
            binding.btnRetryWrong.text = "Cày ${result.wrongQuestionIds.size} câu sai"
            binding.btnRetryWrong.setOnClickListener {
                startActivity(
                    Intent(this, ExamActivity::class.java).apply {
                        putExtra(ExamActivity.EXTRA_TITLE, "Chữa câu sai — $title")
                        putExtra(ExamActivity.EXTRA_EXAM_ID, -1)
                        putExtra(ExamActivity.EXTRA_IS_OFFICIAL, false)
                        putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, true)
                        putExtra(ExamActivity.EXTRA_CLEAR_WRONG_ON_CORRECT, true)
                        putIntegerArrayListExtra(
                            ExamActivity.EXTRA_QUESTION_IDS,
                            ArrayList(result.wrongQuestionIds)
                        )
                    }
                )
            }
        }

        binding.btnRetryExam.setOnClickListener {
            startActivity(
                Intent(this, ExamActivity::class.java).apply {
                    putExtra(ExamActivity.EXTRA_TITLE, title)
                    putExtra(ExamActivity.EXTRA_EXAM_ID, att.examId)
                    putExtra(ExamActivity.EXTRA_IS_OFFICIAL, isOfficial)
                    putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, false)
                    putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(att.questionIds))
                }
            )
            finish()
        }

        // Review list
        adapter = ReviewAdapter(
            onOpenFramework = { ref -> openFramework(ref) },
            onZoomImage = { img -> openZoomDialog(img) }
        )
        binding.rvReviewList.layoutManager = LinearLayoutManager(this)
        binding.rvReviewList.adapter = adapter

        binding.chipAll.text = "Tất cả (${allItems.size})"
        binding.chipWrong.text = "Câu sai (${result.wrongQuestionIds.size})"
        binding.chipCritical.text = "Điểm liệt (${allItems.count { it.question.isCritical }})"

        binding.chipGroupFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            applyFilter(checkedIds.firstOrNull() ?: R.id.chipAll)
        }
        // Default to showing wrong questions if user got any wrong, else all
        if (result.wrongQuestionIds.isNotEmpty()) {
            binding.chipWrong.isChecked = true
            applyFilter(R.id.chipWrong)
        } else {
            applyFilter(R.id.chipAll)
        }
    }

    private fun applyFilter(chipId: Int) {
        val filtered = when (chipId) {
            R.id.chipWrong -> allItems.filter { !it.isCorrect }
            R.id.chipCritical -> allItems.filter { it.question.isCritical }
            else -> allItems
        }
        adapter.submitList(filtered)
    }

    private fun openFramework(ref: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_FRAMEWORK_REF, ref)
        }
        startActivity(intent)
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

    private class ReviewAdapter(
        private val onOpenFramework: (String) -> Unit,
        private val onZoomImage: (String) -> Unit
    ) : ListAdapter<ReviewItem, ReviewAdapter.VH>(DIFF) {

        class VH(val b: ItemReviewQuestionBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val b = ItemReviewQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return VH(b)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = getItem(position)
            val q = item.question
            val ctx = holder.itemView.context
            with(holder.b) {
                if (item.isCorrect) {
                    tvReviewStatus.text = "ĐÚNG"
                    tvReviewStatus.setBackgroundResource(R.drawable.bg_pill_emerald)
                    tvReviewStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_emerald_text))
                    cardReview.strokeColor = ContextCompat.getColor(ctx, R.color.border_subtle)
                } else {
                    tvReviewStatus.text = if (item.chosenIndex == null) "BỎ TRỐNG" else "SAI"
                    tvReviewStatus.setBackgroundResource(R.drawable.bg_pill_crimson)
                    tvReviewStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_crimson_text))
                    cardReview.strokeColor = ContextCompat.getColor(ctx, R.color.accent_crimson)
                }
                tvReviewPattern.text = "🏷️ ${q.patternName}"
                tvReviewCritical.visibility = if (q.isCritical) View.VISIBLE else View.GONE
                tvReviewQuestion.text = "Câu ${item.displayIndex} (ID #${q.id}): ${q.question}"

                if (!q.image.isNullOrBlank()) {
                    ivReviewImage.visibility = View.VISIBLE
                    AssetImageLoader.load(ctx, q.image, ivReviewImage)
                    ivReviewImage.setOnClickListener { onZoomImage(q.image) }
                } else {
                    ivReviewImage.visibility = View.GONE
                }

                if (item.isCorrect) {
                    tvChosenAnswer.visibility = View.GONE
                } else {
                    tvChosenAnswer.visibility = View.VISIBLE
                    tvChosenAnswer.text = if (item.chosenIndex == null) {
                        "✗ Bạn chưa chọn đáp án"
                    } else {
                        "✗ Bạn chọn: (${item.chosenIndex + 1}) ${q.options.getOrNull(item.chosenIndex) ?: ""}"
                    }
                }
                tvCorrectAnswer.text = "✓ Đáp án đúng: (${q.correctIndex + 1}) ${q.options[q.correctIndex]}"

                val emerald = ContextCompat.getColor(ctx, R.color.accent_emerald)
                val amber = ContextCompat.getColor(ctx, R.color.accent_amber)
                tvQuickSolve.text = TextFormatter.formatBold(
                    "🎯 CÁCH CHỐT ĐÁP ÁN: ${q.quickSolve}",
                    emerald
                )
                tvHackTip.text = TextFormatter.formatBold(
                    "💡 MẸO 3 GIÂY: ${q.hackTip}",
                    amber
                )
                btnOpenFramework.setOnClickListener { onOpenFramework(q.frameworkRef) }
            }
        }

        companion object {
            private val DIFF = object : DiffUtil.ItemCallback<ReviewItem>() {
                override fun areItemsTheSame(a: ReviewItem, b: ReviewItem) =
                    a.question.id == b.question.id && a.displayIndex == b.displayIndex
                override fun areContentsTheSame(a: ReviewItem, b: ReviewItem) = a == b
            }
        }
    }

    companion object {
        const val EXTRA_ATTEMPT_ROW_ID = "extra_attempt_row_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_IS_OFFICIAL = "extra_is_official"
    }
}
