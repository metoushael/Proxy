package com.fatkey.proxyshare.util;

import java.net.*;
import java.util.Collections;

public final class WifiUtils {
    /** Adresse IPv4 locale, en privilégiant le hotspot. Renvoie null si aucune. */
    public static String localIp() {
        String found = null;
        try {
            for (NetworkInterface i : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!i.isUp() || i.getName().startsWith("tun")) continue;
                boolean hotspot = i.getName().startsWith("ap") || i.getName().startsWith("swlan");
                for (InetAddress a : Collections.list(i.getInetAddresses())) {
                    if (!(a instanceof Inet4Address) || !a.isSiteLocalAddress()) continue;
                    String ip = a.getHostAddress();
                    if (hotspot || ip.startsWith("192.168.43.")) return ip;
                    if (found == null || i.getName().startsWith("wlan")) found = ip;
                }
            }
        } catch (SocketException ignored) { }
        return found;
    }
}
