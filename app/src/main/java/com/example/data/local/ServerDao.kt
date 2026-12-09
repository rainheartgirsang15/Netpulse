package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CheckHistoryEntity
import com.example.data.model.IncidentLogEntity
import com.example.data.model.ServerTargetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM server_targets ORDER BY createdAt DESC")
    fun observeServers(): Flow<List<ServerTargetEntity>>

    @Query("SELECT * FROM server_targets")
    suspend fun getAllServersOnce(): List<ServerTargetEntity>

    @Query("SELECT * FROM server_targets WHERE id = :id LIMIT 1")
    fun observeServerById(id: Long): Flow<ServerTargetEntity?>

    @Query("SELECT * FROM server_targets WHERE id = :id LIMIT 1")
    suspend fun getServerByIdOnce(id: Long): ServerTargetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServer(server: ServerTargetEntity): Long

    @Update
    suspend fun updateServer(server: ServerTargetEntity)

    @Query("DELETE FROM server_targets WHERE id = :id")
    suspend fun deleteServerById(id: Long)

    @Insert
    suspend fun insertCheckHistory(check: CheckHistoryEntity)

    @Query("SELECT * FROM check_history WHERE serverId = :serverId ORDER BY timestamp DESC LIMIT :limit")
    fun observeHistoryForServer(serverId: Long, limit: Int = 30): Flow<List<CheckHistoryEntity>>

    @Query("SELECT * FROM check_history WHERE timestamp >= :since ORDER BY timestamp ASC")
    fun observeRecentChecksSince(since: Long): Flow<List<CheckHistoryEntity>>

    @Query("SELECT * FROM check_history ORDER BY timestamp DESC LIMIT 500")
    fun observeAllRecentChecks(): Flow<List<CheckHistoryEntity>>

    @Query(
        "DELETE FROM check_history WHERE serverId = :serverId AND id NOT IN (" +
            "SELECT id FROM check_history WHERE serverId = :serverId ORDER BY timestamp DESC LIMIT 60)"
    )
    suspend fun trimHistoryForServer(serverId: Long)

    @Insert
    suspend fun insertIncident(incident: IncidentLogEntity)

    @Query("SELECT * FROM incident_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeIncidents(): Flow<List<IncidentLogEntity>>

    @Query("DELETE FROM incident_logs")
    suspend fun clearIncidents()
}
