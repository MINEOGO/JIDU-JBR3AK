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
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.Base64;
import android.view.Gravity;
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

import com.caverock.androidsvg.SVG;
import com.google.android.material.textfield.TextInputEditText;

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

    private static final int TAB_HOME = 0;
    private static final int TAB_TERMINAL = 1;
    private static final int TAB_NETWORK = 2;
    private static final int TAB_FILES = 3;
    private static final int TAB_SETTINGS = 4;
    private static final int TAB_COUNT = 5;

    private SharedPreferences prefs;
    private FrameLayout rootShell;
    private FrameLayout contentFrame;
    private TextView topTitle;
    private TextView topSubtitle;
    private TextView topStatusDot;

    private final View[] tabViews = new View[TAB_COUNT];
    private final LinearLayout[] dockItems = new LinearLayout[TAB_COUNT];
    private final ImageView[] dockIcons = new ImageView[TAB_COUNT];
    private View dockLens;
    private FrameLayout dockContainer;
    private int currentTab = TAB_HOME;

    private TextView homeStatusBadge;
    private TextView homeStatusDetail;
    private TextView homeHostVal;
    private TextView homeModelVal;
    private TextView homeSshBadge;
    private TextView bootSshBtn;
    private boolean bootSshEnabled = false;
    private TextInputEditText urlField;
    private TextInputEditText passField;
    private TextView startBtn;
    private ProgressBar jbProgress;
    private TextView log;
    private ScrollView logScroll;
    private ObjectAnimator logScrollAnim;
    private LinearLayout sshQuickCard;
    private TextView sshText;

    private Glass.BarGraphView cpuGraph;
    private Glass.BarGraphView ramGraph;
    private Glass.BarGraphView dlGraph;
    private Glass.BarGraphView ulGraph;
    private TextView cpuReadout;
    private TextView ramReadout;
    private TextView dlReadout;
    private TextView ulReadout;
    private TextView statsLiveLabel;
    private TextView statsUptimeVal;
    private TextView statsLoadVal;
    private TextView statsDiskVal;
    private ProgressBar statsMemBar;
    private ProgressBar statsDiskBar;
    private int historyWindow = 16;

    private final List<Float> cpuHistory = new ArrayList<>();
    private final List<Float> ramHistory = new ArrayList<>();
    private final List<Float> dlHistory = new ArrayList<>();
    private final List<Float> ulHistory = new ArrayList<>();
    private long prevCpuTotal = 0;
    private long prevCpuIdle = 0;
    private long prevRxBytes = 0;
    private long prevTxBytes = 0;
    private long prevNetTimeMs = 0;
    private long lastMemUsedBytes = 0;
    private int lastMemPct = 0;
    private int lastDiskPct = 0;

    private final Handler statsHandler = new Handler(Looper.getMainLooper());
    private boolean statsPolling = false;
    private final Runnable statsTicker = new Runnable() {
        @Override
        public void run() {
            if (!statsPolling || currentTab != TAB_HOME) {
                return;
            }
            refreshLiveAnalytics();
            statsHandler.postDelayed(this, 2500);
        }
    };

    private TextView sshOutput;
    private ScrollView sshScroll;
    private ObjectAnimator sshScrollAnim;
    private TextInputEditText sshCmdField;
    private TextView sshHostLabel;
    private TextView sshExecState;

    private LinearLayout devicesContainer;
    private TextView devicesSummary;
    private LinearLayout fwContainer;
    private TextView fwSummary;
    private LinearLayout redirContainer;
    private TextView redirSummary;
    private TextInputEditText netHostField;
    private TextView netOutput;
    private TextView netStatus;
    private final List<String[]> lastDevices = new ArrayList<>();

    private LinearLayout fmBreadcrumbs;
    private LinearLayout fmList;
    private TextView fmStatus;
    private String currentPath = "/";

    private View ledPreviewDot;
    private TextView ledStatusText;
    private TextView[] ledPresetChips;
    private TextView svcOutput;
    private TextView svcStatus;

    private String targetHost = "192.168.31.1";
    private String sshLine = "ssh root@192.168.31.1";
    private boolean isJailbroken = false;
    private boolean isVerified = false;
    private boolean sshPromptOpen = false;
    private Rig.Sink sink;
    private final boolean[] busy = new boolean[1];

    private int dp(int v) {
        return Glass.dp(this, v);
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

    private TextView txt(String text, int sizeSp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sizeSp);
        tv.setTextColor(color);
        if (bold) {
            tv.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return tv;
    }

    private TextView sectionLabel(String text, int color) {
        TextView tv = txt(text, 10, color, true);
        tv.setLetterSpacing(0.11f);
        return tv;
    }

    private LinearLayout glassCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Glass.panel(this, Glass.GLASS_FILL, Glass.GLASS_BORDER, 22));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        return card;
    }

    private TextView glassBtn(String text, int fill, int border, int textColor, Runnable action) {
        TextView b = txt(text, 12, textColor, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(9), dp(14), dp(9));
        b.setBackground(Glass.pill(this, fill, border, 14));
        b.setClickable(true);
        b.setFocusable(true);
        Glass.attachPressScale(b);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private TextView glassChip(String text, int textColor, Runnable action) {
        TextView c = txt(text, 11, textColor, false);
        c.setSingleLine(true);
        c.setPadding(dp(12), dp(7), dp(12), dp(7));
        c.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 99));
        c.setClickable(true);
        c.setFocusable(true);
        Glass.attachPressScale(c);
        c.setOnClickListener(v -> action.run());
        return c;
    }

    private static String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ROOT, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ROOT, "%.1f MB", mb);
        double gb = mb / 1024.0;
        if (gb < 1024) return String.format(Locale.ROOT, "%.2f GB", gb);
        return String.format(Locale.ROOT, "%.2f TB", gb / 1024.0);
    }

    private static String formatRate(float kbps) {
        if (kbps < 1024f) return String.format(Locale.ROOT, "%.1f KB/s", kbps);
        return String.format(Locale.ROOT, "%.2f MB/s", kbps / 1024f);
    }

    private void pushHistory(List<Float> list, float value) {
        list.add(value);
        while (list.size() > historyWindow) {
            list.remove(0);
        }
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

    private boolean isNearBottom(ScrollView sv) {
        if (sv == null || sv.getChildCount() == 0) return true;
        View child = sv.getChildAt(0);
        return (child.getHeight() - sv.getHeight()) - sv.getScrollY() < dp(72);
    }

    private void smoothScrollToBottom(ScrollView sv, boolean isLog) {
        if (sv == null || sv.getChildCount() == 0) return;
        sv.post(() -> {
            View child = sv.getChildAt(0);
            int targetY = Math.max(0, child.getHeight() - sv.getHeight() + sv.getPaddingBottom());
            int curY = sv.getScrollY();
            if (targetY <= curY) return;
            ObjectAnimator prev = isLog ? logScrollAnim : sshScrollAnim;
            if (prev != null && prev.isRunning()) prev.cancel();
            ObjectAnimator anim = ObjectAnimator.ofInt(sv, "scrollY", curY, targetY);
            anim.setDuration(Math.min(320, Math.max(150, (targetY - curY) / 2)));
            anim.setInterpolator(new DecelerateInterpolator(2.0f));
            anim.start();
            if (isLog) logScrollAnim = anim; else sshScrollAnim = anim;
        });
    }

    private void logLine(String text) {
        runOnUiThread(() -> {
            if (log == null) return;
            boolean shouldScroll = isNearBottom(logScroll);
            String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
            log.append(stamp + " " + text + "\n");
            if (shouldScroll) smoothScrollToBottom(logScroll, true);
        });
    }

    private String hostFromUrl(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "192.168.31.1";
        String s = raw.trim();
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://" + s;
        try {
            String h = new URI(s).getHost();
            return (h != null && !h.isEmpty()) ? h : "192.168.31.1";
        } catch (Exception e) {
            return "192.168.31.1";
        }
    }

    private void updateStatusUi(String state, String detail, int accent) {
        runOnUiThread(() -> {
            if (homeStatusBadge != null) {
                homeStatusBadge.setText(state);
                homeStatusBadge.setTextColor(accent);
                homeStatusBadge.setBackground(Glass.statusPill(this, accent));
            }
            if (homeStatusDetail != null) homeStatusDetail.setText(detail);
            if (homeHostVal != null) homeHostVal.setText(targetHost);
            if (topStatusDot != null) {
                GradientDrawable dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(accent);
                topStatusDot.setBackground(dot);
            }
            if (homeSshBadge != null) {
                int sc = isVerified ? Glass.ACCENT_MINT : (isJailbroken ? Glass.ACCENT_AMBER : Glass.TEXT_MUTED);
                homeSshBadge.setText(isVerified ? "SSH ONLINE" : (isJailbroken ? "SSH OFFLINE" : "SSH LOCKED"));
                homeSshBadge.setTextColor(sc);
                homeSshBadge.setBackground(Glass.statusPill(this, sc));
            }
            if (sshHostLabel != null) sshHostLabel.setText("root@" + targetHost + ":22");
            sshLine = "ssh root@" + targetHost;
            if (sshText != null) sshText.setText(sshLine);
            if (sshQuickCard != null) sshQuickCard.setVisibility((isJailbroken || isVerified) ? View.VISIBLE : View.GONE);
        });
    }

    private boolean isSshAuthError(Throwable e) {
        if (e == null || e.getMessage() == null) return false;
        String m = e.getMessage().toLowerCase(Locale.ROOT);
        return m.contains("auth fail") || m.contains("userauth") || m.contains("authentication") || m.contains("password");
    }

    private void maybePromptSshPassword(Throwable e, Runnable onRetry) {
        if (!isSshAuthError(e) || sshPromptOpen) return;
        runOnUiThread(() -> {
            if (sshPromptOpen || isFinishing()) return;
            sshPromptOpen = true;
            final TextInputEditText pwIn = new TextInputEditText(this);
            pwIn.setHint("Root SSH password");
            pwIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            pwIn.setTextColor(Glass.TEXT_PRIMARY);
            pwIn.setHintTextColor(Glass.TEXT_MUTED);
            pwIn.setSingleLine(true);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setPadding(dp(20), dp(10), dp(20), 0);
            wrap.addView(pwIn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(this)
                    .setTitle("SSH password required")
                    .setMessage("Authentication failed for root@" + targetHost + ". Enter your SSH password to continue.")
                    .setView(wrap)
                    .setOnDismissListener(d -> sshPromptOpen = false)
                    .setPositiveButton("Connect", (d, w) -> {
                        String pw = pwIn.getText() == null ? "" : pwIn.getText().toString();
                        Lamp.sshPassword = pw;
                        prefs.edit().putString(KEY_SSH_PASS, pw).apply();
                        if (onRetry != null) onRetry.run();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void verifyJailbreak(boolean quiet) {
        String urlInput = urlField != null && urlField.getText() != null ? urlField.getText().toString().trim() : "";
        if (!urlInput.isEmpty()) targetHost = hostFromUrl(urlInput);
        final String host = targetHost;
        if (!quiet) {
            logLine("[chk] verifying SSH on " + host + ":22 …");
            updateStatusUi("VERIFYING", "Probing " + host + ":22", Glass.ACCENT_AMBER);
        }
        new Thread(() -> {
            if (!Rig.portOpen(host, 22)) {
                isVerified = false;
                updateStatusUi(isJailbroken ? "SAVED • OFFLINE" : "NOT JAILBROKEN",
                        isJailbroken ? "Port 22 closed on " + host : "No SSH listener on " + host + ":22",
                        isJailbroken ? Glass.ACCENT_AMBER : Glass.TEXT_MUTED);
                if (!quiet) logLine("[chk] port 22 closed on " + host);
                return;
            }
            try {
                String out = Lamp.ssh(host, "id -u; echo '::'; cat /tmp/sysinfo/model 2>/dev/null || uname -m").trim();
                String[] parts = out.split("::");
                String uid = parts.length > 0 ? parts[0].trim() : "";
                String model = parts.length > 1 ? parts[1].trim() : "JIDU Router";
                if ("0".equals(uid)) {
                    isJailbroken = true;
                    isVerified = true;
                    long now = System.currentTimeMillis();
                    prefs.edit().putBoolean(KEY_JAILBROKEN, true).putString(KEY_HOST, host).putLong(KEY_VERIFIED, now).apply();
                    String stamp = new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(now));
                    updateStatusUi("VERIFIED", "Root SSH confirmed at " + stamp, Glass.ACCENT_MINT);
                    runOnUiThread(() -> {
                        if (homeModelVal != null) {
                            String cleanModel = model.replace("Qualcomm Technologies, Inc. ", "").replace("Qualcomm Technologies ", "").trim();
                            homeModelVal.setText(cleanModel.isEmpty() ? "JIDU Router" : cleanModel);
                        }
                    });
                    logLine("[chk] root SSH verified (uid=0) • " + model);
                    checkBootSsh();
                    startStatsPolling();
                } else {
                    isVerified = false;
                    updateStatusUi("UNVERIFIED", "Unexpected id output: " + uid, Glass.ACCENT_AMBER);
                }
            } catch (Exception e) {
                isVerified = false;
                updateStatusUi("SSH AUTH", "Handshake failed: " + e.getMessage(), Glass.ACCENT_AMBER);
                logLine("[chk] SSH check failed :: " + e.getMessage());
                maybePromptSshPassword(e, () -> verifyJailbreak(false));
            }
        }).start();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        isJailbroken = prefs.getBoolean(KEY_JAILBROKEN, false);
        targetHost = prefs.getString(KEY_HOST, "192.168.31.1");
        Lamp.sshPassword = prefs.getString(KEY_SSH_PASS, "");
        sshLine = "ssh root@" + targetHost;
        sink = this::logLine;

        rootShell = new FrameLayout(this);
        rootShell.setBackground(Glass.ambientBackdrop());

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(18), dp(14), dp(14), dp(10));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        topStatusDot = new TextView(this);
        GradientDrawable initDot = new GradientDrawable();
        initDot.setShape(GradientDrawable.OVAL);
        initDot.setColor(Glass.TEXT_MUTED);
        topStatusDot.setBackground(initDot);
        titleRow.addView(topStatusDot, new LinearLayout.LayoutParams(dp(8), dp(8)));
        topTitle = txt(getString(R.string.app_name), 20, Glass.TEXT_PRIMARY, true);
        topTitle.setPadding(dp(8), 0, 0, 0);
        titleRow.addView(topTitle);
        titleCol.addView(titleRow);
        topSubtitle = txt(targetHost, 11, Glass.TEXT_SECONDARY, false);
        topSubtitle.setTypeface(Typeface.MONOSPACE);
        topSubtitle.setPadding(dp(16), dp(1), 0, 0);
        titleCol.addView(topSubtitle);
        header.addView(titleCol);

        ImageButton shotBtn = new ImageButton(this);
        shotBtn.setImageDrawable(svg("camera", "#F1F5FF", 18));
        shotBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        shotBtn.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 99));
        shotBtn.setOnClickListener(v -> captureShot(rootShell));
        Glass.attachPressScale(shotBtn);
        header.addView(shotBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));

        ImageButton updBtn = new ImageButton(this);
        updBtn.setImageDrawable(svg("download", "#F1F5FF", 18));
        updBtn.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        updBtn.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 99));
        updBtn.setOnClickListener(v -> checkForUpdates());
        Glass.attachPressScale(updBtn);
        LinearLayout.LayoutParams uParams = new LinearLayout.LayoutParams(dp(38), dp(38));
        uParams.setMargins(dp(8), 0, 0, 0);
        header.addView(updBtn, uParams);

        mainCol.addView(header);

        contentFrame = new FrameLayout(this);
        mainCol.addView(contentFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        rootShell.addView(mainCol, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tabViews[TAB_HOME] = buildHomeTab();
        tabViews[TAB_TERMINAL] = buildTerminalTab();
        tabViews[TAB_NETWORK] = buildNetworkTab();
        tabViews[TAB_FILES] = buildFilesTab();
        tabViews[TAB_SETTINGS] = buildSettingsTab();
        for (View v : tabViews) {
            contentFrame.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            v.setVisibility(View.GONE);
        }

        dockContainer = buildFloatingDock();
        FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockParams.gravity = Gravity.BOTTOM;
        dockParams.setMargins(dp(14), 0, dp(14), dp(14));
        rootShell.addView(dockContainer, dockParams);

        rootShell.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bot = insets.getSystemWindowInsetBottom();
            int left = insets.getSystemWindowInsetLeft();
            int right = insets.getSystemWindowInsetRight();
            header.setPadding(dp(18) + left, dp(12) + top, dp(14) + right, dp(8));
            FrameLayout.LayoutParams dpP = (FrameLayout.LayoutParams) dockContainer.getLayoutParams();
            dpP.setMargins(dp(14) + left, 0, dp(14) + right, dp(12) + bot);
            dockContainer.setLayoutParams(dpP);
            contentFrame.setPadding(left, 0, right, bot + dp(78));
            return insets;
        });

        switchTab(TAB_HOME);
        setContentView(rootShell);

        if (isJailbroken) {
            updateStatusUi("SAVED", "Verifying SSH on " + targetHost + ":22…", Glass.ACCENT_AMBER);
            logLine("[boot] remembered jailbreak on " + targetHost + ", verifying…");
            verifyJailbreak(false);
        } else {
            updateStatusUi("NOT JAILBROKEN", "Ready on " + targetHost, Glass.TEXT_MUTED);
            logLine("[boot] liquid glass console ready");
        }
    }

    private FrameLayout buildFloatingDock() {
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setBackground(Glass.panel(this, Glass.GLASS_DOCK_FILL, Glass.GLASS_BORDER_BRIGHT, 30));
        wrapper.setPadding(dp(6), dp(6), dp(6), dp(6));
        wrapper.setElevation(dp(12));

        dockLens = new View(this);
        dockLens.setBackground(Glass.panel(this, Color.argb(64, 122, 184, 255), Color.argb(140, 255, 255, 255), 24));
        wrapper.addView(dockLens, new FrameLayout.LayoutParams(dp(56), dp(46)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        String[] icons = {"zap", "terminal", "wifi", "package", "cpu"};
        for (int i = 0; i < TAB_COUNT; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(10), 0, dp(10));
            item.setClickable(true);
            item.setFocusable(true);

            ImageView iv = new ImageView(this);
            iv.setImageDrawable(svg(icons[i], "#A3B1CC", 24));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            item.addView(iv, new LinearLayout.LayoutParams(dp(26), dp(26)));

            item.setOnClickListener(v -> switchTab(idx));
            dockItems[i] = item;
            dockIcons[i] = iv;
            row.addView(item, new LinearLayout.LayoutParams(0, dp(46), 1f));
        }
        wrapper.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        wrapper.post(() -> moveDockLens(currentTab, false));
        return wrapper;
    }

    private void moveDockLens(int tab, boolean animate) {
        if (dockLens == null || dockItems[tab] == null || dockItems[tab].getWidth() <= 0) return;
        int targetW = dockItems[tab].getWidth();
        float targetX = dockItems[tab].getX();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dockLens.getLayoutParams();
        if (lp.width != targetW) {
            lp.width = targetW;
            dockLens.setLayoutParams(lp);
        }
        if (animate) {
            dockLens.animate().translationX(targetX).setDuration(240).setInterpolator(new DecelerateInterpolator(2.2f)).start();
        } else {
            dockLens.setTranslationX(targetX);
        }
    }

    private void switchTab(int tab) {
        currentTab = tab;
        String[] titles = {getString(R.string.app_name), "Terminal", "Network", "Files", "Settings"};
        String[] icons = {"zap", "terminal", "wifi", "package", "cpu"};
        if (topTitle != null) topTitle.setText(titles[tab]);
        if (topSubtitle != null) topSubtitle.setText(tab == TAB_HOME ? targetHost : "root@" + targetHost + ":22");

        for (int i = 0; i < TAB_COUNT; i++) {
            boolean active = i == tab;
            if (tabViews[i] != null) {
                if (active) {
                    tabViews[i].setVisibility(View.VISIBLE);
                    tabViews[i].setAlpha(0f);
                    tabViews[i].setTranslationY(dp(8));
                    tabViews[i].animate().alpha(1f).translationY(0f).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
                } else {
                    tabViews[i].setVisibility(View.GONE);
                }
            }
            if (dockIcons[i] != null) {
                dockIcons[i].setImageDrawable(svg(icons[i], active ? "#F1F5FF" : "#7E8FAE", 24));
                dockIcons[i].animate().scaleX(active ? 1.08f : 0.94f).scaleY(active ? 1.08f : 0.94f).alpha(active ? 1f : 0.72f).setDuration(180).start();
            }
        }
        moveDockLens(tab, true);
        if (tab == TAB_HOME && (isJailbroken || isVerified)) startStatsPolling();
        else stopStatsPolling();

        if (tab == TAB_FILES && fmList != null && fmList.getChildCount() == 0 && (isJailbroken || isVerified)) {
            loadDirectory(currentPath);
        }
        if (tab == TAB_NETWORK && devicesContainer != null && devicesContainer.getChildCount() == 0 && (isJailbroken || isVerified)) {
            loadConnectedDevices();
        }
    }

    private View buildHomeTab() {
        ScrollView outer = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(24));
        outer.addView(root);

        LinearLayout hero = glassCard();
        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        homeStatusBadge = txt("NOT JAILBROKEN", 10, Glass.TEXT_MUTED, true);
        homeStatusBadge.setLetterSpacing(0.08f);
        homeStatusBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        homeStatusBadge.setBackground(Glass.statusPill(this, Glass.TEXT_MUTED));
        heroTop.addView(homeStatusBadge);

        homeSshBadge = txt("SSH LOCKED", 10, Glass.TEXT_MUTED, true);
        homeSshBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        homeSshBadge.setBackground(Glass.statusPill(this, Glass.TEXT_MUTED));
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbp.setMargins(dp(6), 0, 0, 0);
        heroTop.addView(homeSshBadge, sbp);

        heroTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        heroTop.addView(glassBtn("Verify", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER_BRIGHT, Glass.TEXT_PRIMARY, () -> verifyJailbreak(false)));
        hero.addView(heroTop);

        homeStatusDetail = txt("Connect to your router LAN to begin", 12, Glass.TEXT_SECONDARY, false);
        homeStatusDetail.setPadding(0, dp(8), 0, dp(10));
        hero.addView(homeStatusDetail);

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout ipBox = miniMeta("ROUTER IP", targetHost);
        homeHostVal = (TextView) ipBox.getChildAt(1);
        metaRow.addView(ipBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout modelBox = miniMeta("MODEL", "JIDU 6j01/6j11");
        homeModelVal = (TextView) modelBox.getChildAt(1);
        LinearLayout.LayoutParams mbp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mbp.setMargins(dp(8), 0, 0, 0);
        metaRow.addView(modelBox, mbp);
        hero.addView(metaRow);

        bootSshBtn = glassBtn("Boot SSH: Checking…", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, Glass.TEXT_SECONDARY, this::toggleBootSsh);
        LinearLayout.LayoutParams bsp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bsp.setMargins(0, dp(10), 0, 0);
        hero.addView(bootSshBtn, bsp);
        root.addView(hero);

        HorizontalScrollView qScroll = new HorizontalScrollView(this);
        qScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        qRow.addView(glassChipIcon("lightbulb", "LED", "#7AB8FF", Glass.TEXT_PRIMARY, () -> switchTab(TAB_SETTINGS)));
        qRow.addView(spaceX(6));
        qRow.addView(glassChipIcon("wifi", "Devices", "#6EE7B7", Glass.TEXT_PRIMARY, () -> switchTab(TAB_NETWORK)));
        qRow.addView(spaceX(6));
        qRow.addView(glassChipIcon("shield-check", "Firewall", "#F87171", Glass.TEXT_PRIMARY, () -> switchTab(TAB_NETWORK)));
        qRow.addView(spaceX(6));
        qRow.addView(glassChipIcon("terminal", "Shell", "#A78BFA", Glass.TEXT_PRIMARY, () -> switchTab(TAB_TERMINAL)));
        qRow.addView(spaceX(6));
        qRow.addView(glassChipIcon("package", "Files", "#FCD34D", Glass.TEXT_PRIMARY, () -> switchTab(TAB_FILES)));
        qScroll.addView(qRow);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qp.setMargins(0, dp(10), 0, dp(10));
        root.addView(qScroll, qp);

        LinearLayout statsHeader = new LinearLayout(this);
        statsHeader.setOrientation(LinearLayout.HORIZONTAL);
        statsHeader.setGravity(Gravity.CENTER_VERTICAL);
        statsHeader.setPadding(dp(2), dp(2), dp(2), dp(6));
        statsHeader.addView(sectionLabel("LIVE ANALYTICS", Glass.ACCENT_ICE), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statsLiveLabel = txt("Idle", 10, Glass.TEXT_MUTED, false);
        statsHeader.addView(statsLiveLabel);
        root.addView(statsHeader);

        LinearLayout rangeRow = new LinearLayout(this);
        rangeRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] windows = {12, 24, 48};
        String[] rangeNames = {"30s", "1m", "2m"};
        for (int i = 0; i < 3; i++) {
            final int w = windows[i];
            TextView rChip = glassChip(rangeNames[i], Glass.TEXT_SECONDARY, () -> {
                historyWindow = w;
                statsLiveLabel.setText("Window: " + rangeNames[w == 12 ? 0 : (w == 24 ? 1 : 2)]);
            });
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.setMargins(0, 0, dp(6), dp(8));
            rangeRow.addView(rChip, rp);
        }
        root.addView(rangeRow);

        LinearLayout gRow1 = new LinearLayout(this);
        gRow1.setOrientation(LinearLayout.HORIZONTAL);
        cpuGraph = new Glass.BarGraphView(this);
        cpuGraph.configure(Glass.ACCENT_ICE, 100f, "%", false);
        cpuReadout = txt("—", 13, Glass.TEXT_PRIMARY, true);
        gRow1.addView(graphCard("CPU USAGE", cpuReadout, cpuGraph), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ramGraph = new Glass.BarGraphView(this);
        ramGraph.configure(Glass.ACCENT_MINT, 100f, "%", false);
        ramReadout = txt("—", 13, Glass.TEXT_PRIMARY, true);
        LinearLayout.LayoutParams g2p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        g2p.setMargins(dp(8), 0, 0, 0);
        gRow1.addView(graphCard("RAM USAGE", ramReadout, ramGraph), g2p);
        root.addView(gRow1);

        LinearLayout gRow2 = new LinearLayout(this);
        gRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gr2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gr2p.setMargins(0, dp(8), 0, 0);
        dlGraph = new Glass.BarGraphView(this);
        dlGraph.configure(Glass.ACCENT_VIOLET, 100f, "KB/s", true);
        dlReadout = txt("—", 13, Glass.TEXT_PRIMARY, true);
        gRow2.addView(graphCard("DOWNLOAD", dlReadout, dlGraph), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ulGraph = new Glass.BarGraphView(this);
        ulGraph.configure(Glass.ACCENT_AMBER, 100f, "KB/s", true);
        ulReadout = txt("—", 13, Glass.TEXT_PRIMARY, true);
        LinearLayout.LayoutParams g4p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        g4p.setMargins(dp(8), 0, 0, 0);
        gRow2.addView(graphCard("UPLOAD", ulReadout, ulGraph), g4p);
        root.addView(gRow2, gr2p);

        LinearLayout sysCard = glassCard();
        LinearLayout.LayoutParams sycp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sycp.setMargins(0, dp(8), 0, 0);
        statsUptimeVal = txt("—", 14, Glass.TEXT_PRIMARY, true);
        statsLoadVal = txt("—", 14, Glass.TEXT_PRIMARY, true);
        statsDiskVal = txt("—", 12, Glass.TEXT_SECONDARY, true);
        statsUptimeVal.setTypeface(Typeface.MONOSPACE);
        statsLoadVal.setTypeface(Typeface.MONOSPACE);
        statsDiskVal.setTypeface(Typeface.MONOSPACE);
        statsMemBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        statsMemBar.setMax(100);
        statsMemBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Glass.ACCENT_MINT));
        statsDiskBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        statsDiskBar.setMax(100);
        statsDiskBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Glass.ACCENT_AMBER));

        LinearLayout metricRow = new LinearLayout(this);
        metricRow.setOrientation(LinearLayout.HORIZONTAL);
        metricRow.addView(visualStatTile("radio", "#7AB8FF", "UPTIME", statsUptimeVal), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams ltp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ltp.setMargins(dp(8), 0, 0, 0);
        metricRow.addView(visualStatTile("cpu", "#6EE7B7", "LOAD", statsLoadVal), ltp);
        sysCard.addView(metricRow);

        LinearLayout ramRow = new LinearLayout(this);
        ramRow.setOrientation(LinearLayout.HORIZONTAL);
        ramRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rrp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rrp.setMargins(0, dp(10), 0, dp(4));
        ImageView rIv = new ImageView(this);
        rIv.setImageDrawable(svg("zap", "#6EE7B7", 14));
        ramRow.addView(rIv, new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView rCap = sectionLabel("RAM", Glass.TEXT_MUTED);
        rCap.setPadding(dp(6), 0, 0, 0);
        ramRow.addView(rCap);
        sysCard.addView(ramRow, rrp);
        sysCard.addView(statsMemBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));

        LinearLayout dskRow = new LinearLayout(this);
        dskRow.setOrientation(LinearLayout.HORIZONTAL);
        dskRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dkp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dkp.setMargins(0, dp(10), 0, dp(4));
        ImageView dIv = new ImageView(this);
        dIv.setImageDrawable(svg("package", "#FCD34D", 14));
        dskRow.addView(dIv, new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView dCap = sectionLabel("STORAGE", Glass.TEXT_MUTED);
        dCap.setPadding(dp(6), 0, 0, 0);
        dskRow.addView(dCap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dskRow.addView(statsDiskVal);
        sysCard.addView(dskRow, dkp);
        sysCard.addView(statsDiskBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        root.addView(sysCard, sycp);

        LinearLayout jbCard = glassCard();
        LinearLayout.LayoutParams jbcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        jbcp.setMargins(0, dp(10), 0, 0);
        jbCard.addView(sectionLabel("UNLOCK & CONSOLE", Glass.ACCENT_CORAL));

        urlField = styledInput("Admin URL (https://192.168.31.1)", prefs.getString(KEY_URL, getString(R.string.default_url)), false);
        LinearLayout.LayoutParams ufp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ufp.setMargins(0, dp(8), 0, 0);
        jbCard.addView(urlField, ufp);

        passField = styledInput("Admin password", getString(R.string.default_password), true);
        LinearLayout.LayoutParams pfp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pfp.setMargins(0, dp(8), 0, 0);
        jbCard.addView(passField, pfp);

        startBtn = glassBtn("Start Jailbreak", Color.argb(180, 217, 56, 41), Color.argb(160, 255, 138, 128), Color.WHITE, this::beginJob);
        startBtn.setTextSize(14);
        LinearLayout.LayoutParams sbtnP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        sbtnP.setMargins(0, dp(10), 0, 0);
        jbCard.addView(startBtn, sbtnP);

        jbProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        jbProgress.setIndeterminate(true);
        jbProgress.setVisibility(View.GONE);
        jbCard.addView(jbProgress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));

        logScroll = new ScrollView(this);
        logScroll.setBackground(Glass.pill(this, Glass.GLASS_TERM_FILL, Glass.GLASS_BORDER, 14));
        makeInnerScrollable(logScroll);
        log = new TextView(this);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(10);
        log.setTextColor(Glass.ACCENT_MINT);
        log.setPadding(dp(10), dp(8), dp(10), dp(8));
        logScroll.addView(log, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lsc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(165));
        lsc.setMargins(0, dp(10), 0, 0);
        jbCard.addView(logScroll, lsc);

        sshQuickCard = new LinearLayout(this);
        sshQuickCard.setOrientation(LinearLayout.HORIZONTAL);
        sshQuickCard.setGravity(Gravity.CENTER_VERTICAL);
        sshQuickCard.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 14));
        sshQuickCard.setPadding(dp(12), dp(8), dp(8), dp(8));
        sshText = txt(sshLine, 12, Glass.TEXT_PRIMARY, false);
        sshText.setTypeface(Typeface.MONOSPACE);
        sshQuickCard.addView(sshText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageButton copy = new ImageButton(this);
        copy.setImageDrawable(svg("copy", "#F1F5FF", 18));
        copy.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        copy.setBackground(Glass.pill(this, Glass.GLASS_FILL_STRONG, Glass.GLASS_BORDER, 10));
        copy.setPadding(0, 0, 0, 0);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ssh", sshLine));
                logLine("[ui] ssh command copied");
            }
        });
        sshQuickCard.addView(copy, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout.LayoutParams sqp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sqp.setMargins(0, dp(10), 0, 0);
        sshQuickCard.setVisibility(View.GONE);
        jbCard.addView(sshQuickCard, sqp);

        root.addView(jbCard, jbcp);
        return outer;
    }

    private TextView glassChipIcon(String iconName, String text, String iconHex, int textColor, Runnable action) {
        TextView c = txt(text, 11, textColor, true);
        c.setSingleLine(true);
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setCompoundDrawablesWithIntrinsicBounds(svg(iconName, iconHex, 14), null, null, null);
        c.setCompoundDrawablePadding(dp(6));
        c.setPadding(dp(11), dp(7), dp(12), dp(7));
        c.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 99));
        c.setClickable(true);
        c.setFocusable(true);
        Glass.attachPressScale(c);
        c.setOnClickListener(v -> action.run());
        return c;
    }

    private LinearLayout visualStatTile(String iconName, String iconHex, String caption, TextView valueView) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 16));
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(svg(iconName, iconHex, 14));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        top.addView(iv, new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView cap = sectionLabel(caption, Glass.TEXT_MUTED);
        cap.setPadding(dp(6), 0, 0, 0);
        top.addView(cap);
        box.addView(top);
        valueView.setPadding(0, dp(4), 0, 0);
        box.addView(valueView);
        return box;
    }

    private LinearLayout miniMeta(String label, String value) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 14));
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        box.addView(sectionLabel(label, Glass.TEXT_MUTED));
        TextView tv = txt(value, 12, Glass.TEXT_PRIMARY, true);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setSingleLine(true);
        tv.setPadding(0, dp(2), 0, 0);
        box.addView(tv);
        return box;
    }

    private LinearLayout graphCard(String title, TextView readout, Glass.BarGraphView graph) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Glass.panel(this, Glass.GLASS_FILL, Glass.GLASS_BORDER, 18));
        c.setPadding(dp(12), dp(10), dp(12), dp(8));
        c.addView(sectionLabel(title, Glass.TEXT_SECONDARY));
        readout.setPadding(0, dp(2), 0, dp(4));
        c.addView(readout);
        graph.setOnInspectListener((idx, val, fmt) -> readout.setText(fmt));
        c.addView(graph, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(88)));
        return c;
    }

    private View spaceX(int dpVal) {
        return new View(this) {{ setLayoutParams(new LinearLayout.LayoutParams(dp(dpVal), 1)); }};
    }

    private TextInputEditText styledInput(String hint, String value, boolean isPassword) {
        TextInputEditText et = new TextInputEditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextColor(Glass.TEXT_PRIMARY);
        et.setHintTextColor(Glass.TEXT_MUTED);
        et.setTextSize(13);
        et.setTypeface(Typeface.MONOSPACE);
        et.setSingleLine(true);
        et.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 14));
        et.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (isPassword) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        return et;
    }

    private void checkBootSsh() {
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, "[ -e /etc/rc.d/S99idu-ssh ] && echo ON || echo OFF").trim();
                bootSshEnabled = "ON".equals(out);
                updateBootSshUi();
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (bootSshBtn != null) bootSshBtn.setText("Boot SSH: Unavailable");
                });
            }
        }).start();
    }

    private void updateBootSshUi() {
        runOnUiThread(() -> {
            if (bootSshBtn == null) return;
            int col = bootSshEnabled ? Glass.ACCENT_MINT : Glass.TEXT_SECONDARY;
            bootSshBtn.setText(bootSshEnabled ? "SSH Auto-Start on Boot: ON" : "SSH Auto-Start on Boot: OFF");
            bootSshBtn.setTextColor(col);
            bootSshBtn.setBackground(Glass.statusPill(this, bootSshEnabled ? Glass.ACCENT_MINT : Glass.TEXT_MUTED));
        });
    }

    private void toggleBootSsh() {
        final boolean enable = !bootSshEnabled;
        if (bootSshBtn != null) bootSshBtn.setText(enable ? "Enabling Boot SSH…" : "Disabling Boot SSH…");
        String cmd = enable
                ? "if [ ! -x /etc/init.d/idu-ssh ]; then cat > /etc/init.d/idu-ssh <<'INIT'\n#!/bin/sh /etc/rc.common\nSTART=99\nSTOP=01\nstart() { dropbear -R -p 0.0.0.0:22 >/dev/null 2>&1; return 0; }\nstop()  { killall dropbear >/dev/null 2>&1; return 0; }\nreload() { start; }\nINIT\nchmod +x /etc/init.d/idu-ssh; fi; ln -sf ../init.d/idu-ssh /etc/rc.d/S99idu-ssh; ln -sf ../init.d/idu-ssh /etc/rc.d/K01idu-ssh; echo ON"
                : "rm -f /etc/rc.d/S99idu-ssh /etc/rc.d/K01idu-ssh; echo OFF";
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, cmd).trim();
                bootSshEnabled = out.endsWith("ON");
                updateBootSshUi();
                logLine("[boot-ssh] " + (bootSshEnabled ? "enabled" : "disabled"));
            } catch (Exception e) {
                logLine("[boot-ssh] failed :: " + e.getMessage());
                maybePromptSshPassword(e, this::toggleBootSsh);
            }
        }).start();
    }

    private void startStatsPolling() {
        if (statsPolling) return;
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
        if (currentTab == TAB_HOME && (isJailbroken || isVerified)) startStatsPolling();
    }

    private void animateBar(ProgressBar bar, int from, int to) {
        if (bar == null) return;
        ObjectAnimator anim = ObjectAnimator.ofInt(bar, "progress", from, to);
        anim.setDuration(400);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.start();
    }

    private void refreshLiveAnalytics() {
        final String host = targetHost;
        new Thread(() -> {
            try {
                String cmd = "echo '@@CPU@@'; head -n 1 /proc/stat; "
                        + "echo '@@MEM@@'; grep -E '^(MemTotal|MemAvailable|MemFree|Buffers|Cached):' /proc/meminfo; "
                        + "echo '@@NET@@'; cat /proc/net/dev; "
                        + "echo '@@UP@@'; uptime; "
                        + "echo '@@LOAD@@'; cat /proc/loadavg; "
                        + "echo '@@DISK@@'; df -h / | tail -n 1";
                String out = Lamp.ssh(host, cmd);
                long nowMs = System.currentTimeMillis();
                runOnUiThread(() -> {
                    String[] sections = out.split("@@");
                    for (int i = 0; i < sections.length - 1; i++) {
                        String key = sections[i].trim();
                        String val = sections[i + 1].trim();
                        if ("CPU".equals(key)) {
                            String[] p = val.split("\\s+");
                            if (p.length >= 5) {
                                try {
                                    long user = Long.parseLong(p[1]);
                                    long nice = Long.parseLong(p[2]);
                                    long sys = Long.parseLong(p[3]);
                                    long idle = Long.parseLong(p[4]);
                                    long iowait = p.length > 5 ? Long.parseLong(p[5]) : 0;
                                    long total = user + nice + sys + idle + iowait;
                                    if (prevCpuTotal > 0 && total > prevCpuTotal) {
                                        float pct = Math.max(0f, Math.min(100f, ((total - prevCpuTotal) - (idle - prevCpuIdle)) * 100f / (total - prevCpuTotal)));
                                        pushHistory(cpuHistory, pct);
                                        cpuGraph.setData(cpuHistory);
                                        cpuReadout.setText(String.format(Locale.ROOT, "%.1f%%", pct));
                                    }
                                    prevCpuTotal = total;
                                    prevCpuIdle = idle;
                                } catch (NumberFormatException ignored) {}
                            }
                        } else if ("MEM".equals(key)) {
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
                                    } catch (NumberFormatException ignored) {}
                                }
                            }
                            if (totalKb > 0) {
                                long effFree = availKb > 0 ? availKb : (freeKb + bufKb + cacheKb);
                                long usedBytes = Math.max(0, (totalKb - effFree) * 1024L);
                                long totalBytes = totalKb * 1024L;
                                int pct = (int) ((usedBytes * 100L) / totalBytes);
                                pushHistory(ramHistory, (float) pct);
                                ramGraph.setData(ramHistory);
                                animateBar(statsMemBar, lastMemPct, pct);
                                ValueAnimator va = ValueAnimator.ofFloat(0f, 1f);
                                va.setDuration(380);
                                final long fromU = lastMemUsedBytes;
                                final int fromP = lastMemPct;
                                va.addUpdateListener(a -> {
                                    float f = (float) a.getAnimatedValue();
                                    long u = (long) (fromU + (usedBytes - fromU) * f);
                                    int pp = (int) (fromP + (pct - fromP) * f);
                                    ramReadout.setText(formatBytes(u) + " (" + pp + "%)");
                                });
                                va.start();
                                lastMemUsedBytes = usedBytes;
                                lastMemPct = pct;
                            }
                        } else if ("NET".equals(key)) {
                            long rx = 0, tx = 0;
                            for (String ln : val.split("\n")) {
                                if (!ln.contains(":") || ln.trim().startsWith("lo:")) continue;
                                String[] after = ln.split(":", 2);
                                String[] cols = after[1].trim().split("\\s+");
                                if (cols.length >= 9) {
                                    try {
                                        rx += Long.parseLong(cols[0]);
                                        tx += Long.parseLong(cols[8]);
                                    } catch (NumberFormatException ignored) {}
                                }
                            }
                            if (prevNetTimeMs > 0 && nowMs > prevNetTimeMs) {
                                float secs = (nowMs - prevNetTimeMs) / 1000f;
                                float dlKbps = Math.max(0f, (rx - prevRxBytes) / 1024f / secs);
                                float ulKbps = Math.max(0f, (tx - prevTxBytes) / 1024f / secs);
                                pushHistory(dlHistory, dlKbps);
                                pushHistory(ulHistory, ulKbps);
                                dlGraph.setData(dlHistory);
                                ulGraph.setData(ulHistory);
                                dlReadout.setText(formatRate(dlKbps));
                                ulReadout.setText(formatRate(ulKbps));
                            }
                            prevRxBytes = rx;
                            prevTxBytes = tx;
                            prevNetTimeMs = nowMs;
                        } else if ("UP".equals(key)) {
                            String up = val.trim();
                            int idx = up.indexOf("up ");
                            if (idx >= 0) {
                                String after = up.substring(idx + 3);
                                int comma = after.indexOf(',');
                                statsUptimeVal.setText(comma > 0 ? after.substring(0, comma).trim() : after.trim());
                            } else {
                                statsUptimeVal.setText(up);
                            }
                        } else if ("LOAD".equals(key)) {
                            String[] lp = val.trim().split("\\s+");
                            statsLoadVal.setText(lp.length > 0 ? lp[0] : val.trim());
                        } else if ("DISK".equals(key)) {
                            String[] parts = val.trim().split("\\s+");
                            if (parts.length >= 5) {
                                statsDiskVal.setText(parts[2] + " / " + parts[1] + " (" + parts[4] + ")");
                            } else {
                                statsDiskVal.setText(val.trim());
                            }
                            for (String p : parts) {
                                if (p.endsWith("%")) {
                                    try {
                                        int dp = Integer.parseInt(p.replace("%", ""));
                                        animateBar(statsDiskBar, lastDiskPct, dp);
                                        lastDiskPct = dp;
                                    } catch (NumberFormatException ignored) {}
                                }
                            }
                        }
                    }
                    String stamp = new SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(new Date());
                    statsLiveLabel.setText("Live • " + stamp);
                });
            } catch (Exception e) {
                runOnUiThread(() -> statsLiveLabel.setText("Offline"));
                maybePromptSshPassword(e, this::refreshLiveAnalytics);
            }
        }).start();
    }

    private View buildTerminalTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(14));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        sshHostLabel = txt("root@" + targetHost + ":22", 12, Glass.ACCENT_MINT, true);
        sshHostLabel.setTypeface(Typeface.MONOSPACE);
        topBar.addView(sshHostLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sshExecState = txt("Ready", 11, Glass.TEXT_MUTED, false);
        sshExecState.setPadding(0, 0, dp(10), 0);
        topBar.addView(sshExecState);
        topBar.addView(glassChip("Clear", Glass.TEXT_SECONDARY, () -> sshOutput.setText("")));
        root.addView(topBar);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout qRow = new LinearLayout(this);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] cmds = {"uname -a", "uptime", "free -m", "df -h", "ps", "ls /etc", "logread | tail -n 30"};
        for (String c : cmds) {
            qRow.addView(glassChip(c, Glass.TEXT_PRIMARY, () -> runSshCommand(c)));
            qRow.addView(spaceX(6));
        }
        hsv.addView(qRow);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qp.setMargins(0, dp(8), 0, dp(8));
        root.addView(hsv, qp);

        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setBackground(Glass.panel(this, Glass.GLASS_TERM_FILL, Glass.GLASS_BORDER, 18));
        frame.setPadding(dp(2), dp(2), dp(2), dp(2));
        sshScroll = new ScrollView(this);
        sshScroll.setSmoothScrollingEnabled(true);
        HorizontalScrollView sshHScroll = new HorizontalScrollView(this);
        sshHScroll.setFillViewport(true);
        sshOutput = new TextView(this);
        sshOutput.setTypeface(Typeface.MONOSPACE);
        sshOutput.setTextSize(10.5f);
        sshOutput.setTextColor(Glass.TEXT_PRIMARY);
        sshOutput.setLineSpacing(dp(2), 1f);
        sshOutput.setPadding(dp(12), dp(12), dp(12), dp(12));
        sshOutput.setText("SSH session ready.\n");
        sshHScroll.addView(sshOutput);
        sshScroll.addView(sshHScroll);
        frame.addView(sshScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams irp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        irp.setMargins(0, dp(10), 0, 0);
        sshCmdField = styledInput("Enter command…", "", false);
        sshCmdField.setImeOptions(EditorInfo.IME_ACTION_SEND);
        sshCmdField.setOnEditorActionListener((v, actionId, event) -> {
            String cmd = sshCmdField.getText() == null ? "" : sshCmdField.getText().toString().trim();
            if (!cmd.isEmpty()) { runSshCommand(cmd); sshCmdField.setText(""); }
            return true;
        });
        inputRow.addView(sshCmdField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView runBtn = glassBtn("Run", Color.argb(170, 122, 184, 255), Glass.GLASS_BORDER_BRIGHT, Color.parseColor("#071022"), () -> {
            String cmd = sshCmdField.getText() == null ? "" : sshCmdField.getText().toString().trim();
            if (!cmd.isEmpty()) { runSshCommand(cmd); sshCmdField.setText(""); }
        });
        LinearLayout.LayoutParams rbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
        rbp.setMargins(dp(8), 0, 0, 0);
        inputRow.addView(runBtn, rbp);
        root.addView(inputRow, irp);
        return root;
    }

    private void appendColored(TextView tv, String text, int color) {
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        sb.setSpan(new ForegroundColorSpan(color), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tv.append(sb);
    }

    private void runSshCommand(String cmd) {
        final String host = targetHost;
        sshExecState.setText("Running…");
        appendColored(sshOutput, "\n$ " + cmd + "\n", Glass.ACCENT_ICE);
        smoothScrollToBottom(sshScroll, false);
        new Thread(() -> {
            try {
                String res = Lamp.ssh(host, cmd);
                runOnUiThread(() -> {
                    if (res.isEmpty()) {
                        appendColored(sshOutput, "(ok — no output)\n", Glass.TEXT_MUTED);
                    } else {
                        String lower = res.toLowerCase(Locale.ROOT);
                        int col = (lower.contains("error") || lower.contains("failed") || lower.contains("not found"))
                                ? Glass.ACCENT_CORAL
                                : (lower.contains("warn") ? Glass.ACCENT_AMBER : Glass.ACCENT_MINT);
                        appendColored(sshOutput, res.endsWith("\n") ? res : res + "\n", col);
                    }
                    sshExecState.setText("Done");
                    smoothScrollToBottom(sshScroll, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    appendColored(sshOutput, "[err] " + e.getMessage() + "\n", Glass.ACCENT_CORAL);
                    sshExecState.setText("Error");
                    smoothScrollToBottom(sshScroll, false);
                });
                maybePromptSshPassword(e, () -> runSshCommand(cmd));
            }
        }).start();
    }

    private View buildNetworkTab() {
        ScrollView outer = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(24));
        outer.addView(root);

        netStatus = txt("Manage devices, firewall, redirects, and diagnostics", 12, Glass.TEXT_SECONDARY, false);
        netStatus.setPadding(dp(2), 0, dp(2), dp(8));
        root.addView(netStatus);

        LinearLayout devCard = glassCard();
        LinearLayout devHdr = new LinearLayout(this);
        devHdr.setOrientation(LinearLayout.HORIZONTAL);
        devHdr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout devT = new LinearLayout(this);
        devT.setOrientation(LinearLayout.VERTICAL);
        devT.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        devT.addView(sectionLabel("CONNECTED DEVICES", Glass.ACCENT_ICE));
        devicesSummary = txt("Tap Refresh to scan", 11, Glass.TEXT_MUTED, false);
        devT.addView(devicesSummary);
        devHdr.addView(devT);
        devHdr.addView(glassBtn("Refresh", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, Glass.TEXT_PRIMARY, this::loadConnectedDevices));
        devCard.addView(devHdr);
        devicesContainer = new LinearLayout(this);
        devicesContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams dcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dcp.setMargins(0, dp(10), 0, 0);
        devCard.addView(devicesContainer, dcp);
        root.addView(devCard);

        LinearLayout fwCard = glassCard();
        LinearLayout.LayoutParams fwcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fwcp.setMargins(0, dp(10), 0, 0);
        LinearLayout fwHdr = new LinearLayout(this);
        fwHdr.setOrientation(LinearLayout.HORIZONTAL);
        fwHdr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout fwT = new LinearLayout(this);
        fwT.setOrientation(LinearLayout.VERTICAL);
        fwT.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fwT.addView(sectionLabel("FIREWALL & PORT FORWARDS", Glass.ACCENT_CORAL));
        fwSummary = txt("Tap Load to view rules", 11, Glass.TEXT_MUTED, false);
        fwT.addView(fwSummary);
        fwHdr.addView(fwT);
        fwHdr.addView(glassBtn("Load", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, Glass.TEXT_PRIMARY, this::loadFirewallRules));
        fwCard.addView(fwHdr);
        LinearLayout fwRow = new LinearLayout(this);
        fwRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fwrp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fwrp.setMargins(0, dp(8), 0, 0);
        fwRow.addView(glassChip("+ Block IP/Port", Glass.TEXT_PRIMARY, this::promptAddBlockRule));
        fwRow.addView(spaceX(6));
        fwRow.addView(glassChip("+ Port Forward", Glass.TEXT_PRIMARY, this::promptAddPortForward));
        fwRow.addView(spaceX(6));
        fwRow.addView(glassChip("Reload", Glass.ACCENT_AMBER, () -> runNetTool("Reload Firewall", "/etc/init.d/firewall reload 2>&1 && echo 'Firewall reloaded'")));
        fwCard.addView(fwRow, fwrp);
        fwContainer = new LinearLayout(this);
        fwContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams fconP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fconP.setMargins(0, dp(8), 0, 0);
        fwCard.addView(fwContainer, fconP);
        root.addView(fwCard, fwcp);

        LinearLayout rCard = glassCard();
        LinearLayout.LayoutParams rcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcp.setMargins(0, dp(10), 0, 0);
        LinearLayout rHdr = new LinearLayout(this);
        rHdr.setOrientation(LinearLayout.HORIZONTAL);
        rHdr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout rT = new LinearLayout(this);
        rT.setOrientation(LinearLayout.VERTICAL);
        rT.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rT.addView(sectionLabel("TRAFFIC REDIRECT", Glass.ACCENT_VIOLET));
        redirSummary = txt("Redirect HTTP/DNS/HTTPS/TCP/UDP", 11, Glass.TEXT_MUTED, false);
        rT.addView(redirSummary);
        rHdr.addView(rT);
        rHdr.addView(glassBtn("Load", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, Glass.TEXT_PRIMARY, this::loadRedirectRules));
        rCard.addView(rHdr);
        TextView note = txt("HTTPS (443) triggers a TLS cert warning unless the destination serves a trusted certificate.", 10, Glass.ACCENT_AMBER, false);
        note.setPadding(0, dp(6), 0, dp(8));
        rCard.addView(note);
        rCard.addView(glassBtn("+ Add Redirect Rule", Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER_BRIGHT, Glass.TEXT_PRIMARY, this::promptAddRedirectRule));
        redirContainer = new LinearLayout(this);
        redirContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rconP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rconP.setMargins(0, dp(8), 0, 0);
        rCard.addView(redirContainer, rconP);
        root.addView(rCard, rcp);

        LinearLayout diagCard = glassCard();
        LinearLayout.LayoutParams diagP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        diagP.setMargins(0, dp(10), 0, 0);
        diagCard.addView(sectionLabel("DIAGNOSTICS", Glass.ACCENT_MINT));
        netHostField = styledInput("Host or IP (1.1.1.1)", "1.1.1.1", false);
        LinearLayout.LayoutParams nhp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nhp.setMargins(0, dp(8), 0, 0);
        diagCard.addView(netHostField, nhp);
        LinearLayout dRow = new LinearLayout(this);
        dRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams drp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drp.setMargins(0, dp(8), 0, 0);
        dRow.addView(glassChip("Ping", Glass.TEXT_PRIMARY, () -> { String h = safeNetHost(); runNetTool("Ping " + h, "ping -c 4 '" + h + "' 2>&1"); }));
        dRow.addView(spaceX(6));
        dRow.addView(glassChip("Traceroute", Glass.TEXT_PRIMARY, () -> { String h = safeNetHost(); runNetTool("Trace " + h, "traceroute -m 12 '" + h + "' 2>&1"); }));
        dRow.addView(spaceX(6));
        dRow.addView(glassChip("DNS", Glass.TEXT_PRIMARY, () -> { String h = safeNetHost(); runNetTool("DNS " + h, "nslookup '" + h + "' 2>&1"); }));
        dRow.addView(spaceX(6));
        dRow.addView(glassChip("Open Ports", Glass.TEXT_PRIMARY, () -> runNetTool("Open Ports", "netstat -lntu 2>/dev/null || ss -lntu 2>/dev/null")));
        diagCard.addView(dRow, drp);

        ScrollView netScroll = new ScrollView(this);
        netScroll.setBackground(Glass.pill(this, Glass.GLASS_TERM_FILL, Glass.GLASS_BORDER, 14));
        makeInnerScrollable(netScroll);
        netOutput = new TextView(this);
        netOutput.setTypeface(Typeface.MONOSPACE);
        netOutput.setTextSize(10);
        netOutput.setTextColor(Glass.ACCENT_MINT);
        netOutput.setPadding(dp(10), dp(8), dp(10), dp(8));
        netOutput.setText("Diagnostic output appears here.");
        netScroll.addView(netOutput, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams nsp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(180));
        nsp.setMargins(0, dp(10), 0, 0);
        diagCard.addView(netScroll, nsp);
        root.addView(diagCard, diagP);

        return outer;
    }

    private String safeNetHost() {
        String raw = netHostField != null && netHostField.getText() != null ? netHostField.getText().toString().trim() : "";
        return raw.isEmpty() ? "1.1.1.1" : raw.replaceAll("[^a-zA-Z0-9.:_-]", "");
    }

    private void runNetTool(String title, String cmd) {
        netStatus.setText("Running: " + title + "…");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, cmd);
                runOnUiThread(() -> {
                    netOutput.setText(out.trim().isEmpty() ? "(no output)" : out.trim());
                    netStatus.setText("Done: " + title);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    netOutput.setText("[err] " + e.getMessage());
                    netStatus.setText("Failed: " + title);
                });
                maybePromptSshPassword(e, () -> runNetTool(title, cmd));
            }
        }).start();
    }

    private void loadConnectedDevices() {
        devicesSummary.setText("Scanning…");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, "echo '@@LEASES@@'; cat /tmp/dhcp.leases 2>/dev/null; echo '@@BLOCKED@@'; iptables -S FORWARD 2>/dev/null | grep -i 'DROP' || true");
                String[] parts = out.split("@@BLOCKED@@");
                String leasesPart = parts.length > 0 ? parts[0].replace("@@LEASES@@", "").trim() : "";
                String blockedPart = parts.length > 1 ? parts[1].toLowerCase(Locale.ROOT) : "";
                final List<String[]> devices = new ArrayList<>();
                if (!leasesPart.isEmpty()) {
                    for (String line : leasesPart.split("\n")) {
                        String[] f = line.trim().split("\\s+");
                        if (f.length >= 4) {
                            String mac = f[1].toLowerCase(Locale.ROOT);
                            String ip = f[2];
                            String name = "*".equals(f[3]) ? "Unknown device" : f[3];
                            devices.add(new String[]{name, ip, mac, blockedPart.contains(mac) ? "1" : "0"});
                        }
                    }
                }
                runOnUiThread(() -> {
                    devicesContainer.removeAllViews();
                    lastDevices.clear();
                    lastDevices.addAll(devices);
                    if (devices.isEmpty()) {
                        devicesContainer.addView(txt("No DHCP leases found.", 12, Glass.TEXT_MUTED, false));
                        devicesSummary.setText("0 devices");
                    } else {
                        for (String[] d : devices) addDeviceCard(d[0], d[1], d[2], "1".equals(d[3]));
                        devicesSummary.setText(devices.size() + " connected");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> devicesSummary.setText("Scan failed: " + e.getMessage()));
                maybePromptSshPassword(e, this::loadConnectedDevices);
            }
        }).start();
    }

    private void addDeviceCard(String name, String ip, String mac, boolean blocked) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, blocked ? Glass.ACCENT_CORAL : Glass.GLASS_BORDER, 16));
        box.setPadding(dp(12), dp(10), dp(12), dp(10));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        info.addView(txt(name, 13, Glass.TEXT_PRIMARY, true));
        TextView sub = txt(ip + " • " + mac, 10, Glass.TEXT_SECONDARY, false);
        sub.setTypeface(Typeface.MONOSPACE);
        info.addView(sub);
        top.addView(info);
        TextView badge = txt(blocked ? "BLOCKED" : "ONLINE", 9, blocked ? Glass.ACCENT_CORAL : Glass.ACCENT_MINT, true);
        badge.setPadding(dp(8), dp(3), dp(8), dp(3));
        badge.setBackground(Glass.statusPill(this, blocked ? Glass.ACCENT_CORAL : Glass.ACCENT_MINT));
        top.addView(badge);
        box.addView(top);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, dp(8), 0, 0);
        row.addView(glassChip(blocked ? "Unblock" : "Block", blocked ? Glass.ACCENT_MINT : Glass.ACCENT_CORAL, () -> toggleDeviceBlock(name, mac, blocked)));
        row.addView(spaceX(6));
        row.addView(glassChip("Limit Speed", Glass.TEXT_PRIMARY, () -> showSpeedLimitDialog(name, ip)));
        row.addView(spaceX(6));
        row.addView(glassChip("More", Glass.TEXT_SECONDARY, () -> showDeviceMoreDialog(name, ip, mac)));
        box.addView(row, rp);

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMargins(0, 0, 0, dp(8));
        devicesContainer.addView(box, cp);
    }

    private void toggleDeviceBlock(String name, String mac, boolean currentlyBlocked) {
        String safeMac = mac.replaceAll("[^0-9a-fA-F:]", "");
        String cmd = currentlyBlocked
                ? "iptables -D FORWARD -m mac --mac-source " + safeMac + " -j DROP 2>&1 || true"
                : "iptables -I FORWARD 1 -m mac --mac-source " + safeMac + " -j DROP 2>&1";
        devicesSummary.setText((currentlyBlocked ? "Unblocking " : "Blocking ") + name + "…");
        new Thread(() -> {
            try {
                Lamp.ssh(targetHost, cmd);
                runOnUiThread(this::loadConnectedDevices);
            } catch (Exception e) {
                runOnUiThread(() -> devicesSummary.setText("Failed: " + e.getMessage()));
                maybePromptSshPassword(e, () -> toggleDeviceBlock(name, mac, currentlyBlocked));
            }
        }).start();
    }

    private void showSpeedLimitDialog(String name, String ip) {
        String[] labels = {"Unlimited", "1 Mbps", "5 Mbps", "10 Mbps", "25 Mbps"};
        String[] rates = {"0", "125kb/s", "625kb/s", "1250kb/s", "3125kb/s"};
        new AlertDialog.Builder(this)
                .setTitle("Limit speed: " + name)
                .setItems(labels, (d, which) -> {
                    String safeIp = ip.replaceAll("[^0-9.]", "");
                    String cleanup = "iptables -D FORWARD -d " + safeIp + " -m hashlimit --hashlimit-name jidu_" + safeIp.replace(".", "_") + " --hashlimit-above 1kb/s --hashlimit-mode dstip -j ACCEPT 2>/dev/null || true; "
                            + "iptables -D FORWARD -d " + safeIp + " -j DROP 2>/dev/null || true; ";
                    String apply = which == 0 ? "echo 'Speed limit cleared for " + safeIp + "'"
                            : "iptables -I FORWARD 1 -d " + safeIp + " -j DROP && iptables -I FORWARD 1 -d " + safeIp + " -m hashlimit --hashlimit-name jidu_" + safeIp.replace(".", "_") + " --hashlimit-above " + rates[which] + " --hashlimit-mode dstip -j ACCEPT 2>&1 || echo 'Note: kernel may lack hashlimit module'";
                    runNetTool("Limit " + name, cleanup + apply);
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
                    if (which == 0 && cm != null) { cm.setPrimaryClip(ClipData.newPlainText("ip", ip)); netStatus.setText("Copied IP: " + ip); }
                    else if (which == 1 && cm != null) { cm.setPrimaryClip(ClipData.newPlainText("mac", mac)); netStatus.setText("Copied MAC: " + mac); }
                    else if (which == 2) { netHostField.setText(ip); runNetTool("Ping " + ip, "ping -c 4 '" + ip.replaceAll("[^0-9.]", "") + "' 2>&1"); }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void loadFirewallRules() {
        fwSummary.setText("Loading…");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, "iptables -S FORWARD 2>/dev/null | grep -E 'DROP|REJECT' || true");
                final List<String> rules = new ArrayList<>();
                for (String ln : out.split("\n")) {
                    if (!ln.trim().isEmpty()) rules.add(ln.trim());
                }
                runOnUiThread(() -> {
                    fwContainer.removeAllViews();
                    if (rules.isEmpty()) {
                        fwContainer.addView(txt("No custom DROP/REJECT rules.", 11, Glass.TEXT_MUTED, false));
                        fwSummary.setText("0 custom rules");
                    } else {
                        for (String r : rules) addRuleRow(fwContainer, r, "iptables -D ", this::loadFirewallRules);
                        fwSummary.setText(rules.size() + " active");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> fwSummary.setText("Error: " + e.getMessage()));
                maybePromptSshPassword(e, this::loadFirewallRules);
            }
        }).start();
    }

    private void loadRedirectRules() {
        redirSummary.setText("Loading…");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, "iptables -t nat -S PREROUTING 2>/dev/null | grep 'DNAT' || true");
                final List<String> rules = new ArrayList<>();
                for (String ln : out.split("\n")) {
                    if (!ln.trim().isEmpty()) rules.add(ln.trim());
                }
                runOnUiThread(() -> {
                    redirContainer.removeAllViews();
                    if (rules.isEmpty()) {
                        redirContainer.addView(txt("No active DNAT redirect rules.", 11, Glass.TEXT_MUTED, false));
                        redirSummary.setText("0 active");
                    } else {
                        for (String r : rules) addRuleRow(redirContainer, r, "iptables -t nat -D ", this::loadRedirectRules);
                        redirSummary.setText(rules.size() + " active");
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> redirSummary.setText("Error: " + e.getMessage()));
                maybePromptSshPassword(e, this::loadRedirectRules);
            }
        }).start();
    }

    private void addRuleRow(LinearLayout container, String ruleSpec, String deletePrefix, Runnable reload) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Glass.pill(this, Glass.GLASS_FILL_SUBTLE, Glass.GLASS_BORDER, 12));
        row.setPadding(dp(10), dp(8), dp(8), dp(8));
        TextView tv = txt(ruleSpec, 10, Glass.TEXT_PRIMARY, false);
        tv.setTypeface(Typeface.MONOSPACE);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (ruleSpec.startsWith("-A ")) {
            TextView del = glassChip("Remove", Glass.ACCENT_CORAL, () -> new Thread(() -> {
                try {
                    Lamp.ssh(targetHost, deletePrefix + ruleSpec.substring(3) + " 2>&1");
                    runOnUiThread(reload);
                } catch (Exception e) {
                    maybePromptSshPassword(e, reload);
                }
            }).start());
            row.addView(del);
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        container.addView(row, rp);
    }

    private void promptAddBlockRule() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);
        final TextInputEditText ipIn = new TextInputEditText(this);
        ipIn.setHint("IP to block (e.g. 192.168.31.50)");
        form.addView(ipIn);
        final TextInputEditText portIn = new TextInputEditText(this);
        portIn.setHint("Optional TCP port");
        portIn.setInputType(InputType.TYPE_CLASS_NUMBER);
        form.addView(portIn);
        new AlertDialog.Builder(this)
                .setTitle("Add Firewall Block Rule")
                .setView(form)
                .setPositiveButton("Block", (d, w) -> {
                    String ip = (ipIn.getText() == null ? "" : ipIn.getText().toString()).replaceAll("[^0-9./]", "");
                    String port = (portIn.getText() == null ? "" : portIn.getText().toString()).replaceAll("[^0-9]", "");
                    if (ip.isEmpty()) return;
                    String cmd = port.isEmpty()
                            ? "iptables -I FORWARD 1 -d " + ip + " -j DROP 2>&1"
                            : "iptables -I FORWARD 1 -d " + ip + " -p tcp --dport " + port + " -j DROP 2>&1";
                    new Thread(() -> {
                        try { Lamp.ssh(targetHost, cmd); runOnUiThread(this::loadFirewallRules); }
                        catch (Exception e) { maybePromptSshPassword(e, this::loadFirewallRules); }
                    }).start();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptAddPortForward() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);
        final TextInputEditText nameIn = new TextInputEditText(this); nameIn.setHint("Rule name"); form.addView(nameIn);
        final TextInputEditText extP = new TextInputEditText(this); extP.setHint("External port"); extP.setInputType(InputType.TYPE_CLASS_NUMBER); form.addView(extP);
        final TextInputEditText intIp = new TextInputEditText(this); intIp.setHint("Internal IP"); form.addView(intIp);
        final TextInputEditText intP = new TextInputEditText(this); intP.setHint("Internal port"); intP.setInputType(InputType.TYPE_CLASS_NUMBER); form.addView(intP);
        new AlertDialog.Builder(this)
                .setTitle("Add Port Forward (TCP)")
                .setView(form)
                .setPositiveButton("Add", (d, w) -> {
                    String n = (nameIn.getText() == null ? "Fwd" : nameIn.getText().toString()).replaceAll("[^a-zA-Z0-9_-]", "");
                    String ep = (extP.getText() == null ? "" : extP.getText().toString()).replaceAll("[^0-9]", "");
                    String ii = (intIp.getText() == null ? "" : intIp.getText().toString()).replaceAll("[^0-9.]", "");
                    String ip = (intP.getText() == null ? "" : intP.getText().toString()).replaceAll("[^0-9]", "");
                    if (ep.isEmpty() || ii.isEmpty() || ip.isEmpty()) return;
                    String cmd = "uci add firewall redirect >/dev/null && uci set firewall.@redirect[-1].name='" + n
                            + "' && uci set firewall.@redirect[-1].src='wan' && uci set firewall.@redirect[-1].proto='tcp' && uci set firewall.@redirect[-1].src_dport='" + ep
                            + "' && uci set firewall.@redirect[-1].dest='lan' && uci set firewall.@redirect[-1].dest_ip='" + ii
                            + "' && uci set firewall.@redirect[-1].dest_port='" + ip
                            + "' && uci set firewall.@redirect[-1].target='DNAT' && uci commit firewall && /etc/init.d/firewall reload 2>&1 && echo 'Port forward added'";
                    runNetTool("Port Forward", cmd);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptAddRedirectRule() {
        final List<String> scopeLabels = new ArrayList<>();
        final List<String> scopeIps = new ArrayList<>();
        scopeLabels.add("All devices (br-lan)"); scopeIps.add("ALL");
        for (String[] d : lastDevices) { scopeLabels.add(d[0] + " (" + d[1] + ")"); scopeIps.add(d[1]); }
        scopeLabels.add("Custom device IP…"); scopeIps.add("CUSTOM");
        final String[] typeLabels = {"HTTP (TCP 80)", "DNS (UDP 53)", "HTTPS (TCP 443 — cert warning)", "TCP (custom)", "UDP (custom)", "Both TCP + UDP"};

        new AlertDialog.Builder(this)
                .setTitle("1. Select device(s)")
                .setItems(scopeLabels.toArray(new String[0]), (d1, devIdx) -> {
                    String chosen = scopeIps.get(devIdx);
                    if ("CUSTOM".equals(chosen)) {
                        final TextInputEditText customIp = new TextInputEditText(this);
                        customIp.setHint("e.g. 192.168.31.50");
                        LinearLayout w = new LinearLayout(this); w.setPadding(dp(20), dp(10), dp(20), 0); w.addView(customIp);
                        new AlertDialog.Builder(this).setTitle("Device IP").setView(w)
                                .setPositiveButton("Next", (dx, wx) -> {
                                    String ip = (customIp.getText() == null ? "" : customIp.getText().toString()).replaceAll("[^0-9.]", "");
                                    if (!ip.isEmpty()) pickRedirectType(ip, typeLabels);
                                }).setNegativeButton("Cancel", null).show();
                    } else {
                        pickRedirectType(chosen, typeLabels);
                    }
                }).setNegativeButton("Cancel", null).show();
    }

    private void pickRedirectType(String srcScope, String[] typeLabels) {
        new AlertDialog.Builder(this)
                .setTitle("2. Request type")
                .setItems(typeLabels, (d2, typeIdx) -> {
                    String defPort = typeIdx == 0 ? "80" : (typeIdx == 1 ? "53" : (typeIdx == 2 ? "443" : "80"));
                    LinearLayout form = new LinearLayout(this);
                    form.setOrientation(LinearLayout.VERTICAL);
                    form.setPadding(dp(20), dp(10), dp(20), 0);
                    final TextInputEditText srcPortIn = new TextInputEditText(this);
                    srcPortIn.setHint("Source port"); srcPortIn.setText(defPort); srcPortIn.setInputType(InputType.TYPE_CLASS_NUMBER);
                    form.addView(srcPortIn);
                    final TextInputEditText destIn = new TextInputEditText(this);
                    destIn.setHint("URL or IP:port (http://example.com or 192.168.31.100:8080)");
                    form.addView(destIn);
                    String msg = typeIdx == 2 ? "HTTPS note: browsers show a TLS cert warning unless the destination serves a trusted certificate." : "Redirects matching traffic via iptables DNAT.";
                    new AlertDialog.Builder(this).setTitle("3. Destination").setMessage(msg).setView(form)
                            .setPositiveButton("Apply", (d3, w3) -> {
                                String sp = (srcPortIn.getText() == null ? "" : srcPortIn.getText().toString()).replaceAll("[^0-9]", "");
                                String rawDst = destIn.getText() == null ? "" : destIn.getText().toString().trim();
                                if (sp.isEmpty() || rawDst.isEmpty()) return;
                                String destHost = rawDst; String destPort = sp;
                                try {
                                    if (rawDst.startsWith("http://") || rawDst.startsWith("https://")) {
                                        URI u = new URI(rawDst);
                                        if (u.getHost() != null && !u.getHost().isEmpty()) destHost = u.getHost();
                                        destPort = u.getPort() > 0 ? String.valueOf(u.getPort()) : (rawDst.startsWith("https://") ? "443" : "80");
                                    } else if (rawDst.contains(":")) {
                                        int c = rawDst.lastIndexOf(':');
                                        destHost = rawDst.substring(0, c);
                                        destPort = rawDst.substring(c + 1).replaceAll("[^0-9]", "");
                                        if (destPort.isEmpty()) destPort = sp;
                                    }
                                } catch (Exception ignored) {}
                                final String safeHost = destHost.replaceAll("[^a-zA-Z0-9.-]", "");
                                final String safePort = destPort.replaceAll("[^0-9]", "");
                                final String match = "ALL".equals(srcScope) ? "-i br-lan" : "-s " + srcScope;
                                redirSummary.setText("Applying -> " + safeHost + ":" + safePort + "…");
                                new Thread(() -> {
                                    try {
                                        String targetIp = safeHost;
                                        if (!safeHost.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                            String res = Lamp.ssh(targetHost, "nslookup '" + safeHost + "' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | tail -n 1").trim();
                                            if (!res.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                                res = Lamp.ssh(targetHost, "ping -c 1 -W 2 '" + safeHost + "' 2>/dev/null | grep -oE '([0-9]{1,3}\\.){3}[0-9]{1,3}' | head -n 1").trim();
                                            }
                                            if (!res.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
                                                runOnUiThread(() -> { redirSummary.setText("Cannot resolve " + safeHost); netOutput.setText("[redirect] Failed to resolve " + safeHost); });
                                                return;
                                            }
                                            targetIp = res;
                                        }
                                        String dst = targetIp + ":" + safePort;
                                        StringBuilder cmd = new StringBuilder();
                                        if (typeIdx == 0 || typeIdx == 2 || typeIdx == 3 || typeIdx == 5) {
                                            cmd.append("iptables -t nat -I PREROUTING 1 ").append(match).append(" -p tcp --dport ").append(sp).append(" -j DNAT --to-destination ").append(dst).append(" 2>&1; ");
                                        }
                                        if (typeIdx == 1 || typeIdx == 4 || typeIdx == 5) {
                                            cmd.append("iptables -t nat -I PREROUTING 1 ").append(match).append(" -p udp --dport ").append(sp).append(" -j DNAT --to-destination ").append(dst).append(" 2>&1; ");
                                        }
                                        cmd.append("iptables -t nat -C POSTROUTING -d ").append(targetIp).append(" -j MASQUERADE 2>/dev/null || iptables -t nat -A POSTROUTING -d ").append(targetIp).append(" -j MASQUERADE 2>&1");
                                        String out = Lamp.ssh(targetHost, cmd.toString()).trim();
                                        runOnUiThread(() -> {
                                            netOutput.setText(out.isEmpty() ? "[redirect] Added -> " + dst : "[redirect] " + dst + "\n" + out);
                                            String low = out.toLowerCase(Locale.ROOT);
                                            if (!out.isEmpty() && (low.contains("error") || low.contains("fail") || low.contains("not found") || low.contains("bad") || low.contains("unknown"))) {
                                                redirSummary.setText("Error: " + out.split("\n")[0]);
                                            } else {
                                                loadRedirectRules();
                                            }
                                        });
                                    } catch (Exception e) {
                                        runOnUiThread(() -> redirSummary.setText("Failed: " + e.getMessage()));
                                        maybePromptSshPassword(e, this::loadRedirectRules);
                                    }
                                }).start();
                            }).setNegativeButton("Cancel", null).show();
                }).setNegativeButton("Cancel", null).show();
    }

    private View buildFilesTab() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(14));

        LinearLayout bar = glassCard();
        HorizontalScrollView bcScroll = new HorizontalScrollView(this);
        bcScroll.setHorizontalScrollBarEnabled(false);
        fmBreadcrumbs = new LinearLayout(this);
        fmBreadcrumbs.setOrientation(LinearLayout.HORIZONTAL);
        bcScroll.addView(fmBreadcrumbs);
        bar.addView(bcScroll);

        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arp.setMargins(0, dp(8), 0, 0);
        actRow.addView(glassChip("Up", Glass.TEXT_PRIMARY, () -> {
            if (!"/".equals(currentPath)) {
                int last = currentPath.lastIndexOf('/');
                currentPath = last <= 0 ? "/" : currentPath.substring(0, last);
                loadDirectory(currentPath);
            }
        }));
        actRow.addView(spaceX(6));
        actRow.addView(glassChip("Reload", Glass.ACCENT_ICE, () -> loadDirectory(currentPath)));
        actRow.addView(spaceX(6));
        actRow.addView(glassChip("+ File", Glass.ACCENT_MINT, () -> promptCreateEntry(false)));
        actRow.addView(spaceX(6));
        actRow.addView(glassChip("+ Folder", Glass.ACCENT_AMBER, () -> promptCreateEntry(true)));
        bar.addView(actRow, arp);
        root.addView(bar);

        fmStatus = txt("Tap Reload to browse • Tap files to edit • Hold to delete", 11, Glass.TEXT_MUTED, false);
        fmStatus.setPadding(dp(4), dp(8), dp(4), dp(6));
        root.addView(fmStatus);

        ScrollView scroll = new ScrollView(this);
        fmList = new LinearLayout(this);
        fmList.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(fmList);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        renderBreadcrumbs();
        return root;
    }

    private void renderBreadcrumbs() {
        if (fmBreadcrumbs == null) return;
        fmBreadcrumbs.removeAllViews();
        fmBreadcrumbs.addView(glassChip("/", "/".equals(currentPath) ? Glass.ACCENT_ICE : Glass.TEXT_SECONDARY, () -> { currentPath = "/"; loadDirectory("/"); }));
        if (!"/".equals(currentPath)) {
            String[] segs = currentPath.substring(1).split("/");
            StringBuilder acc = new StringBuilder();
            for (String s : segs) {
                if (s.isEmpty()) continue;
                acc.append("/").append(s);
                final String target = acc.toString();
                fmBreadcrumbs.addView(txt(" / ", 12, Glass.TEXT_MUTED, false));
                fmBreadcrumbs.addView(glassChip(s, target.equals(currentPath) ? Glass.ACCENT_ICE : Glass.TEXT_SECONDARY, () -> { currentPath = target; loadDirectory(target); }));
            }
        }
    }

    private void loadDirectory(String path) {
        currentPath = path;
        renderBreadcrumbs();
        fmStatus.setText("Loading " + path + "…");
        String safe = path.replace("'", "'\\''");
        new Thread(() -> {
            try {
                String out = Lamp.ssh(targetHost, "ls -1pA '" + safe + "' 2>&1");
                List<String> dirs = new ArrayList<>(), files = new ArrayList<>();
                for (String l : out.split("\n")) {
                    String t = l.trim();
                    if (t.isEmpty() || ".".equals(t) || "..".equals(t)) continue;
                    if (t.endsWith("/")) dirs.add(t); else files.add(t);
                }
                Collections.sort(dirs); Collections.sort(files);
                runOnUiThread(() -> {
                    fmList.removeAllViews();
                    for (String d : dirs) addFileRow(d, true);
                    for (String f : files) addFileRow(f, false);
                    fmStatus.setText(dirs.size() + " folders, " + files.size() + " files");
                });
            } catch (Exception e) {
                runOnUiThread(() -> fmStatus.setText("Error: " + e.getMessage()));
                maybePromptSshPassword(e, () -> loadDirectory(path));
            }
        }).start();
    }

    private void addFileRow(String name, boolean isDir) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Glass.pill(this, Glass.GLASS_FILL, Glass.GLASS_BORDER, 14));
        row.setPadding(dp(12), dp(11), dp(12), dp(11));
        Glass.attachPressScale(row);

        TextView badge = txt(isDir ? "DIR" : "FILE", 9, isDir ? Glass.ACCENT_AMBER : Glass.ACCENT_ICE, true);
        badge.setPadding(dp(7), dp(3), dp(7), dp(3));
        badge.setBackground(Glass.statusPill(this, isDir ? Glass.ACCENT_AMBER : Glass.ACCENT_ICE));
        row.addView(badge);

        String clean = isDir ? name.substring(0, name.length() - 1) : name;
        TextView tv = txt(clean, 13, isDir ? Glass.TEXT_PRIMARY : Glass.TEXT_SECONDARY, isDir);
        tv.setTypeface(Typeface.MONOSPACE);
        tv.setPadding(dp(10), 0, 0, 0);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        String full = "/".equals(currentPath) ? "/" + clean : currentPath + "/" + clean;
        row.setOnClickListener(v -> { if (isDir) loadDirectory(full); else editFile(full); });
        row.setOnLongClickListener(v -> { confirmDelete(full, isDir); return true; });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(0, 0, 0, dp(6));
        fmList.addView(row, rp);
    }

    private void promptCreateEntry(boolean isDir) {
        final TextInputEditText in = new TextInputEditText(this);
        in.setHint(isDir ? "folder_name" : "file.txt");
        LinearLayout w = new LinearLayout(this); w.setPadding(dp(20), dp(10), dp(20), 0); w.addView(in);
        new AlertDialog.Builder(this).setTitle(isDir ? "New Folder" : "New File").setView(w)
                .setPositiveButton("Create", (d, which) -> {
                    String n = in.getText() == null ? "" : in.getText().toString().trim();
                    if (n.isEmpty()) return;
                    String target = ("/".equals(currentPath) ? "/" + n : currentPath + "/" + n).replace("'", "'\\''");
                    String cmd = isDir ? "mkdir -p '" + target + "' 2>&1" : "touch '" + target + "' 2>&1";
                    new Thread(() -> {
                        try { Lamp.ssh(targetHost, cmd); runOnUiThread(() -> loadDirectory(currentPath)); }
                        catch (Exception e) { maybePromptSshPassword(e, () -> loadDirectory(currentPath)); }
                    }).start();
                }).setNegativeButton("Cancel", null).show();
    }

    private void confirmDelete(String fullPath, boolean isDir) {
        new AlertDialog.Builder(this).setTitle("Delete " + (isDir ? "folder?" : "file?")).setMessage(fullPath)
                .setPositiveButton("Delete", (d, w) -> new Thread(() -> {
                    try { Lamp.ssh(targetHost, "rm -rf '" + fullPath.replace("'", "'\\''") + "' 2>&1"); runOnUiThread(() -> loadDirectory(currentPath)); }
                    catch (Exception e) { maybePromptSshPassword(e, () -> loadDirectory(currentPath)); }
                }).start()).setNegativeButton("Cancel", null).show();
    }

    private void editFile(String path) {
        String safe = path.replace("'", "'\\''");
        fmStatus.setText("Opening " + path + "…");
        new Thread(() -> {
            try {
                String content = Lamp.ssh(targetHost, "head -c 32768 '" + safe + "' 2>&1");
                runOnUiThread(() -> {
                    TextInputEditText ed = new TextInputEditText(this);
                    ed.setTypeface(Typeface.MONOSPACE);
                    ed.setTextSize(12);
                    ed.setTextColor(Glass.ACCENT_MINT);
                    ed.setBackgroundColor(Glass.BG_DEEP);
                    ed.setPadding(dp(12), dp(12), dp(12), dp(12));
                    ed.setText(content);
                    ScrollView sv = new ScrollView(this);
                    sv.addView(ed);
                    new AlertDialog.Builder(this).setTitle(path).setView(sv)
                            .setPositiveButton("Save", (d, w) -> {
                                String updated = ed.getText() == null ? "" : ed.getText().toString();
                                String b64 = Base64.encodeToString(updated.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                                new Thread(() -> {
                                    try { Lamp.ssh(targetHost, "echo '" + b64 + "' | base64 -d > '" + safe + "' 2>&1"); runOnUiThread(() -> fmStatus.setText("Saved " + path)); }
                                    catch (Exception e) { runOnUiThread(() -> fmStatus.setText("Save failed: " + e.getMessage())); }
                                }).start();
                            })
                            .setNeutralButton("Delete", (d, w) -> confirmDelete(path, false))
                            .setNegativeButton("Close", null).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> fmStatus.setText("Read failed: " + e.getMessage()));
                maybePromptSshPassword(e, () -> editFile(path));
            }
        }).start();
    }

    private View buildSettingsTab() {
        ScrollView outer = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(4), dp(14), dp(24));
        outer.addView(root);

        LinearLayout ledCard = glassCard();
        LinearLayout lh = new LinearLayout(this);
        lh.setOrientation(LinearLayout.HORIZONTAL);
        lh.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout lt = new LinearLayout(this);
        lt.setOrientation(LinearLayout.VERTICAL);
        lt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lt.addView(sectionLabel("RGB LED CONTROLLER", Glass.ACCENT_ICE));
        ledStatusText = txt("Tap a preset or drag the wheel", 11, Glass.TEXT_MUTED, false);
        lt.addView(ledStatusText);
        lh.addView(lt);
        ledPreviewDot = new View(this);
        GradientDrawable initDot = new GradientDrawable();
        initDot.setShape(GradientDrawable.OVAL);
        initDot.setColor(Color.BLACK);
        initDot.setStroke(dp(2), Glass.GLASS_BORDER_BRIGHT);
        ledPreviewDot.setBackground(initDot);
        lh.addView(ledPreviewDot, new LinearLayout.LayoutParams(dp(28), dp(28)));
        ledCard.addView(lh);

        String[] names = {"Red", "Green", "Blue", "Yellow", "Cyan", "Magenta", "White"};
        HorizontalScrollView ps = new HorizontalScrollView(this);
        ps.setHorizontalScrollBarEnabled(false);
        LinearLayout pr = new LinearLayout(this);
        pr.setOrientation(LinearLayout.HORIZONTAL);
        ledPresetChips = new TextView[Lamp.PRESETS.length];
        for (int i = 0; i < Lamp.PRESETS.length; i++) {
            final int col = Lamp.PRESETS[i];
            TextView ch = glassChip(names[i], Glass.TEXT_PRIMARY, () -> setLed(col));
            ledPresetChips[i] = ch;
            pr.addView(ch);
            pr.addView(spaceX(6));
        }
        ps.addView(pr);
        LinearLayout.LayoutParams psp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        psp.setMargins(0, dp(10), 0, dp(8));
        ledCard.addView(ps, psp);

        Lamp.Wheel wheel = new Lamp.Wheel(this);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(dp(230), dp(230));
        wp.gravity = Gravity.CENTER;
        wheel.setPick(this::setLed);
        ledCard.addView(wheel, wp);

        ledCard.addView(glassBtn("Turn LED Off", Color.argb(130, 147, 0, 10), Glass.ACCENT_CORAL, Glass.TEXT_PRIMARY, () -> setLed(Color.BLACK)));
        root.addView(ledCard);

        LinearLayout svcCard = glassCard();
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scp.setMargins(0, dp(10), 0, 0);
        svcCard.addView(sectionLabel("SERVICES & SYSTEM", Glass.ACCENT_MINT));
        svcStatus = txt("Restart services, manage backups, or inspect logs", 11, Glass.TEXT_MUTED, false);
        svcStatus.setPadding(0, dp(2), 0, dp(8));
        svcCard.addView(svcStatus);

        LinearLayout sRow1 = new LinearLayout(this);
        sRow1.setOrientation(LinearLayout.HORIZONTAL);
        sRow1.addView(glassChip("Restart SSH", Glass.TEXT_PRIMARY, () -> runSvcCmd("Restart SSH", "/etc/init.d/idu-ssh restart 2>&1 || /etc/init.d/dropbear restart 2>&1", false)));
        sRow1.addView(spaceX(6));
        sRow1.addView(glassChip("Restart DNS", Glass.TEXT_PRIMARY, () -> runSvcCmd("Restart DNS", "/etc/init.d/dnsmasq restart 2>&1 && echo 'ok'", false)));
        sRow1.addView(spaceX(6));
        sRow1.addView(glassChip("Reboot", Glass.ACCENT_CORAL, () -> runSvcCmd("Reboot Router", "reboot", true)));
        svcCard.addView(sRow1);

        LinearLayout sRow2 = new LinearLayout(this);
        sRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sr2p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sr2p.setMargins(0, dp(6), 0, 0);
        sRow2.addView(glassChip("Root Password", Glass.ACCENT_AMBER, this::promptSetRootPassword));
        sRow2.addView(spaceX(6));
        sRow2.addView(glassChip("Backup /etc/config", Glass.TEXT_PRIMARY, () -> runSvcCmd("Backup", "tar -czf /tmp/etc-config-backup.tar.gz /etc/config 2>&1 && ls -lh /tmp/etc-config-backup.tar.gz", false)));
        svcCard.addView(sRow2, sr2p);

        LinearLayout sRow3 = new LinearLayout(this);
        sRow3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams sr3p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sr3p.setMargins(0, dp(6), 0, 0);
        sRow3.addView(glassChip("logread", Glass.TEXT_SECONDARY, () -> runSvcCmd("System Logs", "logread 2>/dev/null | tail -n 80 || dmesg | tail -n 60", false)));
        sRow3.addView(spaceX(6));
        sRow3.addView(glassChip("dmesg", Glass.TEXT_SECONDARY, () -> runSvcCmd("Kernel Log", "dmesg | tail -n 60", false)));
        sRow3.addView(spaceX(6));
        sRow3.addView(glassChip("Init Scripts", Glass.TEXT_SECONDARY, () -> runSvcCmd("Init Scripts", "ls -la /etc/init.d", false)));
        svcCard.addView(sRow3, sr3p);

        ScrollView svcScroll = new ScrollView(this);
        svcScroll.setBackground(Glass.pill(this, Glass.GLASS_TERM_FILL, Glass.GLASS_BORDER, 14));
        makeInnerScrollable(svcScroll);
        svcOutput = new TextView(this);
        svcOutput.setTypeface(Typeface.MONOSPACE);
        svcOutput.setTextSize(10);
        svcOutput.setTextColor(Glass.ACCENT_MINT);
        svcOutput.setPadding(dp(10), dp(8), dp(10), dp(8));
        svcOutput.setText("Service output appears here.");
        svcScroll.addView(svcOutput, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams ssp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160));
        ssp.setMargins(0, dp(10), 0, 0);
        svcCard.addView(svcScroll, ssp);
        root.addView(svcCard, scp);

        LinearLayout appCard = glassCard();
        LinearLayout.LayoutParams apcp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        apcp.setMargins(0, dp(10), 0, 0);
        appCard.addView(sectionLabel("APPLICATION", Glass.TEXT_SECONDARY));
        appCard.addView(txt("Version " + installedVersion() + "  •  JIDU 6j01 / 6j11", 12, Glass.TEXT_PRIMARY, false));
        HorizontalScrollView aScroll = new HorizontalScrollView(this);
        aScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout aRow = new LinearLayout(this);
        aRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arp.setMargins(0, dp(8), 0, 0);
        aRow.addView(glassChip("Check Updates", Glass.ACCENT_ICE, this::checkForUpdates));
        aRow.addView(spaceX(6));
        aRow.addView(glassChip("Save Screenshot", Glass.TEXT_PRIMARY, () -> captureShot(rootShell)));
        aRow.addView(spaceX(6));
        aRow.addView(glassChip("Clear SSH Pass", Glass.ACCENT_CORAL, () -> {
            Lamp.sshPassword = "";
            prefs.edit().remove(KEY_SSH_PASS).apply();
            svcStatus.setText("Saved SSH password cleared");
        }));
        aScroll.addView(aRow);
        appCard.addView(aScroll, arp);
        root.addView(appCard, apcp);
        return outer;
    }

    private void setLed(int color) {
        runOnUiThread(() -> {
            if (ledPreviewDot != null) {
                GradientDrawable gd = new GradientDrawable();
                gd.setShape(GradientDrawable.OVAL);
                gd.setColor(color);
                gd.setStroke(dp(2), Glass.GLASS_BORDER_BRIGHT);
                ledPreviewDot.setBackground(gd);
            }
            if (ledStatusText != null) {
                ledStatusText.setText(color == Color.BLACK ? "OFF" : String.format(Locale.ROOT, "#%06X", color & 0xffffff));
            }
        });
        new Thread(() -> Lamp.apply(targetHost, color, this::logLine)).start();
    }

    private void runSvcCmd(String title, String cmd, boolean confirm) {
        Runnable exec = () -> {
            svcStatus.setText("Running: " + title + "…");
            new Thread(() -> {
                try {
                    String out = Lamp.ssh(targetHost, cmd);
                    runOnUiThread(() -> { svcOutput.setText(out.trim().isEmpty() ? "(done)" : out.trim()); svcStatus.setText("Done: " + title); });
                } catch (Exception e) {
                    runOnUiThread(() -> { svcOutput.setText("[err] " + e.getMessage()); svcStatus.setText("Failed: " + title); });
                    maybePromptSshPassword(e, () -> runSvcCmd(title, cmd, false));
                }
            }).start();
        };
        if (confirm) {
            new AlertDialog.Builder(this).setTitle(title + "?").setMessage("This may briefly disconnect SSH or Wi-Fi.")
                    .setPositiveButton("Run", (d, w) -> exec.run()).setNegativeButton("Cancel", null).show();
        } else {
            exec.run();
        }
    }

    private void promptSetRootPassword() {
        final TextInputEditText in = new TextInputEditText(this);
        in.setHint("New root password");
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout w = new LinearLayout(this); w.setPadding(dp(20), dp(10), dp(20), 0); w.addView(in);
        new AlertDialog.Builder(this).setTitle("Set root password").setView(w)
                .setPositiveButton("Set", (d, which) -> {
                    String pw = in.getText() == null ? "" : in.getText().toString();
                    if (pw.isEmpty()) return;
                    String safe = pw.replace("'", "'\\''");
                    runSvcCmd("Set Root Password", "printf '%s\\n%s\\n' '" + safe + "' '" + safe + "' | passwd root 2>&1", false);
                }).setNegativeButton("Cancel", null).show();
    }

    private void beginJob() {
        if (busy[0]) { logLine("[ui] already running"); return; }
        String rawUrl = urlField.getText() == null ? "" : urlField.getText().toString().trim();
        if (rawUrl.isEmpty()) { rawUrl = getString(R.string.default_url); urlField.setText(rawUrl); }
        prefs.edit().putString(KEY_URL, rawUrl).apply();
        busy[0] = true;
        startBtn.setEnabled(false);
        jbProgress.setVisibility(View.VISIBLE);
        final String u = rawUrl;
        final String p = passField.getText() == null ? "" : passField.getText().toString();
        logLine("[ui] start jb :: " + u);
        new Thread(() -> {
            try {
                Rig rig = new Rig(u, p, sink);
                targetHost = rig.host;
                if (rig.unlock()) {
                    isJailbroken = true;
                    prefs.edit().putBoolean(KEY_JAILBROKEN, true).putString(KEY_HOST, targetHost).apply();
                    updateStatusUi("VERIFYING", "Unlock complete, verifying SSH…", Glass.ACCENT_AMBER);
                    verifyJailbreak(true);
                } else {
                    logLine("[ui] unlock did not complete");
                }
            } catch (Exception e) {
                logLine("[ui] error :: " + e);
            } finally {
                busy[0] = false;
                runOnUiThread(() -> { startBtn.setEnabled(true); jbProgress.setVisibility(View.GONE); });
            }
        }).start();
    }

    private void captureShot(View view) {
        if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
        try {
            Bitmap bmp = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            view.draw(new Canvas(bmp));
            String name = "jidu-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date()) + ".png";
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues vals = new ContentValues();
                vals.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                vals.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                vals.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/airfiber-jbr3ak");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, vals);
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) { bmp.compress(Bitmap.CompressFormat.PNG, 100, os); os.close(); logLine("[ui] saved Pictures/airfiber-jbr3ak/" + name); }
                }
            } else {
                File dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                if (dir != null) {
                    OutputStream os = new FileOutputStream(new File(dir, name));
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                    os.close();
                    logLine("[ui] saved " + name);
                }
            }
        } catch (Exception e) {
            logLine("[ui] screenshot error :: " + e);
        }
    }

    private static int[] parseVersion(String v) {
        if (v == null) return new int[]{0};
        String clean = v.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) clean = clean.substring(1);
        String[] parts = clean.split("[^0-9]+");
        List<Integer> nums = new ArrayList<>();
        for (String p : parts) {
            if (!p.isEmpty()) { try { nums.add(Integer.parseInt(p)); } catch (NumberFormatException ignored) {} }
        }
        if (nums.isEmpty()) return new int[]{0};
        int[] out = new int[nums.size()];
        for (int i = 0; i < nums.size(); i++) out[i] = nums.get(i);
        return out;
    }

    private static int compareVersions(String a, String b) {
        int[] va = parseVersion(a), vb = parseVersion(b);
        int n = Math.max(va.length, vb.length);
        for (int i = 0; i < n; i++) {
            int ai = i < va.length ? va[i] : 0;
            int bi = i < vb.length ? vb[i] : 0;
            if (ai != bi) return Integer.compare(ai, bi);
        }
        return 0;
    }

    private void checkForUpdates() {
        logLine("[upd] checking for updates…");
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL("https://api.github.com/repos/MINEOGO/JIDU-JBR3AK/releases/latest").openConnection();
                con.setRequestProperty("User-Agent", "airfiber-jbr3ak-updater");
                con.setConnectTimeout(10000);
                con.setReadTimeout(15000);
                if (con.getResponseCode() != 200) { logLine("[upd] failed http " + con.getResponseCode()); return; }
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                InputStream in = con.getInputStream();
                byte[] chunk = new byte[4096]; int n;
                while ((n = in.read(chunk)) > 0) buf.write(chunk, 0, n);
                in.close(); con.disconnect();
                JSONObject rel = new JSONObject(new String(buf.toByteArray(), StandardCharsets.UTF_8));
                String tag = rel.optString("tag_name", "");
                String ver = tag.startsWith("v") ? tag.substring(1) : tag;
                String cur = installedVersion();
                String lastTag = prefs.getString(KEY_LAST_TAG, "");
                String foundUrl = "";
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a != null && a.optString("name", "").endsWith(".apk")) { foundUrl = a.optString("browser_download_url", ""); break; }
                    }
                }
                if (foundUrl.isEmpty()) { logLine("[upd] no apk asset"); return; }
                if (tag.equals(lastTag) || compareVersions(ver, cur) <= 0) {
                    logLine("[upd] up to date (" + tag + ")");
                } else {
                    logLine("[upd] downloading " + tag + "…");
                    downloadUpdate(foundUrl, tag);
                }
            } catch (Exception e) {
                logLine("[upd] failed :: " + e.getMessage());
            }
        }).start();
    }

    private void downloadUpdate(String url, String tag) {
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
                con.setConnectTimeout(15000); con.setReadTimeout(60000);
                if (con.getResponseCode() != 200) { logLine("[upd] download http " + con.getResponseCode()); return; }
                File apk = new File(getCacheDir(), "airfiber-jbr3ak-update.apk");
                OutputStream os = new FileOutputStream(apk);
                InputStream in = con.getInputStream();
                byte[] chunk = new byte[8192]; int n;
                while ((n = in.read(chunk)) > 0) os.write(chunk, 0, n);
                in.close(); os.close(); con.disconnect();
                prefs.edit().putString(KEY_LAST_TAG, tag).apply();
                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setTitle(R.string.update_install_title)
                        .setMessage(R.string.update_install_msg)
                        .setPositiveButton(R.string.update_install_now, (d, w) -> {
                            Uri uri = FileProvider.getUriForFile(this, "com.mineogo.jidutool.fileprovider", apk);
                            Intent intent = new Intent(Intent.ACTION_VIEW);
                            intent.setDataAndType(uri, "application/vnd.android.package-archive");
                            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                            startActivity(intent);
                        }).setNegativeButton(R.string.update_install_later, null).show());
            } catch (Exception e) {
                logLine("[upd] download failed :: " + e.getMessage());
            }
        }).start();
    }

    private String installedVersion() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName;
        } catch (Exception e) {
            return "?";
        }
    }
}
