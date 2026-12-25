package com.mineogo.jidutool;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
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
import android.provider.MediaStore;
import android.text.InputType;
import android.text.method.ScrollingMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.caverock.androidsvg.SVG;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class Entry extends Activity {
    private EditText urlField;
    private EditText passField;
    private TextView log;
    private ScrollView logScroll;
    private LinearLayout successCard;
    private TextView sshText;
    private LinearLayout ledCard;
    private String targetHost;
    private String sshLine;
    private Rig.Sink sink;
    private final boolean[] busy = new boolean[1];
    private final int[] chosen = new int[1];

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView heading(String text, int size, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        return tv;
    }

    private View screw() {
        View v = new View(this);
        ShapeDrawable d = new ShapeDrawable(new OvalShape());
        d.getPaint().setColor(Color.parseColor("#6f6c64"));
        d.getPaint().setStyle(Paint.Style.FILL);
        v.setBackground(d);
        return v;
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

    private void icon(ImageView view, String name, String color) {
        view.setImageDrawable(svg(name, color));
        view.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    private LinearLayout plateHeader(String title, String icon) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundResource(R.drawable.plate);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        View s1 = screw();
        s1.setLayoutParams(new LinearLayout.LayoutParams(dp(10), dp(10)));
        row.addView(s1);
        ImageView im = new ImageView(this);
        icon(im, icon, "#f0c96b");
        im.setAdjustViewBounds(true);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(22), dp(22));
        ip.setMargins(dp(10), 0, dp(8), 0);
        im.setLayoutParams(ip);
        row.addView(im);
        TextView t = heading(title, 13, Color.parseColor("#efe9db"));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        t.setLayoutParams(tp);
        row.addView(t);
        View s2 = screw();
        s2.setLayoutParams(new LinearLayout.LayoutParams(dp(10), dp(10)));
        row.addView(s2);
        return row;
    }

    private EditText well(String hint, String value, boolean secret) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        if (secret) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        } else {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        }
        e.setTextColor(Color.parseColor("#e6e0d0"));
        e.setHintTextColor(Color.parseColor("#6d685e"));
        e.setBackgroundResource(R.drawable.well);
        e.setTextSize(14);
        e.setTypeface(Typeface.MONOSPACE);
        e.setSingleLine(true);
        return e;
    }

    private class Swatch extends View {
        private final int col;
        private boolean active;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Swatch(int c) {
            super(Entry.this);
            col = c;
            setClickable(true);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(getWidth(), getHeight()) / 2f - 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.parseColor("#3a3833"));
            canvas.drawCircle(cx, cy + 2f, r, p);
            p.setColor(active ? Color.parseColor("#d8d1bf") : Color.parseColor("#777369"));
            canvas.drawCircle(cx, cy, r - 2f, p);
            p.setColor(col);
            canvas.drawCircle(cx, cy, r - 7f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f);
            p.setColor(Color.parseColor("#66ffffff"));
            canvas.drawArc(new android.graphics.RectF(cx - r + 10, cy - r + 10, cx + r - 10, cy + r - 10),
                    200f, 130f, false, p);
        }

        void mark(boolean on) {
            active = on;
            invalidate();
        }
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
        chosen[0] = color;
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
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Color.parseColor("#141311"));
        getWindow().setNavigationBarColor(Color.parseColor("#141311"));

        sink = this::logLine;

        ScrollView outer = new ScrollView(this);
        outer.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(16), dp(14), dp(24));
        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            root.setPadding(dp(14) + insets.getSystemWindowInsetLeft(),
                    dp(16) + insets.getSystemWindowInsetTop(),
                    dp(14) + insets.getSystemWindowInsetRight(),
                    dp(24) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        outer.addView(root);

        LinearLayout topPlate = plateHeader(getString(R.string.app_name), "zap");
        ImageButton shot = new ImageButton(this);
        icon(shot, "camera", "#e8e3d5");
        shot.setBackgroundColor(Color.parseColor("#35332e"));
        shot.setPadding(dp(10), dp(10), dp(10), dp(10));
        shot.setContentDescription(getString(R.string.shot_desc));
        LinearLayout.LayoutParams shotParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        shotParams.setMargins(dp(8), 0, dp(4), 0);
        shot.setLayoutParams(shotParams);
        shot.setOnClickListener(v -> captureShot(root));
        topPlate.addView(shot, topPlate.getChildCount() - 1);
        root.addView(topPlate);

        TextView lblUrl = heading("ADMIN PANEL URL", 11, Color.parseColor("#9f998b"));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp1.setMargins(dp(4), dp(18), 0, dp(6));
        lblUrl.setLayoutParams(lp1);
        root.addView(lblUrl);
        urlField = well("https://192.168.31.1", getString(R.string.default_url), false);
        root.addView(urlField);

        TextView lblPass = heading("ADMIN PASSWORD", 11, Color.parseColor("#9f998b"));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp2.setMargins(dp(4), dp(12), 0, dp(6));
        lblPass.setLayoutParams(lp2);
        root.addView(lblPass);
        passField = well("password", getString(R.string.default_password), true);
        root.addView(passField);

        LinearLayout big = new LinearLayout(this);
        big.setOrientation(LinearLayout.HORIZONTAL);
        big.setGravity(Gravity.CENTER);
        big.setBackgroundResource(R.drawable.bigred);
        big.setPadding(dp(10), dp(16), dp(10), dp(20));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(76));
        bp.setMargins(0, dp(18), 0, dp(14));
        big.setLayoutParams(bp);
        ImageView bolt = new ImageView(this);
        icon(bolt, "zap", "#ffffff");
        LinearLayout.LayoutParams bip = new LinearLayout.LayoutParams(dp(28), dp(28));
        bip.setMargins(0, 0, dp(10), 0);
        bolt.setLayoutParams(bip);
        big.addView(bolt);
        TextView startText = heading(getString(R.string.start_label), 20, Color.parseColor("#fff3ec"));
        startText.setShadowLayer(2f, 0f, 2f, Color.parseColor("#3a0604"));
        big.addView(startText);
        big.setOnClickListener(v -> beginJob());
        root.addView(big);

        LinearLayout consoleFrame = new LinearLayout(this);
        consoleFrame.setOrientation(LinearLayout.VERTICAL);
        consoleFrame.setBackgroundResource(R.drawable.frame);
        consoleFrame.setPadding(dp(2), dp(2), dp(2), dp(2));
        LinearLayout.LayoutParams cf = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(210));
        consoleFrame.setLayoutParams(cf);
        ImageView termIcon = new ImageView(this);
        icon(termIcon, "terminal", "#96c79c");
        LinearLayout.LayoutParams ti = new LinearLayout.LayoutParams(dp(16), dp(16));
        ti.setMargins(dp(8), dp(6), 0, 0);
        termIcon.setLayoutParams(ti);
        consoleFrame.addView(termIcon);
        logScroll = new ScrollView(this);
        logScroll.setBackgroundColor(Color.parseColor("#070a07"));
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        log = new TextView(this);
        log.setTypeface(Typeface.MONOSPACE);
        log.setTextSize(11);
        log.setTextColor(Color.parseColor("#94d69c"));
        log.setMovementMethod(new ScrollingMovementMethod());
        log.setPadding(dp(10), dp(8), dp(10), dp(10));
        log.setText("[boot] console ready\n[boot] defaults loaded\n");
        logScroll.addView(log);
        consoleFrame.addView(logScroll);
        root.addView(consoleFrame);

        successCard = new LinearLayout(this);
        successCard.setOrientation(LinearLayout.VERTICAL);
        successCard.setBackgroundResource(R.drawable.plate);
        successCard.setPadding(dp(2), dp(2), dp(2), dp(2));
        LinearLayout.LayoutParams sc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sc.setMargins(0, dp(14), 0, 0);
        successCard.setLayoutParams(sc);
        successCard.setVisibility(View.GONE);
        LinearLayout innerSuccess = new LinearLayout(this);
        innerSuccess.setOrientation(LinearLayout.HORIZONTAL);
        innerSuccess.setGravity(Gravity.CENTER_VERTICAL);
        innerSuccess.setPadding(dp(10), dp(10), dp(10), dp(10));
        successCard.addView(innerSuccess);
        LinearLayout txtCol = new LinearLayout(this);
        txtCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tc = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        txtCol.setLayoutParams(tc);
        txtCol.addView(heading("SSH ACCESS", 11, Color.parseColor("#d8b97c")));
        sshText = new TextView(this);
        sshText.setTypeface(Typeface.MONOSPACE);
        sshText.setTextSize(13);
        sshText.setTextColor(Color.parseColor("#f1eadc"));
        sshText.setText(getString(R.string.ssh_hint));
        txtCol.addView(sshText);
        innerSuccess.addView(txtCol);
        ImageButton copy = new ImageButton(this);
        icon(copy, "copy", "#e8e3d5");
        copy.setBackgroundColor(Color.parseColor("#2e2c28"));
        copy.setPadding(dp(14), dp(14), dp(14), dp(14));
        copy.setContentDescription(getString(R.string.copy_desc));
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("ssh", sshLine));
                logLine("[ui] ssh command copied");
            } else if (cm == null) {
                logLine("[ui] clipboard unavailable");
            }
        });
        innerSuccess.addView(copy);
        root.addView(successCard);

        ledCard = new LinearLayout(this);
        ledCard.setOrientation(LinearLayout.VERTICAL);
        ledCard.setBackgroundResource(R.drawable.plate);
        ledCard.setPadding(dp(2), dp(2), dp(2), dp(2));
        LinearLayout.LayoutParams lc = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lc.setMargins(0, dp(14), 0, 0);
        ledCard.setLayoutParams(lc);
        ledCard.setVisibility(View.GONE);
        LinearLayout ledInner = new LinearLayout(this);
        ledInner.setOrientation(LinearLayout.VERTICAL);
        ledInner.setPadding(dp(10), dp(10), dp(10), dp(12));
        ledCard.addView(ledInner);
        ledInner.addView(plateHeader("LED TEST", "lightbulb"));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(12), 0, dp(8));
        ledInner.addView(row);
        final Swatch[] swatches = new Swatch[Lamp.PRESETS.length];
        for (int i = 0; i < Lamp.PRESETS.length; i = i + 1) {
            final int idx = i;
            Swatch sw = new Swatch(Lamp.PRESETS[i]);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(36), dp(36));
            sp.setMargins(dp(3), 0, dp(3), 0);
            sw.setLayoutParams(sp);
            sw.setOnClickListener(v -> {
                for (int j = 0; j < swatches.length; j = j + 1) {
                    if (j == idx) {
                        swatches[j].mark(true);
                    } else {
                        swatches[j].mark(false);
                    }
                }
                logLine("[ui] preset " + (idx + 1));
                setLed(Lamp.PRESETS[idx]);
            });
            swatches[i] = sw;
            row.addView(sw);
        }

        Lamp.Wheel wheel = new Lamp.Wheel(this);
        int wheelSize = dp(250);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(wheelSize, wheelSize);
        wp.gravity = Gravity.CENTER;
        wp.setMargins(0, dp(8), 0, dp(6));
        wheel.setLayoutParams(wp);
        wheel.setPick(argb -> {
            for (int j = 0; j < swatches.length; j = j + 1) {
                if (Color.red(swatches[j].col) == Color.red(argb)
                        && Color.green(swatches[j].col) == Color.green(argb)
                        && Color.blue(swatches[j].col) == Color.blue(argb)) {
                    swatches[j].mark(true);
                } else {
                    swatches[j].mark(false);
                }
            }
            logLine(String.format(Locale.ROOT, "[ui] wheel #%06X", argb & 0xffffff));
            setLed(argb);
        });
        ledInner.addView(wheel);

        ImageButton off = new ImageButton(this);
        icon(off, "power", "#f2ece0");
        off.setBackgroundColor(Color.parseColor("#3a1b18"));
        off.setContentDescription(getString(R.string.off_desc));
        off.setPadding(dp(18), dp(12), dp(18), dp(12));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(dp(64), dp(52));
        op.gravity = Gravity.CENTER;
        ledInner.addView(off, op);
        off.setOnClickListener(v -> {
            for (int j = 0; j < swatches.length; j = j + 1) {
                swatches[j].mark(false);
            }
            logLine("[ui] led off");
            setLed(Color.BLACK);
        });
        root.addView(ledCard);

        setContentView(outer);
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
                    } else if (!won) {
                        logLine("[ui] unlock did not complete");
                    } else {
                        logLine("[ui] unreachable state");
                    }
                } catch (Exception e) {
                    logLine("[ui] error :: " + e);
                } finally {
                    busy[0] = false;
                    if (rig == null) {
                        logLine("[ui] rig was null");
                    }
                }
            }).start();
        }
    }
}
