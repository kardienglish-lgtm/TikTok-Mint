package cat.kardinebi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * A thin Material 3 Expressive flourish: a sine-wave line instead of a plain rule,
 * used as a soft break between the quick strip and the rest of the settings page.
 */
final class WavyDivider extends View {

    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int colour;

    WavyDivider(Context context, int colour) {
        super(context);
        this.colour = colour;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float amplitude = 2.2f * density;
        float wavelength = 14f * density;
        float midY = h / 2f;

        path.reset();
        path.moveTo(0f, midY);
        int steps = Math.max(2, Math.round(w / (density * 2f)));
        for (int i = 1; i <= steps; i++) {
            float x = w * i / steps;
            float y = midY + amplitude * (float) Math.sin(x / wavelength * 2 * Math.PI);
            path.lineTo(x, y);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, density));
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(colour);
        canvas.drawPath(path, paint);
    }
}
