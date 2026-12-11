package net.mizukilab.pit.util.chat;

import org.bukkit.entity.Player;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bukkit interprets the result a second time with String.format. Keep both slots and literal % intact. */
public final class ConfigChatFormat {
    private static final Pattern TOKENS = Pattern.compile("%[A-Za-z0-9.-]+_[^%\\r\\n]*%|%%|%(?:([12])\\$)?s");
    private static final char NAME = '\uFDD0', BODY = '\uFDD1', PERCENT = '\uFDD2';
    private static final Pattern GRADIENT = Pattern.compile("(?i)<(/?)gradient(?::[^<>]*)?>|<reset>");
    private static boolean insideGradient(String template, char slot) {
        int pos = template.indexOf(slot);
        if (pos < 0 || template.indexOf('<') < 0) return false;
        Matcher tags = GRADIENT.matcher(template);
        int depth = 0;
        while (tags.find() && tags.start() < pos) {
            if (tags.group(1) == null) depth = 0;
            else if (tags.group(1).isEmpty()) depth++;
            else depth = Math.max(0, depth - 1);
        }
        return depth > 0;
    }
    private ConfigChatFormat() { }
    public record Result(String format, String message) { }

    public static Result render(Player player, String template, String message) {
        Matcher tokens = TOKENS.matcher(template);
        StringBuilder safe = new StringBuilder();
        int implicit = 0, bodies = 0, names = 0;
        while (tokens.find()) {
            String token = tokens.group();
            if (token.equals("%%")) token = String.valueOf(PERCENT);
            else if (token.endsWith("s")) {
                int index = tokens.group(1) == null ? ++implicit : Integer.parseInt(tokens.group(1));
                if (index == 1) { token = String.valueOf(NAME); names++; }
                if (index == 2) { token = String.valueOf(BODY); bodies++; }
            }
            tokens.appendReplacement(safe, Matcher.quoteReplacement(token));
        }
        String source = DisplayText.expand(player, tokens.appendTail(safe).toString());
        // Expand only opaque glyphs inside a gradient. Player input is never interpreted as PAPI or markup.
        String sender = null;
        if (player != null && names == 1 && insideGradient(source, NAME)) {
            sender = CC.stripColor(CC.translate(player.getDisplayName()));
            source = source.replace(String.valueOf(NAME), String.valueOf(NAME).repeat(sender.codePointCount(0, sender.length())));
        }
        int glyphs = bodies == 1 && insideGradient(source, BODY) ? message.codePointCount(0, message.length()) : 0;
        if (glyphs > 1) source = source.replace(String.valueOf(BODY), String.valueOf(BODY).repeat(glyphs));
        String rendered = CC.translate(source);
        int first = rendered.indexOf(BODY), last = rendered.lastIndexOf(BODY);
        if (glyphs > 1 && first >= 0 && last > first) {
            StringBuilder styled = new StringBuilder();
            int offset = 0;
            for (int i = first; i <= last; i++) {
                char c = rendered.charAt(i);
                if (c != BODY) styled.append(c);
                else if (offset < message.length()) {
                    int cp = message.codePointAt(offset);
                    styled.appendCodePoint(cp);
                    offset += Character.charCount(cp);
                }
            }
            message = styled.toString();
            rendered = rendered.substring(0, first + 1) + rendered.substring(last + 1);
        }
        StringBuilder format = new StringBuilder();
        int senderOffset = 0;
        for (int i = 0; i < rendered.length(); i++) {
            char c = rendered.charAt(i);
            if (c == BODY) format.append("%2$s");
            else if (c == NAME && sender == null) format.append("%1$s");
            else if (c == NAME && senderOffset < sender.length()) {
                int cp = sender.codePointAt(senderOffset);
                if (cp == '%') format.append('%');
                format.appendCodePoint(cp);
                senderOffset += Character.charCount(cp);
            } else if (c == '%' || c == PERCENT) format.append("%%");
            else format.append(c);
        }
        return new Result(format.toString(), message);
    }
}
