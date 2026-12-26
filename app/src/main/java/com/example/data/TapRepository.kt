package com.example.data

import com.example.data.local.TapDao
import com.example.data.local.TapDatabase
import com.example.data.local.TapPresetEntity
import com.example.data.local.TapSessionEntity
import com.example.data.model.StopConditionMode
import com.example.data.model.TapPreset
import com.example.data.model.TapSession
import com.example.data.model.TargetCodec
import com.example.data.model.TimingDistribution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TapRepository(private val dao: TapDao) {
  val presets: Flow<List<TapPreset>> = dao.observePresets().map { list ->
    list.map { it.toDomain() }
  }

  val sessions: Flow<List<TapSession>> = dao.observeSessions().map { list ->
    list.map { it.toDomain() }
  }

  suspend fun ensureSeeded() {
    val existingCount = dao.countPresets()
    val starters = TapDatabase.starterPresets()
    if (existingCount == 0) {
      dao.insertPresets(starters)
      return
    }
    val existingNames = dao.getAllPresetNames().map { it.lowercase() }.toSet()
    val requiredNew = setOf("super fast", "ultra fast", "god mode", "pulse surge")
    val missing = starters.filter { it.name.lowercase() in requiredNew && it.name.lowercase() !in existingNames }
    if (missing.isNotEmpty()) {
      dao.insertPresets(missing)
    }
  }

  suspend fun savePreset(preset: TapPreset): Long {
    val entity = preset.copy(updatedAt = System.currentTimeMillis()).toEntity()
    return if (entity.id == 0L) {
      dao.insertPreset(entity)
    } else {
      dao.updatePreset(entity)
      entity.id
    }
  }

  suspend fun deletePreset(id: Long) {
    dao.deletePresetById(id)
  }

  suspend fun duplicatePreset(preset: TapPreset): Long {
    val copy = preset.copy(
      id = 0L,
      name = "${preset.name} Copy",
      isFavorite = false,
      updatedAt = System.currentTimeMillis(),
    )
    return dao.insertPreset(copy.toEntity())
  }

  suspend fun logSession(session: TapSession): Long {
    return dao.insertSession(session.toEntity())
  }

  suspend fun clearSessions() {
    dao.clearSessions()
  }

  private fun TapPresetEntity.toDomain(): TapPreset = TapPreset(
    id = id,
    name = name,
    category = category,
    description = description,
    distribution = TimingDistribution.entries.firstOrNull { it.name == distributionName }
      ?: TimingDistribution.GAUSSIAN,
    baseIntervalMs = baseIntervalMs,
    intervalVarianceMs = intervalVarianceMs,
    holdDurationMinMs = holdDurationMinMs,
    holdDurationMaxMs = holdDurationMaxMs,
    positionRadiusDp = positionRadiusDp,
    microDriftEnabled = microDriftEnabled,
    microDriftDistanceDp = microDriftDistanceDp,
    burstRestEnabled = burstRestEnabled,
    burstMinTaps = burstMinTaps,
    burstMaxTaps = burstMaxTaps,
    restMinMs = restMinMs,
    restMaxMs = restMaxMs,
    stopMode = StopConditionMode.entries.firstOrNull { it.name == stopModeName }
      ?: StopConditionMode.UNLIMITED,
    stopTapCount = stopTapCount,
    stopDurationSeconds = stopDurationSeconds,
    isFavorite = isFavorite,
    targets = TargetCodec.decode(encodedTargets),
    updatedAt = updatedAt,
  )

  private fun TapPreset.toEntity(): TapPresetEntity = TapPresetEntity(
    id = id,
    name = name,
    category = category,
    description = description,
    distributionName = distribution.name,
    baseIntervalMs = baseIntervalMs,
    intervalVarianceMs = intervalVarianceMs,
    holdDurationMinMs = holdDurationMinMs,
    holdDurationMaxMs = holdDurationMaxMs,
    positionRadiusDp = positionRadiusDp,
    microDriftEnabled = microDriftEnabled,
    microDriftDistanceDp = microDriftDistanceDp,
    burstRestEnabled = burstRestEnabled,
    burstMinTaps = burstMinTaps,
    burstMaxTaps = burstMaxTaps,
    restMinMs = restMinMs,
    restMaxMs = restMaxMs,
    stopModeName = stopMode.name,
    stopTapCount = stopTapCount,
    stopDurationSeconds = stopDurationSeconds,
    isFavorite = isFavorite,
    encodedTargets = TargetCodec.encode(targets),
    updatedAt = updatedAt,
  )

  private fun TapSessionEntity.toDomain(): TapSession = TapSession(
    id = id,
    presetId = presetId,
    presetName = presetName,
    source = source,
    tapCount = tapCount,
    durationMs = durationMs,
    averageIntervalMs = averageIntervalMs,
    minObservedMs = minObservedMs,
    maxObservedMs = maxObservedMs,
    restPausesCount = restPausesCount,
    distribution = TimingDistribution.entries.firstOrNull { it.name == distributionName }
      ?: TimingDistribution.GAUSSIAN,
    intervalSamplesMs = TargetCodec.decodeSamples(encodedSamples),
    createdAt = createdAt,
  )

  private fun TapSession.toEntity(): TapSessionEntity = TapSessionEntity(
    id = id,
    presetId = presetId,
    presetName = presetName,
    source = source,
    tapCount = tapCount,
    durationMs = durationMs,
    averageIntervalMs = averageIntervalMs,
    minObservedMs = minObservedMs,
    maxObservedMs = maxObservedMs,
    restPausesCount = restPausesCount,
    distributionName = distribution.name,
    encodedSamples = TargetCodec.encodeSamples(intervalSamplesMs),
    createdAt = createdAt,
  )
}
