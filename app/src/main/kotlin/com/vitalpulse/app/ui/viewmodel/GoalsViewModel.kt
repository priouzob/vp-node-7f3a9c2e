package com.vitalpulse.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vitalpulse.app.data.repository.VitalPulseRepository
import com.vitalpulse.app.domain.model.GoalItem
import com.vitalpulse.app.domain.model.GoalType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class GoalFilterTab(val labelFr: String) {
    EN_COURS("En cours"),
    SERIES("Régularité"),
    ACCOMPLIS("Accomplis")
}

data class GoalsUiState(
    val goals: List<GoalItem> = emptyList(),
    val filterTab: GoalFilterTab = GoalFilterTab.EN_COURS,
    val showCreateSheet: Boolean = false,
    val editingGoal: GoalItem? = null
) {
    val filteredGoals: List<GoalItem>
        get() = when (filterTab) {
            GoalFilterTab.EN_COURS -> goals.filter { !it.isCompleted }
            GoalFilterTab.SERIES -> goals.filter { it.goalType == GoalType.DAILY_STREAK }
            GoalFilterTab.ACCOMPLIS -> goals.filter { it.isCompleted }
        }

    val completedCount: Int get() = goals.count { it.isCompleted }
    val activeCount: Int get() = goals.count { !it.isCompleted }
}

sealed interface GoalsAction {
    data class SelectFilter(val filter: GoalFilterTab) : GoalsAction
    data class OpenCreateSheet(val editGoal: GoalItem? = null) : GoalsAction
    data object CloseCreateSheet : GoalsAction
    data class SaveGoal(val goal: GoalItem) : GoalsAction
    data class UpdateProgress(
        val goalId: Long,
        val newValue: Double,
        val note: String = "",
        val markCompleted: Boolean? = null
    ) : GoalsAction
    data class ToggleStreakToday(val goalId: Long) : GoalsAction
    data class DeleteGoal(val goalId: Long) : GoalsAction
}

sealed interface GoalsEvent {
    data class ShowMessage(val message: String) : GoalsEvent
}

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val repository: VitalPulseRepository
) : ViewModel() {

    private val _filterTab = MutableStateFlow(GoalFilterTab.EN_COURS)
    private val _showCreate = MutableStateFlow(false)
    private val _editingGoal = MutableStateFlow<GoalItem?>(null)
    private val _events = Channel<GoalsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<GoalsUiState> = combine(
        repository.observeGoals(),
        _filterTab,
        _showCreate,
        _editingGoal
    ) { goals, filter, showCreate, editing ->
        GoalsUiState(
            goals = goals,
            filterTab = filter,
            showCreateSheet = showCreate,
            editingGoal = editing
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(30_000),
            initialValue = GoalsUiState()
        )

    fun onAction(action: GoalsAction) {
        when (action) {
            is GoalsAction.SelectFilter -> _filterTab.value = action.filter
            is GoalsAction.OpenCreateSheet -> {
                _editingGoal.value = action.editGoal
                _showCreate.value = true
            }
            GoalsAction.CloseCreateSheet -> {
                _showCreate.value = false
                _editingGoal.value = null
            }
            is GoalsAction.SaveGoal -> viewModelScope.launch {
                repository.saveGoal(action.goal)
                _showCreate.value = false
                _editingGoal.value = null
                _events.send(GoalsEvent.ShowMessage("Objectif enregistré"))
            }
            is GoalsAction.UpdateProgress -> viewModelScope.launch {
                repository.updateGoalProgress(
                    goalId = action.goalId,
                    newValue = action.newValue,
                    note = action.note,
                    markCompleted = action.markCompleted
                )
                if (action.markCompleted == true) {
                    _events.send(GoalsEvent.ShowMessage("Bravo ! Objectif marqué comme accompli"))
                }
            }
            is GoalsAction.ToggleStreakToday -> viewModelScope.launch {
                repository.toggleGoalDailyStreak(action.goalId)
            }
            is GoalsAction.DeleteGoal -> viewModelScope.launch {
                repository.deleteGoal(action.goalId)
                _events.send(GoalsEvent.ShowMessage("Objectif supprimé"))
            }
        }
    }
}
