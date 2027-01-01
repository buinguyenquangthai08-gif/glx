package vn.bpass48h.gplx.ui.practice

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.databinding.FragmentPracticeBinding
import vn.bpass48h.gplx.databinding.ItemWrongPatternBinding
import vn.bpass48h.gplx.model.ChapterMeta
import vn.bpass48h.gplx.model.DrillIds
import vn.bpass48h.gplx.ui.exam.ExamActivity
import vn.bpass48h.gplx.util.AssetImageLoader

class PracticeFragment : Fragment() {

    private var _binding: FragmentPracticeBinding? = null
    private val binding get() = _binding!!

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val repo = BPassApp.repo(requireContext())
        val result = repo.importPackFromUri(uri)
        if (result.valid) {
            AssetImageLoader.clearCache()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nhập dữ liệu thành công")
                .setMessage(
                    "Đã kiểm tra & nạp ${result.questions.size} câu hỏi hợp lệ " +
                        "(gồm ${result.criticalCount} câu điểm liệt)."
                )
                .setPositiveButton("Đóng", null)
                .show()
            refreshData()
        } else {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Gói dữ liệu không hợp lệ")
                .setMessage(result.errorMessage ?: "Không thể kiểm tra schema JSON.")
                .setPositiveButton("Đã hiểu", null)
                .show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPracticeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupSettings()
        setupCriticalButtons()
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

    private fun setupCriticalButtons() {
        binding.btnDrillAllCritical.setOnClickListener {
            val crit = BPassApp.repo(requireContext()).getCriticalQuestions()
            launchDrill(DrillIds.CRITICAL_ALL, "Cày 60 Câu Điểm Liệt", crit.map { it.id }, clearWrongOnCorrect = true)
        }
        binding.btnDrillRemainingCritical.setOnClickListener {
            val repo = BPassApp.repo(requireContext())
            val progress = repo.db.getCriticalProgressMap()
            val remaining = repo.getCriticalQuestions().filter { progress[it.id] != true }
            if (remaining.isEmpty()) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Xuất sắc! 60/60")
                    .setMessage("Bạn đã trả lời đúng toàn bộ 60 câu điểm liệt! Có muốn ôn lại cả 60 câu không?")
                    .setPositiveButton("Ôn lại") { _, _ ->
                        launchDrill(DrillIds.CRITICAL_ALL, "Ôn lại 60 Điểm Liệt", repo.getCriticalQuestions().map { it.id }, true)
                    }
                    .setNegativeButton("Đóng", null)
                    .show()
            } else {
                launchDrill(DrillIds.CRITICAL_REMAINING, "Câu Điểm Liệt Chưa Đạt (${remaining.size})", remaining.map { it.id }, true)
            }
        }
    }

