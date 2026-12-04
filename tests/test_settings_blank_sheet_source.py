"""Source checks for the uncluttered Material 3 Mint settings surface."""
from pathlib import Path
import unittest
import re

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "inject/java/cat/kardinebi"
SOURCE = (JAVA / "SettingsActivity.java").read_text(encoding="utf-8")

class BlankSheetSettingsSourceTest(unittest.TestCase):
    def test_dashboard_is_a_single_column_material_settings_index(self):
        self.assertNotIn('private View quickSettings()', SOURCE)
        self.assertNotIn('quickSettingTile(', SOURCE)
        self.assertNotIn('quickChip("block"', SOURCE)
        self.assertNotIn('quickChip("calendar_month"', SOURCE)
        self.assertIn('heading = label("Разделы настроек")', SOURCE)
        self.assertIn('private View categoryCard(final int chosen', SOURCE)
        self.assertIn('item.setMinimumHeight(dp(72))', SOURCE)
        self.assertIn('for (int n = 0; n < shelf.length; n++)', SOURCE)
        self.assertNotIn('for (int n = 0; n < shelf.length; n += 2)', SOURCE)
        self.assertIn('SettingsGlyph.make("chevron_right", skin.muted())', SOURCE)

    def test_setting_action_handlers_search_and_group_navigation_are_preserved(self):
        self.assertIn('setting.set(checked)', SOURCE)
        self.assertIn('runSearch(input.getText().toString())', SOURCE)
        self.assertIn('settingsGroup = chosen', SOURCE)
        self.assertIn('Motion.navigate(column, 1f', SOURCE)
        self.assertIn('private String settingIcon(String title, String fallback)', SOURCE)

    def test_log_indicator_ignores_benign_missing_hook_messages(self):
        warning = SOURCE[SOURCE.index('private boolean hasRecentLogWarning()'):SOURCE.index('private void showQuickLogs()', SOURCE.index('private boolean hasRecentLogWarning()'))]
        self.assertIn('line.contains("exception")', warning)
        self.assertIn('line.contains("crash")', warning)
        self.assertNotIn('line.contains("не найден")', warning)
        self.assertNotIn('line.contains("not recognized")', warning)

if __name__ == "__main__":
    unittest.main()
