package org.example.aeroworld.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.example.aeroworld.AeroWorld;
import org.example.aeroworld.event.ProximityTriggerHandler;
import org.example.aeroworld.worldgen.AeroWorldChunkGenerator;
import org.example.aeroworld.worldgen.column.AeroColumnModel;
import org.example.aeroworld.worldgen.cache.BodyType;
import org.example.aeroworld.worldgen.cache.IslandData;
import org.example.aeroworld.worldgen.layer.HighIslandGenerator;
import org.example.aeroworld.worldgen.layer.LowerIslandGenerator;
import org.example.aeroworld.worldgen.layer.UpperIslandGenerator;
import org.example.aeroworld.worldgen.noise.IslandPlacer;
import org.example.aeroworld.worldgen.cache.ChunkKey;
import org.example.aeroworld.worldgen.feature.vault.Layer2VaultTrialPlacer;
import org.example.aeroworld.worldgen.feature.vault.VaultTrialSpawnTier;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.SharedSuggestionProvider;

import java.util.Locale;
import java.util.Set;

public final class AeroWorldCommands {

    private AeroWorldCommands() {}

    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("aeroworld")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("forcePlacePending")
                        .executes(AeroWorldCommands::runForcePlacePending))
                .then(Commands.literal("findIsland4")
                        .executes(AeroWorldCommands::runFindIsland4))
                .then(Commands.literal("findIsland2")
                        .executes(ctx -> runFindLowerIsland(ctx, 2))
                        .then(Commands.argument("islandType", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        new String[]{"normal", "archipelago_centre", "satellite"}, builder))
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                new String[]{"POOR", "MEDIUM", "RICH"}, builder))
                                        .executes(AeroWorldCommands::runFindLowerIslandTyped))))
                .then(Commands.literal("findIsland3")
                        .executes(AeroWorldCommands::runFindHighIsland)
                        .then(Commands.literal("meteorite")
                                .executes(ctx -> runFindHighIslandByType(ctx, false)))
                        .then(Commands.literal("planet")
                                .executes(ctx -> runFindHighIslandByType(ctx, true))))
                .then(Commands.literal("validateSeedGen")
                        .executes(ctx -> org.example.aeroworld.worldgen.dh.AeroSeedGenValidation.runValidation(ctx, 1000))
                        .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 100000))
                                .executes(ctx -> org.example.aeroworld.worldgen.dh.AeroSeedGenValidation.runValidation(
                                        ctx, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "count")))))
                .then(Commands.literal("DHopt")
                        .then(Commands.literal("enable")
                                .executes(ctx -> runDhOpt(ctx, true)))
                        .then(Commands.literal("disable")
                                .executes(ctx -> runDhOpt(ctx, false))))
                .then(Commands.literal("genopt")
                        .then(Commands.literal("on").executes(ctx -> runGenOpt(ctx, true, false, 0))
                                .then(Commands.argument("minutes", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 720))
                                        .executes(ctx -> runGenOpt(ctx, true, false, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "minutes"))))
                                .then(Commands.literal("lite").executes(ctx -> runGenOpt(ctx, true, true, 0))
                                        .then(Commands.argument("minutes", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 720))
                                                .executes(ctx -> runGenOpt(ctx, true, true, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "minutes"))))))
                        .then(Commands.literal("off").executes(ctx -> runGenOpt(ctx, false, false, 0))))
                .then(Commands.literal("biomeAt")
                        .executes(AeroWorldCommands::runBiomeAtPlayer)
                        .then(Commands.argument("x", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                .then(Commands.argument("z", com.mojang.brigadier.arguments.IntegerArgumentType.integer())
                                        .executes(AeroWorldCommands::runBiomeAtXZ)))));
    }

    private static int runDhOpt(CommandContext<CommandSourceStack> ctx, boolean enable) {
        CommandSourceStack source = ctx.getSource();
        org.example.aeroworld.worldgen.dh.AeroFastDistantTerrain.setEnabled(enable);

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] DH SeedGen coarse-упрощение (AeroFastDistantTerrain): " +
                        (enable ? "включено" : "отключено") + "."), true);
        return 1;
    }

    private static int runGenOpt(CommandContext<CommandSourceStack> ctx, boolean on, boolean lite, int minutes) {
        CommandSourceStack source = ctx.getSource();
        String result = on ? GenOptMode.enable(source.getServer(), lite, minutes) : GenOptMode.disable(source.getServer());
        source.sendSuccess(() -> Component.literal("[AeroWorld] genopt: " + result), true);
        return 1;
    }

    private static int runForcePlacePending(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld forcePlacePending"));
            return 0;
        }

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Запущено принудительное размещение всех ожидающих структур. " +
                        "Это может занять время — следите за логом сервера."), true);

        ProximityTriggerHandler handler = new ProximityTriggerHandler();
        int placed = handler.forcePlaceAll(level);

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Готово: размещено " + placed + " структур(ы). " +
                        "Теперь можно безопасно делать импорт в Voxy."), true);
        return placed;
    }

    private static int runFindIsland4(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld findIsland4"));
            return 0;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] Неожиданный тип генератора: " + generator.getClass()));
            return 0;
        }

        UpperIslandGenerator upperIslands = aeroGen.getUpperIslands();
        if (upperIslands == null) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] upperIslands ещё не инициализирован — сгенерируйте хотя бы один чанк (просто полетайте) и повторите."));
            return 0;
        }

        IslandPlacer placer = upperIslands.getPlacer();
        int gridChunks = placer.gridSizeChunks();

        BlockPos origin = BlockPos.containing(source.getPosition());
        int originCellX = Math.floorDiv(origin.getX() >> 4, gridChunks);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, gridChunks);

        final int MAX_RING = 64;
        long found = IslandPlacer.NO_ISLAND;
        int foundRing = -1;
        search:
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int dcx = -ring; dcx <= ring; dcx++) {
                for (int dcz = -ring; dcz <= ring; dcz++) {
                    if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                    long c = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                    if (c != IslandPlacer.NO_ISLAND) {
                        found = c;
                        foundRing = ring;
                        break search;
                    }
                }
            }
        }

        if (found == IslandPlacer.NO_ISLAND) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Остров слоя 4 не найден даже в радиусе " + MAX_RING + " ячеек сетки (~" +
                            (MAX_RING * gridChunks * 16) + " блоков). Это уже похоже на реальную поломку " +
                            "генерации, а не на статистическую редкость — пришлите новый latest.log/debug.log."));
            return 0;
        }

        IslandData data = upperIslands.getIslandData(ChunkKey.x(found), ChunkKey.z(found));
        int teleportY = data.topY + 5;

        final int fx = ChunkKey.x(found), fz = ChunkKey.z(found), fring = foundRing;
        boolean teleported = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.teleportTo(level, fx + 0.5, teleportY, fz + 0.5, Set.of(), player.getYRot(), player.getXRot());
            teleported = true;
        }
        final boolean tp = teleported;

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Ближайший остров слоя 4: X=" + fx + " Z=" + fz +
                        " (Y " + data.bottomY + "\u2013" + data.topY + "), кольцо сетки #" + fring +
                        " от вас. " + (tp ? "Телепортирую..." : "Выполните с игрока, чтобы телепортироваться.")), true);
        return 1;
    }

    private static int runFindLowerIsland(CommandContext<CommandSourceStack> ctx, int layerNumber) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld findIsland" + layerNumber));
            return 0;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] Неожиданный тип генератора: " + generator.getClass()));
            return 0;
        }

        LowerIslandGenerator lowerIslands = aeroGen.getLowerIslands();
        if (lowerIslands == null) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] lowerIslands ещё не инициализирован — сгенерируйте хотя бы один чанк (просто полетайте) и повторите."));
            return 0;
        }

        IslandPlacer placer = lowerIslands.getPlacer();
        int gridChunks = placer.gridSizeChunks();

        BlockPos origin = BlockPos.containing(source.getPosition());
        int originCellX = Math.floorDiv(origin.getX() >> 4, gridChunks);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, gridChunks);

        final int MAX_RING = 64;
        long found = IslandPlacer.NO_ISLAND;
        int foundRing = -1;
        search:
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int dcx = -ring; dcx <= ring; dcx++) {
                for (int dcz = -ring; dcz <= ring; dcz++) {
                    if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                    long c = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                    if (c != IslandPlacer.NO_ISLAND) {
                        found = c;
                        foundRing = ring;
                        break search;
                    }
                }
            }
        }

        if (found == IslandPlacer.NO_ISLAND) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Остров слоя " + layerNumber + " не найден даже в радиусе " + MAX_RING + " ячеек сетки (~" +
                            (MAX_RING * gridChunks * 16) + " блоков). Это уже похоже на реальную поломку " +
                            "генерации, а не на статистическую редкость — пришлите новый latest.log/debug.log."));
            return 0;
        }

        IslandData data = lowerIslands.getIslandData(ChunkKey.x(found), ChunkKey.z(found));
        int teleportY = data.topY + 5;

        final int fx = ChunkKey.x(found), fz = ChunkKey.z(found), fring = foundRing;
        boolean teleported = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.teleportTo(level, fx + 0.5, teleportY, fz + 0.5, Set.of(), player.getYRot(), player.getXRot());
            teleported = true;
        }
        final boolean tp = teleported;

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Ближайший остров слоя " + layerNumber + ": X=" + fx + " Z=" + fz +
                        " (Y " + data.bottomY + "\u2013" + data.topY + "), кольцо сетки #" + fring +
                        " от вас. " + (tp ? "Телепортирую..." : "Выполните с игрока, чтобы телепортироваться.")), true);
        return 1;
    }

    private static int runFindHighIsland(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld findIsland3"));
            return 0;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] Неожиданный тип генератора: " + generator.getClass()));
            return 0;
        }

        HighIslandGenerator highIslands = aeroGen.getHighIslands();
        if (highIslands == null) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] highIslands ещё не инициализирован — сгенерируйте хотя бы один чанк (просто полетайте) и повторите."));
            return 0;
        }

        IslandPlacer placer = highIslands.getPlacer();
        int gridChunks = placer.gridSizeChunks();

        BlockPos origin = BlockPos.containing(source.getPosition());
        int originCellX = Math.floorDiv(origin.getX() >> 4, gridChunks);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, gridChunks);

        final int MAX_RING = 64;
        long found = IslandPlacer.NO_ISLAND;
        int foundRing = -1;
        search:
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int dcx = -ring; dcx <= ring; dcx++) {
                for (int dcz = -ring; dcz <= ring; dcz++) {
                    if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                    long c = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                    if (c != IslandPlacer.NO_ISLAND) {
                        found = c;
                        foundRing = ring;
                        break search;
                    }
                }
            }
        }

        if (found == IslandPlacer.NO_ISLAND) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Остров слоя 3 не найден даже в радиусе " + MAX_RING + " ячеек сетки (~" +
                            (MAX_RING * gridChunks * 16) + " блоков). Это уже похоже на реальную поломку " +
                            "генерации, а не на статистическую редкость — пришлите новый latest.log/debug.log."));
            return 0;
        }

        IslandData data = highIslands.getIslandData(ChunkKey.x(found), ChunkKey.z(found));
        int teleportY = data.topY + 5;

        final int fx = ChunkKey.x(found), fz = ChunkKey.z(found), fring = foundRing;
        boolean teleported = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.teleportTo(level, fx + 0.5, teleportY, fz + 0.5, Set.of(), player.getYRot(), player.getXRot());
            teleported = true;
        }
        final boolean tp = teleported;

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Ближайший остров слоя 3: X=" + fx + " Z=" + fz +
                        " (Y " + data.bottomY + "\u2013" + data.topY + "), кольцо сетки #" + fring +
                        " от вас. " + (tp ? "Телепортирую..." : "Выполните с игрока, чтобы телепортироваться.")), true);
        return 1;
    }

    private static int runFindLowerIslandTyped(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld findIsland2 <тип> <тир>"));
            return 0;
        }

        String rawType = StringArgumentType.getString(ctx, "islandType").toLowerCase(Locale.ROOT);
        String rawTier = StringArgumentType.getString(ctx, "tier").toUpperCase(Locale.ROOT);

        boolean wantCentre, wantSatellite, wantNormal;
        switch (rawType) {
            case "normal"              -> { wantNormal = true;  wantCentre = false; wantSatellite = false; }
            case "archipelago_centre"  -> { wantNormal = false; wantCentre = true;  wantSatellite = false; }
            case "satellite"           -> { wantNormal = false; wantCentre = false; wantSatellite = true;  }
            default -> {
                source.sendFailure(Component.literal(
                        "[AeroWorld] Неизвестный тип острова: '" + rawType +
                                "'. Допустимо: normal, archipelago_centre, satellite."));
                return 0;
            }
        }

        VaultTrialSpawnTier wantTier;
        try {
            wantTier = VaultTrialSpawnTier.valueOf(rawTier);
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Неизвестный тир: '" + rawTier + "'. Допустимо: POOR, MEDIUM, RICH."));
            return 0;
        }
        if (wantSatellite && wantTier != VaultTrialSpawnTier.POOR) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Тир спутников архипелага фиксирован — всегда POOR " +
                            "(см. Layer2VaultTrialPlacer)."));
            return 0;
        }
        if (wantCentre && wantTier != VaultTrialSpawnTier.MEDIUM) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Тир центра архипелага фиксирован — всегда MEDIUM " +
                            "(см. Layer2VaultTrialPlacer)."));
            return 0;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] Неожиданный тип генератора: " + generator.getClass()));
            return 0;
        }

        LowerIslandGenerator lowerIslands = aeroGen.getLowerIslands();
        if (lowerIslands == null) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] lowerIslands ещё не инициализирован — сгенерируйте хотя бы один чанк (просто полетайте) и повторите."));
            return 0;
        }

        IslandPlacer placer = lowerIslands.getPlacer();
        int gridChunks = placer.gridSizeChunks();
        int searchRadius = lowerIslands.getSearchRadius();
        long worldSeed = aeroGen.getWorldSeed();

        BlockPos origin = BlockPos.containing(source.getPosition());
        int originCellX = Math.floorDiv(origin.getX() >> 4, gridChunks);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, gridChunks);

        final int MAX_RING = 512;
        long found = IslandPlacer.NO_ISLAND;
        int foundRing = -1;
        search:
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int dcx = -ring; dcx <= ring; dcx++) {
                for (int dcz = -ring; dcz <= ring; dcz++) {
                    if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                    long centre = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                    if (centre == IslandPlacer.NO_ISLAND) continue;

                    int cx = ChunkKey.x(centre), cz = ChunkKey.z(centre);
                    boolean isCentre = placer.isArchipelagoCentre(centre);

                    if (isCentre) {
                        if (!wantCentre) continue;
                        if (Layer2VaultTrialPlacer.archipelagoCentreTier() != wantTier) continue;
                        found = centre;
                        foundRing = ring;
                        break search;
                    } else {
                        if (!wantNormal) continue;
                        VaultTrialSpawnTier tier = Layer2VaultTrialPlacer.pickTierStatic(worldSeed, cx, cz);
                        if (tier != wantTier) continue;
                        found = centre;
                        foundRing = ring;
                        break search;
                    }
                }
            }
        }

        if (wantSatellite) {
            search2:
            for (int ring = 0; ring <= MAX_RING; ring++) {
                for (int dcx = -ring; dcx <= ring; dcx++) {
                    for (int dcz = -ring; dcz <= ring; dcz++) {
                        if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                        long centre = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                        if (centre == IslandPlacer.NO_ISLAND || !placer.isArchipelagoCentre(centre)) continue;

                        if (Layer2VaultTrialPlacer.satelliteTier() != wantTier) continue;
                        long[] satellites = placer.getSatellitesForCentre(centre);
                        for (long satellite : satellites) {
                            found = satellite;
                            foundRing = ring;
                            break search2;
                        }
                    }
                }
            }
        }

        if (found == IslandPlacer.NO_ISLAND) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Остров слоя 2 типа '" + rawType + "' с тиром " + wantTier +
                            " не найден даже в радиусе " + MAX_RING + " ячеек сетки (~" +
                            (MAX_RING * gridChunks * 16) + " блоков). Попробуйте более распространённую комбинацию."));
            return 0;
        }

        IslandData data = lowerIslands.getIslandData(ChunkKey.x(found), ChunkKey.z(found));
        int teleportY = data.topY + 5;

        final int fx = ChunkKey.x(found), fz = ChunkKey.z(found), fring = foundRing;
        final String type = rawType;
        boolean teleported = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.teleportTo(level, fx + 0.5, teleportY, fz + 0.5, Set.of(), player.getYRot(), player.getXRot());
            teleported = true;
        }
        final boolean tp = teleported;

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Найден остров слоя 2 (" + type + ", тир " + wantTier + "): X=" + fx + " Z=" + fz +
                        " (Y " + data.bottomY + "\u2013" + data.topY + "), кольцо сетки #" + fring +
                        " от вас. " + (tp ? "Телепортирую..." : "Выполните с игрока, чтобы телепортироваться.")), true);
        return 1;
    }

    private static int runFindHighIslandByType(CommandContext<CommandSourceStack> ctx, boolean planet) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();

        boolean isAeroWorld = level.dimensionTypeRegistration().unwrapKey()
                .map(k -> k.location().getNamespace().equals(AeroWorld.MOD_ID))
                .orElse(false);
        if (!isAeroWorld) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Эту команду нужно выполнять находясь в измерении aeroworld " +
                            "(сейчас: " + level.dimension().location() + "). " +
                            "Используйте /execute in aeroworld:aeroworld run aeroworld findIsland3 " +
                            (planet ? "planet" : "meteorite")));
            return 0;
        }

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] Неожиданный тип генератора: " + generator.getClass()));
            return 0;
        }

        HighIslandGenerator highIslands = aeroGen.getHighIslands();
        if (highIslands == null) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] highIslands ещё не инициализирован — сгенерируйте хотя бы один чанк и повторите."));
            return 0;
        }

        IslandPlacer placer = highIslands.getPlacer();
        int gridChunks = placer.gridSizeChunks();

        BlockPos origin = BlockPos.containing(source.getPosition());
        int originCellX = Math.floorDiv(origin.getX() >> 4, gridChunks);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, gridChunks);

        BodyType wantType = planet ? BodyType.PLANET : BodyType.METEORITE;
        final int MAX_RING = 256;
        long found = IslandPlacer.NO_ISLAND;
        int foundRing = -1;
        search:
        for (int ring = 0; ring <= MAX_RING; ring++) {
            for (int dcx = -ring; dcx <= ring; dcx++) {
                for (int dcz = -ring; dcz <= ring; dcz++) {
                    if (Math.max(Math.abs(dcx), Math.abs(dcz)) != ring) continue;
                    long c = placer.getCentreForCell(originCellX + dcx, originCellZ + dcz);
                    if (c == IslandPlacer.NO_ISLAND) continue;
                    IslandData d = highIslands.getIslandData(ChunkKey.x(c), ChunkKey.z(c));
                    if (d.bodyType != wantType) continue;
                    found = c;
                    foundRing = ring;
                    break search;
                }
            }
        }

        if (found == IslandPlacer.NO_ISLAND) {
            source.sendFailure(Component.literal(
                    "[AeroWorld] Остров слоя 3 типа " + (planet ? "planet" : "meteorite") +
                            " не найден в радиусе " + MAX_RING + " ячеек сетки."));
            return 0;
        }

        IslandData data = highIslands.getIslandData(ChunkKey.x(found), ChunkKey.z(found));
        int teleportY = data.topY + 5;

        final int fx = ChunkKey.x(found), fz = ChunkKey.z(found), fring = foundRing;
        final String typeName = planet ? "planet" : "meteorite";
        boolean teleported = false;
        if (source.getEntity() instanceof ServerPlayer player) {
            player.teleportTo(level, fx + 0.5, teleportY, fz + 0.5, Set.of(), player.getYRot(), player.getXRot());
            teleported = true;
        }
        final boolean tp = teleported;

        source.sendSuccess(() -> Component.literal(
                "[AeroWorld] Ближайший остров слоя 3 (" + typeName + "): X=" + fx + " Z=" + fz +
                        " (Y " + data.bottomY + "–" + data.topY + "), кольцо сетки #" + fring +
                        " от вас. " + (tp ? "Телепортирую..." : "Выполните с игрока, чтобы телепортироваться.")), true);
        return 1;
    }

    private static int runBiomeAtPlayer(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("[AeroWorld] biomeAt без аргументов требует игрока (используйте biomeAt <x> <z> из консоли)."));
            return 0;
        }
        return runBiomeAt(source, (int) Math.floor(player.getX()), (int) Math.floor(player.getZ()));
    }

    private static int runBiomeAtXZ(CommandContext<CommandSourceStack> ctx) {
        int x = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "x");
        int z = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "z");
        return runBiomeAt(ctx.getSource(), x, z);
    }

    private static final int[] DIAG_DETAIL_LEVELS = {0, 2, 4, 6, 8};

    private static int runBiomeAt(CommandSourceStack source, int x, int z) {
        ServerLevel level = source.getLevel();
        ChunkGenerator chunkGen = level.getChunkSource().getGenerator();
        if (!(chunkGen instanceof AeroWorldChunkGenerator aeroGen)) {
            source.sendFailure(Component.literal("[AeroWorld] biomeAt: генератор измерения — не AeroWorldChunkGenerator."));
            return 0;
        }
        aeroGen.initializeWithSeed(level.getSeed());

        var l1Terrain = aeroGen.getLayer1Terrain();
        var aeroBiomeSource = aeroGen.getAeroBiomeSource();
        var lower = aeroGen.getLowerIslands();
        var high = aeroGen.getHighIslands();
        var upper = aeroGen.getUpperIslands();

        int minY = aeroGen.getMinY();
        int maxY = minY + aeroGen.getGenDepth() - 1;

        String formulaBiome = aeroBiomeSource != null ? aeroBiomeSource.getLayer1BiomeName(x, z) : "N/A (aeroBiomeSource=null)";

        StringBuilder sb = new StringBuilder();
        sb.append("[AeroWorld] biomeAt (").append(x).append(", ").append(z).append(")\n");
        sb.append("  Formula biome (resolveLayer1Biome): aeroworld:").append(formulaBiome).append("\n");

        for (int detailLevel : DIAG_DETAIL_LEVELS) {
            int step = 1 << detailLevel;
            int bx = Math.floorDiv(x, step) * step;
            int bz = Math.floorDiv(z, step) * step;

            java.util.List<AeroColumnModel.Span> spans = step == 1
                    ? AeroColumnModel.buildSpans(bx, bz, minY, maxY, l1Terrain, lower, high, upper, aeroBiomeSource, true, null)
                    : org.example.aeroworld.worldgen.dh.AeroSeedWorldGenerator.buildDominantSpans(
                    bx, bz, step,
                    org.example.aeroworld.worldgen.dh.AeroFastDistantTerrain.subsamplesForDetailLevel((byte) detailLevel),
                    minY, maxY, l1Terrain, lower, high, upper, aeroBiomeSource);

            String topBlockName = spans.isEmpty() ? "AIR" : spans.get(spans.size() - 1).state().getBlock().builtInRegistryHolder().key().location().toString();
            String topBiomeName = spans.isEmpty() ? "?" : String.valueOf(spans.get(spans.size() - 1).biomeName());
            sb.append("  detailLevel=").append(detailLevel).append(" step=").append(step)
                    .append(" blockOrigin=(").append(bx).append(",").append(bz).append(")")
                    .append(" -> top=").append(topBlockName).append(" biome=").append(topBiomeName).append("\n");
        }

        var realBiome = level.getBiome(new BlockPos(x, Math.max(minY, 0), z));
        String realBiomeName = realBiome.unwrapKey().map(k -> k.location().toString()).orElse("unknown");
        sb.append("  Real world biome (level.getBiome): ").append(realBiomeName);

        var fieldSrc = aeroGen.fieldBiomeSource();
        sb.append("\n  Biome source: field==current ? ").append(fieldSrc == aeroBiomeSource);
        if (fieldSrc instanceof org.example.aeroworld.worldgen.biome.AeroBiomeSource fs) {
            sb.append(" | formula via FIELD source: aeroworld:").append(fs.getLayer1BiomeName(x, z));
        }

        sb.append("\n  Terrain: height=").append(l1Terrain.getHeight(x, z))
                .append(" plateauMask=").append(String.format(Locale.ROOT, "%.2f", l1Terrain.getPlateauMask(x, z)))
                .append(" deepLake=").append(l1Terrain.isDeepLake(x, z));
        if (aeroGen.getBiomeSource() instanceof org.example.aeroworld.worldgen.biome.AeroBiomeSource cs) {
            sb.append(" | configured source (structures): aeroworld:").append(cs.getLayer1BiomeName(x, z));
        }

        if (fieldSrc instanceof org.example.aeroworld.worldgen.biome.AeroBiomeSource fs
                && aeroGen.getBiomeSource() instanceof org.example.aeroworld.worldgen.biome.AeroBiomeSource cs2) {
            String f = fs.getLayer1BiomeName(x, z), c = cs2.getLayer1BiomeName(x, z);
            String mark = org.example.aeroworld.worldgen.biome.BiomeOverlay.compareSources(f, c);
            sb.append("\n  Sources: field=").append(f).append(" | configured=").append(c)
                    .append(" | formula=").append(formulaBiome).append(mark.isEmpty() ? "" : "  <" + mark + ">");
        }

        try {
            java.util.function.Function<net.minecraft.world.level.block.state.BlockState, String> id =
                    st -> st.getBlock().builtInRegistryHolder().key().location().toString();
            int topY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos(x, topY, z);
            var topState = level.getBlockState(probe);
            int groundY = topY;
            while (groundY > minY) {
                probe.setY(groundY);
                var st = level.getBlockState(probe);
                boolean skip = st.isAir() || st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)
                        || (st.canBeReplaced() && st.getFluidState().isEmpty());
                if (!skip) break;
                groundY--;
            }
            probe.setY(groundY);
            var groundState = level.getBlockState(probe);
            String groundBiome = level.getChunk(x >> 4, z >> 4).getNoiseBiome(x >> 2, groundY >> 2, z >> 2)
                    .unwrapKey().map(k -> k.location().toString()).orElse("unknown");
            sb.append("\n  Real top: ").append(id.apply(topState)).append(" @y=").append(topY)
                    .append(" | ground: ").append(id.apply(groundState)).append(" @y=").append(groundY)
                    .append(" | chunk biome at ground: ").append(groundBiome);
        } catch (Throwable t) {
            sb.append("\n  Real block probe failed: ").append(t);
        }

        final String msg = sb.toString();
        source.sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }
}