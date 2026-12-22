package com.chaosrework;

import java.util.HashSet;
import java.util.Set;

/** Avertissements dans les logs, une seule fois par sujet (évite de remplir les logs à chaque tick). */
public final class Warnings {
    private static final Set<String> SEEN = new HashSet<>();

    private Warnings() {}

    public static synchronized void once(String key, String message) {
        if (SEEN.add(key)) ChaosRework.LOGGER.warn("[Chaos Guardian Rework] {}", message);
    }

    public static synchronized void reset() {
        SEEN.clear();
    }
}
