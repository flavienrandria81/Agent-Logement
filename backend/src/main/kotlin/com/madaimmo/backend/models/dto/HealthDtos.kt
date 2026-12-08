package com.madaimmo.backend.models.dto

import kotlinx.serialization.Serializable

@Serializable
data class ServiceInfoResponse(
    val service: String,
    val version: String,
    val environment: String,
    val apiBase: String = "/api/v1"
)

@Serializable
data class DatabaseStatusDto(
    val status: String,
    val product: String,
    val flywayVersion: String? = null,
    val schemaPhase: String? = null,
    val error: String? = null
)

@Serializable
data class HealthResponse(
    val status: String,
    val service: String,
    val environment: String,
    val timestampMillis: Long,
    val database: DatabaseStatusDto
)

@Serializable
data class ApiErrorResponse(
    val status: Int,
    val error: String,
    val message: String,
    val path: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
