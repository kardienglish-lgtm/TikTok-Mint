package cat.kardinebi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * Slider in the Material 3 Expressive style: the part of the track that is
 * taken is a wave, the rest is straight. The wave moves all the time, and it
 * bends faster while the thumb is dragged. Value 0..100.
 */
final class WavySlider extends View {

    interface Change {
        void on(int value);
    }

    private final float density;
    private final Paint active = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactive = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wave = new Path();
    private int value;
    private final Change listener;
    private float phase;
    private long last;
    private float bend;

    WavySlider(Context context, int initial, Change listener) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        value = Math.max(0, Math.min(100, initial));
        this.listener = listener;
        active.setStyle(Paint.Style.STROKE);
        active.setStrokeWidth(dp(4));
        active.setStrokeCap(Paint.Cap.ROUND);
        active.setColor(Accent.colour());
        inactive.setStyle(Paint.Style.STROKE);
        inactive.setStrokeWidth(dp(4));
        inactive.setStrokeCap(Paint.Cap.ROUND);
        inactive.setColor(0x33888888);
        thumb.setStyle(Paint.Style.FILL);
        thumb.setColor(Accent.colour());
    }

    private float dp(float v) {
        return v * density;
    }

    @Override protected void onDraw(Canvas canvas) {
        long now = System.currentTimeMillis();
        if (last != 0) phase += (now - last) * 0.008f + bend;
        last = now;
        bend *= 0.9f;

        float y = getHeight() / 2f;
        float left = dp(12), right = getWidth() - dp(12);
        float x = left + (right - left) * value / 100f;

        wave.rewind();
        float amp = dp(3), length = dp(18);
        wave.moveTo(left, y);
        for (float px = left; px <= x; px += dp(2)) {
            double angle = (px - left) / length * 2 * Math.PI + phase;
            wave.lineTo(px, y + (float) Math.sin(angle) * amp);
        }
        canvas.drawPath(wave, active);
        canvas.drawLine(x, y, right, y, inactive);
        canvas.drawCircle(x, y, dp(10), thumb);
        postInvalidateOnAnimation();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        float left = dp(12), right = getWidth() - dp(12);
        int next = Math.round((event.getX() - left) / (right - left) * 100f);
        next = Math.max(0, Math.min(100, next));
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP) {
            if (action == MotionEvent.ACTION_MOVE) bend = 0.02f;
            if (next != value) {
                value = next;
                invalidate();
                if (listener != null) listener.on(value);
            }
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
    }
}
