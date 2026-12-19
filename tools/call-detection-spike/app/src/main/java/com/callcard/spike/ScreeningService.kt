package com.callcard.spike

import android.telecom.Call
import android.telecom.CallScreeningService

/**
 * Spike 1b (optional). Only runs if this app holds the call-screening role, and the
 * system only calls it for numbers NOT in contacts. Always allows the call.
 */
class ScreeningService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        val number = details.handle?.schemeSpecificPart
        val dir = when (details.callDirection) {
            Call.Details.DIRECTION_INCOMING -> "INCOMING"
            Call.Details.DIRECTION_OUTGOING -> "OUTGOING"
            else -> "UNKNOWN"
        }
        SpikeLog.log(
            this, "screen",
            "onScreenCall dir=$dir number=$number verification=${details.callerNumberVerificationStatus}\n" +
                CallStateProbe.snapshot(this),
        )
        if (number != null && details.callDirection == Call.Details.DIRECTION_INCOMING) {
            ContactProbe.byNumber(this, "screen", number)
        }
        respondToCall(details, CallResponse.Builder().build())
    }
}