    private fun setupSettings() {
        val repo = BPassApp.repo(requireContext())
        binding.switchDarkMode.isChecked = repo.isDarkModeEnabled()
        binding.switchDarkMode.setOnCheckedChangeListener { _, checked ->
            if (repo.isDarkModeEnabled() == checked) return@setOnCheckedChangeListener
            repo.setDarkModeEnabled(checked)
            AppCompatDelegate.setDefaultNightMode(
                if (checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        binding.btnImportPack.setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "application/zip", "*/*"))
        }

        binding.btnRestoreDefault.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Khôi phục dữ liệu gốc?")
                .setMessage("Gỡ gói dữ liệu nhập ngoài và quay về bộ 600 câu chuẩn tích hợp sẵn.")
                .setPositiveButton("Khôi phục") { _, _ ->
                    repo.restoreBundledPack()
                    AssetImageLoader.clearCache()
                    refreshData()
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        binding.btnResetProgress.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Xóa toàn bộ tiến độ?")
                .setMessage("Lịch sử 30 đề, tiến độ 60 câu điểm liệt và sổ tay câu sai sẽ bị xóa.")
                .setPositiveButton("Xóa") { _, _ ->
                    repo.resetAll()
                    refreshData()
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        binding.btnAbout.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nguồn dữ liệu & Bản quyền")
                .setMessage(
                    "B-Pass 48H — Ôn thi lý thuyết GPLX Hạng B (Bộ Công an, áp dụng 01/06/2025).\n\n" +
                        "• Cấu trúc chuẩn: 8 QT + 1 Điểm liệt + 1 VH + 1 KT + 1 CT + 9 Biển + 9 Sa hình.\n" +
                        "• Danh sách 60 câu điểm liệt: Công văn 2262/CSGT-P5 (47 Ch.1 + 2 Ch.2 + 11 Ch.3).\n\n" +
                        "Nguồn ngân hàng 600 câu & hình minh họa (giấy phép MIT):\n" +
                        "Copyright (c) 2024-2026 Thi Thanh Chuong\n" +
                        "https://github.com/thichuong/On_THI_GPLX_B\n\n" +
                        "Ứng dụng hoạt động hoàn toàn offline, phục vụ mục đích giáo dục và không đại diện cơ quan nhà nước."
                )
                .setPositiveButton("Đóng", null)
                .show()
        }
    }

    private fun refreshData() {
        if (_binding == null) return
        val repo = BPassApp.repo(requireContext())
        val allQuestions = repo.getQuestions()
        val critQuestions = repo.getCriticalQuestions()
        val critProgress = repo.db.getCriticalProgressMap()
        val masteredCrit = critQuestions.count { critProgress[it.id] == true }

        binding.pbCritical.max = critQuestions.size.coerceAtLeast(1)
        binding.pbCritical.progress = masteredCrit
        binding.tvCriticalProgress.text = "$masteredCrit/${critQuestions.size} đạt"

        // Wrong groups
        val groups = repo.getWrongPatternGroups()
        val totalWrong = groups.sumOf { it.wrongCount }
        binding.tvWrongTotalBadge.text = "$totalWrong câu"
        binding.containerWrongGroups.removeAllViews()
        if (groups.isEmpty()) {
            binding.tvWrongEmpty.visibility = View.VISIBLE
            binding.wrongActionsRow.visibility = View.GONE
        } else {
            binding.tvWrongEmpty.visibility = View.GONE
            binding.wrongActionsRow.visibility = View.VISIBLE
            val inflater = LayoutInflater.from(requireContext())
            for (g in groups) {
                val row = ItemWrongPatternBinding.inflate(inflater, binding.containerWrongGroups, false)
                row.tvPatternCount.text = "${g.wrongCount} câu"
                row.tvPatternLabel.text = g.patternName
                row.tvPatternAction.text = "Cày →"
                row.root.setOnClickListener {
                    val pid = DrillIds.WRONG_PATTERN_BASE - kotlin.math.abs(g.patternId.hashCode() % 90)
                    launchDrill(pid, "Vá lỗ hổng: ${g.patternName}", g.questionIds, clearWrongOnCorrect = true)
                }
                binding.containerWrongGroups.addView(row.root)
            }
            binding.btnDrillAllWrong.setOnClickListener {
                val allWrongIds = groups.flatMap { it.questionIds }
                launchDrill(DrillIds.WRONG_ALL, "Cày sạch câu sai ($totalWrong câu)", allWrongIds, clearWrongOnCorrect = true)
            }
            binding.btnClearWrong.setOnClickListener {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Xóa sổ tay câu sai?")
                    .setMessage("Bạn có chắc muốn dọn sạch danh sách câu hay sai?")
                    .setPositiveButton("Xóa") { _, _ ->
                        repo.db.clearAllWrongQuestions()
                        refreshData()
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        // Chapters
        binding.containerChapters.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        for (ch in 1..6) {
            val chQs = allQuestions.filter { it.chapter == ch }
            val row = ItemWrongPatternBinding.inflate(inflater, binding.containerChapters, false)
            row.tvPatternCount.setBackgroundResource(R.drawable.bg_pill_sky)
            row.tvPatternCount.setTextColor(requireContext().getColor(R.color.accent_sky_text))
            row.tvPatternCount.text = "${chQs.size} câu"
            row.tvPatternLabel.text = "Ch.$ch: ${ChapterMeta.fullName(ch)}"
            row.tvPatternAction.text = "Học →"
            row.tvPatternAction.setTextColor(requireContext().getColor(R.color.accent_sky))
            row.root.setOnClickListener {
                launchDrill(DrillIds.chapterId(ch), "Chương $ch: ${ChapterMeta.shortName(ch)}", chQs.map { it.id }, clearWrongOnCorrect = true)
            }
            binding.containerChapters.addView(row.root)
        }

        // Pack status
        val isCustom = repo.isUsingImportedPack()
        binding.tvPackSource.text = if (isCustom) {
            "Đang dùng gói TÙY CHỈNH: ${allQuestions.size} câu (${critQuestions.size} điểm liệt)."
        } else {
            "Đang dùng bộ GỐC tích hợp sẵn: ${allQuestions.size} câu (${critQuestions.size} điểm liệt) • 318 hình offline."
        }
        binding.btnRestoreDefault.visibility = if (isCustom) View.VISIBLE else View.GONE
    }

    private fun launchDrill(drillId: Int, title: String, qids: List<Int>, clearWrongOnCorrect: Boolean) {
        if (qids.isEmpty()) return
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, title)
            putExtra(ExamActivity.EXTRA_EXAM_ID, drillId)
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, false)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, true)
            putExtra(ExamActivity.EXTRA_CLEAR_WRONG_ON_CORRECT, clearWrongOnCorrect)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(qids))
        }
        startActivity(intent)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
