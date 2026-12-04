package cat.kardinebi;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Mint's custom Material 3 Expressive switch.
 *
 * Unlike the previous floating status glyph, this is a complete control: a
 * tonal capsule, a travelling thumb, and a small ten-petal bloom that resolves
 * into a checkmark when enabled. The value remains owned by the setting row;
 * this view only presents and reports the user's interaction.
 */
public final class M3Switch extends View {
    public static final long ANIMATION_DURATION_MS = 360L;

    public interface OnChanged {
        void onChanged(boolean checked);
    }

    private static final float TRACK_WIDTH = 52f;
    private static final float TRACK_HEIGHT = 32f;
    private static final float VIEW_WIDTH = 64f;
    private static final float VIEW_HEIGHT = 44f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF track = new RectF();

    private int accent = 0xFF83B987;
    private int surface = 0xFF1B231C;
    private int foreground = 0xFFE2E9DF;
    private int trackOff = 0xFF3C463E;
    private int trackOn = 0xFF83B987; // set to the second accent in the constructor below
    private int outlineOff = 0xFF8C9A8D;
    private int thumbOff = 0xFFD2DCD0;
    private int thumbOn = 0xFF142016;
    private boolean checked;
    private float position;
    private OnChanged listener;
    private ValueAnimator animator;
    private boolean interruptingAnimation;
    private float downX, downY, positionAtDown;
    private boolean dragging;

    public M3Switch(Context context) {
        super(context);
        setClickable(true);
        setFocusable(true);
        setWillNotDraw(false);
        updatePalette();
    }

    /** Values are taken from Mint's independent Material 3 palette. */
    public void colours(int accentColour, int mutedColour, int surfaceColour) {
        accent = accentColour;
        surface = surfaceColour;
        foreground = mutedColour;
        updatePalette();
        invalidate();
    }

    private void updatePalette() {
        trackOff = mix(surface, foreground, 0.12f);
        outlineOff = mix(surface, foreground, 0.55f);
        thumbOff = mix(surface, foreground, 0.72f);
        trackOn = accent;
        thumbOn = contrast(accent);
    }

    public void setChecked(boolean value) {
        setChecked(value, false);
    }

    public void setChecked(boolean value, boolean animate) {
        if (checked == value && position == (value ? 1f : 0f)) return;
        cancelAnimatorKeepingPosition();
        checked = value;
        if (!animate || !Motion.enabled(getContext())) {
            position = value ? 1f : 0f;
            invalidate();
            return;
        }
        animateTo(value ? 1f : 0f);
    }

