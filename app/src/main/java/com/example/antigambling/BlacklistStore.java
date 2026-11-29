package com.example.antigambling;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;

public class BlacklistStore {
    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("blacklist", Context.MODE_PRIVATE);
    }
    public static Set<String> getHosts(Context c) {
        return new HashSet<>(sp(c).getStringSet("hosts", new HashSet<>()));
    }
    public static Set<String> getKeywords(Context c) {
        return new HashSet<>(sp(c).getStringSet("keywords", new HashSet<>()));
    }
    public static void addHost(Context c, String host) {
        Set<String> s = getHosts(c);
        s.add(host.toLowerCase(Locale.ROOT));
        sp(c).edit().putStringSet("hosts", s).apply();
    }
    public static void addKeyword(Context c, String kw) {
        Set<String> s = getKeywords(c);
        s.add(kw);
        sp(c).edit().putStringSet("keywords", s).apply();
    }
}
