package com.gouasso.app.domain.usecase.session

import com.gouasso.app.domain.repository.ActiveSessionSnapshot
import com.gouasso.app.domain.repository.ActiveSessionTracker
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class ObserveActiveSessionUseCase @Inject constructor(
    private val tracker: ActiveSessionTracker
) {
    operator fun invoke(): StateFlow<ActiveSessionSnapshot?> = tracker.activeSession
}
