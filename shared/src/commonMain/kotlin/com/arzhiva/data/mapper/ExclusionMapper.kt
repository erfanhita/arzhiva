package com.arzhiva.data.mapper

import com.arzhiva.data.local.entity.ExclusionEntity
import com.arzhiva.domain.model.Exclusion

fun ExclusionEntity.toDomain(): Exclusion = Exclusion(
    id = id,
    type = type,
    value = value,
    enabled = enabled,
    createdAt = createdAt
)
