package com.wise.browser;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Edge 手机版风格的「标签页总览」：白底全屏、顶部胶囊工具条、搜索选项卡、
 * 双列卡片网格（蓝色选中描边 + 缩略图占位 + × 关闭）、底部蓝色新建按钮。
 * 纯原生 View 覆盖层，不加载任何 HTML。
 */
public final class TabSwitcher extends FrameLayout {
    private static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT;

    public interface Callback {
        int count();
        BrowserTab tab(int i);
        int current();
        void select(int i);
        void close(int i);
        void create(boolean incognito);
        void closeAll();
        void closeOthers(int keep);
        void onDismiss();
        void onTabToast(String s);
    }

    private final Activity mA;
    private final Callback mCb;
    private final TextView mCount, mMore, mEmpty;
    private final ImageView mGlasses, mGrid;
    private final EditText mSearch;
    private final LinearLayout mCards;
    private final TextView mAdd;
    private boolean mIncognitoOnly = false;
    private boolean mTwoColumns = true;
    private String mQuery = "";

    public TabSwitcher(Activity a, Callback cb) {
        super(a);
        mA = a;
        mCb = cb;
        setLayoutParams(new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        setBackgroundColor(HomeConfig.isDark(a) ? UiKit.DARK_PAGE : UiKit.PAGE);
        setClickable(true);
        setVisibility(GONE);

        LinearLayout shell = new LinearLayout(a);
        shell.setOrientation(LinearLayout.VERTICAL);
        addView(shell, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

        // 顶部：居中胶囊工具条 + 右侧 ⋮
        FrameLayout top = new FrameLayout(a);
        top.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, dp(72)));
        LinearLayout capsule = new LinearLayout(a);
        capsule.setOrientation(LinearLayout.HORIZONTAL);
        capsule.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable cap = new GradientDrawable();
        cap.setColor(0xFFF1F2F6);
        cap.setCornerRadius(dp(18));
        capsule.setBackground(cap);
        capsule.setPadding(dp(6), dp(6), dp(6), dp(6));
        FrameLayout.LayoutParams capLp = new FrameLayout.LayoutParams(WRAP_CONTENT, dp(52));
        capLp.gravity = Gravity.CENTER;
        top.addView(capsule, capLp);

        mCount = new TextView(a);
        mCount.setTextSize(14);
        mCount.setTypeface(Typeface.DEFAULT_BOLD);
        mCount.setTextColor(UiKit.BLUE);
        mCount.setGravity(Gravity.CENTER);
        GradientDrawable box = new GradientDrawable();
        box.setColor(0x00000000);
        box.setCornerRadius(dp(8));
        box.setStroke(dp(2), UiKit.BLUE);
        mCount.setBackground(box);
        LinearLayout.LayoutParams countLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        countLp.setMargins(dp(6), 0, dp(10), 0);
        capsule.addView(mCount, countLp);

        mGlasses = iconView(R.drawable.ic_incognito);
        mGlasses.setOnClickListener(v -> {
            mIncognitoOnly = !mIncognitoOnly;
            render();
            mCb.onTabToast(mIncognitoOnly ? "无痕标签" : "常规标签");
        });
        capsule.addView(mGlasses);
        mGrid = iconView(R.drawable.ic_grid);
        mGrid.setOnClickListener(v -> { mTwoColumns = !mTwoColumns; render(); });
        capsule.addView(mGrid);

        mMore = new TextView(a);
        mMore.setText("⋮");
        mMore.setTextSize(24);
        mMore.setTextColor(UiKit.INK);
        mMore.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams moreLp = new FrameLayout.LayoutParams(dp(44), dp(52));
        moreLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        moreLp.rightMargin = dp(10);
        mMore.setOnClickListener(v -> showMore());
        top.addView(mMore, moreLp);
        shell.addView(top);

        mSearch = new EditText(a);
        mSearch.setHint("搜索选项卡");
        mSearch.setHintTextColor(UiKit.SUB);
        mSearch.setTextSize(16);
        mSearch.setTextColor(UiKit.INK);
        mSearch.setSingleLine(true);
        mSearch.setBackground(null);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(0xFFF1F2F6);
        sb.setCornerRadius(dp(24));
        mSearch.setBackground(sb);
        mSearch.setPadding(dp(20), dp(12), dp(20), dp(12));
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(48));
        sLp.leftMargin = dp(16); sLp.rightMargin = dp(16); sLp.bottomMargin = dp(12);
        mSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            public void onTextChanged(CharSequence s, int x, int y, int z) {
                mQuery = s == null ? "" : s.toString().trim().toLowerCase();
                render();
            }
            public void afterTextChanged(Editable s) {}
        });
        shell.addView(mSearch, sLp);

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        mCards = new LinearLayout(a);
        mCards.setOrientation(LinearLayout.VERTICAL);
        mCards.setPadding(dp(12), 0, dp(12), dp(96));
        sv.addView(mCards, new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        shell.addView(sv, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        mEmpty = new TextView(a);
        mEmpty.setText("没有标签页");
        mEmpty.setTextSize(15);
        mEmpty.setTextColor(UiKit.SUB);
        mEmpty.setGravity(Gravity.CENTER);
        mEmpty.setVisibility(GONE);
        shell.addView(mEmpty, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        mAdd = new TextView(a);
        mAdd.setText("＋");
        mAdd.setTextSize(28);
        mAdd.setTypeface(Typeface.DEFAULT_BOLD);
        mAdd.setTextColor(0xFFFFFFFF);
        mAdd.setGravity(Gravity.CENTER);
        GradientDrawable ab = new GradientDrawable();
        ab.setColor(UiKit.BLUE);
        ab.setCornerRadius(dp(16));
        mAdd.setBackground(ab);
        FrameLayout.LayoutParams addLp = new FrameLayout.LayoutParams(dp(56), dp(56));
        addLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        addLp.bottomMargin = dp(24);
        mAdd.setOnClickListener(v -> { mCb.create(mIncognitoOnly); mCb.onDismiss(); });
        addView(mAdd, addLp);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private ImageView iconView(int res) {
        ImageView iv = new ImageView(mA);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(10), dp(10), dp(10), dp(10));
        iv.setColorFilter(UiKit.INK);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(40)));
        return iv;
    }

    public void show() {
        mIncognitoOnly = false;
        mQuery = "";
        mSearch.setText("");
        boolean dark = HomeConfig.isDark(mA);
        setBackgroundColor(dark ? UiKit.DARK_PAGE : UiKit.PAGE);
        setVisibility(VISIBLE);
        bringToFront();
        render();
    }

    public void hide() { setVisibility(GONE); }

    public boolean isShowing() { return getVisibility() == VISIBLE; }

    public void render() {
        if (!isShowing()) return;
        final int n = mCb.count();
        int normal = 0, incog = 0;
        for (int i = 0; i < n; i++) {
            if (mCb.tab(i) != null && mCb.tab(i).incognito) incog++; else normal++;
        }
        mCount.setText(String.valueOf(mIncognitoOnly ? incog : normal));
        mGlasses.setColorFilter(mIncognitoOnly ? UiKit.BLUE : UiKit.INK);
        mCards.removeAllViews();

        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BrowserTab t = mCb.tab(i);
            if (t == null || t.incognito != mIncognitoOnly) continue;
            String hay = (t.displayTitle() + " " + t.url).toLowerCase();
            if (!mQuery.isEmpty() && !hay.contains(mQuery)) continue;
            shown.add(i);
        }
        mEmpty.setVisibility(shown.isEmpty() ? VISIBLE : GONE);
        mCards.setVisibility(shown.isEmpty() ? GONE : VISIBLE);
        ViewParent p = mCards.getParent();
        if (p instanceof View) ((View) p).setVisibility(shown.isEmpty() ? GONE : VISIBLE);

        int cols = mTwoColumns ? 2 : 1;
        for (int s = 0; s < shown.size(); s += cols) {
            LinearLayout row = new LinearLayout(mA);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            for (int k = 0; k < cols; k++) {
                LinearLayout.LayoutParams cell = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
                cell.setMargins(dp(4), dp(6), dp(4), dp(6));
                if (s + k < shown.size()) row.addView(card(shown.get(s + k)), cell);
                else row.addView(new View(mA), cell);
            }
            mCards.addView(row);
        }
    }

    private View card(final int idx) {
        final BrowserTab t = mCb.tab(idx);
        boolean selected = idx == mCb.current() && t.incognito == mIncognitoOnly;
        LinearLayout c = new LinearLayout(mA);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(HomeConfig.isDark(mA) ? UiKit.DARK_PAGE : UiKit.PAGE);
        g.setCornerRadius(dp(12));
        g.setStroke(selected ? dp(3) : dp(1), selected ? UiKit.BLUE : UiKit.LINE);
        c.setBackground(g);
        c.setClickable(true);
        c.setOnClickListener(v -> { mCb.select(idx); mCb.onDismiss(); });

        // 标题栏
        LinearLayout head = new LinearLayout(mA);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(8), dp(6), dp(6), dp(6));
        TextView fav = new TextView(mA);
        fav.setText(faviconText(t));
        fav.setTextSize(12);
        fav.setTypeface(Typeface.DEFAULT_BOLD);
        fav.setTextColor(0xFFFFFFFF);
        fav.setGravity(Gravity.CENTER);
        GradientDrawable fb = new GradientDrawable();
        fb.setColor(faviconColor(t));
        fb.setCornerRadius(dp(10));
        fav.setBackground(fb);
        head.addView(fav, new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView title = new TextView(mA);
        title.setText(t.displayTitle());
        title.setTextSize(13);
        title.setTextColor(HomeConfig.isDark(mA) ? UiKit.DARK_INK : UiKit.INK);
        title.setSingleLine();
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(8), 0, dp(4), 0);
        head.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView x = new TextView(mA);
        x.setText("×");
        x.setTextSize(19);
        x.setTextColor(UiKit.SUB);
        x.setGravity(Gravity.CENTER);
        x.setPadding(dp(8), 0, dp(2), 0);
        x.setOnClickListener(v -> { mCb.close(idx); render(); });
        head.addView(x);
        c.addView(head);

        // 缩略图占位：渐变 + 站点大字 + 域名（不抓取真实页面像素，避免卡顿）
        FrameLayout thumb = new FrameLayout(mA);
        GradientDrawable tg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{faviconColor(t), thumbBottom(t)});
        tg.setCornerRadius(dp(8));
        thumb.setBackground(tg);
        c.addView(thumb, new LinearLayout.LayoutParams(MATCH_PARENT, dp(mTwoColumns ? 150 : 220)));
        TextView big = new TextView(mA);
        big.setText(faviconText(t));
        big.setTextSize(mTwoColumns ? 44 : 64);
        big.setTypeface(Typeface.DEFAULT_BOLD);
        big.setTextColor(0x33FFFFFF);
        big.setGravity(Gravity.CENTER);
        thumb.addView(big, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
        TextView host = new TextView(mA);
        host.setText(shortHost(t));
        host.setTextSize(11);
        host.setTextColor(0xCCFFFFFF);
        host.setSingleLine();
        FrameLayout.LayoutParams hLp = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        hLp.gravity = Gravity.BOTTOM | Gravity.START;
        hLp.leftMargin = dp(10); hLp.bottomMargin = dp(8);
        thumb.addView(host, hLp);
        return c;
    }

    private static String shortHost(BrowserTab t) {
        String u = t.url;
        if (u == null || u.isEmpty()) return t.incognito ? "无痕浏览" : "wise浏览器";
        String s = u.replaceFirst("^https?://(www\\.)?", "");
        int i = s.indexOf('/');
        if (i > 0) s = s.substring(0, i);
        return s.length() > 28 ? s.substring(0, 28) + "…" : s;
    }

    private static String faviconText(BrowserTab t) {
        if (t.incognito) return "🕶";
        String s = shortHost(t);
        return s.isEmpty() ? "W" : s.substring(0, 1).toUpperCase();
    }

    private static int faviconColor(BrowserTab t) {
        int[] cs = {0xFF5B7CFA, 0xFFE4736B, 0xFF4FA3A5, 0xFF9B7BE0,
                0xFFE3A34A, 0xFF4C6EF5, 0xFFD96BA0, 0xFF5FA96B};
        String s = shortHost(t);
        int h = 0;
        for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i);
        return cs[Math.abs(h) % cs.length];
    }

    private static int thumbBottom(BrowserTab t) {
        int c = faviconColor(t);
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return 0xFF000000 | (Math.max(0, r - 60) << 16)
                | (Math.max(0, g - 60) << 8) | Math.max(0, b - 60);
    }

    private void showMore() {
        EdgeSheet.list(mA, "标签页", new CharSequence[]{
                "新建标签", "新建无痕标签", "关闭其他标签", "关闭全部标签"
        }, i -> {
            switch (i) {
                case 0: mCb.create(false); mCb.onDismiss(); break;
                case 1: mCb.create(true); mCb.onDismiss(); break;
                case 2: mCb.closeOthers(mCb.current()); render(); break;
                case 3: mCb.closeAll(); render(); break;
                default: break;
            }
        });
    }
}
