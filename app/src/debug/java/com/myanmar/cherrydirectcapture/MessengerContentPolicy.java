package com.myanmar.cherrydirectcapture;

import java.util.Locale;
import java.util.regex.Pattern;

/** Conservative text-only policy. Known media labels are provisional until device validation. */
final class MessengerContentPolicy {
    private static final Pattern LINK=Pattern.compile(
        "(?i)(?:https?://|ftp://|\\bwww\\.|(?<![\\p{L}\\p{N}_])(?:facebook\\.com|fb\\.com|fb\\.watch|fb\\.me|m\\.me|messenger\\.com|instagram\\.com|youtu\\.be|youtube\\.com|tiktok\\.com|t\\.me)(?![\\p{L}\\p{N}_]))");
    private static final Pattern MEDIA=Pattern.compile(
        "(?i)^(?:(?:sent|shared|forwarded) (?:you )?(?:a |an )?(?:voice message|audio message|audio file|video|photo|image|sticker|gif|file|link|reel|post|attachment)(?:\\.)?|(?:voice message|audio message|audio file|video message|photo attachment|video attachment|shared post|forwarded post|forward post|shared link|link preview|facebook post|facebook reel)(?:[ :]+[0-9]{1,2}:[0-9]{2})?)$");
    static boolean exclude(String sender,String body){
        String from=sender.trim().toLowerCase(Locale.ROOT);
        String value=body.trim();
        // Known accessibility attachment prefixes, not substring matching on ordinary messages.
        if(from.equals("forward post")||from.startsWith("forward post ")||
            from.equals("voice message")||from.startsWith("voice message ")||
            from.equals("shared post")||from.equals("video attachment"))return true;
        return LINK.matcher(value).find()||MEDIA.matcher(value).matches();
    }
    private MessengerContentPolicy(){}
}
