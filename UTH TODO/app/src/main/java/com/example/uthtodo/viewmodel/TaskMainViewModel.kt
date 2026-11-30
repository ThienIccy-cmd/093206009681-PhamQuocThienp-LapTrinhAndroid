package com.example.uthtodo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.uthtodo.data.TaskClock
import com.example.uthtodo.data.TaskGraph
import com.example.uthtodo.data.TasksRepository
import com.example.uthtodo.data.TasksState
import com.example.uthtodo.model.TodoTask
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class TasksViewModel : ViewModel() {
    private val taskRepository: TasksRepository = TaskGraph.repository

    val state: StateFlow<TasksState>
        get() = taskRepository.state

    val clock: TaskClock
        get() = TaskGraph.clock

    fun load(force: Boolean = false) {
        viewModelScope.launch {
            taskRepository.load(force)
        }
    }

    fun detail(id: String) {
        viewModelScope.launch {
            taskRepository.loadDetail(id)
        }
    }

    fun dismissError() {
        taskRepository.dismissError()
    }

    fun save(task: TodoTask, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val isSuccess = taskRepository.save(task)
            if (isSuccess) {
                onSuccess()
            }
        }
    }

    fun toggle(id: String) {
        val currentTasks = state.value.tasks
        val targetTask = currentTasks.find { it.id == id } ?: return
        val updatedTask = targetTask.copy(isCompleted = !targetTask.isCompleted)
        save(updatedTask)
    }

    fun delete(id: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val isDeleted = taskRepository.delete(id)
            if (isDeleted) {
                onSuccess()
            }
        }
    }
}
