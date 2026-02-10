package com.docnest.app.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.docnest.app.data.model.OrganizationDto
import com.docnest.app.databinding.ItemOrganizationBinding

class OrganizationAdapter(
    private val onManageMembers: (OrganizationDto) -> Unit,
    private val onAddMember: (OrganizationDto) -> Unit
) : ListAdapter<OrganizationDto, OrganizationAdapter.VH>(DIFF) {

    inner class VH(private val binding: ItemOrganizationBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: OrganizationDto) {
            binding.tvOrgName.text = item.name
            binding.tvOrgDesc.text = item.description.ifBlank { "Team workspace" }
            binding.chipMyRole.text = item.myRole
            binding.tvMemberCount.text = "${item.members.size} member(s)"
            binding.btnManageMembers.setOnClickListener { onManageMembers(item) }
            binding.btnOpenOrgFiles.setOnClickListener { onAddMember(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemOrganizationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<OrganizationDto>() {
            override fun areItemsTheSame(oldItem: OrganizationDto, newItem: OrganizationDto) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: OrganizationDto, newItem: OrganizationDto) = oldItem == newItem
        }
    }
}
