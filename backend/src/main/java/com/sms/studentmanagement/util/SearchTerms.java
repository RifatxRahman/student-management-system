package com.sms.studentmanagement.util;

/**
 * DB-02: search term পরিষ্কার করা — trim, একাধিক space এক, LIKE wildcard (`%`, `_`) ও escape
 * character (`\`) বাদ। এতে কেউ `%` লিখলে সব সারি মিলে যায় না।
 */
public final class SearchTerms {

    private SearchTerms() {
    }

    /** খালি/শুধু wildcard হলে {@code null} — মানে কোনো search filter নেই। */
    public static String clean(String q) {
        if (q == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(q.length());
        boolean lastSpace = false;
        for (int i = 0; i < q.length(); i++) {
            char c = q.charAt(i);
            if (c == '%' || c == '_' || c == '\\') {
                continue;
            }
            if (Character.isWhitespace(c)) {
                if (!lastSpace) {
                    sb.append(' ');
                }
                lastSpace = true;
            } else {
                sb.append(c);
                lastSpace = false;
            }
        }
        String cleaned = sb.toString().trim();
        return cleaned.isEmpty() ? null : cleaned;
    }
}
