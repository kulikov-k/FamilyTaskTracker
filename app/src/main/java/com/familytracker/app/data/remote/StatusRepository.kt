package com.familytracker.app.data.remote

import com.familytracker.app.data.model.DONE_STATUS_COLOR
import com.familytracker.app.data.model.DONE_STATUS_NAME
import com.familytracker.app.data.model.Status
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Справочник статусов дел — общий для обоих пользователей, как и коллекция
 * "tasks". Статус с приоритетом 0 ("Выполнено") создаётся один раз сам.
 */
class StatusRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val statuses = db.collection("statuses")

    fun statusesFlow(): Flow<List<Status>> = callbackFlow {
        val registration = statuses
            .orderBy("priority", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { it.toObject(Status::class.java) } ?: emptyList()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    /** Создаёт статус "Выполнено" (приоритет 0), если его ещё нет. Идемпотентно. */
    suspend fun ensureDoneStatus(): Status {
        val existing = statuses.whereEqualTo("priority", 0).get().await()
            .documents.firstOrNull()?.toObject(Status::class.java)
        if (existing != null) return existing
        val ref = statuses.document()
        val done = Status(id = ref.id, name = DONE_STATUS_NAME, colorHex = DONE_STATUS_COLOR, priority = 0)
        ref.set(done).await()
        return done
    }

    /** Новый статус получает следующий по порядку приоритет (1, 2, 3, ...). */
    suspend fun createStatus(name: String, colorHex: String): Status {
        val snapshot = statuses.get().await()
        val maxPriority = snapshot.documents
            .mapNotNull { it.toObject(Status::class.java)?.priority }
            .filter { it > 0 }
            .maxOrNull() ?: 0
        val ref = statuses.document()
        val status = Status(id = ref.id, name = name, colorHex = colorHex, priority = maxPriority + 1)
        ref.set(status).await()
        return status
    }

    suspend fun getStatus(id: String): Status? = statuses.document(id).get().await().toObject(Status::class.java)

    /** Меняет название и/или цвет существующего статуса (приоритет не трогаем). */
    suspend fun updateStatus(id: String, name: String, colorHex: String) {
        statuses.document(id).update(mapOf("name" to name, "colorHex" to colorHex)).await()
    }

    /** Разовый (не realtime) снимок статусов — для экрана создания/редактирования дела. */
    suspend fun listStatuses(): List<Status> =
        statuses.orderBy("priority", Query.Direction.ASCENDING).get().await()
            .documents.mapNotNull { it.toObject(Status::class.java) }
}
