package dev.yunuskorkmaz.evtile.shared.tile

import androidx.wear.protolayout.ResourceBuilders

// Layout'ta kimlikle kullanılan simgeler. Saatte onTileResourcesRequest, telefonda
// önizleme çizicisi aynı listeyi verir; ikisi ayrı tanım tutmasın.
object TileResources {

    const val VERSION = "2"

    fun build(): ResourceBuilders.Resources {
        val resources = ResourceBuilders.Resources.Builder().setVersion(VERSION)
        for (icon in TileIcons.selectable) {
            val drawable = TileIcons.drawable(icon) ?: continue
            resources.addIdToImageMapping(
                TileIcons.resourceId(icon),
                ResourceBuilders.ImageResource.Builder()
                    .setAndroidResourceByResId(
                        ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(drawable).build(),
                    )
                    .build(),
            )
        }
        return resources.build()
    }
}
