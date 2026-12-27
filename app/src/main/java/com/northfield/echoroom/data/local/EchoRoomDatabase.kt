package com.northfield.echoroom.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.northfield.echoroom.domain.BandDecayMetrics
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.domain.TreatmentPlacement
import com.northfield.echoroom.domain.TreatmentPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "room_profiles")
data class RoomProfileEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lengthFt: Float,
    val widthFt: Float,
    val heightFt: Float,
    val purposeName: String,
    val sabineAbsorptionAlpha: Float,
    val leftSpeakerXNorm: Float,
    val leftSpeakerYNorm: Float,
    val rightSpeakerXNorm: Float,
    val rightSpeakerYNorm: Float,
    val listenerXNorm: Float,
    val listenerYNorm: Float,
    val updatedAtEpochMs: Long,
) {
    fun toDimensions(): RoomDimensions =
        RoomDimensions(
            id = id,
            name = name,
            lengthFt = lengthFt,
            widthFt = widthFt,
            heightFt = heightFt,
            purpose = runCatching { RoomPurpose.valueOf(purposeName) }.getOrDefault(RoomPurpose.CONTROL_ROOM),
            sabineAbsorptionAlpha = sabineAbsorptionAlpha,
        )

    fun toGeometry(): SpeakerListenerGeometry =
        SpeakerListenerGeometry(
            leftSpeakerXNorm = leftSpeakerXNorm,
            leftSpeakerYNorm = leftSpeakerYNorm,
            rightSpeakerXNorm = rightSpeakerXNorm,
            rightSpeakerYNorm = rightSpeakerYNorm,
            listenerXNorm = listenerXNorm,
            listenerYNorm = listenerYNorm,
        )

    companion object {
        fun from(
            room: RoomDimensions,
            geometry: SpeakerListenerGeometry,
            updatedAtEpochMs: Long = System.currentTimeMillis(),
        ): RoomProfileEntity =
            RoomProfileEntity(
                id = room.id,
                name = room.name,
                lengthFt = room.lengthFt,
                widthFt = room.widthFt,
                heightFt = room.heightFt,
                purposeName = room.purpose.name,
                sabineAbsorptionAlpha = room.sabineAbsorptionAlpha,
                leftSpeakerXNorm = geometry.leftSpeakerXNorm,
                leftSpeakerYNorm = geometry.leftSpeakerYNorm,
                rightSpeakerXNorm = geometry.rightSpeakerXNorm,
                rightSpeakerYNorm = geometry.rightSpeakerYNorm,
                listenerXNorm = geometry.listenerXNorm,
                listenerYNorm = geometry.listenerYNorm,
                updatedAtEpochMs = updatedAtEpochMs,
            )
    }
}

@Entity(tableName = "impulse_measurements")
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val roomName: String,
    val timestampEpochMs: Long,
    val sourceLabel: String,
    val micProfileName: String,
    val usedUnprocessedSource: Boolean,
    val bandMetricsJson: String,
    val averageRt60Seconds: Float,
    val modalGrade: String,
    val notes: String,
) {
    fun toDomain(json: Json): ImpulseMeasurement =
        ImpulseMeasurement(
            id = id,
            roomId = roomId,
            roomName = roomName,
            timestampEpochMs = timestampEpochMs,
            sourceLabel = sourceLabel,
            micProfileName = micProfileName,
            usedUnprocessedSource = usedUnprocessedSource,
            bandMetrics =
                runCatching {
                    json.decodeFromString<List<BandDecayMetrics>>(bandMetricsJson)
                }.getOrDefault(emptyList()),
            averageRt60Seconds = averageRt60Seconds,
            modalGrade = modalGrade,
            notes = notes,
        )

    companion object {
        fun from(
            item: ImpulseMeasurement,
            json: Json,
        ): MeasurementEntity =
            MeasurementEntity(
                id = item.id,
                roomId = item.roomId,
                roomName = item.roomName,
                timestampEpochMs = item.timestampEpochMs,
                sourceLabel = item.sourceLabel,
                micProfileName = item.micProfileName,
                usedUnprocessedSource = item.usedUnprocessedSource,
                bandMetricsJson = json.encodeToString(item.bandMetrics),
                averageRt60Seconds = item.averageRt60Seconds,
                modalGrade = item.modalGrade,
                notes = item.notes,
            )
    }
}

@Entity(tableName = "treatment_plans")
data class TreatmentPlanEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val roomName: String,
    val createdAtEpochMs: Long,
    val providerLabel: String,
    val summary: String,
    val placementsJson: String,
    val rawJson: String,
) {
    fun toDomain(json: Json): TreatmentPlan =
        TreatmentPlan(
            id = id,
            roomId = roomId,
            roomName = roomName,
            createdAtEpochMs = createdAtEpochMs,
            providerLabel = providerLabel,
            summary = summary,
            placements =
                runCatching {
                    json.decodeFromString<List<TreatmentPlacement>>(placementsJson)
                }.getOrDefault(emptyList()),
            rawJson = rawJson,
        )

    companion object {
        fun from(
            plan: TreatmentPlan,
            json: Json,
        ): TreatmentPlanEntity =
            TreatmentPlanEntity(
                id = plan.id,
                roomId = plan.roomId,
                roomName = plan.roomName,
                createdAtEpochMs = plan.createdAtEpochMs,
                providerLabel = plan.providerLabel,
                summary = plan.summary,
                placementsJson = json.encodeToString(plan.placements),
                rawJson = plan.rawJson,
            )
    }
}

@Dao
interface RoomProfileDao {
    @Query("SELECT * FROM room_profiles ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<RoomProfileEntity>>

    @Query("SELECT COUNT(*) FROM room_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RoomProfileEntity)

    @Query("DELETE FROM room_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM impulse_measurements ORDER BY timestampEpochMs DESC LIMIT 60")
    fun observeRecent(): Flow<List<MeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MeasurementEntity)

    @Query("DELETE FROM impulse_measurements WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TreatmentPlanDao {
    @Query("SELECT * FROM treatment_plans ORDER BY createdAtEpochMs DESC LIMIT 20")
    fun observeAll(): Flow<List<TreatmentPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TreatmentPlanEntity)
}

@Database(
    entities = [RoomProfileEntity::class, MeasurementEntity::class, TreatmentPlanEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class EchoRoomDatabase : RoomDatabase() {
    abstract fun roomProfileDao(): RoomProfileDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun treatmentPlanDao(): TreatmentPlanDao

    companion object {
        @Volatile
        private var instance: EchoRoomDatabase? = null

        fun getInstance(context: Context): EchoRoomDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EchoRoomDatabase::class.java,
                    "echoroom.db",
                ).build().also { instance = it }
            }
    }
}
