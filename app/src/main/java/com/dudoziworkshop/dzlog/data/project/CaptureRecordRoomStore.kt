package com.dudoziworkshop.dzlog.data.project

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.dudoziworkshop.dzlog.domain.project.CaptureRecord
import com.dudoziworkshop.dzlog.domain.project.CaptureMediaPresence
import com.dudoziworkshop.dzlog.domain.project.CaptureMediaReconcilePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Independent, indexed capture index. Do not migrate dzlog.db or overwrite the
 * version-1 DataStore project/URI groups as part of initializing this database.
 */
@Database(entities = [CaptureRecordEntity::class], version = 2, exportSchema = true)
internal abstract class CaptureRecordRoomDatabase : RoomDatabase() {
    abstract fun captureRecordDao(): CaptureRecordDao

    companion object {
        @Volatile private var instance: CaptureRecordRoomDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE capture_records ADD COLUMN autoCounter INTEGER")
            }
        }

        fun get(context: Context): CaptureRecordRoomDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CaptureRecordRoomDatabase::class.java,
                    "dzlog_capture_records.db",
                ).addMigrations(MIGRATION_1_2).build().also { instance = it }
            }
    }
}

/**
 * A committed capture is immutable until a *verified* media deletion occurs.
 * Room transactions prevent duplicate or cross-record URI ownership during
 * overlapping completion callbacks, without reserializing a project-wide JSON.
 */
internal class CaptureRecordRoomStore(private val db: CaptureRecordRoomDatabase) {
    constructor(context: Context) : this(CaptureRecordRoomDatabase.get(context))

    /**
     * Returns true on first durable insert; false on exact replay.
     * Conflicting reuse of capture ID or media URI fails closed.
     */
    suspend fun appendCommitted(record: CaptureRecord): Boolean = db.withTransaction {
        val dao = db.captureRecordDao()
        val existing = dao.findById(record.captureId)
        if (existing != null) {
            require(existing.toDomain() == record) { "Conflicting capture receipt" }
            return@withTransaction false
        }
        record.mediaUris.forEach { uri ->
            check(dao.findByMediaUri(uri) == null) {
                "Media URI already belongs to another capture"
            }
        }
        dao.insert(CaptureRecordEntity.from(record))
        true
    }

    suspend fun findByMediaUri(uri: String): CaptureRecord? =
        db.captureRecordDao().findByMediaUri(uri)?.toDomain()

    suspend fun findByMediaUris(uris: List<String>): List<CaptureRecord> =
        if (uris.isEmpty()) emptyList() else db.captureRecordDao().findUsingMediaUris(uris)
            .map(CaptureRecordEntity::toDomain)

    suspend fun findById(captureId: String): CaptureRecord? =
        db.captureRecordDao().findById(captureId)?.toDomain()

    suspend fun forProject(projectId: String): List<CaptureRecord> =
        db.captureRecordDao().findForProject(projectId).map(CaptureRecordEntity::toDomain)

    fun observeProject(projectId: String): Flow<List<CaptureRecord>> =
        db.captureRecordDao().observeForProject(projectId).map { rows ->
            rows.map(CaptureRecordEntity::toDomain)
        }

    suspend fun countForProject(projectId: String): Int =
        db.captureRecordDao().countForProject(projectId)

    suspend fun latestForProject(projectId: String): CaptureRecord? =
        db.captureRecordDao().latestForProject(projectId)?.toDomain()

    /**
     * Synchronize only the named project's indexed URI references after
     * explicit MediaStore checks. A successful move updates the path while
     * keeping the project/capture ID. Unknown reads preserve original data.
     * The transaction re-reads current rows so stale snapshots cannot revive
     * a capture that was deleted elsewhere.
     */
    suspend fun reconcileProjectMedia(
        projectId: String,
        observations: Map<String, CaptureMediaPresence>,
    ): Int {
        if (observations.isEmpty()) return 0
        return db.withTransaction {
            val dao = db.captureRecordDao()
            var changed = 0
            dao.findForProject(projectId).forEach { row ->
                val current = row.toDomain()
                val updated = CaptureMediaReconcilePolicy.reconcile(current, observations)
                if (updated != current) {
                    if (updated == null) dao.deleteById(row.captureId)
                    else dao.update(CaptureRecordEntity.from(updated))
                    changed++
                }
            }
            changed
        }
    }

    /**
     * The caller supplies actual, successfully deleted URIs (not requested
     * targets). A surviving original/result keeps its logical capture record.
     */
    suspend fun afterVerifiedDeletion(deletedUris: Set<String>): Int {
        if (deletedUris.isEmpty()) return 0
        return db.withTransaction {
            val dao = db.captureRecordDao()
            val affected = dao.findUsingMediaUris(deletedUris.toList())
            affected.forEach { row ->
                val updated = row.toDomain().afterVerifiedDeletion(deletedUris)
                if (updated == null) dao.deleteById(row.captureId)
                else dao.update(CaptureRecordEntity.from(updated))
            }
            affected.size
        }
    }
}
