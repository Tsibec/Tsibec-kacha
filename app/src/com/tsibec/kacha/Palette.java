package com.tsibec.kacha;

import android.graphics.Color;

/** 一种口味 + 白天/夜间 对应的一整套颜色。数值来自设计稿。 */
final class Palette {
    static final int MINT = 0, STRAW = 1, LEMON = 2, GRAPE = 3;
    static final String[] NAMES = {"薄荷", "草莓", "柠檬", "葡萄"};
    static final int[] JELLY = {0xFF6EDDB8, 0xFFFF7EB0, 0xFFFFD966, 0xFFB79CFF};
    static final int[] JELLY_DARK = {0xFF2E8F6F, 0xFFC2457A, 0xFFB8901E, 0xFF6E4FC9};
    // 天空、远山、中山、近山
    private static final int[][] NIGHT = {
            {0xFF10262A, 0xFF1A3D3E, 0xFF215050, 0xFF2A6360},
            {0xFF28111F, 0xFF3D1A2E, 0xFF4E2139, 0xFF612945},
            {0xFF241D0C, 0xFF3A2F12, 0xFF4A3C17, 0xFF5C4B1C},
            {0xFF1A1330, 0xFF2A2050, 0xFF352862, 0xFF413175}};
    private static final int[][] DAY = {
            {0xFFE3F7EF, 0xFFBFEBD9, 0xFF9FE0C8, 0xFF7FD4B6},
            {0xFFFFE9F1, 0xFFFFC9DC, 0xFFFFB0CB, 0xFFFF97BA},
            {0xFFFFF5D6, 0xFFFFE7A0, 0xFFFFDB7E, 0xFFFFCF5C},
            {0xFFEFE8FF, 0xFFD9CCFF, 0xFFC8B6FF, 0xFFB7A0FF}};
    static final int[] CANDY = {0xFFFF7EB0, 0xFF6EDDB8, 0xFFFFD966, 0xFFB79CFF, 0xFF7FC8FF};
    static final int FACE = 0xFF2A1438;

    final int flavor;
    final boolean day;
    final int sky, hill1, hill2, hill3, jelly, jellyDark;
    final int ink, dim, paper, paperDot, sheet, line, accentText;
    final int[] confetti;

    Palette(int flavor, boolean day) {
        this.flavor = flavor;
        this.day = day;
        int[] p = day ? DAY[flavor] : NIGHT[flavor];
        sky = p[0];
        hill1 = p[1];
        hill2 = p[2];
        hill3 = p[3];
        jelly = JELLY[flavor];
        jellyDark = JELLY_DARK[flavor];
        if (day) {
            ink = 0xFF3A1F45;
            dim = 0xFF9C8AA0;
            paper = 0xFFFFFFFF;
            paperDot = mix(0xFFFFFFFF, ink, 0.10f);
            sheet = 0xFFFFFFFF;
            line = mix(0xFFFFFFFF, ink, 0.08f);
            accentText = jellyDark;
        } else {
            ink = 0xFFFFF4F8;
            dim = 0xFFA99BB8;
            paper = mix(sky, 0xFFFFFFFF, 0.07f);
            paperDot = mix(paper, 0xFFFFFFFF, 0.10f);
            sheet = mix(sky, 0xFFFFFFFF, 0.10f);
            line = mix(sheet, 0xFFFFFFFF, 0.10f);
            accentText = jelly;
        }
        confetti = new int[]{jelly, 0xFFFF9EC4, 0xFFFFE07A, 0xFF9FD8FF};
    }

    static int mix(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    static int alpha(int c, float a) {
        return (Math.round(a * 255) << 24) | (c & 0x00FFFFFF);
    }
}
