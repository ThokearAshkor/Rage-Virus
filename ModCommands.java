package com.ragevirus;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = RageVirusMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class ModCommands {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(
                Commands.literal("ragevirus")

                        // ------------------------------------------------
                        //  /ragevirus help
                        //  Available to all players
                        // ------------------------------------------------
                        .then(Commands.literal("help")
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    source.sendSuccess(() -> Component.literal(
                                            "§6=== Rage Virus Commands ===\n" +
                                                    "§e/ragevirus help §7- Show this message\n" +
                                                    "§c[Admin] §e/ragevirus spawnboss §7- Create or promote a Boss Rager\n" +
                                                    "§c[Admin] §e/ragevirus advance §7- Advance nearest Rager to next stage\n" +
                                                    "§e/ragevirus status §7- Show current infection status\n" +
                                                    "§c[Admin] §e/ragevirus infect §7- Infect nearest mob (Stage 1)\n" +
                                                    "§c[Admin] §e/ragevirus infect <1-3> §7- Infect nearest mob at stage\n" +
                                                    "§c[Admin] §e/ragevirus fullrage §7- Infect nearest mob at Stage 3\n" +
                                                    "§c[Admin] §e/ragevirus cure §7- Cure the nearest infected mob\n" +
                                                    "§c[Admin] §e/ragevirus reset §7- Clear all infection and restart outbreak\n" +
                                                    "§c[Admin] §e/ragevirus pause §7- Freeze infection progression\n" +
                                                    "§c[Admin] §e/ragevirus resume §7- Resume infection progression"
                                    ), false);
                                    return 1;
                                })
                        )

                        // ------------------------------------------------
                        //  /ragevirus status
                        //  Available to all players - useful for everyone
                        //  to know how bad the outbreak is
                        // ------------------------------------------------
                        .then(Commands.literal("status")
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    if (!(source.getLevel() instanceof ServerLevel level)) return 0;

                                    // Count infected mobs and break them down by stage
                                    int total = 0, stage1 = 0, stage2 = 0, stage3 = 0, totalMobs = 0, bossAlive = 0;

                                    for (Entity entity : level.getAllEntities()) {
                                        if (entity instanceof Mob mob) {
                                            totalMobs++;
                                            InfectionData data = mob.getData(ModAttachments.INFECTION);
                                            if (data.isInfected()) {
                                                total++;
                                                switch (data.getStage()) {
                                                    case 1 -> stage1++;
                                                    case 2 -> stage2++;
                                                    case 3 -> stage3++;
                                                }
                                            }
                                            if (data.isBoss()) bossAlive++;
                                        }
                                    }

                                    // Calculate infection percentage of loaded mobs
                                    String percentage = totalMobs > 0
                                            ? String.format("%.1f%%", (total / (float) totalMobs) * 100)
                                            : "0%";

                                    // Build the status color - green is safe, yellow is concerning,
                                    // red is serious, dark red is critical
                                    String statusColor;
                                    String statusLabel;
                                    if (total == 0) {
                                        statusColor = "§a"; statusLabel = "CLEAN";
                                    } else if (stage3 == 0 && total < 5) {
                                        statusColor = "§e"; statusLabel = "EARLY OUTBREAK";
                                    } else if (stage3 < 3) {
                                        statusColor = "§6"; statusLabel = "SPREADING";
                                    } else {
                                        statusColor = "§c"; statusLabel = "CRITICAL";
                                    }

                                    String pausedNote = InfectionEvents.isPaused() ? " §7[PAUSED]" : "";

                                    final int finalTotal = total;
                                    final int finalTotalMobs = totalMobs;
                                    final int finalStage1 = stage1;
                                    final int finalStage2 = stage2;
                                    final int finalStage3 = stage3;
                                    final int finalBossAlive = bossAlive;

                                    source.sendSuccess(() -> Component.literal(
                                            "§6=== Rage Virus Status ===\n" +
                                                    "Outbreak: " + statusColor + statusLabel + pausedNote + "\n" +
                                                    "§7Infected: §f" + finalTotal + " §7of §f" + finalTotalMobs +
                                                    " §7loaded mobs §8(" + percentage + ")\n" +
                                                    "§7Boss: " + (finalBossAlive > 0 ? "§cALIVE" : "§aDEAD") + "\n" +
                                                    "§7Stage 1: §a" + finalStage1 +
                                                    " §7| Stage 2: §e" + finalStage2 +
                                                    " §7| Stage 3: §c" + finalStage3
                                    ), false);
                                    return 1;
                                })
                        )

                        // ------------------------------------------------
                        //  /ragevirus infect [stage]
                        //  Requires operator level 2
                        //  Optional stage argument - defaults to 1
                        // ------------------------------------------------
                        .then(Commands.literal("infect")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> infectNearest(context.getSource(), 1))
                                .then(Commands.argument("stage", IntegerArgumentType.integer(1, 3))
                                        .executes(context -> infectNearest(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "stage")
                                        ))
                                )
                        )

                        // ------------------------------------------------
                        //  /ragevirus fullrage
                        //  Shorthand for /ragevirus infect 3
                        //  Requires operator level 2
                        // ------------------------------------------------
                        .then(Commands.literal("fullrage")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> infectNearest(context.getSource(), 3))
                        )

                        // ------------------------------------------------
                        //  /ragevirus cure
                        //  Cures the nearest infected mob
                        //  Requires operator level 2
                        // ------------------------------------------------
                        .then(Commands.literal("cure")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    if (!(source.getLevel() instanceof ServerLevel level)) return 0;

                                    Player player = source.getPlayer();
                                    if (player == null) return 0;

                                    // Find the nearest INFECTED mob specifically
                                    Mob nearestInfected = null;
                                    double closestDist = Double.MAX_VALUE;

                                    for (Entity entity : level.getAllEntities()) {
                                        if (!(entity instanceof Mob mob)) continue;
                                        if (!mob.getData(ModAttachments.INFECTION).isInfected()) continue;
                                        double dist = mob.distanceToSqr(player);
                                        if (dist < closestDist) {
                                            closestDist = dist;
                                            nearestInfected = mob;
                                        }
                                    }

                                    if (nearestInfected == null) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] No infected mobs found nearby."
                                        ));
                                        return 0;
                                    }

                                    // Clear the infection data
                                    InfectionData data = nearestInfected.getData(ModAttachments.INFECTION);
                                    data.setInfected(false);
                                    data.setStage(0);
                                    data.setTicksInfected(0);

                                    // Clear the stat buffs and reset targeting
                                    nearestInfected.setCustomName(null);
                                    nearestInfected.setCustomNameVisible(false);
                                    InfectionEvents.clearBuffsPublic(nearestInfected);
                                    InfectionEvents.clearCombatMemory(nearestInfected);

                                    String mobName = nearestInfected.getType().getDescriptionId();

                                    source.sendSuccess(() -> Component.literal(
                                            "§a[RageVirus] Cured: " + mobName
                                    ), true);
                                    RageVirusMod.LOGGER.info("[RageVirus] Admin cured {}", mobName);
                                    return 1;
                                })
                        )

                        // ------------------------------------------------
                        //  /ragevirus reset
                        //  Clears ALL infection globally and restarts
                        //  the Patient Zero timer from scratch
                        //  Requires operator level 2
                        // ------------------------------------------------
                        .then(Commands.literal("reset")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    if (!(source.getLevel() instanceof ServerLevel level)) return 0;

                                    int curedCount = 0;

                                    for (Entity entity : level.getAllEntities()) {
                                        if (!(entity instanceof Mob mob)) continue;
                                        InfectionData data = mob.getData(ModAttachments.INFECTION);
                                        if (!data.isInfected()) continue;

                                        data.setInfected(false);
                                        data.setStage(0);
                                        data.setTicksInfected(0);
                                        mob.setCustomName(null);
                                        mob.setCustomNameVisible(false);
                                        InfectionEvents.clearBuffsPublic(mob);
                                        InfectionEvents.clearCombatMemory(mob);
                                        curedCount++;
                                    }

                                    // Reset the static state in InfectionEvents so a
                                    // new Patient Zero will be chosen after the delay
                                    InfectionEvents.resetOutbreak();

                                    int finalCuredCount = curedCount;
                                    source.sendSuccess(() -> Component.literal(
                                            "§a[RageVirus] Outbreak reset. Cured " + finalCuredCount +
                                                    " mobs. New outbreak will begin in ~5 minutes."
                                    ), true);

                                    // Notify all players
                                    level.players().forEach(p ->
                                            p.sendSystemMessage(Component.literal(
                                                    "§7The air feels cleaner now... but for how long?"
                                            ))
                                    );

                                    RageVirusMod.LOGGER.info("[RageVirus] Outbreak reset by admin. {} mobs cured.", finalCuredCount);
                                    return 1;
                                })
                        )

                        // ------------------------------------------------
                        //  /ragevirus pause
                        //  Freezes infection progression and spread
                        //  Existing infection stays, nothing new happens
                        //  Requires operator level 2
                        // ------------------------------------------------
                        .then(Commands.literal("pause")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();

                                    if (InfectionEvents.isPaused()) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] Infection is already paused. Use /ragevirus resume."
                                        ));
                                        return 0;
                                    }

                                    InfectionEvents.setPaused(true);
                                    source.sendSuccess(() -> Component.literal(
                                            "§e[RageVirus] Infection progression PAUSED. " +
                                                    "Existing infected mobs remain but won't progress or spread."
                                    ), true);
                                    RageVirusMod.LOGGER.info("[RageVirus] Infection paused by admin.");
                                    return 1;
                                })
                        )

                        // ------------------------------------------------
                        //  /ragevirus resume
                        //  Resumes a paused outbreak
                        //  Requires operator level 2
                        // ------------------------------------------------
                        .then(Commands.literal("resume")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();

                                    if (!InfectionEvents.isPaused()) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] Infection is not paused."
                                        ));
                                        return 0;
                                    }

                                    InfectionEvents.setPaused(false);
                                    source.sendSuccess(() -> Component.literal(
                                            "§c[RageVirus] Infection progression RESUMED."
                                    ), true);
                                    RageVirusMod.LOGGER.info("[RageVirus] Infection resumed by admin.");
                                    return 1;
                                })
                        )
                        // ------------------------------------------------
