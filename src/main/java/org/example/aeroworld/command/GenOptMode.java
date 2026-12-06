package org.example.aeroworld.command;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.example.aeroworld.AeroWorld;

import java.lang.reflect.Method;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = AeroWorld.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class GenOptMode {
    private static final int MIN_VIEW = 2;
    private static final int MIN_SIMULATION = 5;
    private static final int DH_PRIORITY = 7;
    private static final int CLIENT_PRIORITY = 3;

    private static final long IDLE_MS = 30_000L;

    private static volatile boolean active;
    private static long enabledMs;
    private static long timeoutMs;
    private static final Map<ServerLevel, Boolean> SAVED_NO_SAVE = new IdentityHashMap<>();
    private static final Map<Thread, Integer> SAVED_PRIORITY = new WeakHashMap<>();
    private static int savedView = -1;
    private static int savedSimulation = -1;
    private static Method dhRunTasks;
    private static Object dhTaskHandler;
    private static boolean dhTasksUnavailable;
    private static boolean dhTasksFailureLogged;

    private GenOptMode() {}

    public static synchronized String enable(MinecraftServer server, boolean lite, int minutes) {
        if (active) return "уже включён (/aeroworld genopt off вернёт всё как было).";
        active = true;
        enabledMs = System.currentTimeMillis();
        timeoutMs = minutes * 60_000L;
        boolean dedicated = server.isDedicatedServer();
        StringBuilder sb = new StringBuilder("включён" + (lite ? " (lite)" : ""));

        server.tickRateManager().setFrozen(true);
        sb.append("\n- тики: заморожены");
        sb.append("\n- автовыключение: когда генерация DH молчит ").append(IDLE_MS / 1000).append(" с")
                .append(minutes > 0 ? " или через " + minutes + " мин" : "");

        if (dedicated) {
            sb.append("\n- рендер: у выделенного сервера клиента нет, не трогаем");
        } else {
            GenOptState.renderOff = true;
            sb.append("\n- рендер мира и DH: выключен, FPS 30 (чёрный экран с подсказкой); задачи загрузки буферов DH выполняются каждый кадр");
        }

        if (!lite) {
            try {
                server.saveEverything(true, false, false);
                for (ServerLevel level : server.getAllLevels()) {
                    SAVED_NO_SAVE.put(level, level.noSave);
                    level.noSave = true;
                }
                sb.append("\n- сохранение: выключено после полного сохранения (вернётся при off и при выходе из мира)");
            } catch (Throwable t) {
                AeroWorld.LOGGER.warn("[AeroWorld] genopt: не удалось выключить сохранение", t);
                sb.append("\n- сохранение: НЕ выключено (см. лог)");
            }
            if (dedicated) {
                savedView = server.getPlayerList().getViewDistance();
                savedSimulation = server.getPlayerList().getSimulationDistance();
                server.getPlayerList().setViewDistance(MIN_VIEW);
                server.getPlayerList().setSimulationDistance(MIN_SIMULATION);
            } else {
                GenOptState.minDistance = true;
            }
            sb.append("\n- дальности: прорисовка ").append(MIN_VIEW).append(", симуляция ").append(MIN_SIMULATION)
                    .append(" (чанки вокруг выгрузятся, при off загрузятся заново)");
        }

        int[] matched = applyPriorities();
        sb.append("\n- приоритеты потоков: DH выше (").append(matched[0]).append(" потоков), клиентские ниже (")
                .append(matched[1]).append("); на Linux Java обычно их игнорирует");
        logThreadNames();
        return sb.toString();
    }

    public static synchronized String disable(MinecraftServer server) {
        server.tickRateManager().setFrozen(false);
        restore(server);
        return "выключен: тики разморожены, рендер, сохранение, дальности и приоритеты потоков возвращены.";
    }

    private static void restore(MinecraftServer server) {
        active = false;
        GenOptState.renderOff = false;
        GenOptState.minDistance = false;
        for (Map.Entry<ServerLevel, Boolean> e : SAVED_NO_SAVE.entrySet()) e.getKey().noSave = e.getValue();
        SAVED_NO_SAVE.clear();
        if (savedView >= 0) {
            server.getPlayerList().setViewDistance(savedView);
            server.getPlayerList().setSimulationDistance(savedSimulation);
            savedView = -1;
        }
        for (Map.Entry<Thread, Integer> e : SAVED_PRIORITY.entrySet()) {
            if (e.getKey().isAlive()) e.getKey().setPriority(e.getValue());
        }
        SAVED_PRIORITY.clear();
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        synchronized (GenOptMode.class) {
            if (active) restore(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!active || event.getServer().getTickCount() % 20 != 0) return;
        MinecraftServer server = event.getServer();
        synchronized (GenOptMode.class) {
            if (!active) return;
            String reason = GenOptState.autoOffReason(System.currentTimeMillis(), enabledMs, timeoutMs, IDLE_MS);
            if (reason != null) {
                String msg = "[AeroWorld] genopt: выключен сам (" + reason + "): " + disable(server);
                AeroWorld.LOGGER.info(msg);
                server.getPlayerList().broadcastSystemMessage(Component.literal(msg), false);
            } else if (server.getTickCount() % 100 == 0) {
                applyPriorities();
            }
        }
    }

    private static int wantedPriority(String name) {
        if (name.startsWith("DH-") || name.startsWith("DH ") || name.contains("Distant Horizons")) return DH_PRIORITY;
        if (name.equals("Render thread") || name.startsWith("Sound engine") || name.startsWith("Chunk Render Task")
                || name.startsWith("Download-") || name.startsWith("JEI ")) return CLIENT_PRIORITY;
        return 0;
    }

    private static Thread[] allThreads(int[] count) {
        ThreadGroup g = Thread.currentThread().getThreadGroup();
        while (g.getParent() != null) g = g.getParent();
        Thread[] ts = new Thread[g.activeCount() + 16];
        count[0] = g.enumerate(ts, true);
        return ts;
    }

    private static int[] applyPriorities() {
        int[] n = new int[1];
        Thread[] ts = allThreads(n);
        int dh = 0, client = 0;
        for (int i = 0; i < n[0]; i++) {
            int want = wantedPriority(ts[i].getName());
            if (want == 0) continue;
            if (want == DH_PRIORITY) dh++; else client++;
            if (ts[i].getPriority() == want) continue;
            SAVED_PRIORITY.putIfAbsent(ts[i], ts[i].getPriority());
            ts[i].setPriority(want);
        }
        return new int[] {dh, client};
    }

    private static void logThreadNames() {
        int[] n = new int[1];
        Thread[] ts = allThreads(n);
        Map<String, Integer> names = new TreeMap<>();
        for (int i = 0; i < n[0]; i++) {
            names.merge(ts[i].getName().replaceAll("\\d+", "N") + "=" + ts[i].getPriority(), 1, Integer::sum);
        }
        AeroWorld.LOGGER.info("[AeroWorld] genopt threads (name=priority: count): {}", names);
    }

    public static void runDhRenderTasks() {
        if (dhTasksUnavailable) return;
        try {
            if (dhRunTasks == null) {
                Class<?> c = Class.forName("com.seibel.distanthorizons.core.render.RenderThreadTaskHandler");
                dhTaskHandler = c.getField("INSTANCE").get(null);
                dhRunTasks = c.getMethod("runRenderThreadTasks");
            }
            dhRunTasks.invoke(dhTaskHandler);
        } catch (ReflectiveOperationException | LinkageError t) {
            if (dhRunTasks == null) {
                dhTasksUnavailable = true;
                AeroWorld.LOGGER.info("[AeroWorld] genopt: DH render tasks unavailable: {}", t.toString());
            } else if (!dhTasksFailureLogged) {
                dhTasksFailureLogged = true;
                AeroWorld.LOGGER.warn("[AeroWorld] genopt: DH render tasks failed", t);
            }
        }
    }
}
