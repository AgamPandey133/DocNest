package com.docnest.app.ui.orgs

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.docnest.app.data.model.OrganizationDto
import com.docnest.app.data.repository.DocNestRepository
import kotlinx.coroutines.launch

class OrganizationsViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DocNestRepository(application)

    private val _organizations = MutableLiveData<List<OrganizationDto>>(emptyList())
    val organizations: LiveData<List<OrganizationDto>> = _organizations

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _message = MutableLiveData<String?>()
    val message: LiveData<String?> = _message

    fun loadOrganizations() {
        _loading.value = true
        viewModelScope.launch {
            repo.listOrganizations()
                .onSuccess { _organizations.value = it }
                .onFailure { _message.value = it.message ?: "Failed to load organizations" }
            _loading.value = false
        }
    }

    fun createOrganization(name: String, description: String) {
        viewModelScope.launch {
            repo.createOrganization(name, description)
                .onSuccess {
                    _message.value = "Organization '${it.name}' created"
                    loadOrganizations()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun addOrUpdateMember(orgId: String, email: String, role: String) {
        viewModelScope.launch {
            repo.addOrgMember(orgId, email, role)
                .onSuccess {
                    _message.value = "Updated member $email ($role)"
                    loadOrganizations()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun removeMember(orgId: String, memberId: String) {
        viewModelScope.launch {
            repo.removeOrgMember(orgId, memberId)
                .onSuccess {
                    _message.value = "Member removed"
                    loadOrganizations()
                }
                .onFailure { _message.value = it.message }
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
