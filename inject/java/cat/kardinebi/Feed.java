package cat.kardinebi;

import android.content.SharedPreferences;

import com.ss.android.ugc.aweme.feed.model.Aweme;
import com.ss.android.ugc.aweme.feed.model.FeedItemList;

import java.util.ArrayList;
import java.util.List;

/**
 * The advertisements, taken out of the page before anything sees it.
 *
 * TikTok's feed arrives as a `FeedItemList`, and every post in it says for
 * itself whether it is an advertisement -- `Aweme.isAd()`, a real name in a
 * real model. So the ads are dropped where the page is read rather than hidden
 * on each screen that might draw one: `FeedItemList.getItems()` is rewritten
 * to come through here, and what comes back is the same list without them.
 *
 * Answering `isAd()` with false instead would be the wrong lever. The post
 * would still be in the feed; it would simply stop being labelled as an
 * advertisement, which is worse than leaving it alone.
 *
 * Whatever cannot be understood is passed through untouched. A feed with no
 * ads is a preference; a feed that does not load is a broken app.
 */
public final class Feed {

    private Feed() {}

    static void reloadSettings(){cached=null;}
    public static final String KEY = "hide_ads";
    // 2022-10-11 00:00:00 UTC: this includes all of 10 October 2022.
    public static final String KEY_LIVE = "hide_live";
    public static final String KEY_MAX_DURATION = "feed_max_duration_seconds";
    private static final int[] MAX_DURATION_CHOICES = {0, 15, 30, 60, 120, 180, 300, 600};
    public static final String KEY_PHOTOS = "hide_photos";
    public static final String KEY_STORIES="hide_stories",KEY_SUGGESTIONS="hide_suggestions";

    private static volatile Boolean cached;

    public static boolean isEnabled() {
        Boolean known = cached;
        if (known != null) return known;
        SharedPreferences prefs = prefs();
        if (prefs == null) return true;  // too early to know; do not cache it
        boolean on = true;
        try {
            if(!prefs.getBoolean("ads_enabled_v024",false))
                prefs.edit().putBoolean(KEY,true).putBoolean("ads_enabled_v024",true).apply();
            on = prefs.getBoolean(KEY, true);
        } catch (Throwable ignored) {
        }
        cached = on;
        return on;
    }

    public static void setEnabled(boolean enabled) {
        cached = enabled;
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(KEY, enabled).apply();
    }

    // --------------------------------------------- what else to leave out

    public static boolean hides(String key) {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.getBoolean(key, false);
    }

    public static void setHides(String key, boolean on) {
        SharedPreferences prefs = prefs();
        if (prefs != null) prefs.edit().putBoolean(key, on).apply();
    }

    /** Zero means no duration filter. TikTok's Aweme duration is normally milliseconds. */
    public static int maxDurationSeconds() {
        SharedPreferences options = prefs();
        if (options == null) return 0;
        int value = options.getInt(KEY_MAX_DURATION, 0);
        for (int choice : MAX_DURATION_CHOICES) if (choice == value) return value;
        return 0;
    }

    public static String maxDurationLabel() {
        int value = maxDurationSeconds();
        return value == 0 ? "Без ограничения" : "До " + value + " сек.";
    }

    public static void setMaxDurationSeconds(int seconds) {
        boolean valid = false;
        for (int choice : MAX_DURATION_CHOICES) if (choice == seconds) { valid = true; break; }
        SharedPreferences options = prefs();
        if (options != null) options.edit().putInt(KEY_MAX_DURATION, valid ? seconds : 0).apply();
    }

    private static boolean exceedsMaxDuration(Object item, int maximumSeconds) {
        if (maximumSeconds <= 0) return false;
        Object candidate = item instanceof Aweme ? item : NativeRead.get(item, "getAweme");
        if (!(candidate instanceof Aweme)) return false;
        Aweme post = (Aweme) candidate;
        if (mine(post) || isLive(post) || isPhotos(post)) return false;
        long raw = NativeRead.number(NativeRead.get(post, "getDuration"));
        if (raw <= 0) return false;
        // Aweme.getDuration() in this API family is milliseconds; values plausibly in seconds
        // are accepted too so unknown model wrappers do not remove videos by mistake.
        long seconds = raw > 1000L ? (raw + 999L) / 1000L : raw;
        return seconds > maximumSeconds;
    }

