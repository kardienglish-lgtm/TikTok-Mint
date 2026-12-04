package cat.kardinebi;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/** Small, self-contained sketch pad. Strokes are kept in memory until exported. */
final class SketchPad {
    private SketchPad() {}

    private static final int[] COLOURS = {
            0xFF202420, 0xFF38C875, 0xFF9B6DFF, 0xFFEF476F,
            0xFFFFA62B, 0xFF3987FF, 0xFF00A6A6, 0xFFFFFFFF
    };
    private static final String[] NAMES = {"Чёрный", "Зелёный", "Фиолетовый", "Розовый", "Оранжевый", "Синий", "Бирюзовый", "Белый"};

    static void open(Activity activity, Skin skin) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(activity, 2), dp(activity, 2), dp(activity, 2), dp(activity, 2));

        TextView hint = new TextView(activity);
        hint.setText("Рисуй пальцем. Отмена и очистка не затрагивают галерею; сохранение создаёт PNG.");
        hint.setTextColor(skin.text);
        hint.setAlpha(.78f);
        hint.setTextSize(13);
        body.addView(hint, new LinearLayout.LayoutParams(-1, -2));

        DrawingView drawing = new DrawingView(activity, skin);
        LinearLayout.LayoutParams board = new LinearLayout.LayoutParams(-1, dp(activity, 300));
        board.topMargin = dp(activity, 10);
        board.bottomMargin = dp(activity, 10);
        body.addView(drawing, board);

        HorizontalScrollView paletteScroll = new HorizontalScrollView(activity);
        paletteScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout palette = new LinearLayout(activity);
        palette.setGravity(Gravity.CENTER_VERTICAL);
        palette.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < COLOURS.length; i++) {
            final int colour = COLOURS[i];
            TextView swatch = new TextView(activity);
            swatch.setContentDescription(NAMES[i]);
            swatch.setText(i == 0 ? "✓" : "");
            swatch.setGravity(Gravity.CENTER);
            swatch.setTextSize(16);
            swatch.setTextColor(colour == Color.WHITE ? Color.BLACK : Color.WHITE);
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            shape.setColor(colour);
            shape.setStroke(dp(activity, i == 1 ? 3 : 1), i == 1 ? Accent.colour() : ((skin.text & 0xFFFFFF) | 0x33000000));
            swatch.setBackground(shape);
            Motion.touch(swatch);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(activity, 34), dp(activity, 34));
            p.rightMargin = dp(activity, 8);
            palette.addView(swatch, p);
            swatch.setOnClickListener(v -> {
                drawing.setColour(colour);
                for (int j = 0; j < palette.getChildCount(); j++) {
                    TextView item = (TextView) palette.getChildAt(j);
                    item.setText(item == swatch ? "✓" : "");
                    item.setTextColor(COLOURS[j] == Color.WHITE ? Color.BLACK : Color.WHITE);
                }
            });
        }
        paletteScroll.addView(palette);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(activity, 42));
        body.addView(paletteScroll, scrollParams);

        LinearLayout widths = new LinearLayout(activity);
        widths.setGravity(Gravity.CENTER_VERTICAL);
        widths.setOrientation(LinearLayout.HORIZONTAL);
        addTool(activity, widths, skin, "Тонко", () -> drawing.setStrokeWidth(dp(activity, 3)));
        addTool(activity, widths, skin, "Средне", () -> drawing.setStrokeWidth(dp(activity, 7)));
        addTool(activity, widths, skin, "Толсто", () -> drawing.setStrokeWidth(dp(activity, 13)));
        body.addView(widths, new LinearLayout.LayoutParams(-1, dp(activity, 46)));

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        addTool(activity, actions, skin, "↶ Отмена", drawing::undo);
        addTool(activity, actions, skin, "Очистить", drawing::clear);
        addTool(activity, actions, skin, "Сохранить PNG", () -> save(activity, drawing));
        body.addView(actions, new LinearLayout.LayoutParams(-1, dp(activity, 48)));

        Panel.with(activity, skin, "Рисовалка · Material 3")
                .text("Простой эскизник внутри Mint. Полотно и кисти работают локально.")
                .view(body)
                .quiet("Закрыть", null)
                .show();
    }

    private static void addTool(Activity activity, LinearLayout row, Skin skin, String label, Runnable action) {
        TextView button = new TextView(activity);
        button.setText(label);
        button.setGravity(Gravity.CENTER);
        button.setTextSize(12);
        button.setTextColor(skin.text);
        button.setPadding(dp(activity, 8), dp(activity, 4), dp(activity, 8), dp(activity, 4));
        button.setBackground(Expressive.tile(activity, (skin.text & 0xFFFFFF) | 0x12000000,
                (Accent.colour() & 0xFFFFFF) | 0x33000000, dp(activity, 16), dp(activity, 16), dp(activity, 9)));
        Motion.touch(button);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
        p.leftMargin = dp(activity, 3);
        p.rightMargin = dp(activity, 3);
        row.addView(button, p);
        button.setOnClickListener(v -> { if (action != null) action.run(); });
    }

    private static void save(Activity activity, DrawingView drawing) {
        if (drawing.getWidth() < 2 || drawing.getHeight() < 2) {
            Toast.makeText(activity, "Полотно ещё не готово", Toast.LENGTH_SHORT).show();
            return;
        }
        Bitmap bitmap = Bitmap.createBitmap(drawing.getWidth(), drawing.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            Canvas output = new Canvas(bitmap);
            drawing.draw(output);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) throw new IllegalStateException("PNG encoding failed");
            String path = Gallery.save(activity, bytes.toByteArray(), "Mint_Sketch_" + System.currentTimeMillis() + ".png", "image/png");
            Toast.makeText(activity, path == null ? "Не удалось сохранить изображение" : "Сохранено в Pictures/TikTok Mint", Toast.LENGTH_LONG).show();
        } catch (Throwable error) {
            Diary.note("sketch export: " + error.getClass().getSimpleName());
            Toast.makeText(activity, "Не удалось сохранить PNG", Toast.LENGTH_LONG).show();
        } finally { bitmap.recycle(); }
    }

    private static int dp(Activity a, float value) { return Math.round(value * a.getResources().getDisplayMetrics().density); }

    private static final class Stroke {
        final Path path = new Path();
        final int colour;
        final float width;
        Stroke(int colour, float width) { this.colour=colour; this.width=width; }
    }

    private static final class DrawingView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final List<Stroke> strokes = new ArrayList<Stroke>();
        private final Skin skin;
        private int colour = COLOURS[0];
        private float width;
        private Stroke active;
        private float lastX, lastY;

        DrawingView(Activity activity, Skin skin) {
            super(activity);
            this.skin = skin;
            width = dp(activity, 5);
            setBackgroundColor(Color.WHITE);
            setFocusable(true);
            setContentDescription("Полотно для рисования");
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                setClipToOutline(true);
                setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(activity, 20));
                    }
                });
            }
        }
        void setColour(int colour) { this.colour=colour; }
        void setStrokeWidth(float width) { this.width=Math.max(dp((Activity)getContext(), 1),Math.min(dp((Activity)getContext(), 24),width)); }
        void undo() { if (!strokes.isEmpty()) { strokes.remove(strokes.size()-1); invalidate(); } }
        void clear() { strokes.clear(); active=null; invalidate(); }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            for (Stroke stroke : strokes) {
                paint.setColor(stroke.colour); paint.setStrokeWidth(stroke.width);
                paint.setStyle(Paint.Style.STROKE); paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
                canvas.drawPath(stroke.path, paint);
            }
        }
        @Override public boolean onTouchEvent(MotionEvent event) {
            float x=event.getX(), y=event.getY();
            switch(event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    active = new Stroke(colour,width); active.path.moveTo(x,y); strokes.add(active); lastX=x;lastY=y; invalidate();return true;
                case MotionEvent.ACTION_MOVE:
                    if(active!=null){active.path.quadTo(lastX,lastY,(lastX+x)/2f,(lastY+y)/2f);lastX=x;lastY=y;invalidate();}return true;
                case MotionEvent.ACTION_UP:
                    if(active!=null){active.path.lineTo(x,y);active=null;invalidate();performClick();}return true;
                case MotionEvent.ACTION_CANCEL: active=null;return true;
                default:return true;
            }
        }
        @Override public boolean performClick() { super.performClick(); return true; }
    }
}
