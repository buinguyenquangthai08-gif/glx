package vn.bpass48h.gplx.ui.signs

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.card.MaterialCardView
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.data.SignCatalog
import vn.bpass48h.gplx.databinding.FragmentSignsBinding
import vn.bpass48h.gplx.databinding.ItemSignGroupBinding
import vn.bpass48h.gplx.model.FrameworkRefs
import vn.bpass48h.gplx.util.TextFormatter

class SignsFragment : Fragment() {

    private var _binding: FragmentSignsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSignsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        populateGroupRules()
        setupInteractiveHierarchy()
        setupPairsList()

        binding.btnSignReflex.setOnClickListener {
            startActivity(Intent(requireContext(), SignReflexActivity::class.java))
        }
        refreshBestReflex()
    }

    override fun onResume() {
        super.onResume()
        refreshBestReflex()
    }

    private fun refreshBestReflex() {
        if (_binding == null) return
        val best = BPassApp.repo(requireContext()).getBestReflexScore()
        binding.tvReflexBest.text = "Kỷ lục phản xạ của bạn: $best biển / 30 giây"
    }

    private fun populateGroupRules() {
        binding.containerGroupRules.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        for (rule in SignCatalog.groupRules) {
            val itemBinding = ItemSignGroupBinding.inflate(inflater, binding.containerGroupRules, false)
            itemBinding.ivGroupSign.setImageResource(rule.iconRes)
            itemBinding.tvGroupTitle.text = rule.title
            itemBinding.tvGroupShape.text = rule.shapeRule
            itemBinding.tvGroupShape.setTextColor(ContextCompat.getColor(requireContext(), rule.badgeColorRes))
            itemBinding.tvGroupMeaning.text = rule.meaning
            binding.containerGroupRules.addView(itemBinding.root)
        }
    }

    private fun setupInteractiveHierarchy() {
        val nodes = listOf(binding.nodeCar, binding.nodeTruck, binding.nodeTractor, binding.nodeTrailer)
        val explanations = listOf(
            "Gặp **P.103a (Cấm xe con)** -> Cấm TẤT CẢ: **Xe con + Xe tải + Máy kéo + Rơ-moóc**! (Vẫn cho mô tô 2 bánh & gắn máy đi).",
            "Gặp **P.106a (Cấm xe tải)** -> Cấm **Xe tải + Máy kéo + Rơ-moóc**. **Xe con vẫn ĐƯỢC ĐI**.",
            "Gặp **P.108 (Cấm máy kéo)** -> Cấm **Máy kéo + Rơ-moóc**. **Xe con & Xe tải vẫn ĐƯỢC ĐI**.",
            "Gặp **P.120 (Cấm rơ-moóc)** -> Chỉ cấm **xe đang kéo rơ-moóc**. Các xe đơn lẻ phía trước đều ĐƯỢC ĐI."
        )

        fun selectLevel(level: Int) {
            nodes.forEachIndexed { idx, view ->
                view.setBackgroundResource(
                    when {
                        idx == level -> R.drawable.bg_option_wrong
                        idx > level -> R.drawable.bg_card_crimson_outline
                        else -> R.drawable.bg_option_correct
                    }
                )
            }
            binding.tvHierarchyResult.text = TextFormatter.formatBold(explanations[level])
        }

        nodes.forEachIndexed { idx, view ->
            view.setOnClickListener { selectLevel(idx) }
        }
        selectLevel(0)
    }

    private fun setupPairsList() {
        val adapter = SignPairAdapter()
        binding.rvSignPairs.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSignPairs.adapter = adapter
        adapter.submitList(SignCatalog.confusablePairs)
    }

    fun focusSection(ref: String) {
        val targetView: View = when (ref) {
            FrameworkRefs.TAB2_SHAPES -> binding.cardSignShapes
            FrameworkRefs.TAB2_HIERARCHY -> binding.cardSignHierarchy
            FrameworkRefs.TAB2_PAIRS -> binding.headerPairs
            else -> return
        }
        binding.signsScroll.post {
            binding.signsScroll.smoothScrollTo(0, (targetView.top - 24).coerceAtLeast(0))
            if (targetView is MaterialCardView) {
                val origStroke = targetView.strokeColor
                val origW = targetView.strokeWidth
                targetView.strokeColor = ContextCompat.getColor(requireContext(), R.color.accent_amber)
                targetView.strokeWidth = (3 * resources.displayMetrics.density).toInt()
                targetView.postDelayed({
                    if (_binding != null) {
                        targetView.strokeColor = origStroke
                        targetView.strokeWidth = origW
                    }
                }, 1200)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
