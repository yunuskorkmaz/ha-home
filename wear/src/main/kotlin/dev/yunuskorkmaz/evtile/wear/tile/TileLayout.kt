package dev.yunuskorkmaz.evtile.wear.tile

import android.content.Context
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import dev.yunuskorkmaz.evtile.wear.R

// Yapılandırma henüz gelmemişken gösterilen tile.
fun notConfiguredLayout(context: Context, deviceParameters: DeviceParameters): LayoutElement =
    materialScope(context, deviceParameters) {
        primaryLayout(
            mainSlot = {
                text(context.getString(R.string.tile_not_configured).layoutString)
            },
        )
    }
