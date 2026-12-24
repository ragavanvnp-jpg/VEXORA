package com.vexora.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.vexora.app.core.model.InventoryItem
import com.vexora.app.core.model.InventoryLogic
import com.vexora.app.core.model.Session
import com.vexora.app.data.local.InventoryItemEntity
import com.vexora.app.data.local.VexoraDatabase
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Inventory data: Firestore `tenants/{tenantId}/inventory/{itemId}` with a
 * real-time snapshot listener in cloud mode; tenant-scoped Room table in
 * preview/local mode. Every document/row carries the tenantId, matching the
 * Firestore security rules.
 */
class InventoryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = VexoraDatabase.get(appContext).dao()

    private val firebaseConfigured: Boolean
        get() = FirebaseApp.getApps(appContext).isNotEmpty()

    private fun useCloud(session: Session): Boolean =
        !session.isPreview && firebaseConfigured

    private fun collection(tenantId: String) =
        FirebaseFirestore.getInstance()
            .collection("tenants").document(tenantId)
            .collection("inventory")

    fun observeItems(session: Session): Flow<List<InventoryItem>> {
        val tenantId = session.tenant.id
        if (!useCloud(session)) {
            return dao.inventoryItemsFlow(tenantId)
                .map { rows -> rows.map { it.toDomain() } }
        }
        return callbackFlow {
            val registration = collection(tenantId).addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val items = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toInventoryItem(tenantId)
                }.sortedBy { it.name.lowercase() }
                trySend(items)
            }
            awaitClose { registration.remove() }
        }
    }

    /** Creates (blank id) or updates an item; returns the saved item. */
    suspend fun saveItem(session: Session, item: InventoryItem): InventoryItem {
        val now = System.currentTimeMillis()
        val toSave = item.copy(
            id = item.id.ifBlank { "item_" + UUID.randomUUID().toString().replace("-", "").take(20) },
            tenantId = session.tenant.id,
            name = item.name.trim(),
            sku = item.sku.trim(),
            category = item.category.trim().ifBlank { "General" },
            unit = item.unit.trim().ifBlank { "pcs" },
            notes = item.notes.trim(),
            createdAtMillis = if (item.createdAtMillis > 0) item.createdAtMillis else now,
            updatedAtMillis = now,
            createdByUid = item.createdByUid.ifBlank { session.profile.uid }
        )
        if (useCloud(session)) {
            collection(session.tenant.id).document(toSave.id)
                .set(toSave.toFirestoreMap()).await()
        } else {
            dao.upsertInventoryItem(InventoryItemEntity.from(toSave))
        }
        return toSave
    }

    suspend fun deleteItem(session: Session, itemId: String) {
        if (useCloud(session)) {
            collection(session.tenant.id).document(itemId).delete().await()
        } else {
            dao.deleteInventoryItem(itemId, session.tenant.id)
        }
    }

    /** Adds/removes stock by [delta] (never below zero); returns new quantity. */
    suspend fun adjustStock(session: Session, itemId: String, delta: Double): Double {
        val now = System.currentTimeMillis()
        if (!useCloud(session)) {
            val row = dao.inventoryItem(itemId, session.tenant.id)
                ?: throw IllegalStateException("Item not found.")
            val newQty = InventoryLogic.adjustedQuantity(row.quantity, delta)
            dao.upsertInventoryItem(row.copy(quantity = newQty, updatedAtMillis = now))
            return newQty
        }
        val ref = collection(session.tenant.id).document(itemId)
        val firestore = FirebaseFirestore.getInstance()
        return firestore.runTransaction { tx ->
            val snapshot = tx.get(ref)
            val current = (snapshot.get("quantity") as? Number)?.toDouble() ?: 0.0
            val newQty = InventoryLogic.adjustedQuantity(current, delta)
            tx.update(
                ref,
                mapOf<String, Any>(
                    "quantity" to newQty,
                    "updatedAtMillis" to now,
                    "tenantId" to session.tenant.id
                )
            )
            newQty
        }.await()
    }

    private fun InventoryItem.toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "tenantId" to tenantId,
        "name" to name,
        "sku" to sku,
        "category" to category,
        "unit" to unit,
        "quantity" to quantity,
        "costPrice" to costPrice,
        "salePrice" to salePrice,
        "lowStockAlert" to lowStockAlert,
        "taxRate" to taxRate,
        "expiryDateMillis" to expiryDateMillis,
        "barcode" to barcode,
        "wholesalePrice" to wholesalePrice,
        "favourite" to favourite,
        "notes" to notes,
        "createdAtMillis" to createdAtMillis,
        "updatedAtMillis" to updatedAtMillis,
        "createdByUid" to createdByUid
    )

    private fun com.google.firebase.firestore.DocumentSnapshot.toInventoryItem(
        tenantId: String
    ): InventoryItem? {
        val name = getString("name") ?: return null
        fun num(field: String): Double = (get(field) as? Number)?.toDouble() ?: 0.0
        fun millis(field: String): Long = (get(field) as? Number)?.toLong() ?: 0L
        return InventoryItem(
            id = id,
            tenantId = getString("tenantId") ?: tenantId,
            name = name,
            sku = getString("sku").orEmpty(),
            category = getString("category").orEmpty().ifBlank { "General" },
            unit = getString("unit").orEmpty().ifBlank { "pcs" },
            quantity = num("quantity"),
            costPrice = num("costPrice"),
            salePrice = num("salePrice"),
            lowStockAlert = num("lowStockAlert"),
            // Missing on pre-v1.4.0 docs -> -1, company default applies.
            taxRate = (get("taxRate") as? Number)?.toDouble() ?: -1.0,
            expiryDateMillis = millis("expiryDateMillis"),
            barcode = getString("barcode").orEmpty(),
            wholesalePrice = num("wholesalePrice"),
            favourite = getBoolean("favourite") ?: false,
            notes = getString("notes").orEmpty(),
            createdAtMillis = millis("createdAtMillis"),
            updatedAtMillis = millis("updatedAtMillis"),
            createdByUid = getString("createdByUid").orEmpty()
        )
    }
}
