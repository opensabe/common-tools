/*
 * Copyright 2025 opensabe-tech
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.opensabe.common.utils;

/**
 * Shared alarm-group token matching for {@link AlarmUtil#extractGroup(String)} and
 * {@link AlarmMetrics#boundGroupTag(String)}.
 *
 * <p>Exact whitelist hits always match. Fuzzy matching against short codes additionally requires:
 * <ul>
 *   <li>at least one ASCII digit in the token</li>
 *   <li>no whitespace (blocks title phrases like {@code Alarm-V3 … Award})</li>
 *   <li>a boundary at the join: suffix match only if the char before the code is digit/{@code -}/{@code _}
 *       (blocks {@code …award} → {@code rd}); prefix match if the char after is digit/{@code -}/{@code _}
 *       or the remainder contains a digit (keeps {@code pmproject3})</li>
 * </ul>
 */
final class AlarmGroupMatch {

    private AlarmGroupMatch() {
    }

    static String normalizeToken(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * Fuzzy matching requires a digit and forbids whitespace inside the token.
     */
    static boolean allowsFuzzy(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        boolean hasDigit = false;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (Character.isWhitespace(c)) {
                return false;
            }
            if (c >= '0' && c <= '9') {
                hasDigit = true;
            }
        }
        return hasDigit;
    }

    static boolean fuzzyMatchesKnown(String token, String known) {
        return fuzzyStartsWith(token, known) || fuzzyEndsWith(token, known);
    }

    static boolean fuzzyStartsWith(String token, String known) {
        if (known == null || known.isEmpty() || !token.startsWith(known) || token.length() <= known.length()) {
            return false;
        }
        char next = token.charAt(known.length());
        if (isBoundaryChar(next)) {
            return true;
        }
        if (isAsciiLetter(next)) {
            for (int i = known.length(); i < token.length(); i++) {
                char c = token.charAt(i);
                if (c >= '0' && c <= '9') {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean fuzzyEndsWith(String token, String known) {
        if (known == null || known.isEmpty() || !token.endsWith(known) || token.length() <= known.length()) {
            return false;
        }
        char prev = token.charAt(token.length() - known.length() - 1);
        // Require digit/separator before the code — rejects English suffixes like "award" → "rd".
        return isBoundaryChar(prev);
    }

    private static boolean isBoundaryChar(char c) {
        return (c >= '0' && c <= '9') || c == '-' || c == '_';
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    /**
     * First known group that fuzzily matches {@code token} (iteration order of {@code knownGroups}).
     * Caller must ensure {@link #allowsFuzzy(String)} is true.
     */
    static String firstFuzzyKnown(String token, Iterable<String> knownGroups) {
        for (String known : knownGroups) {
            if (fuzzyMatchesKnown(token, known)) {
                return known;
            }
        }
        return null;
    }

    /**
     * Longest fuzzy known match; on length ties prefer {@code endsWith}, then lexicographically smaller.
     * Caller must ensure {@link #allowsFuzzy(String)} is true.
     */
    static String bestFuzzyKnown(String token, Iterable<String> knownGroups) {
        String best = null;
        boolean bestEnds = false;
        for (String known : knownGroups) {
            boolean starts = fuzzyStartsWith(token, known);
            boolean ends = fuzzyEndsWith(token, known);
            if (!starts && !ends) {
                continue;
            }
            if (best == null
                    || known.length() > best.length()
                    || (known.length() == best.length() && ends && !bestEnds)
                    || (known.length() == best.length() && ends == bestEnds && known.compareTo(best) < 0)) {
                best = known;
                bestEnds = ends;
            }
        }
        return best;
    }
}
