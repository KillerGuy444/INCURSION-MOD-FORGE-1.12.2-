package br.ara.incursion.world;

import net.minecraft.world.DimensionType;
import net.minecraftforge.common.DimensionManager;

public final class ModDimensions {
    public static DimensionType TYPE;

    private ModDimensions() {}

    public static void registerType(int typeId) {
        TYPE = DimensionType.register("incursion_reality", "_incursion", typeId, RealityWorldProvider.class, false);
    }

    public static void register(int dimension) {
        if (!DimensionManager.isDimensionRegistered(dimension)) {
            DimensionManager.registerDimension(dimension, TYPE);
        }
    }
}
