package org.example.aeroworld.mixin.dh;

import com.seibel.distanthorizons.core.sql.repo.AbstractDhRepo;
import org.example.aeroworld.worldgen.dh.AeroThroughputLimits;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.File;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Настраивает SQLite прагмы для БД DH после инициализации репозитория:
 * - cache_size = -262144 (256 МБ page cache)
 * - mmap_size  = 268435456 (256 МБ memory-mapped I/O)
 * - temp_store = MEMORY
 * - synchronous = NORMAL (или значение из AeroThroughputLimits.SQLITE_SYNC)
 *
 * Ускоряет запись/чтение LOD-данных при интенсивной аналитической генерации.
 */
@Mixin(targets = "com.seibel.distanthorizons.core.sql.repo.AbstractDhRepo", remap = false)
public abstract class SqliteTuningMixin {

    @Unique
    private static final Logger AERO_LOGGER = LoggerFactory.getLogger("AeroWorld-SqliteTuning");

    // cache_size считается на КАЖДОЕ соединение (DH держит по соединению на поток), поэтому 32 МиБ, а не 256: иначе память умножается на число потоков
    @Unique
    private static final String CACHE_SIZE_KIB = "-32768";

    @Unique
    private static final String MMAP_BYTES = "268435456";

    @Unique
    private final java.util.Set<Connection> aeroworld$tuned = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @Unique
    private final java.util.concurrent.atomic.AtomicBoolean aeroworld$logged = new java.util.concurrent.atomic.AtomicBoolean();

    // DH 3.4.0: getConnection() создаёт соединение на поток (computeIfAbsent) и сам ставит только synchronous из конфига;
    // cache_size/mmap_size/temp_store/synchronous действуют на соединение, поэтому применяем их к каждому новому соединению.
    @Inject(method = "getConnection", at = @At("RETURN"), require = 0)
    private void aeroworld$tuneSqlite(CallbackInfoReturnable<Connection> cir) {
        Connection conn = cir.getReturnValue();
        if (conn == null || !this.aeroworld$tuned.add(conn)) return;
        try (Statement stmt = conn.createStatement()) {
            String oldSync = aeroworld$readSynchronous(stmt);

            stmt.execute("PRAGMA cache_size = " + CACHE_SIZE_KIB);
            stmt.execute("PRAGMA mmap_size = " + MMAP_BYTES);
            stmt.execute("PRAGMA temp_store = MEMORY");

            String syncTarget = "FULL".equals(AeroThroughputLimits.SQLITE_SYNC) ? "FULL" : "NORMAL";
            stmt.execute("PRAGMA synchronous = " + syncTarget);

            if (this.aeroworld$logged.compareAndSet(false, true)) {
                File databaseFile = ((AbstractDhRepo<?, ?>) (Object) this).databaseFile;
                String parentName = databaseFile.getParentFile() != null
                        ? databaseFile.getParentFile().getName()
                        : databaseFile.getName();
                AERO_LOGGER.info("[AeroWorld] [{}] SQLite per-connection tuning, first connection: synchronous {} -> {} (0=OFF 1=NORMAL 2=FULL), page cache 32MB/connection",
                        parentName, oldSync, aeroworld$readSynchronous(stmt));
            }
        } catch (Throwable ignored) {
            // Не ронять сервер при изменениях DH API — требование §3.9
        }
    }

    @Unique
    private static String aeroworld$readSynchronous(Statement stmt) {
        try (ResultSet rs = stmt.executeQuery("PRAGMA synchronous")) {
            return rs.next() ? rs.getString(1) : "?";
        } catch (Throwable e) {
            return "?";
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void aeroworld$checkpointOnClose(CallbackInfo ci) {
        try {
            Connection conn = ((AbstractDhRepo<?, ?>) (Object) this).getConnection();
            if (conn == null || conn.isClosed()) return;
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("PRAGMA wal_checkpoint(TRUNCATE)");
            }
        } catch (Throwable ignored) {
            // Не ронять сервер при изменениях DH API — требование §3.9
        }
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void aeroworld$invalidateCacheOnSave(com.seibel.distanthorizons.core.sql.dto.IBaseDTO<?> dto, CallbackInfo ci) {
        if (dto != null && ((Object) this) instanceof com.seibel.distanthorizons.core.sql.repo.FullDataSourceV2Repo) {
            Object key = dto.getKey();
            if (key instanceof Long pos) {
                org.example.aeroworld.worldgen.dh.AeroAdjacencyCache.invalidate(pos);
                org.example.aeroworld.worldgen.dh.AeroCompleteSectionCache.invalidate(pos);
            }
        }
    }

    @Inject(method = "deleteWithKey", at = @At("HEAD"))
    private void aeroworld$invalidateCacheOnDelete(Object key, CallbackInfo ci) {
        if (((Object) this) instanceof com.seibel.distanthorizons.core.sql.repo.FullDataSourceV2Repo && key instanceof Long pos) {
            org.example.aeroworld.worldgen.dh.AeroAdjacencyCache.invalidate(pos);
            org.example.aeroworld.worldgen.dh.AeroCompleteSectionCache.invalidate(pos);
        }
    }

    @Inject(method = "deleteAll", at = @At("HEAD"))
    private void aeroworld$clearCacheOnDeleteAll(CallbackInfo ci) {
        if (((Object) this) instanceof com.seibel.distanthorizons.core.sql.repo.FullDataSourceV2Repo) {
            org.example.aeroworld.worldgen.dh.AeroAdjacencyCache.clear();
            org.example.aeroworld.worldgen.dh.AeroCompleteSectionCache.clear();
        }
    }
}