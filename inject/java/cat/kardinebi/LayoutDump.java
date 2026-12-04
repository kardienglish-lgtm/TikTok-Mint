package cat.kardinebi;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * A full snapshot of a screen: every view with its class, exact position and size in
 * pixels and dp, padding, visibility, clickability, tag and text. Written for bug
 * reports, so a problem can be read off the numbers instead of described.
 */
final class LayoutDump {

    private static final int MAX_LINES = 4000;

    private LayoutDump() {}

    static String dump(View root) {
        if (root == null) return "no view";
        StringBuilder out = new StringBuilder();
        float density = root.getResources().getDisplayMetrics().density;
        out.append("screen density=").append(density)
           .append(" root=").append(root.getClass().getName())
           .append(" px=").append(root.getWidth()).append("x").append(root.getHeight())
           .append(" dp=").append(Math.round(root.getWidth() / density))
           .append("x").append(Math.round(root.getHeight() / density)).append("\n");
        int[] count = {0};
        walk(root, 0, out, density, count);
        if (count[0] >= MAX_LINES) out.append("... cut at ").append(MAX_LINES).append(" views\n");
        out.append("views=").append(count[0]).append("\n");
        return out.toString();
    }

    private static void walk(View view, int depth, StringBuilder out, float density, int[] count) {
        if (count[0]++ >= MAX_LINES) return;
        int[] at = new int[2];
        view.getLocationOnScreen(at);
        for (int i = 0; i < depth; i++) out.append("  ");
        out.append(view.getClass().getSimpleName())
           .append(" x=").append(at[0]).append(" y=").append(at[1])
           .append(" w=").append(view.getWidth()).append(" h=").append(view.getHeight())
           .append(" dp=").append(Math.round(view.getWidth() / density))
           .append("x").append(Math.round(view.getHeight() / density))
           .append(" pad=").append(view.getPaddingLeft()).append(",").append(view.getPaddingTop())
           .append(",").append(view.getPaddingRight()).append(",").append(view.getPaddingBottom())
           .append(" vis=").append(view.getVisibility())
           .append(" alpha=").append(view.getAlpha());
        if (view.isClickable()) out.append(" clickable");
        if (view.getId() != View.NO_ID) {
            try { out.append(" id=").append(view.getResources().getResourceEntryName(view.getId())); }
            catch (Throwable ignored) { out.append(" id=").append(view.getId()); }
        }
        if (view.getTag() != null) out.append(" tag=\"").append(view.getTag()).append("\"");
        if (view instanceof TextView) {
            CharSequence text = ((TextView) view).getText();
            if (text != null && text.length() > 0) {
                String shown = text.length() > 60 ? text.subSequence(0, 60) + "..." : text.toString();
                out.append(" text=\"").append(shown.replace("\n", " ")).append("\"");
            }
        }
        out.append("\n");
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                walk(group.getChildAt(i), depth + 1, out, density, count);
            }
        }
    }
}
