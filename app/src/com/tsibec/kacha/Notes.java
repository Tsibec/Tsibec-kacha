package com.tsibec.kacha;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 本子：文件夹和随笔，存在应用自己的目录里（files/notes/）。
 * index.json 记目录信息，每篇正文单独一个 txt，写文件先写临时文件再改名，断电也不会写坏。
 */
final class Notes {
    static final long TRASH_KEEP_MS = 30L * 24 * 3600 * 1000;
    static final int[] COLORS = {0xFF6EDDB8, 0xFFFF7EB0, 0xFFFFD966, 0xFFB79CFF, 0xFF7FC8FF};
    static final int[] COLORS_DARK = {0xFF2E8F6F, 0xFFC2457A, 0xFFB8901E, 0xFF6E4FC9, 0xFF3B86BF};

    static final class Folder {
        String id, name;
        int color;
        long created, opened;
    }

    static final class Note {
        String id, folder, title = "";
        long created, updated, deleted;
        boolean pinned;
    }

    private static Notes inst;

    static synchronized Notes get(Context c) {
        if (inst == null) inst = new Notes(c.getApplicationContext());
        return inst;
    }

    private final File dir;
    final List<Folder> folders = new ArrayList<>();
    final List<Note> notes = new ArrayList<>();

    private Notes(Context c) {
        dir = new File(c.getFilesDir(), "notes");
        dir.mkdirs();
        load();
        purgeTrash(System.currentTimeMillis());
        if (folders.isEmpty()) {
            addFolder("随笔", 0);
        }
    }

    // ---------- 读写 ----------

    private void load() {
        try {
            JSONObject o = new JSONObject(readFile(new File(dir, "index.json")));
            JSONArray fa = o.optJSONArray("folders");
            for (int i = 0; fa != null && i < fa.length(); i++) {
                JSONObject j = fa.getJSONObject(i);
                Folder f = new Folder();
                f.id = j.getString("id");
                f.name = j.getString("name");
                f.color = j.optInt("color", 0);
                f.created = j.optLong("created");
                f.opened = j.optLong("opened");
                folders.add(f);
            }
            JSONArray na = o.optJSONArray("notes");
            for (int i = 0; na != null && i < na.length(); i++) {
                JSONObject j = na.getJSONObject(i);
                Note n = new Note();
                n.id = j.getString("id");
                n.folder = j.getString("folder");
                n.title = j.optString("title", "");
                n.created = j.optLong("created");
                n.updated = j.optLong("updated");
                n.deleted = j.optLong("deleted");
                n.pinned = j.optBoolean("pinned");
                notes.add(n);
            }
        } catch (Exception ignored) {
        }
    }

    synchronized void save() {
        try {
            JSONArray fa = new JSONArray();
            for (Folder f : folders) {
                fa.put(new JSONObject().put("id", f.id).put("name", f.name).put("color", f.color)
                        .put("created", f.created).put("opened", f.opened));
            }
            JSONArray na = new JSONArray();
            for (Note n : notes) {
                na.put(new JSONObject().put("id", n.id).put("folder", n.folder).put("title", n.title)
                        .put("created", n.created).put("updated", n.updated).put("deleted", n.deleted)
                        .put("pinned", n.pinned));
            }
            writeFile(new File(dir, "index.json"), new JSONObject().put("folders", fa).put("notes", na).toString());
        } catch (Exception ignored) {
        }
    }

