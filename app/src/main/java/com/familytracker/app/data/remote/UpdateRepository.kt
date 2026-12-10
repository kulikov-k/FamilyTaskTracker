package com.familytracker.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

data class AppUpdateInfo(
    var versionCode: Long = 0L,
    var versionName: String = "",
    var apkUrl: String = "",
    var releaseNotes: String = "",
) {
    constructor() : this(0L, "", "", "")
}

/**
 * Проверяет наличие новой версии приложения в Firestore:
 * коллекция "app_config", документ "android".
 */
class UpdateRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {
    suspend fun fetchLatestUpdate(): AppUpdateInfo? {
        val snapshot = db.collection("app_config").document("android").get().await()
        if (!snapshot.exists()) return null
        return snapshot.toObject(AppUpdateInfo::class.java)
    }
}
