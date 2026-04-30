package com.ragevirus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = RageVirusMod.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class InfectionEvents {

    // ============================================================
    //  CONFIGURATION
    //
    //  All tuneable values live here. Adjust these to change the
    //  feel of the outbreak without touching logic elsewhere.
    //
    //  INFECTION_SPREAD_CHANCE  - Probability per hit that the virus spreads (0.0-1.0)
    //  PATIENT_ZERO_DELAY_TICKS - Ticks after world load before the first infection
    //  RAGE_DETECTION_RANGE     - How far (blocks) Ragers can sense valid targets
    //  TICKS_UNTIL_NEW_STRAIN   - Ticks with zero Ragers before a new outbreak begins
    // ============================================================

    private static final float  INFECTION_SPREAD_CHANCE  = 0.80f;
    private static final int    PATIENT_ZERO_DELAY_TICKS = 20 * 60 * 5;
    private static final double RAGE_DETECTION_RANGE     = 24.0;
    private static final int    TICKS_UNTIL_NEW_STRAIN   = 20 * 60 * 5;
    public static final int TICKS_UNTIL_PLAYER_HUNT = 30;

    // ============================================================
    //  ATTRIBUTE MODIFIER IDs
    //
    //  Each modifier needs a unique ResourceLocation so NeoForge
    //  can find and remove it cleanly when stages change or a mob
    //  is cured. Using the mod namespace prevents conflicts with
    //  other mods or vanilla attribute changes.
    // ============================================================

    private static final ResourceLocation RAGE_SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(RageVirusMod.MOD_ID, "rage_speed");
    private static final ResourceLocation RAGE_DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(RageVirusMod.MOD_ID, "rage_damage");
    private static final ResourceLocation RAGE_KNOCKBACK_ID =
            ResourceLocation.fromNamespaceAndPath(RageVirusMod.MOD_ID, "rage_knockback");

    // ============================================================
    //  BOSS BLOCK BREAKING
    //
    //  The set of natural terrain blocks the Boss Rager is allowed
    //  to break when pathfinding toward the player. Covers stone,
    //  dirt, sand, ores, and foliage — anything a player would
    //  mine through, but never anything a player would build with.
    //
    //  This allows the Boss to carve its way to the surface from
    //  underground rather than being permanently stuck in sealed
    //  cave systems. The trail of broken blocks it leaves behind
    //  is a visible record of its path toward the player.
    // ============================================================

    private static final Set<net.minecraft.world.level.block.Block> BOSS_BREAKABLE_BLOCKS = Set.of(
            Blocks.STONE, Blocks.COBBLESTONE, Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE, Blocks.GRASS_BLOCK, Blocks.DIRT,
            Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.GRAVEL,
            Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE,
            Blocks.RED_SANDSTONE, Blocks.CLAY, Blocks.DIRT_PATH,
            Blocks.PODZOL, Blocks.MYCELIUM, Blocks.MUD,
            Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PACKED_MUD,
            Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE,
            Blocks.TUFF, Blocks.CALCITE, Blocks.DRIPSTONE_BLOCK,
            Blocks.NETHERRACK, Blocks.BASALT, Blocks.BLACKSTONE,
            Blocks.SOUL_SAND, Blocks.SOUL_SOIL,
            Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
            Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE,
            Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
            Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE,
            Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
            Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
            Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
            Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
            Blocks.OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES,
            Blocks.JUNGLE_LEAVES, Blocks.ACACIA_LEAVES, Blocks.DARK_OAK_LEAVES,
            Blocks.MANGROVE_LEAVES, Blocks.CHERRY_LEAVES, Blocks.AZALEA_LEAVES,
            Blocks.FLOWERING_AZALEA_LEAVES,
            Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN,
            Blocks.LARGE_FERN, Blocks.DEAD_BUSH, Blocks.SNOW
    );

    // ============================================================
    //  RUNTIME STATE
    //
    //  Static fields that track the current state of the outbreak
    //  across the entire game session. These are reset by resetOutbreak()
    //  when an admin runs /ragevirus reset.
    //
    //  patientZeroCreated    - Whether the first infection has happened this session
    //  ticksUntilPatientZero - Countdown timer for the initial Patient Zero
    //  ticksWithNoInfection  - How long the world has had zero active Ragers
    //  paused                - Whether spread and progression are frozen
    //  sentWarning25/50      - Whether the 25% and 50% atmosphere messages have fired
    // ============================================================

    private static boolean patientZeroCreated    = false;
    private static int     ticksUntilPatientZero = PATIENT_ZERO_DELAY_TICKS;
    private static int     ticksWithNoInfection  = 0;
    private static boolean paused                = false;
    private static boolean sentWarning25         = false;
    private static boolean sentWarning50         = false;

    // ============================================================
    //  PUBLIC API
    //
    //  Methods called by ModCommands to control the outbreak from
    //  in-game admin commands (/ragevirus pause, reset, cure, etc.)
    // ============================================================

    public static boolean isPaused()           { return paused; }
    public static void    setPaused(boolean v) { paused = v; }

    public static void resetOutbreak() {
        patientZeroCreated    = false;
        ticksUntilPatientZero = PATIENT_ZERO_DELAY_TICKS;
        ticksWithNoInfection  = 0;
        paused                = false;
        sentWarning25         = false;
        sentWarning50         = false;
    }

    public static void clearBuffsPublic(LivingEntity entity) {
        if (entity instanceof Mob mob) clearInfectionModifiers(mob);
    }

    public static void clearCombatMemory(Mob mob) {
        mob.setTarget(null);
        mob.setLastHurtByMob(null);
        mob.setLastHurtMob(null);
    }

    // ============================================================
    //  INFECTION ELIGIBILITY
    //
    //  Controls which mobs can become Ragers. Only naturally hostile
    //  mobs, or mobs that can become hostile, are eligible. Passive
    //  mobs like cows and pigs are always prey — they will be attacked
    //  by Ragers but never join their ranks.
    //
    //  Monster covers all vanilla hostile mobs (zombies, skeletons,
    //  spiders, creepers, etc.) automatically via inheritance, so
    //  only special cases need to be listed individually.
    //
    //  Players are always immune. This is also enforced as a hard
    //  guard inside infectEntity() as a final safety net.
    // ============================================================

    public static boolean canBeInfected(LivingEntity entity) {
        if (entity instanceof Player)       return false;
        if (entity instanceof Monster)      return true;
        if (entity instanceof Wolf)         return true;
        if (entity instanceof PolarBear)    return true;
        if (entity instanceof IronGolem)    return true;
        if (entity instanceof Piglin)       return true;
        if (entity instanceof Bee)          return true;
        if (entity instanceof Dolphin)      return true;
        if (entity instanceof Goat)         return true;
        if (entity instanceof Guardian)     return true;
        if (entity instanceof ElderGuardian) return true;
        return false;
    }

    // ============================================================
    //  EVENT 1: LEVEL TICK
    //
    //  Runs every game tick on the server level. Handles two things:
    //
    //  PATIENT ZERO TIMER: Counts down before the first infection.
    //  Once it fires, the outbreak begins and this block is skipped
    //  for the rest of the session.
    //
    //  EXTINCTION CHECK (every 5 seconds): Counts all infected mobs.
    //  If zero Ragers remain for TICKS_UNTIL_NEW_STRAIN, a new Patient
    //  Zero is chosen automatically. Also fires escalating atmosphere
    //  messages to all players at 25% and 50% infection thresholds.
    // ============================================================

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!level.dimension().equals(ServerLevel.OVERWORLD)) return;

        if (!patientZeroCreated) {
            ticksUntilPatientZero--;
            if (ticksUntilPatientZero <= 0) createPatientZero(level);
            return;
        }

        if (level.getGameTime() % 100 != 0) return;

        int infectedCount = 0;
        int totalMobs     = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob) {
                totalMobs++;
                if (mob.getData(ModAttachments.INFECTION).isInfected()) infectedCount++;
            }
        }

        if (infectedCount == 0) {
            ticksWithNoInfection += 100;
            if (ticksWithNoInfection >= TICKS_UNTIL_NEW_STRAIN) {
                ticksWithNoInfection = 0;
                sentWarning25        = false;
                sentWarning50        = false;
                RageVirusMod.LOGGER.info("[RageVirus] Extinction detected. New strain emerging...");
                createPatientZero(level);
            }
        } else {
            ticksWithNoInfection = 0;

            if (totalMobs > 0) {
                float percent = (infectedCount / (float) totalMobs) * 100f;

                if (!sentWarning25 && percent >= 25f) {
                    sentWarning25 = true;
                    level.players().forEach(p -> p.sendSystemMessage(
                            Component.literal("§8The world feels heavier. Something is spreading.")));
                }
                if (!sentWarning50 && percent >= 50f) {
                    sentWarning50 = true;
                    level.players().forEach(p -> p.sendSystemMessage(
                            Component.literal("§4It's everywhere now. There's no stopping it.")));
                }
            }
        }
    }

    private static void createPatientZero(ServerLevel level) {
        List<LivingEntity> candidates = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob mob
                    && entity.isAlive()
                    && canBeInfected(mob)
                    && !mob.getData(ModAttachments.INFECTION).isInfected()) {
                candidates.add(mob);
            }
        }

        if (candidates.isEmpty()) {
            ticksUntilPatientZero = 40;
            RageVirusMod.LOGGER.warn("[RageVirus] No eligible mobs for Patient Zero. Retrying...");
            return;
        }

        LivingEntity patientZero = candidates.get(level.random.nextInt(candidates.size()));
        patientZero.getData(ModAttachments.INFECTION).setBoss(true);
        infectEntity(patientZero, 1);
        patientZeroCreated = true;

        level.players().forEach(player -> player.sendSystemMessage(Component.literal(
                "§7Something doesn't feel right, but you can't quite tell what it is...")));

        RageVirusMod.LOGGER.info("[RageVirus] *** PATIENT ZERO (BOSS): {} at {} ***",
                patientZero.getType().getDescriptionId(),
                patientZero.blockPosition().toShortString());
    }

    // ============================================================
    //  EVENT 2: ENTITY TICK
    //
    //  Runs every game tick for every living entity. Returns early
    //  for anything that isn't an infected Mob to keep overhead low.
    //
    //  For infected Mobs, this handles (in order):
    //  - Creeper explosion guard (intercepted before anything else)
    //  - Stage progression (checks timers, upgrades stage, applies buffs)
    //  - Boss stage roar (sound and screen effects on stage upgrade)
    //  - Boss permanent regen (reapplied every 3 seconds)
    //  - Rager particles (crimson spores every 10 ticks)
    //  - Proximity screen effects (darkness/nausea for nearby players)
    //  - Target acquisition (once per second via forceRageTarget)
    //  - Player hunting (when no targets found for 30 seconds)
    // ============================================================

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        if (entity.level().isClientSide()) return;
        if (isPaused()) return;
        if (!(entity instanceof Mob mob)) return;

        InfectionData data = entity.getData(ModAttachments.INFECTION);
        if (!data.isInfected()) return;

        data.tick();
        int totalTicks = data.getTicksInfected();

        // Creeper guard runs first to intercept the explosion before any other logic
        if (mob instanceof Creeper creeper) handleInfectedCreeper(creeper);

        // Stage upgrades
        if (data.getStage() < 3 && totalTicks >= InfectionData.TICKS_TO_STAGE_3) {
            data.setStage(3);
            applyStageBuffs(mob, 3, data.isBoss());
            applyRagerName(mob, data.isBoss(), 3);

            if (data.isBoss() && mob.level() instanceof ServerLevel sl) {
                sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 1.0f, 1.2f);
                sl.getPlayers(p -> p.distanceToSqr(mob) < 64 * 64).forEach(p -> {
                    p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, false));
                    p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,  40, 0, false, false));
                });
            }

            RageVirusMod.LOGGER.info("[RageVirus] {} reached STAGE 3{}!",
                    mob.getType().getDescriptionId(),
                    data.isBoss() ? " (BOSS - FULL RAGE)" : " (Full Rage)");

        } else if (data.getStage() < 2 && totalTicks >= InfectionData.TICKS_TO_STAGE_2) {
            data.setStage(2);
            applyStageBuffs(mob, 2, data.isBoss());
            applyRagerName(mob, data.isBoss(), 2);

            if (data.isBoss() && mob.level() instanceof ServerLevel sl) {
                sl.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                        SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0f, 0.9f);
                sl.getPlayers(p -> p.distanceToSqr(mob) < 64 * 64).forEach(p ->
                        p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 40, 0, false, false)));
            }

            RageVirusMod.LOGGER.info("[RageVirus] {} reached STAGE 2{}!",
                    mob.getType().getDescriptionId(),
                    data.isBoss() ? " (BOSS - Deepening Rage)" : " (Deepening Rage)");
        }

        // Boss permanent regen — reapplied every 3 seconds so it never drops off.
        // Amplifier scales with stage: Stage 1 = Regen I, 2 = Regen II, 3 = Regen III.
        if (data.isBoss() && totalTicks % 60 == 0) {
            mob.addEffect(new MobEffectInstance(
                    MobEffects.REGENERATION, 80, data.getStage() - 1, false, false));
        }

        // Visual particles every 10 ticks
        if (totalTicks % 10 == 0 && mob.level() instanceof ServerLevel sl) {
            spawnRagerParticles(sl, mob, data.isBoss(), data.getStage());
        }

        // Proximity screen effects every second
        if (totalTicks % 20 == 0 && mob.level() instanceof ServerLevel sl) {
            applyProximityEffects(sl, mob, data.isBoss(), data.getStage());
        }

        // Target acquisition every second — returns true if a valid target was found.
        // Drives the no-target timer used to decide when to start hunting the player.
        if (totalTicks % 20 == 0) {
            if (forceRageTarget(mob)) {
                data.resetNoTargetTimer();
            } else {
                data.incrementNoTargetTimer();
            }
        }

        // If no target found for TICKS_UNTIL_PLAYER_HUNT, start hunting nearest player.
        // Checked every 5 seconds to reduce cost. forceRageTarget will override this
        // automatically the moment something valid enters detection range.
        if (totalTicks % 100 == 0 &&
                data.getTicksWithNoTarget() >= TICKS_UNTIL_PLAYER_HUNT) {
            huntNearestPlayer(mob);
        }
    }

    // ============================================================
    //  EVENT 3: ENTITY JOIN LEVEL
    //
    //  Fires when an entity is added to the world, including when
    //  a chunk loads from disk. Attribute modifiers added with
    //  addTransientModifier() are NOT saved to disk, so we re-apply
    //  stage buffs here for any Rager that just loaded in from a save.
    // ============================================================

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Mob mob)) return;

        InfectionData data = mob.getData(ModAttachments.INFECTION);
        if (data.isInfected()) applyStageBuffs(mob, data.getStage(), data.isBoss());
    }

    // ============================================================
    //  EVENT 4: LIVING HURT (SPREAD)
    //
    //  Fires when any living entity takes damage. This is where the
    //  virus spreads — if an infected mob hits an eligible uninfected
    //  mob, there is an INFECTION_SPREAD_CHANCE roll to infect the victim.
    //
    //  Players are always immune. Passive mobs are always ineligible.
    //  The try-catch guards against cross-mod compatibility issues where
    //  another mod's entity might behave unexpectedly on getData().
    //
    //  On successful spread, the attacker's target is cleared so it
    //  moves on to find new uninfected prey rather than killing the
    //  mob it just converted.
    // ============================================================

    @SubscribeEvent
    public static void onLivingHurt(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide()) return;
        if (isPaused()) return;
        if (victim instanceof Player) return;
        if (!canBeInfected(victim)) return;

        Entity sourceEntity = event.getSource().getEntity();
        if (!(sourceEntity instanceof LivingEntity attacker)) return;

        InfectionData attackerData = attacker.getData(ModAttachments.INFECTION);
        if (!attackerData.isInfected()) return;

        InfectionData victimData = victim.getData(ModAttachments.INFECTION);
        if (victimData.isInfected()) return;

        if (victim.level().random.nextFloat() < INFECTION_SPREAD_CHANCE) {
            if (!victim.isAlive()) return;
            try {
                infectEntity(victim, 1);
            } catch (Exception e) {
                RageVirusMod.LOGGER.warn("[RageVirus] Could not infect {} - skipping ({})",
                        victim.getType().getDescriptionId(), e.getMessage());
                return;
            }
            if (attacker instanceof Mob attackerMob) attackerMob.setTarget(null);
            RageVirusMod.LOGGER.info("[RageVirus] {} infected {} at {}",
                    attacker.getType().getDescriptionId(),
                    victim.getType().getDescriptionId(),
                    victim.blockPosition().toShortString());
        }
    }

    // ============================================================
    //  EVENT 5: LIVING DEATH (PARTICLES + BOSS SUCCESSION)
    //
    //  Fires when any living entity dies.
    //
    //  ALL Ragers: Emit a crimson spore burst on death as a visual cue
    //  so players can clearly see when a Rager has been killed.
    //
    //  BOSS ONLY: Additional soul fire and explosion particles, plus
    //  a wither death sound to signal the Boss has fallen. Then
    //  succession begins — the Rager infected the longest is promoted
    //  to Boss, inheriting boss buffs and permanent regen. A vague
    //  atmosphere message hints to players that something has changed.
    //
    //  If no other Ragers exist when the Boss dies, the next Patient
    //  Zero chosen by the extinction system will automatically become
    //  the new Boss since createPatientZero() sets the boss flag.
    // ============================================================

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) return;
        if (!(entity.level() instanceof ServerLevel level)) return;

        InfectionData data = entity.getData(ModAttachments.INFECTION);
        if (!data.isInfected()) return;

        // Death particle burst fires for ALL Ragers
        level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                entity.getX(), entity.getY() + (entity.getBbHeight() / 2.0), entity.getZ(),
                30, 0.5, 0.5, 0.5, 0.15);

        // Boss gets a more dramatic death burst
        if (data.isBoss()) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    entity.getX(), entity.getY() + (entity.getBbHeight() / 2.0), entity.getZ(),
                    20, 0.6, 0.6, 0.6, 0.1);
            level.sendParticles(ParticleTypes.EXPLOSION,
                    entity.getX(), entity.getY() + (entity.getBbHeight() / 2.0), entity.getZ(),
                    5, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.0f, 1.2f);
        }

        // Succession only applies when the Boss dies
        if (!data.isBoss()) return;

        RageVirusMod.LOGGER.info("[RageVirus] The Boss Rager has fallen. Succession beginning...");

        Mob successor    = null;
        int highestTicks = 0;

        for (Entity e : level.getAllEntities()) {
            if (!(e instanceof Mob mob) || mob == entity) continue;
            InfectionData mobData = mob.getData(ModAttachments.INFECTION);
            if (!mobData.isInfected()) continue;
            if (mobData.getTicksInfected() > highestTicks) {
                highestTicks = mobData.getTicksInfected();
                successor    = mob;
            }
        }

        if (successor == null) {
            RageVirusMod.LOGGER.info("[RageVirus] No successor found. Next strain will produce a new Boss.");
            return;
        }

        InfectionData successorData = successor.getData(ModAttachments.INFECTION);
        successorData.setBoss(true);
        applyStageBuffs(successor, successorData.getStage(), true);
        applyRagerName(successor, true, successorData.getStage());
        successor.addEffect(new MobEffectInstance(
                MobEffects.REGENERATION, 80, successorData.getStage() - 1, false, false));

        final Mob finalSuccessor = successor;
        level.players().forEach(player -> player.sendSystemMessage(Component.literal(
                "§8Something feels different... like the sickness has found a new will.")));

        RageVirusMod.LOGGER.info("[RageVirus] New Boss Rager: {} (infected for {} ticks)",
                finalSuccessor.getType().getDescriptionId(), highestTicks);
    }

    // ============================================================
    //  CORE: infectEntity
    //
    //  The single entry point for infecting any entity. Called by
    //  spread events, Patient Zero creation, and admin commands.
    //
    //  Hard-guards at the top ensure players and ineligible mobs
    //  can never be infected regardless of how this is called.
    //
    //  On infection: sets data, injects rage AI, applies stage buffs,
    //  sets the Rager name, applies a one-time regen effect to close
    //  the wound from the bite, and plays the sculk spread sound so
    //  nearby players can hear the virus moving through the world.
    // ============================================================

    public static void infectEntity(LivingEntity entity, int startingStage) {
        if (!canBeInfected(entity)) return;

        InfectionData data = entity.getData(ModAttachments.INFECTION);
        data.setInfected(true);
        data.setStage(startingStage);
        data.setTicksInfected(0);

        if (entity instanceof Mob mob) {
            injectRageAI(mob);
            applyStageBuffs(mob, startingStage, data.isBoss());
            applyRagerName(mob, data.isBoss(), startingStage);
        }

        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 80, 0));

        if (entity.level() instanceof ServerLevel sl) {
            sl.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE,
                    0.6f, 0.6f + entity.level().random.nextFloat() * 0.4f);
        }
    }

    // ============================================================
    //  NAMING
    //
    //  Builds and applies a display name for Ragers based on their
    //  mob type, infection stage, and boss status. Names are color-coded:
    //  Stage 1 = green, Stage 2 = yellow, Stage 3 = red.
    //  Boss Ragers get a dark red [Boss] prefix.
    //
    //  Custom names are invisible by default so they don't float above
    //  every mob in vanilla. They are readable by mods like WAILA/Jade
    //  and are useful for testing stage progression and boss status.
    // ============================================================

    public static String buildRagerName(Mob mob, boolean isBoss, int stage) {
        String[] parts  = mob.getType().getDescriptionId().split("\\.");
        String rawName  = parts[parts.length - 1];
        String[] words  = rawName.split("_");
        StringBuilder mobName = new StringBuilder();
        for (String word : words) {
            if (mobName.length() > 0) mobName.append(" ");
            mobName.append(Character.toUpperCase(word.charAt(0)));
            mobName.append(word.substring(1));
        }
        String stageColor = switch (stage) {
            case 1  -> "§a";
            case 2  -> "§e";
            case 3  -> "§c";
            default -> "§f";
        };
        return isBoss
                ? "§4[Boss] §c" + mobName + " Rager"
                : stageColor + mobName + " Rager";
    }

    public static void applyRagerName(Mob mob, boolean isBoss, int stage) {
        mob.setCustomName(Component.literal(buildRagerName(mob, isBoss, stage)));
        mob.setCustomNameVisible(false);
    }

    // ============================================================
    //  AI INJECTION
    //
    //  Called once when a mob is first infected. Modifies its AI
    //  goal selectors directly to produce rage behavior:
    //
    //  - Removes PanicGoal and AvoidEntityGoal so the mob never flees
    //  - Clears all existing targeting goals
    //  - Adds MeleeAttackGoal for non-ranged mobs only. Ranged mobs
    //    (skeletons, strays, pillagers, etc.) implement RangedAttackMob
    //    and keep their existing attack behavior — adding melee on top
    //    would cause them to close in for punching instead of shooting.
    //  - Adds a custom NearestAttackableTargetGoal that ignores line of
    //    sight (wall sensing), targets players unconditionally, and only
    //    targets uninfected eligible mobs (never other Ragers).
    // ============================================================

    private static void injectRageAI(Mob mob) {
        mob.goalSelector.getAvailableGoals().removeIf(wrapped ->
                wrapped.getGoal() instanceof PanicGoal ||
                        wrapped.getGoal() instanceof AvoidEntityGoal);

        mob.targetSelector.getAvailableGoals().removeIf(wrapped -> true);

        if (mob instanceof PathfinderMob pathfinder) {
            if (!(mob instanceof RangedAttackMob)) {
                mob.goalSelector.addGoal(1, new MeleeAttackGoal(pathfinder, 1.3, true));
            }

            mob.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                    pathfinder, LivingEntity.class, 10, false, false,
                    (target, conditions) -> target != mob && isValidTarget(target)
            ) {
                @Override
                protected boolean canAttack(LivingEntity target,
                                            TargetingConditions conditions) {
                    return target.isAlive() && isValidTarget(target);
                }
            });
        }
    }

    // ============================================================
    //  TARGETING
    //
    //  forceRageTarget runs once per second for every Rager and
    //  operates in two tiers:
    //
    //  CLOSE RANGE (8 blocks, through walls): Always overrides the
    //  current target. Gives Ragers the ability to sense prey through
    //  walls when close enough — they will press against shelters
    //  and bunkers hunting for a way in.
    //
    //  FULL RANGE (24 blocks): Only fires if the current target is
    //  missing or no longer valid. Finds the nearest valid target
    //  at full detection range.
    //
    //  Returns true if a valid target was found, false otherwise.
    //  The no-target timer in InfectionData is driven by this return value.
    //
    //  huntNearestPlayer activates after 30 seconds with no valid target.
    //  It paths directly toward the nearest player and — for the Boss only —
    //  breaks any natural terrain blocks in the way so it can reach the
    //  surface from underground. forceRageTarget automatically overrides
    //  the hunt the moment something enters detection range.
    //  If no players exist (e.g. server testing) it does nothing.
    //
    //  isValidTarget defines what counts as a valid attack target:
    //  players are always valid, other mobs must be uninfected and eligible.
    // ============================================================

    private static boolean forceRageTarget(Mob mob) {
        if (!(mob.level() instanceof ServerLevel serverLevel)) return false;

        LivingEntity currentTarget = mob.getTarget();

        LivingEntity closeTarget = serverLevel.getNearestEntity(
                LivingEntity.class,
                TargetingConditions.forCombat().ignoreLineOfSight().range(8.0),
                mob, mob.getX(), mob.getY(), mob.getZ(),
                mob.getBoundingBox().inflate(8.0));

        if (closeTarget != null && closeTarget != mob && isValidTarget(closeTarget)) {
            mob.setTarget(closeTarget);
            return true;
        }

        if (currentTarget != null && currentTarget.isAlive() &&
                isValidTarget(currentTarget)) return true;

        LivingEntity newTarget = serverLevel.getNearestEntity(
                LivingEntity.class,
                TargetingConditions.forCombat().ignoreLineOfSight().range(RAGE_DETECTION_RANGE),
                mob, mob.getX(), mob.getY(), mob.getZ(),
                mob.getBoundingBox().inflate(RAGE_DETECTION_RANGE));

        if (newTarget != null && newTarget != mob && isValidTarget(newTarget)) {
            mob.setTarget(newTarget);
            return true;
        }

        return false;
    }

    private static boolean isValidTarget(LivingEntity entity) {
        if (!entity.isAlive()) return false;
        // Never target other Ragers
        if (entity.getData(ModAttachments.INFECTION).isInfected()) return false;
        // Players and all living mobs are valid targets
        return true;
    }

    private static void huntNearestPlayer(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        Player nearestPlayer = level.getNearestPlayer(mob, 256.0);
        if (nearestPlayer == null) return;

        mob.getNavigation().moveTo(nearestPlayer, 1.0);

        // Boss only: break natural terrain blocks that are blocking the path
        InfectionData data = mob.getData(ModAttachments.INFECTION);
        if (data.isBoss()) bossTryBreakBlocks(mob);

        RageVirusMod.LOGGER.debug("[RageVirus] {} lost all targets, hunting player at {}",
                mob.getType().getDescriptionId(),
                nearestPlayer.blockPosition().toShortString());
    }

    private static void bossTryBreakBlocks(Mob boss) {
        if (!(boss.level() instanceof ServerLevel level)) return;
        if (boss.getNavigation().isDone()) return;

        var path = boss.getNavigation().getPath();
        if (path == null) return;

        int nextIndex = path.getNextNodeIndex();
        if (nextIndex >= path.getNodeCount()) return;

        var nextNode = path.getNode(nextIndex);
        BlockPos nextPos = new BlockPos(nextNode.x, nextNode.y, nextNode.z);

        for (int yOffset = 0; yOffset <= 1; yOffset++) {
            BlockPos checkPos  = nextPos.above(yOffset);
            BlockState state   = level.getBlockState(checkPos);
            if (BOSS_BREAKABLE_BLOCKS.contains(state.getBlock())) {
                level.destroyBlock(checkPos, false);
                RageVirusMod.LOGGER.debug("[RageVirus] Boss broke {} at {}",
                        state.getBlock().getDescriptionId(),
                        checkPos.toShortString());
            }
        }
    }

    // ============================================================
    //  BUFFS
    //
    //  Applies attribute modifiers based on stage and boss status.
    //  Always clears existing modifiers first to prevent stacking
    //  when a mob transitions between stages.
    //
    //  NORMAL RAGERS:
    //    Stage 1: +5% speed
    //    Stage 2: +15% speed, +25% damage
    //    Stage 3: +30% speed, +60% damage, +30% knockback resistance
    //
    //  BOSS RAGER (Patient Zero and any successors):
    //    Stage 1: +50% speed, permanent Regen I
    //    Stage 2: +100% speed, +100% damage, permanent Regen II
    //    Stage 3: +150% speed, +200% damage, +60% knockback res, permanent Regen III
    //
    //  Boss permanent regen is NOT applied here — it is handled by
    //  the tick event (reapplied every 3 seconds) so it never drops off.
    // ============================================================

    public static void applyStageBuffs(Mob mob, int stage, boolean isBoss) {
        clearInfectionModifiers(mob);

        AttributeInstance speed        = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance damage       = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance knockbackRes = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);

        if (isBoss) {
            switch (stage) {
                case 1 -> {
                    if (speed != null) speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 0.50, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                case 2 -> {
                    if (speed != null)  speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 1.00, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (damage != null) damage.addTransientModifier(new AttributeModifier(
                            RAGE_DAMAGE_ID, 1.00, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                case 3 -> {
                    if (speed != null)  speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 1.50, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (damage != null) damage.addTransientModifier(new AttributeModifier(
                            RAGE_DAMAGE_ID, 2.00, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (knockbackRes != null) knockbackRes.addTransientModifier(
                            new AttributeModifier(RAGE_KNOCKBACK_ID, 0.60,
                                    AttributeModifier.Operation.ADD_VALUE));
                }
            }
        } else {
            switch (stage) {
                case 1 -> {
                    if (speed != null) speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 0.05, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                case 2 -> {
                    if (speed != null)  speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (damage != null) damage.addTransientModifier(new AttributeModifier(
                            RAGE_DAMAGE_ID, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                }
                case 3 -> {
                    if (speed != null)  speed.addTransientModifier(new AttributeModifier(
                            RAGE_SPEED_ID, 0.30, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (damage != null) damage.addTransientModifier(new AttributeModifier(
                            RAGE_DAMAGE_ID, 0.60, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                    if (knockbackRes != null) knockbackRes.addTransientModifier(
                            new AttributeModifier(RAGE_KNOCKBACK_ID, 0.30,
                                    AttributeModifier.Operation.ADD_VALUE));
                }
            }
        }
    }

    private static void clearInfectionModifiers(Mob mob) {
        AttributeInstance speed        = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeInstance damage       = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance knockbackRes = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (speed != null)        speed.removeModifier(RAGE_SPEED_ID);
        if (damage != null)       damage.removeModifier(RAGE_DAMAGE_ID);
        if (knockbackRes != null) knockbackRes.removeModifier(RAGE_KNOCKBACK_ID);
    }

    // ============================================================
    //  CREEPER GUARD
    //
    //  Infected creepers still chase targets and start their ignition
    //  animation normally. This method checks the creeper's swell
    //  state each tick and aborts the explosion if:
    //
    //  - No valid uninfected targets are within blast radius, OR
    //  - Other Ragers are within blast radius (would kill allies)
    //
    //  setSwellDir(-1) tells the creeper to unswell and reset, after
    //  which it resumes chasing and tries again when it finds a
    //  cleaner position with no allies in the blast zone.
    //
    //  If both a Rager and a valid target are within blast range at
    //  the same time, the explosion proceeds — the kill takes priority
    //  over protecting allies.
    // ============================================================

    private static void handleInfectedCreeper(Creeper creeper) {
        if (creeper.getSwellDir() != 1) return;

        List<LivingEntity> nearby = creeper.level().getEntitiesOfClass(
                LivingEntity.class,
                creeper.getBoundingBox().inflate(4.5),
                e -> e != creeper && e.isAlive());

        boolean uninfectedNearby = false;
        boolean ragerNearby      = false;

        for (LivingEntity entity : nearby) {
            if (entity instanceof Player) { uninfectedNearby = true; break; }
            InfectionData nearbyData = entity.getData(ModAttachments.INFECTION);
            if (nearbyData.isInfected())    ragerNearby      = true;
            else if (canBeInfected(entity)) uninfectedNearby = true;
        }

        if (!uninfectedNearby || ragerNearby) {
            creeper.setSwellDir(-1);
            RageVirusMod.LOGGER.debug(
                    "[RageVirus] Infected creeper held explosion (uninfected: {}, ragers: {})",
                    uninfectedNearby, ragerNearby);
        }
    }

    // ============================================================
    //  VISUAL AND AUDIO EFFECTS
    //
    //  spawnRagerParticles: Emits particles every 10 ticks to make
    //  Ragers visually distinct without any custom models or textures.
    //    - All Ragers: crimson spores (red, drifting, biological feel)
    //    - Stage 2+: dripping obsidian tears (something deeply wrong)
    //    - Boss: soul fire flames (visually distinct from regular Ragers)
    //
    //  applyProximityEffects: Applies screen effects to nearby players.
    //    - Stage 3 non-boss: subtle darkness within 16 blocks
    //    - Boss: darkness and nausea within 24 blocks, plus a looping
    //      warden heartbeat sound every 3 seconds to telegraph its
    //      presence before it comes into view
    // ============================================================

    private static void spawnRagerParticles(ServerLevel level, Mob mob,
                                            boolean isBoss, int stage) {
        double x = mob.getX();
        double y = mob.getY() + (mob.getBbHeight() / 2.0);
        double z = mob.getZ();

        level.sendParticles(ParticleTypes.CRIMSON_SPORE,
                x, y, z, stage, 0.3, 0.4, 0.3, 0.02);

        if (stage >= 2) {
            level.sendParticles(ParticleTypes.DRIPPING_OBSIDIAN_TEAR,
                    x, y + mob.getBbHeight(), z, 1, 0.2, 0.1, 0.2, 0.01);
        }

        if (isBoss) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    x, y + 0.3, z, 1, 0.25, 0.35, 0.25, 0.01);
        }
    }

    private static void applyProximityEffects(ServerLevel level, Mob mob,
                                              boolean isBoss, int stage) {
        if (stage < 3 && !isBoss) return;

        double warningRange = isBoss ? 16.0 : 10.0;

        level.getPlayers(player ->
                player.distanceToSqr(mob) < warningRange * warningRange
        ).forEach(player -> {
            if (isBoss) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS,  30, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20, 0, false, false));
            } else {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS,  20, 0, false, false));
            }
        });

        if (isBoss && mob.level().getGameTime() % 60 == 0) {
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(),
                    SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE,
                    0.8f, 0.9f + level.random.nextFloat() * 0.2f);
        }
    }
}