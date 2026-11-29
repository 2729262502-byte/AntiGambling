package com.example.antigambling;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;
public class BlacklistStore {
    private static final String PREF = "blacklist", KEY_HOSTS = "hosts", KEY_KEYWORDS = "keywords", KEY_CONFIGS = "dialog_configs";
    public static final int TYPE_SEVERE = 0, TYPE_GENTLE = 1;
    public static final String SEVERE_TITLE = "⚠️ 高风险网站拦截", SEVERE_MESSAGE = "检测到您正在尝试访问赌博网站：\n\n{url}\n\n赌博违法，十赌十输。\n想想家人，立刻离开。", SEVER "即开";
    public static final String GENTLE_TITLE = "⚠️ 温馨提示", GENTLE_MESSAGE = "这个页面可能涉及赌博内容：\n\n{url}\n\n赌博危害很大，为了您和家人的幸福，建议关闭此页面。", GENTLE_BUTTON = "好的，我知道了";
    public static class DialogConfig {
        public String title, message, button; public int type;
        public DialogConfig(String t, String m, String b, int type) { this.title = t; this.message = m; this.button = b; this.type = type; }
    }
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    public static Set<String> getHosts(Context c) { return new HashSet<>(sp(c).getStringSet(KEY_HOSTS, new HashSet<>())); }
    public static Set<String> getKeywords(Context c) { return new HashSet<>(sp(c).getStringSet(KEY_KEYWORDS, new HashSet<>())); }
    public static void addHost(Context c, String host) { if(host==null||host.isEmpty())return; Set<String> s=getHosts(c); s.add(host.toLowerCase(Locale.ROOT)); sp(c).edit().putStringSet(KEY_HOSTS,s).apply(); }
    public static void addKeyword(Context c, String kw) { if(kw==null||kw.trim().isEmpty())return; Set<String> s=getKeywords(
    public static void removeHost(Context c, String host) { if(host==null)return; Set<String> s=getHosts(c); if(s.remove(host.toLowerCase(Locale.ROOT))) sp(c).edit().putStringSet(KEY_HOSTS,s).apply(); }
    public static void removeKeyword(Context c, String kw) { if(kw==null)return; Set<String> s=getKeywords(c); if(s.remove(kw)) sp(c).edit().putStringSet(KEY_KEYWORDS,s).apply(); }
    public static List<DialogConfig> getDialogConfigs(Context c) {
        String json = sp(c).getString(KEY_CONFIGS, null); List<DialogConfig> list = new ArrayList<>();
        if (json != null) { try { JSONArray arr = new JSONArray(json); for (int i=0; i<arr.length(); i++) { JSONObject o=arr.getJSONObject(i); int type=o.optInt("type",0); String t=o.optString("title",""), m=o.optString("message",""), b=o.optString("button",""); if(t.isEmpty())t=type==0?SEVERE_TITLE:GENTLE_TITLE; if(m.isEmpty())m=type==0?SEVERE_MESSAGE:GENTLE_MESSAGE; if(b.isEmpty())b=type==0?SEVERE_BUTTON:GENTLE_BUTTON; list.add(new DialogConfig(t,m,b,type)); } } catch (Exception ignored) {} }
        if (list.isEmpty()) { list.add(new DialogConfig(SEVERE_TITLE,SEVERE_MESSAGE,SEVERE_BUTTON,0)); list.add(new DialogConfig(GENTLE_TITLE,GENTLE_MESSAGE,GENTLE_BUTTON,1)); }
        return list;
    }
    public static void saveDialogConfigs(Context c, List<DialogConfig> list) {
        if(list==null||list.isEmpty()){sp(c).edit().remove(KEY_CONFIGS).apply();return;}
        JSONArray arr = new JSONArray(); for (DialogConfig d : list) { JSONObject o = new JSONObject(); try { o.put("type",d.type); o.put("title",d.title); o.put("message",d.message); o.put("button",d.button); } catch (Exception ignored) {} arr.put(o); }
        sp(c).edit().putString(KEY_CONFIGS, arr.toString()).apply();
    }
    public static void clearBlacklist(Context c) { sp(c).edit().remove(KEY_HOSTS).remove(KEY_KEYWORDS).apply(); }
}
