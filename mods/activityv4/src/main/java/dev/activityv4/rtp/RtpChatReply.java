package dev.activityv4.rtp;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record RtpChatReply(RtpReplyKind kind, long durationMillis, long followUpCooldownMillis) {
    public static final RtpChatReply NOT_RELEVANT = new RtpChatReply(RtpReplyKind.NONE, 0L);
    private static final Pattern FORMATTING_CODE_PATTERN = Pattern.compile("\u00a7.");
    private static final Pattern UNIT_DURATION_PATTERN = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(hours?|hrs?|saat|h|minutes?|mins?|dakika|dk|m|seconds?|secs?|saniye|sn|s)(?![a-z])");
    private static final Pattern CLOCK_DURATION_PATTERN = Pattern.compile("(?<![\\d:])(\\d{1,2}):(\\d{2})(?![\\d:])");
    private static final Pattern BRACKETED_TIMESTAMP_PATTERN = Pattern.compile("[\\[(<]\\s*\\d{1,2}:\\d{2}(?::\\d{2})?\\s*(?:[ap]m)?\\s*[\\])>]");
    private static final Pattern LEADING_TIMESTAMP_PATTERN = Pattern.compile("^\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[ap]m)?(?![\\d:])(?!\\s*(?:left|remaining|kaldi|kalan))");
    private static final Pattern CLAUSE_SEPARATOR_PATTERN = Pattern.compile("\\.(?!\\d)|[!?|;]");
    private static final String SMALL_CAPS_LETTERS = "\u1d00\u0299\u1d04\u1d05\u1d07\ua730\u0262\u029c\u026a\u1d0a\u1d0b\u029f\u1d0d\u0274\u1d0f\u1d18\u01eb\u0280\u0455\ua731\u1d1b\u1d1c\u1d20\u1d21\u028f\u1d22";
    private static final String SMALL_CAPS_REPLACEMENTS = "abcdefghijklmnopqrsstuvwyz";
    private static final String TURKISH_LETTERS = "\u0131\u0130\u015f\u015e\u011f\u011e\u00fc\u00dc\u00f6\u00d6\u00e7\u00c7";
    private static final String TURKISH_REPLACEMENTS = "iissgguuoocc";
    private static final String CHAT_NAME_SEPARATORS = ":>\u00bb\u203a\u226b\u27a4\u279c\u2192\u21d2|";
    private static final String[] UNKNOWN_COMMAND_PHRASES = new String[]{"unknown command", "unknown or incomplete command", "bilinmeyen komut", "komut bulunamadi", "boyle bir komut yok"};
    private static final String[] NO_PERMISSION_PHRASES = new String[]{"no permission", "don't have permission", "dont have permission", "do not have permission", "not have permission", "insufficient permission", "not allowed to use", "yetkin yok", "yetkiniz yok", "iznin yok", "izniniz yok", "yetkiniz bulunmuyor", "izniniz bulunmuyor"};
    private static final String[] COMBAT_KEYWORDS = new String[]{"combat", "savasta", "savas modunda", "pvp modunda", "pvp'de", "pvpde", "kombat"};
    private static final String[] IN_COMBAT_PHRASES = new String[]{"in combat", "combat tag", "combat-tag", "combattag", "savasta", "savas modunda", "pvp modunda", "pvp'de", "pvpde"};
    private static final String[] COMBAT_ENDED_PHRASES = new String[]{"no longer in combat", "out of combat", "left combat", "not in combat", "savastan ciktin", "artik savasta degil"};
    private static final String[] COOLDOWN_PHRASES = new String[]{"cooldown", "cool down", "again", "another", "next teleport", "next rtp", "next use", "tekrar", "yeniden", "bekleme suresi"};
    private static final String[] WAIT_PHRASES = new String[]{"wait", "bekle", "before", "until", "remaining", "kalan", "sonra"};
    private static final String[] WARMUP_PHRASES = new String[]{"teleporting in", "teleporting you in", "teleport in", "teleported in", "teleportation in", "teleportation will", "teleport will", "will be teleported", "will teleport", "before teleporting", "before you teleport", "before being teleported", "don't move", "dont move", "do not move", "stand still", "isinlaniyor", "isinlanacak", "isinlanmaya", "hareket etme"};
    private static final String[] SEARCHING_PHRASES = new String[]{"teleporting", "searching", "looking for a", "finding a", "araniyor", "konum bul"};
    private static final String[] CANCEL_PHRASES = new String[]{"cancel", "iptal", "you moved", "hareket ettin", "aborted"};

    public RtpChatReply(RtpReplyKind replyType, long waitMillis) {
        this(replyType, waitMillis, -1L);
    }

    public static RtpChatReply parseReply(String message) {
        String normalized = RtpChatReply.normalizeChatText(message);
        if (normalized.isEmpty()) {
            return NOT_RELEVANT;
        }
        if (RtpChatReply.containsAny(normalized, UNKNOWN_COMMAND_PHRASES)) {
            return new RtpChatReply(RtpReplyKind.UNKNOWN_COMMAND, 0L);
        }
        if (RtpChatReply.containsAny(normalized, NO_PERMISSION_PHRASES)) {
            return new RtpChatReply(RtpReplyKind.NO_PERMISSION, 0L);
        }
        String body = LEADING_TIMESTAMP_PATTERN.matcher(BRACKETED_TIMESTAMP_PATTERN.matcher(normalized).replaceAll(" ").trim()).replaceFirst("").trim();
        long firstDuration = -1L;
        long cooldownDuration = -1L;
        long warmupDuration = -1L;
        long waitDuration = -1L;
        for (String sentence : CLAUSE_SEPARATOR_PATTERN.split(body)) {
            long sentenceDuration = RtpChatReply.parseDurationMillis(sentence);
            if (sentenceDuration < 0L) continue;
            if (firstDuration < 0L) {
                firstDuration = sentenceDuration;
            }
            if (RtpChatReply.containsAny(sentence, COOLDOWN_PHRASES)) {
                if (cooldownDuration >= 0L) continue;
                cooldownDuration = sentenceDuration;
                continue;
            }
            if (RtpChatReply.containsAny(sentence, WARMUP_PHRASES)) {
                if (warmupDuration >= 0L) continue;
                warmupDuration = sentenceDuration;
                continue;
            }
            if (!RtpChatReply.containsAny(sentence, WAIT_PHRASES) || waitDuration >= 0L) continue;
            waitDuration = sentenceDuration;
        }
        boolean mentionsWarmup = RtpChatReply.containsAny(body, WARMUP_PHRASES);
        if (!RtpChatReply.containsAny(body, COMBAT_KEYWORDS) || RtpChatReply.containsAny(body, COMBAT_ENDED_PHRASES) || mentionsWarmup && (warmupDuration >= 0L || !RtpChatReply.containsAny(body, IN_COMBAT_PHRASES))) {
            boolean mentionsCancel = RtpChatReply.containsAny(body, CANCEL_PHRASES);
            if (firstDuration < 0L) {
                if (mentionsCancel) {
                    return new RtpChatReply(RtpReplyKind.CANCELLED, 0L);
                }
                return !mentionsWarmup && !RtpChatReply.containsAny(body, SEARCHING_PHRASES) ? NOT_RELEVANT : new RtpChatReply(RtpReplyKind.WARMUP, 0L);
            }
            if (warmupDuration >= 0L && cooldownDuration >= 0L) {
                return new RtpChatReply(RtpReplyKind.WARMUP, warmupDuration, cooldownDuration);
            }
            if (RtpChatReply.containsAny(body, COOLDOWN_PHRASES)) {
                return new RtpChatReply(RtpReplyKind.COOLDOWN, cooldownDuration >= 0L ? cooldownDuration : firstDuration);
            }
            if (mentionsWarmup) {
                return new RtpChatReply(RtpReplyKind.WARMUP, warmupDuration >= 0L ? warmupDuration : firstDuration);
            }
            if (mentionsCancel) {
                return new RtpChatReply(RtpReplyKind.CANCELLED, 0L);
            }
            return RtpChatReply.containsAny(body, WAIT_PHRASES) ? new RtpChatReply(RtpReplyKind.COOLDOWN, waitDuration >= 0L ? waitDuration : firstDuration) : NOT_RELEVANT;
        }
        return new RtpChatReply(RtpReplyKind.COMBAT, 0L);
    }

    public static long parseDurationMillis(String clause) {
        Matcher unitMatcher = UNIT_DURATION_PATTERN.matcher(clause);
        double totalMillis = 0.0;
        boolean foundUnit = false;
        while (unitMatcher.find()) {
            double amount;
            try {
                amount = Double.parseDouble(unitMatcher.group(1).replace(',', '.'));
            }
            catch (NumberFormatException ignored) {
                continue;
            }
            totalMillis += amount * (double)RtpChatReply.unitMillis(unitMatcher.group(2));
            foundUnit = true;
        }
        if (foundUnit) {
            return Math.round(totalMillis);
        }
        Matcher clockMatcher = CLOCK_DURATION_PATTERN.matcher(clause);
        return clockMatcher.find() ? ((long)Integer.parseInt(clockMatcher.group(1)) * 60L + (long)Integer.parseInt(clockMatcher.group(2))) * 1000L : -1L;
    }

    private static long unitMillis(String unit) {
        return switch (unit) {
            case "h", "hr", "hrs", "hour", "hours", "saat" -> 3600000L;
            case "m", "min", "mins", "minute", "minutes", "dakika", "dk" -> 60000L;
            default -> 1000L;
        };
    }

    public static boolean isChatFromPlayer(String chatLine, Iterable<String> playerNames) {
        String normalizedLine = RtpChatReply.normalizeChatText(chatLine);
        if (normalizedLine.isEmpty()) {
            return false;
        }
        for (String playerName : playerNames) {
            if (playerName == null || playerName.isBlank()) continue;
            String lowerName = playerName.toLowerCase(Locale.ROOT);
            int matchStart = normalizedLine.indexOf(lowerName);
            while (matchStart >= 0) {
                int matchEnd = matchStart + lowerName.length();
                if (!(matchStart > 0 && RtpChatReply.isNameCharacter(normalizedLine.charAt(matchStart - 1)) || matchEnd < normalizedLine.length() && RtpChatReply.isNameCharacter(normalizedLine.charAt(matchEnd)) || !RtpChatReply.isFollowedByChatSeparator(normalizedLine, matchEnd))) {
                    return true;
                }
                matchStart = normalizedLine.indexOf(lowerName, matchStart + 1);
            }
        }
        return false;
    }

    private static boolean isNameCharacter(char character) {
        return character >= 'a' && character <= 'z' || character >= '0' && character <= '9' || character == '_';
    }

    private static boolean isFollowedByChatSeparator(String line, int nameEnd) {
        int cursor;
        for (cursor = nameEnd; cursor < line.length() && cursor - nameEnd < 3 && " ])}".indexOf(line.charAt(cursor)) >= 0; ++cursor) {
        }
        if (cursor >= line.length()) {
            return false;
        }
        char separator = line.charAt(cursor);
        return CHAT_NAME_SEPARATORS.indexOf(separator) >= 0 ? true : (separator == '-' || separator == '=') && cursor + 1 < line.length() && line.charAt(cursor + 1) == '>';
    }

    public static String normalizeChatText(String rawText) {
        if (rawText == null) {
            return "";
        }
        String stripped = FORMATTING_CODE_PATTERN.matcher(rawText).replaceAll("");
        StringBuilder builder = new StringBuilder(stripped.length());
        for (int index = 0; index < stripped.length(); ++index) {
            char letter = stripped.charAt(index);
            int smallCapsIndex = SMALL_CAPS_LETTERS.indexOf(letter);
            int turkishIndex = TURKISH_LETTERS.indexOf(letter);
            if (smallCapsIndex >= 0) {
                builder.append(SMALL_CAPS_REPLACEMENTS.charAt(smallCapsIndex));
                continue;
            }
            if (turkishIndex >= 0) {
                builder.append(TURKISH_REPLACEMENTS.charAt(turkishIndex));
                continue;
            }
            if (letter == '\u2019' || letter == '\u2018') {
                builder.append('\'');
                continue;
            }
            if (letter == '\u0307') continue;
            builder.append(letter);
        }
        return builder.toString().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    private static boolean containsAny(String haystack, String[] phrases) {
        for (String phrase : phrases) {
            if (!haystack.contains(phrase)) continue;
            return true;
        }
        return false;
    }

    public RtpReplyKind replyKind() {
        return this.kind;
    }

    public long getFollowUpCooldownMillis() {
        return this.followUpCooldownMillis;
    }

    public static enum RtpReplyKind {
        NONE,
        COOLDOWN,
        WARMUP,
        CANCELLED,
        UNKNOWN_COMMAND,
        NO_PERMISSION,
        COMBAT;

    }
}
