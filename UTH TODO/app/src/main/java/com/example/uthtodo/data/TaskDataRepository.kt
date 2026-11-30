package com.example.uthtodo.data

import com.example.uthtodo.BuildConfig
import com.example.uthtodo.model.TodoTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TasksState(
    val tasks: List<TodoTask> = emptyList(),
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val detailLoading: Set<String> = emptySet(),
    val busy: Set<String> = emptySet(),
    val error: String? = null,
    val detailErrors: Map<String, String> = emptyMap(),
    val lastSavedId: String? = null
)

class TasksRepository(
    private val api: TaskApi,
    private val persistence: TaskPersistence? = null
) {
    private val _state = MutableStateFlow(TasksState())
    val state = _state.asStateFlow()

    private val inMemoryUpdatedTasks = mutableMapOf<String, TodoTask>()
    private val inMemoryDeletedIds = mutableSetOf<String>()
    private var syncSessionToken: Int = 0

    fun clear() {
        syncSessionToken++
        inMemoryUpdatedTasks.clear()
        inMemoryDeletedIds.clear()
        _state.value = TasksState()
    }

    fun dismissError() {
        _state.update { currentState ->
            currentState.copy(error = null)
        }
    }

    suspend fun load(force: Boolean = false) {
        val isAlreadyLoading = state.value.loading
        val isAlreadyLoaded = state.value.loaded && !force
        if (isAlreadyLoading || isAlreadyLoaded) return

        val currentSession = syncSessionToken
        _state.update { it.copy(loading = true, error = null) }

        try {
            val remoteTasks = api.list()
            if (currentSession != syncSessionToken) return

            val restoredTasks = persistence?.restore(remoteTasks) ?: remoteTasks
            if (currentSession != syncSessionToken) return

            val mergedTaskMap = mutableMapOf<String, TodoTask>()
            for (task in restoredTasks) {
                if (task.id !in inMemoryDeletedIds) {
                    mergedTaskMap[task.id] = task
                }
            }
            mergedTaskMap.putAll(inMemoryUpdatedTasks)

            _state.update {
                it.copy(
                    tasks = mergedTaskMap.values.toList(),
                    loaded = true
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (ex: Exception) {
            if (currentSession == syncSessionToken) {
                val cachedLocal = runCatching { persistence?.cached() }.getOrNull()
                _state.update { currentState ->
                    val resolvedTasks = if (!cachedLocal.isNullOrEmpty()) cachedLocal else currentState.tasks
                    currentState.copy(
                        tasks = resolvedTasks,
                        error = parseErrorMessage(ex)
                    )
                }
            }
        } finally {
            if (currentSession == syncSessionToken) {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    suspend fun loadDetail(id: String) {
        val isCurrentlyLoading = id in state.value.detailLoading
        val isDeleted = id in inMemoryDeletedIds
        if (isCurrentlyLoading || isDeleted) return

        val currentSession = syncSessionToken
        _state.update {
            it.copy(
                detailLoading = it.detailLoading + id,
                detailErrors = it.detailErrors - id
            )
        }

        try {
            val cachedItem = persistence?.cached()?.find { it.id == id }
            if (cachedItem != null && currentSession == syncSessionToken) {
                _state.update { it.copy(tasks = mergeTaskIntoList(it.tasks, cachedItem)) }
            }

            val remoteDetail = api.detail(id)
            if (remoteDetail.id != id) {
                throw IllegalStateException("Máy chủ trả về công việc không đúng mã yêu cầu.")
            }

            if (currentSession != syncSessionToken || id in inMemoryDeletedIds) return

            val existingUpdated = inMemoryUpdatedTasks[id]
            val restoredDetail = persistence?.restore(listOf(remoteDetail))?.find { it.id == id }
            val resolvedTask = existingUpdated ?: restoredDetail ?: remoteDetail

            if (currentSession != syncSessionToken || id in inMemoryDeletedIds) return

            _state.update {
                it.copy(tasks = mergeTaskIntoList(it.tasks, resolvedTask))
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (ex: Exception) {
            if (currentSession == syncSessionToken) {
                val errorMsg = parseErrorMessage(ex)
                _state.update {
                    it.copy(detailErrors = it.detailErrors + (id to errorMsg))
                }
            }
        } finally {
            if (currentSession == syncSessionToken) {
                _state.update {
                    it.copy(detailLoading = it.detailLoading - id)
                }
            }
        }
    }

    suspend fun save(task: TodoTask): Boolean {
        if (!TaskRules.valid(task)) {
            _state.update { it.copy(error = "Nhập tên công việc, ngày và giờ hợp lệ.") }
            return false
        }

        val isCreating = task.id.isBlank()
        val operationKey = if (isCreating) "new" else task.id

        if (operationKey in state.value.busy) return false

        return performMutation(operationKey, isRemove = false) {
            if (isCreating) {
                val responseTask = api.create(task)
                var fallbackLocalId = System.currentTimeMillis()
                while (state.value.tasks.any { it.id == fallbackLocalId.toString() }) {
                    fallbackLocalId++
                }

                val hasConflict = state.value.tasks.any { it.id == responseTask.id }
                val assignedId = if (!hasConflict) responseTask.id else fallbackLocalId.toString()
                task.copy(id = assignedId)
            } else {
                api.update(task)
                task
            }
        }
    }

    suspend fun delete(id: String): Boolean {
        return performMutation(id, isRemove = true) {
            api.delete(id)
            null
        }
    }

    private suspend fun performMutation(
        targetKey: String,
        isRemove: Boolean = false,
        mutationBlock: suspend () -> TodoTask?
    ): Boolean {
        if (targetKey in state.value.busy) return false

        val currentSession = syncSessionToken
        _state.update {
            it.copy(busy = it.busy + targetKey, error = null)
        }

        return try {
            val mutatedResult = mutationBlock()
            if (currentSession != syncSessionToken) return false

            if (isRemove) {
                inMemoryDeletedIds.add(targetKey)
                inMemoryUpdatedTasks.remove(targetKey)
                _state.update { current ->
                    current.copy(tasks = current.tasks.filterNot { it.id == targetKey })
                }
                try {
                    persistence?.deleted(targetKey)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (ignored: Exception) {
                    if (currentSession == syncSessionToken) {
                        _state.update { it.copy(error = "Công việc đã xóa trên API; chưa dọn được dữ liệu thiết bị. Mở lại Cài đặt để thử lại.") }
                    }
                }
            } else if (mutatedResult != null) {
                val newId = mutatedResult.id
                inMemoryUpdatedTasks[newId] = mutatedResult
                inMemoryDeletedIds.remove(newId)

                _state.update { current ->
                    current.copy(
                        tasks = mergeTaskIntoList(current.tasks, mutatedResult),
                        lastSavedId = newId
                    )
                }
                try {
                    persistence?.saved(mutatedResult)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (ignored: Exception) {
                    if (currentSession == syncSessionToken) {
                        _state.update { it.copy(error = "Công việc đã lưu trên API; chưa lưu được bản trên thiết bị. Vui lòng thử lại.") }
                    }
                }
            }
            currentSession == syncSessionToken
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (ex: Exception) {
            if (currentSession == syncSessionToken) {
                _state.update { it.copy(error = parseErrorMessage(ex)) }
            }
            false
        } finally {
            if (currentSession == syncSessionToken) {
                _state.update { it.copy(busy = it.busy - targetKey) }
            }
        }
    }

    private fun parseErrorMessage(exception: Exception): String {
        return when (exception) {
            is TaskApiException, is IllegalStateException -> {
                exception.message ?: "Không thể tải công việc."
            }
            else -> "Không thể kết nối. Kiểm tra Internet rồi thử lại."
        }
    }

    private fun mergeTaskIntoList(taskList: List<TodoTask>, item: TodoTask): List<TodoTask> {
        val existingIndex = taskList.indexOfFirst { it.id == item.id }
        if (existingIndex >= 0) {
            return taskList.map { if (it.id == item.id) item else it }
        }
        return taskList + item
    }
}

object TaskGraph {
    val repository: TasksRepository by lazy {
        TasksRepository(
            api = HttpTaskApi(),
            persistence = com.example.uthtodo.features.FeatureGraph.store
        )
    }
    val clock = TaskClock(BuildConfig.TASK_REFERENCE_DATE)
}
