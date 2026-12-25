package com.mineogo.jidutool;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.PictureDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.OvalShape;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONArray;
import org.json.JSONObject;

import androidx.appcompat.app.AppCompatActivity;

import com.caverock.androidsvg.SVG;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class Entry extends AppCompatActivity {
    private TextInputEditText urlField;
    private TextInputEditText passField;
    private TextView log;
    private ScrollView logScroll;
    private MaterialCardView successCard;
    private TextView sshText;
    private MaterialCardView ledCard;
    private LinearProgressIndicator progress;
    private MaterialButton startButton;
    private Chip[] chips;
    private View shellView;
    private String targetHost;
    private String sshLine;
    private Rig.Sink sink;
    private final boolean[] busy = new boolean[1];

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Drawable svg(String name, String color) {
        try {
            InputStream in = getAssets().open("icons/" + name + ".svg");
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int n;
            while ((n = in.read(chunk)) > 0) {
                buf.write(chunk, 0, n);
            }
            in.close();
            String text = new String(buf.toByteArray(), StandardCharsets.UTF_8).replace("currentColor", color);
            SVG parsed = SVG.getFromString(text);
            parsed.setDocumentWidth(dp(24));
            parsed.setDocumentHeight(dp(24));
            return new PictureDrawable(parsed.renderToPicture());
        } catch (Exception e) {
            logLine("[ui] svg " + name + " failed :: " + e);
            return new ColorDrawable(Color.TRANSPARENT);
        }
    }

    private TextView label(String text, int size, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.08f);
        return tv;
    }

    private MaterialCardView card() {
        MaterialCardView cv = new MaterialCardView(this);
        cv.setRadius(dp(18));
        cv.setStrokeWidth(dp(1));
        cv.setStrokeColor(ColorStateList.valueOf(Color.parseColor("#49454F")));
        cv.setCardBackgroundColor(Color.parseColor("#1D1B20"));
        cv.setCardElevation(0f);
        return cv;
    }

    private void logLine(String text) {
        runOnUiThread(() -> {
            if (log == null) {
                return;
            } else {
                String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
                log.append(stamp + " " + text + "\n");
                logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
            }
        });
    }

    private void setLed(int color) {
        final String h = targetHost;
        new Thread(() -> Lamp.apply(h, color, this::logLine)).start();
    }

    private void captureShot(View view) {
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            logLine("[ui] screenshot has no size yet");
            return;
        } else if (Build.VERSION.SDK_INT >= 29) {
            try {
                Bitmap bmp = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                view.draw(canvas);
                String name = "jidu-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".png";
                ContentValues vals = new ContentValues();
                vals.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                vals.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                vals.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/airfiber-jbr3ak");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, vals);
                if (uri == null) {
                    logLine("[ui] screenshot insert failed");
                } else {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os == null) {
                        logLine("[ui] screenshot stream failed");
                    } else {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                        os.close();
                        logLine("[ui] screenshot saved Pictures/airfiber-jbr3ak/" + name);
                    }
                }
            } catch (Exception e) {
                logLine("[ui] screenshot error :: " + e);
            }
        } else if (Build.VERSION.SDK_INT >= 26) {
            try {
                Bitmap bmp = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                view.draw(canvas);
                String name = "jidu-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".png";
                File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                if (dir == null) {
                    logLine("[ui] screenshot dir unavailable");
                } else {
                    File out = new File(dir, name);
                    OutputStream os = new FileOutputStream(out);
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                    os.close();
                    logLine("[ui] screenshot saved " + out.getAbsolutePath());
                }
            } catch (Exception e) {
                logLine("[ui] screenshot error :: " + e);
            }
        } else {
            logLine("[ui] screenshot unsupported");
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.bar, menu);
        MenuItem shot = menu.findItem(R.id.shot);
        shot.setIcon(svg("camera", "#E6E0E9"));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.shot) {
            captureShot(shellView);
            return true;
        } else if (item.getItemId() == R.id.updates) {
            checkForUpdates();
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
    }

    private void checkForUpdates() {
        logLine("[upd] " + getString(R.string.update_checking));
        new Thread(() -> {
            try {
                URL api = new URL("https://api.github.com/repos/MINEOGO/JIDU-JBR3AK/releases/latest");
                HttpURLConnection con = (HttpURLConnection) api.openConnection();
                con.setRequestMethod("GET");
                con.setRequestProperty("User-Agent", "airfiber-jbr3ak-updater");
                con.setConnectTimeout(10000);
                con.setReadTimeout(15000);
                int code = con.getResponseCode();
                if (code != 200) {
                    new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), "http " + code)));
                    return;
                }
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                InputStream in = con.getInputStream();
                byte[] chunk = new byte[4096];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buf.write(chunk, 0, n);
                }
                in.close();
                con.disconnect();
                JSONObject release = new JSONObject(new String(buf.toByteArray(), StandardCharsets.UTF_8));
                final String tag = release.optString("tag_name", "");
                final String version = tag.startsWith("v") ? tag.substring(1) : tag;
                final String current = installedVersion();
                String foundUrl = "";
                JSONArray assets = release.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i = i + 1) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) {
                            continue;
                        }
                        String name = a.optString("name", "");
                        if (name.endsWith(".apk")) {
                            foundUrl = a.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                final String url = foundUrl;
                if (url.isEmpty()) {
                    new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + getString(R.string.update_failed, "no apk asset")));
                    return;
                }
                if (version.equals(current)) {
                    new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + getString(R.string.update_up_to_date)));
                } else {
                    new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_found), version)));
                    downloadUpdate(url, version);
                }
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), e)));
            }
        }).start();
    }

    private void downloadUpdate(String url, String version) {
        new Thread(() -> {
            try {
                new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + getString(R.string.update_downloading)));
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                con.setRequestMethod("GET");
                con.setConnectTimeout(15000);
                con.setReadTimeout(60000);
                con.connect();
                int code = con.getResponseCode();
                if (code != 200) {
                    new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), "download http " + code)));
                    return;
                }
                File apk = new File(getCacheDir(), "airfiber-jbr3ak-update.apk");
                OutputStream os = new java.io.FileOutputStream(apk);
                InputStream in = con.getInputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    os.write(chunk, 0, n);
                }
                in.close();
                os.close();
                con.disconnect();
                new Handler(Looper.getMainLooper()).post(() -> {
                    logLine("[upd] " + getString(R.string.update_done));
                    promptInstall(apk);
                });
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), e)));
            }
        }).start();
    }

    private void promptInstall(File apk) {
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.update_install_title))
                .setMessage(getString(R.string.update_install_msg))
                .setPositiveButton(getString(R.string.update_install_now), (d, w) -> installApk(apk))
                .setNegativeButton(getString(R.string.update_install_later), null)
                .show();
    }

    private void installApk(File apk) {
        try {
            Uri uri = FileProvider.getUriForFile(this, "com.mineogo.jidutool.fileprovider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
        } catch (Exception e) {
            logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), e));
        }
    }

    private String installedVersion() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Color.parseColor("#141218"));
        getWindow().setNavigationBarColor(Color.parseColor("#141218"));

        sink = this::logLine;

        int surface = Color.parseColor("#141218");
        int onSurface = Color.parseColor("#E6E0E9");
        int onSurfaceVariant = Color.parseColor("#CAC4D0");
        int primary = Color.parseColor("#FFB4AB");
        int outline = Color.parseColor("#938F99");

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(surface);
        shellView = shell;

        MaterialToolbar bar = new MaterialToolbar(this);
        bar.setBackgroundColor(surface);
        bar.setTitle(R.string.app_name);
        bar.setTitleTextColor(onSurface);
        bar.setNavigationIcon(svg("zap", "#FFB4AB"));
        bar.setNavigationContentDescription(R.string.app_name);
        shell.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(28));
        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            root.setPadding(dp(18) + insets.getSystemWindowInsetLeft(),
                    dp(12) + insets.getSystemWindowInsetTop(),
                    dp(18) + insets.getSystemWindowInsetRight(),
                    dp(28) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        outer.addView(root);
        shell.addView(outer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextInputLayout urlBox = new TextInputLayout(this);
        urlBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        urlBox.setHint("Admin panel URL");
        urlBox.setStartIconDrawable(svg("wifi", "#CAC4D0"));
        urlBox.setStartIconContentDescription("Router address");
        urlField = new TextInputEditText(this);
        urlField.setHint("https://192.168.31.1");
        urlField.setText(getString(R.string.default_url));
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setTextColor(onSurface);
        urlField.setHintTextColor(onSurfaceVariant);
        urlField.setTextSize(14);
        urlField.setTypeface(Typeface.MONOSPACE);
        urlBox.addView(urlField);
        LinearLayout.LayoutParams ub = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ub.setMargins(0, dp(12), 0, 0);
        root.addView(urlBox, ub);

        TextInputLayout passBox = new TextInputLayout(this);
        passBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        passBox.setHint("Admin password");
        passBox.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        passBox.setStartIconDrawable(svg("key-round", "#CAC4D0"));
        passBox.setStartIconContentDescription("Admin password");
        passField = new TextInputEditText(this);
        passField.setHint("password");
        passField.setText(getString(R.string.default_password));
        passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passField.setTextColor(onSurface);
        passField.setHintTextColor(onSurfaceVariant);
        passField.setTextSize(14);
        passField.setTypeface(Typeface.MONOSPACE);
        passBox.addView(passField);
        LinearLayout.LayoutParams pb = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pb.setMargins(0, dp(12), 0, 0);
        root.addView(passBox, pb);

        startButton = new MaterialButton(this);
        startButton.setText(R.string.start_label);
        startButton.setAllCaps(false);
        startButton.setTextSize(16);
        startButton.setIcon(svg("zap", "#FFFFFF"));
        startButton.setIconTint(null);
        startButton.setIconSize(dp(24));
        startButton.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        startButton.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#B3261E")));
        startButton.setTextColor(Color.parseColor("#FFF3EC"));
        startButton.setCornerRadius(dp(18));
        startButton.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams sb = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        sb.setMargins(0, dp(18), 0, 0);
        root.addView(startButton, sb);
        startButton.setOnClickListener(v -> beginJob());

        progress = new LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pr = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pr.setMargins(0, dp(8), 0, 0);
        root.addView(progress, pr);

        MaterialCardView consoleCard = card();
        LinearLayout consoleInner = new LinearLayout(this);
        consoleInner.setOrientation(LinearLayout.VERTICAL);
        consoleInner.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout consoleTitle = new LinearLayout(this);
        consoleTitle.setOrientation(LinearLayout.HORIZONTAL);
        consoleTitle.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView ti = new android.widget.ImageView(this);
        ti.setImageDrawable(svg("terminal", "#A2D6AB"));
        TextView consoleLabel = label("CONSOLE", 12, primary);
        consoleLabel.setPadding(dp(8), 0, 0, 0);
        consoleTitle.addView(ti, new LinearLayout.LayoutParams(dp(20), dp(20)));
        consoleTitle.addView(consoleLabel);
        consoleInner.addView(consoleTitle);
        logScroll = new ScrollView(this);
        logScroll.setBackgroundColor(Color.parseColor("#0F0D13"));
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210)));
        log = new TextView(this);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(11);
        log.setTextColor(Color.parseColor("#A8D6B0"));
        log.setMovementMethod(new ScrollingMovementMethod());
        log.setPadding(dp(12), dp(10), dp(12), dp(10));
        log.setText("[boot] material console ready\n[boot] defaults loaded\n");
        logScroll.addView(log);
        LinearLayout.LayoutParams ls = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ls.setMargins(0, dp(10), 0, 0);
        consoleInner.addView(logScroll, ls);
        consoleCard.addView(consoleInner);
        LinearLayout.LayoutParams cc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cc.setMargins(0, dp(14), 0, 0);
        root.addView(consoleCard, cc);

        successCard = card();
        LinearLayout successInner = new LinearLayout(this);
        successInner.setOrientation(LinearLayout.HORIZONTAL);
        successInner.setGravity(Gravity.CENTER_VERTICAL);
        successInner.setPadding(dp(14), dp(12), dp(12), dp(12));
        LinearLayout txtCol = new LinearLayout(this);
        txtCol.setOrientation(LinearLayout.VERTICAL);
        txtCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        txtCol.addView(label("SSH ACCESS", 11, primary));
        sshText = new TextView(this);
        sshText.setTypeface(Typeface.MONOSPACE);
        sshText.setTextSize(13);
        sshText.setTextColor(onSurface);
        sshText.setText(getString(R.string.ssh_hint));
        txtCol.addView(sshText);
        successInner.addView(txtCol);
        MaterialButton copy = new MaterialButton(this);
        copy.setIcon(svg("copy", "#E6E0E9"));
        copy.setIconTint(null);
        copy.setIconSize(dp(20));
        copy.setText("");
        copy.setContentDescription(getString(R.string.copy_desc));
        copy.setCornerRadius(dp(14));
        copy.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#1D1B20")));
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ssh", sshLine));
                logLine("[ui] ssh command copied");
            } else {
                logLine("[ui] clipboard unavailable");
            }
        });
        successInner.addView(copy, new LinearLayout.LayoutParams(dp(48), dp(48)));
        successCard.addView(successInner);
        LinearLayout.LayoutParams sc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sc.setMargins(0, dp(14), 0, 0);
        successCard.setLayoutParams(sc);
        successCard.setVisibility(View.GONE);
        root.addView(successCard);

        ledCard = card();
        LinearLayout ledInner = new LinearLayout(this);
        ledInner.setOrientation(LinearLayout.VERTICAL);
        ledInner.setPadding(dp(14), dp(14), dp(14), dp(18));
        LinearLayout ledTitle = new LinearLayout(this);
        ledTitle.setOrientation(LinearLayout.HORIZONTAL);
        ledTitle.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView bulb = new android.widget.ImageView(this);
        bulb.setImageDrawable(svg("lightbulb", "#FFB4AB"));
        ledTitle.addView(bulb, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView ledLabel = label("LED TEST", 13, onSurface);
        ledLabel.setPadding(dp(8), 0, 0, 0);
        ledTitle.addView(ledLabel);
        ledInner.addView(ledTitle);

        String[] names = {"Red", "Green", "Blue", "Yellow", "Cyan", "Magenta", "White"};
        ChipGroup group = new ChipGroup(this);
        group.setSingleSelection(false);
        chips = new Chip[Lamp.PRESETS.length];
        for (int i = 0; i < Lamp.PRESETS.length; i = i + 1) {
            final int idx = i;
            Chip chip = new Chip(this);
            chip.setText(names[i]);
            chip.setCheckable(true);
            ShapeDrawable dot = new ShapeDrawable(new OvalShape());
            dot.getPaint().setStyle(Paint.Style.FILL);
            dot.getPaint().setColor(Lamp.PRESETS[i]);
            dot.setBounds(0, 0, dp(14), dp(14));
            chip.setChipIcon(dot);
            chip.setChipIconSize(dp(14));
            chip.setChipStrokeWidth(dp(1));
            chip.setChipStrokeColor(ColorStateList.valueOf(outline));
            chip.setOnClickListener(v -> {
                for (int j = 0; j < chips.length; j = j + 1) {
                    if (j == idx) {
                        chips[j].setChecked(true);
                    } else {
                        chips[j].setChecked(false);
                    }
                }
                logLine("[ui] preset " + (idx + 1));
                setLed(Lamp.PRESETS[idx]);
            });
            chips[i] = chip;
            group.addView(chip);
        }
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, dp(10), 0, 0);
        ledInner.addView(group, gp);

        Lamp.Wheel wheel = new Lamp.Wheel(this);
        int wheelSize = dp(250);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(wheelSize, wheelSize);
        wp.gravity = Gravity.CENTER;
        wp.setMargins(0, dp(8), 0, dp(6));
        wheel.setLayoutParams(wp);
        wheel.setPick(argb -> {
            for (int j = 0; j < chips.length; j = j + 1) {
                if (Color.red(Lamp.PRESETS[j]) == Color.red(argb)
                        && Color.green(Lamp.PRESETS[j]) == Color.green(argb)
                        && Color.blue(Lamp.PRESETS[j]) == Color.blue(argb)) {
                    chips[j].setChecked(true);
                } else {
                    chips[j].setChecked(false);
                }
            }
            logLine(String.format(Locale.ROOT, "[ui] wheel #%06X", argb & 0xffffff));
            setLed(argb);
        });
        ledInner.addView(wheel);

        MaterialButton off = new MaterialButton(this);
        off.setText("OFF");
        off.setAllCaps(false);
        off.setIcon(svg("power", "#FFDAD6"));
        off.setIconTint(null);
        off.setIconSize(dp(20));
        off.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#93000A")));
        off.setTextColor(Color.parseColor("#FFDAD6"));
        off.setCornerRadius(dp(16));
        off.setContentDescription(getString(R.string.off_desc));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(dp(140), dp(48));
        op.gravity = Gravity.CENTER;
        ledInner.addView(off, op);
        off.setOnClickListener(v -> {
            for (int j = 0; j < chips.length; j = j + 1) {
                chips[j].setChecked(false);
            }
            logLine("[ui] led off");
            setLed(Color.BLACK);
        });
        ledCard.addView(ledInner);
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lc.setMargins(0, dp(14), 0, 0);
        ledCard.setLayoutParams(lc);
        ledCard.setVisibility(View.GONE);
        root.addView(ledCard);

        setContentView(shell);
    }

    private void beginJob() {
        if (busy[0]) {
            logLine("[ui] already running");
            return;
        } else if (urlField.getText().toString().trim().isEmpty()) {
            logLine("[ui] empty url, using default");
            urlField.setText(getString(R.string.default_url));
        } else {
            busy[0] = true;
            startButton.setEnabled(false);
            progress.setVisibility(View.VISIBLE);
            final String u = urlField.getText().toString().trim();
            final String p = passField.getText().toString();
            logLine("[ui] start jb :: " + u);
            new Thread(() -> {
                Rig rig = null;
                try {
                    rig = new Rig(u, p, sink);
                    targetHost = rig.host;
                    boolean won = rig.unlock();
                    if (won) {
                        sshLine = "ssh root@" + rig.host;
                        runOnUiThread(() -> {
                            sshText.setText(sshLine);
                            successCard.setVisibility(View.VISIBLE);
                            ledCard.setVisibility(View.VISIBLE);
                        });
                        logLine("[ui] success, ssh and led panel unlocked");
                    } else {
                        logLine("[ui] unlock did not complete");
                    }
                } catch (Exception e) {
                    logLine("[ui] error :: " + e);
                } finally {
                    busy[0] = false;
                    runOnUiThread(() -> {
                        startButton.setEnabled(true);
                        progress.setVisibility(View.GONE);
                    });
                    if (rig == null) {
                        logLine("[ui] rig was null");
                    }
                }
            }).start();
        }
    }
}
