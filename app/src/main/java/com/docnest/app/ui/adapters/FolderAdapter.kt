package com.docnest.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.docnest.app.data.model.FolderDto
import com.docnest.app.databinding.ItemFolderBinding

class FolderAdapter(
    private val onClick: (FolderDto) -> Unit,
    private val onLongClick: (FolderDto) -> Unit
) : ListAdapter<FolderDto, FolderAdapter.VH>(DIFF) {

    inner class VH(private val binding: ItemFolderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: FolderDto) {
            binding.tvFolderName.text = item.name
            binding.tvFolderCategory.text = item.category
            binding.root.setOnClickListener { onClick(item) }
            binding.root.setOnLongClickListener {
                onLongClick(item)
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemFolderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<FolderDto>() {
            override fun areItemsTheSame(oldItem: FolderDto, newItem: FolderDto) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: FolderDto, newItem: FolderDto) = oldItem == newItem
        }
    }
}
