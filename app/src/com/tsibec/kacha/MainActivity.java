package com.tsibec.kacha;

import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Base {
    private static final long COOLDOWN_MS = 1000;
    private static final float SCENE_DP = 210, STRIP_DP = 54, GAP_DP = 6, BAR_DP = 44;
    private static final int REQ_EXPORT = 7;

    private SceneView scene;
    private JellyView jelly;
    private FrameLayout sceneBox, jellyBox;
    private IconView historyBtn, settingsBtn, bookBtn;
    private TextView counter, wordCount, saveBtn;
    private View paperView;
    private Paper.Dots paperBg;
    private Paper.Scroll scroll;
    private Paper.Fade topFade, barFade;
    private Paper.Thumb thumb;
    private FrameLayout bottomBar;
    private EditText edit;
    private ConfettiView confetti;
    private int jw, jh;

    private long lastCutAt;
    private String undoText;
    private int pendingEnter = -1;
    private boolean selfEdit;

    private final Runnable saveDraft = () -> store.setDraft(edit.getText().toString());

    // ---------- 生命周期 ----------

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        baseInit();
        buildUi();
        // 先挂上界面，窗口装饰（状态栏控制器）才存在
        setContentView(root);
        edit.setText(store.draft());
        edit.setSelection(edit.length());
        takeIntent(getIntent());
        applyTheme();
        refreshCount(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        takeIntent(intent);
    }

    /** 带文字打开时（例如测试时用 adb 传进来）把文字放进输入框；从本子页点「最近剪切」会带 openHistory。 */
    private void takeIntent(Intent i) {
        if (i == null) return;
        CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if (!TextUtils.isEmpty(t)) {
            edit.setText(t);
            edit.setSelection(edit.length());
        }
        if (i.getBooleanExtra("openHistory", false)) {
            i.removeExtra("openHistory");
            ui.postDelayed(this::openHistory, 250);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        store.purgeOld(System.currentTimeMillis());
        if (pal.day == isNight() || pal.flavor != store.flavor()) applyTheme();
        refreshCount(false);
        applyWindowFlags();
        scene.setRunning(true);
        if (sheetLayer == null) showKeyboard(edit);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ui.removeCallbacks(saveDraft);
        store.setDraft(edit.getText().toString());
        scene.setRunning(false);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        applyTheme();
    }

    @Override
    void onSheetClosed() { showKeyboard(edit); }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) {
            if (sheetLayer == null) showKeyboard(edit);
            logPosLater("jelly", jelly);
            logPosLater("history", historyBtn);
            logPosLater("settings", settingsBtn);
            logPosLater("book", bookBtn);
            logPosLater("save", saveBtn);
        }
    }

    // ---------- 界面 ----------

    private void buildUi() {
        int sceneH = dp(SCENE_DP), headH = dp(SCENE_DP + GAP_DP);

        // 纸（背景），上边跟着顶栏收起移动
        paperView = new View(this);
        paperBg = new Paper.Dots(dp(18), dp(16), dp(1.2f));
        paperView.setBackground(paperBg);
        root.addView(paperView, cardParams(-1));

        // 文字放在能惯性滚动的容器里；最上面垫一块和果冻场景一样高的空白
        scroll = new Paper.Scroll(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(true);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.addView(new View(this), new LinearLayout.LayoutParams(-1, headH));
        edit = new EditText(this);
        edit.setBackground(null);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setPadding(dp(16), dp(12), dp(16), dp(BAR_DP + 8));
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        edit.setHint("在这儿打字，咔嚓一下就到电脑上");
        edit.setLineSpacing(0, 1.35f);
        edit.setVerticalScrollBarEnabled(false);
        content.addView(edit, new LinearLayout.LayoutParams(-1, -2, 1));
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, cardParams(-1));
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> onScrolled());
        scroll.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            onScrolled();
        });
        edit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!selfEdit && count == 1 && before == 0 && s.charAt(start) == '\n') pendingEnter = start;
            }

            @Override
            public void afterTextChanged(Editable e) {
                if (pendingEnter >= 0) {
                    int at = pendingEnter;
                    pendingEnter = -1;
                    // 拼音守卫：输入法还在拼字（有候选的组合文字）时，回车不算咔嚓
                    if (store.enterCut() && BaseInputConnection.getComposingSpanStart(e) == -1 && at < e.length()) {
                        selfEdit = true;
                        e.delete(at, at + 1);
                        selfEdit = false;
                        ui.post(() -> cut(false));
                    }
                }
                onTextEdited();
            }
        });

        // 纸顶上的渐隐：文字滚到顶栏下面时慢慢消失
        topFade = new Paper.Fade(this, true, dp(18));
        FrameLayout.LayoutParams fl = cardParams(dp(20));
        fl.gravity = Gravity.TOP;
        root.addView(topFade, fl);

        // 纸底的一条：存进本子 + 字数
        bottomBar = new FrameLayout(this);
        barFade = new Paper.Fade(this, false, dp(18));
        bottomBar.addView(barFade, new FrameLayout.LayoutParams(-1, -1));
        saveBtn = text("＋ 存进本子", 12, 0);
        saveBtn.setPadding(dp(11), dp(5), dp(11), dp(5));
        saveBtn.setOnClickListener(v -> openSave(edit.getText().toString(), true));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL);
        sl.leftMargin = dp(10);
        bottomBar.addView(saveBtn, sl);
        wordCount = text("", 11, 0);
        FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.CENTER_VERTICAL);
        wl.rightMargin = dp(14);
        bottomBar.addView(wordCount, wl);
        FrameLayout.LayoutParams bl = cardParams(dp(BAR_DP));
        bl.gravity = Gravity.BOTTOM;
        root.addView(bottomBar, bl);

        // 右边能拖的细条
        thumb = new Paper.Thumb(this, scroll);
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(dp(90), -1, Gravity.END);
        tl.rightMargin = dp(12);
        tl.bottomMargin = dp(12);
        root.addView(thumb, tl);

        // 果冻场景，盖在最上面，往下滑时往上收成一条
        sceneBox = new FrameLayout(this);
        sceneBox.setClipChildren(false);
        root.addView(sceneBox, new FrameLayout.LayoutParams(-1, headH, Gravity.TOP));
        scene = new SceneView(this);
        sceneBox.addView(scene, new FrameLayout.LayoutParams(-1, sceneH));

        historyBtn = icon(IconView.HISTORY, "最近剪切", v -> openHistory());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START | Gravity.TOP);
        lp.setMargins(dp(6), dp(3), 0, 0);
        sceneBox.addView(historyBtn, lp);

        settingsBtn = icon(IconView.SETTINGS, "设置", v -> openSettings());
        lp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.TOP);
        lp.setMargins(0, dp(3), dp(6), 0);
        sceneBox.addView(settingsBtn, lp);

        bookBtn = icon(IconView.BOOK, "本子", v -> startActivity(new Intent(this, BookActivity.class)));
        lp = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END | Gravity.TOP);
        lp.setMargins(0, dp(3), dp(52), 0);
        sceneBox.addView(bookBtn, lp);

        counter = new TextView(this);
        counter.setTypeface(fun);
        counter.setTextSize(15);
        lp = new FrameLayout.LayoutParams(-2, dp(48), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = dp(3);
        counter.setGravity(Gravity.CENTER);
        sceneBox.addView(counter, lp);

        jw = dp(200);
        jh = Math.round(jw * JellyView.H / JellyView.W);
        jellyBox = new FrameLayout(this);
        jellyBox.setClipChildren(false);
        lp = new FrameLayout.LayoutParams(jw, jh, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
        lp.topMargin = sceneH - Math.round(sceneH * 14 / 200f) - jh;
        sceneBox.addView(jellyBox, lp);
        jelly = new JellyView(this, fun);
        jellyBox.addView(jelly, new FrameLayout.LayoutParams(-1, -1));
        jellyBox.setPivotX(jw / 2f);
        jellyBox.setPivotY(jh / 2f);
        scene.setJellyHalfWidth(jw / 2f);
        jelly.setListener(new JellyView.Listener() {
            @Override
            public void onCut() { cut(false); }

            @Override
            public void onCopyOnly() { cut(true); }
        });

        confetti = new ConfettiView(this);
        root.addView(confetti, new FrameLayout.LayoutParams(-1, -1));
    }

    /** 和纸一样左右留 12、底下留 12 的位置。 */
    private FrameLayout.LayoutParams cardParams(int h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, h);
        lp.setMargins(dp(12), 0, dp(12), dp(12));
        return lp;
    }

    /**
     * 跟着滚动位置摆放各部件。场景往上推，最多推到只剩 54 高的一条；
     * 图标留在原地，果冻缩小挪到细条正中。全由滚动位置算出来，来回滑不会抖。
     */
    private void onScrolled() {
        int y = scroll.getScrollY();
        int range = dp(SCENE_DP - STRIP_DP);
        int o = Math.min(y, range);
        float f = o / (float) range;
        int headBottom = dp(SCENE_DP + GAP_DP) - o;

        sceneBox.setTranslationY(-o);
        historyBtn.setTranslationY(o);
        settingsBtn.setTranslationY(o);
        bookBtn.setTranslationY(o);
        counter.setTranslationY(o);
        counter.setAlpha(Math.max(0, 1 - f * 1.8f));

        float small = dp(34) / (float) jh;
        float s = 1 + (small - 1) * f;
        float jellyCenter = ((FrameLayout.LayoutParams) jellyBox.getLayoutParams()).topMargin + jh / 2f;
        float target = dp(SCENE_DP - STRIP_DP / 2f + GAP_DP / 2f) - jellyCenter;
        jellyBox.setScaleX(s);
        jellyBox.setScaleY(s);
        jellyBox.setTranslationY(target * f);
        scene.setShadow(1 - f);

        paperBg.setTop(headBottom, Math.max(0, y - range));
        topFade.setTranslationY(headBottom);
        topFade.setAlpha(Math.max(0, Math.min(1, (y - range + dp(4)) / (float) dp(16))));
        scroll.coverTop = headBottom;
        scroll.coverBottom = dp(BAR_DP);
        thumb.setTrack(headBottom + dp(10), dp(BAR_DP + 4));
        thumb.onScrolled();
    }

    private void onTextEdited() {
        int n = Notes.countChars(edit.getText().toString());
        wordCount.setText(String.format(Locale.CHINA, "%,d 字", n));
        jelly.setHasText(n > 0);
        ui.removeCallbacks(saveDraft);
        ui.postDelayed(saveDraft, 400);
    }

    private void applyTheme() {
        pal = new Palette(store.flavor(), !isNight());
        root.setBackgroundColor(pal.sky);
        scene.setPalette(pal);
        sceneBox.setBackgroundColor(pal.sky);
        jelly.setColors(pal.jelly, pal.jellyDark);
        int ic = Palette.alpha(pal.ink, 0.8f);
        historyBtn.setColor(ic);
        settingsBtn.setColor(ic);
        bookBtn.setColor(ic);
        counter.setTextColor(Palette.alpha(pal.ink, 0.85f));
        paperBg.setColors(pal.paper, pal.paperDot);
        topFade.setColor(pal.paper);
        barFade.setColor(pal.paper);
        thumb.setColors(accent(), pal.day ? Palette.mix(pal.paper, pal.ink, 0.08f) : Palette.mix(pal.sky, 0xFF000000, 0.15f));
        edit.setTextColor(pal.ink);
        edit.setHintTextColor(pal.dim);
        edit.setHighlightColor(Palette.alpha(pal.jelly, 0.4f));
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, store.fontSize());
        if (Build.VERSION.SDK_INT >= 29) {
            GradientDrawable cur = new GradientDrawable();
            cur.setColor(accent());
            cur.setSize(dp(2), dp(20));
            edit.setTextCursorDrawable(cur);
        }
        wordCount.setTextColor(pal.dim);
        saveBtn.setTextColor(accent());
        saveBtn.setBackground(round(Palette.alpha(pal.jelly, pal.day ? 0.22f : 0.14f), 999));
        applyBars(pal.sky);
        refreshCount(false);
        refillSheet();
    }

    private void applyWindowFlags() {
        Window w = getWindow();
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.screenBrightness = store.dim() ? 0.06f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        w.setAttributes(lp);
        if (store.keepOn()) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void refreshCount(boolean celebrate) {
        long day = Store.dayKey(System.currentTimeMillis());
        int n = store.count(day);
        scene.setCount(n, day, celebrate);
        if (pal != null) counter.setText((pal.day ? "今天 " : "今晚 ") + n + " 下");
    }

    // ---------- 咔嚓 ----------

    /** 去掉开头的空行和结尾的空白。 */
    static String tidy(String s) {
        return s.replaceFirst("^(?:[ \\t\\u3000]*\\r?\\n)+", "").replaceFirst("[\\s\\u3000]+$", "");
    }

    private void cut(boolean copyOnly) {
        long now = SystemClock.uptimeMillis();
        if (now - lastCutAt < COOLDOWN_MS) return;
        String raw = edit.getText().toString();
        String text = tidy(raw);
        if (text.trim().isEmpty()) {
            jelly.shake();
            return;
        }
        lastCutAt = now;
        copy(text);
        store.addHistory(text, System.currentTimeMillis());
        buzz();
        if (copyOnly) {
            showToast("已复制，没清空", null, null);
            return;
        }
        undoText = raw;
        long day = Store.dayKey(System.currentTimeMillis());
        store.setCount(day, store.count(day) + 1);
        refreshCount(true);
        jelly.celebrate();
        burstConfetti();
        edit.animate().translationY(-dp(30)).alpha(0).setDuration(320)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> {
                    edit.setText("");
                    edit.setTranslationY(0);
                    edit.setAlpha(1);
                }).start();
        showToast("咔嚓，已剪切", "撤销", this::undo);
    }

    private void undo() {
        if (undoText == null) return;
        edit.animate().cancel();
        edit.setTranslationY(0);
        edit.setAlpha(1);
        edit.setText(undoText);
        edit.setSelection(edit.length());
        undoText = null;
        long day = Store.dayKey(System.currentTimeMillis());
        store.setCount(day, store.count(day) - 1);
        refreshCount(false);
        showKeyboard(edit);
    }

    private void buzz() {
        if (!store.haptic()) return;
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK));
        else v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE));
    }

    private void burstConfetti() {
        int[] j = new int[2], r = new int[2];
        jelly.getLocationInWindow(j);
        root.getLocationInWindow(r);
        confetti.burst(j[0] - r[0] + jelly.getWidth() * jellyBox.getScaleX() / 2f,
                j[1] - r[1] + jelly.getHeight() * jellyBox.getScaleY() / 2f, pal.confetti);
    }

    // ---------- 存进本子 ----------

    /** fromEditor 为真时是首页输入框里的字（存好可以清空）；否则是剪切记录里的一条。 */
    private void openSave(String raw, boolean fromEditor) {
        final String text = tidy(raw);
        if (text.trim().isEmpty()) {
            jelly.shake();
            showToast("先写点什么再存", null, null);
            return;
        }
        final String[] title = {Notes.firstSentence(text)};
        final String[] folder = {store.str("lastFolder")};
        if (notes.folder(folder[0]) == null) folder[0] = notes.folders.get(0).id;
        openSheet(new Runnable() {
            @Override
            public void run() {
                Runnable self = this;
                panelFrame("存进本子", null);
                EditText t = field(title[0], "标题，可以不填");
                t.addTextChangedListener(new SimpleWatcher(s -> title[0] = s));
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
                tl.topMargin = dp(12);
                sheetPanel.addView(t, tl);
                TextView into = text("放进", 12, pal.dim);
                into.setPadding(0, dp(16), 0, dp(8));
                sheetPanel.addView(into);
                sheetPanel.addView(folderPills(folder[0], true, f -> {
                    folder[0] = f.id;
                    self.run();
                }, () -> folderSheet(null, f -> {
                    folder[0] = f.id;
                    openSheet(self);
                })));

                LinearLayout buttons = new LinearLayout(MainActivity.this);
                buttons.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
                bl.topMargin = dp(24);
                sheetPanel.addView(buttons, bl);
                TextView main = jellyButton(fromEditor ? "存好，清空" : "存好", 17);
                if (fromEditor) {
                    TextView keep = text("存，不清空", 14, pal.ink);
                    keep.setGravity(Gravity.CENTER);
                    keep.setPadding(0, dp(12), 0, dp(12));
                    keep.setBackground(round(Palette.mix(pal.sheet, pal.day ? pal.ink : 0xFF000000, pal.day ? 0.06f : 0.2f), 999));
                    keep.setOnClickListener(v -> doSave(text, title[0], folder[0], false));
                    LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, -2, 1);
                    kl.rightMargin = dp(10);
                    buttons.addView(keep, kl);
                    logPosLater("saveKeep", keep);
                }
                main.setOnClickListener(v -> doSave(text, title[0], folder[0], fromEditor));
                buttons.addView(main, new LinearLayout.LayoutParams(0, -2, 1.3f));
                logPosLater("saveClear", main);
            }
        });
    }

    private void doSave(String text, String title, String folderId, boolean clear) {
        Notes.Note n = notes.add(folderId, title, text);
        store.put("lastFolder", folderId);
        Notes.Folder f = notes.folder(folderId);
        closeSheet();
        buzz();
        if (clear) {
            edit.setText("");
            store.setDraft("");
        }
        showToast("存进「" + (f == null ? "本子" : f.name) + "」了", "看看", () -> {
            Intent i = new Intent(this, NoteActivity.class).putExtra("note", n.id);
            startActivity(i);
        });
    }

    // ---------- 底部面板 ----------

    private void openHistory() { openSheet(this::fillHistory); }

    private void openSettings() { openSheet(this::fillSettings); }

    private void fillHistory() {
        final TextView clear = twoTap("全部清空", "再点一下清空", 15, pal.accentText, () -> {
            store.clearHistory();
            fillHistory();
        });
        panelFrame("最近剪切", clear);

        List<Store.Item> items = store.history();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        if (items.isEmpty()) {
            clear.setVisibility(View.GONE);
            TextView e = text("还没有剪切过。打完字咔嚓一下，就会出现在这里。", 14, pal.dim);
            e.setPadding(0, dp(14), 0, dp(14));
            list.addView(e);
        }
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.CHINA);
        long today = Store.dayKey(System.currentTimeMillis());
        for (final Store.Item it : items) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(12), 0, dp(12));
            TextView body = text(it.text.replace('\n', ' '), 15, pal.ink);
            body.setMaxLines(2);
            body.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(body, new LinearLayout.LayoutParams(0, -2, 1));
            String when = (Store.dayKey(it.time) == today ? "" : "昨天 ") + hm.format(new Date(it.time));
            TextView time = text(when, 12, pal.dim);
            time.setPadding(dp(12), 0, 0, 0);
            row.addView(time);
            row.setOnClickListener(v -> {
                copy(it.text);
                store.addHistory(it.text, System.currentTimeMillis());
                buzz();
                closeSheet();
                showToast("已重新复制", null, null);
            });
            row.setOnLongClickListener(v -> {
                openSave(it.text, false);
                return true;
            });
            list.addView(row);
            list.addView(divider());
        }
        sheetPanel.addView(scroller(list, 0.55f));
        TextView note = text((store.autoClear() ? "点一条重新复制，长按存进本子；超过 24 小时自动清掉" : "点一条重新复制，长按存进本子"), 12, pal.dim);
        note.setPadding(0, dp(12), 0, 0);
        sheetPanel.addView(note);
        if (!items.isEmpty()) logPosLater("clip0", list.getChildAt(0));
    }

    private void fillSettings() {
        panelFrame("设置", null);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        final LinearLayout seg = new LinearLayout(this);
        String[] modes = {"跟随系统", "白天", "夜间"};
        for (int i = 0; i < 3; i++) {
            final int m = i;
            TextView t = text(modes[i], 13, store.mode() == i ? Palette.FACE : pal.ink);
            t.setPadding(dp(11), dp(6), dp(11), dp(6));
            t.setBackground(round(store.mode() == i ? pal.jelly : pal.line, 14));
            t.setOnClickListener(v -> {
                store.put("mode", m);
                applyTheme();
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-2, -2);
            l.leftMargin = dp(6);
            seg.addView(t, l);
        }
        box.addView(row("外观", null, seg));

        final LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < 4; i++) {
            final int f = i;
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Palette.JELLY[i]);
            if (store.flavor() == i) g.setStroke(dp(2.5f), pal.ink);
            d.setBackground(g);
            d.setContentDescription(Palette.NAMES[i]);
            d.setOnClickListener(v -> {
                store.put("flavor", f);
                applyTheme();
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(28), dp(28));
            l.leftMargin = dp(10);
            dots.addView(d, l);
        }
        box.addView(row("果冻口味", Palette.NAMES[store.flavor()], dots));

        LinearLayout size = new LinearLayout(this);
        size.setGravity(Gravity.CENTER_VERTICAL);
        final TextView sizeVal = text(String.valueOf(store.fontSize()), 13, pal.dim);
        SeekBar bar = new SeekBar(this);
        bar.setMax(11);
        bar.setProgress(store.fontSize() - 13);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(pal.jelly));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(accent()));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(pal.dim));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                store.put("fontSize", p + 13);
                sizeVal.setText(String.valueOf(p + 13));
                edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, p + 13);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) { }
        });
        size.addView(bar, new LinearLayout.LayoutParams(dp(150), -2));
        size.addView(sizeVal);
        box.addView(row("字号", null, size));

        box.addView(toggleRow("回车就咔嚓", "关着时回车是换行", "enterCut", store.enterCut()));
        box.addView(toggleRow("打开时屏幕调暗", "离开打哈自动恢复亮度", "dim", store.dim()));
        box.addView(toggleRow("屏幕常亮", "开着打哈时不自动锁屏", "keepOn", store.keepOn()));
        box.addView(toggleRow("咔嚓时轻震", null, "haptic", store.haptic()));
        box.addView(toggleRow("记录 24 小时自动清", "超过一天的剪切记录自动删掉", "autoClear", store.autoClear()));

        TextView export = text("导出", 15, pal.accentText);
        export.setTypeface(fun);
        export.setPadding(dp(12), dp(8), dp(4), dp(8));
        export.setOnClickListener(v -> exportAll());
        box.addView(row("导出全部随笔", Build.VERSION.SDK_INT >= 29 ? "打包成 zip，存进手机的 文档/打哈" : "打包成 zip，自己选存哪", export));

        View tileAction = null;
        if (Build.VERSION.SDK_INT >= 33) {
            TextView add = text("添加", 15, pal.accentText);
            add.setTypeface(fun);
            add.setPadding(dp(12), dp(8), dp(4), dp(8));
            add.setOnClickListener(v -> requestTile());
            tileAction = add;
        }
        box.addView(row("通知栏快捷开关", "下拉通知栏 → 编辑 → 把「打哈」拖进去", tileAction));

        TextView ver = text("打哈 " + BuildConfigLite.VERSION, 12, pal.dim);
        ver.setPadding(0, dp(14), 0, 0);
        box.addView(ver);

        android.widget.ScrollView sv = scroller(box, 0.72f);
        sheetPanel.addView(sv);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> logPosLater("export", export));
        // 给模拟器自测脚本报告各个按钮的位置（日志里只有坐标）
        for (int i = 0; i < 3; i++) logPosLater("mode" + i, seg.getChildAt(i));
        for (int i = 0; i < 4; i++) logPosLater("flavor" + i, dots.getChildAt(i));
        logPosLater("export", export);
    }

    private LinearLayout row(String label, String sub, View right) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(11), 0, dp(11));
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(text(label, 15, pal.ink));
        if (sub != null) {
            TextView s = text(sub, 12, pal.dim);
            s.setPadding(0, dp(2), 0, 0);
            left.addView(s);
        }
        r.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null) r.addView(right);
        return r;
    }

    private LinearLayout toggleRow(String label, String sub, final String key, boolean on) {
        ToggleView t = new ToggleView(this, on, label);
        t.setColors(accent(), pal.line);
        t.setListener(v -> {
            store.put(key, v);
            if (key.equals("dim") || key.equals("keepOn")) applyWindowFlags();
            if (key.equals("haptic") && v) buzz();
        });
        LinearLayout r = row(label, sub, null);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(44), dp(26));
        l.leftMargin = dp(12);
        r.addView(t, l);
        return r;
    }

    // ---------- 导出 ----------

    private void exportAll() {
        new Thread(() -> {
            String where;
            try {
                where = notes.exportToDocuments(this);
            } catch (Exception e) {
                where = "!";
            }
            final String w = where;
            runOnUiThread(() -> {
                if (w == null) {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/zip").putExtra(Intent.EXTRA_TITLE, "打哈导出.zip");
                    startActivityForResult(i, REQ_EXPORT);
                } else if (w.equals("!")) {
                    showToast("导出没成功，再试一次", null, null);
                } else {
                    showToast("导出好了：" + w, null, null);
                }
            });
        }).start();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_EXPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            notes.writeZip(os);
            showToast("导出好了", null, null);
        } catch (Exception e) {
            showToast("导出没成功，再试一次", null, null);
        }
    }

    private void requestTile() {
        if (Build.VERSION.SDK_INT < 33) return;
        StatusBarManager sbm = getSystemService(StatusBarManager.class);
        if (sbm == null) return;
        sbm.requestAddTileService(new ComponentName(this, KachaTile.class), "打哈",
                Icon.createWithResource(this, R.drawable.ic_tile), getMainExecutor(),
                result -> {
                    final String msg = result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ? "已添加到通知栏"
                            : result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ? "通知栏里已经有了"
                            : "没有添加。也可以下拉通知栏手动编辑";
                    runOnUiThread(() -> showToast(msg, null, null));
                });
    }
}
