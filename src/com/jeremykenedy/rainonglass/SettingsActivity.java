package com.jeremykenedy.rainonglass;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

public final class SettingsActivity extends Activity {
  private SharedPreferences preferences;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    preferences = PreferenceManager.getDefaultSharedPreferences(this);
    ScrollView scroll = new ScrollView(this);
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(56, 32, 56, 32);
    scroll.addView(content);
    TextView title = new TextView(this);
    title.setText("Rain on Glass settings");
    title.setTextSize(28);
    title.setPadding(0, 0, 0, 20);
    content.addView(title);
    Button preview = new Button(this);
    preview.setText("Preview animation");
    preview.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View view) {
            startActivity(new Intent(SettingsActivity.this, PreviewActivity.class));
          }
        });
    content.addView(preview);
    addChoice(
        content,
        "Window lighting",
        "background",
        new String[] {"night", "overcast", "random"},
        new String[] {"Night", "Overcast", "Random"},
        "night");
    addChoice(
        content,
        "Rain density",
        "density",
        new String[] {"few", "handful", "many", "heavy", "downpour", "random"},
        new String[] {"A few", "A handful", "Many", "Heavy rain", "Downpour", "Random"},
        "handful");
    addChoice(
        content,
        "Rain speed",
        "motion",
        new String[] {"slow", "steady", "fast", "random"},
        new String[] {"Slow", "Steady", "Fast", "Random"},
        "steady");
    addChoice(
        content,
        "Distant light",
        "city_glow",
        new String[] {"off", "on", "random"},
        new String[] {"Off", "On", "Random"},
        "on");
    addChoice(
        content,
        "Glass focus",
        "focus",
        new String[] {"soft", "crisp", "random"},
        new String[] {"Soft", "Crisp", "Random"},
        "soft");
    for (String[] option : RainSettings.OPTIONS) {
      addChoice(
          content, option[1], option[0], option[3].split("\\|"), option[4].split("\\|"), option[2]);
    }
    Button importBackground = new Button(this);
    importBackground.setText("Choose your own background");
    importBackground.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View view) {
            try {
              startActivityForResult(
                  new Intent(Intent.ACTION_OPEN_DOCUMENT)
                      .setType("image/*")
                      .addCategory(Intent.CATEGORY_OPENABLE),
                  51);
            } catch (android.content.ActivityNotFoundException missing) {
              new android.app.AlertDialog.Builder(SettingsActivity.this)
                  .setTitle("Custom background")
                  .setMessage(
                      "Copy a JPEG or PNG named background.jpg into "
                          + getExternalFilesDir(null)
                          + ". It is used the next time Preview or the screensaver starts.")
                  .setPositiveButton("OK", null)
                  .show();
            }
          }
        });
    content.addView(importBackground);
    Button removeBackground = new Button(this);
    removeBackground.setText("Use bundled background");
    removeBackground.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View view) {
            new java.io.File(getFilesDir(), "background.jpg").delete();
            java.io.File external = getExternalFilesDir(null);
            if (external != null) new java.io.File(external, "background.jpg").delete();
            android.widget.Toast.makeText(SettingsActivity.this, "Bundled background selected", 0)
                .show();
          }
        });
    content.addView(removeBackground);
    CheckBox randomize = new CheckBox(this);
    randomize.setText("Randomize lighting, density, speed, glow and focus each start");
    randomize.setTextSize(18);
    randomize.setChecked(preferences.getBoolean("randomize_all", false));
    randomize.setOnCheckedChangeListener(
        new android.widget.CompoundButton.OnCheckedChangeListener() {
          @Override
          public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
            preferences.edit().putBoolean("randomize_all", checked).apply();
          }
        });
    content.addView(randomize);
    Button credits = new Button(this);
    credits.setText("Credits and licenses");
    credits.setOnClickListener(
        new View.OnClickListener() {
          @Override
          public void onClick(View view) {
            CreditsDialog.show(SettingsActivity.this);
          }
        });
    content.addView(credits);
    setContentView(scroll);
  }

  @Override
  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != 51 || result != RESULT_OK || data == null || data.getData() == null) return;
    final android.net.Uri uri = data.getData();
    new Thread(
            new Runnable() {
              @Override
              public void run() {
                boolean saved = false;
                try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
                  java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                  byte[] block = new byte[8192];
                  int n;
                  while ((n = in.read(block)) != -1) {
                    if (bytes.size() + n > 16 * 1024 * 1024) throw new java.io.IOException();
                    bytes.write(block, 0, n);
                  }
                  android.graphics.BitmapFactory.Options options =
                      new android.graphics.BitmapFactory.Options();
                  options.inJustDecodeBounds = true;
                  byte[] encoded = bytes.toByteArray();
                  android.graphics.BitmapFactory.decodeByteArray(
                      encoded, 0, encoded.length, options);
                  if (options.outWidth < 1
                      || options.outHeight < 1
                      || options.outWidth > 16000
                      || options.outHeight > 16000) throw new java.io.IOException();
                  int sample = 1;
                  while (Math.max(options.outWidth, options.outHeight) / sample > 1920) sample *= 2;
                  options.inJustDecodeBounds = false;
                  options.inSampleSize = sample;
                  android.graphics.Bitmap bitmap =
                      android.graphics.BitmapFactory.decodeByteArray(
                          encoded, 0, encoded.length, options);
                  if (bitmap == null) throw new java.io.IOException();
                  android.util.AtomicFile file =
                      new android.util.AtomicFile(
                          new java.io.File(getFilesDir(), "background.jpg"));
                  java.io.FileOutputStream out = file.startWrite();
                  try {
                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, out))
                      throw new java.io.IOException();
                    file.finishWrite(out);
                  } catch (java.io.IOException error) {
                    file.failWrite(out);
                    throw error;
                  } finally {
                    bitmap.recycle();
                  }
                  saved = true;
                } catch (java.io.IOException | RuntimeException failure) {
                }
                final boolean success = saved;
                runOnUiThread(
                    new Runnable() {
                      @Override
                      public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        new android.app.AlertDialog.Builder(SettingsActivity.this)
                            .setTitle("Custom background")
                            .setMessage(
                                success
                                    ? "Background saved. Open Preview to see it."
                                    : "Choose a readable image smaller than 16 MB. Your current background is kept.")
                            .setPositiveButton("OK", null)
                            .show();
                      }
                    });
              }
            },
            "rain-background-import")
        .start();
  }

  private void addChoice(
      LinearLayout content,
      String title,
      String key,
      String[] values,
      String[] labels,
      String fallback) {
    TextView label = new TextView(this);
    label.setText(title);
    label.setTextSize(18);
    label.setPadding(0, 16, 0, 4);
    content.addView(label);
    Spinner spinner = new Spinner(this);
    spinner.setFocusable(true);
    spinner.setFocusableInTouchMode(true);
    spinner.setGravity(Gravity.CENTER_VERTICAL);
    ArrayAdapter<String> adapter =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    spinner.setAdapter(adapter);
    String selected = preferences.getString(key, fallback);
    for (int i = 0; i < values.length; i++) if (values[i].equals(selected)) spinner.setSelection(i);
    spinner.setOnItemSelectedListener(
        new android.widget.AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(
              android.widget.AdapterView<?> parent, View view, int position, long id) {
            preferences.edit().putString(key, values[position]).apply();
          }

          @Override
          public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    content.addView(spinner);
  }
}
