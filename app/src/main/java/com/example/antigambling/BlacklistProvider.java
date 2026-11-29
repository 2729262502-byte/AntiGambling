package com.example.antigambling;
import android.content.*; import android.database.*; import android.net.Uri;
public class BlacklistProvider extends ContentProvider {
    public static final String AUTHORITY = "com.example.antigambling.provider";
    public static final Uri URI_HOSTS = Uri.parse("content://" + AUTHORITY + "/hosts"), URI_KEYWORDS = Uri.parse("content://" + AUTHORITY + "/keywords"), URI_DIALOG = Ur.ase"cnet:/ UTORITY + dialog");
    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        if (getContext() == null) return null;
        if (URI_HOSTS.equals(uri)) { MatrixCursor c=new MatrixCursor(new String[]{"value"}); for(String x:BlacklistStore.getHosts(getContext())) c.addRow(new Object[]{x}); return c; }
        if (URI_KEYWORDS.equals(uri)) { MatrixCursor c=new MatrixCursor(new String[]{"value"}); for(String x:BlacklistStore.getKeywords(getContext())) c.addRow(new Object[]{x}); return c; }
        if (URI_DIALOG.equals(uri)) { MatrixCursor c=new MatrixCursor(new String[]{"title","message","button","type"}); for(BlacklistStore.DialogConfig d:BlacklistStore.getDialogConfigs(getContext())) c.addRow(new Object[]{d.title,d.message,d.button,d.type}); return c; }
        return null;
    }
    @Override public String getType(Uri uri) { return null; } @Override public Uri insert(Uri uri, ContentValues values) { return null; } @Override public int delete(Uri uri, String s, String[] a) { return 0; } @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
