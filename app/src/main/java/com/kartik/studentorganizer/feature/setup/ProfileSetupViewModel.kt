package com.kartik.studentorganizer.feature.setup

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.local.entity.StudentProfile
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.ProfileRepository
import com.kartik.studentorganizer.core.data.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

object SetupSteps {
    const val Personal = 0
    const val Course = 1
    const val Academic = 2
    const val Contact = 3
    const val Count = 4

    val labels = listOf("Personal", "Course", "Year", "Contact")
    val yearOptions = (1..6).toList()
    val semesterOptions = (1..12).toList()
}

@Immutable
data class ProfileSetupUiState(
    val step: Int = SetupSteps.Personal,
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val name: String = "",
    val rollNumber: String = "",
    val dateOfBirth: Long? = null,
    val programme: String = "",
    val branch: String = "",
    val year: Int? = null,
    val semester: Int? = null,
    val section: String = "",
    val phone: String = "",
    val guardianPhone: String = "",
    val address: String = "",
    val nameError: String? = null,
    val rollNumberError: String? = null,
    val dateOfBirthError: String? = null,
    val programmeError: String? = null,
    val branchError: String? = null,
    val yearError: String? = null,
    val semesterError: String? = null,
    val sectionError: String? = null,
    val phoneError: String? = null,
    val guardianPhoneError: String? = null,
    val addressError: String? = null,
    val formError: String? = null,
) {
    val isLastStep: Boolean get() = step == SetupSteps.Count - 1
    val canGoBack: Boolean get() = step > SetupSteps.Personal
}

sealed interface ProfileSetupEvent {
    data object Saved : ProfileSetupEvent
}

