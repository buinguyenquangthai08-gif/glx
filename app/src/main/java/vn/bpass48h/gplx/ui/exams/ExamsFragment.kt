package vn.bpass48h.gplx.ui.exams

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.databinding.FragmentExamsBinding
import vn.bpass48h.gplx.model.ExamCardUi
import vn.bpass48h.gplx.ui.MainActivity
import vn.bpass48h.gplx.ui.exam.ExamActivity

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
        adapter = ExamGridAdapter { item -> launchFixedExam(item.examId, item.title) }
        binding.rvExams.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.rvExams.adapter = adapter

        binding.btnRandomExam.setOnClickListener { launchRandomExam() }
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
        val bestByExam = repo.db.getBestAttemptsByExam()
        val cards = templates.map { t ->
            ExamCardUi(examId = t.id, title = t.title, bestAttempt = bestByExam[t.id])
        }
        adapter.submitList(cards)

        val passed = bestByExam.values.count { it.passed }
        val attempts = repo.db.getTotalAttemptsCount()
        binding.tvPassedCount.text = "Đậu: $passed/30 đề"
        binding.tvAttemptsCount.text = "$attempts lượt thi"

        val weakest = repo.getWrongPatternGroups().firstOrNull()
        if (weakest != null) {
            binding.tvWeakestBanner.visibility = View.VISIBLE
            binding.tvWeakestBanner.text =
                "🎯 Lỗ hổng lớn nhất: ${weakest.patternName} (${weakest.wrongCount} câu sai) — Chạm xem khung mẹo →"
            binding.tvWeakestBanner.setOnClickListener {
                (activity as? MainActivity)?.openFrameworkRef(weakest.frameworkRef)
            }
        } else {
            binding.tvWeakestBanner.visibility = View.GONE
        }
    }

    private fun launchFixedExam(examId: Int, title: String) {
        val repo = BPassApp.repo(requireContext())
        val template = repo.getExamTemplates().firstOrNull { it.id == examId } ?: return
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, "$title — Hạng B")
            putExtra(ExamActivity.EXTRA_EXAM_ID, examId)
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, true)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, false)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(template.questionIds))
        }
        startActivity(intent)
    }

    private fun launchRandomExam() {
        val repo = BPassApp.repo(requireContext())
        val ids = ExamEngine.generateRandomExam(repo.getQuestions())
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, "Đề Ngẫu Nhiên — Hạng B")
            putExtra(ExamActivity.EXTRA_EXAM_ID, 0)
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, true)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, false)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(ids))
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
