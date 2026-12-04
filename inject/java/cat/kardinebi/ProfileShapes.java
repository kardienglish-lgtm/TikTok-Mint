package cat.kardinebi;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewParent;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

/** Static Material 3 Expressive geometry behind profile content. Drawn once; never animated. */
public final class ProfileShapes {
    private static final String KEY = "profile_shapes_background";
    private static final String KEY_TYPE = "profile_shapes_type";
    private static final String KEY_COLOUR = "profile_shapes_colour";
    private static final String KEY_SIZE = "profile_shapes_size";
    private static final String KEY_STROKE = "profile_shapes_stroke";
    private static final boolean COMMENT_BACKGROUNDS = false;
    private static final Map<View, Drawable> BASES = new WeakHashMap<>();
    private static final Map<View, ShapeLayer> LAYERS = new WeakHashMap<>();
    private static final Map<View, Boolean> COMMENT_ROOTS = new WeakHashMap<>();
    private static final Map<View, Boolean> PREVIEWS = new WeakHashMap<>();
    /** Views the profile hook reported, kept so enabling the option repaints them. */
    private static final Map<View, Boolean> SURFACES = new WeakHashMap<>();
    private ProfileShapes() { }

    /**
     * Called from the profile component hook with the header view it just built.
     * The view is remembered even while the option is off, so switching it on
     * paints the profile already open instead of waiting for a rebind.
     */
    static void attach(View view) {
        if (view == null) return;
        synchronized (SURFACES) { SURFACES.put(view, Boolean.TRUE); }
        install(view);
    }

    /**
     * Called from native comment-row binding. Find only the enclosing RecyclerView
     * that owns the list, then layer the low-alpha shapes behind its children.
     * Never decorate a recycled row, author avatar, composer or reaction control.
     */
    static void installCommentBackground(View cell) {
        // Shapes are static: the system animation setting must not switch them off.
        if (cell == null || COMMENT_BACKGROUNDS || !enabled()) return;
        android.util.DisplayMetrics metrics = cell.getResources().getDisplayMetrics();
        int minWidth = Math.max(240, (int) (metrics.widthPixels * 0.68f));
        int minHeight = Math.max(220, (int) (220f * metrics.density));
        ViewParent parent = cell.getParent();
        for (int depth = 0; depth < 12 && parent instanceof View; depth++) {
            View candidate = (View) parent;
            String type = candidate.getClass().getName();
            if (type.contains("RecyclerView") && candidate.getWidth() >= minWidth
                    && candidate.getHeight() >= minHeight) {
                synchronized (COMMENT_ROOTS) {
                    if (COMMENT_ROOTS.containsKey(candidate)) return;
                    COMMENT_ROOTS.put(candidate, Boolean.TRUE);
                }
                Diary.note("comment shapes: list found (" + candidate.getWidth() + "x" + candidate.getHeight() + ")");
                candidate.post(() -> {
                    if (candidate.isAttachedToWindow() && enabled()) {
                        install(candidate);
                    } else {
                        synchronized (COMMENT_ROOTS) { COMMENT_ROOTS.remove(candidate); }
                    }
                });
                return;
            }
            parent = candidate.getParent();
        }
        Diary.warn("comment shapes: no list around " + cell.getClass().getSimpleName());
    }

    public static boolean enabled() {
        Context c = Kardinebi.context();
        if (c == null) return false;
        try { return AccountAppearance.prefs(c).getBoolean(KEY, false); }
        catch (Throwable ignored) { return false; }
    }

    public static void setEnabled(Context context, boolean on) {
        try { AccountAppearance.prefs(context).edit().putBoolean(KEY, on).apply(); }
        catch (Throwable ignored) { }
        reload();
    }

    static void install(View view) {
        if (view != null) Diary.detail("profile shapes: install on " + view.getClass().getSimpleName() + (enabled() ? " (on)" : " (off)"));
        if (view == null) return;
        synchronized (BASES) {
            ShapeLayer layer = LAYERS.get(view);
            if (!enabled()) {
                // only undo what this class added; a background it never touched (the
                // profile banner, set by TikTok) is left alone. The old code restored a
                // base captured before TikTok set its banner, which wiped the banner.
                if (layer != null && BASES.get(view) != null) view.setBackground(BASES.get(view));
                return;
            }
            Drawable base = BASES.get(view);
            if (base == null && layer == null) {
                base = view.getBackground();
                BASES.put(view, base == null ? new ColorDrawable(Color.TRANSPARENT) : base);
            }
            if (layer == null) { layer = new ShapeLayer(view); LAYERS.put(view, layer); }
            Drawable original = BASES.get(view);
            // the shapes go under the original background, so the banner is drawn above them
            // a solid background must sit under the shapes or it hides them; a banner
            // picture stays above them, as asked
            boolean solid = original instanceof ColorDrawable;
            view.setBackground(solid
                    ? new LayerDrawable(new Drawable[]{original, layer})
                    : new LayerDrawable(new Drawable[]{layer, original}));
            layer.start();
        }
    }

