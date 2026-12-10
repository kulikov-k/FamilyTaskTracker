package com.familytracker.app.data.model

import com.google.firebase.firestore.DocumentId

/**
 * Группа дел (справочник, коллекция Firestore "groups"). Дело хранит название
 * группы денормализованно в поле `group` — как и раньше; справочник нужен,
 * чтобы выбирать группу из списка, а не вводить её при каждом деле.
 */
data class Group(
    @DocumentId
    var id: String = "",
    var name: String = "",
) {
    constructor() : this(id = "")
}
