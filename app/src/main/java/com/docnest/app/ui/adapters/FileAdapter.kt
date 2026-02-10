package com.docnest.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.docnest.app.R
import com.docnest.app.data.model.FileItemDto
import com.docnest.app.databinding.ItemFileBinding
import com.docnest.app.utils.FormatUtils

class FileAdapter(
    private val onClick: (FileItemDto) -> Unit,
    private val onStarClick: (FileItemDto) -> Unit,
    private val onMoreClick: (FileItemDto, android.view.View) -> Unit
) : ListAdapter<FileItemDto, FileAdapter.VH>(DIFF) {

    inner class VH(private val binding: ItemFileBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: FileItemDto) {
            binding.tvFileName.text = item.name
            val size = FormatUtils.formatBytes(item.size)
            val date = FormatUtils.shortDate(item.updatedAt ?: item.createdAt)
            binding.tvFileMeta.text = "$size • ${item.storageProvider} • $date"

            val badgeText = when (item.category.uppercase()) {
                "PDF" -> "PDF"
                "IMAGE" -> "IMG"
                "DOCUMENT" -> "DOC"
                "MEDIA" -> "MED"
                else -> "FILE"
            }
            binding.tvCategoryBadge.text = badgeText
            val bgColor = when (item.category.uppercase()) {
                "PDF" -> R.color.dn_pdf_badge
                "IMAGE" -> R.color.dn_image_badge
                "MEDIA" -> R.color.dn_media_badge
                else -> R.color.dn_doc_badge
            }
            binding.tvCategoryBadge.setBackgroundColor(ContextCompat.getColor(binding.root.context, bgColor))
            binding.tvCategoryBadge.setTextColor(ContextCompat.getColor(binding.root.context, R.color.dn_on_primary))

            binding.btnStar.setImageResource(
                if (item.isStarred) android.R.drawable.btn_star_big_on else android.R.drawable.btn_star_big_off
            )

            binding.root.setOnClickListener { onClick(item) }
            binding.btnStar.setOnClickListener { onStarClick(item) }
            binding.btnMore.setOnClickListener { onMoreClick(item, it) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemFileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FileItemDto>() {
            override fun areItemsTheSame(oldItem: FileItemDto, newItem: FileItemDto) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: FileItemDto, newItem: FileItemDto) = oldItem == newItem
        }
    }
}
