"""Regression checks for the redesigned Mint settings text and controls."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "inject/java/cat/kardinebi"

class SettingsRedesignV2Tests(unittest.TestCase):
    def test_switch_rows_use_descriptive_copy_and_individual_glyphs(self):
        source = (JAVA / "SettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn('final String summary = settingSummary(title, glyph, requiresRestart);', source)
        self.assertIn('private String settingIcon(String title, String fallback)', source)
        self.assertIn('private String settingSummary(String title, String iconName, boolean requiresRestart)', source)
        self.assertIn('return "Убирает рекламные публикации из рекомендаций.";', source)
        self.assertIn('return "Фильтрует уведомления о сообщениях друзей.";', source)
        self.assertIn('return "Округляет значки действий возле видео.";', source)

    def test_screen_restyling_waits_for_layout_quiet_and_avoids_nested_profile_pills(self):
        source = (JAVA / "MintScreenDesign.java").read_text(encoding="utf-8")
        self.assertIn('root.postDelayed(deferredScan, QUIET_MS)', source)
        self.assertIn('private static void cancelDeferred()', source)
        self.assertIn('pruneNested(desired, ACCOUNT_STAT, ACCOUNT_ACTION)', source)
        account = source[source.index('private static void styleAccount'):source.index('private static void pruneNested')]
        self.assertNotIn('else if (view instanceof TextView) desired.put(view, ACCOUNT_STAT)', account)
        self.assertIn('case ACCOUNT_STAT:', source)
        self.assertIn('radius = 18f; minHeight = 44; horizontal = 6; vertical = 3; break;', source)

    def test_settings_hero_is_compact_solid_and_keeps_logs_accessible(self):
        source = (JAVA / "SettingsActivity.java").read_text(encoding="utf-8")
        self.assertNotIn("root.addView(new MintBackdrop(this)", source)
        hero_start = source.index("private View homeHero()")
        hero_end = source.index("\n    private boolean hasRecentLogWarning()", hero_start)
        hero = source[hero_start:hero_end]
        self.assertIn('label("TikTok Mint")', hero)
        self.assertIn('detail("Настройки модификации")', hero)
        self.assertIn('SettingsGlyph.make("article", skin.text)', hero)
        self.assertIn("showQuickLogs()", hero)
        self.assertNotIn("setColors(", hero)
        self.assertNotIn("GradientDrawable.Orientation.TL_BR", hero)
        self.assertNotIn("MATERIAL 3 EXPRESSIVE", hero)
        self.assertNotIn("DUAL ACCENT", hero)

if __name__ == "__main__":
    unittest.main()
