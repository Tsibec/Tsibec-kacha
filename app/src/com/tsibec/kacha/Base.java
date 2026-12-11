package com.tsibec.kacha;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.animation.OvershootInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 各页面共用：配色、字体、顶栏、底部面板、提示条、文件夹相关的小面板。 */
abstract class Base extends Activity {
    static final String TAG = "Kacha";

    Store store;
    Notes notes;
    Palette pal;
    Typeface fun;
    final Handler ui = new Handler(Looper.getMainLooper());

    FrameLayout root;
    FrameLayout sheetLayer;
    LinearLayout sheetPanel;
    private Runnable sheetFill;
    private LinearLayout toast;
    /** 页面底部有浮动按钮时，把提示框往上抬这么多，免得挤在一起。 */
    int toastLift;
    private TextView toastMsg, toastAct;
    private Runnable toastAction;

    private final Runnable hideToast = () -> animateToast(false);

    interface Done<T> {
        void done(T t);
    }

    void baseInit() {
        store = new Store(this);
        notes = Notes.get(this);
        try {
            fun = Typeface.createFromAsset(getAssets(), "kuaile.ttf");
        } catch (Exception e) {
            fun = Typeface.DEFAULT_BOLD;
        }
        pal = new Palette(store.flavor(), !isNight());
        root = new FrameLayout(this);
    }

    boolean isNight() {
        int m = store.mode();
        if (m == Store.MODE_DAY) return false;
        if (m == Store.MODE_NIGHT) return true;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 背景色给状态栏、导航栏，白天用深色图标。 */
    void applyBars(int color) {
        Window w = getWindow();
        w.setStatusBarColor(color);
        w.setNavigationBarColor(color);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ic = w.getInsetsController();
            if (ic != null) {
                int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ic.setSystemBarsAppearance(pal.day ? light : 0, light);
            }
        } else {
            int f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(pal.day ? f : 0);
        }
    }

    /** 页面背景：夜间用天空色，白天用浅一点的天空色。 */
    int pageBg() { return pal.day ? Palette.mix(pal.sky, 0xFFFFFFFF, 0.55f) : pal.sky; }

    int accent() { return pal.day ? pal.jellyDark : pal.jelly; }

    int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    TextView text(String s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    /** 果冻色的胶囊按钮，底下一条深色边，和首页果冻一个样。 */
    TextView jellyButton(String label, float sp) {
        TextView t = text(label, sp, Palette.FACE);
        t.setTypeface(fun);
        t.setGravity(Gravity.CENTER);
        GradientDrawable top = round(pal.jelly, 999), edge = round(pal.jellyDark, 999);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{edge, top});
        ld.setLayerInset(0, 0, dp(4), 0, 0);
        ld.setLayerInset(1, 0, 0, 0, dp(4));
        t.setBackground(ld);
        t.setPadding(dp(20), dp(10), dp(20), dp(14));
        return t;
    }

    IconView icon(int kind, String label, View.OnClickListener l) {
        IconView v = new IconView(this, kind, label);
        v.setColor(Palette.alpha(pal.ink, 0.8f));
        v.setOnClickListener(l);
        return v;
    }

