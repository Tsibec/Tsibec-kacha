package com.tsibec.kacha;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 本子：一格一个果冻文件夹，底下是最近剪切和回收站。 */
public class BookActivity extends Base {
    private static final long AWAKE_MS = 3L * 24 * 3600 * 1000;
    private LinearLayout grid;
    private TextView clipsCount, trashCount;
    private View clipsRow, trashRow;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        baseInit();
        root.setBackgroundColor(pageBg());

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));
        IconView search = icon(IconView.SEARCH, "搜索", v ->
                startActivity(new Intent(this, FolderActivity.class).putExtra("mode", "search")));
        column.addView(topBar("本子", false, search), new LinearLayout.LayoutParams(-1, dp(52)));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(dp(20), dp(10), dp(20), dp(24));
        sv.addView(grid);
        column.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        column.addView(divider());
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(dp(18), 0, dp(18), dp(8));
        clipsCount = text("", 14, pal.dim);
        clipsRow = footRow("最近剪切", clipsCount, () ->
                startActivity(new Intent(this, MainActivity.class).putExtra("openHistory", true)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)));
        foot.addView(clipsRow);
        foot.addView(divider());
        trashCount = text("", 14, pal.dim);
        trashRow = footRow("回收站", trashCount, () ->
                startActivity(new Intent(this, FolderActivity.class).putExtra("mode", "trash")));
        foot.addView(trashRow);
        column.addView(foot);

        setContentView(root);
        applyBars(pageBg()); // 界面挂上以后状态栏控制器才存在
        logPosLater("search", search);
    }

    private View footRow(String label, TextView right, Runnable go) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(14), 0, dp(14));
        r.addView(text(label, 15, pal.ink), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(right);
        r.setOnClickListener(v -> go.run());
        return r;
    }

    @Override
    protected void onResume() {
        super.onResume();
        fill();
    }

    private void fill() {
        grid.removeAllViews();
        long now = System.currentTimeMillis();
        int n = notes.folders.size() + 1;
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.bottomMargin = dp(22);
                grid.addView(row, rl);
            }
            View cell = i < notes.folders.size() ? folderCell(notes.folders.get(i), now) : newCell();
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1);
            if (i % 2 == 0) cl.rightMargin = dp(8);
            else cl.leftMargin = dp(8);
            row.addView(cell, cl);
            logPosLater(i < notes.folders.size() ? "folder" + i : "newFolder", ((LinearLayout) cell).getChildAt(0));
        }
        if (n % 2 == 1) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));

        int clips = store.history().size(), trash = notes.trashCount();
        clipsCount.setText(clips + " 条 ›");
        trashCount.setText(trash + " 篇 ›");
        logPosLater("trashRow", trashRow);
        logPosLater("clipsRow", clipsRow);
    }

    private LinearLayout folderCell(Notes.Folder f, long now) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        BlobView b = new BlobView(this);
        b.set(Notes.COLORS[f.color], Notes.COLORS_DARK[f.color], now - f.opened < AWAKE_MS);
        b.setContentDescription(f.name);
        b.setOnClickListener(v -> {
            f.opened = System.currentTimeMillis();
            notes.save();
            startActivity(new Intent(this, FolderActivity.class).putExtra("folder", f.id));
        });
        b.setOnLongClickListener(v -> {
            folderSheet(f, r -> {
                closeSheet();
                fill();
            });
            return true;
        });
        c.addView(b, new LinearLayout.LayoutParams(-1, dp(100)));
        TextView name = text(f.name, 15, pal.ink);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(0, dp(12), 0, 0);
        c.addView(name);
        int k = notes.count(f);
        long last = notes.lastUpdated(f);
        c.addView(text(k + " 篇" + (last > 0 ? " · " + Notes.shortDate(last) : ""), 12, pal.dim));
        return c;
    }

    private LinearLayout newCell() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        BlobView b = new BlobView(this);
        b.setDashed(Palette.alpha(pal.dim, 0.7f));
        b.setContentDescription("新文件夹");
        b.setOnClickListener(v -> folderSheet(null, f -> {
            closeSheet();
            fill();
        }));
        c.addView(b, new LinearLayout.LayoutParams(-1, dp(100)));
        TextView name = text("新文件夹", 15, pal.dim);
        name.setPadding(0, dp(12), 0, 0);
        c.addView(name);
        return c;
    }
}
