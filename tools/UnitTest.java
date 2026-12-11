package com.tsibec.kacha;

import java.util.Calendar;

public final class UnitTest {
    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void eq(Object actual, Object expected, String msg) {
        if (actual == null ? expected != null : !actual.equals(expected)) {
            throw new AssertionError(msg + ": expected=[" + expected + "] actual=[" + actual + "]");
        }
    }

    public static void main(String[] args) {
        // 1. Notes.firstSentence
        eq(Notes.firstSentence("  第一句。第二句"), "第一句", "firstSentence stop at 。");
        eq(Notes.firstSentence("你好！世界"), "你好", "firstSentence stop at ！");
        eq(Notes.firstSentence("第一行\n第二行"), "第一行", "firstSentence stop at newline");
        eq(Notes.firstSentence("一二三四五六七八九十一二三四五六七八九十"), "一二三四五六七八九十一二三四五六七八", "firstSentence max 18 chars");

        // 2. Notes.countChars
        eq(Notes.countChars("hello 世界\u3000\n\t!"), 8, "countChars ignores ASCII & full-width space");

        // 3. Notes.displayTitle
        Notes.Note titled = new Notes.Note();
        titled.title = "我的标题";
        titled.created = System.currentTimeMillis();
        eq(Notes.displayTitle(titled), "我的标题", "displayTitle keeps non-empty title");

        Notes.Note untitled = new Notes.Note();
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.NOVEMBER, 15, 22, 30, 0);
        untitled.created = cal.getTimeInMillis();
        eq(Notes.displayTitle(untitled), "11月15日 夜", "displayTitle night fallback");

        // 4. Notes.shortDate & Notes.monthLabel
        long now = System.currentTimeMillis();
        eq(Notes.shortDate(now), "今天", "shortDate today");
        eq(Notes.monthLabel(now), "这个月", "monthLabel this month");

        // 5. Store.dayKey 5am boundary
        Calendar before5 = Calendar.getInstance();
        before5.set(2026, Calendar.DECEMBER, 4, 4, 59, 0);
        before5.set(Calendar.MILLISECOND, 0);
        Calendar after5 = Calendar.getInstance();
        after5.set(2026, Calendar.DECEMBER, 4, 5, 1, 0);
        after5.set(Calendar.MILLISECOND, 0);
        long k1 = Store.dayKey(before5.getTimeInMillis());
        long k2 = Store.dayKey(after5.getTimeInMillis());
        check(k2 == k1 + 1, "Store.dayKey should increment at 05:00 local time");

        System.out.println("OK: kacha UnitTest passed (5 groups)");
    }
}