    /** 顶栏：返回 + 标题 + 右侧图标。标题是用户起的名字时用系统字体。 */
    LinearLayout topBar(String title, boolean userText, View... right) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(4), 0, dp(4), 0);
        IconView back = icon(IconView.BACK, "返回", v -> onBackPressed());
        bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView t = text(title, 20, pal.ink);
        if (userText) t.setTypeface(Typeface.DEFAULT_BOLD);
        else t.setTypeface(fun);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTag("title");
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        for (View v : right) bar.addView(v, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return bar;
    }

    View divider() {
        View d = new View(this);
        d.setBackgroundColor(pal.line);
        d.setLayoutParams(new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.8f))));
        return d;
    }

    /** 点第一下变成「再点一下…」，第二下才执行。 */
    TextView twoTap(String label, String armedLabel, float sp, int color, Runnable go) {
        final TextView t = text(label, sp, color);
        t.setTypeface(fun);
        t.setPadding(dp(10), dp(8), dp(6), dp(8));
        t.setOnClickListener(new View.OnClickListener() {
            boolean armed;

            @Override
            public void onClick(View v) {
                if (!armed) {
                    armed = true;
                    t.setText(armedLabel);
                    return;
                }
                go.run();
            }
        });
        return t;
    }

    void logPos(String name, View v) {
        if (v == null || v.getWidth() == 0) return;
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        Log.i(TAG, "KACHA_POS " + name + " " + (at[0] + v.getWidth() / 2) + " " + (at[1] + v.getHeight() / 2));
    }

    private final java.util.Map<String, View> tracked = new java.util.HashMap<>();
    private boolean trackHooked;

    /** 记下要报告坐标的按钮：现在报一次，之后每次布局变化（键盘弹出收起、面板打开）都重报，自测脚本永远拿到新坐标。 */
    void logPosLater(String name, View v) {
        tracked.put(name, v);
        if (!trackHooked && root != null) {
            trackHooked = true;
            root.addOnLayoutChangeListener((x, l, t, r, b, ol, ot, or, ob) -> {
                ui.removeCallbacks(relog);
                ui.postDelayed(relog, 350);
            });
        }
        ui.removeCallbacks(relog);
        ui.postDelayed(relog, 700);
    }

    private final Runnable relog = () -> {
        for (java.util.Map.Entry<String, View> e : tracked.entrySet())
            if (e.getValue().isAttachedToWindow()) logPos(e.getKey(), e.getValue());
    };

    void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("打哈", text));
        ClipData back = cm.getPrimaryClip();
        boolean ok = back != null && back.getItemCount() > 0 && text.contentEquals(back.getItemAt(0).coerceToText(this));
        Log.i(TAG, "KACHA_CLIP len=" + text.length() + " ok=" + ok);
    }

    void showKeyboard(View target) {
        target.requestFocus();
        ui.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT);
        }, 120);
    }

    void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        View f = getCurrentFocus();
        if (imm != null) imm.hideSoftInputFromWindow(f != null ? f.getWindowToken() : root.getWindowToken(), 0);
    }

    // ---------- 提示条 ----------

    void showToast(String msg, String action, Runnable onAction) {
        if (toast == null) {
            toast = new LinearLayout(this);
            toast.setGravity(Gravity.CENTER_VERTICAL);
            toast.setPadding(dp(16), dp(9), dp(16), dp(9));
            toastMsg = text("", 14, 0);
            toast.addView(toastMsg);
            toastAct = text("", 16, 0);
            toastAct.setTypeface(fun);
            toastAct.setPadding(dp(14), dp(2), dp(4), dp(2));
            toastAct.setOnClickListener(v -> {
                animateToast(false);
                if (toastAction != null) toastAction.run();
            });
            toast.addView(toastAct);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            lp.bottomMargin = dp(26) + toastLift;
            root.addView(toast, lp);
        }
        GradientDrawable tb = new GradientDrawable();
        tb.setColor(pal.ink);
        float a = dp(20), b = dp(24), c = dp(22);
        tb.setCornerRadii(new float[]{a, a, b, b, a, a, c, c});
        toast.setBackground(tb);
        toastMsg.setTextColor(pal.sky);
        toastAct.setTextColor(accent());
        toastMsg.setText(msg);
        toastAction = onAction;
        toastAct.setText(action == null ? "" : action);
        toastAct.setVisibility(action == null ? View.GONE : View.VISIBLE);
        animateToast(true);
        ui.removeCallbacks(hideToast);
        ui.postDelayed(hideToast, action != null ? 5000 : 2500);
    }

    void animateToast(boolean show) {
        if (toast == null) return;
        toast.animate().cancel();
        if (show) {
            toast.bringToFront();
            toast.setVisibility(View.VISIBLE);
            toast.setAlpha(0);
            toast.setScaleX(0.6f);
            toast.setScaleY(0.6f);
            toast.animate().alpha(1).scaleX(1).scaleY(1).setDuration(420)
                    .setInterpolator(new OvershootInterpolator(2.2f)).start();
        } else if (toast.getVisibility() == View.VISIBLE) {
            toast.animate().alpha(0).scaleX(0.8f).scaleY(0.8f).setDuration(200)
                    .withEndAction(() -> toast.setVisibility(View.INVISIBLE)).start();
        }
    }

    // ---------- 底部面板 ----------

    /** fill 里先调 panelFrame 再往 sheetPanel 加内容；换主题时会重新调用。 */
    void openSheet(Runnable fill) {
        if (sheetLayer != null) {
            sheetFill = fill;
            fill.run();
            return;
        }
        hideKeyboard();
        sheetFill = fill;
        sheetLayer = new FrameLayout(this);
        sheetLayer.setBackgroundColor(0x66000000);
        sheetLayer.setOnClickListener(v -> closeSheet());
        sheetPanel = new LinearLayout(this);
        sheetPanel.setOrientation(LinearLayout.VERTICAL);
        sheetPanel.setClickable(true);
        sheetPanel.setPadding(dp(20), dp(10), dp(20), dp(20));
        sheetLayer.addView(sheetPanel, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        root.addView(sheetLayer, new FrameLayout.LayoutParams(-1, -1));
        fill.run();
        sheetLayer.setAlpha(0);
        sheetLayer.animate().alpha(1).setDuration(200).start();
        sheetPanel.setTranslationY(dp(600));
        sheetPanel.animate().translationY(0).setDuration(460)
                .setInterpolator(new OvershootInterpolator(0.9f)).start();
    }

    void refillSheet() {
        if (sheetLayer != null && sheetFill != null) sheetFill.run();
    }

    void closeSheet() {
        if (sheetLayer == null) return;
        final FrameLayout layer = sheetLayer;
        sheetLayer = null;
        sheetFill = null;
        hideKeyboard();
        sheetPanel.animate().translationY(sheetPanel.getHeight() + dp(40)).setDuration(220).start();
        layer.animate().alpha(0).setDuration(240).withEndAction(() -> root.removeView(layer)).start();
        onSheetClosed();
    }

    void onSheetClosed() { }

    void panelFrame(String title, View action) {
        sheetPanel.removeAllViews();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(pal.sheet);
        float r = dp(26);
        bg.setCornerRadii(new float[]{r, r, r * 1.1f, r * 1.1f, 0, 0, 0, 0});
        sheetPanel.setBackground(bg);

        View grip = new View(this);
        grip.setBackground(round(pal.line, 2));
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(36), dp(4));
        gl.gravity = Gravity.CENTER_HORIZONTAL;
        gl.bottomMargin = dp(10);
        sheetPanel.addView(grip, gl);

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(title, 21, pal.ink);
        t.setTypeface(fun);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (action != null) head.addView(action);
        IconView close = new IconView(this, IconView.CLOSE, "关闭");
        close.setColor(pal.dim);
        close.setOnClickListener(v -> closeSheet());
        head.addView(close, new LinearLayout.LayoutParams(dp(40), dp(40)));
        sheetPanel.addView(head);
    }

    ScrollView scroller(View content, float maxFraction) {
        final int max = Math.round(getResources().getDisplayMetrics().heightPixels * maxFraction);
        ScrollView sv = new ScrollView(this) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(max, View.MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(content);
        return sv;
    }

    /** 面板里的一行选项。 */
    TextView sheetItem(String label, int color, Runnable go) {
        TextView t = text(label, 16, color);
        t.setPadding(0, dp(14), 0, dp(14));
        t.setOnClickListener(v -> go.run());
        return t;
    }

    EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setTextColor(pal.ink);
        e.setHintTextColor(pal.dim);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        e.setBackground(round(pal.day ? Palette.mix(pal.sheet, pal.ink, 0.05f) : Palette.mix(pal.sheet, 0xFF000000, 0.2f), 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setSelection(e.length());
        return e;
    }

    // ---------- 文件夹小面板 ----------

    /** 一排文件夹胶囊，选中的那个是果冻色。 */
    LinearLayout folderPills(String selected, boolean withNew, Done<Notes.Folder> pick, Runnable onNew) {
        FlowLayout box = new FlowLayout(this, dp(8));
        for (Notes.Folder f : notes.folders) {
            boolean on = f.id.equals(selected);
            LinearLayout p = new LinearLayout(this);
            p.setGravity(Gravity.CENTER_VERTICAL);
            p.setPadding(dp(12), dp(7), dp(14), dp(7));
            p.setBackground(round(on ? Notes.COLORS[f.color] : Palette.mix(pal.sheet, pal.day ? pal.ink : 0xFF000000, pal.day ? 0.06f : 0.2f), 999));
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(on ? Notes.COLORS_DARK[f.color] : Notes.COLORS[f.color]);
            dot.setBackground(g);
            p.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
            TextView t = text(f.name, 14, on ? Palette.FACE : pal.ink);
            t.setPadding(dp(6), 0, 0, 0);
            p.addView(t);
            p.setOnClickListener(v -> pick.done(f));
            box.addView(p);
        }
        if (withNew) {
            TextView n = text("＋ 新文件夹", 14, pal.dim);
            n.setPadding(dp(12), dp(7), dp(12), dp(7));
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(999));
            g.setStroke(dp(1.5f), pal.dim, dp(4), dp(3));
            n.setBackground(g);
            n.setOnClickListener(v -> onNew.run());
            box.addView(n);
        }
        return box;
    }

    LinearLayout colorDots(int[] chosen, Runnable changed) {
        LinearLayout dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < Notes.COLORS.length; i++) {
            final int k = i;
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Notes.COLORS[i]);
            if (chosen[0] == i) g.setStroke(dp(2.5f), pal.ink);
            d.setBackground(g);
            d.setOnClickListener(v -> {
                chosen[0] = k;
                changed.run();
            });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(30), dp(30));
            l.rightMargin = dp(12);
            dots.addView(d, l);
        }
        return dots;
    }

    /** 新建（f 为 null）或修改文件夹：名字、颜色，修改时还能删除（done 收到 null）。面板由调用方关。 */
    void folderSheet(Notes.Folder f, Done<Notes.Folder> done) {
        final int[] color = {f != null ? f.color : notes.folders.size() % Notes.COLORS.length};
        final String[] name = {f != null ? f.name : ""};
        openSheet(new Runnable() {
            @Override
            public void run() {
                Runnable self = this;
                panelFrame(f == null ? "新文件夹" : "改文件夹", null);
                EditText e = field(name[0], "名字，比如：梦、读书笔记");
                e.addTextChangedListener(new SimpleWatcher(s -> name[0] = s));
                LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, -2);
                el.topMargin = dp(12);
                sheetPanel.addView(e, el);
                TextView cl = text("颜色", 12, pal.dim);
                cl.setPadding(0, dp(16), 0, dp(8));
                sheetPanel.addView(cl);
                sheetPanel.addView(colorDots(color, self));
                TextView ok = jellyButton(f == null ? "建好" : "改好", 17);
                LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2);
                ol.topMargin = dp(22);
                sheetPanel.addView(ok, ol);
                ok.setOnClickListener(v -> {
                    String n = name[0].trim();
                    if (n.isEmpty()) {
                        e.setHintTextColor(accent());
                        return;
                    }
                    Notes.Folder r = f;
                    if (r == null) r = notes.addFolder(n, color[0]);
                    else {
                        r.name = n;
                        r.color = color[0];
                        notes.save();
                    }
                    done.done(r);
                });
                if (f != null) {
                    int k = notes.count(f);
                    TextView del = twoTap("删除这个文件夹", k > 0 ? "再点一下删除，里面 " + k + " 篇进回收站" : "再点一下删除", 15, 0xFFE0607E, () -> {
                        notes.deleteFolder(f);
                        done.done(null);
                    });
                    del.setGravity(Gravity.CENTER);
                    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, -2);
                    dl.topMargin = dp(10);
                    sheetPanel.addView(del, dl);
                }
                logPosLater("folderOk", ok);
                if (f == null && name[0].isEmpty()) showKeyboard(e);
            }
        });
    }

    /** 挪到别的文件夹。 */
    void moveSheet(Notes.Note n, Runnable done) {
        openSheet(() -> {
            panelFrame("挪到", null);
            LinearLayout pills = folderPills(n.folder, false, f -> {
                n.folder = f.id;
                notes.save();
                closeSheet();
                showToast("挪到「" + f.name + "」了", null, null);
                done.run();
            }, null);
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
            l.topMargin = dp(12);
            sheetPanel.addView(pills, l);
        });
    }

    /** 一篇随笔的长按菜单：置顶、挪到、删除。 */
    void noteMenu(Notes.Note n, Runnable changed, Runnable deleted) {
        openSheet(() -> {
            panelFrame(Notes.displayTitle(n), null);
            sheetPanel.addView(sheetItem(n.pinned ? "取消置顶" : "置顶", pal.ink, () -> {
                n.pinned = !n.pinned;
                notes.save();
                closeSheet();
                changed.run();
            }));
            sheetPanel.addView(divider());
            sheetPanel.addView(sheetItem("挪到别的文件夹", pal.ink, () -> moveSheet(n, changed)));
            sheetPanel.addView(divider());
            sheetPanel.addView(sheetItem("删除（放进回收站）", 0xFFE0607E, () -> {
                notes.trash(n);
                closeSheet();
                deleted.run();
                showToast("放进回收站了", "撤销", () -> {
                    notes.restore(n);
                    changed.run();
                });
            }));
        });
    }

    @Override
    public void onBackPressed() {
        if (sheetLayer != null) closeSheet();
        else super.onBackPressed();
    }

    /** 只关心改后文字的 TextWatcher。 */
    static final class SimpleWatcher implements android.text.TextWatcher {
        private final Done<String> d;

        SimpleWatcher(Done<String> d) { this.d = d; }

        @Override
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

        @Override
        public void onTextChanged(CharSequence s, int a, int b, int c) { }

        @Override
        public void afterTextChanged(android.text.Editable e) { d.done(e.toString()); }
    }

    /** 自动换行的横排布局，放文件夹胶囊。 */
    static final class FlowLayout extends LinearLayout {
        private final int gap;

        FlowLayout(Context c, int gap) {
            super(c);
            this.gap = gap;
        }

        @Override
        protected void onMeasure(int ws, int hs) {
            int maxW = MeasureSpec.getSize(ws);
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                ch.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                if (x > 0 && x + ch.getMeasuredWidth() > maxW) {
                    x = 0;
                    y += rowH + gap;
                    rowH = 0;
                }
                x += ch.getMeasuredWidth() + gap;
                rowH = Math.max(rowH, ch.getMeasuredHeight());
            }
            setMeasuredDimension(maxW, y + rowH);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l;
            int x = 0, y = 0, rowH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                int w = ch.getMeasuredWidth(), h = ch.getMeasuredHeight();
                if (x > 0 && x + w > maxW) {
                    x = 0;
                    y += rowH + gap;
                    rowH = 0;
                }
                ch.layout(x, y, x + w, y + h);
                x += w + gap;
                rowH = Math.max(rowH, h);
            }
        }
    }

    static <T> T last(List<T> l) { return l.isEmpty() ? null : l.get(l.size() - 1); }
}
