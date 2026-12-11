package com.tsibec.kacha;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 一个文件夹里的随笔列表；mode=trash 是回收站，mode=search 是搜全部。 */
public class FolderActivity extends Base {
    private String mode, folderId;
    private Notes.Folder folder;
    private LinearLayout list;
    private EditText query;
    private TextView titleView;
    private View dot;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        baseInit();
        mode = getIntent().getStringExtra("mode");
        if (mode == null) mode = "folder";
        folderId = getIntent().getStringExtra("folder");
        folder = folderId == null ? null : notes.folder(folderId);
        if (mode.equals("folder") && folder == null) {
            finish();
            return;
        }
        root.setBackgroundColor(pageBg());

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar;
        if (mode.equals("folder")) {
            IconView more = icon(IconView.MORE, "文件夹设置", v -> folderSheet(folder, r -> {
                closeSheet();
                if (r == null) finish();
                else showFolderTitle();
            }));
            bar = topBar(folder.name, true, more);
            dot = new View(this);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(12), dp(12));
            dl.rightMargin = dp(8);
            bar.addView(dot, 1, dl);
        } else if (mode.equals("trash")) {
            bar = topBar("回收站", false);
            TextView clear = twoTap("清空", "再点一下清空", 15, pal.accentText, () -> {
                for (Notes.Note n : notes.list(null)) notes.destroy(n);
                fill();
            });
            clear.setPadding(dp(10), dp(8), dp(14), dp(8));
            bar.addView(clear);
        } else {
            bar = topBar("搜索", false);
        }
        titleView = (TextView) bar.findViewWithTag("title");
        column.addView(bar, new LinearLayout.LayoutParams(-1, dp(52)));

        if (!mode.equals("trash")) {
            query = field("", mode.equals("folder") ? "在「" + folder.name + "」里搜" : "搜全部随笔的标题和正文");
            query.setBackground(round(pal.day ? Palette.mix(pageBg(), pal.ink, 0.06f) : pal.paper, 999));
            query.setPadding(dp(16), dp(10), dp(16), dp(10));
            query.addTextChangedListener(new SimpleWatcher(s -> fill()));
            LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(-1, -2);
            ql.setMargins(dp(16), dp(2), dp(16), dp(4));
            column.addView(query, ql);
        }

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, dp(96));
        sv.addView(list);
        column.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        if (mode.equals("folder")) {
            toastLift = dp(64); // 提示框放到「写一篇」上面
            TextView write = jellyButton("写一篇", 17);
            write.setOnClickListener(v -> startActivity(new Intent(this, NoteActivity.class).putExtra("folder", folder.id)));
            FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.BOTTOM);
            wl.setMargins(0, 0, dp(18), dp(22));
            root.addView(write, wl);
            logPosLater("write", write);
            showFolderTitle();
        }
        setContentView(root);
        applyBars(pageBg()); // 界面挂上以后状态栏控制器才存在
        if (mode.equals("search")) showKeyboard(query);
    }

    private void showFolderTitle() {
        titleView.setText(folder.name);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Notes.COLORS[folder.color]);
        dot.setBackground(g);
        if (query != null) query.setHint("在「" + folder.name + "」里搜");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (list != null) fill();
    }

    private void fill() {
        list.removeAllViews();
        String q = query == null ? "" : query.getText().toString().trim();
        List<Notes.Note> items;
        if (mode.equals("trash")) items = notes.list(null);
        else if (mode.equals("search")) items = notes.search(q, null);
        else items = q.isEmpty() ? notes.list(folder.id) : notes.search(q, folder.id);

        if (items.isEmpty()) {
            String msg = mode.equals("trash") ? "回收站是空的。删掉的随笔会在这里放 30 天。"
                    : mode.equals("search") ? (q.isEmpty() ? "输入要找的字。" : "没找到「" + q + "」。")
                    : !q.isEmpty() ? "这个文件夹里没有「" + q + "」。"
                    : "这里还没有随笔。点「写一篇」开始，或者在首页写完点「存进本子」。";
            TextView e = text(msg, 14, pal.dim);
            e.setLineSpacing(0, 1.4f);
            e.setPadding(dp(20), dp(30), dp(20), dp(20));
            list.addView(e);
            return;
        }
        boolean grouped = mode.equals("folder") && q.isEmpty();
        String lastLabel = null;
        int idx = 0;
        for (Notes.Note n : items) {
            if (grouped) {
                String label = n.pinned ? "置顶" : Notes.monthLabel(n.updated);
                if (!label.equals(lastLabel)) {
                    TextView h = text(label, 12, pal.dim);
                    h.setPadding(dp(20), dp(16), dp(20), dp(4));
                    list.addView(h);
                    lastLabel = label;
                }
            }
            View row = row(n);
            list.addView(row);
            if (idx == 0) logPosLater("note0", row);
            idx++;
        }
        if (mode.equals("trash")) {
            TextView tip = text("点一篇可以恢复或者彻底删除。放进来 30 天后自动删掉。", 12, pal.dim);
            tip.setPadding(dp(20), dp(14), dp(20), 0);
            list.addView(tip);
        }
    }

    private View row(Notes.Note n) {
        LinearLayout front = new LinearLayout(this);
        front.setOrientation(LinearLayout.VERTICAL);
        front.setBackgroundColor(pageBg());
        front.setPadding(dp(20), dp(11), dp(20), 0);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text((n.pinned && !mode.equals("trash") ? "★ " : "") + Notes.displayTitle(n), 16, pal.ink);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        String right;
        if (mode.equals("trash")) {
            long left = Notes.TRASH_KEEP_MS - (System.currentTimeMillis() - n.deleted);
            right = Math.max(1, (int) Math.ceil(left / (24.0 * 3600 * 1000))) + " 天后删";
        } else {
            right = Notes.shortDate(n.updated);
            if (mode.equals("search")) {
                Notes.Folder f = notes.folder(n.folder);
                if (f != null) right = f.name + " · " + right;
            }
        }
        TextView d = text(right, 11, pal.dim);
        d.setPadding(dp(10), 0, 0, 0);
        head.addView(d);
        front.addView(head);

        String body = notes.body(n).trim().replaceAll("\\s+", " ");
        if (body.length() > 120) body = body.substring(0, 120);
        if (!body.isEmpty()) {
            TextView p = text(body, 13, pal.dim);
            p.setMaxLines(2);
            p.setEllipsize(TextUtils.TruncateAt.END);
            p.setLineSpacing(0, 1.25f);
            p.setPadding(0, dp(3), 0, 0);
            front.addView(p);
        }
        View div = divider();
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.8f)));
        dl.topMargin = dp(11);
        front.addView(div, dl);

        front.setOnClickListener(v -> {
            if (mode.equals("trash")) trashMenu(n);
            else startActivity(new Intent(this, NoteActivity.class).putExtra("note", n.id));
        });
        if (mode.equals("trash")) return front;
        front.setOnLongClickListener(v -> {
            noteMenu(n, this::fill, this::fill);
            return true;
        });
        return new SwipeRow(this, front, 0xFFE0607E, "删除", () -> {
            notes.trash(n);
            fill();
            showToast("放进回收站了", "撤销", () -> {
                notes.restore(n);
                fill();
            });
        });
    }

    private void trashMenu(Notes.Note n) {
        openSheet(() -> {
            panelFrame(Notes.displayTitle(n), null);
            TextView restore = sheetItem("恢复", pal.ink, () -> {
                notes.restore(n);
                closeSheet();
                fill();
                Notes.Folder f = notes.folder(n.folder);
                showToast("恢复到「" + (f == null ? "本子" : f.name) + "」了", null, null);
            });
            sheetPanel.addView(restore);
            logPosLater("restore", restore);
            sheetPanel.addView(divider());
            TextView del = twoTap("彻底删除", "再点一下彻底删除，找不回来", 16, 0xFFE0607E, () -> {
                notes.destroy(n);
                closeSheet();
                fill();
            });
            del.setTypeface(null);
            del.setPadding(0, dp(14), 0, dp(14));
            sheetPanel.addView(del);
        });
    }

    /** 往左滑一条：拉过三分之一宽度就删除，不够就弹回去。 */
    static final class SwipeRow extends FrameLayout {
        private final View front;
        private final Runnable onSwiped;
        private final int slop;
        private float downX, downY;
        private boolean swiping;

        SwipeRow(Context c, View front, int bg, String label, Runnable onSwiped) {
            super(c);
            this.front = front;
            this.onSwiped = onSwiped;
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            TextView back = new TextView(c);
            back.setText(label);
            back.setTextColor(0xFFFFFFFF);
            back.setTextSize(15);
            back.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            float d = c.getResources().getDisplayMetrics().density;
            back.setPadding(0, 0, Math.round(24 * d), 0);
            back.setBackgroundColor(bg);
            addView(back, new LayoutParams(-1, -1));
            addView(front, new LayoutParams(-1, -2));
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    swiping = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (!swiping && dx < -slop && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        swiping = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    return swiping;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float dx = e.getX() - downX;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    if (swiping) front.setTranslationX(Math.min(0, dx));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (swiping && dx < -getWidth() * 0.35f) {
                        front.animate().translationX(-getWidth()).setDuration(180).withEndAction(onSwiped).start();
                    } else {
                        front.animate().translationX(0).setDuration(200).start();
                    }
                    swiping = false;
                    return true;
            }
            return true;
        }
    }
}
