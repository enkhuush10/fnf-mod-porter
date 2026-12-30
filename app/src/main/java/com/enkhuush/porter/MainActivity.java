package com.enkhuush.porter;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.nio.file.*;

public class MainActivity extends Activity {
    private EditText key, model;
    private TextView log;
    private Button pick;
    private Uri input;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 80, 40, 40);
        key = new EditText(this);
        key.setHint("Gemini API key (blank = skip scripts)");
        key.setInputType(0x81);
        model = new EditText(this);
        model.setText("gemini-flash-latest");
        pick = new Button(this);
        pick.setText("Choose Psych mod .zip");
        log = new TextView(this);
        log.setTextIsSelectable(true);
        box.addView(key);
        box.addView(model);
        box.addView(pick);
        box.addView(log);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        pick.setOnClickListener(v -> startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip"), 1));
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (res != RESULT_OK || data == null) return;
        if (req == 1) {
            input = data.getData();
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                    .putExtra(Intent.EXTRA_TITLE, "vslice-mod.zip"), 2);
        } else {
            convert(data.getData());
        }
    }

    private void convert(Uri output) {
        String k = key.getText().toString().trim();
        String m = model.getText().toString().trim();
        pick.setEnabled(false);
        log.setText("Converting...\n");
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        new Thread(() -> {
            String result;
            File temp = new File(getCacheDir(), "input.zip");
            try {
                try (InputStream in = getContentResolver().openInputStream(input)) {
                    Files.copy(in, temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                try (OutputStream out = getContentResolver().openOutputStream(output, "wt")) {
                    result = new Porter(k, m, s -> runOnUiThread(() -> log.append(s + "\n"))).run(temp, out);
                }
            } catch (Exception e) {
                result = "Failed: " + e;
            }
            temp.delete();
            String done = result;
            runOnUiThread(() -> {
                log.append("\n" + done);
                pick.setEnabled(true);
            });
        }).start();
    }
}
