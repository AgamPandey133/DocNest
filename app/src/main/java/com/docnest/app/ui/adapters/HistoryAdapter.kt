package com.docnest.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.docnest.app.R
import com.docnest.app.data.model.UploadHistoryDto
import com.docnest.app.databinding.ItemHistoryBinding
import com.docnest.app.utils.FormatUtils

class HistoryAdapter : ListAdapter<UploadHistoryDto, HistoryAdapter.VH>(DIFF) {

    inner class VH(private val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: UploadHistoryDto) {
            binding.tvHistoryTitle.text = item.fileName
            binding.tvHistoryStatus.text = item.status
            val colorRes = when (item.status.uppercase()) {
                "COMPLETED" -> R.color.dn_success
                "FAILED" -> R.color.dn_error
                else -> R.color.dn_warning
            }
            binding.tvHistoryStatus.setTextColor(ContextCompat.getColor(binding.root.context, colorRes))
            binding.tvHistoryMeta.text =
                "${item.operation} • ${FormatUtils.formatBytes(item.fileSize)} • ${FormatUtils.shortDate(item.createdAt)}"
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<UploadHistoryDto>() {
            override fun areItemsTheSame(oldItem: UploadHistoryDto, newItem: UploadHistoryDto) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: UploadHistoryDto, newItem: UploadHistoryDto) = oldItem == newItem
        }
    }
}
