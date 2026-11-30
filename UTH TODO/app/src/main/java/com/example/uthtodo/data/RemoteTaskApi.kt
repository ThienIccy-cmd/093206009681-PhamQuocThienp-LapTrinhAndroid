package com.example.uthtodo.data

import com.example.uthtodo.BuildConfig
import com.example.uthtodo.model.TodoSubtask
import com.example.uthtodo.model.TodoTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface TaskApi {
    suspend fun list(): List<TodoTask>
    suspend fun detail(id: String): TodoTask
    suspend fun create(task: TodoTask): TodoTask
    suspend fun update(task: TodoTask)
    suspend fun delete(id: String)
}

class TaskApiException(
    val status: Int,
    serverMessage: String? = null
) : IOException(
    serverMessage ?: when (status) {
        401, 403 -> "Không thể xác thực API. Kiểm tra cấu hình access token."
        404 -> "Không tìm thấy công việc."
        else -> "Máy chủ chưa xử lý được yêu cầu (HTTP $status). Thử lại sau."
    }
)

class HttpTaskApi(
    private val token: String = BuildConfig.MOCK_API_TOKEN
) : TaskApi {

    override suspend fun list(): List<TodoTask> {
        val rawResponse = executeNetworkRequest("GET", "")
        val jsonArray = JSONArray(rawResponse)
        val taskList = mutableListOf<TodoTask>()

        for (i in 0 until jsonArray.length()) {
            val itemObject = jsonArray.getJSONObject(i)
            taskList.add(decode(itemObject))
        }
        return taskList
    }

    override suspend fun detail(id: String): TodoTask {
        val targetPath = buildIdPath(id)
        val rawResponse = executeNetworkRequest("GET", targetPath)
        val jsonObject = JSONObject(rawResponse)
        return decode(jsonObject)
    }

    override suspend fun create(task: TodoTask): TodoTask {
        val payload = encode(task)
        val rawResponse = executeNetworkRequest("POST", "", payload)
        val jsonObject = JSONObject(rawResponse)
        return decode(jsonObject)
    }

    override suspend fun update(task: TodoTask) {
        val targetPath = buildIdPath(task.id)
        val payload = encode(task)
        executeNetworkRequest("PATCH", targetPath, payload)
    }

    override suspend fun delete(id: String) {
        val targetPath = buildIdPath(id)
        executeNetworkRequest("DELETE", targetPath)
    }

    private fun buildIdPath(id: String): String {
        require(id.matches(Regex("[0-9]+"))) { "Mã công việc không hợp lệ." }
        return "/$id"
    }

    private suspend fun executeNetworkRequest(
        method: String,
        endpointPath: String,
        bodyPayload: JSONObject? = null
    ): String = withContext(Dispatchers.IO) {
        check(token.isNotBlank()) { "Chưa cấu hình MOCK_API_TOKEN cho ứng dụng." }

        val apiUrl = URL("https://share.tryapps.store/mock/teach/tasks$endpointPath")
        val connection = apiUrl.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")

            if (bodyPayload != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { stream ->
                    stream.write(bodyPayload.toString().toByteArray(Charsets.UTF_8))
                }
            }

            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                val errorStream = connection.errorStream
                val errorBody = errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                val parsedMessage = runCatching {
                    JSONObject(errorBody.orEmpty()).optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }?.replace(token, "[token]")

                throw TaskApiException(statusCode, parsedMessage)
            }

            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        fun decode(json: JSONObject): TodoTask {
            val rawCategory = json.optString("category", "")
            val parsedCategory = if (rawCategory == "study") "Học tập" else "Cuộc sống"

            val subtaskList = mutableListOf<TodoSubtask>()
            val rawSubtasks = json.optJSONArray("subtasks")
            if (rawSubtasks != null) {
                for (i in 0 until rawSubtasks.length()) {
                    val subtaskObj = rawSubtasks.getJSONObject(i)
                    subtaskList.add(
                        TodoSubtask(
                            title = subtaskObj.getString("title"),
                            done = subtaskObj.optBoolean("done", false)
                        )
                    )
                }
            }

            return TodoTask(
                id = json.get("id").toString(),
                title = json.getString("title"),
                category = parsedCategory,
                time = json.getString("time"),
                isCompleted = json.optBoolean("done", false),
                date = json.getString("date"),
                note = json.optString("note", ""),
                priority = json.optString("priority", "medium"),
                remind = json.optBoolean("remind", false),
                subtasks = subtaskList
            )
        }

        fun encode(task: TodoTask): JSONObject {
            val jsonObject = JSONObject()
            jsonObject.put("title", task.title.trim())
            jsonObject.put("category", if (task.category == "Học tập") "study" else "life")
            jsonObject.put("date", task.date)
            jsonObject.put("time", task.time)
            jsonObject.put("note", task.note)
            jsonObject.put("priority", task.priority)
            jsonObject.put("remind", task.remind)
            jsonObject.put("done", task.isCompleted)

            val subtasksArray = JSONArray()
            for (sub in task.subtasks) {
                val subObj = JSONObject().apply {
                    put("title", sub.title)
                    put("done", sub.done)
                }
                subtasksArray.put(subObj)
            }
            jsonObject.put("subtasks", subtasksArray)

            return jsonObject
        }
    }
}
