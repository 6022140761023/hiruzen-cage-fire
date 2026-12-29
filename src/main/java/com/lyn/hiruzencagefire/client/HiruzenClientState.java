package com.lyn.hiruzencagefire.client;

/**
 * 客户端同步状态缓存，供 HUD 实时绘制。
 */
public class HiruzenClientState {
    public static boolean enabled = true;
    public static int stance = 0;
    public static int zCooldown = 0;
    public static int xCooldown = 0;
    public static int cCooldown = 0;
    public static int staffWindupTicks = 0;
    public static int windmillTicks = 0;
    public static int comboEarthTicks = 0;
    public static int comboWaterTicks = 0;
    public static int activeCageEntityId = -1;

    public static void applySync(boolean enabled, int stance, int zCooldown, int xCooldown, int cCooldown,
                                 int staffWindupTicks, int windmillTicks, int comboEarthTicks,
                                 int comboWaterTicks, int activeCageEntityId) {
        HiruzenClientState.enabled = enabled;
        HiruzenClientState.stance = stance;
        HiruzenClientState.zCooldown = zCooldown;
        HiruzenClientState.xCooldown = xCooldown;
        HiruzenClientState.cCooldown = cCooldown;
        HiruzenClientState.staffWindupTicks = staffWindupTicks;
        HiruzenClientState.windmillTicks = windmillTicks;
        HiruzenClientState.comboEarthTicks = comboEarthTicks;
        HiruzenClientState.comboWaterTicks = comboWaterTicks;
        HiruzenClientState.activeCageEntityId = activeCageEntityId;
    }
}
