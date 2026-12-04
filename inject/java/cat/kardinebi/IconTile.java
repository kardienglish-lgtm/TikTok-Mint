package cat.kardinebi;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * One icon in the picker: the picture inside a shape, with an outline when chosen.
 *
 * The picture is drawn at its own size inside the tile, never enlarged. The
 * shape is a rounded square, or one of the Material 3 shapes once a change
 * has been made (see IconGrid).
 */
final class IconTile extends View {

    private final Bitmap picture;
    private final boolean chosen;
    private final int kind;
    private final int accent;
    private final int fill;
    private final float pad;
    private final float ring;
    private final Path shape = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float scale = 1f;

    IconTile(Context context, Bitmap picture, boolean chosen, int kind, int accent, int fill) {
        super(context);
        this.picture = picture;
        this.chosen = chosen;
        this.kind = kind;
        this.accent = accent;
        this.fill = fill;
        float density = context.getResources().getDisplayMetrics().density;
        this.pad = 6 * density;
        this.ring = 3 * density;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        canvas.save();
        canvas.scale(scale, scale, w / 2f, h / 2f);

        float size = Math.min(w, h);
        float left = (w - size) / 2f + pad;
        float top = (h - size) / 2f + pad;
        float inner = size - 2 * pad;
        RectF box = new RectF(left, top, left + inner, top + inner);

        shape.reset();
        if (kind < 0) {
            float corner = inner * 0.22f;
            shape.addRoundRect(box, corner, corner, Path.Direction.CW);
        } else {
            Expressive.shape(shape, kind, box.centerX(), box.centerY(), inner / 2f, 1f, 0f);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        canvas.drawPath(shape, paint);

        if (picture != null) {
            canvas.save();
            canvas.clipPath(shape);
            // the whole picture at the tile's own size: a plain fit, nothing zoomed
            canvas.drawBitmap(picture, null, box, paint);
            canvas.restore();
        }

        if (chosen) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(ring);
            paint.setColor(accent == 0 ? Color.WHITE : accent);
            canvas.drawPath(shape, paint);
        }
        canvas.restore();
    }

    /** Picked: the tile springs up and settles, so the change is seen. */
    void pop() {
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofFloat(0.84f, 1f);
        animator.setInterpolator(new android.view.animation.OvershootInterpolator(2.2f));
        animator.setDuration(420L);
        animator.addUpdateListener(a -> {
            scale = (Float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }
}
