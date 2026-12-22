package com.lloir.ornaassistant.utils

import android.util.Log
import com.lloir.ornaassistant.BuildConfig
import com.lloir.ornaassistant.domain.model.ScreenType

/** Debug-only, fixed vocabulary. Never accepts screen text, names, or exceptions. */
object Diagnostics {
    enum class Event {
        SERVICE_CONNECTED, SERVICE_READY, ROOT_UNAVAILABLE, ROOT_REJECTED,
        SNAPSHOT, SNAPSHOT_LIMIT, SNAPSHOT_ERROR, PROCESS_ERROR, MATERIALS_DISABLED,
        MATERIALS_PARSED, MATERIALS_SAVED, MATERIALS_ERROR,
        ITEM_INVALID, ITEM_ASSESSED, ITEM_UNAVAILABLE, ITEM_ERROR,
        ASSESSMENT_OVERLAY_CREATED, DUNGEON_OVERLAY_CREATED, OVERLAY_ERROR,
        OVERLAY_INACTIVE
    }
    fun record(event: Event, count: Int? = null) {
        if (BuildConfig.DEBUG) Log.i("OrnaDiag", event.name + (count?.let { " count=$it" } ?: ""))
    }
    fun screen(type: ScreenType) {
        if (BuildConfig.DEBUG) Log.i("OrnaDiag", "SCREEN " + type.name)
    }
}
