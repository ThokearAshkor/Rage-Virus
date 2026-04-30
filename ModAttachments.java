package com.ragevirus;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * ============================================================
 *  ModAttachments.java - Data Attachment Registration
 * ============================================================
 *
 * NeoForge's "Attachment" system lets us add custom data to any
 * existing game object (entities, chunks, levels) without touching
 * or subclassing those objects.
 *
 * Think of attachments like a sticky note you put on every entity
 * in the game. Most sticky notes say "not infected". When Patient
 * Zero is chosen, their sticky note gets updated to "infected, stage 1".
 *
 * This class registers our one attachment: INFECTION.
 */
public class ModAttachments {

    /**
     * A DeferredRegister holds our attachment types until NeoForge
     * is ready to register them. We pass this to NeoForge in
     * RageVirusMod's constructor via register(modEventBus).
     */
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, RageVirusMod.MOD_ID);

    /**
     * The INFECTION attachment.
     *
     * This gets attached to every LivingEntity in the game.
     * - InfectionData::new  →  Creates a default (uninfected) state for new entities
     * - InfectionData.CODEC →  Enables saving/loading data to disk (chunk persistence)
     *
     * To USE this attachment on an entity:
     *   InfectionData data = entity.getData(ModAttachments.INFECTION);
     *   data.setInfected(true);
     *   // No need to call setData() - data is mutable and changes are reflected automatically
     */
    public static final Supplier<AttachmentType<InfectionData>> INFECTION =
            ATTACHMENT_TYPES.register("infection", () ->
                    AttachmentType.builder(InfectionData::new)
                            .serialize(InfectionData.CODEC)
                            .build()
            );
}
