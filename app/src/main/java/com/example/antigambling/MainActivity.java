package com.example.antigambling;

import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 50, 50, 50);

        EditText input = new EditText(this);
        input.setHint("输入网址或关键词");
        layout.addView(input);

        Button btn = new Button(this);
        btn.setText("添加到黑名单");
        layout.addView(btn);
        
        TextView info = new TextView(this);
        info.setText("当前黑名单：域名 " + BlacklistStore.getHosts(this).size() + " 个");
        layout.addView(info);

        btn.setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (!text.isEmpty()) {
                for (String p : text.split("[\\s,]+")) {
                    if (p.contains(".")) BlacklistStore.addHost(this, p);
                    else BlacklistStore.addKeyword(this, p);
                }
                Toast.makeText(this, "已添加", Toast.LENGTH_SHORT).show();
                input.setText("");
                info.setText("当前黑名单：域名 " + BlacklistStore.getHosts(this).size() + " 个");
            }
        });
        setContentView(layout);
    }
}
