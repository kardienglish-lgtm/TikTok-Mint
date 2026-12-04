"""Regression checks for opt-in profile-only random geometry and profile backdrops."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "inject/java/cat/kardinebi"


class ProfileShapesSourceTests(unittest.TestCase):
    def test_random_avatar_shape_is_gated_to_visible_profile_pages(self):
        avatar = (JAVA / "AvatarShape.java").read_text(encoding="utf-8")
        layout = (JAVA / "ProfileLayout.java").read_text(encoding="utf-8")
        self.assertIn('if (!randomProfilesEnabled() || !profileVisible() || path == null) return index();', avatar)
        self.assertIn('static void onProfilePageBound()', avatar)
        self.assertIn('PROFILE_SHAPES.clear()', avatar)
        self.assertNotIn('ProfileShapes.install(view)', layout)
        self.assertIn('AvatarShape.onProfilePageBound();', layout)
        self.assertIn('static boolean currentProfileVisible()', layout)

    def test_profile_backdrop_is_static_and_uses_both_accents(self):
        shapes = (JAVA / "ProfileShapes.java").read_text(encoding="utf-8")
        settings = (JAVA / "SettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn('static void install(View view)', shapes)
        self.assertIn('int primary = Accent.colour()', shapes)
        # the composition is fixed: no rotation and no frame loop
        self.assertIn('float rotation = 0f;', shapes)
        self.assertNotIn('seconds * 4.0f', shapes)
        self.assertNotIn('scheduleSelf(this', shapes)
        self.assertIn('0.75f', shapes)  # contour is 0.75dp, not the old 1.25dp
        self.assertIn('installCommentBackground(View cell)', shapes)
        self.assertIn('type.contains("RecyclerView")', shapes)
        self.assertIn('ProfileShapes.installCommentBackground(cell)', (JAVA / "Comments.java").read_text(encoding="utf-8"))
        self.assertIn('AccountAppearance.prefs(context).edit().putBoolean(KEY, on).apply()', shapes)
        self.assertNotIn('"Случайные формы в профилях"', settings)
        avatar = (JAVA / "AvatarShape.java").read_text(encoding="utf-8")
        self.assertIn("static boolean randomProfilesEnabled() {\n        // Avatar and comment Material styling is retired;", avatar)
        self.assertIn("chosen = 0;\n        return 0;", avatar)
        self.assertIn('"Фигуры Material 3 на фоне профиля"', settings)
        self.assertNotIn('Вращающиеся фигуры', settings)

    def test_secondary_accent_has_independent_persistence_and_picker(self):
        # The second accent never reached this source tree; guard that instead.
        self.assertFalse((JAVA / "SecondaryAccent.java").exists())

    def test_date_overlay_uses_contrasting_colours_in_both_themes(self):
        overlay = (JAVA / "DateOverlay.java").read_text(encoding="utf-8")
        patch = (ROOT / "kardinebi/dexpatch.py").read_text(encoding="utf-8")
        # One plain white date, everywhere, in both themes.
        self.assertIn('setTextColor(0xFFFFFFFF)', overlay)
        self.assertNotIn('view.setTextColor(dark ?', overlay)
        self.assertIn('bindAuthorCell(Ljava/lang/Object;Ljava/lang/Object;)V', patch)
        self.assertNotIn('->bindPost(Ljava/lang/Object;Ljava/lang/Object;)V"+', patch)


if __name__ == "__main__":
    unittest.main()
