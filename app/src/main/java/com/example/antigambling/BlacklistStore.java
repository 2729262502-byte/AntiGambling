package com.example.antigambling;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

public class BlacklistStore {
    private static final String PREF = "blacklist";
    public static final String SEVERE_TITLE = "⚠️ 高风险网站拦截", SEVERE_MESSAGE = "检测到赌博网站：\n\n{url}\n\n请立刻离开。", SEVERE_BUTTON = "立即离开";
    public static final String GENTLE_TITLE = "⚠️ 温馨提示", GENTLE_MESSAGE = "该页面可能涉及赌博：\n\n{url}\n\n建议关闭。", GENTLE_BUTTON = "我知道了";

    public static class DialogConfig {
        public String title, message, button; public int type;
        public DialogConfig(String t, String m, String b, int type) { title=t; message=m; button=b; this.type=type; }
    }
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    
    public static Set<String> getHosts(Context c) { return new HashSet<>(sp(c).getStringSet("hosts", new HashSet<>())); }
    public static Set<String> getKeywords(Context c) { return new HashSet<>(sp(c).getStringSet("keywords", new HashSet<>())); }
    public static void addHost(Context c, String h) { Set<String> s=getHosts(c); s.add(h.toLowerCase(Locale.ROOT)); sp(c).edit().putStringSet("hosts", s).apply(); }
    public static void addKeyword(Context c, String k) { Set<String> s=getKeywords(c); s.add(k); sp(c).edit().putStringSet("keywords", s).apply(); }
    public static void removeHost(Context c, String h) { Set<String> s=getHosts(c); if(s.remove(h.toLowerCase(Locale.ROOT))) sp(c).edit().putStringSet("hosts", s).apply(); }
    public static void removeKeyword(Context c, String k) { Set<String> s=getKeywords(c); if(s.remove(k)) sp(c).edit().putStringSet("keywords", s).apply(); }
    public static void clear(Context c) { sp(c).edit().remove("hosts").remove("keywords").apply(); }

    public static List<DialogConfig> getDialogs(Context c) {
        String json = sp(c).getString("dialogs", null); List<DialogConfig> list = new ArrayList<>();
        if (json != null) {
            try {
                JSONArray arr = new JSONArray(json);
                for (int i=0; i<arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    list.add(new DialogConfig(o.optString("title"), o.optString("message"), o.optString("button"), o.optInt("type")));
                }
            } catch (Exception ignored) {}
        }
        if (list.isEmpty()) {
            list.add(new DialogConfig(SEVERE_TITLE, SEVERE_MESSAGE, SEVERE_BUTTON, 0));
            list.add(new DialogConfig(GENTLE_TITLE, GENTLE_MESSAGE, GENTLE_BUTTON, 1));
        }
        return list;
    }
    public static void saveDialogs(Context c, List<DialogConfig> list) {
        JSONArray arr = new JSONArray();
        for (DialogConfig d : list) {
            JSONObject o = new JSONObject();
            try { o.put("title", d.title); o.put("message", d.message); o.put("button", d.button); o.put("type", d.type); } catch (Exception ignored) {}
            arr.put(o);
        }
        sp(c).edit().putString("dialogs", arr.toString()).apply();
    }
}