    /** TikTok's own number for a live room in the feed. */
    private static final int LIVE = 101;

    private static boolean isLive(Aweme post) {
        try {
            if (post.getAwemeType() == LIVE) return true;
            if (post.getLiveId() != 0) return true;
            return post.getRoomFeedCellStruct() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isPhotos(Aweme post) {
        try {
            return post.getPhotoModeImageInfo() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Your own post, which is never hidden from you.
     *
     * These filters are for recommendations, but every list of posts goes
     * through the same place, including your own profile. Turn off photo
     * posts and your own vanish from your own page.
     */
    private static boolean mine(Aweme post) {
        try {
            String me = Account.id();
            if (me == null || me.length() == 0) return false;
            return me.equals(post.getAuthorUid());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Whether this post is one the person asked not to see. */
    private static boolean unwanted(Object item, boolean ads, boolean live, boolean photos) {
        if (!(item instanceof Aweme)) return false;
        Aweme post = (Aweme) item;
        if (mine(post)) return false;
        try {
            if (ads && advert(post)) return true;
            if (live && isLive(post)) return true;
            if (isLive(post)) return false;   // a room is neither a photo nor a video
            if (photos && isPhotos(post)) return true;
            if (Tags.blocks(post)) return true;
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** isAd() in 47.2.41 also requires awemeRawAd != null. The server's explicit
     * _isAd flag must still exclude an ad while its payload is missing/loading.
     * A raw-ad payload alone is deliberately insufficient for organic posts. */
    static boolean advert(Object post){
        if(!(post instanceof Aweme))return false;
        return ((Aweme)post).isAd() || Boolean.TRUE.equals(NativeRead.field(post,"_isAd"));
    }
    /** Native getter/ingress hook: does not run plugins or other feed preferences twice. */
    public static List withoutAds(List items){
        if(items==null || !isEnabled() || profileScope())return items;
        ArrayList kept=null;
        for(int k=0;k<items.size();k++){
            Object item=items.get(k);
            Object post=item instanceof Aweme?item:NativeRead.get(item,"getAweme");
            boolean card=!(item instanceof Aweme) && (NativeRead.get(item,"getPreciseAd")!=null || NativeRead.get(item,"getAiAdCard")!=null);
            if(advert(post) || card){if(kept==null){kept=new ArrayList(items.size());kept.addAll(items.subList(0,k));}}
            else if(kept!=null)kept.add(item);
        }
        return kept==null?items:kept;
    }
    public static List searchItems(com.ss.android.ugc.aweme.search.pages.result.topsearch.core.model.SearchMixFeedList page){
        if(page==null)return null;
        List given=page.mItems,kept=withoutAds(given);
        // Some people search and are told at once that nothing was found. Whether TikTok
        // had nothing to show or the mod took it all away is the first thing to know.
        int had=given==null?-1:given.size(),left=kept==null?-1:kept.size();
        if(had<=0||left!=had)Diary.note("search: a page of "+(had<0?"nothing at all":had+" from TikTok")+(left!=had?", "+left+" after the mod":""));
        return kept;
    }
    public static List rawItems(FeedItemList page){
        if(page==null) return null;
        List before=page.items;
        List after=withoutAds(before);
        // one line per page with ads in it, or whenever the switch is off, so an ad that
        // still shows can be traced to the switch, the page size, and what was flagged
        int in=before==null?0:before.size(), out=after==null?0:after.size();
        if(in>0 && (in!=out || !isEnabled())) Diary.note("ads: switch "+(isEnabled()?"on":"off")+", "+in+" in, "+(in-out)+" taken out");
        return after;
    }

    private static SharedPreferences prefs() {
        try {
            android.content.Context context = Kardinebi.context();
            if (context == null) return null;
            return context.getSharedPreferences(Kardinebi.PREFS, android.content.Context.MODE_PRIVATE);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** A social repost card is not a suggested-account card. Preserve its native data. */
    static boolean socialRepost(Object post){return NativeRead.get(post,"getUpvoteReason")!=null || NativeRead.get(post,"getUpvoteInfo")!=null || NativeRead.get(post,"getUpvotePreload")!=null;}
    static boolean suggestion(Object post){
        if(NativeRead.number(NativeRead.get(post,"getRecommendCardType"))<=0)return false;
        if(socialRepost(post))return false;
        return true;
    }

    /** How many have been dropped since the process started, for the diary. */
    private static int dropped;
    private static long reportedAt;

    // ------------------------------------------------ where the call lands

    /**
     * Every `FeedItemList.getItems()` in TikTok's bytecode comes here first.
     *
     * The list is only rebuilt when there is something to leave out -- the
     * ordinary page comes back as the very object the app asked for, which
     * keeps this out of the way of everything that reads a feed and is not
     * looking for advertisements.
     */
    public static List getItems(FeedItemList page) {
        if (page == null) return null;
        long probe = Probe.start();
        List out = without(page.getItems());
        Probe.stop(Probe.FEED, probe);
        return out;
    }

    /** Public landing method for the version-guarded Mint getter/setter patch. */
    public static List filterFeed(List items) {
        return without(items);
    }

    /** FeedItemList is shared by recommendations, search and profile tabs. */
    private static boolean profileScope() {
        try { return ProfileLayout.currentProfileVisible(); }
        catch (Throwable ignored) { return false; }
    }

    /** A page of posts without the ones nobody asked to see. */
    private static List without(List items) {
        if (items == null || profileScope()) return items;
        boolean ads=isEnabled();SharedPreferences options=prefs();
        boolean live=options!=null && options.getBoolean(KEY_LIVE,false);
        boolean photos=options!=null && options.getBoolean(KEY_PHOTOS,false);
        boolean stories=options!=null && options.getBoolean(KEY_STORIES,false);
        boolean suggestions=options!=null && options.getBoolean(KEY_SUGGESTIONS,false);
        int maxDuration=maxDurationSeconds();
        boolean authors=!FeedBlacklist.items().isEmpty() || !FeedBlacklist.cards().isEmpty();
        // a hashtag somebody blocked is a reason to look at the page too
        boolean others=!Tags.all().isEmpty();
        if (!ads && !live && !photos && !stories && !suggestions && !authors && !others && maxDuration<=0) {
            return Plugins.feed(items);
        }
        try {
            int out=0,index=0;
            List kept=null;
            // walk a copy: the page can be changed by TikTok while it is read, and a
            // change under the loop used to throw, which left the whole page unfiltered
            List snapshot=new ArrayList(items);
            for(Object item:snapshot) {
                boolean extra=item instanceof Aweme && ((stories && !socialRepost(item) && Boolean.TRUE.equals(NativeRead.get(item,"getIsTikTokStory")))
                        || (suggestions && suggestion(item))
                        || (authors && FeedBlacklist.hides(item)));
                boolean durationCut = maxDuration > 0 && exceedsMaxDuration(item, maxDuration);
                if(extra || durationCut || unwanted(item,ads,live,photos)) {
                    if(kept==null){kept=new ArrayList(snapshot.size());kept.addAll(snapshot.subList(0,index));}
                    out++;
                } else if(kept!=null)kept.add(item);
                index++;
            }
            if(kept==null)return Plugins.feed(items);
            synchronized(Feed.class) {
                dropped+=out;long now=System.currentTimeMillis();
                if(now-reportedAt>=1000L){reportedAt=now;Diary.note("feed: " + out + " left out, " + dropped + " so far");}
            }
            return Plugins.feed(kept);
        } catch (Throwable error) {
            Diary.note("feed: leaving the page alone, " + error);
            return items;
        }
    }
}
