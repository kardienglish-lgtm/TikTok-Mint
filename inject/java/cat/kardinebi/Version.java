package cat.kardinebi;

/**
 * Written by the build. Do not edit.
 *
 * MOD is this repository's version.txt file; TIKTOK is what the apk this
 * was built from calls itself. The first is compared against the
 * repository to know whether there is an update; the second is there
 * so a person reporting something can say which TikTok it happened on.
 *
 * TEST marks a build made for the people who paid for the work: it
 * carries their account id faintly on screen and opens the mod's
 * settings only for them. A release build has it false and none of
 * that code ever runs.
 */
final class Version {

    private Version() {}

    static final String MOD = "1.0.0 BETA";
    static final int BUILD = 1;
    /** What people see: the version and the build, e.g. 1.0.0 BETA (build 1). */
    static final String LABEL = MOD + " (build " + BUILD + ")";
    static final String TIKTOK = "47.4.42";
    static final boolean TEST = false;
    /** Built into TikTok Lite: only what does not need TikTok's own classes runs. */
    static final boolean LITE = false;
}
