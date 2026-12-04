package cat.kardinebi;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The choice of the shape behind the create button, shown with examples:
 * each row draws its shape the way the button will look, in the accent colour.
 */
final class CreateShapePicker {

    private CreateShapePicker() {}

    static void show(Context context, Skin skin, Runnable changed) {
        final float density = context.getResources().getDisplayMetrics().density;
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        final Dialog[] box = new Dialog[1];
        for (int i = 0; i < NavBar.CREATE_SHAPE_NAMES.length; i++) {
            final int kind = i;
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int pad = Math.round(10 * density);
            row.setPadding(pad, pad, pad, pad);
            row.setClickable(true);
            row.addView(new Sample(context, kind), new LinearLayout.LayoutParams(
                    Math.round(56 * density), Math.round(56 * density)));
            TextView label = new TextView(context);
            label.setText(NavBar.CREATE_SHAPE_NAMES[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            label.setTextColor(skin.text);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginStart(Math.round(14 * density));
            row.addView(label, lp);
            row.setOnClickListener(v -> {
                NavBar.setCreateShape(context, kind);
                if (changed != null) changed.run();
                if (box[0] != null) box[0].dismiss();
            });
            column.addView(row);
        }
        box[0] = new ModDialog.Builder(context, skin).setTitle("Фигура кнопки +")
                .setView(column).setNegativeButton(Text.CANCEL, null).show();
    }

    /** One example: the create square in the given shape, drawn as the bar draws it. */
    static final class Sample extends View {
        private final int kind;
        private final Path path = new Path();
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);

        Sample(Context context, int kind) {
            super(context);
            this.kind = kind;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            // the sample is drawn well inside its cell: the shapes' tips reach the radius
            float half = Math.min(getWidth(), getHeight()) * 0.34f;
            canvas.save();
            canvas.translate(getWidth() / 2f, getHeight() / 2f);
            NavBar.drawCreateFace(canvas, path, fill, line, kind, Accent.colour(), half, 0f);
            canvas.restore();
        }
    }
}
