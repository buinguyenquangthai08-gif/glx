package vn.bpass48h.gplx.ui.framework

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.data.ExamEngine
import vn.bpass48h.gplx.databinding.FragmentFrameworkBinding
import vn.bpass48h.gplx.model.FrameworkRefs
import vn.bpass48h.gplx.ui.MainActivity
import vn.bpass48h.gplx.ui.exam.ExamActivity
import vn.bpass48h.gplx.util.TextFormatter

class FrameworkFragment : Fragment() {

    private var _binding: FragmentFrameworkBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFrameworkBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        populateRescueBoard()
        populateCheatContent()
        setupRoadmap()
        setupExpandableCards()
        setupQuickTests()
    }

    private fun populateRescueBoard() {
        val ctx = requireContext()
        val crimson = ContextCompat.getColor(ctx, R.color.accent_crimson)
        val emerald = ContextCompat.getColor(ctx, R.color.accent_emerald)
        val sky = ContextCompat.getColor(ctx, R.color.accent_sky)
        val amber = ContextCompat.getColor(ctx, R.color.accent_amber)

        binding.tvRescue1.text = TextFormatter.formatBold(
            "**1. ĐIỂM LIỆT (5 từ khóa auto chọn)**\n" +
                "• **Nghiêm cấm / Không được phép**\n" +
                "• **Giảm tốc, nhường đường, đi sát phải**\n" +
                "• **Cao tốc:** cấm lùi, quay đầu, làn khẩn\n" +
                "• **Cồn = 0 tuyệt đối** • Ray dừng **5m**",
            crimson
        )

        binding.tvRescue2.text = TextFormatter.formatBold(
            "**2. SA HÌNH (5 bước bất bại)**\n" +
                "• **B1 Chớm:** lọt hẳn giao lộ → đi trước\n" +
                "• **B2 Ưu:** **Hỏa → Quân → Công → Thương**\n" +
                "• **B3 Đường:** thoi vàng / mũi tên đậm\n" +
                "• **B4–5 Hướng:** phải trống → phải → thẳng → trái • Vòng xuyến nhường **TRÁI**",
            emerald
        )

        binding.tvRescue3.text = TextFormatter.formatBold(
            "**3. BIỂN BÁO (1 giây nhận diện)**\n" +
                "• **Tròn đỏ:** Cấm • **Tam giác vàng:** Nguy hiểm\n" +
                "• **Tròn xanh:** Hiệu lệnh • **Vuông xanh:** Chỉ dẫn\n" +
                "• **Cấm nhỏ cấm lớn:** Con → Tải → Kéo → Moóc\n" +
                "• **Cấm rẽ trái KHÔNG cấm quay đầu**",
            sky
        )

        binding.tvRescue4.text = TextFormatter.formatBold(
            "**4. TỐC ĐỘ & KHOẢNG CÁCH**\n" +
                "• **Trong phố:** đôi **60** | thường **50**\n" +
                "• **Ngoài phố:** **90 – 80 – 70 – 60** (1 làn trừ 10)\n" +
                "• **Mốc:** **28 chỗ**, **3.5 tấn** • gắn máy **40**\n" +
                "• **Khoảng cách ≈ V_max − 30** (60→35, 80→55, 100→70, 120→100)",
            amber
        )

        binding.tvRescue5.text = TextFormatter.formatBold(
            "**5. CON SỐ BẰNG B 2025**\n" +
                "• **18 tuổi** • **≤ 8 chỗ** • **≤ 3.5 tấn**\n" +
                "• Lái liên tục **≤ 4h** • trong ngày **≤ 10h**\n" +
                "• Cách đường ray **5m** • sát lề **≤ 0.25m**\n" +
                "• Đỗ cách xe đỗ ngược bên **≥ 20m**",
            sky
        )

        binding.tvRescue6.text = TextFormatter.formatBold(
            "**6. KỸ THUẬT & CẤU TẠO (Nối 1-1)**\n" +
                "• **Dốc / đèo dài** → về **số thấp**\n" +
                "• **Ly hợp (côn)** → ngắt / truyền động\n" +
                "• **Hộp số** → chuyển động **lùi**\n" +
                "• **Ắc quy** → **tích điện** • Đèn mưa đêm: **cốt**",
            emerald
        )
    }

    private fun populateCheatContent() {
        val ctx = requireContext()
        val crimson = ContextCompat.getColor(ctx, R.color.accent_crimson)
        val sky = ContextCompat.getColor(ctx, R.color.accent_sky)
        val amber = ContextCompat.getColor(ctx, R.color.accent_amber)
        val emerald = ContextCompat.getColor(ctx, R.color.accent_emerald)

        binding.tvCriticalContent.text = TextFormatter.formatBold(
            "• **Bị nghiêm cấm / Không được phép:** Hành vi đua xe, rải đinh, bỏ trốn sau tai nạn, giao xe cho người không đủ điều kiện, dùng điện thoại khi lái.\n\n" +
                "• **Giảm tốc độ, nhường đường, đi sát bên phải:** Gặp người đi bộ/xe lăn qua đường, xe buýt đón khách, xe ưu tiên phát tín hiệu, xe xuống dốc nhường xe lên dốc.\n\n" +
                "• **Đường sắt:** Dừng trước vạch dừng hoặc cách ray gần nhất **5 mét**; cấm quay đầu/lùi/vượt trên đường ngang.\n\n" +
                "• **Cao tốc:** **Cấm lùi, quay đầu, đi vào làn khẩn cấp**; khi nhập làn phải bật xi-nhan và nhường xe đang chạy.\n\n" +
                "• **Nồng độ cồn = 0 tuyệt đối:** Có cồn trong máu/hơi thở hoặc ma túy -> luôn chốt **Bị nghiêm cấm**.",
            crimson
        )

        binding.tvKeywordsContent.text = TextFormatter.formatBold(
            "• **Phần đường xe chạy** = mặt đường cho xe đi (không gồm lề đường).\n" +
                "• **Làn đường** = chia theo chiều dọc, đủ bề rộng cho xe chạy an toàn.\n" +
                "• **Dải phân cách** = chia đôi đường (cố định / di động).\n" +
                "• **Khổ giới hạn** = giới hạn chiều CAO và chiều RỘNG đường bộ.\n" +
                "• **Xe thô sơ** = xe đạp, xe lăn, xích lô, xe súc vật kéo (gắn máy/mô tô/ô tô/rơ-moóc = **Cơ giới**).\n\n" +
                "• **Tuổi & Hạng B mới (2025):** Đủ **18 tuổi**; lái ô tô chở người **≤ 8 chỗ** (không kể người lái) và xe tải **≤ 3,5 tấn**. (C1: tải 3,5–7,5T; tuổi tối đa lái xe >28 chỗ: **Nam 57 / Nữ 55**).\n\n" +
                "• **Dừng vs Đỗ:** Dừng = tạm thời đứng yên (không tắt máy/rời xe); Đỗ = không giới hạn thời gian; đỗ cách lề **≤ 0,25 m**.",
            sky
        )

        binding.tvSpeedExtras.text = TextFormatter.formatBold(
            "• **Ngoại lệ chốt nhanh:** Gặp **xe gắn máy / xe máy chuyên dùng** -> **40 km/h** (mọi nơi).\n" +
                "• Thấy **xi-téc / trộn bê tông / trộn vữa** -> chọn tốc độ **THẤP NHẤT** trong nhóm.\n\n" +
                "**Khoảng cách an toàn (Mẹo lấy V − 30 gần nhất):**\n" +
                "  V = 60 -> **35 m**  |  60 < V ≤ 80 -> **55 m**\n" +
                "  80 < V ≤ 100 -> **70 m**  |  100 < V ≤ 120 -> **100 m**",
            amber
        )

        binding.tvTechContent.text = TextFormatter.formatBold(
            "**Kỹ thuật lái xe an toàn:**\n" +
                "• Lên / xuống dốc dài -> **Về số thấp** (phanh động cơ, không về N/tắt máy).\n" +
                "• Vào cua / đường trơn / trời mưa / ban đêm -> **Giảm tốc độ, bật đèn cốt (chiếu gần)**, không phanh gấp.\n" +
                "• Khởi hành số sàn -> Đạp hết côn -> Vào số 1 -> Nhả phanh tay -> Ga nhẹ, nhả côn từ từ.\n" +
                "• Số tự động -> **Đạp hết phanh** trước khi chuyển số P sang D/R.\n\n" +
                "**Cấu tạo xe (Nối 1-1):**\n" +
                "• **Ly hợp (côn)** = Truyền hoặc ngắt truyền động từ động cơ tới hộp số.\n" +
                "• **Hộp số** = Đảm bảo chuyển động **lùi** & thay đổi lực kéo.\n" +
                "• **Hệ thống lái** = Thay đổi hướng chuyển động.\n" +
                "• **Ắc quy** = Tích trữ điện năng.\n" +
                "• **Dây đai an toàn** = Hãm giữ người lái & hành khách khi va chạm.\n" +
                "• **Niên hạn sử dụng:** Xe tải **25 năm** | Xe khách > 8 chỗ **20 năm**.",
            sky
        )

        binding.tvSahinhContent.text = TextFormatter.formatBold(
            "• **Bước 1 — Nhất Chớm:** Xe nào bánh đã vượt vạch, **lọt hẳn vào giao lộ** -> đi đầu tiên.\n\n" +
                "• **Bước 2 — Nhì Ưu:** Thứ tự bất biến: **Hỏa (Chữa cháy) -> Quân (Quân sự) -> Công (Công an) -> Thương (Cứu thương)**.\n\n" +
                "• **Bước 3 — Tam Đường:** Soi biển **thoi vàng (I.401)** hoặc **mũi tên đậm (W.207)** đi trước; **tam giác ngược (W.208)** phải nhường.\n\n" +
                "• **Bước 4 — Tứ Hướng (đường ngang cấp):** Xét lần lượt **Bên phải không vướng -> Rẽ phải -> Đi thẳng -> Rẽ trái**.\n\n" +
                "• **Bước 5 — Ngoại lệ đặc biệt:**\n" +
                "  - **CSGT giơ thẳng đứng** = Tất cả dừng.\n" +
                "  - **CSGT dang ngang** = Trước/sau dừng, trái/phải đi.\n" +
                "  - **Vòng xuyến:** Có biển nhường bên **TRÁI**, không có biển nhường bên **PHẢI**.",
            emerald
        )
    }

    private fun setupRoadmap() {
        val repo = BPassApp.repo(requireContext())
        val boxes = listOf(binding.cbStep1, binding.cbStep2, binding.cbStep3, binding.cbStep4)
        fun updateProgress() {
            val doneCount = boxes.count { it.isChecked }
            binding.pbRoadmap.progress = doneCount
            binding.tvRoadmapProgress.text = "$doneCount/4 bước"
        }
        boxes.forEachIndexed { idx, cb ->
            cb.isChecked = repo.isRoadmapStepDone(idx + 1)
            cb.setOnCheckedChangeListener { _, checked ->
                repo.setRoadmapStepDone(idx + 1, checked)
                updateProgress()
            }
        }
        updateProgress()

        binding.btnJumpSigns.setOnClickListener {
            (activity as? MainActivity)?.switchToTabIndex(1)
        }
        binding.btnJumpCritical.setOnClickListener {
            (activity as? MainActivity)?.switchToTabIndex(3)
        }
        binding.btnJumpExams.setOnClickListener {
            (activity as? MainActivity)?.switchToTabIndex(2)
        }
    }

    private fun setupExpandableCards() {
        bindToggle(binding.headerCritical, binding.bodyCritical, binding.arrowCritical, true)
        bindToggle(binding.headerKeywords, binding.bodyKeywords, binding.arrowKeywords, false)
        bindToggle(binding.headerSpeed, binding.bodySpeed, binding.arrowSpeed, false)
        bindToggle(binding.headerTech, binding.bodyTech, binding.arrowTech, false)
        bindToggle(binding.headerSahinh, binding.bodySahinh, binding.arrowSahinh, false)
    }

    private fun bindToggle(header: View, body: View, arrow: ImageView, initiallyExpanded: Boolean) {
        arrow.rotation = if (initiallyExpanded) 180f else 0f
        body.visibility = if (initiallyExpanded) View.VISIBLE else View.GONE
        header.setOnClickListener {
            val expand = body.visibility != View.VISIBLE
            body.visibility = if (expand) View.VISIBLE else View.GONE
            arrow.animate().rotation(if (expand) 180f else 0f).setDuration(180).start()
        }
    }

    private fun setupQuickTests() {
        binding.btnTestCritical.setOnClickListener { startQuickTest(FrameworkRefs.TAB1_CRITICAL, "Test 5 câu Điểm Liệt") }
        binding.btnTestKeywords.setOnClickListener { startQuickTest(FrameworkRefs.TAB1_KEYWORDS, "Test 5 câu Quy tắc & Từ khóa") }
        binding.btnTestSpeed.setOnClickListener { startQuickTest(FrameworkRefs.TAB1_SPEED, "Test 5 câu Tốc độ & Khoảng cách") }
        binding.btnTestTech.setOnClickListener { startQuickTest(FrameworkRefs.TAB1_TECH, "Test 5 câu Kỹ thuật & Cấu tạo") }
        binding.btnTestSahinh.setOnClickListener { startQuickTest(FrameworkRefs.TAB1_SAHINH, "Test 5 câu Sa Hình 5 Bước") }
    }

    private fun startQuickTest(ref: String, title: String) {
        val repo = BPassApp.repo(requireContext())
        val ids = ExamEngine.pickQuickTest5(repo.getQuestions(), ref)
        val intent = Intent(requireContext(), ExamActivity::class.java).apply {
            putExtra(ExamActivity.EXTRA_TITLE, title)
            putExtra(ExamActivity.EXTRA_EXAM_ID, vn.bpass48h.gplx.model.DrillIds.quickTestId(ref))
            putExtra(ExamActivity.EXTRA_IS_OFFICIAL, false)
            putExtra(ExamActivity.EXTRA_START_PRACTICE_MODE, true)
            putExtra(ExamActivity.EXTRA_RESET_DRAFT, true)
            putIntegerArrayListExtra(ExamActivity.EXTRA_QUESTION_IDS, ArrayList(ids))
        }
        startActivity(intent)
    }

    fun focusCard(ref: String) {
        val (card, body, arrow) = when (ref) {
            FrameworkRefs.TAB1_CRITICAL -> Triple(binding.cardCritical, binding.bodyCritical, binding.arrowCritical)
            FrameworkRefs.TAB1_KEYWORDS -> Triple(binding.cardKeywords, binding.bodyKeywords, binding.arrowKeywords)
            FrameworkRefs.TAB1_SPEED -> Triple(binding.cardSpeed, binding.bodySpeed, binding.arrowSpeed)
            FrameworkRefs.TAB1_TECH -> Triple(binding.cardTech, binding.bodyTech, binding.arrowTech)
            FrameworkRefs.TAB1_SAHINH -> Triple(binding.cardSahinh, binding.bodySahinh, binding.arrowSahinh)
            else -> return
        }
        body.visibility = View.VISIBLE
        arrow.rotation = 180f
        binding.frameworkScroll.post {
            binding.frameworkScroll.smoothScrollTo(0, (card.top - 24).coerceAtLeast(0))
            pulseHighlight(card)
        }
    }

    private fun pulseHighlight(card: MaterialCardView) {
        val origStroke = card.strokeColor
        val origWidth = card.strokeWidth
        card.strokeColor = ContextCompat.getColor(requireContext(), R.color.accent_amber)
        card.strokeWidth = (3 * resources.displayMetrics.density).toInt()
        card.postDelayed({
            if (_binding != null) {
                card.strokeColor = origStroke
                card.strokeWidth = origWidth
            }
        }, 1200)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
