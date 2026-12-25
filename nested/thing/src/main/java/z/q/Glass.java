package com.mineogo.jidutool;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight native Liquid Glass styling primitives and real-data animated bar graphs.
 * Uses layered translucent fills, top specular hairlines, and ambient gradients instead of
 * expensive per-view RenderEffect blur passes so scrolling stays smooth at 60 FPS.
 */
public final class Glass {
    // Restrained midnight-blue / dark navy palette
    public static final int BG_DEEP = Color.parseColor("#070B14");
    public static final int BG_MID = Color.parseColor("#0B1222");
    public static final int BG_AMBIENT = Color.parseColor("#111B33");

    public static final int GLASS_FILL = Color.argb(148, 22, 32, 56);
    public static final int GLASS_FILL_STRONG = Color.argb(196, 18, 27, 48);
    public static final int GLASS_FILL_SUBTLE = Color.argb(96, 26, 38, 66);
    public static final int GLASS_DOCK_FILL = Color.argb(214, 15, 22, 40);
    public static final int GLASS_TERM_FILL = Color.argb(228, 7, 11, 20);

    public static final int GLASS_BORDER = Color.argb(46, 210, 226, 255);
    public static final int GLASS_BORDER_BRIGHT = Color.argb(82, 225, 236, 255);
    public static final int GLASS_SPECULAR = Color.argb(44, 255, 255, 255);

    public static final int TEXT_PRIMARY = Color.parseColor("#F1F5FF");
    public static final int TEXT_SECONDARY = Color.parseColor("#A3B1CC");
    public static final int TEXT_MUTED = Color.parseColor("#6D7D9E");

    public static final int ACCENT_ICE = Color.parseColor("#7AB8FF");
    public static final int ACCENT_MINT = Color.parseColor("#6EE7B7");
    public static final int ACCENT_AMBER = Color.parseColor("#FCD34D");
    public static final int ACCENT_CORAL = Color.parseColor("#F87171");
    public static final int ACCENT_VIOLET = Color.parseColor("#A78BFA");

    private Glass() {
    }

    public static int dp(Context ctx, int value) {
        return (int) (value * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** Ambient midnight-blue backdrop with soft radial light pools. */
    public static Drawable ambientBackdrop() {
        GradientDrawable base = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.parseColor("#0A1224"), Color.parseColor("#070B14"), Color.parseColor("#05080F")}
        );
        GradientDrawable glowTop = new GradientDrawable();
        glowTop.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowTop.setGradientCenter(0.18f, 0.08f);
        glowTop.setGradientRadius(900f);
        glowTop.setColors(new int[]{Color.argb(58, 70, 128, 220), Color.TRANSPARENT});

        GradientDrawable glowBottom = new GradientDrawable();
        glowBottom.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowBottom.setGradientCenter(0.85f, 0.88f);
        glowBottom.setGradientRadius(820f);
        glowBottom.setColors(new int[]{Color.argb(40, 88, 110, 210), Color.TRANSPARENT});

        return new LayerDrawable(new Drawable[]{base, glowTop, glowBottom});
    }

    /** Layered translucent glass panel with MintID-inspired directional rim highlight. */
    public static Drawable panel(Context ctx, int fillColor, int borderColor, int radiusDp) {
        return new RimGlassDrawable(dp(ctx, radiusDp), fillColor, dp(ctx, 1));
    }

    /** Custom drawable rendering crisp dark glass with a directional specular rim (no washed-out fog). */
    public static class RimGlassDrawable extends Drawable {
        private final float radius;
        private final int fillColor;
        private final float strokeW;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        public RimGlassDrawable(float radiusPx, int fillColor, float strokePx) {
            this.radius = radiusPx;
            this.fillColor = fillColor;
            this.strokeW = Math.max(1f, strokePx);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(fillColor);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(this.strokeW);
        }

        @Override
        public void draw(Canvas canvas) {
            float half = strokeW / 2f;
            rect.set(getBounds().left + half, getBounds().top + half, getBounds().right - half, getBounds().bottom - half);
            if (rect.width() <= 0 || rect.height() <= 0) return;

            canvas.drawRoundRect(rect, radius, radius, fillPaint);

            // Directional specular rim: bright top-left, quiet middle, soft bottom-right catchlight
            rimPaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    new int[]{
                            Color.argb(82, 255, 255, 255),
                            Color.argb(20, 210, 226, 255),
                            Color.argb(14, 180, 200, 240),
                            Color.argb(46, 255, 255, 255)
                    },
                    new float[]{0f, 0.35f, 0.7f, 1f},
                    Shader.TileMode.CLAMP
            ));
            canvas.drawRoundRect(rect, radius, radius, rimPaint);
            rimPaint.setShader(null);
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** Capsule-shaped pill background for status badges, chips, and dock indicator. */
    public static Drawable pill(Context ctx, int fillColor, int borderColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setStroke(Math.max(1, dp(ctx, 1)), borderColor);
        return gd;
    }

