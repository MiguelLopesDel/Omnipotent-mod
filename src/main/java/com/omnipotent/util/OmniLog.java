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

    /**
     * Captured once at class-load time (before Forge can reconfigure Log4j2).
     * True when the logger is at DEBUG — set by dev/log4j2.xml via
     * -Dlog4j2.configurationFile. False in production Forge (default level INFO).
     *
     * Stored as a plain boolean so it survives any later Log4j2 reconfiguration.
     */
    public static final boolean DEV;

    // Per-key timestamps for devT() throttling.
    private static final ConcurrentHashMap<String, Long> THROTTLE = new ConcurrentHashMap<>();

    static {
        DEV = LOG.isDebugEnabled();
        System.out.println("[OmniLog] loaded | DEV=" + DEV);
    }

    private OmniLog() {}

    // -----------------------------------------------------------------------
    // Dev-only — logs at INFO with [dev] prefix so Forge's appender never
    // filters them, guarded by DEV so they never run in production.
    // -----------------------------------------------------------------------

    public static void dev(Supplier<String> msg) {
        if (DEV) LOG.info("[dev] {}", msg.get());
    }

    public static void dev(String msg) {
        if (DEV) LOG.info("[dev] {}", msg);
    }

    /**
     * Rate-limited: fires at most once per {@code intervalMs} ms per {@code key}.
     */
    public static void devT(String key, long intervalMs, Supplier<String> msg) {
        if (!DEV) return;
        long now = System.currentTimeMillis();
        Long last = THROTTLE.get(key);
        if (last == null || now - last >= intervalMs) {
            THROTTLE.put(key, now);
            LOG.info("[dev:{}] {}", key, msg.get());
        }
    }

    /**
     * Rate-limited: fires once per {@code everyN} calls per {@code key}.
     */
    public static void devN(String key, int everyN, Supplier<String> msg) {
        if (!DEV) return;
        long count = THROTTLE.merge(key, 1L, Long::sum);
        if (count % everyN == 1) {
            LOG.info("[dev:{}] {}", key, msg.get());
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
