package com.kylecorry.trail_sense.tools.emergency_places

import android.content.Context
import com.kylecorry.trail_sense.R
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tool
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolCategory
import com.kylecorry.trail_sense.tools.tools.infrastructure.ToolRegistration
import com.kylecorry.trail_sense.tools.tools.infrastructure.Tools

object EmergencyPlacesToolRegistration : ToolRegistration {
    override fun getTool(context: Context): Tool {
        return Tool(
            Tools.EMERGENCY_PLACES,
            context.getString(R.string.tool_emergency_places_title),
            R.drawable.ic_tool_emergency_places,
            R.id.emergencyPlacesFragment,
            ToolCategory.Location,
            context.getString(R.string.tool_emergency_places_summary)
        )
    }
}
