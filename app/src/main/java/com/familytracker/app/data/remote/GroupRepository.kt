package com.familytracker.app.data.remote

import com.familytracker.app.data.model.Group
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Справочник групп дел — общий для обоих пользователей, как и справочник
 * статусов. Группы создаются и удаляются только здесь, а не на экране дела.
 */
class GroupRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    private val groups = db.collection("groups")

    fun groupsFlow(): Flow<List<Group>> = callbackFlow {
        val registration = groups
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { it.toObject(Group::class.java) } ?: emptyList()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    /** Разовый (не realtime) снимок справочника групп — для выбора группы на экране дела. */
    suspend fun listGroups(): List<Group> =
        groups.orderBy("name", Query.Direction.ASCENDING).get().await()
            .documents.mapNotNull { it.toObject(Group::class.java) }

    suspend fun createGroup(name: String): Group {
        val ref = groups.document()
        val group = Group(id = ref.id, name = name)
        ref.set(group).await()
        return group
    }

    suspend fun deleteGroup(groupId: String) {
        groups.document(groupId).delete().await()
    }

    /**
     * Переносит в справочник группы, которые уже встречаются в делах (появились
     * до появления справочника). Идемпотентно: уже существующие имена пропускаются.
     */
    suspend fun importMissing(names: List<String>) {
        val existing = listGroups().map { it.name }.toSet()
        names.map { it.trim() }
            .filter { it.isNotBlank() && it !in existing }
            .distinct()
            .forEach { createGroup(it) }
    }
}
