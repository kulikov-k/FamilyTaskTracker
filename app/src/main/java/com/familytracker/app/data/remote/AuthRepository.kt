package com.familytracker.app.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(private val auth: FirebaseAuth = FirebaseAuth.getInstance()) {

    val currentUser: FirebaseUser? get() = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    /** Имя для отображения в ленте ("кто создал/выполнил") — ФИО из профиля, пока его нет — часть email до "@". */
    fun displayName(user: FirebaseUser?): String {
        if (user == null) return ""
        return user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Пользователь"
    }

    /** Сохраняет ФИО в профиле Firebase Auth — дальше оно используется как имя автора/исполнителя дел. */
    suspend fun updateDisplayName(fullName: String) {
        val user = auth.currentUser ?: return
        user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(fullName).build()).await()
    }
}