    /** Softly tinted status pill matching a semantic accent color. */
    public static Drawable statusPill(Context ctx, int accent) {
        int fill = Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent));
        int stroke = Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent));
        return pill(ctx, fill, stroke, 99);
    }

    /** Subtle tactile press feedback without heavy ripples. */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressScale(View view) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.97f).scaleY(0.97f).alpha(0.88f).setDuration(90).start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(140).setInterpolator(new DecelerateInterpolator()).start();
            }
            return false;
        });
    }

    /**
     * Smooth, rounded-bar native analytics graph connected to real router telemetry.
     * Supports animated value transitions and touch-to-inspect readouts.
     */
    public static class BarGraphView extends View {
        public interface OnInspectListener {
            void onInspect(int index, float value, String formatted);
        }

        private final List<Float> targetValues = new ArrayList<>();
        private final List<Float> renderValues = new ArrayList<>();
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        private int accentColor = ACCENT_ICE;
        private float maxValue = 100f;
        private String unit = "%";
        private boolean autoScale = false;
        private int selectedIndex = -1;
        private ValueAnimator animator;
        private OnInspectListener inspectListener;

        public BarGraphView(Context context) {
            super(context);
            trackPaint.setColor(Color.argb(30, 210, 226, 255));
            gridPaint.setColor(Color.argb(26, 210, 226, 255));
            gridPaint.setStrokeWidth(dp(context, 1) * 0.6f);
            labelPaint.setColor(TEXT_MUTED);
            labelPaint.setTextSize(dp(context, 9));
            highlightPaint.setColor(Color.argb(70, 255, 255, 255));
            highlightPaint.setStyle(Paint.Style.STROKE);
            highlightPaint.setStrokeWidth(dp(context, 1));
        }

        public void configure(int accentColor, float maxValue, String unit, boolean autoScale) {
            this.accentColor = accentColor;
            this.maxValue = Math.max(1f, maxValue);
            this.unit = unit != null ? unit : "";
            this.autoScale = autoScale;
            invalidate();
        }

        public void setOnInspectListener(OnInspectListener listener) {
            this.inspectListener = listener;
        }

        public void setData(List<Float> values) {
            List<Float> prev = new ArrayList<>(renderValues);
            targetValues.clear();
            if (values != null) {
                targetValues.addAll(values);
            }
            if (autoScale && !targetValues.isEmpty()) {
                float peak = 1f;
                for (float v : targetValues) {
                    if (v > peak) {
                        peak = v;
                    }
                }
                maxValue = peak * 1.18f;
            }
            if (animator != null && animator.isRunning()) {
                animator.cancel();
            }
            while (prev.size() < targetValues.size()) {
                prev.add(0f);
            }
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(380);
            animator.setInterpolator(new DecelerateInterpolator(2.0f));
            animator.addUpdateListener(a -> {
                float f = (float) a.getAnimatedValue();
                renderValues.clear();
                for (int i = 0; i < targetValues.size(); i++) {
                    float from = prev.get(i);
                    float to = targetValues.get(i);
                    renderValues.add(from + (to - from) * f);
                }
                invalidate();
            });
            animator.start();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float topPad = dp(getContext(), 6);
            float bottomPad = dp(getContext(), 16);
            float leftPad = dp(getContext(), 28);
            float rightPad = dp(getContext(), 4);
            float plotW = Math.max(1f, w - leftPad - rightPad);
            float plotH = Math.max(1f, h - topPad - bottomPad);

            // Subtle horizontal guide lines + axis labels
            for (int i = 0; i <= 2; i++) {
                float frac = i / 2f;
                float y = topPad + plotH * (1f - frac);
                canvas.drawLine(leftPad, y, w - rightPad, y, gridPaint);
                float tick = maxValue * frac;
                String lbl = autoScale
                        ? (tick >= 1024 ? String.format(Locale.ROOT, "%.0fK", tick / 1024f) : String.format(Locale.ROOT, "%.0f", tick))
                        : String.format(Locale.ROOT, "%.0f", tick);
                canvas.drawText(lbl, dp(getContext(), 2), y + dp(getContext(), 3), labelPaint);
            }

            int n = renderValues.size();
            if (n == 0) {
                labelPaint.setColor(TEXT_MUTED);
                canvas.drawText("Waiting for live router data…", leftPad + dp(getContext(), 8), topPad + plotH / 2f, labelPaint);
                return;
            }

            float slot = plotW / n;
            float gap = Math.max(dp(getContext(), 2), slot * 0.28f);
            float barW = Math.max(dp(getContext(), 3), slot - gap);
            float rad = Math.min(dp(getContext(), 5), barW / 2f);

            int topColor = Color.argb(235, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));
            int botColor = Color.argb(55, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor));

            for (int i = 0; i < n; i++) {
                float v = Math.max(0f, renderValues.get(i));
                float ratio = Math.min(1f, v / maxValue);
                float barH = Math.max(dp(getContext(), 3), plotH * ratio);
                float x = leftPad + i * slot + gap / 2f;
                float y = topPad + (plotH - barH);

                // Track background
                rect.set(x, topPad, x + barW, topPad + plotH);
                canvas.drawRoundRect(rect, rad, rad, trackPaint);

                // Animated translucent bar fill
                rect.set(x, y, x + barW, topPad + plotH);
                barPaint.setShader(new LinearGradient(0, y, 0, topPad + plotH, topColor, botColor, Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, rad, rad, barPaint);

                if (i == selectedIndex) {
                    canvas.drawRoundRect(rect, rad, rad, highlightPaint);
                }
            }
            barPaint.setShader(null);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (targetValues.isEmpty()) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                float leftPad = dp(getContext(), 28);
                float plotW = Math.max(1f, getWidth() - leftPad - dp(getContext(), 4));
                int idx = (int) (((event.getX() - leftPad) / plotW) * targetValues.size());
                idx = Math.max(0, Math.min(targetValues.size() - 1, idx));
                if (idx != selectedIndex) {
                    selectedIndex = idx;
                    if (inspectListener != null) {
                        float val = targetValues.get(idx);
                        inspectListener.onInspect(idx, val, String.format(Locale.ROOT, "%.1f %s", val, unit).trim());
                    }
                    invalidate();
                }
                return true;
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                selectedIndex = -1;
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }
    }
}
