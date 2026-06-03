package com.omnipotent.util;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Centralised dev-logging helper for the Omnipotent mod.
 *
 * In production (no -Dompotent.dev=true) every dev*() call costs one boolean
 * read and returns — no string building, no method call overhead.
 * In dev, messages go to the mod logger at DEBUG level (already enabled by
 * logLevel = DEBUG in build.gradle configureEach).
 *
 * Usage:
 *   OmniLog.dev(() -> "Player health: " + player.getHealth());
 *   OmniLog.devT("kaia.tick", 2000, () -> "tick state: " + state);
 *   OmniLog.warn("Kaia NBT missing key: " + key);
 *   OmniLog.error("Failed to write recovery file", e);
 */
public final class OmniLog {

    /**
     * True only when -Domnipotent.dev=true is present (set by build.gradle
     * configureEach for all dev run configs).  Never true in production.
     */
    public static final boolean DEV = Boolean.getBoolean("omnipotent.dev");

    private static final Logger LOG = LogUtils.getLogger();

    // Per-key timestamps for devT() throttling.  Keys are always literal
    // strings from call sites so the map stays bounded.
    private static final ConcurrentHashMap<String, Long> THROTTLE = new ConcurrentHashMap<>();

    private OmniLog() {}

    // -----------------------------------------------------------------------
    // Dev-only (filtered out in production with zero overhead)
    // -----------------------------------------------------------------------

    /** Log a debug message in dev. Message lambda is never evaluated in prod. */
    public static void dev(Supplier<String> msg) {
        if (DEV) LOG.debug(msg.get());
    }

    /** Log a debug message in dev — use only with static strings (no concatenation). */
    public static void dev(String msg) {
        if (DEV) LOG.debug(msg);
    }

    /**
     * Rate-limited dev log: fires at most once per {@code intervalMs} ms per {@code key}.
     * Safe to call every tick — the lambda is never evaluated when throttled or in prod.
     *
     * Example:
     *   OmniLog.devT("mixin.health.set", 5_000, () -> "setHealth " + v + " on " + entity);
     */
    public static void devT(String key, long intervalMs, Supplier<String> msg) {
        if (!DEV) return;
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
        if (!DEV) return;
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
