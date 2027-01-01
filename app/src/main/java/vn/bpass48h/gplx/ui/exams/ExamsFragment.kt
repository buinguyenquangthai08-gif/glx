package vn.bpass48h.gplx.ui.exams

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.databinding.FragmentExamsBinding
import vn.bpass48h.gplx.model.DrillIds
import vn.bpass48h.gplx.model.ExamCardUi
import vn.bpass48h.gplx.ui.MainActivity
import vn.bpass48h.gplx.ui.exam.ExamActivity
import vn.bpass48h.gplx.ui.review.ResultReviewActivity

class ExamsFragment : Fragment() {

    private var _binding: FragmentExamsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ExamGridAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExamsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = ExamGridAdapter { item -> onExamCardClicked(item) }
        binding.rvExams.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvExams.adapter = adapter

        binding.btnRandomExam.setOnClickListener { onRandomExamClicked() }
        refreshData()
    }

    override fun onResume() {
        super.onResume()
        refreshData()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) refreshData()
    }

    private fun refreshData() {
        if (_binding == null) return
        val repo = BPassApp.repo(requireContext())
        val templates = repo.getExamTemplates()
        val latestByExam = repo.db.getLatestAttemptsByExam()
        val passedIds = repo.db.getPassedExamIds()
        val draftsByExam = repo.db.getAllInProgressByExam()

        val cards = templates.map { t ->
            ExamCardUi(
                examId = t.id,
                title = t.title,
                latestAttempt = latestByExam[t.id],
                hasPassedOnce = t.id in passedIds,
                inProgress = draftsByExam[t.id]
            )
        }
        adapter.submitList(cards)

        val attempts = repo.db.getTotalAttemptsCount()
        binding.tvPassedCount.text = "Đậu: ${passedIds.size}/30 đề"
        binding.tvAttemptsCount.text = "$attempts lượt thi"

        val randomDraft = repo.db.getInProgress(DrillIds.RANDOM_EXAM)
        binding.btnRandomExam.text = if (randomDraft != null) {
            "Tiếp tục Đề Ngẫu Nhiên (${randomDraft.answers.size}/30)"
        } else {
            "Đề Ngẫu Nhiên Mới (30 câu • 20 phút)"
        }

        val weakest = repo.getWrongPatternGroups().firstOrNull()
        if (weakest != null) {
            binding.tvWeakestBanner.visibility = View.VISIBLE
            binding.tvWeakestBanner.text =
                "🎯 Lỗ hổng lớn nhất: ${weakest.patternName} (${weakest.wrongCount} câu sai) — Chạm xem khung →"
            binding.tvWeakestBanner.setOnClickListener {
                (activity as? MainActivity)?.openFrameworkRef(weakest.frameworkRef)
            }
        } else {
            binding.tvWeakestBanner.visibility = View.GONE
        }
    }

    private fun onExamCardClicked(item: ExamCardUi) {
        val latest = item.latestAttempt
        val draft = item.inProgress

        when {
            // Completed exam (with or without newer draft): ALWAYS show review option prominently!
            latest != null && draft != null -> {
                val options = arrayOf(
                    "Xem lại câu sai & mẹo (${latest.score}/${latest.total})",
                    "Tiếp tục bài đang làm (${draft.answers.size}/30)",
                    "Làm lại từ đầu"
                )
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("${item.title} — Đã có kết quả")
                    .setItems(options) { _, which ->
                        when (which) {
                            0 -> openReview(latest.rowId, "${item.title} — Hạng B")
                            1 -> launchFixedExam(item.examId, item.title, resetDraft = false)
                            2 -> launchFixedExam(item.examId, item.title, resetDraft = true)
                        }
                    }
                    .show()
            }
            latest != null -> {
                val statusText = if (latest.passed) "ĐẬU ${latest.score}/${latest.total}" else "TRƯỢT ${latest.score}/${latest.total}"
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("${item.title} — $statusText")
                    .setMessage("Lần làm gần nhất còn ${latest.wrongIds.size.takeIf { it > 0 } ?: (latest.total - latest.score)} câu chưa đúng. Bạn muốn làm gì?")
                    .setPositiveButton("Xem lại câu sai & mẹo") { _, _ ->
                        openReview(latest.rowId, "${item.title} — Hạng B")
                    }
                    .setNegativeButton("Làm lại từ đầu") { _, _ ->
                        launchFixedExam(item.examId, item.title, resetDraft = true)
                    }
                    .show()
            }
            else -> {
                // Never submitted yet -> opens directly and auto-resumes if draft exists
                launchFixedExam(item.examId, item.title, resetDraft = false)
            }
        }
    }

    private fun onRandomExamClicked() {
        val repo = BPassApp.repo(requireContext())
        val draft = repo.db.getInProgress(DrillIds.RANDOM_EXAM)
        if (draft != null) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Đề Ngẫu Nhiên đang làm dở")
                .setMessage("Bạn đã làm ${draft.answers.size}/${draft.questionIds.size} câu. Tiếp tục hay tạo đề mới?")
                .setPositiveButton("Tiếp tục bài dở") { _, _ ->
                    val intent = Intent(requireContext(), ExamActivity::class.java).apply {
                        putExtra(ExamActivity.EXTRA_TITLE, "Đề Ngẫu Nhiên — Hạng B")
                        putExtra(ExamActivity.EXTRA_EXAM_ID, DrillIds.RANDOM_EXAM)
                        putExtra(ExamActivity.EXTRA_IS_OFFICIAL, true)
                        putExtra(ExamActivity.EXTRA_RESET_DRAFT, false)
                        putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(draft.questionIds))
                    }
                    startActivity(intent)
                }
                .setNegativeButton("Tạo đề mới") { _, _ ->
                    launchNewRandomExam()
                }
                .show()
        } else {
            launchNewRandomExam()
        }
    }

    private fun openReview(attemptRowId: Long, title: String) {
        startActivity(
            Intent(requireContext(), ResultReviewActivity::class.java).apply {
                putExtra(ResultReviewActivity.EXTRA_ATTEMPT_ROW_ID, attemptRowId)
                putExtra(ResultReviewActivity.EXTRA_TITLE, title)
                putExtra(ResultReviewActivity.EXTRA_IS_OFFICIAL, true)
            }
        )
    }

    private fun launchFixedExam(examId: Int, title: String, resetDraft: Boolean) {
        val repo = BPassApp.repo(requireContext())
        val template = repo.getExamTemplates().firstOrNull { it.id == examId } ?: return
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, "$title — Hạng B")
            putExtra(ExamActivity.EXTRA_EXAM_ID, examId)
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, true)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, false)
            putExtra(ExamActivity.EXTRA_RESET_DRAFT, resetDraft)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(template.questionIds))
        }
        startActivity(intent)
    }

    private fun launchNewRandomExam() {
        val repo = BPassApp.repo(requireContext())
        val ids = ExamEngine.generateRandomExam(repo.getQuestions())
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, "Đề Ngẫu Nhiên — Hạng B")
            putExtra(ExamActivity.EXTRA_EXAM_ID, DrillIds.RANDOM_EXAM)
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, true)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, false)
            putExtra(ExamActivity.EXTRA_RESET_DRAFT, true)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(ids))
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
