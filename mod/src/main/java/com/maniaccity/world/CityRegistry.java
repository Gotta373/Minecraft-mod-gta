package com.maniaccity.world;

import com.maniaccity.data.CityInfo;

import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Hand-off from the world generation threads to the main thread (SavedData is not thread-safe). */
public final class CityRegistry {
    private CityRegistry() {}

    private static final Queue<CityInfo> QUEUE = new ConcurrentLinkedQueue<>();
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    public static void announce(CityInfo info) {
        if (SEEN.add(info.dim() + ":" + info.ox() + ":" + info.oz())) QUEUE.add(info);
    }

    public static CityInfo poll() {
        return QUEUE.poll();
    }

    public static void reset() {
        SEEN.clear();
        QUEUE.clear();
    }
}
