package com.nef.notenoughfakepixel.features.skyblock.dungeons;

import com.nef.notenoughfakepixel.config.ClientConfig;
import com.nef.notenoughfakepixel.env.registers.RegisterInstance;
import com.nef.notenoughfakepixel.serverdata.SkyblockData;
import com.nef.notenoughfakepixel.utils.EntityGlow;
import com.nef.notenoughfakepixel.utils.SkullTextures;
import com.nef.notenoughfakepixel.utils.WorldBoxRenderer;
import com.nef.notenoughfakepixel.variables.DungeonFloor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public final class LividFinder implements ClientModInitializer {
    private static final BlockPos ROOF_WOOL = new BlockPos(45, 108, 52);
    private static final Box ARENA = new Box(24, 65, 29, 67, 110, 72);
    private static final String NPC_NAME = "\uE000";
    private static final Pattern BOSS_LABEL = Pattern.compile(
            "﴾?\\s*([A-Z][a-z]+) Livid(?:\\s+([0-9][0-9,.]*)(?:[kKmMbBtTqQ])?(?:/[0-9,.]+[kKmMbBtTqQ]?)?\\s*[❤♥])?\\s*﴿?");
    private static final Variant[] VARIANTS = Variant.values();

    @RegisterInstance
    public static final LividFinder INSTANCE = new LividFinder();

    private final Map<String, Variant> skins = new HashMap<>();
    private final WorldBoxRenderer lines = new WorldBoxRenderer();
    private OtherClientPlayerEntity boss;
    private ArmorStandEntity label;
    private Variant variant;

    private LividFinder() {}

    @Override
    public void onInitializeClient() {
        EntityGlow.register(this::glowColor);
        ClientTickEvents.END_CLIENT_TICK.register(this::update);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> {
            clearTarget();
            skins.clear();
        });
        WorldRenderEvents.LAST.register(this::renderTracer);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> lines.close());
    }

    private void update(MinecraftClient client) {
        clearTarget();
        if (client.world == null || client.player == null || !enabled()) return;

        variant = roofVariant(client.world.getBlockState(ROOF_WOOL).getBlock());
        if (variant == null) return;

        label = client.world.getEntitiesByClass(ArmorStandEntity.class, ARENA,
                        stand -> stand.isAlive() && labelVariant(stand.getCustomName()) == variant)
                .stream().findFirst().orElse(null);
        var candidates = client.world.getEntitiesByClass(OtherClientPlayerEntity.class, ARENA,
                npc -> npc.isAlive() && !npc.isInvisible() && NPC_NAME.equals(npc.getGameProfile().getName()));
        OtherClientPlayerEntity nearby = null;
        boolean ambiguous = false;
        for (OtherClientPlayerEntity candidate : candidates) {
            Variant skin = skinVariant(candidate);
            if (skin == variant) {
                boss = candidate;
                return;
            }
            // The packet NPC and its armor-stand nameplate move together.
            if (skin == null && label != null && candidate.getMainHandStack().isOf(Items.DIAMOND_SWORD)
                    && isBelowLabel(candidate, label)) {
                ambiguous |= nearby != null;
                nearby = candidate;
            }
        }
        if (!ambiguous) boss = nearby;
    }

    private Variant skinVariant(OtherClientPlayerEntity npc) {
        for (var property : npc.getGameProfile().getProperties().get("textures")) {
            String value = property.value();
            if (!skins.containsKey(value)) skins.put(value, textureVariant(SkullTextures.skinUrl(value)));
            Variant match = skins.get(value);
            if (match != null) return match;
        }
        return null;
    }

    private static boolean isBelowLabel(OtherClientPlayerEntity npc, ArmorStandEntity stand) {
        double height = stand.getY() - npc.getY();
        return height >= 1.2 && height <= 3.0
                && stand.getPos().subtract(npc.getPos()).horizontalLengthSquared() <= 0.75 * 0.75;
    }

    private Integer glowColor(Entity entity) {
        return entity == boss && target(boss) && enabled() ? variant.color : null;
    }

    public boolean hidesDecoyLabel(Entity entity) {
        if (!(entity instanceof ArmorStandEntity stand) || !stand.isInvisible() || !enabled()
                || !ARENA.contains(stand.getPos()) || (!target(boss) && !target(label))) return false;

        Variant decoy = labelVariant(stand.getCustomName());
        return decoy != null && decoy != variant;
    }

    private void renderTracer(WorldRenderContext context) {
        if (!enabled() || ClientConfig.configuration().dungeons.general.dungeonsLividFinderRender != 0) return;
        Entity entity = target(boss) ? boss : target(label) ? label : null;
        if (entity == null || entity.getWorld() != context.world()) return;

        float delta = context.tickCounter().getTickDelta(false);
        Vec3d end = entity.getLerpedPos(delta);
        if (entity == boss) end = end.add(0, boss.getHeight() * 0.5, 0);
        var camera = context.camera();
        Vec3d start = camera.getPos().add(Vec3d.fromPolar(camera.getPitch(), camera.getYaw()).multiply(0.25));
        if (start.squaredDistanceTo(end) > 0.01) {
            lines.drawPath(context, List.of(start, end), 0xFF000000 | variant.color, true);
        }
    }

    private void clearTarget() {
        boss = null;
        label = null;
        variant = null;
    }

    private static boolean target(Entity entity) {
        return entity != null && entity.isAlive();
    }

    private static boolean enabled() {
        DungeonFloor floor = SkyblockData.currentFloor();
        return (floor == DungeonFloor.F5 || floor == DungeonFloor.M5) && DungeonContext.active()
                && ClientConfig.configuration().dungeons.general.dungeonsLividFinder;
    }

    private static Variant roofVariant(Block block) {
        // Fakepixel's roof color conversion sends magenta for the Purple clone.
        if (block == Blocks.MAGENTA_WOOL) return Variant.PURPLE;
        for (Variant candidate : VARIANTS) {
            if (block == candidate.wool) return candidate;
        }
        return null;
    }

    private static Variant labelVariant(Text name) {
        if (name == null) return null;
        var match = BOSS_LABEL.matcher(Formatting.strip(name.getString()).strip());
        if (!match.matches() || (match.group(2) != null && match.group(2).matches("0+(?:\\.0+)?"))) return null;

        for (Variant candidate : VARIANTS) {
            if (candidate.name().equalsIgnoreCase(match.group(1))) return candidate;
        }
        return null;
    }

    private static Variant textureVariant(String url) {
        for (Variant candidate : VARIANTS) {
            if (SkullTextures.matches(url, candidate.skinAddress)) return candidate;
        }
        return null;
    }

    private enum Variant {
        VENDETTA(Blocks.WHITE_WOOL, Formatting.WHITE, "fa04c8c887e398d3320d395057c87b1e02b795b10bbb38f7e2a8cfbfc078a168"),
        CROSSED(Blocks.PINK_WOOL, Formatting.LIGHT_PURPLE, "7f1abfd071751115fa1000c9d76d10973ff32773146cd1406864baaf37816e9a"),
        HOCKEY(Blocks.RED_WOOL, Formatting.RED, "a116dbabd76957a500db8f346470d796473f24557f7f9d3f4e2ac3f7c8439ea3"),
        DOCTOR(Blocks.LIGHT_GRAY_WOOL, Formatting.GRAY, "448e43f842f316651e51a5797caa32bfa9de81a8c2384bd6c0d1c47c44803c91"),
        FROG(Blocks.GREEN_WOOL, Formatting.DARK_GREEN, "9bff4d659d985e51f421955ac87704a9b6122cb6a169d9b048cdd6ab1e1b0b57"),
        SMILE(Blocks.LIME_WOOL, Formatting.GREEN, "4c3c02488e63b5e67584aa9776d5ea56baa6965a733a68f700ca8b088911a2b7"),
        SCREAM(Blocks.BLUE_WOOL, Formatting.BLUE, "6108854394c80fed418958287de581209fd69fff3e63cb3c881c34bfa818c9e"),
        PURPLE(Blocks.PURPLE_WOOL, Formatting.DARK_PURPLE, "8920d8ca2fcc30fc1793f7b47ebc8fa4a5c1abb6c1b0cb7d01e07a17352a4922"),
        ARCADE(Blocks.YELLOW_WOOL, Formatting.YELLOW, "31cc6408e5a268e6ceb2f8b9afb6eefd4a94b7eb47883826bd6c354fc3dca973");

        private final Block wool;
        private final int color;
        private final String skinAddress;

        Variant(Block wool, Formatting color, String skinTexture) {
            this.wool = wool;
            this.color = color.getColorValue();
            skinAddress = "textures.minecraft.net/texture/" + skinTexture;
        }
    }
}
