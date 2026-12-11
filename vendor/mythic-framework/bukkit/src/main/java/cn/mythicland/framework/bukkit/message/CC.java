package cn.mythicland.framework.bukkit.message;

import cn.mythicland.framework.text.TextUtil;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;

/** Color-only renderer for administrator templates, including formatted PAPI results. */
public final class CC {
    // TAB and scoreboard ticks often render the same configured animation frame for many players.
    // Cache only the color transformation; placeholder resolution still runs for each subject.
    private static final java.util.Map<String, String> COLORS = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(128, .75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, String> e) { return size() > 256; }
            });
    /** Protocol 1.8 counts formatting codes towards its field limit. Keep code pairs and Unicode intact. */
    public static String limitLegacy(String text, int limit) {
        if (text.length() <= limit) return text;
        int end = limit;
        if (end > 0 && (text.charAt(end - 1) == '§' || Character.isHighSurrogate(text.charAt(end - 1)))) end--;
        return text.substring(0, end);
    }

    private CC() {}
    public static String translate(String text) {
        if (text == null || text.isEmpty()) return "";
        if (text.indexOf('<') < 0 && text.indexOf('#') < 0 && text.indexOf("&x") < 0 && text.indexOf("&X") < 0 && text.indexOf("§x") < 0 && text.indexOf("§X") < 0)
            return text.indexOf('&') < 0 ? text : TextUtil.translate(text);
        boolean cacheable = text.length() <= 512;
        String cached = cacheable ? COLORS.get(text) : null;
        if (cached != null) return cached;
        String result;
        if (hasStyleTag(text)) {
            // Keep a trailing color or reset: callers also format prefix/suffix fragments.
            String rendered = LEGACY.serialize(MINI.deserialize(normalize(text + '\u0001', true)));
            result = rendered.substring(0, rendered.length() - 1);
        } else result = normalize(text, false);
        result = downsample(result);
        if (cacheable) COLORS.put(text, result);
        return result;
    }

    private static final String CODES = "0123456789abcdefklmnor";
    private static final String[] TAGS = {"black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white",
            "obfuscated", "bold", "strikethrough", "underlined", "italic", "reset"};
    private static final Pattern TAG_NAME = Pattern.compile("(?i)<[!/]?([a-z_][a-z_0-9-]*|#[a-f0-9]{6})(?=[:>])");
    private static final Pattern TOKEN = Pattern.compile("(?i)</?!?(?:[a-z_][a-z_0-9-]*|#[a-f0-9]{6})(?::[^<>\\n]*)?>|\\\\#|[&§]x(?:[&§][0-9a-f]){6}|[&§]?#([0-9a-f]{6})|[&§]([0-9a-fk-or])");
    private static final MiniMessage MINI = MiniMessage.builder().tags(TagResolver.resolver(
            StandardTags.color(), StandardTags.gradient(), StandardTags.decorations(), StandardTags.reset())).build();
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder().character('§')
            .hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    public static boolean hasStyleTag(String template) {
        if (template == null || template.indexOf('<') < 0) return false;
        Matcher tags = TAG_NAME.matcher(template);
        while (tags.find()) if (MINI.tags().has(tags.group(1).toLowerCase(Locale.ROOT))) return true;
        return false;
    }

    private static String normalize(String text, boolean mini) {
        Matcher match = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        int activeDecorations = 0;
        while (match.find()) {
            String token = match.group();
            if (token.equals("\\#")) {
                match.appendReplacement(out, "#");
                continue;
            }
            if (token.charAt(0) == '<') continue; // In particular, do not rewrite gradient color arguments.
            String rgb = match.group(1);
            int code = match.group(2) == null ? -1 : CODES.indexOf(Character.toLowerCase(match.group(2).charAt(0)));
            if (rgb == null && code < 0) rgb = token.substring(2).replace("§", "").replace("&", "");
            String replacement;
            if (mini) {
                StringBuilder tags = new StringBuilder();
                if (rgb != null || code < 16) {
                    // A legacy color clears earlier legacy decorations, including inside a gradient.
                    for (int i = 16; i < 21; i++) if ((activeDecorations & (1 << i)) != 0)
                        tags.append("<!").append(TAGS[i]).append('>');
                    activeDecorations = 0;
                } else if (code == 21) activeDecorations = 0;
                else activeDecorations |= 1 << code;
                replacement = tags.append('<').append(rgb == null ? TAGS[code] : "#" + rgb).append('>').toString();
            } else if (rgb != null) {
                StringBuilder hex = new StringBuilder("§x");
                for (char digit : rgb.toLowerCase(Locale.ROOT).toCharArray()) hex.append('§').append(digit);
                replacement = hex.toString();
            } else replacement = "§" + CODES.charAt(code);
            match.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        return match.appendTail(out).toString();
    }
    private static final Pattern LEGACY_RGB = Pattern.compile("(?i)§x(?:§[0-9a-f]){6}");
    private static String downsample(String input) {
        Matcher colors = LEGACY_RGB.matcher(input);
        StringBuilder out = new StringBuilder();
        String previous = null;
        int end = 0;
        while (colors.find()) {
            String between = input.substring(end, colors.start());
            String color = nearestLegacyColor(colors.group().substring(2).replace("§", "")).toString();
            out.append(between);
            if (!color.equals(previous) || between.indexOf('§') >= 0) out.append(color);
            previous = color;
            end = colors.end();
        }
        return end == 0 ? input : out.append(input, end, input.length()).toString();
    }
    private static final LegacyColor[] LEGACY_COLORS = {
            new LegacyColor(ChatColor.BLACK, 0x000000),
            new LegacyColor(ChatColor.DARK_BLUE, 0x0000AA),
            new LegacyColor(ChatColor.DARK_GREEN, 0x00AA00),
            new LegacyColor(ChatColor.DARK_AQUA, 0x00AAAA),
            new LegacyColor(ChatColor.DARK_RED, 0xAA0000),
            new LegacyColor(ChatColor.DARK_PURPLE, 0xAA00AA),
            new LegacyColor(ChatColor.GOLD, 0xFFAA00),
            new LegacyColor(ChatColor.GRAY, 0xAAAAAA),
            new LegacyColor(ChatColor.DARK_GRAY, 0x555555),
            new LegacyColor(ChatColor.BLUE, 0x5555FF),
            new LegacyColor(ChatColor.GREEN, 0x55FF55),
            new LegacyColor(ChatColor.AQUA, 0x55FFFF),
            new LegacyColor(ChatColor.RED, 0xFF5555),
            new LegacyColor(ChatColor.LIGHT_PURPLE, 0xFF55FF),
            new LegacyColor(ChatColor.YELLOW, 0xFFFF55),
            new LegacyColor(ChatColor.WHITE, 0xFFFFFF)
    };

    private static ChatColor nearestLegacyColor(String hex) {
        int rgb = Integer.parseInt(hex, 16);
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;

        LegacyColor bestMatch = LEGACY_COLORS[0];
        int bestDistance = Integer.MAX_VALUE;
        for (LegacyColor candidate : LEGACY_COLORS) {
            int candidateRed = (candidate.rgb() >> 16) & 0xFF;
            int candidateGreen = (candidate.rgb() >> 8) & 0xFF;
            int candidateBlue = candidate.rgb() & 0xFF;

            int redDelta = red - candidateRed;
            int greenDelta = green - candidateGreen;
            int blueDelta = blue - candidateBlue;
            int distance = redDelta * redDelta + greenDelta * greenDelta + blueDelta * blueDelta;
            if (distance < bestDistance) {
                bestDistance = distance;
                bestMatch = candidate;
            }
        }
        return bestMatch.chatColor();
    }

    private record LegacyColor(ChatColor chatColor, int rgb) {
    }
}
