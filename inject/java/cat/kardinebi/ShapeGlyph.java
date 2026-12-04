package cat.kardinebi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/**
 * A small preview of one AvatarShape.unit() path, scaled to fill the view. Used in the
 * profile-shapes type picker so each tile shows the shape it will draw, not just its name.
 */
final class ShapeGlyph extends View {
    // -1 (random) is shown as this one shape, rather than any name it could land on
    private static final int SQUIRCLE_INDEX = 2; // AvatarShape.ALL[2] == "squircle"
    private final int shapeIndex;
    private final int colour;
    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ShapeGlyph(Context context, int shapeIndex, int colour) {
        super(context);
        this.shapeIndex = shapeIndex;
        this.colour = colour == 0 ? Color.GRAY : colour;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        // -1 means "random": shown as a soft rounded square standing in for the mix
        Path unit = AvatarShape.unit(shapeIndex < 0 ? SQUIRCLE_INDEX : shapeIndex);
        path.set(unit);
        Matrix m = new Matrix();
        float radius = Math.min(w, h) / 2f * 0.86f;
        m.postScale(radius, radius);
        m.postTranslate(w / 2f, h / 2f);
        path.transform(m);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colour);
        canvas.drawPath(path, paint);
    }
}
