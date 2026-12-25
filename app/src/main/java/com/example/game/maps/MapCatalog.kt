package com.example.game.maps

import com.example.game.model.MapDefinition
import com.example.game.model.MapId

object MapCatalog {
    private val cache = HashMap<MapId, MapDefinition>()

    fun get(mapId: MapId): MapDefinition = cache.getOrPut(mapId) {
        when (mapId) {
            MapId.MANSION -> LuxuryMansionMap.build()
            MapId.HOTEL -> ExtraMapsA.buildAbandonedHotel()
            MapId.SCHOOL -> ExtraMapsA.buildHauntedSchool()
            MapId.VILLAGE -> ExtraMapsB.buildJapaneseVillage()
            MapId.RESORT -> ExtraMapsB.buildLuxuryResort()
            MapId.FORTRESS -> ExtraMapsB.buildOldFortress()
        }
    }
}
