package com.shelfscout.data.update

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Asks the app-level update dialog to show a release. Sent by the launch check and by the
 * "Check for updates" button in Settings, so both open the same dialog.
 */
object UpdateRequests {
    private val _requests = MutableSharedFlow<UpdateInfo>(extraBufferCapacity = 1)
    val requests: SharedFlow<UpdateInfo> = _requests.asSharedFlow()

    fun show(info: UpdateInfo) {
        _requests.tryEmit(info)
    }
}
