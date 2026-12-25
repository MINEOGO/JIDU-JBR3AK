package com.mineogo.jidutool;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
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
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.caverock.androidsvg.SVG;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class Entry extends AppCompatActivity {
    private static final String PREFS = "jidu_prefs";
    private static final String KEY_JAILBROKEN = "is_jailbroken";
    private static final String KEY_HOST = "jailbroken_host";
    private static final String KEY_URL = "last_url";
    private static final String KEY_VERIFIED = "last_verified";
    private static final String KEY_LAST_TAG = "last_release_tag";
    private static final String KEY_SSH_PASS = "ssh_password";

    private static final int TAB_MAIN = 0;
    private static final int TAB_LED = 1;
    private static final int TAB_SSH = 2;
    private static final int TAB_FILES = 3;
    private static final int TAB_STATS = 4;
    private static final int TAB_NETWORK = 5;
    private static final int TAB_SERVICES = 6;
    private static final int TAB_COUNT = 7;

    private static final int COL_BG = Color.parseColor("#111015");
    private static final int COL_SURFACE = Color.parseColor("#1A1820");
    private static final int COL_SURFACE_ALT = Color.parseColor("#23202B");
    private static final int COL_STROKE = Color.parseColor("#353142");
    private static final int COL_TEXT = Color.parseColor("#ECE8F2");
    private static final int COL_MUTED = Color.parseColor("#A59EB3");
    private static final int COL_ACCENT = Color.parseColor("#FF8A80");
    private static final int COL_GREEN = Color.parseColor("#7CE38B");
    private static final int COL_AMBER = Color.parseColor("#F5C451");
    private static final int COL_RED = Color.parseColor("#D93829");
    private static final int COL_TERM_BG = Color.parseColor("#0B0A0F");
    private static final int COL_TERM_FG = Color.parseColor("#9CE6A8");

    private SharedPreferences prefs;
    private DrawerLayout drawer;
    private MaterialToolbar toolbar;
    private FrameLayout contentFrame;
    private View shellView;
    private final View[] tabViews = new View[TAB_COUNT];
    private final LinearLayout[] navItems = new LinearLayout[TAB_COUNT];
    private int currentTab = TAB_MAIN;

    private TextView drawerHostText;
    private TextView drawerStatusBadge;

    // Main tab
    private TextInputEditText urlField;
    private TextInputEditText passField;
    private TextView statusBadge;
    private TextView statusDetail;
    private MaterialButton verifyButton;
    private MaterialButton startButton;
    private LinearProgressIndicator progress;
    private TextView log;
    private ScrollView logScroll;
    private ObjectAnimator logScrollAnim;
    private MaterialCardView successCard;
    private TextView sshText;

    // LED tab
    private View ledPreviewDot;
    private TextView ledStatusText;
    private Chip[] chips;

    // SSH tab
    private TextView sshOutput;
    private ScrollView sshScroll;
    private ObjectAnimator sshScrollAnim;
    private TextInputEditText sshCmdField;
    private TextView sshHostLabel;

    // File manager tab
    private TextView fmPathText;
    private LinearLayout fmList;
    private TextView fmStatus;
    private String currentPath = "/";

    // Network tools tab
    private LinearLayout devicesContainer;
    private TextView devicesSummary;
    private LinearLayout fwContainer;
    private TextView fwSummary;
    private LinearLayout redirContainer;
    private TextView redirSummary;
    private boolean sshPromptOpen = false;
    private final List<String[]> lastDevices = new ArrayList<>();
    private TextInputEditText netHostField;
    private TextView netOutput;
    private TextView netStatus;

    // Realtime stats timer
    private final Handler statsHandler = new Handler(Looper.getMainLooper());
    private boolean statsPolling = false;
    private long lastMemUsedBytes = 0;
    private long lastMemTotalBytes = 0;
    private int lastMemPct = 0;
    private int lastDiskPct = 0;
    private final Runnable statsTicker = new Runnable() {
        @Override
        public void run() {
            if (!statsPolling || currentTab != TAB_STATS) {
                return;
            }
            refreshStats();
            statsHandler.postDelayed(this, 2500);
        }
    };

    // Services tab
    private TextView svcOutput;
    private TextView svcStatus;
    private TextView statsHostVal;
    private TextView statsKernelVal;
    private TextView statsUptimeVal;
    private TextView statsLoadVal;
    private TextView statsMemVal;
    private ProgressBar statsMemBar;
    private TextView statsDiskVal;
    private ProgressBar statsDiskBar;
    private TextView statsRawOutput;
    private TextView statsStatus;

    private String targetHost = "192.168.31.1";
    private String sshLine = "ssh root@192.168.31.1";
    private boolean isJailbroken = false;
    private boolean isVerified = false;
    private Rig.Sink sink;
    private final boolean[] busy = new boolean[1];

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Drawable svg(String name, String color) {
        return svg(name, color, 24);
    }

    private Drawable svg(String name, String color, int sizeDp) {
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
            int sizePx = Math.max(1, dp(sizeDp));
            int pad = Math.max(1, dp(2));
            int inner = Math.max(1, sizePx - pad * 2);
            parsed.setDocumentWidth(inner);
            parsed.setDocumentHeight(inner);
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            canvas.translate(pad, pad);
            parsed.renderToCanvas(canvas);
            BitmapDrawable bd = new BitmapDrawable(getResources(), bmp);
            bd.setBounds(0, 0, sizePx, sizePx);
            return bd;
        } catch (Exception e) {
            return new ColorDrawable(Color.TRANSPARENT);
        }
    }

    private Drawable hamburgerIcon(int color) {
        int size = dp(24);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setStrokeWidth(dp(2));
        p.setStrokeCap(Paint.Cap.ROUND);
        float x1 = dp(4);
        float x2 = size - dp(4);
        c.drawLine(x1, dp(7), x2, dp(7), p);
        c.drawLine(x1, dp(12), x2, dp(12), p);
        c.drawLine(x1, dp(17), x2, dp(17), p);
        return new BitmapDrawable(getResources(), bmp);
    }

    private Drawable pillBg(int fillColor, int strokeColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), strokeColor);
        return gd;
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
        cv.setStrokeColor(ColorStateList.valueOf(COL_STROKE));
        cv.setCardBackgroundColor(COL_SURFACE);
        cv.setCardElevation(0f);
        return cv;
    }

    private void smoothScrollToBottom(ScrollView sv, boolean isLog) {
        if (sv == null || sv.getChildCount() == 0) {
            return;
        }
        sv.post(() -> {
            View child = sv.getChildAt(0);
            int targetY = Math.max(0, child.getHeight() - sv.getHeight() + sv.getPaddingBottom());
            int currentY = sv.getScrollY();
            if (targetY <= currentY) {
                return;
            }
            ObjectAnimator prev = isLog ? logScrollAnim : sshScrollAnim;
            if (prev != null && prev.isRunning()) {
                prev.cancel();
            }
            int distance = targetY - currentY;
            int duration = Math.min(340, Math.max(160, distance / 2));
            ObjectAnimator anim = ObjectAnimator.ofInt(sv, "scrollY", currentY, targetY);
            anim.setDuration(duration);
            anim.setInterpolator(new DecelerateInterpolator(2.0f));
            anim.start();
            if (isLog) {
                logScrollAnim = anim;
            } else {
                sshScrollAnim = anim;
            }
        });
    }

    private boolean isNearBottom(ScrollView sv) {
        if (sv == null || sv.getChildCount() == 0) {
            return true;
        }
        View child = sv.getChildAt(0);
        int diff = (child.getHeight() - sv.getHeight()) - sv.getScrollY();
        return diff < dp(64);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void makeInnerScrollable(ScrollView sv) {
        sv.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.getParent().requestDisallowInterceptTouchEvent(false);
            }
            return false;
        });
    }

    private void logLine(String text) {
        runOnUiThread(() -> {
            if (log == null) {
                return;
            }
            boolean shouldScroll = isNearBottom(logScroll);
            String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
            log.append(stamp + " " + text + "\n");
            if (shouldScroll) {
                smoothScrollToBottom(logScroll, true);
            }
        });
    }

    private String hostFromUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "192.168.31.1";
        }
        String s = raw.trim();
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "https://" + s;
        }
        try {
            String h = new URI(s).getHost();
            return (h != null && !h.isEmpty()) ? h : "192.168.31.1";
        } catch (Exception e) {
            return "192.168.31.1";
        }
    }

    private void updateStatusUi(String state, String detail, int badgeColor) {
        runOnUiThread(() -> {
            if (statusBadge != null) {
                statusBadge.setText(state);
                statusBadge.setTextColor(badgeColor);
                statusBadge.setBackground(pillBg(Color.argb(38, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)), badgeColor, 99));
            }
            if (statusDetail != null) {
                statusDetail.setText(detail);
            }
            if (drawerStatusBadge != null) {
                drawerStatusBadge.setText(state);
                drawerStatusBadge.setTextColor(badgeColor);
                drawerStatusBadge.setBackground(pillBg(Color.argb(38, Color.red(badgeColor), Color.green(badgeColor), Color.blue(badgeColor)), badgeColor, 99));
            }
            if (drawerHostText != null) {
                drawerHostText.setText(targetHost);
            }
            if (sshHostLabel != null) {
                sshHostLabel.setText("root@" + targetHost + ":22");
            }
            if (sshText != null) {
                sshLine = "ssh root@" + targetHost;
                sshText.setText(sshLine);
            }
            if (successCard != null) {
                successCard.setVisibility((isJailbroken || isVerified) ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void verifyJailbreak(boolean quiet) {
        String urlInput = urlField != null ? urlField.getText().toString().trim() : "";
        if (!urlInput.isEmpty()) {
            targetHost = hostFromUrl(urlInput);
        }
        final String host = targetHost;
        if (!quiet) {
            logLine("[chk] verifying SSH on " + host + ":22 ...");
            updateStatusUi("VERIFYING...", "Probing " + host + ":22", COL_AMBER);
        }
        new Thread(() -> {
            boolean open = Rig.portOpen(host, 22);
            if (!open) {
                isVerified = false;
                if (isJailbroken) {
                    updateStatusUi("SAVED • OFFLINE", "Port 22 closed on " + host + " — tap Verify or re-run jailbreak", COL_AMBER);
                } else {
                    updateStatusUi("NOT JAILBROKEN", "No SSH listener on " + host + ":22", COL_MUTED);
                }
                if (!quiet) {
                    logLine("[chk] port 22 closed on " + host);
                }
                return;
            }
            try {
                String uid = Lamp.ssh(host, "id -u").trim();
                if ("0".equals(uid)) {
                    isJailbroken = true;
                    isVerified = true;
                    long now = System.currentTimeMillis();
                    prefs.edit()
                            .putBoolean(KEY_JAILBROKEN, true)
                            .putString(KEY_HOST, host)
                            .putLong(KEY_VERIFIED, now)
                            .apply();
                    String stamp = new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(now));
                    updateStatusUi("JAILBROKEN • VERIFIED", "Root SSH confirmed on " + host + " at " + stamp, COL_GREEN);
                    logLine("[chk] root SSH verified on " + host + " (uid=0)");
                } else {
                    isVerified = false;
                    updateStatusUi("SSH OPEN • UNVERIFIED", "Unexpected id output on " + host + ": " + uid, COL_AMBER);
                    logLine("[chk] unexpected uid on " + host + " :: " + uid);
                }
            } catch (Exception e) {
                isVerified = false;
                updateStatusUi("SSH UNVERIFIED", "Port 22 open, handshake failed: " + e.getMessage(), COL_AMBER);
                logLine("[chk] SSH check failed :: " + e.getMessage());
                maybePromptSshPassword(e, () -> verifyJailbreak(false));
            }
        }).start();
    }

    private void setLed(int color) {
        final String h = targetHost;
        runOnUiThread(() -> {
            if (ledPreviewDot != null) {
                GradientDrawable gd = new GradientDrawable();
                gd.setShape(GradientDrawable.OVAL);
                gd.setColor(color);
                gd.setStroke(dp(2), COL_STROKE);
                ledPreviewDot.setBackground(gd);
            }
            if (ledStatusText != null) {
                if (color == Color.BLACK) {
                    ledStatusText.setText("Sending OFF...");
                } else {
                    ledStatusText.setText(String.format(Locale.ROOT, "Sending #%06X...", color & 0xffffff));
                }
            }
        });
        new Thread(() -> {
            Lamp.apply(h, color, this::logLine);
            runOnUiThread(() -> {
                if (ledStatusText != null) {
                    if (color == Color.BLACK) {
                        ledStatusText.setText("LED is OFF");
                    } else {
                        ledStatusText.setText(String.format(Locale.ROOT, "Applied #%06X", color & 0xffffff));
                    }
                }
            });
        }).start();
    }

    private void captureShot(View view) {
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            logLine("[ui] screenshot has no size yet");
            return;
        }
        try {
            Bitmap bmp = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bmp);
            view.draw(canvas);
            String name = "jidu-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".png";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues vals = new ContentValues();
                vals.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                vals.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                vals.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/airfiber-jbr3ak");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, vals);
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                        os.close();
                        logLine("[ui] screenshot saved Pictures/airfiber-jbr3ak/" + name);
                    }
                }
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                if (dir != null) {
                    File out = new File(dir, name);
                    OutputStream os = new FileOutputStream(out);
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                    os.close();
                    logLine("[ui] screenshot saved " + out.getAbsolutePath());
                }
            }
        } catch (Exception e) {
            logLine("[ui] screenshot error :: " + e);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.bar, menu);
        MenuItem shot = menu.findItem(R.id.shot);
        shot.setIcon(svg("camera", "#ECE8F2", 22));
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            if (drawer.isDrawerOpen(GravityCompat.START)) {
                drawer.closeDrawer(GravityCompat.START);
            } else {
                drawer.openDrawer(GravityCompat.START);
            }
            return true;
        } else if (item.getItemId() == R.id.shot) {
            captureShot(shellView);
            return true;
        } else if (item.getItemId() == R.id.updates) {
            checkForUpdates();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private static int[] parseVersion(String v) {
        if (v == null) {
            return new int[]{0};
        }
        String clean = v.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) {
            clean = clean.substring(1);
        }
        String[] parts = clean.split("[^0-9]+");
        List<Integer> nums = new ArrayList<>();
        for (String p : parts) {
            if (!p.isEmpty()) {
                try {
                    nums.add(Integer.parseInt(p));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (nums.isEmpty()) {
            return new int[]{0};
        }
        int[] out = new int[nums.size()];
        for (int i = 0; i < nums.size(); i++) {
            out[i] = nums.get(i);
        }
        return out;
    }

    private static int compareVersions(String a, String b) {
        int[] va = parseVersion(a);
        int[] vb = parseVersion(b);
        int n = Math.max(va.length, vb.length);
        for (int i = 0; i < n; i++) {
            int ai = i < va.length ? va[i] : 0;
            int bi = i < vb.length ? vb[i] : 0;
            if (ai != bi) {
                return Integer.compare(ai, bi);
            }
        }
        return 0;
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
                    logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), "http " + code));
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
                final String lastTag = prefs.getString(KEY_LAST_TAG, "");
                String foundUrl = "";
                JSONArray assets = release.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a != null && a.optString("name", "").endsWith(".apk")) {
                            foundUrl = a.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                if (foundUrl.isEmpty()) {
                    logLine("[upd] " + getString(R.string.update_failed, "no apk asset"));
                    return;
                }
                if (tag.equals(lastTag) || compareVersions(version, current) <= 0) {
                    logLine("[upd] " + getString(R.string.update_up_to_date) + " (" + tag + " vs " + current + ")");
                } else {
                    logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_found), version));
                    downloadUpdate(foundUrl, tag);
                }
            } catch (Exception e) {
                logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), e));
            }
        }).start();
    }

    private void downloadUpdate(String url, String tag) {
        new Thread(() -> {
            try {
                logLine("[upd] " + getString(R.string.update_downloading));
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                con.setRequestMethod("GET");
                con.setConnectTimeout(15000);
                con.setReadTimeout(60000);
                con.connect();
                int code = con.getResponseCode();
                if (code != 200) {
                    logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), "download http " + code));
                    return;
                }
                File apk = new File(getCacheDir(), "airfiber-jbr3ak-update.apk");
                OutputStream os = new FileOutputStream(apk);
                InputStream in = con.getInputStream();
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    os.write(chunk, 0, n);
                }
                in.close();
                os.close();
                con.disconnect();
                prefs.edit().putString(KEY_LAST_TAG, tag).apply();
                new Handler(Looper.getMainLooper()).post(() -> {
                    logLine("[upd] " + getString(R.string.update_done));
                    new AlertDialog.Builder(this)
                            .setTitle(getString(R.string.update_install_title))
                            .setMessage(getString(R.string.update_install_msg))
                            .setPositiveButton(getString(R.string.update_install_now), (d, w) -> installApk(apk))
                            .setNegativeButton(getString(R.string.update_install_later), null)
                            .show();
                });
            } catch (Exception e) {
                logLine("[upd] " + String.format(Locale.ROOT, getString(R.string.update_failed), e));
            }
        }).start();
    }

    private void installApk(File apk) {
        try {
            Uri uri = FileProvider.getUriForFile(this, "com.mineogo.jidutool.fileprovider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_CLEAR_TOP);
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
        getWindow().setStatusBarColor(COL_BG);
        getWindow().setNavigationBarColor(COL_BG);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        isJailbroken = prefs.getBoolean(KEY_JAILBROKEN, false);
        targetHost = prefs.getString(KEY_HOST, "192.168.31.1");
        Lamp.sshPassword = prefs.getString(KEY_SSH_PASS, "");
        sshLine = "ssh root@" + targetHost;
        sink = this::logLine;

        drawer = new DrawerLayout(this);
        drawer.setBackgroundColor(COL_BG);
        shellView = drawer;

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(COL_BG);

        toolbar = new MaterialToolbar(this);
        toolbar.setBackgroundColor(COL_BG);
        toolbar.setTitle(R.string.app_name);
        toolbar.setTitleTextColor(COL_TEXT);
        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(hamburgerIcon(COL_TEXT));
        toolbar.setNavigationContentDescription("Open menu");
        toolbar.setNavigationOnClickListener(v -> {
            if (drawer.isDrawerOpen(GravityCompat.START)) {
                drawer.closeDrawer(GravityCompat.START);
            } else {
                drawer.openDrawer(GravityCompat.START);
            }
        });
        shell.addView(toolbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        contentFrame = new FrameLayout(this);
        shell.addView(contentFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        shell.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });

        drawer.addView(shell, new DrawerLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View drawerMenu = buildDrawerMenu();
        DrawerLayout.LayoutParams dpParams = new DrawerLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.MATCH_PARENT);
        dpParams.gravity = GravityCompat.START;
        drawer.addView(drawerMenu, dpParams);

        tabViews[TAB_MAIN] = buildMainTab();
        tabViews[TAB_LED] = buildLedTab();
        tabViews[TAB_SSH] = buildSshTab();
        tabViews[TAB_FILES] = buildFilesTab();
        tabViews[TAB_STATS] = buildStatsTab();
        tabViews[TAB_NETWORK] = buildNetworkTab();
        tabViews[TAB_SERVICES] = buildServicesTab();

        for (View tv : tabViews) {
            contentFrame.addView(tv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tv.setVisibility(View.GONE);
        }

        switchTab(TAB_MAIN);
        setContentView(drawer);

        if (isJailbroken) {
            updateStatusUi("SAVED • VERIFYING...", "Checking SSH on " + targetHost + ":22", COL_AMBER);
            logLine("[boot] remembered jailbreak on " + targetHost + ", verifying...");
            verifyJailbreak(false);
        } else {
            updateStatusUi("NOT JAILBROKEN", "Ready to run on " + targetHost, COL_MUTED);
            logLine("[boot] ready — enter URL and password, then tap start jb");
        }
    }

    private View buildDrawerMenu() {
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackgroundColor(Color.parseColor("#16141C"));
        menu.setPadding(dp(14), dp(28), dp(14), dp(18));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(12), dp(8), dp(12), dp(18));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(svg("zap", "#FF8A80", 24));
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        titleRow.addView(logo, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView appTitle = new TextView(this);
        appTitle.setText(R.string.app_name);
        appTitle.setTextSize(19);
        appTitle.setTextColor(COL_TEXT);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setPadding(dp(10), 0, 0, 0);
        titleRow.addView(appTitle);
        header.addView(titleRow);

        drawerHostText = new TextView(this);
        drawerHostText.setText(targetHost);
        drawerHostText.setTextSize(12);
        drawerHostText.setTextColor(COL_MUTED);
        drawerHostText.setTypeface(Typeface.MONOSPACE);
        drawerHostText.setPadding(0, dp(8), 0, dp(8));
        header.addView(drawerHostText);

        drawerStatusBadge = new TextView(this);
        drawerStatusBadge.setText("NOT JAILBROKEN");
        drawerStatusBadge.setTextSize(10);
        drawerStatusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        drawerStatusBadge.setLetterSpacing(0.06f);
        drawerStatusBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        drawerStatusBadge.setBackground(pillBg(COL_SURFACE_ALT, COL_STROKE, 99));
        LinearLayout.LayoutParams bParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        header.addView(drawerStatusBadge, bParams);

        menu.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(COL_STROKE);
        LinearLayout.LayoutParams divP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        divP.setMargins(dp(8), 0, dp(8), dp(12));
        menu.addView(divider, divP);

        ScrollView menuScroll = new ScrollView(this);
        LinearLayout menuList = new LinearLayout(this);
        menuList.setOrientation(LinearLayout.VERTICAL);

        String[] titles = {"Jailbreak", "LED Control", "SSH Terminal", "File Manager", "System Stats", "Network Tools", "Services & System"};
        String[] icons = {"zap", "lightbulb", "terminal", "package", "cpu", "wifi", "shield-check"};
        for (int i = 0; i < TAB_COUNT; i++) {
            if (i == 0) {
                menuList.addView(drawerSectionHeader("CORE"));
            } else if (i == 2) {
                menuList.addView(drawerSectionHeader("TERMINAL & FILES"));
            } else if (i == 4) {
                menuList.addView(drawerSectionHeader("ROUTER & NETWORK"));
            }
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(11), dp(14), dp(11));
            row.setClickable(true);
            row.setFocusable(true);

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(svg(icons[i], "#ECE8F2", 20));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));

            TextView tv = new TextView(this);
            tv.setText(titles[i]);
            tv.setTextSize(14);
            tv.setTextColor(COL_TEXT);
            tv.setPadding(dp(14), 0, 0, 0);
            row.addView(tv);

            row.setOnClickListener(v -> {
                switchTab(idx);
                drawer.closeDrawer(GravityCompat.START);
            });
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, dp(2), 0, dp(2));
            menuList.addView(row, rp);
            navItems[i] = row;
        }
        menuScroll.addView(menuList);
        menu.addView(menuScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView ver = new TextView(this);
        ver.setText("v" + installedVersion() + "  •  JIDU 6j01 / 6j11");
        ver.setTextSize(11);
        ver.setTextColor(COL_MUTED);
        ver.setPadding(dp(12), dp(10), dp(12), dp(4));
        menu.addView(ver);

        return menu;
    }

    private TextView drawerSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(10);
        tv.setTextColor(COL_MUTED);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.10f);
        tv.setPadding(dp(14), dp(12), dp(14), dp(4));
        return tv;
    }

    private void switchTab(int tab) {
        currentTab = tab;
        String[] barTitles = {
                getString(R.string.app_name),
                "LED Control",
                "SSH Terminal",
                "File Manager",
                "System Stats",
                "Network Tools",
                "Services & System"
        };
        if (toolbar != null) {
            toolbar.setTitle(barTitles[tab]);
        }
        for (int i = 0; i < TAB_COUNT; i++) {
            if (tabViews[i] != null) {
                if (i == tab) {
                    tabViews[i].setVisibility(View.VISIBLE);
                    tabViews[i].setAlpha(0f);
                    tabViews[i].animate().alpha(1f).setDuration(180).start();
                } else {
                    tabViews[i].setVisibility(View.GONE);
                }
            }
            if (navItems[i] != null) {
                if (i == tab) {
                    navItems[i].setBackground(pillBg(Color.parseColor("#2B2328"), Color.parseColor("#6E3936"), 14));
                } else {
                    navItems[i].setBackgroundColor(Color.TRANSPARENT);
                }
            }
        }
        if (tab == TAB_FILES && fmList != null && fmList.getChildCount() == 0 && (isJailbroken || isVerified)) {
            loadDirectory(currentPath);
        }
        if (tab == TAB_STATS) {
            startStatsPolling();
        } else {
            stopStatsPolling();
        }
        if (tab == TAB_NETWORK && devicesContainer != null && devicesContainer.getChildCount() == 0 && (isJailbroken || isVerified)) {
            loadConnectedDevices();
        }
    }

    private View buildMainTab() {
        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));
        outer.addView(root);

        // Status card
        MaterialCardView statusCard = card();
        LinearLayout stInner = new LinearLayout(this);
        stInner.setOrientation(LinearLayout.VERTICAL);
        stInner.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout stTop = new LinearLayout(this);
        stTop.setOrientation(LinearLayout.HORIZONTAL);
        stTop.setGravity(Gravity.CENTER_VERTICAL);

        statusBadge = new TextView(this);
        statusBadge.setText("NOT JAILBROKEN");
        statusBadge.setTextSize(11);
        statusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadge.setLetterSpacing(0.06f);
        statusBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        statusBadge.setTextColor(COL_MUTED);
        statusBadge.setBackground(pillBg(COL_SURFACE_ALT, COL_STROKE, 99));
        stTop.addView(statusBadge);

        View sp = new View(this);
        stTop.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));

        verifyButton = new MaterialButton(this);
        verifyButton.setText("Verify");
        verifyButton.setAllCaps(false);
        verifyButton.setTextSize(12);
        verifyButton.setIcon(svg("shield-check", "#ECE8F2", 16));
        verifyButton.setIconTint(null);
        verifyButton.setIconSize(dp(16));
        verifyButton.setCornerRadius(dp(12));
        verifyButton.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        verifyButton.setTextColor(COL_TEXT);
        verifyButton.setOnClickListener(v -> verifyJailbreak(false));
        stTop.addView(verifyButton, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        stInner.addView(stTop);

        statusDetail = new TextView(this);
        statusDetail.setText("Ready to check or unlock router");
        statusDetail.setTextSize(12);
        statusDetail.setTextColor(COL_MUTED);
        statusDetail.setPadding(0, dp(8), 0, 0);
        stInner.addView(statusDetail);
        statusCard.addView(stInner);
        root.addView(statusCard);

        // Target URL
        TextInputLayout urlBox = new TextInputLayout(this);
        urlBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        urlBox.setHint("Admin panel URL");
        urlBox.setStartIconDrawable(svg("wifi", "#A59EB3", 20));
        urlBox.setStartIconTintList(null);
        urlField = new TextInputEditText(this);
        urlField.setHint("https://192.168.31.1");
        urlField.setText(prefs.getString(KEY_URL, getString(R.string.default_url)));
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlField.setTextColor(COL_TEXT);
        urlField.setHintTextColor(COL_MUTED);
        urlField.setTextSize(14);
        urlField.setTypeface(Typeface.MONOSPACE);
        urlBox.addView(urlField);
        LinearLayout.LayoutParams ub = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ub.setMargins(0, dp(12), 0, 0);
        root.addView(urlBox, ub);

        // Password
        TextInputLayout passBox = new TextInputLayout(this);
        passBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        passBox.setHint("Admin password");
        passBox.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        passBox.setStartIconDrawable(svg("key-round", "#A59EB3", 20));
        passBox.setStartIconTintList(null);
        passField = new TextInputEditText(this);
        passField.setHint("password");
        passField.setText(getString(R.string.default_password));
        passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        passField.setTextColor(COL_TEXT);
        passField.setHintTextColor(COL_MUTED);
        passField.setTextSize(14);
        passField.setTypeface(Typeface.MONOSPACE);
        passBox.addView(passField);
        LinearLayout.LayoutParams pb = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pb.setMargins(0, dp(10), 0, 0);
        root.addView(passBox, pb);

        // Start button
        startButton = new MaterialButton(this);
        startButton.setText(R.string.start_label);
        startButton.setAllCaps(false);
        startButton.setTextSize(16);
        startButton.setIcon(svg("zap", "#FFFFFF", 22));
        startButton.setIconTint(null);
        startButton.setIconSize(dp(22));
        startButton.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        startButton.setBackgroundTintList(ColorStateList.valueOf(COL_RED));
        startButton.setTextColor(Color.parseColor("#FFF5F3"));
        startButton.setCornerRadius(dp(16));
        LinearLayout.LayoutParams sb = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        sb.setMargins(0, dp(14), 0, 0);
        root.addView(startButton, sb);
        startButton.setOnClickListener(v -> beginJob());

        progress = new LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams pr = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pr.setMargins(0, dp(8), 0, 0);
        root.addView(progress, pr);

        // Fixed-height Console Card
        MaterialCardView consoleCard = card();
        LinearLayout consoleInner = new LinearLayout(this);
        consoleInner.setOrientation(LinearLayout.VERTICAL);
        consoleInner.setPadding(dp(14), dp(10), dp(14), dp(14));
        LinearLayout consoleTitle = new LinearLayout(this);
        consoleTitle.setOrientation(LinearLayout.HORIZONTAL);
        consoleTitle.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ti = new ImageView(this);
        ti.setImageDrawable(svg("terminal", "#7CE38B", 18));
        ti.setScaleType(ImageView.ScaleType.FIT_CENTER);
        TextView consoleLabel = label("CONSOLE", 11, COL_ACCENT);
        consoleLabel.setPadding(dp(8), 0, 0, 0);
        consoleTitle.addView(ti, new LinearLayout.LayoutParams(dp(20), dp(20)));
        consoleTitle.addView(consoleLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clearBtn = new TextView(this);
        clearBtn.setText("CLEAR");
        clearBtn.setTextSize(10);
        clearBtn.setTextColor(COL_MUTED);
        clearBtn.setTypeface(Typeface.DEFAULT_BOLD);
        clearBtn.setPadding(dp(8), dp(4), dp(4), dp(4));
        clearBtn.setOnClickListener(v -> {
            if (log != null) {
                log.setText("");
            }
        });
        consoleTitle.addView(clearBtn);
        consoleInner.addView(consoleTitle);

        logScroll = new ScrollView(this);
        logScroll.setBackground(pillBg(COL_TERM_BG, COL_STROKE, 12));
        logScroll.setVerticalScrollBarEnabled(true);
        logScroll.setSmoothScrollingEnabled(true);
        makeInnerScrollable(logScroll);

        log = new TextView(this);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(11);
        log.setTextColor(COL_TERM_FG);
        log.setLineSpacing(dp(2), 1f);
        log.setPadding(dp(12), dp(10), dp(12), dp(10));
        logScroll.addView(log, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams ls = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        ls.setMargins(0, dp(8), 0, 0);
        consoleInner.addView(logScroll, ls);
        consoleCard.addView(consoleInner);
        LinearLayout.LayoutParams cc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cc.setMargins(0, dp(14), 0, 0);
        root.addView(consoleCard, cc);

        // SSH quick-copy card
        successCard = card();
        LinearLayout successInner = new LinearLayout(this);
        successInner.setOrientation(LinearLayout.HORIZONTAL);
        successInner.setGravity(Gravity.CENTER_VERTICAL);
        successInner.setPadding(dp(14), dp(12), dp(10), dp(12));
        LinearLayout txtCol = new LinearLayout(this);
        txtCol.setOrientation(LinearLayout.VERTICAL);
        txtCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        txtCol.addView(label("SSH ACCESS", 11, COL_GREEN));
        sshText = new TextView(this);
        sshText.setTypeface(Typeface.MONOSPACE);
        sshText.setTextSize(13);
        sshText.setTextColor(COL_TEXT);
        sshText.setText(sshLine);
        txtCol.addView(sshText);
        successInner.addView(txtCol);

        ImageButton copy = new ImageButton(this);
        copy.setImageDrawable(svg("copy", "#ECE8F2", 20));
        copy.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        copy.setBackground(pillBg(COL_SURFACE_ALT, COL_STROKE, 12));
        copy.setContentDescription(getString(R.string.copy_desc));
        copy.setPadding(0, 0, 0, 0);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ssh", sshLine));
                logLine("[ui] ssh command copied");
            }
        });
        successInner.addView(copy, new LinearLayout.LayoutParams(dp(44), dp(44)));
        successCard.addView(successInner);
        LinearLayout.LayoutParams sc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sc.setMargins(0, dp(12), 0, 0);
        successCard.setVisibility(View.GONE);
        root.addView(successCard, sc);

        return outer;
    }

    private View buildLedTab() {
        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));
        outer.addView(root);

        MaterialCardView ledCard = card();
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(16), dp(16), dp(16), dp(20));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView bulb = new ImageView(this);
        bulb.setImageDrawable(svg("lightbulb", "#FF8A80", 22));
        bulb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(bulb, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setPadding(dp(10), 0, 0, 0);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleCol.addView(label("FRONT PANEL RGB LED", 13, COL_TEXT));
        ledStatusText = new TextView(this);
        ledStatusText.setText("Tap a preset or drag the wheel");
        ledStatusText.setTextSize(12);
        ledStatusText.setTextColor(COL_MUTED);
        titleCol.addView(ledStatusText);
        header.addView(titleCol);

        ledPreviewDot = new View(this);
        GradientDrawable initDot = new GradientDrawable();
        initDot.setShape(GradientDrawable.OVAL);
        initDot.setColor(Color.BLACK);
        initDot.setStroke(dp(2), COL_STROKE);
        ledPreviewDot.setBackground(initDot);
        header.addView(ledPreviewDot, new LinearLayout.LayoutParams(dp(30), dp(30)));
        inner.addView(header);

        String[] names = {"Red", "Green", "Blue", "Yellow", "Cyan", "Magenta", "White"};
        ChipGroup group = new ChipGroup(this);
        group.setSingleSelection(false);
        chips = new Chip[Lamp.PRESETS.length];
        for (int i = 0; i < Lamp.PRESETS.length; i++) {
            final int idx = i;
            Chip chip = new Chip(this);
            chip.setText(names[i]);
            chip.setCheckable(true);
            chip.setTextColor(COL_TEXT);
            chip.setChipBackgroundColor(ColorStateList.valueOf(COL_SURFACE_ALT));
            ShapeDrawable dot = new ShapeDrawable(new OvalShape());
            dot.getPaint().setStyle(Paint.Style.FILL);
            dot.getPaint().setColor(Lamp.PRESETS[i]);
            dot.setBounds(0, 0, dp(14), dp(14));
            chip.setChipIcon(dot);
            chip.setChipIconSize(dp(14));
            chip.setChipStrokeWidth(dp(1));
            chip.setChipStrokeColor(ColorStateList.valueOf(COL_STROKE));
            chip.setOnClickListener(v -> {
                for (int j = 0; j < chips.length; j++) {
                    chips[j].setChecked(j == idx);
                }
                setLed(Lamp.PRESETS[idx]);
            });
            chips[i] = chip;
            group.addView(chip);
        }
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, dp(14), 0, 0);
        inner.addView(group, gp);

        Lamp.Wheel wheel = new Lamp.Wheel(this);
        int wheelSize = dp(260);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(wheelSize, wheelSize);
        wp.gravity = Gravity.CENTER;
        wp.setMargins(0, dp(12), 0, dp(10));
        wheel.setPick(argb -> {
            for (int j = 0; j < chips.length; j++) {
                boolean match = Color.red(Lamp.PRESETS[j]) == Color.red(argb)
                        && Color.green(Lamp.PRESETS[j]) == Color.green(argb)
                        && Color.blue(Lamp.PRESETS[j]) == Color.blue(argb);
                chips[j].setChecked(match);
            }
            setLed(argb);
        });
        inner.addView(wheel, wp);

        MaterialButton off = new MaterialButton(this);
        off.setText("Turn OFF");
        off.setAllCaps(false);
        off.setIcon(svg("power", "#FFDAD6", 18));
        off.setIconTint(null);
        off.setIconSize(dp(18));
        off.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#8A1C16")));
        off.setTextColor(Color.parseColor("#FFDAD6"));
        off.setCornerRadius(dp(14));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(dp(160), dp(48));
        op.gravity = Gravity.CENTER;
        op.setMargins(0, dp(6), 0, 0);
        inner.addView(off, op);
        off.setOnClickListener(v -> {
            for (Chip c : chips) {
                c.setChecked(false);
            }
            setLed(Color.BLACK);
        });

        ledCard.addView(inner);
        root.addView(ledCard);

        TextView note = new TextView(this);
        note.setText("The front-panel RGB LED channels are binary GPIO outputs (0 or 255), so wheel colors snap to the nearest on/off mix.");
        note.setTextSize(12);
        note.setTextColor(COL_MUTED);
        note.setPadding(dp(4), dp(12), dp(4), 0);
        root.addView(note);

        return outer;
    }

    private View buildSshTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(16));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        sshHostLabel = new TextView(this);
        sshHostLabel.setText("root@" + targetHost + ":22");
        sshHostLabel.setTextSize(12);
        sshHostLabel.setTextColor(COL_GREEN);
        sshHostLabel.setTypeface(Typeface.MONOSPACE);
        topBar.addView(sshHostLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clear = new TextView(this);
        clear.setText("CLEAR");
        clear.setTextSize(11);
        clear.setTextColor(COL_MUTED);
        clear.setTypeface(Typeface.DEFAULT_BOLD);
        clear.setPadding(dp(10), dp(4), dp(4), dp(4));
        clear.setOnClickListener(v -> sshOutput.setText(""));
        topBar.addView(clear);
        root.addView(topBar);

        // Quick command chips
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] quickCmds = {"uname -a", "uptime", "free -m", "df -h", "ps", "ls /etc"};
        for (String cmd : quickCmds) {
            Chip ch = new Chip(this);
            ch.setText(cmd);
            ch.setTextSize(11);
            ch.setTextColor(COL_TEXT);
            ch.setChipBackgroundColor(ColorStateList.valueOf(COL_SURFACE_ALT));
            ch.setChipStrokeWidth(dp(1));
            ch.setChipStrokeColor(ColorStateList.valueOf(COL_STROKE));
            ch.setOnClickListener(v -> runSshCommand(cmd));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, 0, dp(6), 0);
            quickRow.addView(ch, cp);
        }
        hsv.addView(quickRow);
        LinearLayout.LayoutParams qParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qParams.setMargins(0, dp(6), 0, dp(8));
        root.addView(hsv, qParams);

        sshScroll = new ScrollView(this);
        sshScroll.setBackground(pillBg(COL_TERM_BG, COL_STROKE, 14));
        sshScroll.setSmoothScrollingEnabled(true);
        sshOutput = new TextView(this);
        sshOutput.setTypeface(Typeface.MONOSPACE);
        sshOutput.setTextSize(12);
        sshOutput.setTextColor(COL_TERM_FG);
        sshOutput.setLineSpacing(dp(2), 1f);
        sshOutput.setPadding(dp(12), dp(12), dp(12), dp(12));
        sshOutput.setText("SSH shell ready. Run a command below.\n");
        sshScroll.addView(sshOutput);
        root.addView(sshScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irp.setMargins(0, dp(10), 0, 0);

        TextInputLayout cmdBox = new TextInputLayout(this);
        cmdBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        cmdBox.setHint("Command");
        sshCmdField = new TextInputEditText(this);
        sshCmdField.setTextColor(COL_TEXT);
        sshCmdField.setHintTextColor(COL_MUTED);
        sshCmdField.setTextSize(13);
        sshCmdField.setTypeface(Typeface.MONOSPACE);
        sshCmdField.setSingleLine(true);
        sshCmdField.setImeOptions(EditorInfo.IME_ACTION_SEND);
        sshCmdField.setOnEditorActionListener((v, actionId, event) -> {
            String cmd = sshCmdField.getText().toString().trim();
            if (!cmd.isEmpty()) {
                runSshCommand(cmd);
                sshCmdField.setText("");
            }
            return true;
        });
        cmdBox.addView(sshCmdField);
        inputRow.addView(cmdBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton runBtn = new MaterialButton(this);
        runBtn.setText("Run");
        runBtn.setAllCaps(false);
        runBtn.setCornerRadius(dp(12));
        runBtn.setBackgroundTintList(ColorStateList.valueOf(COL_RED));
        runBtn.setTextColor(Color.WHITE);
        runBtn.setOnClickListener(v -> {
            String cmd = sshCmdField.getText().toString().trim();
            if (!cmd.isEmpty()) {
                runSshCommand(cmd);
                sshCmdField.setText("");
            }
        });
        LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52));
        rbp.setMargins(dp(8), 0, 0, 0);
        inputRow.addView(runBtn, rbp);

        root.addView(inputRow, irp);
        return root;
    }

    private void runSshCommand(String cmd) {
        final String host = targetHost;
        sshOutput.append("\n$ " + cmd + "\n");
        smoothScrollToBottom(sshScroll, false);
        new Thread(() -> {
            try {
                String res = Lamp.ssh(host, cmd);
                runOnUiThread(() -> {
                    sshOutput.append(res.isEmpty() ? "(no output)\n" : (res.endsWith("\n") ? res : res + "\n"));
                    smoothScrollToBottom(sshScroll, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    sshOutput.append("[err] " + e.getMessage() + "\n");
                    smoothScrollToBottom(sshScroll, false);
                });
            }
        }).start();
    }

    private View buildFilesTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(16));

        MaterialCardView pathCard = card();
        LinearLayout pathRow = new LinearLayout(this);
        pathRow.setOrientation(LinearLayout.HORIZONTAL);
        pathRow.setGravity(Gravity.CENTER_VERTICAL);
        pathRow.setPadding(dp(12), dp(8), dp(8), dp(8));

        fmPathText = new TextView(this);
        fmPathText.setText(currentPath);
        fmPathText.setTypeface(Typeface.MONOSPACE);
        fmPathText.setTextSize(13);
        fmPathText.setTextColor(COL_TEXT);
        fmPathText.setSingleLine(true);
        pathRow.addView(fmPathText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton upBtn = new MaterialButton(this);
        upBtn.setText("Up");
        upBtn.setAllCaps(false);
        upBtn.setTextSize(12);
        upBtn.setCornerRadius(dp(10));
        upBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        upBtn.setTextColor(COL_TEXT);
        upBtn.setOnClickListener(v -> {
            if (!"/".equals(currentPath)) {
                int last = currentPath.lastIndexOf('/');
                currentPath = last <= 0 ? "/" : currentPath.substring(0, last);
                loadDirectory(currentPath);
            }
        });
        pathRow.addView(upBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));

        MaterialButton refBtn = new MaterialButton(this);
        refBtn.setText("Reload");
        refBtn.setAllCaps(false);
        refBtn.setTextSize(12);
        refBtn.setCornerRadius(dp(10));
        refBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        refBtn.setTextColor(COL_TEXT);
        refBtn.setOnClickListener(v -> loadDirectory(currentPath));
        LinearLayout.LayoutParams rfp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
        rfp.setMargins(dp(6), 0, 0, 0);
        pathRow.addView(refBtn, rfp);

        pathCard.addView(pathRow);
        root.addView(pathCard);

        fmStatus = new TextView(this);
        fmStatus.setText("Tap Reload to browse • Tap files to edit • Hold to delete");
        fmStatus.setTextSize(11);
        fmStatus.setTextColor(COL_MUTED);
        fmStatus.setPadding(dp(4), dp(8), dp(4), dp(6));
        root.addView(fmStatus);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        MaterialButton newFileBtn = new MaterialButton(this);
        newFileBtn.setText("+ File");
        newFileBtn.setAllCaps(false);
        newFileBtn.setTextSize(12);
        newFileBtn.setCornerRadius(dp(10));
        newFileBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        newFileBtn.setTextColor(COL_TEXT);
        newFileBtn.setOnClickListener(v -> promptCreateEntry(false));
        actionRow.addView(newFileBtn, new LinearLayout.LayoutParams(0, dp(38), 1f));

        MaterialButton newDirBtn = new MaterialButton(this);
        newDirBtn.setText("+ Folder");
        newDirBtn.setAllCaps(false);
        newDirBtn.setTextSize(12);
        newDirBtn.setCornerRadius(dp(10));
        newDirBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        newDirBtn.setTextColor(COL_TEXT);
        newDirBtn.setOnClickListener(v -> promptCreateEntry(true));
        LinearLayout.LayoutParams ndp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        ndp.setMargins(dp(8), 0, 0, 0);
        actionRow.addView(newDirBtn, ndp);

        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arp.setMargins(0, 0, 0, dp(8));
        root.addView(actionRow, arp);

        ScrollView scroll = new ScrollView(this);
        fmList = new LinearLayout(this);
        fmList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(fmList);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        return root;
    }

    private void loadDirectory(String path) {
        final String host = targetHost;
        final String safePath = path.replace("'", "'\\''");
        fmPathText.setText(path);
        fmStatus.setText("Loading " + path + " ...");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(host, "ls -1pA '" + safePath + "' 2>&1");
                String[] lines = out.split("\n");
                List<String> dirs = new ArrayList<>();
                List<String> files = new ArrayList<>();
                for (String l : lines) {
                    String t = l.trim();
                    if (t.isEmpty() || ".".equals(t) || "..".equals(t)) {
                        continue;
                    }
                    if (t.endsWith("/")) {
                        dirs.add(t);
                    } else {
                        files.add(t);
                    }
                }
                Collections.sort(dirs);
                Collections.sort(files);
                runOnUiThread(() -> {
                    fmList.removeAllViews();
                    for (String d : dirs) {
                        addFileRow(d, true);
                    }
                    for (String f : files) {
                        addFileRow(f, false);
                    }
                    fmStatus.setText(dirs.size() + " folders, " + files.size() + " files");
                });
            } catch (Exception e) {
                runOnUiThread(() -> fmStatus.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void addFileRow(String name, boolean isDir) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        row.setBackground(pillBg(COL_SURFACE, COL_STROKE, 12));
        row.setClickable(true);

        TextView badge = new TextView(this);
        badge.setText(isDir ? "DIR" : "FILE");
        badge.setTextSize(9);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        int bc = isDir ? COL_AMBER : COL_MUTED;
        badge.setTextColor(bc);
        badge.setBackground(pillBg(COL_SURFACE_ALT, bc, 6));
        row.addView(badge);

        TextView tv = new TextView(this);
        tv.setText(isDir ? name.substring(0, name.length() - 1) : name);
        tv.setTextSize(13);
        tv.setTextColor(isDir ? COL_TEXT : COL_MUTED);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(10), 0, 0, 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        row.setOnClickListener(v -> {
            String clean = isDir ? name.substring(0, name.length() - 1) : name;
            String next = "/".equals(currentPath) ? "/" + clean : currentPath + "/" + clean;
            if (isDir) {
                currentPath = next;
                loadDirectory(currentPath);
            } else {
                previewFile(next);
            }
        });
        row.setOnLongClickListener(v -> {
            String clean = isDir ? name.substring(0, name.length() - 1) : name;
            String full = "/".equals(currentPath) ? "/" + clean : currentPath + "/" + clean;
            confirmDelete(full, isDir);
            return true;
        });

        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        fmList.addView(row, rp);
    }

    private void promptCreateEntry(boolean isDir) {
        final TextInputEditText input = new TextInputEditText(this);
        input.setHint(isDir ? "folder_name" : "filename.txt");
        input.setTextColor(COL_TEXT);
        input.setHintTextColor(COL_MUTED);
        input.setSingleLine(true);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(10), dp(20), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle(isDir ? "New folder in " + currentPath : "New file in " + currentPath)
                .setView(wrap)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText() == null ? "" : input.getText().toString().trim();
                    if (name.isEmpty()) {
                        return;
                    }
                    String target = "/".equals(currentPath) ? "/" + name : currentPath + "/" + name;
                    String safe = target.replace("'", "'\\''");
                    String cmd = isDir ? "mkdir -p '" + safe + "' 2>&1" : "touch '" + safe + "' 2>&1";
                    new Thread(() -> {
                        try {
                            String out = Lamp.ssh(targetHost, cmd);
                            runOnUiThread(() -> {
                                fmStatus.setText(out.trim().isEmpty() ? "Created " + name : out.trim());
                                loadDirectory(currentPath);
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> fmStatus.setText("Create failed: " + e.getMessage()));
                        }
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDelete(String fullPath, boolean isDir) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + (isDir ? "folder?" : "file?"))
                .setMessage(fullPath)
                .setPositiveButton("Delete", (d, w) -> {
                    String safe = fullPath.replace("'", "'\\''");
                    new Thread(() -> {
                        try {
                            String out = Lamp.ssh(targetHost, "rm -rf '" + safe + "' 2>&1");
                            runOnUiThread(() -> {
                                fmStatus.setText(out.trim().isEmpty() ? "Deleted " + fullPath : out.trim());
                                loadDirectory(currentPath);
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> fmStatus.setText("Delete failed: " + e.getMessage()));
                        }
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void previewFile(String path) {
        final String host = targetHost;
        final String safe = path.replace("'", "'\\''");
        fmStatus.setText("Reading " + path + " ...");
        new Thread(() -> {
            try {
                String content = Lamp.ssh(host, "head -c 32768 '" + safe + "' 2>&1");
                runOnUiThread(() -> {
                    fmStatus.setText("Editing " + path);
                    TextInputEditText editor = new TextInputEditText(this);
                    editor.setTypeface(Typeface.MONOSPACE);
                    editor.setTextSize(12);
                    editor.setTextColor(COL_TERM_FG);
                    editor.setBackgroundColor(COL_TERM_BG);
                    editor.setPadding(dp(12), dp(12), dp(12), dp(12));
                    editor.setGravity(Gravity.TOP | Gravity.START);
                    editor.setText(content);
                    ScrollView sv = new ScrollView(this);
                    sv.setBackgroundColor(COL_TERM_BG);
                    sv.addView(editor);
                    new AlertDialog.Builder(this)
                            .setTitle(path)
                            .setView(sv)
                            .setPositiveButton("Save", (d, w) -> {
                                String updated = editor.getText() == null ? "" : editor.getText().toString();
                                String b64 = android.util.Base64.encodeToString(updated.getBytes(StandardCharsets.UTF_8), android.util.Base64.NO_WRAP);
                                new Thread(() -> {
                                    try {
                                        Lamp.ssh(host, "echo '" + b64 + "' | base64 -d > '" + safe + "' 2>&1");
                                        runOnUiThread(() -> fmStatus.setText("Saved " + path));
                                    } catch (Exception e) {
                                        runOnUiThread(() -> fmStatus.setText("Save failed: " + e.getMessage()));
                                    }
                                }).start();
                            })
                            .setNeutralButton("Delete", (d, w) -> confirmDelete(path, false))
                            .setNegativeButton("Close", null)
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> fmStatus.setText("Read failed: " + e.getMessage()));
            }
        }).start();
    }

    private View buildStatsTab() {
        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));
        outer.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        statsStatus = new TextView(this);
        statsStatus.setText("Tap Refresh to query router stats");
        statsStatus.setTextSize(12);
        statsStatus.setTextColor(COL_MUTED);
        top.addView(statsStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        MaterialButton refresh = new MaterialButton(this);
        refresh.setText("Refresh");
        refresh.setAllCaps(false);
        refresh.setCornerRadius(dp(12));
        refresh.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        refresh.setTextColor(COL_TEXT);
        refresh.setOnClickListener(v -> refreshStats());
        top.addView(refresh);
        root.addView(top);

        statsHostVal = addStatCard(root, "HOST", targetHost);
        statsKernelVal = addStatCard(root, "KERNEL", "—");
        statsUptimeVal = addStatCard(root, "UPTIME", "—");
        statsLoadVal = addStatCard(root, "LOAD AVERAGE", "—");

        // Memory card with progress bar
        MaterialCardView memCard = card();
        LinearLayout mc = new LinearLayout(this);
        mc.setOrientation(LinearLayout.VERTICAL);
        mc.setPadding(dp(14), dp(12), dp(14), dp(12));
        mc.addView(label("MEMORY", 11, COL_ACCENT));
        statsMemVal = new TextView(this);
        statsMemVal.setText("—");
        statsMemVal.setTextSize(14);
        statsMemVal.setTextColor(COL_TEXT);
        statsMemVal.setTypeface(Typeface.MONOSPACE);
        statsMemVal.setPadding(0, dp(4), 0, dp(8));
        mc.addView(statsMemVal);
        statsMemBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        statsMemBar.setMax(100);
        statsMemBar.setProgress(0);
        statsMemBar.setProgressTintList(ColorStateList.valueOf(COL_GREEN));
        mc.addView(statsMemBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        memCard.addView(mc);
        LinearLayout.LayoutParams mcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mcp.setMargins(0, dp(10), 0, 0);
        root.addView(memCard, mcp);

        // Disk card with progress bar
        MaterialCardView diskCard = card();
        LinearLayout dc = new LinearLayout(this);
        dc.setOrientation(LinearLayout.VERTICAL);
        dc.setPadding(dp(14), dp(12), dp(14), dp(12));
        dc.addView(label("STORAGE (/)", 11, COL_ACCENT));
        statsDiskVal = new TextView(this);
        statsDiskVal.setText("—");
        statsDiskVal.setTextSize(14);
        statsDiskVal.setTextColor(COL_TEXT);
        statsDiskVal.setTypeface(Typeface.MONOSPACE);
        statsDiskVal.setPadding(0, dp(4), 0, dp(8));
        dc.addView(statsDiskVal);
        statsDiskBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        statsDiskBar.setMax(100);
        statsDiskBar.setProgress(0);
        statsDiskBar.setProgressTintList(ColorStateList.valueOf(COL_AMBER));
        dc.addView(statsDiskBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        diskCard.addView(dc);
        LinearLayout.LayoutParams dcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dcp.setMargins(0, dp(10), 0, 0);
        root.addView(diskCard, dcp);

        // Raw output
        MaterialCardView rawCard = card();
        LinearLayout rc = new LinearLayout(this);
        rc.setOrientation(LinearLayout.VERTICAL);
        rc.setPadding(dp(14), dp(12), dp(14), dp(12));
        rc.addView(label("RAW SNAPSHOT", 11, COL_MUTED));
        statsRawOutput = new TextView(this);
        statsRawOutput.setTypeface(Typeface.MONOSPACE);
        statsRawOutput.setTextSize(11);
        statsRawOutput.setTextColor(COL_TERM_FG);
        statsRawOutput.setPadding(0, dp(6), 0, 0);
        statsRawOutput.setText("—");
        rc.addView(statsRawOutput);
        rawCard.addView(rc);
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcp.setMargins(0, dp(10), 0, 0);
        root.addView(rawCard, rcp);

        return outer;
    }

    private TextView addStatCard(LinearLayout parent, String title, String value) {
        MaterialCardView c = card();
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(12), dp(14), dp(12));
        inner.addView(label(title, 11, COL_ACCENT));
        TextView tv = new TextView(this);
        tv.setText(value);
        tv.setTextSize(14);
        tv.setTextColor(COL_TEXT);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(0, dp(4), 0, 0);
        inner.addView(tv);
        c.addView(inner);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        parent.addView(c, lp);
        return tv;
    }

    private void startStatsPolling() {
        if (statsPolling) {
            return;
        }
        statsPolling = true;
        statsHandler.removeCallbacks(statsTicker);
        statsHandler.post(statsTicker);
    }

    private void stopStatsPolling() {
        statsPolling = false;
        statsHandler.removeCallbacks(statsTicker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopStatsPolling();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentTab == TAB_STATS) {
            startStatsPolling();
        }
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format(Locale.ROOT, "%.1f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format(Locale.ROOT, "%.1f MB", mb);
        }
        double gb = mb / 1024.0;
        if (gb < 1024) {
            return String.format(Locale.ROOT, "%.2f GB", gb);
        }
        return String.format(Locale.ROOT, "%.2f TB", gb / 1024.0);
    }

    private void animateProgressBar(ProgressBar bar, int from, int to) {
        if (bar == null) {
            return;
        }
        ObjectAnimator anim = ObjectAnimator.ofInt(bar, "progress", from, to);
        anim.setDuration(420);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.start();
    }

    private void animateMemText(long fromUsed, long toUsed, long totalBytes, int fromPct, int toPct) {
        ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
        va.setDuration(420);
        va.setInterpolator(new DecelerateInterpolator());
        va.addUpdateListener(a -> {
            float f = (float) a.getAnimatedValue();
            long u = (long) (fromUsed + (toUsed - fromUsed) * f);
            int p = (int) (fromPct + (toPct - fromPct) * f);
            statsMemVal.setText(formatBytes(u) + " / " + formatBytes(totalBytes) + " (" + p + "%)");
        });
        va.start();
    }

    private void refreshStats() {
        final String host = targetHost;
        if (!statsPolling) {
            statsStatus.setText("Querying " + host + " ...");
        }
        new Thread(() -> {
            try {
                String cmd = "echo \"@@KERNEL@@\"; uname -sr; echo \"@@UPTIME@@\"; uptime; echo \"@@LOAD@@\"; cat /proc/loadavg; echo \"@@MEMINFO@@\"; grep -E '^(MemTotal|MemAvailable|MemFree|Buffers|Cached):' /proc/meminfo; echo \"@@DISK@@\"; df -h / | tail -n 1";
                String out = Lamp.ssh(host, cmd);
                runOnUiThread(() -> {
                    statsHostVal.setText(host);
                    statsRawOutput.setText(out.trim());
                    String[] sections = out.split("@@");
                    for (int i = 0; i < sections.length - 1; i++) {
                        String key = sections[i].trim();
                        String val = sections[i + 1].trim();
                        if ("KERNEL".equals(key)) {
                            statsKernelVal.setText(val);
                        } else if ("UPTIME".equals(key)) {
                            statsUptimeVal.setText(val);
                        } else if ("LOAD".equals(key)) {
                            statsLoadVal.setText(val);
                        } else if ("MEMINFO".equals(key)) {
                            long totalKb = 0, availKb = 0, freeKb = 0, bufKb = 0, cacheKb = 0;
                            for (String ln : val.split("\n")) {
                                String[] p = ln.trim().split("\\s+");
                                if (p.length >= 2) {
                                    try {
                                        long kb = Long.parseLong(p[1]);
                                        if (ln.startsWith("MemTotal:")) totalKb = kb;
                                        else if (ln.startsWith("MemAvailable:")) availKb = kb;
                                        else if (ln.startsWith("MemFree:")) freeKb = kb;
                                        else if (ln.startsWith("Buffers:")) bufKb = kb;
                                        else if (ln.startsWith("Cached:")) cacheKb = kb;
                                    } catch (NumberFormatException ignored) {
                                    }
                                }
                            }
                            if (totalKb > 0) {
                                long effectiveFreeKb = availKb > 0 ? availKb : (freeKb + bufKb + cacheKb);
                                long usedBytes = Math.max(0, (totalKb - effectiveFreeKb) * 1024L);
                                long totalBytes = totalKb * 1024L;
                                int pct = (int) ((usedBytes * 100L) / totalBytes);
                                animateMemText(lastMemUsedBytes, usedBytes, totalBytes, lastMemPct, pct);
                                animateProgressBar(statsMemBar, lastMemPct, pct);
                                lastMemUsedBytes = usedBytes;
                                lastMemTotalBytes = totalBytes;
                                lastMemPct = pct;
                            }
                        } else if ("DISK".equals(key)) {
                            statsDiskVal.setText(val);
                            String[] parts = val.trim().split("\\s+");
                            for (String p : parts) {
                                if (p.endsWith("%")) {
                                    try {
                                        int pct = Integer.parseInt(p.replace("%", ""));
                                        animateProgressBar(statsDiskBar, lastDiskPct, pct);
                                        lastDiskPct = pct;
                                    } catch (NumberFormatException ignored) {
                                    }
                                }
                            }
                        }
                    }
                    String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
                    statsStatus.setText("Live • Updated " + stamp);
                });
            } catch (Exception e) {
                runOnUiThread(() -> statsStatus.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private View buildNetworkTab() {
        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));
        outer.addView(root);

        netStatus = new TextView(this);
        netStatus.setText("Manage connected devices, block internet, or limit speeds");
        netStatus.setTextSize(12);
        netStatus.setTextColor(COL_MUTED);
        netStatus.setPadding(dp(2), 0, dp(2), dp(8));
        root.addView(netStatus);

        // Connected Devices UI Card
        MaterialCardView devCard = card();
        LinearLayout devInner = new LinearLayout(this);
        devInner.setOrientation(LinearLayout.VERTICAL);
        devInner.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout devHeader = new LinearLayout(this);
        devHeader.setOrientation(LinearLayout.HORIZONTAL);
        devHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout devTitleCol = new LinearLayout(this);
        devTitleCol.setOrientation(LinearLayout.VERTICAL);
        devTitleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devTitleCol.addView(label("CONNECTED DEVICES", 11, COL_ACCENT));
        devicesSummary = new TextView(this);
        devicesSummary.setText("Tap Refresh to scan devices");
        devicesSummary.setTextSize(11);
        devicesSummary.setTextColor(COL_MUTED);
        devTitleCol.addView(devicesSummary);
        devHeader.addView(devTitleCol);

        MaterialButton refreshDev = new MaterialButton(this);
        refreshDev.setText("Refresh");
        refreshDev.setAllCaps(false);
        refreshDev.setTextSize(12);
        refreshDev.setCornerRadius(dp(10));
        refreshDev.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        refreshDev.setTextColor(COL_TEXT);
        refreshDev.setOnClickListener(v -> loadConnectedDevices());
        devHeader.addView(refreshDev, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        devInner.addView(devHeader);

        devicesContainer = new LinearLayout(this);
        devicesContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams dconP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dconP.setMargins(0, dp(10), 0, 0);
        devInner.addView(devicesContainer, dconP);
        devCard.addView(devInner);
        root.addView(devCard);

        // Firewall Manager UI Card
        MaterialCardView fwCard = card();
        LinearLayout fwInner = new LinearLayout(this);
        fwInner.setOrientation(LinearLayout.VERTICAL);
        fwInner.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout fwHeader = new LinearLayout(this);
        fwHeader.setOrientation(LinearLayout.HORIZONTAL);
        fwHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout fwTitleCol = new LinearLayout(this);
        fwTitleCol.setOrientation(LinearLayout.VERTICAL);
        fwTitleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fwTitleCol.addView(label("FIREWALL & PORT FORWARDS", 11, COL_ACCENT));
        fwSummary = new TextView(this);
        fwSummary.setText("Tap Load to view & edit rules");
        fwSummary.setTextSize(11);
        fwSummary.setTextColor(COL_MUTED);
        fwTitleCol.addView(fwSummary);
        fwHeader.addView(fwTitleCol);

        MaterialButton fwLoadBtn = new MaterialButton(this);
        fwLoadBtn.setText("Load");
        fwLoadBtn.setAllCaps(false);
        fwLoadBtn.setTextSize(12);
        fwLoadBtn.setCornerRadius(dp(10));
        fwLoadBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        fwLoadBtn.setTextColor(COL_TEXT);
        fwLoadBtn.setOnClickListener(v -> loadFirewallRules());
        fwHeader.addView(fwLoadBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        fwInner.addView(fwHeader);

        LinearLayout fwBtnRow = new LinearLayout(this);
        fwBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fbrp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fbrp.setMargins(0, dp(8), 0, 0);
        fwBtnRow.addView(netToolBtn("+ Block IP/Port", this::promptAddBlockRule), new LinearLayout.LayoutParams(0, dp(36), 1f));
        LinearLayout.LayoutParams fmid = new LinearLayout.LayoutParams(0, dp(36), 1f);
        fmid.setMargins(dp(6), 0, dp(6), 0);
        fwBtnRow.addView(netToolBtn("+ Port Forward", this::promptAddPortForward), fmid);
        fwBtnRow.addView(netToolBtn("Reload", () -> runNetTool("Reload Firewall", "/etc/init.d/firewall reload 2>&1 && echo 'Firewall reloaded'")), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        fwInner.addView(fwBtnRow, fbrp);

        fwContainer = new LinearLayout(this);
        fwContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams fconP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fconP.setMargins(0, dp(8), 0, 0);
        fwInner.addView(fwContainer, fconP);
        fwCard.addView(fwInner);
        LinearLayout.LayoutParams fwcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fwcp.setMargins(0, dp(10), 0, 0);
        root.addView(fwCard, fwcp);

        // Traffic Redirect UI Card
        MaterialCardView redirCard = card();
        LinearLayout redirInner = new LinearLayout(this);
        redirInner.setOrientation(LinearLayout.VERTICAL);
        redirInner.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout redirHeader = new LinearLayout(this);
        redirHeader.setOrientation(LinearLayout.HORIZONTAL);
        redirHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout redirTitleCol = new LinearLayout(this);
        redirTitleCol.setOrientation(LinearLayout.VERTICAL);
        redirTitleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        redirTitleCol.addView(label("TRAFFIC REDIRECT", 11, COL_ACCENT));
        redirSummary = new TextView(this);
        redirSummary.setText("Redirect HTTP/DNS/TCP/UDP from a device or all devices");
        redirSummary.setTextSize(11);
        redirSummary.setTextColor(COL_MUTED);
        redirTitleCol.addView(redirSummary);
        redirHeader.addView(redirTitleCol);

        MaterialButton redirLoadBtn = new MaterialButton(this);
        redirLoadBtn.setText("Load");
        redirLoadBtn.setAllCaps(false);
        redirLoadBtn.setTextSize(12);
        redirLoadBtn.setCornerRadius(dp(10));
        redirLoadBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        redirLoadBtn.setTextColor(COL_TEXT);
        redirLoadBtn.setOnClickListener(v -> loadRedirectRules());
        redirHeader.addView(redirLoadBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));
        redirInner.addView(redirHeader);

        TextView httpsNote = new TextView(this);
        httpsNote.setText("Note: HTTP (80) & DNS (53) redirect cleanly. HTTPS (443) triggers a TLS cert warning unless the destination serves a trusted certificate.");
        httpsNote.setTextSize(10);
        httpsNote.setTextColor(COL_AMBER);
        httpsNote.setPadding(0, dp(6), 0, dp(6));
        redirInner.addView(httpsNote);

        MaterialButton addRedirBtn = new MaterialButton(this);
        addRedirBtn.setText("+ Add Redirect Rule");
        addRedirBtn.setAllCaps(false);
        addRedirBtn.setTextSize(12);
        addRedirBtn.setCornerRadius(dp(10));
        addRedirBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        addRedirBtn.setTextColor(COL_TEXT);
        addRedirBtn.setOnClickListener(v -> promptAddRedirectRule());
        redirInner.addView(addRedirBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)));

        redirContainer = new LinearLayout(this);
        redirContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rconP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rconP.setMargins(0, dp(8), 0, 0);
        redirInner.addView(redirContainer, rconP);
        redirCard.addView(redirInner);
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcp.setMargins(0, dp(10), 0, 0);
        root.addView(redirCard, rcp);

        // Quick network actions
        MaterialCardView actionsCard = card();
        LinearLayout ac = new LinearLayout(this);
        ac.setOrientation(LinearLayout.VERTICAL);
        ac.setPadding(dp(14), dp(12), dp(14), dp(14));
        ac.addView(label("MONITORING & DISCOVERY", 11, COL_ACCENT));

        ChipGroup group = new ChipGroup(this);
        addNetChip(group, "Wi-Fi Info", "iwinfo 2>/dev/null || uci show wireless 2>/dev/null || echo 'iwinfo unavailable'");
        addNetChip(group, "WAN & Routes", "echo '=== Default Route ==='; ip route 2>/dev/null || route -n; echo '\n=== DNS ==='; cat /etc/resolv.conf 2>/dev/null");
        addNetChip(group, "Interfaces RX/TX", "cat /proc/net/dev");
        addNetChip(group, "Open Ports", "netstat -lntu 2>/dev/null || ss -lntu 2>/dev/null");
        addNetChip(group, "Firewall Rules", "iptables -L -n --line-numbers 2>/dev/null | head -n 80");
        addNetChip(group, "DHCP Config", "cat /etc/config/dhcp 2>/dev/null | head -n 100");
        addNetChip(group, "Flush DNS", "/etc/init.d/dnsmasq restart 2>&1 && echo 'dnsmasq restarted'");
        addNetChip(group, "Reload Wi-Fi", "wifi reload 2>&1 && echo 'Wi-Fi reloaded'");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.setMargins(0, dp(8), 0, 0);
        ac.addView(group, gp);
        actionsCard.addView(ac);
        LinearLayout.LayoutParams acp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        acp.setMargins(0, dp(10), 0, 0);
        root.addView(actionsCard, acp);

        // Ping / Traceroute / DNS tool
        MaterialCardView diagCard = card();
        LinearLayout dc = new LinearLayout(this);
        dc.setOrientation(LinearLayout.VERTICAL);
        dc.setPadding(dp(14), dp(12), dp(14), dp(14));
        dc.addView(label("PING / TRACEROUTE / DNS", 11, COL_ACCENT));

        TextInputLayout hostBox = new TextInputLayout(this);
        hostBox.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        hostBox.setHint("Host or IP (e.g. 1.1.1.1)");
        netHostField = new TextInputEditText(this);
        netHostField.setText("1.1.1.1");
        netHostField.setTextColor(COL_TEXT);
        netHostField.setHintTextColor(COL_MUTED);
        netHostField.setTextSize(13);
        netHostField.setTypeface(Typeface.MONOSPACE);
        netHostField.setSingleLine(true);
        hostBox.addView(netHostField);
        LinearLayout.LayoutParams hbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hbp.setMargins(0, dp(8), 0, 0);
        dc.addView(hostBox, hbp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.setMargins(0, dp(8), 0, 0);
        btnRow.addView(netToolBtn("Ping", () -> {
            String h = safeNetHost();
            runNetTool("Ping " + h, "ping -c 4 '" + h + "' 2>&1");
        }), new LinearLayout.LayoutParams(0, dp(40), 1f));
        LinearLayout.LayoutParams midP = new LinearLayout.LayoutParams(0, dp(40), 1f);
        midP.setMargins(dp(6), 0, dp(6), 0);
        btnRow.addView(netToolBtn("Trace", () -> {
            String h = safeNetHost();
            runNetTool("Traceroute " + h, "traceroute -m 12 '" + h + "' 2>&1");
        }), midP);
        btnRow.addView(netToolBtn("DNS", () -> {
            String h = safeNetHost();
            runNetTool("DNS " + h, "nslookup '" + h + "' 2>&1");
        }), new LinearLayout.LayoutParams(0, dp(40), 1f));
        dc.addView(btnRow, brp);
        diagCard.addView(dc);
        LinearLayout.LayoutParams dcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dcp.setMargins(0, dp(10), 0, 0);
        root.addView(diagCard, dcp);

        // Fixed-height scrollable output card
        MaterialCardView outCard = card();
        LinearLayout oc = new LinearLayout(this);
        oc.setOrientation(LinearLayout.VERTICAL);
        oc.setPadding(dp(14), dp(12), dp(14), dp(14));
        oc.addView(label("OUTPUT", 11, COL_GREEN));
        ScrollView netScroll = new ScrollView(this);
        netScroll.setBackground(pillBg(COL_TERM_BG, COL_STROKE, 10));
        netScroll.setVerticalScrollBarEnabled(true);
        makeInnerScrollable(netScroll);
        netOutput = new TextView(this);
        netOutput.setTypeface(Typeface.MONOSPACE);
        netOutput.setTextSize(11);
        netOutput.setTextColor(COL_TERM_FG);
        netOutput.setPadding(dp(12), dp(10), dp(12), dp(10));
        netOutput.setText("Tap any tool above to inspect network state.");
        netScroll.addView(netOutput, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        op.setMargins(0, dp(8), 0, 0);
        oc.addView(netScroll, op);
        outCard.addView(oc);
        LinearLayout.LayoutParams ocp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ocp.setMargins(0, dp(10), 0, 0);
        root.addView(outCard, ocp);

        return outer;
    }

    private void loadConnectedDevices() {
        devicesSummary.setText("Scanning devices on " + targetHost + " ...");
        final String host = targetHost;
        new Thread(() -> {
            try {
                String cmd = "echo '@@LEASES@@'; cat /tmp/dhcp.leases 2>/dev/null; echo '@@BLOCKED@@'; iptables -S FORWARD 2>/dev/null | grep -i 'DROP' || true";
                String out = Lamp.ssh(host, cmd);
                String leasesPart = "";
                String blockedPart = "";
                String[] parts = out.split("@@BLOCKED@@");
                if (parts.length > 0) {
                    leasesPart = parts[0].replace("@@LEASES@@", "").trim();
                }
                if (parts.length > 1) {
                    blockedPart = parts[1].toLowerCase(Locale.ROOT);
                }
                final String finalBlocked = blockedPart;
                final List<String[]> devices = new ArrayList<>();
                if (!leasesPart.isEmpty()) {
                    for (String line : leasesPart.split("\n")) {
                        String[] f = line.trim().split("\\s+");
                        if (f.length >= 4) {
                            String mac = f[1].toLowerCase(Locale.ROOT);
                            String ip = f[2];
                            String name = "*".equals(f[3]) ? "Unknown device" : f[3];
                            boolean blocked = finalBlocked.contains(mac);
                            devices.add(new String[]{name, ip, mac, blocked ? "1" : "0"});
                        }
                    }
                }
                runOnUiThread(() -> {
                    devicesContainer.removeAllViews();
                    if (devices.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No DHCP leases found yet.");
                        empty.setTextSize(12);
                        empty.setTextColor(COL_MUTED);
                        empty.setPadding(dp(4), dp(6), dp(4), dp(6));
                        devicesContainer.addView(empty);
                        devicesSummary.setText("0 devices found");
                    } else {
                        for (String[] d : devices) {
                            addDeviceCard(d[0], d[1], d[2], "1".equals(d[3]));
                        }
                        lastDevices.clear();
                        lastDevices.addAll(devices);
                        devicesSummary.setText(devices.size() + " device" + (devices.size() == 1 ? "" : "s") + " connected");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> devicesSummary.setText("Scan failed: " + e.getMessage()));
            }
        }).start();
    }

    private void addDeviceCard(String name, String ip, String mac, boolean blocked) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(pillBg(COL_SURFACE_ALT, blocked ? COL_RED : COL_STROKE, 12));
        box.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView nameTv = new TextView(this);
        nameTv.setText(name);
        nameTv.setTextSize(14);
        nameTv.setTypeface(Typeface.DEFAULT_BOLD);
        nameTv.setTextColor(COL_TEXT);
        info.addView(nameTv);
        TextView subTv = new TextView(this);
        subTv.setText(ip + "  •  " + mac);
        subTv.setTextSize(11);
        subTv.setTypeface(Typeface.MONOSPACE);
        subTv.setTextColor(COL_MUTED);
        info.addView(subTv);
        top.addView(info);

        TextView badge = new TextView(this);
        badge.setText(blocked ? "BLOCKED" : "ONLINE");
        badge.setTextSize(9);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        int bc = blocked ? COL_ACCENT : COL_GREEN;
        badge.setTextColor(bc);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        badge.setBackground(pillBg(Color.argb(36, Color.red(bc), Color.green(bc), Color.blue(bc)), bc, 99));
        top.addView(badge);
        box.addView(top);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.setMargins(0, dp(8), 0, 0);

        MaterialButton blockBtn = new MaterialButton(this);
        blockBtn.setText(blocked ? "Unblock" : "Block");
        blockBtn.setAllCaps(false);
        blockBtn.setTextSize(11);
        blockBtn.setCornerRadius(dp(8));
        blockBtn.setBackgroundTintList(ColorStateList.valueOf(blocked ? Color.parseColor("#21472A") : Color.parseColor("#54211E")));
        blockBtn.setTextColor(COL_TEXT);
        blockBtn.setOnClickListener(v -> toggleDeviceBlock(name, mac, blocked));
        btnRow.addView(blockBtn, new LinearLayout.LayoutParams(0, dp(34), 1f));

        MaterialButton limitBtn = new MaterialButton(this);
        limitBtn.setText("Limit Speed");
        limitBtn.setAllCaps(false);
        limitBtn.setTextSize(11);
        limitBtn.setCornerRadius(dp(8));
        limitBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE));
        limitBtn.setTextColor(COL_TEXT);
        limitBtn.setOnClickListener(v -> showSpeedLimitDialog(name, ip, mac));
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        lbp.setMargins(dp(6), 0, dp(6), 0);
        btnRow.addView(limitBtn, lbp);

        MaterialButton moreBtn = new MaterialButton(this);
        moreBtn.setText("More");
        moreBtn.setAllCaps(false);
        moreBtn.setTextSize(11);
        moreBtn.setCornerRadius(dp(8));
        moreBtn.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE));
        moreBtn.setTextColor(COL_TEXT);
        moreBtn.setOnClickListener(v -> showDeviceMoreDialog(name, ip, mac));
        btnRow.addView(moreBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));

        box.addView(btnRow, brp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, dp(8));
        devicesContainer.addView(box, cp);
    }

    private void toggleDeviceBlock(String name, String mac, boolean currentlyBlocked) {
        String safeMac = mac.replaceAll("[^0-9a-fA-F:]", "");
        String cmd = currentlyBlocked
                ? "iptables -D FORWARD -m mac --mac-source " + safeMac + " -j DROP 2>&1 || true"
                : "iptables -I FORWARD 1 -m mac --mac-source " + safeMac + " -j DROP 2>&1";
        devicesSummary.setText((currentlyBlocked ? "Unblocking " : "Blocking ") + name + " ...");
        new Thread(() -> {
            try {
                Lamp.ssh(targetHost, cmd);
                runOnUiThread(this::loadConnectedDevices);
            } catch (Exception e) {
                runOnUiThread(() -> devicesSummary.setText("Failed: " + e.getMessage()));
            }
        }).start();
    }

    private void showSpeedLimitDialog(String name, String ip, String mac) {
        String[] labels = {"Unlimited (Remove Limit)", "1 Mbps", "5 Mbps", "10 Mbps", "25 Mbps"};
        String[] rates = {"0", "125kb/s", "625kb/s", "1250kb/s", "3125kb/s"};
        new AlertDialog.Builder(this)
                .setTitle("Limit speed: " + name)
                .setItems(labels, (d, which) -> {
                    String safeIp = ip.replaceAll("[^0-9.]", "");
                    String cleanup = "iptables -D FORWARD -d " + safeIp + " -m hashlimit --hashlimit-name jidu_" + safeIp.replace(".", "_") + " --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; "
                            + "iptables -D FORWARD -d " + safeIp + " -j DROP 2>/dev/null || true; ";
                    String apply = which == 0 ? "echo 'Speed limit cleared for " + safeIp + "'"
                            : "iptables -I FORWARD 1 -d " + safeIp + " -j DROP && iptables -I FORWARD 1 -d " + safeIp + " -m hashlimit --hashlimit-name jidu_" + safeIp.replace(".", "_") + " --hashlimit-above " + rates[which] + " --hashlimit-mode dstip -j ACCEPT 2>&1 || echo 'Note: router kernel may lack hashlimit module'";
                    runNetTool("Limit " + name + " (" + labels[which] + ")", cleanup + apply);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDeviceMoreDialog(String name, String ip, String mac) {
        String[] items = {"Copy IP (" + ip + ")", "Copy MAC (" + mac + ")", "Ping from router"};
        new AlertDialog.Builder(this)
                .setTitle(name)
                .setItems(items, (d, which) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (which == 0 && cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("ip", ip));
                        netStatus.setText("Copied IP: " + ip);
                    } else if (which == 1 && cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("mac", mac));
                        netStatus.setText("Copied MAC: " + mac);
                    } else if (which == 2) {
                        netHostField.setText(ip);
                        runNetTool("Ping " + ip, "ping -c 4 '" + ip.replaceAll("[^0-9.]", "") + "' 2>&1");
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void loadFirewallRules() {
        fwSummary.setText("Loading firewall rules ...");
        final String host = targetHost;
        new Thread(() -> {
            try {
                String out = Lamp.ssh(host, "iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true");
                final List<String> rules = new ArrayList<>();
                for (String ln : out.split("\n")) {
                    String t = ln.trim();
                    if (!t.isEmpty()) {
                        rules.add(t);
                    }
                }
                runOnUiThread(() -> {
                    fwContainer.removeAllViews();
                    if (rules.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No custom DROP/REJECT rules in FORWARD chain.");
                        empty.setTextSize(11);
                        empty.setTextColor(COL_MUTED);
                        empty.setPadding(dp(4), dp(4), dp(4), dp(4));
                        fwContainer.addView(empty);
                        fwSummary.setText("0 custom block rules");
                    } else {
                        for (String r : rules) {
                            addFwRuleCard(r);
                        }
                        fwSummary.setText(rules.size() + " custom block rule" + (rules.size() == 1 ? "" : "s"));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> fwSummary.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void addFwRuleCard(String ruleSpec) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(pillBg(COL_SURFACE_ALT, COL_STROKE, 10));
        row.setPadding(dp(10), dp(8), dp(8), dp(8));

        TextView tv = new TextView(this);
        tv.setText(ruleSpec);
        tv.setTextSize(10);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextColor(COL_TEXT);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (ruleSpec.startsWith("-A ")) {
            MaterialButton del = new MaterialButton(this);
            del.setText("Remove");
            del.setAllCaps(false);
            del.setTextSize(10);
            del.setCornerRadius(dp(8));
            del.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#54211E")));
            del.setTextColor(COL_TEXT);
            del.setOnClickListener(v -> {
                String delCmd = "iptables -D " + ruleSpec.substring(3) + " 2>&1";
                new Thread(() -> {
                    try {
                        Lamp.ssh(targetHost, delCmd);
                        runOnUiThread(this::loadFirewallRules);
                    } catch (Exception e) {
                        runOnUiThread(() -> fwSummary.setText("Remove failed: " + e.getMessage()));
                    }
                }).start();
            });
            LinearLayout.LayoutParams dpP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            dpP.setMargins(dp(6), 0, 0, 0);
            row.addView(del, dpP);
        }

        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        fwContainer.addView(row, rp);
    }

    private void promptAddBlockRule() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);

        final TextInputEditText ipInput = new TextInputEditText(this);
        ipInput.setHint("IP to block (e.g. 192.168.31.50 or 8.8.8.8)");
        ipInput.setTextColor(COL_TEXT);
        ipInput.setHintTextColor(COL_MUTED);
        ipInput.setSingleLine(true);
        form.addView(ipInput);

        final TextInputEditText portInput = new TextInputEditText(this);
        portInput.setHint("Optional TCP port (e.g. 443)");
        portInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        portInput.setTextColor(COL_TEXT);
        portInput.setHintTextColor(COL_MUTED);
        portInput.setSingleLine(true);
        form.addView(portInput);

        new AlertDialog.Builder(this)
                .setTitle("Add Firewall Block Rule")
                .setView(form)
                .setPositiveButton("Block", (d, w) -> {
                    String ip = ipInput.getText() == null ? "" : ipInput.getText().toString().trim().replaceAll("[^0-9./]", "");
                    String port = portInput.getText() == null ? "" : portInput.getText().toString().trim().replaceAll("[^0-9]", "");
                    if (ip.isEmpty()) {
                        return;
                    }
                    String cmd = port.isEmpty()
                            ? "iptables -I FORWARD 1 -d " + ip + " -j DROP 2>&1"
                            : "iptables -I FORWARD 1 -d " + ip + " -p tcp --dport " + port + " -j DROP 2>&1";
                    new Thread(() -> {
                        try {
                            Lamp.ssh(targetHost, cmd);
                            runOnUiThread(this::loadFirewallRules);
                        } catch (Exception e) {
                            runOnUiThread(() -> fwSummary.setText("Block failed: " + e.getMessage()));
                        }
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptAddPortForward() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);

        final TextInputEditText nameIn = new TextInputEditText(this);
        nameIn.setHint("Rule name (e.g. WebServer)");
        nameIn.setTextColor(COL_TEXT);
        nameIn.setHintTextColor(COL_MUTED);
        form.addView(nameIn);

        final TextInputEditText extPort = new TextInputEditText(this);
        extPort.setHint("External port (e.g. 8080)");
        extPort.setInputType(InputType.TYPE_CLASS_NUMBER);
        extPort.setTextColor(COL_TEXT);
        extPort.setHintTextColor(COL_MUTED);
        form.addView(extPort);

        final TextInputEditText intIp = new TextInputEditText(this);
        intIp.setHint("Internal IP (e.g. 192.168.31.100)");
        intIp.setTextColor(COL_TEXT);
        intIp.setHintTextColor(COL_MUTED);
        form.addView(intIp);

        final TextInputEditText intPort = new TextInputEditText(this);
        intPort.setHint("Internal port (e.g. 80)");
        intPort.setInputType(InputType.TYPE_CLASS_NUMBER);
        intPort.setTextColor(COL_TEXT);
        intPort.setHintTextColor(COL_MUTED);
        form.addView(intPort);

        new AlertDialog.Builder(this)
                .setTitle("Add Port Forward (TCP)")
                .setView(form)
                .setPositiveButton("Add", (d, w) -> {
                    String n = (nameIn.getText() == null ? "Forward" : nameIn.getText().toString()).replaceAll("[^a-zA-Z0-9_-]", "");
                    String ep = (extPort.getText() == null ? "" : extPort.getText().toString()).replaceAll("[^0-9]", "");
                    String ii = (intIp.getText() == null ? "" : intIp.getText().toString()).replaceAll("[^0-9.]", "");
                    String ip = (intPort.getText() == null ? "" : intPort.getText().toString()).replaceAll("[^0-9]", "");
                    if (ep.isEmpty() || ii.isEmpty() || ip.isEmpty()) {
                        return;
                    }
                    String cmd = "uci add firewall redirect >/dev/null && "
                            + "uci set firewall.@redirect[-1].name='" + n + "' && "
                            + "uci set firewall.@redirect[-1].src='wan' && "
                            + "uci set firewall.@redirect[-1].proto='tcp' && "
                            + "uci set firewall.@redirect[-1].src_dport='" + ep + "' && "
                            + "uci set firewall.@redirect[-1].dest='lan' && "
                            + "uci set firewall.@redirect[-1].dest_ip='" + ii + "' && "
                            + "uci set firewall.@redirect[-1].dest_port='" + ip + "' && "
                            + "uci set firewall.@redirect[-1].target='DNAT' && "
                            + "uci commit firewall && /etc/init.d/firewall reload 2>&1 && echo 'Port forward added'";
                    runNetTool("Add Port Forward " + ep + " -> " + ii + ":" + ip, cmd);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean isSshAuthError(Throwable e) {
        if (e == null || e.getMessage() == null) {
            return false;
        }
        String m = e.getMessage().toLowerCase(Locale.ROOT);
        return m.contains("auth fail") || m.contains("userauth") || m.contains("authentication") || m.contains("password");
    }

    private void maybePromptSshPassword(Throwable e, Runnable onRetry) {
        if (!isSshAuthError(e) || sshPromptOpen) {
            return;
        }
        runOnUiThread(() -> {
            if (sshPromptOpen || isFinishing()) {
                return;
            }
            sshPromptOpen = true;
            final TextInputEditText pwIn = new TextInputEditText(this);
            pwIn.setHint("Root SSH password");
            pwIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwIn.setTextColor(COL_TEXT);
            pwIn.setHintTextColor(COL_MUTED);
            pwIn.setSingleLine(true);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setPadding(dp(20), dp(10), dp(20), 0);
            wrap.addView(pwIn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(this)
                    .setTitle("SSH password required")
                    .setMessage("The router rejected SSH authentication for root@" + targetHost + ". Enter your SSH password to continue.")
                    .setView(wrap)
                    .setOnDismissListener(d -> sshPromptOpen = false)
                    .setPositiveButton("Connect", (d, w) -> {
                        String pw = pwIn.getText() == null ? "" : pwIn.getText().toString();
                        Lamp.sshPassword = pw;
                        prefs.edit().putString(KEY_SSH_PASS, pw).apply();
                        if (onRetry != null) {
                            onRetry.run();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void loadRedirectRules() {
        redirSummary.setText("Loading redirect rules ...");
        final String host = targetHost;
        new Thread(() -> {
            try {
                String out = Lamp.ssh(host, "iptables -t nat -S PREROUTING 2>/dev/null | grep 'DNAT' || true");
                final List<String> rules = new ArrayList<>();
                for (String ln : out.split("\n")) {
                    String t = ln.trim();
                    if (!t.isEmpty()) {
                        rules.add(t);
                    }
                }
                runOnUiThread(() -> {
                    redirContainer.removeAllViews();
                    if (rules.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText("No active DNAT redirect rules.");
                        empty.setTextSize(11);
                        empty.setTextColor(COL_MUTED);
                        empty.setPadding(dp(4), dp(4), dp(4), dp(4));
                        redirContainer.addView(empty);
                        redirSummary.setText("0 active redirects");
                    } else {
                        for (String r : rules) {
                            addRedirectRuleCard(r);
                        }
                        redirSummary.setText(rules.size() + " active redirect" + (rules.size() == 1 ? "" : "s"));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> redirSummary.setText("Error: " + e.getMessage()));
                maybePromptSshPassword(e, this::loadRedirectRules);
            }
        }).start();
    }

    private void addRedirectRuleCard(String ruleSpec) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(pillBg(COL_SURFACE_ALT, COL_STROKE, 10));
        row.setPadding(dp(10), dp(8), dp(8), dp(8));

        TextView tv = new TextView(this);
        tv.setText(ruleSpec);
        tv.setTextSize(10);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setTextColor(COL_TEXT);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (ruleSpec.startsWith("-A ")) {
            MaterialButton del = new MaterialButton(this);
            del.setText("Remove");
            del.setAllCaps(false);
            del.setTextSize(10);
            del.setCornerRadius(dp(8));
            del.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#54211E")));
            del.setTextColor(COL_TEXT);
            del.setOnClickListener(v -> {
                String delCmd = "iptables -t nat -D " + ruleSpec.substring(3) + " 2>&1";
                new Thread(() -> {
                    try {
                        Lamp.ssh(targetHost, delCmd);
                        runOnUiThread(this::loadRedirectRules);
                    } catch (Exception e) {
                        runOnUiThread(() -> redirSummary.setText("Remove failed: " + e.getMessage()));
                        maybePromptSshPassword(e, this::loadRedirectRules);
                    }
                }).start();
            });
            LinearLayout.LayoutParams dpP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            dpP.setMargins(dp(6), 0, 0, 0);
            row.addView(del, dpP);
        }

        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        redirContainer.addView(row, rp);
    }

    private void promptAddRedirectRule() {
        final List<String> scopeLabels = new ArrayList<>();
        final List<String> scopeIps = new ArrayList<>();
        scopeLabels.add("All devices (br-lan)");
        scopeIps.add("ALL");
        for (String[] d : lastDevices) {
            scopeLabels.add(d[0] + " (" + d[1] + ")");
            scopeIps.add(d[1]);
        }
        scopeLabels.add("Custom device IP...");
        scopeIps.add("CUSTOM");

        final String[] typeLabels = {
                "HTTP (TCP 80)",
                "DNS (UDP 53)",
                "HTTPS (TCP 443 — cert warning)",
                "TCP (custom port)",
                "UDP (custom port)",
                "Both TCP + UDP (custom port)"
        };

        new AlertDialog.Builder(this)
                .setTitle("1. Select device(s) to redirect")
                .setItems(scopeLabels.toArray(new String[0]), (d1, devIdx) -> {
                    String chosen = scopeIps.get(devIdx);
                    if ("CUSTOM".equals(chosen)) {
                        final TextInputEditText customIp = new TextInputEditText(this);
                        customIp.setHint("e.g. 192.168.31.50");
                        customIp.setTextColor(COL_TEXT);
                        customIp.setHintTextColor(COL_MUTED);
                        LinearLayout w = new LinearLayout(this);
                        w.setPadding(dp(20), dp(10), dp(20), 0);
                        w.addView(customIp);
                        new AlertDialog.Builder(this)
                                .setTitle("Enter device IP")
                                .setView(w)
                                .setPositiveButton("Next", (dx, wx) -> {
                                    String ip = customIp.getText() == null ? "" : customIp.getText().toString().trim().replaceAll("[^0-9.]", "");
                                    if (!ip.isEmpty()) {
                                        pickRedirectType(ip, typeLabels);
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    } else {
                        pickRedirectType(chosen, typeLabels);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void pickRedirectType(String srcScope, String[] typeLabels) {
        new AlertDialog.Builder(this)
                .setTitle("2. Select request type")
                .setItems(typeLabels, (d2, typeIdx) -> {
                    String defaultPort = typeIdx == 0 ? "80" : (typeIdx == 1 ? "53" : (typeIdx == 2 ? "443" : "80"));
                    LinearLayout form = new LinearLayout(this);
                    form.setOrientation(LinearLayout.VERTICAL);
                    form.setPadding(dp(20), dp(10), dp(20), 0);

                    final TextInputEditText srcPortIn = new TextInputEditText(this);
                    srcPortIn.setHint("Source port (e.g. " + defaultPort + ")");
                    srcPortIn.setText(defaultPort);
                    srcPortIn.setInputType(InputType.TYPE_CLASS_NUMBER);
                    srcPortIn.setTextColor(COL_TEXT);
                    srcPortIn.setHintTextColor(COL_MUTED);
                    form.addView(srcPortIn);

                    final TextInputEditText destIn = new TextInputEditText(this);
                    destIn.setHint("URL or IP:port (e.g. http://example.com or 192.168.31.100:8080)");
                    destIn.setTextColor(COL_TEXT);
                    destIn.setHintTextColor(COL_MUTED);
                    form.addView(destIn);

                    String msg = typeIdx == 2
                            ? "HTTPS note: browsers will show a TLS certificate warning unless the destination serves a valid trusted cert."
                            : "Traffic matching this rule will be DNAT'd to the destination address.";

                    new AlertDialog.Builder(this)
                            .setTitle("3. Redirect destination")
                            .setMessage(msg)
                            .setView(form)
                            .setPositiveButton("Apply", (d3, w3) -> {
                                String sp = (srcPortIn.getText() == null ? "" : srcPortIn.getText().toString()).replaceAll("[^0-9]", "");
                                String rawDst = destIn.getText() == null ? "" : destIn.getText().toString().trim();
                                if (sp.isEmpty() || rawDst.isEmpty()) {
                                    return;
                                }
                                String destHost = rawDst;
                                String destPort = sp;
                                try {
                                    if (rawDst.startsWith("http://") || rawDst.startsWith("https://")) {
                                        URI u = new URI(rawDst);
                                        if (u.getHost() != null && !u.getHost().isEmpty()) {
                                            destHost = u.getHost();
                                        }
                                        if (u.getPort() > 0) {
                                            destPort = String.valueOf(u.getPort());
                                        } else {
                                            destPort = rawDst.startsWith("https://") ? "443" : "80";
                                        }
                                    } else if (rawDst.contains(":")) {
                                        int colon = rawDst.lastIndexOf(':');
                                        destHost = rawDst.substring(0, colon);
                                        destPort = rawDst.substring(colon + 1).replaceAll("[^0-9]", "");
                                        if (destPort.isEmpty()) {
                                            destPort = sp;
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                                final String safeHost = destHost.replaceAll("[^a-zA-Z0-9.-]", "");
                                final String safePort = destPort.replaceAll("[^0-9]", "");
                                if (safeHost.isEmpty() || safePort.isEmpty()) {
                                    return;
                                }
                                final String match = "ALL".equals(srcScope) ? "-i br-lan" : "-s " + srcScope;
                                redirSummary.setText("Applying redirect to " + safeHost + ":" + safePort + " ...");
                                new Thread(() -> {
                                    try {
                                        String targetIp = safeHost;
                                        if (!safeHost.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                            String resolved = Lamp.ssh(targetHost, "nslookup '" + safeHost + "' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | tail -n 1").trim();
                                            if (!resolved.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                                resolved = Lamp.ssh(targetHost, "ping -c 1 -W 2 '" + safeHost + "' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | head -n 1").trim();
                                            }
                                            if (resolved.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                                targetIp = resolved;
                                            } else {
                                                runOnUiThread(() -> {
                                                    redirSummary.setText("Could not resolve " + safeHost + " to IPv4");
                                                    if (netOutput != null) {
                                                        netOutput.setText("[redirect] Failed to resolve hostname: " + safeHost);
                                                    }
                                                });
                                                return;
                                            }
                                        }
                                        String dst = targetIp + ":" + safePort;
                                        StringBuilder cmd = new StringBuilder();
                                        if (typeIdx == 0 || typeIdx == 2 || typeIdx == 3 || typeIdx == 5) {
                                            cmd.append("iptables -t nat -I PREROUTING 1 ").append(match)
                                                    .append(" -p tcp --dport ").append(sp)
                                                    .append(" -j DNAT --to-destination ").append(dst).append(" 2>&1; ");
                                        }
                                        if (typeIdx == 1 || typeIdx == 4 || typeIdx == 5) {
                                            cmd.append("iptables -t nat -I PREROUTING 1 ").append(match)
                                                    .append(" -p udp --dport ").append(sp)
                                                    .append(" -j DNAT --to-destination ").append(dst).append(" 2>&1; ");
                                        }
                                        cmd.append("iptables -t nat -C POSTROUTING -d ").append(targetIp)
                                                .append(" -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -d ")
                                                .append(targetIp).append(" -j MASQUERADE 2>&1");
                                        String out = Lamp.ssh(targetHost, cmd.toString()).trim();
                                        final String finalOut = out;
                                        final String finalDst = dst;
                                        runOnUiThread(() -> {
                                            if (netOutput != null) {
                                                netOutput.setText(finalOut.isEmpty() ? "[redirect] Added rule -> " + finalDst : "[redirect] " + finalDst + "\n" + finalOut);
                                            }
                                            if (!finalOut.isEmpty() && (finalOut.toLowerCase(Locale.ROOT).contains("error")
                                                    || finalOut.toLowerCase(Locale.ROOT).contains("fail")
                                                    || finalOut.toLowerCase(Locale.ROOT).contains("not found")
                                                    || finalOut.toLowerCase(Locale.ROOT).contains("bad")
                                                    || finalOut.toLowerCase(Locale.ROOT).contains("unknown"))) {
                                                redirSummary.setText("Error: " + finalOut.split("\n")[0]);
                                            } else {
                                                loadRedirectRules();
                                            }
                                        });
                                    } catch (Exception e) {
                                        runOnUiThread(() -> redirSummary.setText("Redirect failed: " + e.getMessage()));
                                        maybePromptSshPassword(e, this::loadRedirectRules);
                                    }
                                }).start();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addNetChip(ChipGroup group, String label, String cmd) {
        Chip ch = new Chip(this);
        ch.setText(label);
        ch.setTextSize(12);
        ch.setTextColor(COL_TEXT);
        ch.setChipBackgroundColor(ColorStateList.valueOf(COL_SURFACE_ALT));
        ch.setChipStrokeWidth(dp(1));
        ch.setChipStrokeColor(ColorStateList.valueOf(COL_STROKE));
        ch.setOnClickListener(v -> runNetTool(label, cmd));
        group.addView(ch);
    }

    private MaterialButton netToolBtn(String text, Runnable action) {
        MaterialButton b = new MaterialButton(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setCornerRadius(dp(10));
        b.setBackgroundTintList(ColorStateList.valueOf(COL_SURFACE_ALT));
        b.setTextColor(COL_TEXT);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private String safeNetHost() {
        String raw = netHostField != null && netHostField.getText() != null ? netHostField.getText().toString().trim() : "";
        if (raw.isEmpty()) {
            raw = "1.1.1.1";
        }
        return raw.replaceAll("[^a-zA-Z0-9.:_-]", "");
    }

    private void runNetTool(String title, String cmd) {
        netStatus.setText("Running: " + title + " ...");
        final String host = targetHost;
        new Thread(() -> {
            try {
                String out = Lamp.ssh(host, cmd);
                runOnUiThread(() -> {
                    netOutput.setText(out.trim().isEmpty() ? "(no output)" : out.trim());
                    netStatus.setText("Done: " + title);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    netOutput.setText("[err] " + e.getMessage());
                    netStatus.setText("Failed: " + title);
                });
            }
        }).start();
    }

    private View buildServicesTab() {
        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(8), dp(16), dp(24));
        outer.addView(root);

        svcStatus = new TextView(this);
        svcStatus.setText("Manage router services, root password, backups, and logs");
        svcStatus.setTextSize(12);
        svcStatus.setTextColor(COL_MUTED);
        svcStatus.setPadding(dp(2), 0, dp(2), dp(8));
        root.addView(svcStatus);

        MaterialCardView svcCard = card();
        LinearLayout sc = new LinearLayout(this);
        sc.setOrientation(LinearLayout.VERTICAL);
        sc.setPadding(dp(14), dp(12), dp(14), dp(14));
        sc.addView(label("SERVICES & POWER", 11, COL_ACCENT));
        ChipGroup sg = new ChipGroup(this);
        addSvcChip(sg, "Restart Dropbear", "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1", false);
        addSvcChip(sg, "Restart dnsmasq", "/etc/init.d/dnsmasq restart 2>&1 && echo 'dnsmasq restarted'", false);
        addSvcChip(sg, "Restart Network", "/etc/init.d/network restart 2>&1 && echo 'network restarted'", true);
        addSvcChip(sg, "Renew WAN", "ifup wan 2>&1 || udhcpc -R 2>&1", false);
        addSvcChip(sg, "Reboot Router", "reboot", true);
        LinearLayout.LayoutParams sgp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sgp.setMargins(0, dp(8), 0, 0);
        sc.addView(sg, sgp);
        svcCard.addView(sc);
        root.addView(svcCard);

        MaterialCardView secCard = card();
        LinearLayout sec = new LinearLayout(this);
        sec.setOrientation(LinearLayout.VERTICAL);
        sec.setPadding(dp(14), dp(12), dp(14), dp(14));
        sec.addView(label("SECURITY, BACKUP & LOGS", 11, COL_ACCENT));
        ChipGroup secg = new ChipGroup(this);

        Chip passChip = new Chip(this);
        passChip.setText("Set Root Password");
        passChip.setTextSize(12);
        passChip.setTextColor(COL_TEXT);
        passChip.setChipBackgroundColor(ColorStateList.valueOf(COL_SURFACE_ALT));
        passChip.setChipStrokeWidth(dp(1));
        passChip.setChipStrokeColor(ColorStateList.valueOf(COL_STROKE));
        passChip.setOnClickListener(v -> promptSetRootPassword());
        secg.addView(passChip);

        addSvcChip(secg, "Backup /etc/config", "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz", false);
        addSvcChip(secg, "System Logs (logread)", "logread 2>/dev/null | tail -n 80 || dmesg | tail -n 60", false);
        addSvcChip(secg, "Kernel Log (dmesg)", "dmesg | tail -n 60", false);
        addSvcChip(secg, "List Config Files", "ls -la /etc/config", false);
        addSvcChip(secg, "Init Scripts", "ls -la /etc/init.d", false);
        LinearLayout.LayoutParams secgp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secgp.setMargins(0, dp(8), 0, 0);
        sec.addView(secg, secgp);
        secCard.addView(sec);
        LinearLayout.LayoutParams secp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secp.setMargins(0, dp(10), 0, 0);
        root.addView(secCard, secp);

        MaterialCardView outCard = card();
        LinearLayout oc = new LinearLayout(this);
        oc.setOrientation(LinearLayout.VERTICAL);
        oc.setPadding(dp(14), dp(12), dp(14), dp(14));
        oc.addView(label("OUTPUT", 11, COL_GREEN));
        ScrollView svcScroll = new ScrollView(this);
        svcScroll.setBackground(pillBg(COL_TERM_BG, COL_STROKE, 10));
        svcScroll.setVerticalScrollBarEnabled(true);
        makeInnerScrollable(svcScroll);
        svcOutput = new TextView(this);
        svcOutput.setTypeface(Typeface.MONOSPACE);
        svcOutput.setTextSize(11);
        svcOutput.setTextColor(COL_TERM_FG);
        svcOutput.setPadding(dp(12), dp(10), dp(12), dp(10));
        svcOutput.setText("Select a service or system action above.");
        svcScroll.addView(svcOutput, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220));
        op.setMargins(0, dp(8), 0, 0);
        oc.addView(svcScroll, op);
        outCard.addView(oc);
        LinearLayout.LayoutParams ocp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ocp.setMargins(0, dp(10), 0, 0);
        root.addView(outCard, ocp);

        return outer;
    }

    private void addSvcChip(ChipGroup group, String label, String cmd, boolean confirm) {
        Chip ch = new Chip(this);
        ch.setText(label);
        ch.setTextSize(12);
        ch.setTextColor(confirm ? COL_ACCENT : COL_TEXT);
        ch.setChipBackgroundColor(ColorStateList.valueOf(COL_SURFACE_ALT));
        ch.setChipStrokeWidth(dp(1));
        ch.setChipStrokeColor(ColorStateList.valueOf(confirm ? COL_RED : COL_STROKE));
        ch.setOnClickListener(v -> {
            if (confirm) {
                new AlertDialog.Builder(this)
                        .setTitle(label + "?")
                        .setMessage("This may briefly disconnect SSH or Wi-Fi.")
                        .setPositiveButton("Run", (d, w) -> runSvcCmd(label, cmd))
                        .setNegativeButton("Cancel", null)
                        .show();
            } else {
                runSvcCmd(label, cmd);
            }
        });
        group.addView(ch);
    }

    private void runSvcCmd(String title, String cmd) {
        svcStatus.setText("Running: " + title + " ...");
        final String host = targetHost;
        new Thread(() -> {
            try {
                String out = Lamp.ssh(host, cmd);
                runOnUiThread(() -> {
                    svcOutput.setText(out.trim().isEmpty() ? "(done)" : out.trim());
                    svcStatus.setText("Done: " + title);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    svcOutput.setText("[err] " + e.getMessage());
                    svcStatus.setText("Failed: " + title);
                });
            }
        }).start();
    }

    private void promptSetRootPassword() {
        final TextInputEditText input = new TextInputEditText(this);
        input.setHint("New root password");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTextColor(COL_TEXT);
        input.setHintTextColor(COL_MUTED);
        input.setSingleLine(true);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(20), dp(10), dp(20), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Set root password")
                .setMessage("Warning: future automated SSH commands in this app assume passwordless root.")
                .setView(wrap)
                .setPositiveButton("Set", (d, w) -> {
                    String pw = input.getText() == null ? "" : input.getText().toString();
                    if (pw.isEmpty()) {
                        return;
                    }
                    String safe = pw.replace("'", "'\\''");
                    runSvcCmd("Set root password", "printf '%s\\n%s\\n' '" + safe + "' '" + safe + "' | passwd root 2>&1");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void beginJob() {
        if (busy[0]) {
            logLine("[ui] already running");
            return;
        }
        String rawUrl = urlField.getText().toString().trim();
        if (rawUrl.isEmpty()) {
            rawUrl = getString(R.string.default_url);
            urlField.setText(rawUrl);
        }
        prefs.edit().putString(KEY_URL, rawUrl).apply();

        busy[0] = true;
        startButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        final String u = rawUrl;
        final String p = passField.getText().toString();
        logLine("[ui] start jb :: " + u);
        new Thread(() -> {
            Rig rig = null;
            try {
                rig = new Rig(u, p, sink);
                targetHost = rig.host;
                boolean won = rig.unlock();
                if (won) {
                    isJailbroken = true;
                    isVerified = false;
                    prefs.edit()
                            .putBoolean(KEY_JAILBROKEN, true)
                            .putString(KEY_HOST, targetHost)
                            .apply();
                    updateStatusUi("JAILBROKEN • VERIFYING...", "Unlock complete, verifying root SSH on " + targetHost, COL_AMBER);
                    logLine("[ui] success — verifying SSH and unlocking tools");
                    verifyJailbreak(true);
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
