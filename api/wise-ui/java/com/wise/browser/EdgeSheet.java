package com.wise.browser;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Edge 风格统一卡片菜单：白色圆角卡、贴底、蓝色强调、细线分组、无橙色系统按钮。
 * 用于替换工程里散落各处的 AlertDialog 列表 / 选择 / 消息 / 输入对话框，
 * 让「二级菜单」视觉语言一致（与 NativePanel 共用 UiKit 令牌）。
 */
public final class EdgeSheet {
    public interface OnClick { void onPick(int index); }
    public interface OnInput { void onText(String text); }

    private static Dialog sCurrent;

    private EdgeSheet() {}

    public static void dismissCurrent() {
        try { if (sCurrent != null && sCurrent.isShowing()) sCurrent.dismiss(); }
        catch (Exception ignored) {}
        sCurrent = null;
    }

    public static boolean isShowing() { return sCurrent != null && sCurrent.isShowing(); }

    private static int dp(Activity a, int v) {
        return (int) (v * a.getResources().getDisplayMetrics().density);
    }

    private static int page(Activity a) {
        return HomeConfig.isDark(a) ? UiKit.DARK_PAGE : UiKit.PAGE;
    }

    private static int fg(Activity a) {
        return HomeConfig.isDark(a) ? UiKit.DARK_INK : UiKit.INK;
    }

    private static int line(Activity a) {
        return HomeConfig.isDark(a) ? UiKit.DARK_LINE : UiKit.LINE;
    }

