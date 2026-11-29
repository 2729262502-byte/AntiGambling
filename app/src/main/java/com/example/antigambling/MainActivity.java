package com.example.antigambling;
import android.app.*; import android.os.Bundle; import android.text.InputType; import android.view.Gravity; import android.view.ViewGroup; import android.widget.*; import java.util.*;
public class MainActivity exds Activity {
    private EditText etManual; private1 ID_GENTLE = 10002;
    @Override protec   super.onCreate(s); setContentView(R.layout.activity_main);
        etManual = findViewById(R.id.etManual); btnAddManual = findVied(R.id.btnAddManual); btnVidbtnViewKeywords); btnClear = findViewById(R.id.btnClear); btnManageDialog = findViewById(R.id.btnManageDialog); tvStats = findViewById(R.id.tvStats);
        btnAddManual.setOnClickListener(v -> addManual()); btnViewHosts.setOnClickListener(v -> showList(true)); btnViewKeywords.setOnClickListener(v -> showList(false)); btnClear.setOnClickListener(v -> confirmClear()); btnManageDialog.setOnClickListener(v -> openConfigList());
        refreshStats();
    }
    private void addManual() {
        String s = etManual.getText().toString().trim(); if (s.isEmpty()) return;
        String[] parts = s.split("[\\s,，;；\\n]+"); Set<String> hosts = new LinkedHashSet<>(), keywords = new LinkedHashSet<>();
        for (String p : parts) { if (p.isEmpty()) continue; if (p.matches("^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}$")) { BlacklistStore.addHost(this, p); hosts.add(p); } else { BlacklistStore.addKeyword(this, p); keywords.add(p); } }
        etManual.setText(""); refreshStats();
        StringBuilder sb = new StringBuilder(); if (!hosts.isEmpty()) sb.append("域名(严厉版):\n").append(String.join(", ", hosts)).append("\n\n"); if (!keywords.isEmpty()) sb.append("关键词(温和版):\n").append(String.join(", ", keywords));
        new AlertDialog.Builder(this).setTitle("添加成功").setMessage(sb.toString().trim()).setPositiveButton("知道了", null).show();
    }
    private void showList(boolean isHost) {
        Set<String> set = isHost ? BlacklistStore.getHosts(this) : BlacklistStore.getKeywords(this); if (set.isEmpty()) { Toast.makeText(this, "列表为空", Toast.LENGTH_SHORT).show(); return; }
        List<String> items = new ArrayList<>(set); Collections.sort(items);
        new AlertDialog.Builder(this).setTitle(isHost ? "域名黑名单" : "关键词黑名单").setItems(items.toArray(new String[0]), (d, which) -> {
            new AlertDialog.Builder(this).setTitle("删除确认").setMessage("确定删除：" + items.get(which)).setPositiveButton("删除", (d2, w2) -> { if (isHost) BlacklistStore.removeHost(this, items.get(which)); else BlacklistStore.removeKeyword(this, items.get(which)); refreshStats(); showList(isHost); }).setNegativeButton("取消", null).show();
        }).setNegativeButton("关闭", null).show();
    }
