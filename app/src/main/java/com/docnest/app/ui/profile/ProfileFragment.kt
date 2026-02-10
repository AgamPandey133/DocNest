package com.docnest.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.docnest.app.data.remote.ApiClient
import com.docnest.app.data.repository.DocNestRepository
import com.docnest.app.databinding.FragmentProfileBinding
import com.docnest.app.ui.auth.AuthActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: DocNestRepository

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = DocNestRepository(requireContext())

        bindCachedUser()
        viewLifecycleOwner.lifecycleScope.launch {
            repo.fetchCurrentUser().onSuccess { bindCachedUser() }
        }

        binding.btnServerUrl.setOnClickListener {
            val et = EditText(requireContext()).apply { setText(repo.tokenManager.getBaseUrl()) }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Backend Server URL")
                .setView(et)
                .setPositiveButton("Save") { _, _ ->
                    val url = et.text.toString().trim()
                    if (url.startsWith("http")) {
                        repo.tokenManager.setBaseUrl(url)
                        ApiClient.reset()
                        binding.tvServerUrl.text = repo.tokenManager.getBaseUrl()
                        Snackbar.make(binding.root, "Server URL updated", Snackbar.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        binding.btnLogout.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                repo.logout()
                startActivity(Intent(requireContext(), AuthActivity::class.java))
                requireActivity().finish()
            }
        }
    }

    private fun bindCachedUser() {
        val user = repo.tokenManager.getUser()
        binding.tvProfileName.text = user?.fullName?.ifBlank { "DocNest User" } ?: "DocNest User"
        binding.tvProfileEmail.text = user?.email ?: "Not signed in"
        binding.tvProfilePlan.text = "Plan: ${user?.plan ?: "FREE"}"
        binding.tvUsageOps.text = "Total Operations: ${user?.usage?.totalOperations ?: 0}"
        binding.tvUsageFiles.text = "Files Processed: ${user?.usage?.totalFilesProcessed ?: 0}"
        binding.tvServerUrl.text = repo.tokenManager.getBaseUrl()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