    /** 通用入口：把内容放进圆角卡片里，贴底显示。 */
    public static Dialog show(Activity a, LinearLayout card) {
        dismissCurrent();
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout outer = new FrameLayout(a);
        GlassDock.applyGlass(card, a, HomeConfig.isDark(a), DockConfig.radius(a));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(a, 12);
        lp.rightMargin = dp(a, 12);
        lp.bottomMargin = dp(a, 12);
        lp.gravity = Gravity.BOTTOM;
        outer.addView(card, lp);
        d.setContentView(outer);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(DockConfig.dim(a) / 100f);
        }
        if (DockConfig.blur(a) > 0) GlassDock.enableWindowBlur(d, DockConfig.blur(a));
        sCurrent = d;
        d.show();
        return d;
    }

    private static LinearLayout newCard(Activity a, String title) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(a, 20), dp(a, 18), dp(a, 20), dp(a, 12));
        if (title != null && !title.isEmpty()) {
            TextView tv = new TextView(a);
            tv.setText(title);
            tv.setTextSize(19);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(fg(a));
            tv.setPadding(0, 0, 0, dp(a, 12));
            card.addView(tv);
            card.addView(divider(a));
        }
        return card;
    }

    private static View divider(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(line(a));
        v.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 1)));
        return v;
    }

    private static TextView row(Activity a, CharSequence text, boolean blue) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(16);
        tv.setTextColor(blue ? UiKit.BLUE : fg(a));
        if (blue) tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setMinHeight(dp(a, 48));
        tv.setPadding(dp(a, 4), dp(a, 6), dp(a, 4), dp(a, 6));
        return tv;
    }

    private static void footer(Activity a, LinearLayout card, String extra, Runnable extraAction) {
        card.addView(divider(a));
        LinearLayout f = new LinearLayout(a);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(a, 8), 0, 0);
        TextView spacer = new TextView(a);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        f.addView(spacer);
        if (extra != null) {
            TextView ex = new TextView(a);
            ex.setText(extra);
            ex.setTextSize(15);
            ex.setTextColor(UiKit.BLUE);
            ex.setPadding(0, dp(a, 8), dp(a, 22), dp(a, 8));
            ex.setOnClickListener(v -> {
                dismissCurrent();
                if (extraAction != null) extraAction.run();
            });
            f.addView(ex);
        }
        TextView close = new TextView(a);
        close.setText("关闭");
        close.setTextSize(15);
        close.setTextColor(UiKit.BLUE);
        close.setTypeface(Typeface.DEFAULT_BOLD);
        close.setPadding(dp(a, 16), dp(a, 8), dp(a, 4), dp(a, 8));
        close.setOnClickListener(v -> dismissCurrent());
        f.addView(close);
        card.addView(f);
    }

    /** 列表菜单：点击行后关闭并回调；可带一个额外蓝色操作。 */
    public static void list(Activity a, String title, CharSequence[] items, OnClick cb) {
        list(a, title, items, cb, null, null);
    }

    public static void list(Activity a, String title, CharSequence[] items, OnClick cb,
                            String extra, Runnable extraAction) {
        LinearLayout card = newCard(a, title);
        ScrollView sv = new ScrollView(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView tv = row(a, items[i], false);
            tv.setOnClickListener(v -> {
                dismissCurrent();
                if (cb != null) cb.onPick(idx);
            });
            box.addView(tv);
            if (i < items.length - 1) box.addView(divider(a));
        }
        sv.addView(box);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                items.length > 10 ? dp(a, 400) : ViewGroup.LayoutParams.WRAP_CONTENT);
        card.addView(sv, lp);
        footer(a, card, extra, extraAction);
        show(a, card);
    }

    /** 单选列表：当前项左侧打勾且蓝色，点击即选中关闭。 */
    public static void choice(Activity a, String title, CharSequence[] names,
                              int current, OnClick cb) {
        LinearLayout card = newCard(a, title);
        ScrollView sv = new ScrollView(a);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            boolean sel = i == current;
            TextView tv = row(a, (sel ? "✓  " : "     ") + names[i], sel);
            tv.setOnClickListener(v -> {
                dismissCurrent();
                if (cb != null) cb.onPick(idx);
            });
            box.addView(tv);
            if (i < names.length - 1) box.addView(divider(a));
        }
        sv.addView(box);
        card.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                names.length > 10 ? dp(a, 400) : ViewGroup.LayoutParams.WRAP_CONTENT));
        footer(a, card, null, null);
        show(a, card);
    }

    /** 消息卡片（关于 / 说明 / 诊断文本）。 */
    public static void message(Activity a, String title, CharSequence text) {
        LinearLayout card = newCard(a, title);
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(15);
        tv.setTextColor(fg(a));
        tv.setLineSpacing(dp(a, 4), 1f);
        tv.setPadding(dp(a, 4), dp(a, 14), dp(a, 4), dp(a, 10));
        ScrollView sv = new ScrollView(a);
        sv.addView(tv);
        card.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        footer(a, card, null, null);
        show(a, card);
    }

    /** 卡片式确认框：右侧蓝色主按钮、左侧次要按钮。 */
    public static void confirm(Activity a, String title, CharSequence text,
                               String positive, Runnable onPositive,
                               String negative, Runnable onNegative) {
        LinearLayout card = newCard(a, title);
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(15);
        tv.setTextColor(fg(a));
        tv.setLineSpacing(dp(a, 4), 1f);
        tv.setPadding(dp(a, 4), dp(a, 12), dp(a, 4), dp(a, 12));
        card.addView(tv);
        card.addView(divider(a));
        LinearLayout f = new LinearLayout(a);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(a, 8), 0, 0);
        TextView spacer = new TextView(a);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        f.addView(spacer);
        if (negative != null) {
            TextView n = new TextView(a);
            n.setText(negative);
            n.setTextSize(15);
            n.setTextColor(UiKit.SUB);
            n.setPadding(0, dp(a, 8), dp(a, 22), dp(a, 8));
            n.setOnClickListener(v -> {
                dismissCurrent();
                if (onNegative != null) onNegative.run();
            });
            f.addView(n);
        }
        TextView p = new TextView(a);
        p.setText(positive);
        p.setTextSize(15);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextColor(UiKit.BLUE);
        p.setPadding(dp(a, 16), dp(a, 8), dp(a, 4), dp(a, 8));
        p.setOnClickListener(v -> {
            dismissCurrent();
            if (onPositive != null) onPositive.run();
        });
        f.addView(p);
        card.addView(f);
        show(a, card);
    }

    /** 单行输入卡片（替代 AlertDialog.Builder.setView(EditText)）。 */
    public static void input(Activity a, String title, String hint, String preset,
                             OnInput cb) {
        LinearLayout card = newCard(a, title);
        final EditText et = new EditText(a);
        et.setHint(hint);
        et.setSingleLine(true);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        et.setTextSize(15);
        et.setTextColor(fg(a));
        et.setHintTextColor(UiKit.SUB);
        et.setBackground(null);
        et.setPadding(dp(a, 4), dp(a, 14), dp(a, 4), dp(a, 14));
        if (preset != null) { et.setText(preset); et.setSelection(preset.length()); }
        card.addView(et);
        footerWithAction(a, card, "确定", () -> {
            if (cb != null) cb.onText(et.getText() == null ? "" : et.getText().toString());
        });
    }

    private static void footerWithAction(Activity a, LinearLayout card,
                                         String action, Runnable onAction) {
        card.addView(divider(a));
        LinearLayout f = new LinearLayout(a);
        f.setOrientation(LinearLayout.HORIZONTAL);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setPadding(0, dp(a, 8), 0, 0);
        TextView spacer = new TextView(a);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        f.addView(spacer);
        TextView c = new TextView(a);
        c.setText("关闭");
        c.setTextSize(15);
        c.setTextColor(UiKit.SUB);
        c.setPadding(0, dp(a, 8), dp(a, 22), dp(a, 8));
        c.setOnClickListener(v -> dismissCurrent());
        f.addView(c);
        TextView ok = new TextView(a);
        ok.setText(action);
        ok.setTextSize(15);
        ok.setTypeface(Typeface.DEFAULT_BOLD);
        ok.setTextColor(UiKit.BLUE);
        ok.setPadding(dp(a, 16), dp(a, 8), dp(a, 4), dp(a, 8));
        ok.setOnClickListener(v -> { dismissCurrent(); if (onAction != null) onAction.run(); });
        f.addView(ok);
        card.addView(f);
        show(a, card);
    }
}
