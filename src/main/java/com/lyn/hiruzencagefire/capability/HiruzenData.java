package com.lyn.hiruzencagefire.capability;

import net.minecraft.nbt.CompoundTag;
import com.lyn.hiruzencagefire.skill.CastTimeline;

/**
 * 玩家的三代目技能状态数据（默认 enabled = true，直接拥有全部能力）。
 */
public class HiruzenData {
    public static final int STANCE_EARTH_FIRE = 0; // 土龙弹 + 火龙炎弹
    public static final int STANCE_ENMA_WIND = 1;  // 猿魔金箍棒 + 风遁
    public static final int STANCE_WATER_LIGHT = 2; // 水龙弹 + 雷遁

    public final CastTimeline casts = new CastTimeline();
    private boolean enabled = true;
    private int stance = STANCE_EARTH_FIRE;
    private boolean cooldownsEnabled;
    private int zCooldown = 0;
    private int xCooldown = 0;
    private int cCooldown = 0;

    // 猿魔金箍棒“未脱手”蓄力窗口：>0 时按 X 触发大风车，归零时甩出金箍棒
    private int staffWindupTicks = 0;
    // 大风车持续旋转吸附时间
    private int windmillTicks = 0;
    // 土龙弹组合技窗口（>0 时按 X 触发土龙炎流）
    private int comboEarthTicks = 0;
    // 水龙弹组合技窗口（>0 时按 X 触发雷水龙弹）
    private int comboWaterTicks = 0;

    // 当前由该玩家召唤且仍存在的金刚牢壁实体 ID（-1 表示无）
    private int activeCageEntityId = -1;
    // 空手普攻切形态防抖 tick
    private int lastPunchSwitchTick = -100;

    private boolean dirty = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            this.dirty = true;
        }
    }

    public int getStance() {
        return stance;
    }

    public void setStance(int stance) {
        int clamped = Math.floorMod(stance, 3);
        if (this.stance != clamped) {
            this.stance = clamped;
            this.dirty = true;
        }
    }

    public void cycleStance() {
        setStance((this.stance + 1) % 3);
    }

    // Old saves have no switch. Ignore any legacy countdowns until explicitly enabled.
    public void setCooldownsEnabled(boolean enabled) {
        cooldownsEnabled = enabled;
        if (!enabled) {
            setZCooldown(0);
            setXCooldown(0);
            setCCooldown(0);
        }
    }

    public int getZCooldown() {
        return zCooldown;
    }

    public void setZCooldown(int zCooldown) {
        int v = cooldownsEnabled ? Math.max(0, zCooldown) : 0;
        if (this.zCooldown != v) {
            this.zCooldown = v;
            this.dirty = true;
        }
    }

    public int getXCooldown() {
        return xCooldown;
    }

    public void setXCooldown(int xCooldown) {
        int v = cooldownsEnabled ? Math.max(0, xCooldown) : 0;
        if (this.xCooldown != v) {
            this.xCooldown = v;
            this.dirty = true;
        }
    }

    public int getCCooldown() {
        return cCooldown;
    }

    public void setCCooldown(int cCooldown) {
        int v = cooldownsEnabled ? Math.max(0, cCooldown) : 0;
        if (this.cCooldown != v) {
            this.cCooldown = v;
            this.dirty = true;
        }
    }

    public int getStaffWindupTicks() {
        return staffWindupTicks;
    }

    public void setStaffWindupTicks(int staffWindupTicks) {
        int v = Math.max(0, staffWindupTicks);
        if (this.staffWindupTicks != v) {
            this.staffWindupTicks = v;
            this.dirty = true;
        }
    }

    public int getWindmillTicks() {
        return windmillTicks;
    }

    public void setWindmillTicks(int windmillTicks) {
        int v = Math.max(0, windmillTicks);
        if (this.windmillTicks != v) {
            this.windmillTicks = v;
            this.dirty = true;
        }
    }

    public int getComboEarthTicks() {
        return comboEarthTicks;
    }

    public void setComboEarthTicks(int comboEarthTicks) {
        int v = Math.max(0, comboEarthTicks);
        if (this.comboEarthTicks != v) {
            this.comboEarthTicks = v;
            this.dirty = true;
        }
    }

    public int getComboWaterTicks() {
        return comboWaterTicks;
    }

    public void setComboWaterTicks(int comboWaterTicks) {
        int v = Math.max(0, comboWaterTicks);
        if (this.comboWaterTicks != v) {
            this.comboWaterTicks = v;
            this.dirty = true;
        }
    }

    public int getActiveCageEntityId() {
        return activeCageEntityId;
    }

    public void setActiveCageEntityId(int activeCageEntityId) {
        if (this.activeCageEntityId != activeCageEntityId) {
            this.activeCageEntityId = activeCageEntityId;
            this.dirty = true;
        }
    }

    public int getLastPunchSwitchTick() {
        return lastPunchSwitchTick;
    }

    public void setLastPunchSwitchTick(int lastPunchSwitchTick) {
        this.lastPunchSwitchTick = lastPunchSwitchTick;
    }

    public boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public void markDirty() {
        dirty = true;
    }

    public void resetCooldowns() {
        setZCooldown(0);
        setXCooldown(0);
        setCCooldown(0);
        setStaffWindupTicks(0);
        setWindmillTicks(0);
        setComboEarthTicks(0);
        setComboWaterTicks(0);
    }

    public void copyFrom(HiruzenData other) {
        this.enabled = other.enabled;
        this.stance = other.stance;
        this.cooldownsEnabled = other.cooldownsEnabled;
        this.zCooldown = other.zCooldown;
        this.xCooldown = other.xCooldown;
        this.cCooldown = other.cCooldown;
        this.staffWindupTicks = 0;
        this.windmillTicks = 0;
        this.comboEarthTicks = 0;
        this.comboWaterTicks = 0;
        this.activeCageEntityId = -1;
        this.dirty = true;
    }

    public void saveNBTData(CompoundTag tag) {
        tag.putBoolean("enabled", enabled);
        tag.putInt("stance", stance);
        tag.putBoolean("cooldownsEnabled", cooldownsEnabled);
        tag.putInt("zCooldown", zCooldown);
        tag.putInt("xCooldown", xCooldown);
        tag.putInt("cCooldown", cCooldown);
    }

    public void loadNBTData(CompoundTag tag) {
        this.enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        this.stance = Math.floorMod(tag.getInt("stance"), 3);
        setCooldownsEnabled(tag.getBoolean("cooldownsEnabled"));
        setZCooldown(tag.getInt("zCooldown"));
        setXCooldown(tag.getInt("xCooldown"));
        setCCooldown(tag.getInt("cCooldown"));
        this.dirty = true;
    }
}
