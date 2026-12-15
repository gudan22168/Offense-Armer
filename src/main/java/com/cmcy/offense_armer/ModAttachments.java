package com.cmcy.offense_armer;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * 能力数据挂载点注册。使用 NeoForge 1.21.1 的 DataAttachment 体系。
 */
public class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Offense_armer.MODID);

    // 只存在于被渲染的实体上，离开视野后与实体一同释放。
    public static final Supplier<AttachmentType<Boolean>> SHELL_ACTIVE = ATTACHMENT_TYPES.register(
            "shell_active", () -> AttachmentType.builder(() -> false).build());

    public static final Supplier<AttachmentType<BurstPose>> BURST_POSE = ATTACHMENT_TYPES.register(
            "burst_pose", () -> AttachmentType.builder(BurstPose::new).build());

    public static final Supplier<AttachmentType<NitrogenAbility>> NITROGEN_ABILITY = ATTACHMENT_TYPES.register(
            "nitrogen_ability",
            () -> AttachmentType.builder(NitrogenAbility::new)
                    .serialize(NitrogenAbility.CODEC)
                    .copyOnDeath()
                    .build()
    );
}