//  /ragevirus spawnboss
//  Promotes the oldest Rager to boss, or infects
//  the nearest eligible mob as boss if none exist.
//  Requires operator level 2
// ------------------------------------------------
                        .then(Commands.literal("spawnboss")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    if (!(source.getLevel() instanceof ServerLevel level)) return 0;

                                    // Check if a boss already exists
                                    for (Entity entity : level.getAllEntities()) {
                                        if (!(entity instanceof Mob mob)) continue;
                                        InfectionData data = mob.getData(ModAttachments.INFECTION);
                                        if (data.isInfected() && data.isBoss()) {
                                            source.sendFailure(Component.literal(
                                                    "[RageVirus] A Boss Rager already exists: " +
                                                            mob.getType().getDescriptionId() +
                                                            " at " + mob.blockPosition().toShortString()
                                            ));
                                            return 0;
                                        }
                                    }

                                    // Find the oldest existing Rager to promote
                                    Mob oldest = null;
                                    int highestTicks = 0;
                                    for (Entity entity : level.getAllEntities()) {
                                        if (!(entity instanceof Mob mob)) continue;
                                        InfectionData data = mob.getData(ModAttachments.INFECTION);
                                        if (data.isInfected() && data.getTicksInfected() > highestTicks) {
                                            highestTicks = data.getTicksInfected();
                                            oldest = mob;
                                        }
                                    }

                                    if (oldest != null) {
                                        // Promote the oldest Rager
                                        InfectionData data = oldest.getData(ModAttachments.INFECTION);
                                        data.setBoss(true);
                                        InfectionEvents.applyStageBuffs(oldest, data.getStage(), true);
                                        InfectionEvents.applyRagerName(oldest, true, data.getStage());
                                        oldest.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                                net.minecraft.world.effect.MobEffects.REGENERATION,
                                                80, data.getStage() - 1, false, false));

                                        String mobName = oldest.getType().getDescriptionId();
                                        source.sendSuccess(() -> Component.literal(
                                                "§c[RageVirus] Promoted existing Rager to Boss: " + mobName
                                        ), true);
                                        return 1;
                                    }

                                    // No Ragers exist - infect nearest eligible mob as boss
                                    Player player = source.getPlayer();
                                    if (player == null) return 0;

                                    LivingEntity nearest = level.getNearestEntity(
                                            LivingEntity.class,
                                            net.minecraft.world.entity.ai.targeting.TargetingConditions
                                                    .forNonCombat().range(32),
                                            player, player.getX(), player.getY(), player.getZ(),
                                            player.getBoundingBox().inflate(32)
                                    );

                                    if (nearest == null || nearest == player ||
                                            !InfectionEvents.canBeInfected(nearest)) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] No eligible mob found within 32 blocks."
                                        ));
                                        return 0;
                                    }

                                    // Set boss flag before infecting so buffs apply correctly
                                    nearest.getData(ModAttachments.INFECTION).setBoss(true);
                                    InfectionEvents.infectEntity(nearest, 1);

                                    String mobName = nearest.getType().getDescriptionId();
                                    source.sendSuccess(() -> Component.literal(
                                            "§c[RageVirus] Created new Boss Rager: " + mobName
                                    ), true);
                                    return 1;
                                })
                        )

