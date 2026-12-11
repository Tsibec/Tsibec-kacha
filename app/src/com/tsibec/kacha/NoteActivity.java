package com.tsibec.kacha;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 一篇随笔。打开已有的默认是阅读模式（收起键盘、宋体、字大行宽，顶上细线是读到哪）；
 * 点正文或「接着写」进入编辑（点格纸 + 系统字体），停手 0.6 秒自动保存。
 */
public class NoteActivity extends Base {
    private Notes.Note note;
    private String folderId;
    private boolean editing;

    private ScrollView sv;
    private LinearLayout readBox, editBox;
    private TextView readTitle, readMeta, readBody, folderLabel, resume;
    private EditText editTitle, editBody;
    private IconView modeBtn;
    private View progress;
    private Paper.Dots paperBg;

    private final Runnable autosave = this::saveNow;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        baseInit();
        String id = getIntent().getStringExtra("note");
        note = id == null ? null : notes.note(id);
        folderId = note != null ? note.folder : getIntent().getStringExtra("folder");
        if (notes.folder(folderId) == null) folderId = notes.folders.get(0).id;
        root.setBackgroundColor(pageBg());

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), 0, dp(4), 0);
        bar.addView(icon(IconView.BACK, "返回", v -> onBackPressed()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        folderLabel = text("", 13, pal.dim);
        folderLabel.setSingleLine(true);
        bar.addView(folderLabel, new LinearLayout.LayoutParams(0, -2, 1));
        modeBtn = icon(IconView.READ, "阅读模式", v -> setEditing(!editing));
        bar.addView(modeBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        bar.addView(icon(IconView.COPY, "复制整篇", v -> copyAll()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        bar.addView(icon(IconView.MORE, "更多", v -> more()), new LinearLayout.LayoutParams(dp(44), dp(44)));
        column.addView(bar, new LinearLayout.LayoutParams(-1, dp(52)));

        FrameLayout track = new FrameLayout(this);
        track.setBackgroundColor(pal.line);
        progress = new View(this);
        progress.setBackgroundColor(accent());
        track.addView(progress, new FrameLayout.LayoutParams(0, -1));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, dp(2));
        tl.setMargins(dp(18), 0, dp(18), 0);
        column.addView(track, tl);

        sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setFillViewport(true);
        FrameLayout holder = new FrameLayout(this);
        sv.addView(holder);
        column.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> updateProgress());

        // 阅读
        readBox = new LinearLayout(this);
        readBox.setOrientation(LinearLayout.VERTICAL);
        readBox.setPadding(dp(26), dp(20), dp(26), dp(110));
        readTitle = text("", 22, pal.ink);
        readTitle.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        readTitle.setLineSpacing(0, 1.3f);
        readBox.addView(readTitle);
        readMeta = text("", 12, pal.dim);
        readMeta.setPadding(0, dp(8), 0, dp(16));
        readBox.addView(readMeta);
        readBody = text("", store.fontSize() + 1, Palette.mix(pal.ink, pageBg(), 0.08f));
        readBody.setTypeface(Typeface.SERIF);
        readBody.setLineSpacing(0, 1.3f); // 宋体自带行高就大（约 1.45 倍字号），再乘 1.3 才接近样图的 1.9 倍字号
        readBox.addView(readBody);
        // 点正文：在点的位置进入编辑
        readBody.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    dx = e.getX();
                    dy = e.getY();
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                        && Math.abs(e.getX() - dx) < dp(8) && Math.abs(e.getY() - dy) < dp(8)) {
                    int off = readBody.getOffsetForPosition(e.getX(), e.getY());
                    setEditing(true);
                    editBody.setSelection(Math.max(0, Math.min(off, editBody.length())));
                    return true;
                }
                return true;
            }
        });
        holder.addView(readBox, new FrameLayout.LayoutParams(-1, -2));

        // 编辑
        editBox = new LinearLayout(this);
        editBox.setOrientation(LinearLayout.VERTICAL);
        editBox.setPadding(dp(12), dp(10), dp(12), dp(12));
        editTitle = new EditText(this);
        editTitle.setBackground(null);
        editTitle.setHint("标题（可以不填）");
        editTitle.setTextSize(20);
        editTitle.setTypeface(Typeface.DEFAULT_BOLD);
        editTitle.setTextColor(pal.ink);
        editTitle.setHintTextColor(pal.dim);
        editTitle.setSingleLine(true);
        editTitle.setImeOptions(EditorInfo.IME_ACTION_NEXT | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editTitle.setPadding(dp(14), dp(6), dp(14), dp(10));
        editBox.addView(editTitle);
        FrameLayout paper = new FrameLayout(this);
        paperBg = new Paper.Dots(dp(18), dp(16), dp(1.2f));
        paperBg.setColors(pal.paper, pal.paperDot);
        paper.setBackground(paperBg);
        editBody = new EditText(this);
        editBody.setBackground(null);
        editBody.setGravity(Gravity.TOP | Gravity.START);
        editBody.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        editBody.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        editBody.setHint("写点什么");
        editBody.setTextColor(pal.ink);
        editBody.setHintTextColor(pal.dim);
        editBody.setHighlightColor(Palette.alpha(pal.jelly, 0.4f));
        editBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, store.fontSize());
        editBody.setLineSpacing(0, 1.35f);
        editBody.setPadding(dp(16), dp(12), dp(16), dp(40));
        if (Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cur = new GradientDrawable();
            cur.setColor(accent());
            cur.setSize(dp(2), dp(20));
            editBody.setTextCursorDrawable(cur);
            editTitle.setTextCursorDrawable(cur);
        }
        paper.addView(editBody, new FrameLayout.LayoutParams(-1, -1));
        editBox.addView(paper, new LinearLayout.LayoutParams(-1, -2, 1));
        holder.addView(editBox, new FrameLayout.LayoutParams(-1, -1));
        SimpleWatcher w = new SimpleWatcher(s -> {
            ui.removeCallbacks(autosave);
            ui.postDelayed(autosave, 600);
        });
        editTitle.addTextChangedListener(w);
        editBody.addTextChangedListener(w);
        // 纸至少占满一屏，点空白处也能接着写
        sv.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int min = sv.getHeight() - editTitle.getHeight() - dp(22);
            if (min > 0 && editBody.getMinHeight() != min) editBody.setMinHeight(min);
        });

        resume = text("接着写", 14, pal.ink);
        resume.setGravity(Gravity.CENTER_VERTICAL);
        resume.setPadding(dp(18), dp(10), dp(18), dp(10));
        resume.setBackground(round(pal.sheet, 999));
        resume.setElevation(dp(6));
        resume.setOnClickListener(v -> {
            setEditing(true);
            editBody.setSelection(editBody.length());
        });
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        rl.bottomMargin = dp(22);
        root.addView(resume, rl);

        if (note != null) {
            editTitle.setText(note.title);
            editBody.setText(notes.body(note));
        }
        setContentView(root);
        applyBars(pageBg()); // 界面挂上以后状态栏控制器才存在
        showFolder();
        setEditing(note == null || getIntent().getBooleanExtra("edit", false));
        logPosLater("resume", resume);
        logPosLater("noteBody", readBody);
    }

    private void showFolder() {
        Notes.Folder f = notes.folder(folderId);
        folderLabel.setText(f == null ? "" : f.name);
    }

    private void setEditing(boolean on) {
        editing = on;
        if (on) {
            editBox.setVisibility(View.VISIBLE);
            readBox.setVisibility(View.GONE);
            resume.setVisibility(View.GONE);
            modeBtn.setColor(Palette.alpha(pal.ink, 0.8f));
            modeBtn.setContentDescription("阅读模式");
            showKeyboard(editBody);
        } else {
            saveNow();
            hideKeyboard();
            String body = editBody.getText().toString();
            readTitle.setText(note == null ? "" : Notes.displayTitle(note));
            String when = note == null ? "" : new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(note.created));
            readMeta.setText(when + " · " + String.format(Locale.CHINA, "%,d 字", Notes.countChars(body)));
            readBody.setText(body.isEmpty() ? "（空的）" : body);
            readBox.setVisibility(View.VISIBLE);
            editBox.setVisibility(View.GONE);
            resume.setVisibility(View.VISIBLE);
            modeBtn.setColor(accent());
            modeBtn.setContentDescription("编辑");
            sv.scrollTo(0, 0);
        }
        progress.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        sv.post(this::updateProgress);
    }

    private void updateProgress() {
        View ch = sv.getChildAt(0);
        int range = ch == null ? 0 : ch.getHeight() - sv.getHeight();
        float f = range <= 0 ? 1 : sv.getScrollY() / (float) range;
        View track = (View) progress.getParent();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) progress.getLayoutParams();
        int w = Math.round(track.getWidth() * Math.max(0, Math.min(1, f)));
        if (lp.width != w) {
            lp.width = w;
            progress.setLayoutParams(lp);
        }
    }

    /** 新随笔写下第一个字时才真正建出来；标题和正文都清空的新随笔离开时删掉。 */
    private void saveNow() {
        ui.removeCallbacks(autosave);
        String title = editTitle.getText().toString().trim();
        String body = editBody.getText().toString();
        if (note == null) {
            if (title.isEmpty() && body.trim().isEmpty()) return;
            note = notes.add(folderId, title, body);
            return;
        }
        boolean changed = !title.equals(note.title) || !body.equals(notes.body(note));
        if (!changed) return;
        note.title = title;
        notes.setBody(note, body);
        notes.touch(note);
    }

    private void copyAll() {
        String body = MainActivity.tidy(editBody.getText().toString());
        if (body.trim().isEmpty()) {
            showToast("这篇还是空的", null, null);
            return;
        }
        copy(body);
        showToast("整篇复制好了", null, null);
    }

    private void more() {
        saveNow();
        if (note == null) {
            showToast("先写点什么", null, null);
            return;
        }
        noteMenu(note, () -> {
            folderId = note.folder;
            showFolder();
            if (!editing) setEditing(false);
        }, this::finish);
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveNow();
    }

    @Override
    public void onBackPressed() {
        if (sheetLayer != null) {
            closeSheet();
            return;
        }
        saveNow();
        if (note != null && note.title.isEmpty() && notes.body(note).trim().isEmpty() && note.deleted == 0) notes.destroy(note);
        super.onBackPressed();
    }
}
