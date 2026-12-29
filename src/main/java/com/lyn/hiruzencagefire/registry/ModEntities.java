package com.lyn.hiruzencagefire.registry;

import com.lyn.hiruzencagefire.HiruzenCageFireMod;
import com.lyn.hiruzencagefire.entity.AdamantineCageEntity;
import com.lyn.hiruzencagefire.entity.EarthDragonProjectileEntity;
import com.lyn.hiruzencagefire.entity.ElectrifiedPuddleEntity;
import com.lyn.hiruzencagefire.entity.EnmaStaffProjectileEntity;
import com.lyn.hiruzencagefire.entity.WaterDragonProjectileEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 实体注册表。
 * 后续接入 GeckoLib / Blockbench 模型时，只需替换客户端 EntityRenderersEvent 中的渲染器，
 * 无需改动此处注册逻辑与实体判定代码。
 */
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, HiruzenCageFireMod.MOD_ID);

    public static final RegistryObject<EntityType<EarthDragonProjectileEntity>> EARTH_DRAGON =
            ENTITIES.register("earth_dragon", () -> EntityType.Builder.<EarthDragonProjectileEntity>of(
                            EarthDragonProjectileEntity::new, MobCategory.MISC)
                    .sized(1.1F, 1.1F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("earth_dragon"));

    public static final RegistryObject<EntityType<WaterDragonProjectileEntity>> WATER_DRAGON =
            ENTITIES.register("water_dragon", () -> EntityType.Builder.<WaterDragonProjectileEntity>of(
                            WaterDragonProjectileEntity::new, MobCategory.MISC)
                    .sized(1.1F, 1.1F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("water_dragon"));

    public static final RegistryObject<EntityType<EnmaStaffProjectileEntity>> ENMA_STAFF =
            ENTITIES.register("enma_staff", () -> EntityType.Builder.<EnmaStaffProjectileEntity>of(
                            EnmaStaffProjectileEntity::new, MobCategory.MISC)
                    .sized(0.7F, 0.7F)
                    .clientTrackingRange(64)
                    .updateInterval(1)
                    .build("enma_staff"));

    public static final RegistryObject<EntityType<AdamantineCageEntity>> ADAMANTINE_CAGE =
            ENTITIES.register("adamantine_cage", () -> EntityType.Builder.<AdamantineCageEntity>of(
                            AdamantineCageEntity::new, MobCategory.MISC)
                    .sized(4.4F, 3.0F)
                    .clientTrackingRange(64)
                    .updateInterval(2)
                    .fireImmune()
                    .build("adamantine_cage"));

    public static final RegistryObject<EntityType<ElectrifiedPuddleEntity>> ELECTRIFIED_PUDDLE =
            ENTITIES.register("electrified_puddle", () -> EntityType.Builder.<ElectrifiedPuddleEntity>of(
                            ElectrifiedPuddleEntity::new, MobCategory.MISC)
                    .sized(8.0F, 0.35F)
                    .clientTrackingRange(64)
                    .updateInterval(4)
                    .fireImmune()
                    .build("electrified_puddle"));
}
