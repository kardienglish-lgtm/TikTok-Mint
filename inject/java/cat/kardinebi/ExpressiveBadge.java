package cat.kardinebi;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/**
 * A Material 3 Expressive icon badge: one of Expressive's eight blob shapes, filled
 * with a colour. The shape is picked from a seed (usually an icon name's hash), so the
 * same badge keeps the same shape across rebuilds instead of changing every time.
 */
final class ExpressiveBadge extends Drawable {
    private final int kind;
    private final int colour;
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ExpressiveBadge(int seed, int colour) {
        this.kind = Expressive.wrap(seed);
        this.colour = colour;
    }

    @Override
    public void draw(Canvas canvas) {
        android.graphics.Rect bounds = getBounds();
        float cx = bounds.exactCenterX();
        float cy = bounds.exactCenterY();
        float radius = Math.min(bounds.width(), bounds.height()) / 2f;
        path.reset();
        Expressive.shape(path, kind, cx, cy, radius, 0.86f, 0f);
        paint.setColor(colour);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(path, paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
