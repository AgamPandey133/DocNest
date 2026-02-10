package com.docnest.app.ui.orgs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.docnest.app.data.model.OrganizationDto
import com.docnest.app.databinding.FragmentOrganizationsBinding
import com.docnest.app.ui.adapters.OrganizationAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class OrganizationsFragment : Fragment() {

    private var _binding: FragmentOrganizationsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: OrganizationsViewModel by viewModels()
    private lateinit var orgAdapter: OrganizationAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOrganizationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        orgAdapter = OrganizationAdapter(
            onManageMembers = { showMembersDialog(it) },
            onAddMember = { showAddMemberDialog(it) }
        )

        binding.rvOrganizations.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = orgAdapter
        }

        binding.swipeRefresh.setOnRefreshListener { viewModel.loadOrganizations() }
        binding.btnCreateOrg.setOnClickListener { showCreateOrgDialog() }

        viewModel.loading.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.organizations.observe(viewLifecycleOwner) { list ->
            orgAdapter.submitList(list)
            binding.tvEmptyOrgs.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
        viewModel.message.observe(viewLifecycleOwner) { msg ->
            if (!msg.isNullOrBlank()) {
                Snackbar.make(binding.root, msg, Snackbar.LENGTH_LONG).show()
                viewModel.clearMessage()
            }
        }

        viewModel.loadOrganizations()
    }

    private fun showCreateOrgDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etName = EditText(requireContext()).apply { hint = "Organization Name" }
        val etDesc = EditText(requireContext()).apply { hint = "Description (optional)" }
        layout.addView(etName)
        layout.addView(etDesc)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("New Organization")
            .setView(layout)
            .setPositiveButton("Create") { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.createOrganization(name, etDesc.text.toString().trim())
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddMemberDialog(org: OrganizationDto) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val etEmail = EditText(requireContext()).apply { hint = "Member Email" }
        val spinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                listOf("VIEWER", "EDITOR", "ADMIN")
            )
        }
        layout.addView(etEmail)
        layout.addView(spinner)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add / Update Member in ${org.name}")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val email = etEmail.text.toString().trim()
                if (email.isNotEmpty()) {
                    viewModel.addOrUpdateMember(org.id, email, spinner.selectedItem.toString())
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMembersDialog(org: OrganizationDto) {
        val labels = org.members.map { "${it.email} (${it.role})" }.toTypedArray()
        if (labels.isEmpty()) {
            Snackbar.make(binding.root, "No members yet", Snackbar.LENGTH_SHORT).show()
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("${org.name} • Members (Your role: ${org.myRole})")
            .setItems(labels) { _, idx ->
                val member = org.members[idx]
                if (member.role != "OWNER" && (org.myRole == "OWNER" || org.myRole == "ADMIN")) {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Remove ${member.email}?")
                        .setPositiveButton("Remove") { _, _ ->
                            viewModel.removeMember(org.id, member.id)
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                }
            }
            .setPositiveButton("Close", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
