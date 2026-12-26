package io.github.lilfroggy.bingohelper.guide.editor;

import java.util.Locale;

final class GuideItemCount {
    private GuideItemCount() {}

    static int parse(String value) {
        String input = value == null ? "" : value.trim();
        if (!input.matches("[0-9]+|[0-9]{1,3}(,[0-9]{3})+")) {
            throw new IllegalArgumentException("Enter a whole item count from 1 to 2,147,483,647.");
        }
        try {
            int count = Integer.parseInt(input.replace(",", ""));
            if (count < 1) {
                throw new IllegalArgumentException("Enter a whole item count from 1 to 2,147,483,647.");
            }
            return count;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Enter a whole item count from 1 to 2,147,483,647.");
        }
    }

    static String format(int count) {
        return String.format(Locale.ROOT, "%,d", count);
    }
}
