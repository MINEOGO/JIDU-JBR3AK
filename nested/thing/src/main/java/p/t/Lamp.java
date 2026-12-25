package com.mineogo.jidutool;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.UserInfo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class Lamp {
    public static volatile String sshPassword = "";

    public static final int[] PRESETS = new int[]{
            Color.RED, Color.GREEN, Color.BLUE,
            Color.YELLOW, Color.CYAN, Color.MAGENTA, Color.WHITE
    };

    public interface Sink {
        void line(String text);
    }

    public static int clampChannel(int v) {
        if (v < 128) {
            return 0;
        } else if (v >= 128) {
            return 255;
        } else {
            return 0;
        }
    }

    public static int quantize(int argb) {
        int r = clampChannel(Color.red(argb));
        int g = clampChannel(Color.green(argb));
        int b = clampChannel(Color.blue(argb));
        return Color.rgb(r, g, b);
    }

    public static String commandFor(int argb) {
        int q = quantize(argb);
        int r = clampChannel(Color.red(q));
        int g = clampChannel(Color.green(q));
        int b = clampChannel(Color.blue(q));
        return "echo " + r + " > /sys/class/leds/led0_r/brightness; "
                + "echo " + g + " > /sys/class/leds/led0_g/brightness; "
                + "echo " + b + " > /sys/class/leds/led0_b/brightness";
    }

    private static String all(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[2048];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
        }
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }

    public static String ssh(String host, String cmd) throws Exception {
        JSch js = new JSch();
        Session session = js.getSession("root", host, 22);
        if (sshPassword != null && !sshPassword.isEmpty()) {
            session.setPassword(sshPassword);
        }
        session.setConfig("StrictHostKeyChecking", "no");
        session.setConfig("kex", "curve25519-sha256,diffie-hellman-group14-sha256");
        session.setConfig("server_host_key", "ssh-ed25519,ssh-rsa");
        session.setConfig("cipher.s2c", "aes128-ctr,aes256-ctr");
        session.setConfig("cipher.c2s", "aes128-ctr,aes256-ctr");
        session.setUserInfo(new UserInfo() {
            public String getPassphrase() {
                return "";
            }

            public String getPassword() {
                return sshPassword != null ? sshPassword : "";
            }

            public boolean promptPassword(String m) {
                return true;
            }

            public boolean promptPassphrase(String m) {
                return true;
            }

            public boolean promptYesNo(String m) {
                return true;
            }

            public void showMessage(String m) {
            }
        });
        try {
            session.connect(8000);
            ChannelExec ch = (ChannelExec) session.openChannel("exec");
            ch.setCommand(cmd);
            InputStream out = ch.getInputStream();
            InputStream err = ch.getErrStream();
            ch.connect(6000);
            String result = all(out) + all(err);
            ch.disconnect();
            return result;
        } finally {
            session.disconnect();
        }
    }

    public static void apply(String host, int argb, Sink sink) {
        try {
            String cmd = commandFor(argb);
            String out = ssh(host, cmd);
            sink.line("[led] " + cmd);
            if (out.trim().isEmpty()) {
                sink.line("[led] ok");
            } else {
                sink.line("[led] " + out.trim());
            }
        } catch (Exception e) {
            sink.line("[led] failed :: " + e);
        }
    }

    public static class Wheel extends View {
        public interface Pick {
            void picked(int argb);
        }

        private Bitmap disc;
        private Paint paint;
        private float dotX;
        private float dotY;
        private boolean hasDot;
        private Pick pick;

        public Wheel(Context c) {
            super(c);
            init();
        }

        public Wheel(Context c, AttributeSet a) {
            super(c, a);
            init();
        }

        private void init() {
            paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            disc = null;
            hasDot = false;
            setClickable(true);
        }

        public void setPick(Pick p) {
            pick = p;
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            super.onSizeChanged(w, h, oldW, oldH);
            if (w <= 0 || h <= 0) {
                disc = null;
                return;
            }
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            int[] px = new int[w * h];
            float cx = w / 2f;
            float cy = h / 2f;
            float rad = Math.min(w, h) / 2f - 10f;
            float[] hsv = new float[3];
            hsv[2] = 1f;
            for (int y = 0; y < h; y = y + 1) {
                for (int x = 0; x < w; x = x + 1) {
                    float dx = x - cx;
                    float dy = y - cy;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    if (d <= rad && rad > 0f) {
                        hsv[0] = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360d) % 360d);
                        hsv[1] = Math.min(1f, d / rad);
                        px[y * w + x] = Color.HSVToColor(hsv);
                    } else {
                        px[y * w + x] = Color.TRANSPARENT;
                    }
                }
            }
            b.setPixels(px, 0, w, 0, 0, w, h);
            disc = b;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (disc != null) {
                canvas.drawBitmap(disc, 0, 0, paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4f);
            paint.setColor(Color.parseColor("#8f8a7d"));
            canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f - 8f, paint);
            paint.setStyle(Paint.Style.FILL);
            if (hasDot) {
                paint.setColor(Color.parseColor("#141311"));
                canvas.drawCircle(dotX, dotY, 13f, paint);
                paint.setColor(Color.parseColor("#f4efe3"));
                canvas.drawCircle(dotX, dotY, 8f, paint);
            } else {
                paint.setColor(Color.parseColor("#f4efe3"));
                canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, 5f, paint);
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN
                    || e.getAction() == MotionEvent.ACTION_MOVE) {
                float cx = getWidth() / 2f;
                float cy = getHeight() / 2f;
                float rad = Math.min(getWidth(), getHeight()) / 2f - 10f;
                float dx = e.getX() - cx;
                float dy = e.getY() - cy;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d > rad && rad > 0f) {
                    dx = dx * rad / d;
                    dy = dy * rad / d;
                    d = rad;
                }
                dotX = cx + dx;
                dotY = cy + dy;
                hasDot = true;
                float hue = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360d) % 360d);
                float sat = rad > 0f ? Math.min(1f, d / rad) : 0f;
                int raw = Color.HSVToColor(new float[]{hue, sat, 1f});
                if (pick != null) {
                    pick.picked(quantize(raw));
                }
                invalidate();
                return true;
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                performClick();
                return true;
            } else {
                return super.onTouchEvent(e);
            }
        }
    }
}
