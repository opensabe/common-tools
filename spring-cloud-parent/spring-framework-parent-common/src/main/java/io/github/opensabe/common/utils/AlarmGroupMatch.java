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
 * <p>Exact whitelist hits always match. Fuzzy {@code startsWith}/{@code endsWith} against short
 * codes is allowed only when the token contains a digit (e.g. {@code project1pm}), so English
 * words like {@code ImageUpload}/{@code award} do not collapse to {@code ad}/{@code rd}.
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
     * Fuzzy prefix/suffix matching is gated on at least one ASCII digit in the token.
     */
    static boolean allowsFuzzy(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c >= '0' && c <= '9') {
                return true;
            }
        }
        return false;
    }

    static boolean fuzzyMatchesKnown(String token, String known) {
        return token.startsWith(known) || token.endsWith(known);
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
            boolean starts = token.startsWith(known);
            boolean ends = token.endsWith(known);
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
