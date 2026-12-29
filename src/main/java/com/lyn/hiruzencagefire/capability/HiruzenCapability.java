package com.lyn.hiruzencagefire.capability;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class HiruzenCapability implements ICapabilitySerializable<CompoundTag> {
    public static final Capability<HiruzenData> HIRUZEN_DATA = CapabilityManager.get(new CapabilityToken<>() {});

    private HiruzenData data = null;
    private final LazyOptional<HiruzenData> optional = LazyOptional.of(this::getOrCreate);

    private HiruzenData getOrCreate() {
        if (this.data == null) {
            this.data = new HiruzenData();
        }
        return this.data;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == HIRUZEN_DATA) {
            return optional.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        getOrCreate().saveNBTData(tag);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        getOrCreate().loadNBTData(nbt);
    }

    public void invalidate() {
        optional.invalidate();
    }
}
