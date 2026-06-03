package com.omnipotent.util;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Centralised dev-logging helper for the Omnipotent mod.
 *
 * Guard: LOG.isDebugEnabled() — true in dev (logLevel=DEBUG in build.gradle),
 * false in production Forge installs (default level INFO).
 * Lambdas are never evaluated when debug is disabled → zero overhead in prod.
 *
 * Usage:
 *   OmniLog.dev(() -> "Player health: " + player.getHealth());
 *   OmniLog.devT("kaia.tick", 2000, () -> "tick state: " + state);
 *   OmniLog.warn("Kaia NBT missing key: " + key);
 *   OmniLog.error("Failed to write recovery file", e);
 */
public final class OmniLog {

    private static final Logger LOG = LogUtils.getLogger();

    // Per-key timestamps for devT() throttling.  Keys are always literal
    // strings from call sites so the map stays bounded.
    private static final ConcurrentHashMap<String, Long> THROTTLE = new ConcurrentHashMap<>();

    static {
        // Diagnóstico de inicialização — sempre visível via stdout independente do log4j2.
        // Remove quando os logs debug estiverem a funcionar.
        System.out.println("[OmniLog] loaded | logger=" + LOG.getName()
                + " | isDebugEnabled=" + LOG.isDebugEnabled()
                + " | class=" + LOG.getClass().getSimpleName());
    }

    private OmniLog() {}

    // -----------------------------------------------------------------------
    // Dev-only (gated on LOG.isDebugEnabled() — false by default in prod Forge)
    // -----------------------------------------------------------------------

    /** Log a debug message. Lambda is never evaluated when debug is disabled. */
    public static void dev(Supplier<String> msg) {
        if (LOG.isDebugEnabled()) LOG.debug(msg.get());
    }

    /** Log a debug message — use only with static strings (no concatenation). */
    public static void dev(String msg) {
        if (LOG.isDebugEnabled()) LOG.debug(msg);
    }

    /**
     * Rate-limited dev log: fires at most once per {@code intervalMs} ms per {@code key}.
     * Safe to call every tick — the lambda is never evaluated when throttled or debug off.
     *
     * Example:
     *   OmniLog.devT("mixin.health.set", 5_000, () -> "setHealth " + v + " on " + entity);
     */
    public static void devT(String key, long intervalMs, Supplier<String> msg) {
        if (!LOG.isDebugEnabled()) return;
        long now = System.currentTimeMillis();
        Long last = THROTTLE.get(key);
        if (last == null || now - last >= intervalMs) {
            THROTTLE.put(key, now);
            LOG.debug("[{}] {}", key, msg.get());
        }
    }

    /**
     * Rate-limited dev log that fires once per {@code everyN} calls per {@code key}.
     * Useful for per-tick code where time-based throttling isn't natural.
     *
     * Example:
     *   OmniLog.devN("inv.scan", 20, () -> "scanning inventory for Kaia");
     */
    public static void devN(String key, int everyN, Supplier<String> msg) {
        if (!LOG.isDebugEnabled()) return;
        long count = THROTTLE.merge(key, 1L, Long::sum);
        if (count % everyN == 1) {
            LOG.debug("[{}] {}", key, msg.get());
        }
    }

    // -----------------------------------------------------------------------
    // Production-visible (always active, use sparingly)
    // -----------------------------------------------------------------------

    public static void warn(String msg) {
        LOG.warn(msg);
    }

    public static void warn(String format, Object... args) {
        LOG.warn(format, args);
    }

    public static void error(String msg, Throwable t) {
        LOG.error(msg, t);
    }

    public static void error(String msg) {
        LOG.error(msg);
    }
}
