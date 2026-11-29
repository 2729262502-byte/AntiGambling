package com.example.antigambling;
import android.app.AlertDialog; import android.content.Context; import android.database.Cursor; import android.net.Uri; import android.os.Handler; import android.os.Looper; import android.webkit.*; import java.util.*; import java.util.regex.Pattern;
import de.robv.android.xposed.*; import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;
public class HookEntry implements IXposedHookLoadPackage {
    private static final int HIT_NONE = 0, HIT_SEVERE = 1, HIT_GENTLE = 2;
    private static final Pattern[] BLOCKED_PATTERNS = new Pattern[]{ Pattern.compile("(?i)/(?)(/|\\?|$)"), Pattern.compile("(?i)https?://([^/]*\\.)?(casino|gambling|lottery)\\.[^/]+"), Pattern.compile("(博彩|赌博|赌场|下注|押注)") };
    private static final String[] STATIC_CONTENT_KEYWORDS = { "博彩", "赌博", "赌场", "下注", "押注", "时时彩", "六合彩", "百家乐", "老虎机" };
    private static final Uri URI_HOSTS = Uri.parse("content://com.example.antigambling.provider/hosts"), URI_KEYWORDS = Uri.parse("content://com.example.antigambling.provider/keywords"), URI_DIALOG = Uri.parse("content://com.example.antigambling.provider/dialog");
    private static final Set<String> DYN_HOSTS = new HashSet<>(), DYN_KEYWORDS = new HashSet<>();
    private static final List<String[]> DYN_SEVERE = new ArrayList<>(), DYN_GENTLE = new ArrayList<>();
    private static final Random RANDOM = new Random(); private static long lastRefresh = 0;
    private static final Set<WebView> warningWebViews = Collections.newSetFromMap(new WeakHashMap<>());
    @Override public void handleLoadPackage(LoadPackageParam lpparam) {
        XposedHelpers.findAndHookMethod(WebView.class, "loadUrl", String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) { WebView wv = (WebView) param.thisObject; if(wv==null) return; int hit = checkUrl(wv.getContext(), (String)param.args[0]); if(hit!=HIT_NONE){param.setResult(null);showWarning(wv,(String)param.args[0],hit);} }
            @Override protected void afterHookedMethod(MethodHookParam param) { WebView wv = (WebView) param.thisObject; String url = (String)param.args[0]; if(url!=null && (url.startsWith("http://")||url.startsWith("https://"))) scheduleContentCheck(wv,url); }
        });
        XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, String.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) { WebView wv = (WebView) param.thisObject; if(wv==null) return; int hit = checkUrl(wv.getContext(), (String)param.args[1]); if(hit!=HIT_NONE){param.setResult(true);showWarning(wv,(String)param.args[1],hit);} }
        });
        try { XposedHelpers.findAndHookMethod(WebView.class, "shouldOverrideUrlLoading", WebView.class, WebResourceRequest.class, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam param) { WebView wv = (WebView) param.thisObject; if(wv==null) return; String url = ((WebResourceRequest)param.args[1]).getUrl().toString(); int hit = checkUrl(wv.getContext(), url); if(hit!=HIT_NONE){param.setResult(true);showWarning(wv,url,hit);} }
        }); } catch(Throwable t){}
    }
    private void scheduleContentCheck(WebView wv, String url) { if(wv==null)return; wv.postDelayed(() -> { try { wv.evaluateJavascript("(function(){try{return (document.title||'')+' '+(document.body?document.body.innerText:'');}catch(e){return '';}})()", value -> { if(value==null)return; String text = value.toLowerCase(Locale.ROOT); refreshDynamic(wv.getContext()); if(containsKeyword(text)) showWarning(wv,url,HIT_GENTLE); }); } catch(Throwable t){} }, 2500); }
    private boolean containsKeyword(String text) { for(String kw:STATIC_CONTENT_KEYWORDS) if(text.contains(kw.toLowerCase(Locale.ROOT))) return true; for(String kw:DYN_KEYWORDS) if(text.contains(kw.toLowerCase(Locale.ROOT))) return true; return false; }
    private static void refreshDynamic(Context ctx) { if(ctx==null||System.currentTimeMil-lastRefresh<1000)return; lastRefresh=System.currentTimeMillis(;
        try { Cursor c=ctx.getContentResolver().query(URI_HOSTS,null,null,null,null); if(c!=null){DYN_HOSTS.clear();while(c.moveToNext())DYN_HOSTS.add(c.getString(0).toLowerCase(Locale.ROOT));c.close();} } catch(Throwable t){}
        try { Cursor c=ctx.getContentResolver().query(URI_KEYWORDS,null,null,null,null); if(c!=null){DYN_KEYWORDS.clear();while(c.moveToNext())DYN_KEYWORDS.add(c.getString(0));c.close();} } catch(Throwable t){}
        try { Cursor c=ctx.getContentResolver().query(URI_DIALOG,null,null,null,null); if(c!=null){ List<String[]> sev=new ArrayList<>(),gen=new ArrayList<>(); while(c.moveToNext()){String[] r={c.getString(0),c.getString(1),c.getString(2)};if(c.getInt(3)==1)gen.add(r);else sev.add(r);} c.close(); synchronized(DYN_SEVERE){DYN_SEVERE.clear();DYN_SEVERE.addAll(sev);} synchronized(DYN_GENTLE){DYN_GENTLE.clear();DYN_GENTLE.addAll(gen);} } } catch(Throwable t){}
    }
    private int checkUrl(Context ctx, String url) { if(url==null||url.isEmpty())retuI_NONE; String lower=url.toLowerCase(Locale.ROOT); if(!lower.starlROOT).replaceAll("^www\\.",""); if(DYN_HOSTS.contains(h)) retuDynamic(ctx); if(DYN_HOSTS.contains(h)) return HIT_SEVERE; for(String b:DYN_HOSTS) if(h.endsWith("."+b)) {        for(Pattern p:BLOCKED_PATTERNS) if(p.matcher(url).find()) return HIT_GENTLE;
        for(String kw:DYN_KEYWORDS) if(lower.contains(kw.toLowerCase(Locale.ROOT))) return HIT_GENTLE; return HIT_NONE;
    }
    private void showWarning(WebView wv, String url, int hit) { if(wv==null||wv.getContext()==null||!warningWebViews.add(wv))return; refreshDynamic(wv.getContext()); String[] cfg = null;
        if(hit==HIT_SEVERE) { synchronized(DYN_SEVERE){if(!DYN_SEVERE.isEmpty())cfg=DYN_SEVERE.get(RANDOM.nextInt(DYN_SEVERE.size()));} if(cfg==null)cfg=new String[]{BlacklistStore.SEVERE_TITLE,BlacklistStore.SEVERE_MESSAGE,BlacklistStore.SEVERE_BUTTON}; }
        else { synchronized(DYN_GENTLE){if(!DYN_GENTLE.isEmpty())cfg=DYN_GENTLE.get(RANDOM.nextInt(DYN_GENTLE.size()));} if(cfg==null)cfg=new String[]{BlacklistStore.GENTLE_TITLE,BlacklistStore.GENTLE_MESSAGE,BlacklistStore.GENTLE_BUTTON}; }
        final String title=cfg[0], msg=cfg[1].replace("{url}",url), btn=cfg[2];
        new Handler(Looper.getMainLooper()).post(() -> { try { new AlertDialog.Builder(wv.getContext()).setTitle(title).setMessage(msg).setPositiveButton(btn,(d,w)->{d.dismiss();warningWebViews.remove(wv);wv.post(()->{wv.stopLoading();if(wv.canGoBack())wv.goBack();else wv.loadUrl("about:blank");});}).setCancelable(false).show(); } catch(Exception e){warningWebViews.remove(wv);} });
    }
}
