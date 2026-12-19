package com.gouasso.app.data.repository

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.gouasso.app.data.remote.firebase.FirestoreManager
import com.gouasso.app.data.remote.firebase.OperationType
import com.gouasso.app.data.remote.firebase.asTransactionRevenu
import com.gouasso.app.domain.model.TransactionRevenu
import com.gouasso.app.domain.repository.RevenuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseRevenuRepositoryImpl @Inject constructor(
    private val firestoreManager: FirestoreManager
) : RevenuRepository {

    private val db: FirebaseFirestore
        get() = firestoreManager.db

    override suspend fun getTransactions(): Result<List<TransactionRevenu>> = try {
        val userId = firestoreManager.requireUserId()
        val snapshot = db.collection(FirestoreManager.COLLECTION_TRANSACTIONS)
            .whereEqualTo("encadreur_id", userId)
            .orderBy("date_transaction", Query.Direction.DESCENDING)
            .orderBy("created_at", Query.Direction.DESCENDING)
            .get()
            .await()
        Result.success(snapshot.documents.map { it.asTransactionRevenu() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        firestoreManager.logFirestoreError(e, OperationType.LIST, FirestoreManager.COLLECTION_TRANSACTIONS)
        Result.failure(e)
    }
}
