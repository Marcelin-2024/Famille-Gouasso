package com.gouasso.app.domain.repository

import com.gouasso.app.domain.model.GeoCoordinates
import com.gouasso.app.domain.model.Planning
import com.gouasso.app.domain.model.SessionModel
import com.gouasso.app.domain.model.SessionReport

interface SessionRepository {
    suspend fun getSessions(): Result<List<SessionModel>>
    suspend fun getSessionById(sessionId: String): Result<SessionModel>
    suspend fun createSessionFromPlanning(planning: Planning, dateSession: String): Result<SessionModel>
    suspend fun startSessionWithGps(sessionId: String, coordinates: GeoCoordinates): Result<SessionModel>
    suspend fun endSession(sessionId: String): Result<SessionModel>
    suspend fun submitBilan(report: SessionReport): Result<SessionModel>
    suspend fun submitSummary(
        sessionId: String,
        resume: String,
        notionsTravaillees: String?,
        observationsPedagogiques: String?
    ): Result<SessionModel>
    suspend fun sendSessionOtp(sessionId: String): Result<String>
}
