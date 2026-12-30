package vn.bpass48h.gplx.ui.exams

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.databinding.ItemExamCardBinding
import vn.bpass48h.gplx.model.ExamCardUi

class ExamGridAdapter(
    private val onClick: (ExamCardUi) -> Unit
) : ListAdapter<ExamCardUi, ExamGridAdapter.VH>(DIFF) {

    class VH(val binding: ItemExamCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemExamCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        val ctx = holder.itemView.context
        with(holder.binding) {
            tvExamTitle.text = item.title
            val best = item.bestAttempt
            if (best == null) {
                tvExamScore.text = "—"
                tvExamStatus.text = "Chưa làm"
                tvExamStatus.setBackgroundResource(R.drawable.bg_pill_elevated)
                tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.border_subtle)
            } else if (best.passed) {
                tvExamScore.text = "${best.score}/${best.total}"
                tvExamStatus.text = "ĐẬU"
                tvExamStatus.setBackgroundResource(R.drawable.bg_pill_emerald)
                tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_emerald_text))
                cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.accent_emerald)
            } else {
                tvExamScore.text = "${best.score}/${best.total}"
                tvExamStatus.text = if (best.failedCritical) "TRƯỢT • Điểm liệt" else "TRƯỢT • Thiếu điểm"
                tvExamStatus.setBackgroundResource(R.drawable.bg_pill_crimson)
                tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_crimson_text))
                cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.accent_crimson)
            }
            cardExam.setOnClickListener { onClick(item) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ExamCardUi>() {
            override fun areItemsTheSame(a: ExamCardUi, b: ExamCardUi) = a.examId == b.examId
            override fun areContentsTheSame(a: ExamCardUi, b: ExamCardUi) = a == b
        }
    }
}