class ProfileSetupViewModel(
    private val profiles: ProfileRepository,
    private val users: UserRepository,
    private val preferences: AppPreferences,
    private val editing: Boolean,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileSetupUiState(isEditing = editing, isLoading = true),
    )
    val uiState: StateFlow<ProfileSetupUiState> = _uiState.asStateFlow()

    private val _events = Channel<ProfileSetupEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val userId = preferences.userId.value
            val profile = if (userId > 0L) profiles.get(userId) else null
            val displayName = preferences.displayName.value

            _uiState.update { state ->
                if (profile == null) {
                    state.copy(isLoading = false, name = state.name.ifBlank { displayName })
                } else {
                    state.copy(
                        isLoading = false,
                        name = state.name.ifBlank { displayName },
                        rollNumber = profile.rollNumber,
                        dateOfBirth = profile.dateOfBirth,
                        programme = profile.programme,
                        branch = profile.branch,
                        year = profile.year,
                        semester = profile.semester,
                        section = profile.section,
                        phone = profile.phone,
                        guardianPhone = profile.guardianPhone.orEmpty(),
                        address = profile.address.orEmpty(),
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update {
        it.copy(name = value, nameError = null, formError = null)
    }

    fun onRollNumberChange(value: String) = _uiState.update {
        it.copy(rollNumber = value, rollNumberError = null, formError = null)
    }

    fun onDateOfBirthChange(millis: Long?) = _uiState.update {
        it.copy(dateOfBirth = millis, dateOfBirthError = null, formError = null)
    }

    fun onProgrammeChange(value: String) = _uiState.update {
        it.copy(programme = value, programmeError = null, formError = null)
    }

    fun onBranchChange(value: String) = _uiState.update {
        it.copy(branch = value, branchError = null, formError = null)
    }

    fun onYearChange(value: Int) = _uiState.update {
        it.copy(year = value, yearError = null, formError = null)
    }

    fun onSemesterChange(value: Int) = _uiState.update {
        it.copy(semester = value, semesterError = null, formError = null)
    }

    fun onSectionChange(value: String) = _uiState.update {
        it.copy(section = value, sectionError = null, formError = null)
    }

    fun onPhoneChange(value: String) = _uiState.update {
        it.copy(phone = value, phoneError = null, formError = null)
    }

    fun onGuardianPhoneChange(value: String) = _uiState.update {
        it.copy(guardianPhone = value, guardianPhoneError = null, formError = null)
    }

    fun onAddressChange(value: String) = _uiState.update {
        it.copy(address = value, addressError = null, formError = null)
    }

    fun back() {
        val state = _uiState.value
        if (state.isSaving || state.step == SetupSteps.Personal) return
        _uiState.update { it.copy(step = it.step - 1, formError = null) }
    }

    fun continueStep() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        if (!validateStep(state.step)) return

        if (state.step < SetupSteps.Count - 1) {
            _uiState.update { it.copy(step = it.step + 1, formError = null) }
        } else {
            save()
        }
    }

    private fun validateStep(step: Int): Boolean {
        val state = _uiState.value
        return when (step) {
            SetupSteps.Personal -> {
                val nameError = StudentProfileValidation.nameError(state.name)
                val rollNumberError = StudentProfileValidation.rollNumberError(state.rollNumber)
                val dateOfBirthError =
                    StudentProfileValidation.dateOfBirthError(state.dateOfBirth)
                _uiState.update {
                    it.copy(
                        nameError = nameError,
                        rollNumberError = rollNumberError,
                        dateOfBirthError = dateOfBirthError,
                    )
                }
                listOfNotNull(nameError, rollNumberError, dateOfBirthError).isEmpty()
            }

            SetupSteps.Course -> {
                val programmeError = StudentProfileValidation.programmeError(state.programme)
                val branchError = StudentProfileValidation.branchError(state.branch)
                _uiState.update {
                    it.copy(programmeError = programmeError, branchError = branchError)
                }
                listOfNotNull(programmeError, branchError).isEmpty()
            }

            SetupSteps.Academic -> {
                val yearError = if (state.year == null) "Choose your current year." else null
                val semesterError =
                    if (state.semester == null) "Choose your current semester." else null
                val sectionError = StudentProfileValidation.sectionError(state.section)
                _uiState.update {
                    it.copy(
                        yearError = yearError,
                        semesterError = semesterError,
                        sectionError = sectionError,
                    )
                }
                listOfNotNull(yearError, semesterError, sectionError).isEmpty()
            }

            SetupSteps.Contact -> {
                val phoneError = StudentProfileValidation.phoneError(state.phone)
                val guardianPhoneError =
                    StudentProfileValidation.guardianPhoneError(state.guardianPhone)
                val addressError = StudentProfileValidation.addressError(state.address)
                _uiState.update {
                    it.copy(
                        phoneError = phoneError,
                        guardianPhoneError = guardianPhoneError,
                        addressError = addressError,
                    )
                }
                listOfNotNull(phoneError, guardianPhoneError, addressError).isEmpty()
            }

            else -> true
        }
    }

    private fun save() {
        val state = _uiState.value
        val userId = preferences.userId.value
        if (userId <= 0L) {
            _uiState.update {
                it.copy(formError = "Your session expired. Please sign in again.")
            }
            return
        }

        _uiState.update { it.copy(isSaving = true, formError = null) }

        viewModelScope.launch {
            try {
                profiles.save(
                    StudentProfile(
                        userId = userId,
                        rollNumber = state.rollNumber,
                        programme = state.programme,
                        branch = state.branch,
                        year = state.year ?: 0,
                        semester = state.semester ?: 0,
                        section = state.section,
                        dateOfBirth = state.dateOfBirth,
                        phone = state.phone,
                        guardianPhone = state.guardianPhone.ifBlank { null },
                        address = state.address.ifBlank { null },
                    ),
                )

                val cleanName = state.name.trim()
                if (cleanName.isNotBlank() && cleanName != preferences.displayName.value) {
                    val user = users.findById(userId)
                    if (user != null) {
                        users.update(user.copy(name = cleanName))
                        preferences.updateSession(userId, cleanName, user.email)
                    }
                }

                _events.send(ProfileSetupEvent.Saved)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        formError = "Couldn't save your details. Please try again.",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(
            profiles: ProfileRepository,
            users: UserRepository,
            preferences: AppPreferences,
            editing: Boolean,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ProfileSetupViewModel(profiles, users, preferences, editing)
            }
        }
    }
}
