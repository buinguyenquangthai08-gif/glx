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
            val draft = item.inProgress
            val latest = item.latestAttempt

            when {
                draft != null && latest == null -> {
                    tvExamScore.text = "${draft.answers.size}/${draft.questionIds.size}"
                    tvExamStatus.text = "Đang làm dở"
                    tvExamStatus.setBackgroundResource(R.drawable.bg_pill_amber)
                    tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_amber_text))
                    cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.accent_amber)
                }
                latest != null && latest.passed -> {
                    tvExamScore.text = "${latest.score}/${latest.total}"
                    tvExamStatus.text = if (draft != null) "ĐẬU • Đang làm lại" else "ĐẬU • Xem lại"
                    tvExamStatus.setBackgroundResource(R.drawable.bg_pill_emerald)
                    tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.accent_emerald_text))
                    cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.accent_emerald)
                }
                latest != null -> {
                    tvExamScore.text = "${latest.score}/${latest.total}"
                    tvExamStatus.text = when {
                        draft != null -> "Đang làm (${draft.answers.size}/${draft.questionIds.size})"
                        latest.failedCritical -> "TRƯỢT • Điểm liệt"
                        else -> "TRƯỢT • Xem câu sai"
                    }
                    tvExamStatus.setBackgroundResource(
                        if (draft != null) R.drawable.bg_pill_amber else R.drawable.bg_pill_crimson
                    )
                    tvExamStatus.setTextColor(
                        ContextCompat.getColor(
                            ctx,
                            if (draft != null) R.color.accent_amber_text else R.color.accent_crimson_text
                        )
                    )
                    cardExam.strokeColor = ContextCompat.getColor(
                        ctx,
                        if (draft != null) R.color.accent_amber else R.color.accent_crimson
                    )
                }
                else -> {
                    tvExamScore.text = "—"
                    tvExamStatus.text = "Chưa làm"
                    tvExamStatus.setBackgroundResource(R.drawable.bg_pill_elevated)
                    tvExamStatus.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
                    cardExam.strokeColor = ContextCompat.getColor(ctx, R.color.border_subtle)
                }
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