// ------------------------------------------------
//  /ragevirus advance
//  Advances the nearest infected mob to the next stage.
//  Requires operator level 2
// ------------------------------------------------
                        .then(Commands.literal("advance")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    if (!(source.getLevel() instanceof ServerLevel level)) return 0;

                                    Player player = source.getPlayer();
                                    if (player == null) return 0;

                                    // Find nearest infected mob
                                    Mob nearestInfected = null;
                                    double closestDist = Double.MAX_VALUE;

                                    for (Entity entity : level.getAllEntities()) {
                                        if (!(entity instanceof Mob mob)) continue;
                                        if (!mob.getData(ModAttachments.INFECTION).isInfected()) continue;
                                        double dist = mob.distanceToSqr(player);
                                        if (dist < closestDist) {
                                            closestDist = dist;
                                            nearestInfected = mob;
                                        }
                                    }

                                    if (nearestInfected == null) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] No infected mobs found."
                                        ));
                                        return 0;
                                    }

                                    InfectionData data = nearestInfected.getData(ModAttachments.INFECTION);
                                    int currentStage = data.getStage();

                                    if (currentStage >= 3) {
                                        source.sendFailure(Component.literal(
                                                "[RageVirus] That Rager is already at Stage 3 (maximum)."
                                        ));
                                        return 0;
                                    }

                                    int newStage = currentStage + 1;
                                    data.setStage(newStage);
                                    // Set ticks to match the new stage so it doesn't immediately re-trigger
                                    data.setTicksInfected(newStage >= 3
                                            ? InfectionData.TICKS_TO_STAGE_3
                                            : InfectionData.TICKS_TO_STAGE_2);

                                    InfectionEvents.applyStageBuffs(nearestInfected, newStage, data.isBoss());
                                    InfectionEvents.applyRagerName(nearestInfected, data.isBoss(), newStage);

                                    String mobName = nearestInfected.getType().getDescriptionId();
                                    String bossNote = data.isBoss() ? " §4[BOSS]" : "";
                                    source.sendSuccess(() -> Component.literal(
                                            "§e[RageVirus] Advanced " + mobName + " to Stage " + newStage + bossNote
                                    ), true);

                                    RageVirusMod.LOGGER.info("[RageVirus] Admin advanced {} to stage {}",
                                            mobName, newStage);
                                    return 1;
                                })
                        )
        );
    }

    // ------------------------------------------------
    //  Shared helper - infects nearest mob at a given stage
    //  Used by both /infect and /fullrage
    // ------------------------------------------------
    private static int infectNearest(CommandSourceStack source, int stage) {
        if (!(source.getLevel() instanceof ServerLevel level)) return 0;

        Player player = source.getPlayer();
        if (player == null) return 0;

        LivingEntity nearest = level.getNearestEntity(
                LivingEntity.class,
                TargetingConditions.forNonCombat().range(32),
                player,
                player.getX(), player.getY(), player.getZ(),
                player.getBoundingBox().inflate(32)
        );

        if (nearest == null || nearest == player) {
            source.sendFailure(Component.literal(
                    "[RageVirus] No mob found within 32 blocks."
            ));
            return 0;
        }

        if (nearest.getData(ModAttachments.INFECTION).isInfected()) {
            source.sendFailure(Component.literal(
                    "[RageVirus] That mob is already infected."
            ));
            return 0;
        }

        InfectionEvents.infectEntity(nearest, stage);
        String mobName = nearest.getType().getDescriptionId();
        source.sendSuccess(() -> Component.literal(
                "§c[RageVirus] Infected: " + mobName + " (Stage " + stage + ")"
        ), false);
        return 1;
    }
}
