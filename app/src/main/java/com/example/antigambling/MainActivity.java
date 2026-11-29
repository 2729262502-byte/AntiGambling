package com.example.antigambling;

import android.app.*;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private TextView tvStats;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        
        ScrollView scroll = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#121212"), Color.parseColor("#2A2A35")}
        );
        scroll.setBackground(bg);
        
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(50, 80, 50, 50);
        scroll.addView(root);
        setContentView(scroll);

        TextView header = new TextView(this);
        header.setText("戒赌卫士");
        header.setTextColor(Color.WHITE);
        header.setTextSize(32f);
        header.setGravity(Gravity.CENTER);
        header.setTypeface(null, android.graphics.Typeface.BOLD);
        header.setPadding(0, 0, 0, 60);
        root.addView(header);

        // ================= 卡片 1：添加黑名单 =================
        LinearLayout card1 = createGlassCard();
        addTitle(card1, "① 添加黑名单");
        
        EditText etInput = new EditText(this);
        etInput.setHint("输入域名或关键词，空格分隔");
        etInput.setHintTextColor(Color.parseColor("#88FFFFFF"));
        etInput.setTextColor(Color.WHITE);
        etInput.setBackground(createGlassBg("#1AFFFFFF", 30, "#33FFFFFF"));
        etInput.setPadding(30, 20, 30, 20);
        card1.addView(etInput);

        Button btnAdd = createGlassBtn("添加到黑名单", "#CCFFFFFF", Color.BLACK);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p1.topMargin = 30;
        card1.addView(btnAdd, p1);
        root.addView(card1);

        btnAdd.setOnClickListener(v -> {
            String text = etInput.getText().toString().trim();
            if(!text.isEmpty()) {
                for(String p : text.split("[\\s,]+")) {
                    if(p.matches("^[a-zA-Z0-9][a-zA-Z0-9.-]*\\.[a-zA-Z]{2,}$")) BlacklistStore.addHost(this, p);
                    else BlacklistStore.addKeyword(this, p);
                }
                etInput.setText(""); refreshStats(); Toast.makeText(this, "已添加", Toast.LENGTH_SHORT).show();
            }
        });
            // ================= 卡片 2：黑名单管理 =================
    LinearLayout card2 = createGlassCard();
    addTitle(card2, "② 黑名单管理");
    
    LinearLayout row1 = new LinearLayout(this);
    row1.setOrientation(LinearLayout.HORIZONTAL);
    row1.setGravity(Gravity.CENTER);
    
    Button btnViewHosts = createGlassBtn("查看域名", "#26FFFFFF", Color.WHITE);
    Button btnViewKeywords = createGlassBtn("查看关键词", "#26FFFFFF", Color.WHITE);
    Button btnClear = createGlassBtn("清空", "#33FF5555", Color.WHITE);

    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.rightMargin = 10;
    row1.addView(btnViewHosts, lp);
    row1.addView(btnViewKeywords, lp);
    row1.addView(btnClear, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    
    card2.addView(row1);
    root.addView(card2);

    btnViewHosts.setOnClickListener(v -> showList(true));
    btnViewKeywords.setOnClickListener(v -> showList(false));
    btnClear.setOnClickListener(v -> {
        BlacklistStore.clear(this); refreshStats(); Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show();
    });

    // ================= 卡片 3：弹窗文案 =================
    LinearLayout card3 = createGlassCard();
    addTitle(card3, "③ 弹窗文案管理");
    
    Button btnDialog = createGlassBtn("管理弹窗文案 (严厉/温和)", "#26FFFFFF", Color.WHITE);
    card3.addView(btnDialog, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.addView(card3);

    btnDialog.setOnClickListener(v -> openDialogList());

    // ================= 底部状态栏 =================
    tvStats = new TextView(this);
    tvStats.setPadding(0, 60, 0, 0);
    tvStats.setTextSize(14);
    tvStats.setTextColor(Color.parseColor("#99FFFFFF"));
    tvStats.setGravity(Gravity.CENTER);
    root.addView(tvStats);
    refreshStats();
    }
    // ================= 辅助方法：生成玻璃卡片 =================
private LinearLayout createGlassCard() {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackground(createGlassBg("#26FFFFFF", 60, "#4DFFFFFF"));
    card.setPadding(40, 40, 40, 40);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.bottomMargin = 50;
    card.setLayoutParams(lp);
    return card;
}

private void addTitle(LinearLayout parent, String text) {
    TextView tv = new TextView(this);
    tv.setText(text);
    tv.setTextColor(Color.WHITE);
    tv.setTextSize(18f);
    tv.setTypeface(null, android.graphics.Typeface.BOLD);
    tv.setPadding(0, 0, 0, 30);
    parent.addView(tv);
}

private GradientDrawable createGlassBg(String fillColor, int radius, String strokeColor) {
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(Color.parseColor(fillColor));
    bg.setCornerRadius(radius);
    bg.setStroke(2, Color.parseColor(strokeColor));
    return bg;
}

private Button createGlassBtn(String text, String bgColor, int textColor) {
    Button btn = new Button(this);
    btn.setText(text);
    btn.setTextColor(textColor);
    btn.setTextSize(15f);
    btn.setAllCaps(false);
    btn.setBackground(createGlassBg(bgColor, 40, "#33FFFFFF"));
    btn.setStateListAnimator(null);
    btn.setPadding(20, 20, 20, 20);
    return btn;
}
    // ================= 核心交互逻辑 =================
private void refreshStats() {
    tvStats.setText("当前状态：域名 " + BlacklistStore.getHosts(this).size() + " 个  |  关键词 " + BlacklistStore.getKeywords(this).size() + " 个");
}

private void showList(boolean isHost) {
    Set<String> set = isHost ? BlacklistStore.getHosts(this) : BlacklistStore.getKeywords(this);
    if (set.isEmpty()) { Toast.makeText(this, "列表为空", Toast.LENGTH_SHORT).show(); return; }
    List<String> items = new ArrayList<>(set); Collections.sort(items);
    new AlertDialog.Builder(this).setTitle(isHost ? "点击删除域名" : "点击删除关键词")
        .setItems(items.toArray(new String[0]), (d, which) -> {
            if (isHost) BlacklistStore.removeHost(this, items.get(which));
            else BlacklistStore.removeKeyword(this, items.get(which));
            refreshStats(); showList(isHost);
        }).setNegativeButton("关闭", null).show();
}
        private void openDialogList() {
        List<BlacklistStore.DialogConfig> list = BlacklistStore.getDialogs(this);
        String[] titles = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            titles[i] = (i + 1) + ". [" + (list.get(i).type == 0 ? "严厉" : "温和") + "] " + list.get(i).title;
        }
        new AlertDialog.Builder(this).setTitle("点击编辑文案")
            .setItems(titles, (d, which) -> editDialog(which))
            .setNeutralButton("新增", (d, w) -> editDialog(-1))
            .setNegativeButton("关闭", null).show();
    }

    private void editDialog(int index) {
        List<BlacklistStore.DialogConfig> list = BlacklistStore.getDialogs(this);
        boolean isNew = index == -1;
        BlacklistStore.DialogConfig cur = isNew ? new BlacklistStore.DialogConfig("", "", "", 0) : list.get(index);

        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(50,50,50,50);
        RadioGroup rg = new RadioGroup(this);
        RadioButton rb1 = new RadioButton(this); rb1.setText("严厉版(域名拦截)"); rb1.setId(1);
        RadioButton rb2 = new RadioButton(this); rb2.setText("温和版(关键词拦截)"); rb2.setId(2);
        rg.addView(rb1); rg.addView(rb2); if (cur.type == 0) rb1.setChecked(true); else rb2.setChecked(true); root.addView(rg);

        EditText etTitle = new EditText(this); etTitle.setHint("标题"); etTitle.setText(cur.title); root.addView(etTitle);
        EditText etMsg = new EditText(this); etMsg.setHint("正文 {url}替换网址"); etMsg.setMinLines(3); etMsg.setText(cur.message); root.addView(etMsg);
        EditText etBtn = new EditText(this); etBtn.setHint("按钮文字"); etBtn.setText(cur.button); root.addView(etBtn);

        AlertDialog.Builder b = new AlertDialog.Builder(this)
            .setTitle(isNew ? "新增文案" : "编辑文案").setView(root)
            .setPositiveButton("保存", (d, w) -> {
                int type = rg.getCheckedRadioButtonId() == 1 ? 0 : 1;
                String t = etTitle.getText().toString();
                List<BlacklistStore.DialogConfig> curList = BlacklistStore.getDialogs(this);
                if (isNew) curList.add(new BlacklistStore.DialogConfig(t, etMsg.getText().toString(), etBtn.getText().toString(), type));
                else curList.set(index, new BlacklistStore.DialogConfig(t, etMsg.getText().toString(), etBtn.getText().toString(), type));
                BlacklistStore.saveDialogs(this, curList);
            });
        if (!isNew) b.setNegativeButton("删除", (d, w) -> {
            List<BlacklistStore.DialogConfig> curList = BlacklistStore.getDialogs(this);
            curList.remove(index); BlacklistStore.saveDialogs(this, curList);
        });
        b.show();
    }
}
