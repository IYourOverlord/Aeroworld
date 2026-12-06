package org.example.aeroworld.command;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.example.aeroworld.AeroWorld;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.WeakHashMap;

/**
 * Логика {@code /aeroworld genopt on [lite]|off}: все ресурсы процессора на загрузку чанков, пока игрок стоит на месте.
 * <p>
 * Всегда (on и on lite): заморозка тиков, отключение отрисовки мира на клиенте ({@link GenOptState#renderOff}),
 * выключение рендера Distant Horizons через его API, приоритеты потоков (DH выше, клиентские ниже).
 * Без lite дополнительно: сохранение мира выключено (как {@code /save-off}, перед этим один полный save) и
 * минимальные дальности прорисовки и симуляции.
 * <p>
 * Всё, что меняется, запоминается и возвращается в {@link #disable}. Остановка сервера тоже возвращает всё
 * ({@link #onServerStopping}): иначе выход из мира при выключенном сохранении потерял бы всю сессию.
 */
@EventBusSubscriber(modid = AeroWorld.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public final class GenOptMode {
    private static final int MIN_VIEW = 2;
    private static final int MIN_SIMULATION = 5;
    /** Выше обычного (5), но не максимум: поток сервера тоже участвует в загрузке чанков и не должен голодать. */
    private static final int DH_PRIORITY = 7;
    private static final int CLIENT_PRIORITY = 3;

    private static volatile boolean active;
    private static final Map<ServerLevel, Boolean> SAVED_NO_SAVE = new IdentityHashMap<>();
    private static final Map<Thread, Integer> SAVED_PRIORITY = new WeakHashMap<>();
    /** Дальности выделенного сервера; у одиночной игры их держит клиент (сервер каждый тик берёт их из настроек клиента). */
    private static int savedView = -1;
    private static int savedSimulation = -1;
    /** Прежнее значение «DH рисует» или null, если рендер DH не трогали. */
    private static Boolean savedDhRender;

    private GenOptMode() {}

    public static synchronized String enable(MinecraftServer server, boolean lite) {
        if (active) return "уже включён (/aeroworld genopt off вернёт всё как было).";
        active = true;
        boolean dedicated = server.isDedicatedServer();
        StringBuilder sb = new StringBuilder("включён" + (lite ? " (lite)" : ""));

        server.tickRateManager().setFrozen(true);
        sb.append("\n- тики: заморожены");

        if (dedicated) {
            sb.append("\n- рендер: у выделенного сервера клиента нет, не трогаем");
        } else {
            GenOptState.renderOff = true;
            sb.append("\n- рендер мира: выключен, FPS 10 (чёрный экран с подсказкой)");
            savedDhRender = dhRendering(false);
            sb.append("\n- рендер DH: ").append(savedDhRender != null ? "выключен через API"
                    : "API недоступен (рендер мира выше уже не вызывает отрисовку DH)");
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

    /** Возвращает всё, кроме заморозки тиков. Безопасно вызывать повторно. */
    private static void restore(MinecraftServer server) {
        active = false;
        GenOptState.renderOff = false;
        GenOptState.minDistance = false;
        if (savedDhRender != null) {
            dhRendering(savedDhRender);
            savedDhRender = null;
        }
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

    /** Потоки DH создаются лениво, поэтому приоритеты переприменяются раз в 5 секунд, пока режим включён. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (active && event.getServer().getTickCount() % 100 == 0) {
            synchronized (GenOptMode.class) {
                if (active) applyPriorities();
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

    /** @return {потоков DH, клиентских потоков}, подошедших под правила (включая уже имеющих нужный приоритет). */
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

    /** Одна строка в лог: имена живых потоков (цифры заменены на N) с приоритетом, чтобы подогнать правила, если DH назвал потоки иначе. */
    private static void logThreadNames() {
        int[] n = new int[1];
        Thread[] ts = allThreads(n);
        Map<String, Integer> names = new TreeMap<>();
        for (int i = 0; i < n[0]; i++) {
            names.merge(ts[i].getName().replaceAll("\\d+", "N") + "=" + ts[i].getPriority(), 1, Integer::sum);
        }
        AeroWorld.LOGGER.info("[AeroWorld] genopt threads (name=priority: count): {}", names);
    }

    /** @return прежнее значение «DH рисует» или null, если DH нет или метод его API недоступен. */
    private static Boolean dhRendering(boolean enabled) {
        try {
            Object configs = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed").getField("configs").get(null);
            Object value = call(call(configs, "graphics"), "renderingEnabled");
            Object previous = call(value, "getValue");
            call(value, "setValue", enabled);
            return previous instanceof Boolean b ? b : Boolean.TRUE;
        } catch (Throwable t) {
            AeroWorld.LOGGER.info("[AeroWorld] genopt: DH rendering API unavailable: {}", t.toString());
            return null;
        }
    }

    /** Вызов метода DH API по имени через публичные интерфейсы (классы реализации DH не публичны). Без прямых ссылок на DH: мягкая зависимость. */
    private static Object call(Object target, String name, Object... args) throws ReflectiveOperationException {
        Deque<Class<?>> queue = new ArrayDeque<>();
        Set<Class<?>> seen = new HashSet<>();
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) queue.add(c);
        while (!queue.isEmpty()) {
            Class<?> c = queue.poll();
            if (!seen.add(c)) continue;
            queue.addAll(Arrays.asList(c.getInterfaces()));
            if (!Modifier.isPublic(c.getModifiers())) continue;
            for (Method m : c.getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(target, args);
            }
        }
        throw new NoSuchMethodException(name);
    }
}
