package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.variables.DungeonFloor;

final class DungeonContext {
    private DungeonContext() {
    }

    static boolean active() {
        return SkyblockData.isSkyblock() && SkyblockData.currentLocation().isDungeon();
    }

    static boolean floorSeven() {
        DungeonFloor floor = SkyblockData.currentFloor();
        return active() && (floor == DungeonFloor.F7 || floor == DungeonFloor.M7);
    }
}
