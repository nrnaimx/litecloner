package top.niunaijun.blackbox.fake.service;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds per-virtual-user custom 16-hex ANDROID_ID values configured by LiteCloner.
 * Strictly isolated to virtual guest processes; never modifies the real device ID.
 */
public final class VirtualAndroidIdStore {
    private static final ConcurrentHashMap<Integer, String> USER_IDS = new ConcurrentHashMap<>();

    private VirtualAndroidIdStore() {}

    public static void setAndroidId(int userId, String androidIdHex) {
        if (androidIdHex == null || androidIdHex.trim().isEmpty()) {
            USER_IDS.remove(userId);
        } else {
            USER_IDS.put(userId, androidIdHex.trim().toLowerCase());
        }
    }

    public static String getAndroidId(int userId) {
        return USER_IDS.get(userId);
    }

    public static void clear(int userId) {
        USER_IDS.remove(userId);
    }
}