    private void animateTo(float target) {
        cancelAnimatorKeepingPosition();
        animator = ValueAnimator.ofFloat(position, target);
        animator.setDuration(ANIMATION_DURATION_MS);
        animator.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f));
        animator.addUpdateListener(value -> {
            position = (Float) value.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (!interruptingAnimation && animation == animator) {
                    position = checked ? 1f : 0f;
                    animator = null;
                    invalidate();
                }
            }
        });
        animator.start();
    }

    private void cancelAnimatorKeepingPosition() {
        if (animator == null) return;
        interruptingAnimation = true;
        animator.cancel();
        animator = null;
        interruptingAnimation = false;
    }

    public boolean isChecked() { return checked; }

    public void setOnChanged(OnChanged value) { listener = value; }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancelAnimatorKeepingPosition();
                downX = event.getX();
                downY = event.getY();
                positionAtDown = position;
                dragging = false;
                setPressed(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (!dragging && Math.abs(dx) > dp(5) && Math.abs(dx) > Math.abs(dy)) dragging = true;
                if (dragging) {
                    float travel = Math.max(1f, dp(TRACK_WIDTH - TRACK_HEIGHT));
                    position = clamp(positionAtDown + dx / travel, 0f, 1f);
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                dragging = false;
                setChecked(checked, true);
                return true;
            case MotionEvent.ACTION_UP:
                boolean inside = event.getX() >= 0 && event.getX() < getWidth()
                        && event.getY() >= 0 && event.getY() < getHeight();
                setPressed(false);
                if (inside) {
                    if (dragging) commit(event.getX() >= getWidth() / 2f);
                    else performClick();
                } else setChecked(checked, true);
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    private void commit(boolean value) {
        boolean changed = checked != value;
        setChecked(value, true);
        if (changed && listener != null) listener.onChanged(checked);
        super.performClick();
    }

    @Override public boolean performClick() {
        if (!isEnabled()) return false;
        boolean next = !checked;
        setChecked(next, true);
        if (listener != null) listener.onChanged(checked);
        super.performClick();
        return true;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.Switch");
        info.setCheckable(true);
        info.setChecked(checked);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(resolveSize(dp(VIEW_WIDTH), widthSpec), resolveSize(dp(VIEW_HEIGHT), heightSpec));
    }

    /** Material 3 switch: 52 x 32 dp track, a 16 dp thumb off and a 24 dp thumb with a check on. */
    private void drawPlain(Canvas canvas) {
        float w = dp(SettingsTokens.SWITCH_WIDTH_DP), h = dp(SettingsTokens.SWITCH_HEIGHT_DP);
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float left = cx - w / 2f, top = cy - h / 2f;
        track.set(left, top, left + w, top + h);
        float radius = h / 2f;
        boolean on = position > 0.5f;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? accent : trackOff);
        canvas.drawRoundRect(track, radius, radius, paint);
        if (!on) {
            float half = dp(SettingsTokens.SWITCH_OUTLINE_DP) / 2f;
            track.inset(half, half);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(SettingsTokens.SWITCH_OUTLINE_DP));
            paint.setColor(outlineOff);
            canvas.drawRoundRect(track, radius - half, radius - half, paint);
            track.inset(-half, -half);
            paint.setStyle(Paint.Style.FILL);
        }
        float travelLeft = left + radius, travelRight = left + w - radius;
        float thumbX = travelLeft + (travelRight - travelLeft) * position;
        float thumbR = dp(on ? SettingsTokens.SWITCH_THUMB_ON_DP : SettingsTokens.SWITCH_THUMB_OFF_DP) / 2f;
        paint.setColor(on ? 0xFFFFFFFF : thumbOff);
        canvas.drawCircle(thumbX, cy, thumbR, paint);
        if (on) {
            float k = thumbR * 0.5f;
            android.graphics.Path check = new android.graphics.Path();
            check.moveTo(thumbX - k, cy);
            check.lineTo(thumbX - k * 0.3f, cy + k * 0.7f);
            check.lineTo(thumbX + k, cy - k * 0.6f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(accent);
            canvas.drawPath(check, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setStrokeCap(Paint.Cap.BUTT);
        }
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (PlainStyle.on(getContext())) {
            drawPlain(canvas);
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float width = dp(TRACK_WIDTH), height = dp(TRACK_HEIGHT);
        float left = cx - width / 2f, top = cy - height / 2f;
        track.set(left, top, left + width, top + height);
        float eased = position * position * (3f - 2f * position);
        float radius = height / 2f;
        float thumbX = left + radius + (width - height) * position;

        // Material 3 state layer: a 40 dp circle of the thumb's colour at 12 %,
        // shown only while the control is touched or has the focus.
        if (isPressed() || isFocused()) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(checked ? thumbOn : foreground, 0x1F));
            canvas.drawCircle(thumbX, cy, Math.max(dp(20f), radius + dp(4f)), paint);
        }

        // The track: filled with the accent when on, a quiet surface when off.
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(blend(trackOff, trackOn, eased));
        canvas.drawRoundRect(track, radius, radius, paint);

        // Off, the track is outlined; the outline fades as the fill arrives.
        if (eased < 1f) {
            float stroke = Math.max(1f, 2f * density * (1f - eased));
            track.inset(stroke / 2f, stroke / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(withAlpha(outlineOff, Math.round(255f * (1f - eased))));
            canvas.drawRoundRect(track, radius - stroke / 2f, radius - stroke / 2f, paint);
            track.inset(-stroke / 2f, -stroke / 2f);
            paint.setStyle(Paint.Style.FILL);
        }

        // The thumb grows from 16 dp to 24 dp, as in the Material 3 spec.
        float thumbRadius = dp(8f + 4f * eased);
        paint.setColor(blend(thumbOff, thumbOn, eased));
        canvas.drawCircle(thumbX, cy, thumbRadius, paint);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }

    private static int contrast(int colour) {
        float luma = (0.299f * Color.red(colour) + 0.587f * Color.green(colour)
                + 0.114f * Color.blue(colour)) / 255f;
        return luma > 0.57f ? 0xFF172018 : 0xFFF8FFF5;
    }

    private static int mix(int from, int to, float amount) {
        return blend(from, to, clamp(amount, 0f, 1f));
    }

    private static int blend(int from, int to, float amount) {
        float t = clamp(amount, 0f, 1f);
        return Color.argb(
                Math.round(Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * t),
                Math.round(Color.red(from) + (Color.red(to) - Color.red(from)) * t),
                Math.round(Color.green(from) + (Color.green(to) - Color.green(from)) * t),
                Math.round(Color.blue(from) + (Color.blue(to) - Color.blue(from)) * t));
    }

    private static int withAlpha(int colour, int alpha) {
        return (colour & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }
}
