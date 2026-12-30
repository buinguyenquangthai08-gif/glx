package vn.bpass48h.gplx.ui.signs

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.bpass48h.gplx.data.SignPairItem
import vn.bpass48h.gplx.databinding.ItemSignPairBinding

class SignPairAdapter : ListAdapter<SignPairItem, SignPairAdapter.VH>(DIFF) {

    class VH(val binding: ItemSignPairBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemSignPairBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = getItem(position)
        with(holder.binding) {
            tvPairTitle.text = "${item.id}. ${item.title}"
            ivLeftSign.setImageResource(item.leftIcon)
            tvLeftCode.text = item.leftCode
            tvLeftLabel.text = item.leftLabel
            ivRightSign.setImageResource(item.rightIcon)
            tvRightCode.text = item.rightCode
            tvRightLabel.text = item.rightLabel
            tvPairHack.text = "💡 Mẹo: ${item.hackNote}"
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<SignPairItem>() {
            override fun areItemsTheSame(a: SignPairItem, b: SignPairItem) = a.id == b.id
            override fun areContentsTheSame(a: SignPairItem, b: SignPairItem) = a == b
        }
    }
}
