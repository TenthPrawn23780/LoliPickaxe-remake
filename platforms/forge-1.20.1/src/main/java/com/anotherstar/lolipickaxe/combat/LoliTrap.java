package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 陷阱计数：按 site 累计异常次数，达到阈值后安排延迟反应。
 */
public final class LoliTrap {

    private LoliTrap() {}

    private static final int THRESHOLD = 3;
    private static final Map<Integer, Integer> HITS = new ConcurrentHashMap<Integer, Integer>();
    private static final int MAX = 4096;

    public static void hit(int site) {
        if (HITS.size() > MAX) HITS.clear();
        int n = HITS.merge(site, 1, Integer::sum);
        if (n >= THRESHOLD) {
            HITS.remove(site);
            LoliReaction.schedule(site, n);
        }
    }

    public static void prune() {
        if (HITS.size() > MAX) HITS.clear();
    }
}