    static int shapeType(Context context) {
        try { return AccountAppearance.prefs(context).getInt(KEY_TYPE, -1); }
        catch (Throwable ignored) { return -1; }
    }
    static int shapeColour(Context context) {
        try { return AccountAppearance.prefs(context).getInt(KEY_COLOUR, 0); }
        catch (Throwable ignored) { return 0; }
    }
    /** Where the shapes sit: 0 scattered (default), 1 top, 2 bottom, 3 centre. */
    static final String KEY_PLACE = "profile_shapes_place";
    static final String KEY_ALPHA = "profile_shapes_alpha";

    /** 0..100, how see-through the shapes are; 100 is the old fixed look. */
    static int shapeAlpha(Context context) {
        try { return Math.max(10, Math.min(100, AccountAppearance.prefs(context).getInt(KEY_ALPHA, 100))); }
        catch (Throwable ignored) { return 100; }
    }

    static void setShapeAlpha(Context c, int percent) {
        AccountAppearance.prefs(c).edit().putInt(KEY_ALPHA, Math.max(10, Math.min(100, percent))).apply(); changed();
    }
    static int shapePlace(Context context) {
        try { return Math.max(0, Math.min(3, AccountAppearance.prefs(context).getInt(KEY_PLACE, 0))); }
        catch (Throwable ignored) { return 0; }
    }
    static void setShapePlace(Context c, int place) {
        AccountAppearance.prefs(c).edit().putInt(KEY_PLACE, Math.max(0, Math.min(3, place))).apply(); changed();
    }
    static int shapeSize(Context context) {
        try { return Math.max(40, Math.min(180, AccountAppearance.prefs(context).getInt(KEY_SIZE, 100))); }
        catch (Throwable ignored) { return 100; }
    }
    static int shapeStroke(Context context) {
        try { return Math.max(0, Math.min(40, AccountAppearance.prefs(context).getInt(KEY_STROKE, 8))); }
        catch (Throwable ignored) { return 8; }
    }
    static void setShapeType(Context c, int type) {
        int safe = type < -1 || type >= AvatarShape.ALL.length ? -1 : type;
        AccountAppearance.prefs(c).edit().putInt(KEY_TYPE, safe).apply(); changed();
    }
    static void setShapeColour(Context c, int colour) {
        AccountAppearance.prefs(c).edit().putInt(KEY_COLOUR, colour).apply(); changed();
    }
    static void setShapeSize(Context c, int percent) {
        AccountAppearance.prefs(c).edit().putInt(KEY_SIZE, Math.max(40, Math.min(180, percent))).apply(); changed();
    }
    static void setShapeStroke(Context c, int tenthsDp) {
        AccountAppearance.prefs(c).edit().putInt(KEY_STROKE, Math.max(0, Math.min(40, tenthsDp))).apply(); changed();
    }
    static void resetCustomisation(Context c) {
        AccountAppearance.prefs(c).edit().remove(KEY_TYPE).remove(KEY_COLOUR).remove(KEY_SIZE).remove(KEY_STROKE).apply(); changed();
    }
    private static void changed() {
        reload();
        ArrayList<View> previews;
        synchronized (PREVIEWS) { previews = new ArrayList<>(PREVIEWS.keySet()); }
        for (View v : previews) if (v != null) v.postInvalidate();
    }
    static View preview(Context context) {
        View view = new View(context) {
            private final Paint surface = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                int width = MeasureSpec.getSize(widthMeasureSpec);
                if (width <= 0) width = dp(getContext(), 300);
                setMeasuredDimension(width, dp(getContext(), 176));
            }
            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                surface.setColor(Skin.material3(getContext()).card);
                RectF panel = new RectF(dp(getContext(), 4), dp(getContext(), 4), getWidth()-dp(getContext(),4), getHeight()-dp(getContext(),4));
                canvas.drawRoundRect(panel, dp(getContext(),18), dp(getContext(),18), surface);
                drawGeometry(canvas, new Rect(dp(getContext(),8), dp(getContext(),8), getWidth()-dp(getContext(),8), getHeight()-dp(getContext(),8)), getContext(), fill, outline);
                surface.setColor(Skin.material3(getContext()).muted());
                surface.setTextSize(dp(getContext(),11));
                canvas.drawText("Предпросмотр фона профиля", dp(getContext(),14), getHeight()-dp(getContext(),12), surface);
            }
        };
        synchronized (PREVIEWS) { PREVIEWS.put(view, Boolean.TRUE); }
        return view;
    }
    private static int dp(Context c, float value) { return (int)(value*c.getResources().getDisplayMetrics().density+0.5f); }
    private static void drawGeometry(Canvas canvas, Rect b, Context context, Paint fill, Paint outline) {
        if (b == null || b.isEmpty()) return;
        float d=context.getResources().getDisplayMetrics().density, w=b.width(), h=b.height();
        int[] kinds={4,6,8,11,12};
        float[][] points={{.13f,.18f,.12f},{.83f,.19f,.16f},{.73f,.80f,.14f},{.19f,.78f,.18f},{.52f,.50f,.10f}};
        int selected=shapeType(context), custom=shapeColour(context);
        int secondary = Accent.colour();
        int primary = Accent.colour();
        float rotation = 0f;
        int place = shapePlace(context);
        float alpha = shapeAlpha(context);
        float sizeScale=shapeSize(context)/100f, strokeDp=shapeStroke(context)/10f;
        fill.setStyle(Paint.Style.FILL); outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeCap(Paint.Cap.ROUND); outline.setStrokeJoin(Paint.Join.ROUND); outline.setStrokeWidth(strokeDp*d);
        canvas.save(); canvas.translate(b.left,b.top);
        for(int i=0;i<points.length;i++) {
            float px=points[i][0], py=points[i][1];
            if(place==1){py=py*.35f;}                       // top band
            else if(place==2){py=.6f+py*.4f;}               // bottom band
            else if(place==3){px=.25f+px*.5f;py=.25f+py*.5f;} // centre
            float x=px*w,y=py*h,r=Math.max(8*d,points[i][2]*Math.min(w,h)*sizeScale);
            canvas.save(); canvas.translate(x,y); canvas.rotate(rotation+i*31f); canvas.scale(r,r);
            int which=selected>=0&&selected<AvatarShape.ALL.length?selected:Math.min(AvatarShape.ALL.length-1,kinds[i]);
            Path path=AvatarShape.unit(which);
            // One calm colour by default: the main accent, lighter. A chosen colour overrides it.
            int base=custom!=0?custom:primary;
            // the fixed 0x12/0x22 alpha is the ceiling; the slider scales it down from there
            int fillA=Math.round(0x12*alpha/100f), outlineA=Math.round(0x22*alpha/100f);
            fill.setColor((base&0x00FFFFFF)|(fillA<<24)); outline.setColor((base&0x00FFFFFF)|(outlineA<<24));
            canvas.drawPath(path,fill); if(strokeDp>0f)canvas.drawPath(path,outline); canvas.restore();
        }
        canvas.restore();
    }
    static void reload() {
        ArrayList<View> views;
        synchronized (BASES) { views = new ArrayList<>(BASES.keySet()); }
        for (View view : views) if (view != null) view.post(() -> install(view));
        ArrayList<View> surfaces;
        synchronized (SURFACES) { surfaces = new ArrayList<>(SURFACES.keySet()); }
        for (View view : surfaces) if (view != null) view.post(() -> install(view));
        ArrayList<View> previews;
        synchronized (PREVIEWS) { previews = new ArrayList<>(PREVIEWS.keySet()); }
        for (View v : previews) if (v != null) v.postInvalidate();
    }

    private static final class ShapeLayer extends Drawable implements Runnable {
        private final View owner;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long started = android.os.SystemClock.uptimeMillis();
        private boolean running;
        ShapeLayer(View owner) {
            this.owner = owner;
            fill.setStyle(Paint.Style.FILL);
            outline.setStyle(Paint.Style.STROKE);
            outline.setStrokeCap(Paint.Cap.ROUND);
            outline.setStrokeJoin(Paint.Join.ROUND);
            outline.setStrokeWidth(Math.max(0.5f, owner.getResources().getDisplayMetrics().density * 0.75f));
        }
        /** Static by design: no frame loop, so nothing redraws while the profile is open. */
        void start() { running = false; }
        @Override public void run() { running = false; }
        @Override public void draw(Canvas canvas) {
            // Static geometry: the system animation setting must not hide it.
            if (!enabled()) return;
            drawGeometry(canvas, getBounds(), owner.getContext(), fill, outline);
        }
        @Override protected void onBoundsChange(Rect bounds) { super.onBoundsChange(bounds); }
        @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); outline.setAlpha(alpha); invalidateSelf(); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { fill.setColorFilter(filter); outline.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public boolean setVisible(boolean visible, boolean restart) {
            boolean changed = super.setVisible(visible, restart);
            running = false; // never schedules a frame loop
            return changed;
        }
    }
}
