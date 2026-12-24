package com.vexora.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.vexora.app.core.model.AuthMode
import com.vexora.app.core.model.BusinessType
import com.vexora.app.core.model.Session
import com.vexora.app.core.model.Tenant
import com.vexora.app.core.model.UserProfile
import com.vexora.app.core.model.UserRole

/**
 * Room offline cache. Every row is scoped by tenantId so one company's
 * cached data can never surface inside another company's session.
 * Passwords are never stored locally - Firebase Authentication owns them.
 */

@Entity(tableName = "tenants")
data class TenantEntity(
    @PrimaryKey val id: String,
    val name: String,
    val businessType: String,
    val email: String,
    val phone: String,
    val country: String,
    val city: String,
    val ownerUid: String,
    val createdAtMillis: Long
) {
    fun toDomain() = Tenant(
        id, name, BusinessType.fromName(businessType), email, phone,
        country, city, ownerUid, createdAtMillis
    )

    companion object {
        fun from(t: Tenant) = TenantEntity(
            t.id, t.name, t.businessType.name, t.email, t.phone,
            t.country, t.city, t.ownerUid, t.createdAtMillis
        )
    }
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["tenantId"]), Index(value = ["tenantId", "uid"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val uid: String,
    val tenantId: String,
    val name: String,
    val email: String,
    val role: String,
    val active: Boolean
) {
    fun toDomain() = UserProfile(uid, tenantId, name, email, UserRole.fromName(role), active)

    companion object {
        fun from(u: UserProfile) =
            UserEntity(u.uid, u.tenantId, u.name, u.email, u.role.name, u.active)
    }
}

@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey val id: Int = 1,
    val tenantId: String,
    val uid: String,
    val mode: String
)

@Dao
interface VexoraDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTenant(tenant: TenantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    @Query("SELECT * FROM tenants WHERE id = :tenantId")
    suspend fun tenant(tenantId: String): TenantEntity?

    @Query("SELECT * FROM users WHERE uid = :uid AND tenantId = :tenantId")
    suspend fun user(uid: String, tenantId: String): UserEntity?

    @Query("SELECT * FROM session WHERE id = 1")
    suspend fun session(): SessionEntity?

    @Query("DELETE FROM session")
    suspend fun clearSession()

    @Query("SELECT * FROM users WHERE tenantId = :tenantId ORDER BY name")
    suspend fun usersOfTenant(tenantId: String): List<UserEntity>
}

@Database(
    entities = [TenantEntity::class, UserEntity::class, SessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VexoraDatabase : RoomDatabase() {
    abstract fun dao(): VexoraDao

    companion object {
        @Volatile private var instance: VexoraDatabase? = null

        fun get(context: Context): VexoraDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexoraDatabase::class.java,
                    "vexora.db"
                ).build().also { instance = it }
            }
    }
}

/** Persists a session (tenant + profile + mode) into the Room cache. */
suspend fun VexoraDao.saveSession(session: Session) {
    upsertTenant(TenantEntity.from(session.tenant))
    upsertUser(UserEntity.from(session.profile))
    upsertSession(SessionEntity(tenantId = session.tenant.id, uid = session.profile.uid, mode = session.mode.name))
}

suspend fun VexoraDao.restoreSession(): Session? {
    val row = session() ?: return null
    val tenant = tenant(row.tenantId)?.toDomain() ?: return null
    val profile = user(row.uid, row.tenantId)?.toDomain() ?: return null
    val mode = runCatching { AuthMode.valueOf(row.mode) }.getOrDefault(AuthMode.PREVIEW_LOCAL)
    return Session(tenant, profile, mode)
}
