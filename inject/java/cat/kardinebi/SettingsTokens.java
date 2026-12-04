package cat.kardinebi;

/**
 * One source for the settings look, in Material 3 terms.
 * Shapes: groups use the large container (28 dp), tiles the medium (20 dp), buttons are full pills.
 * Spacing: an 8 dp grid. Surfaces are tonal, not shadowed.
 * Switch: 52 x 32 dp track, thumb 16 dp off and 24 dp on, with a check mark when on.
 */
final class SettingsTokens {

    private SettingsTokens() {}

    static final float GROUP_RADIUS_DP = 28f;
    static final float TILE_RADIUS_DP = 20f;
    static final float GRID_DP = 8f;

    static final float SWITCH_WIDTH_DP = 52f;
    static final float SWITCH_HEIGHT_DP = 32f;
    static final float SWITCH_THUMB_OFF_DP = 16f;
    static final float SWITCH_THUMB_ON_DP = 24f;
    static final float SWITCH_OUTLINE_DP = 2f;
}
