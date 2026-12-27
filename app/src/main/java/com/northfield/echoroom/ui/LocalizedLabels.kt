package com.northfield.echoroom.ui

import androidx.annotation.StringRes
import com.northfield.echoroom.R
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.domain.RoomPurpose

@StringRes
fun RoomPurpose.labelRes(): Int =
    when (this) {
        RoomPurpose.CONTROL_ROOM -> R.string.purpose_control_room
        RoomPurpose.VOCAL_BOOTH -> R.string.purpose_vocal_booth
        RoomPurpose.LISTENING_ROOM -> R.string.purpose_listening_room
        RoomPurpose.HOME_THEATER -> R.string.purpose_home_theater
    }

@StringRes
fun ProPlanTier.titleRes(): Int =
    when (this) {
        ProPlanTier.MONTHLY -> R.string.tier_monthly_title
        ProPlanTier.YEARLY -> R.string.tier_yearly_title
        ProPlanTier.LIFETIME -> R.string.tier_lifetime_title
    }

@StringRes
fun ProPlanTier.cadenceRes(): Int =
    when (this) {
        ProPlanTier.MONTHLY -> R.string.tier_monthly_cadence
        ProPlanTier.YEARLY -> R.string.tier_yearly_cadence
        ProPlanTier.LIFETIME -> R.string.tier_lifetime_cadence
    }
