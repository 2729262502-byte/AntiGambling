package com.example.antigambling;

import android.app.*;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout mainLayout;
    private TextView tvStats;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        ScrollView scroll = new ScrollView(this);
        mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(50, 50, 50, 50);
        scroll.addView(mainLayout);
        setContentView(scroll);

        TextView title1 = new TextView(this); title1.setText("① 添加黑名单"); title1.setTextSize(18); mainLayout.addView(title1);
        EditText etInput = new EditText(this); etInput.setHint("输入域名或关键词，空格分隔"); mainLayout.addView(etInput);
        Button btnAdd = new Button(this); btnAdd.setText("添加到黑名单"); mainLayout.addView(btnAdd);
        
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

        TextView title2 = new TextView(this); title2.setText("\n② 黑名单管理"); title2.setTextSize(18); mainLayout.addView(title2);
        LinearLayout row1 = new LinearLayout(this); row1.setOrientation(LinearLayout.HORIZONTAL);
        Button btnViewHosts = new Button(this); btnViewHosts.setText("查看域名");
        Button btnViewKeywords = new Button(this); btnViewKeywords.setText("查看关键词");
        Button btnClear = new Button(this); btnClear.setText("清空");
        row1.addView(btnViewHosts); row1.addView(btnViewKeywords); row1.addView(btnClear);
        mainLayout.addView(row1);

        btnViewHosts.setOnClickListener(v -> showList(true));
        btnViewKeywords.setOnClickListener(v -> showList(false));
        btnClear.setOnClickListener(v -> {
            BlacklistStore.clear(this); refreshStats(); Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show();
        });

        TextView title3 = new TextView(this); title3.setText("\n③ 弹窗文案管理"); title3.setTextSize(18); mainLayout.addView(title3);
        Button btnDialog = new Button(this); btnDialog.setText("管理弹窗文案 (严厉/温和)"); mainLayout.addView(btnDialog);
        btnDialog.setOnClickListener(v -> openDialogList());

        tvStats = new TextView(this); tvStats.setPadding(0, 50, 0, 0); tvStats.setTextSize(14); mainLayout.addView(tvStats);
        refreshStats();
    }
    private void refreshStats() {
    tvStats.setText("当前状态：\n域名 " + BlacklistStore.getHosts(this).size() + " 个\n关键词 " + BlacklistStore.getKeywords(this).size() + " 个");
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
