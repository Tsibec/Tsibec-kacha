package com.tsibec.kacha;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** 设置、草稿、剪切记录、今晚次数，全部存在手机本地。 */
final class Store {
    static final int MODE_FOLLOW = 0, MODE_DAY = 1, MODE_NIGHT = 2;
    static final int HISTORY_MAX = 20;
    static final long DAY_MS = 24L * 3600 * 1000;

    static final class Item {
        final long time;
        final String text;

        Item(long time, String text) {
            this.time = time;
            this.text = text;
        }
    }

    private final SharedPreferences sp;

    Store(Context c) {
        sp = c.getSharedPreferences("kacha", Context.MODE_PRIVATE);
    }

    int mode() { return sp.getInt("mode", MODE_FOLLOW); }
    int flavor() { return sp.getInt("flavor", Palette.MINT); }
    int fontSize() { return sp.getInt("fontSize", 17); }
    boolean enterCut() { return sp.getBoolean("enterCut", false); }
    boolean dim() { return sp.getBoolean("dim", true); }
    boolean keepOn() { return sp.getBoolean("keepOn", true); }
    boolean haptic() { return sp.getBoolean("haptic", true); }
    boolean autoClear() { return sp.getBoolean("autoClear", true); }
    String draft() { return sp.getString("draft", ""); }

    void put(String key, int v) { sp.edit().putInt(key, v).apply(); }
    void put(String key, boolean v) { sp.edit().putBoolean(key, v).apply(); }
    void setDraft(String s) { sp.edit().putString("draft", s).apply(); }
    String str(String key) { return sp.getString(key, ""); }
    void put(String key, String v) { sp.edit().putString(key, v).apply(); }

    List<Item> history() {
        List<Item> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("history", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                out.add(new Item(o.getLong("t"), o.getString("s")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private void saveHistory(List<Item> list) {
        JSONArray a = new JSONArray();
        try {
            for (Item it : list) a.put(new JSONObject().put("t", it.time).put("s", it.text));
        } catch (Exception ignored) {
        }
        sp.edit().putString("history", a.toString()).apply();
    }

    void addHistory(String text, long now) {
        List<Item> list = history();
        for (int i = list.size() - 1; i >= 0; i--) {
            if (list.get(i).text.equals(text)) list.remove(i);
        }
        list.add(0, new Item(now, text));
        while (list.size() > HISTORY_MAX) list.remove(list.size() - 1);
        saveHistory(list);
    }

    void clearHistory() { saveHistory(new ArrayList<Item>()); }

    void purgeOld(long now) {
        if (!autoClear()) return;
        List<Item> list = history();
        boolean changed = false;
        for (int i = list.size() - 1; i >= 0; i--) {
            if (now - list.get(i).time > DAY_MS) {
                list.remove(i);
                changed = true;
            }
        }
        if (changed) saveHistory(list);
    }

    /** 「今晚」从早上 5 点算起，熬夜过了零点还算同一晚。 */
    static long dayKey(long now) {
        long local = now + TimeZone.getDefault().getOffset(now);
        return (local - 5L * 3600 * 1000) / DAY_MS;
    }

    int count(long day) {
        return sp.getLong("countDay", -1) == day ? sp.getInt("count", 0) : 0;
    }

    void setCount(long day, int n) {
        sp.edit().putLong("countDay", day).putInt("count", Math.max(0, n)).apply();
    }
}