    private static String readFile(File f) {
        if (!f.exists()) return "";
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static void writeFile(File f, String s) throws Exception {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(s.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        if (!tmp.renameTo(f)) throw new Exception("rename");
    }

    private static String newId() {
        return Long.toString(System.currentTimeMillis(), 36) + Integer.toString((int) (Math.random() * 1296), 36);
    }

    // ---------- 文件夹 ----------

    Folder folder(String id) {
        for (Folder f : folders) if (f.id.equals(id)) return f;
        return null;
    }

    Folder addFolder(String name, int color) {
        Folder f = new Folder();
        f.id = newId();
        f.name = name;
        f.color = color;
        f.created = f.opened = System.currentTimeMillis();
        folders.add(f);
        save();
        return f;
    }

    /** 删文件夹：里面的随笔进回收站（恢复时回到「随笔」或第一个文件夹）。 */
    void deleteFolder(Folder f) {
        long now = System.currentTimeMillis();
        for (Note n : notes) if (n.folder.equals(f.id) && n.deleted == 0) n.deleted = now;
        folders.remove(f);
        save();
    }

    int count(Folder f) {
        int k = 0;
        for (Note n : notes) if (n.folder.equals(f.id) && n.deleted == 0) k++;
        return k;
    }

    long lastUpdated(Folder f) {
        long t = 0;
        for (Note n : notes) if (n.folder.equals(f.id) && n.deleted == 0) t = Math.max(t, n.updated);
        return t;
    }

    // ---------- 随笔 ----------

    Note note(String id) {
        for (Note n : notes) if (n.id.equals(id)) return n;
        return null;
    }

    String body(Note n) { return readFile(new File(dir, n.id + ".txt")); }

    Note add(String folderId, String title, String body) {
        Note n = new Note();
        n.id = newId();
        n.folder = folderId;
        n.title = title == null ? "" : title.trim();
        n.created = n.updated = System.currentTimeMillis();
        notes.add(n);
        setBody(n, body);
        save();
        return n;
    }

    void setBody(Note n, String body) {
        try {
            writeFile(new File(dir, n.id + ".txt"), body);
        } catch (Exception ignored) {
        }
    }

    void touch(Note n) {
        n.updated = System.currentTimeMillis();
        save();
    }

    void trash(Note n) {
        n.deleted = System.currentTimeMillis();
        save();
    }

    void restore(Note n) {
        n.deleted = 0;
        if (folder(n.folder) == null) {
            Folder home = null;
            for (Folder f : folders) if (f.name.equals("随笔")) home = f;
            if (home == null && !folders.isEmpty()) home = folders.get(0);
            if (home == null) home = addFolder("随笔", 0);
            n.folder = home.id;
        }
        save();
    }

    void destroy(Note n) {
        notes.remove(n);
        new File(dir, n.id + ".txt").delete();
        save();
    }

    void purgeTrash(long now) {
        boolean changed = false;
        for (int i = notes.size() - 1; i >= 0; i--) {
            Note n = notes.get(i);
            if (n.deleted > 0 && now - n.deleted > TRASH_KEEP_MS) {
                notes.remove(i);
                new File(dir, n.id + ".txt").delete();
                changed = true;
            }
        }
        if (changed) save();
    }

    /** 文件夹里的随笔：置顶的在前，其余按最后修改时间从新到旧。folderId 为 null 时是回收站。 */
    List<Note> list(String folderId) {
        List<Note> out = new ArrayList<>();
        for (Note n : notes) {
            if (folderId == null ? n.deleted > 0 : n.deleted == 0 && n.folder.equals(folderId)) out.add(n);
        }
        Collections.sort(out, (a, b) -> {
            if (folderId != null && a.pinned != b.pinned) return a.pinned ? -1 : 1;
            long x = folderId == null ? a.deleted : a.updated, y = folderId == null ? b.deleted : b.updated;
            return Long.compare(y, x);
        });
        return out;
    }

    int trashCount() {
        int k = 0;
        for (Note n : notes) if (n.deleted > 0) k++;
        return k;
    }

    /** 搜标题和正文，不分大小写。folderId 为 null 时搜全部文件夹。 */
    List<Note> search(String q, String folderId) {
        List<Note> out = new ArrayList<>();
        String k = q.trim().toLowerCase(Locale.ROOT);
        if (k.isEmpty()) return out;
        for (Note n : notes) {
            if (n.deleted > 0) continue;
            if (folderId != null && !n.folder.equals(folderId)) continue;
            if (n.title.toLowerCase(Locale.ROOT).contains(k) || body(n).toLowerCase(Locale.ROOT).contains(k)) out.add(n);
        }
        Collections.sort(out, (a, b) -> Long.compare(b.updated, a.updated));
        return out;
    }

    // ---------- 显示用 ----------

    /** 没写标题时用日期，例如「11月15日 夜」。 */
    static String displayTitle(Note n) {
        if (!n.title.isEmpty()) return n.title;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(n.created);
        int h = c.get(Calendar.HOUR_OF_DAY);
        String part = h < 5 || h >= 20 ? "夜" : h < 11 ? "早上" : h < 14 ? "中午" : "下午";
        return (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日 " + part;
    }

    /** 从正文取第一句当标题建议，最多 18 个字。 */
    static String firstSentence(String body) {
        String s = body.trim();
        int end = s.length();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\n' || ch == '。' || ch == '！' || ch == '？' || ch == '，' || ch == '!' || ch == '?' || ch == ',') {
                end = i;
                break;
            }
        }
        s = s.substring(0, end).trim();
        if (s.codePointCount(0, s.length()) > 18) s = s.substring(0, s.offsetByCodePoints(0, 18));
        return s;
    }

    /** 列表里的时间：今天显示「今天」，一周内显示周几，其余显示日期。 */
    static String shortDate(long t) {
        Calendar now = Calendar.getInstance(), c = Calendar.getInstance();
        c.setTimeInMillis(t);
        if (now.get(Calendar.YEAR) == c.get(Calendar.YEAR) && now.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)) return "今天";
        long days = (startOfDay(now) - startOfDay(c)) / (24L * 3600 * 1000);
        if (days == 1) return "昨天";
        if (days < 7 && days > 0) return new String[]{"周日", "周一", "周二", "周三", "周四", "周五", "周六"}[c.get(Calendar.DAY_OF_WEEK) - 1];
        if (now.get(Calendar.YEAR) == c.get(Calendar.YEAR)) return (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日";
        return c.get(Calendar.YEAR) + "年" + (c.get(Calendar.MONTH) + 1) + "月" + c.get(Calendar.DAY_OF_MONTH) + "日";
    }

    private static long startOfDay(Calendar src) {
        Calendar c = (Calendar) src.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** 列表分组：这个月、上个月，更早的写年月。 */
    static String monthLabel(long t) {
        Calendar now = Calendar.getInstance(), c = Calendar.getInstance();
        c.setTimeInMillis(t);
        int diff = (now.get(Calendar.YEAR) - c.get(Calendar.YEAR)) * 12 + now.get(Calendar.MONTH) - c.get(Calendar.MONTH);
        if (diff <= 0) return "这个月";
        if (diff == 1) return "上个月";
        return c.get(Calendar.YEAR) + "年" + (c.get(Calendar.MONTH) + 1) + "月";
    }

    static int countChars(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            if (!Character.isWhitespace(cp) && cp != 0x3000) n++;
            i += Character.charCount(cp);
        }
        return n;
    }

    // ---------- 导出 ----------

    private static String safeName(String s) {
        String t = s.replaceAll("[\\\\/:*?\"<>|\\n\\r\\t]", " ").trim();
        return t.isEmpty() ? "未命名" : t;
    }

    /** 把全部随笔（不含回收站）按文件夹打成 zip，每篇一个 md。 */
    void writeZip(OutputStream os) throws Exception {
        SimpleDateFormat full = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        try (ZipOutputStream zip = new ZipOutputStream(os)) {
            Set<String> used = new HashSet<>();
            for (Folder f : folders) {
                for (Note n : list(f.id)) {
                    String base = safeName(f.name) + "/" + safeName(displayTitle(n));
                    String path = base + ".md";
                    for (int k = 2; used.contains(path); k++) path = base + " (" + k + ").md";
                    used.add(path);
                    zip.putNextEntry(new ZipEntry(path));
                    String md = "# " + displayTitle(n) + "\n\n" + full.format(new Date(n.created)) + "\n\n" + body(n) + "\n";
                    zip.write(md.getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
        }
    }

    /** 安卓 10 以上直接存进「文档/打哈」，返回给用户看的位置；更老的系统返回 null，由调用方让用户自己选位置。 */
    String exportToDocuments(Context c) throws Exception {
        if (Build.VERSION.SDK_INT < 29) return null;
        String name = "打哈导出-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(new Date()) + ".zip";
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/zip");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS + "/打哈");
        Uri uri = c.getContentResolver().insert(MediaStore.Files.getContentUri("external"), v);
        if (uri == null) throw new Exception("insert");
        try (OutputStream os = c.getContentResolver().openOutputStream(uri)) {
            writeZip(os);
        }
        return "文档/打哈/" + name;
    }
}
