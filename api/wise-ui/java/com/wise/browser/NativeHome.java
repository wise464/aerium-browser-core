package com.wise.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;

/**
 * 原生手搓主页：不加载 HTML、不等 GeckoRuntime 渲染，setContentView 后立即可见。
 * 外观对齐用户给的 WISE 主页：背景图 + 大写 WISE + 胶囊搜索 + 4 列收藏 + 底部 5 键。
 *
 * CSS 自定义主页功能仍保留：设置里切到「HTML（CSS 自定义）」时 MainActivity 改用
 * HomePage.renderHome() 的 file:// 页面，wise/home.css 照常生效。
 */
public final class NativeHome extends FrameLayout {

    // 这两个常量定义在 ViewGroup.LayoutParams 里，FrameLayout 本身没有，必须显式取出
    private static final int MATCH_PARENT = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP_CONTENT = ViewGroup.LayoutParams.WRAP_CONTENT;

    public interface Callback {
        void onSearch(String text);
        void onOpen(String url);
        void onVoice();
        void onTabs();
        void onMenu();
        void onManage();
        void onEditShortcut(int index);
        void onAddShortcut();
        void onGoHome();
        void onNavBack();
        void onNavForward();
    }

    private final Callback cb;
    private final ImageView bgView;
    private final TextView tabCount;
    private final EditText searchInput;
    private final LinearLayout grid;
    private final LinearLayout shell;
    private GlassDock dock;
    private final int statusH;

    public NativeHome(Context c, Callback cb) {
        super(c);
        this.cb = cb;
        statusH = statusBarHeight(c);
        setLayoutParams(new ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT));

        bgView = new ImageView(c);
        bgView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(bgView, new LayoutParams(MATCH_PARENT, MATCH_PARENT));

        // 柔光遮罩，保证任意壁纸上文字可读
        View shade = new View(c);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x30FFFFFF, 0x55FFFFFF}));
        addView(shade, new LayoutParams(MATCH_PARENT, MATCH_PARENT));

        shell = new LinearLayout(c);
        shell.setOrientation(LinearLayout.VERTICAL);
        addView(shell, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        shell.setPadding(0, statusH, 0, 0);

        // 顶栏：WISE 居中 + 标签数
        FrameLayout top = new FrameLayout(c);
        top.setPadding(0, dp(20), 0, 0);
        TextView brand = new TextView(c);
        brand.setText("WISE");
        brand.setTextSize(28);
        brand.setTextColor(Color.BLACK);
        brand.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        brand.setLetterSpacing(0.22f);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        bp.gravity = Gravity.CENTER_HORIZONTAL;
        top.addView(brand, bp);

        tabCount = new TextView(c);
        tabCount.setText("1");
        tabCount.setTextSize(13);
        tabCount.setTextColor(0xFF2B2F36);
        tabCount.setGravity(Gravity.CENTER);
        tabCount.setBackgroundResource(R.drawable.bg_tab_count);
        tabCount.setOnClickListener(v -> cb.onTabs());
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(dp(30), dp(30));
        tp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        tp.rightMargin = dp(18);
        top.addView(tabCount, tp);
        shell.addView(top, new LinearLayout.LayoutParams(MATCH_PARENT, dp(64)));

        // 搜索胶囊
        LinearLayout searchWrap = new LinearLayout(c);
        searchWrap.setOrientation(LinearLayout.VERTICAL);
        searchWrap.setPadding(dp(16), dp(38), dp(16), 0);
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), 0, dp(8), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(26));
        bar.setBackground(bg);
        bar.setElevation(dp(4));

        ImageView lens = new ImageView(c);
        lens.setImageResource(R.drawable.ic_search);
        lens.setColorFilter(0xFF8B909A);
        bar.addView(lens, new LinearLayout.LayoutParams(dp(20), dp(20)));

        searchInput = new EditText(c);
        searchInput.setHint("搜索或输入网址");
        searchInput.setHintTextColor(0xFF8B909A);
        searchInput.setTextColor(0xFF111214);
        searchInput.setTextSize(15);
        searchInput.setBackground(null);
        searchInput.setSingleLine(true);
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        searchInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, dp(52), 1);
        ip.leftMargin = dp(10);
        bar.addView(searchInput, ip);
        searchInput.setOnEditorActionListener((v, id, e) -> { submit(); return true; });

        ImageButton mic = iconButton(c, R.drawable.ic_mic, 0xFF5B6069);
        mic.setOnClickListener(v -> cb.onVoice());
        bar.addView(mic, new LinearLayout.LayoutParams(dp(32), dp(32)));
        searchWrap.addView(bar, new LinearLayout.LayoutParams(MATCH_PARENT, dp(52)));

        TextView slogan = new TextView(c);
        slogan.setText("WISE · 轻快搜索");
        slogan.setTextSize(12);
        slogan.setTextColor(0xFF8B909A);
        slogan.setGravity(Gravity.CENTER_HORIZONTAL);
        slogan.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        sp.topMargin = dp(14);
        searchWrap.addView(slogan, sp);
        shell.addView(searchWrap, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        // 收藏区
        LinearLayout bm = new LinearLayout(c);
        bm.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams bmp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        bmp.topMargin = dp(38);
        bmp.leftMargin = dp(16);
        bmp.rightMargin = dp(16);
        shell.addView(bm, bmp);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView h = new TextView(c);
        h.setText("收藏");
        h.setTextSize(16);
        h.setTextColor(0xFF111214);
        h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        head.addView(h, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView more = new TextView(c);
        more.setText("管理");
        more.setTextSize(12);
        more.setTextColor(0xFF8B909A);
        more.setPadding(dp(12), dp(6), dp(4), dp(6));
        more.setOnClickListener(v -> cb.onManage());
        head.addView(more, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
        bm.addView(head, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

        grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        gp.topMargin = dp(14);
        bm.addView(grid, gp);

        // 弹簧，把底栏压到底部
        shell.addView(new View(c), new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        // 底部 5 键：与浏览器网页底栏同一款 iPhone 风格毛玻璃 Dock
        GlassDock tabbar = new GlassDock(c);
        dock = tabbar;
        tabbar.setOrientation(LinearLayout.HORIZONTAL);
        tabbar.setGravity(Gravity.CENTER_VERTICAL);
        tabbar.setDark(HomeConfig.isDark(c));
        tabbar.setRadius(30);
        tabbar.setPadding(dp(6), 0, dp(6), 0);
        tabbar.addView(navItem(c, R.drawable.ic_back, cb::onNavBack));
        tabbar.addView(navItem(c, R.drawable.ic_forward, cb::onNavForward));
        tabbar.addView(navItem(c, R.drawable.ic_home, cb::onGoHome));
        tabbar.addView(navItem(c, R.drawable.ic_tabs, cb::onTabs));
        tabbar.addView(navItem(c, R.drawable.ic_menu, cb::onMenu));
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(MATCH_PARENT, dp(64));
        tbp.leftMargin = dp(14); tbp.rightMargin = dp(14); tbp.bottomMargin = dp(14);
        shell.addView(tabbar, tbp);
    }

    private void submit() {
        String s = searchInput.getText().toString().trim();
        if (s.isEmpty()) return;
        searchInput.setText("");
        cb.onSearch(s);
    }

    private ImageButton iconButton(Context c, int res, int tint) {
        ImageButton b = new ImageButton(c);
        b.setImageResource(res);
        b.setColorFilter(tint);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setPadding(dp(6), dp(6), dp(6), dp(6));
        b.setBackground(null);
        return b;
    }

    /** Dock 内的按钮：玻璃容器已框住整体，按钮本身透明，只留图标与点击水波。 */
    private View navItem(Context c, int res, Runnable action) {
        LinearLayout box = new LinearLayout(c);
        box.setGravity(Gravity.CENTER);
        box.setLayoutParams(new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        ImageButton b = iconButton(c, res, HomeConfig.isDark(c) ? 0xFFF0F1F5 : WiseTheme.LIGHT_INK);
        b.setBackgroundResource(R.drawable.bg_dock_ripple);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        b.setOnClickListener(v -> action.run());
        box.addView(b);
        return box;
    }

    private static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 24);
    }

    private int dp(float v) { return dp(getContext(), v); }

    private static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    /** 每次进主页 / 切背景 / 增删收藏后刷新。 */
    /** 只切玻璃 Dock 的明暗，不重解码背景图（applyTheme 用，避免启动卡顿）。 */
    public void setDockDark(boolean d) { if (dock != null) dock.setDark(d); }

    public void refresh(Context c, int tabs) {
        tabCount.setText(String.valueOf(Math.max(1, tabs)));
        boolean dark = HomeConfig.isDark(c);
        if (dock != null) dock.setDark(dark);
        ((View) shell.getChildAt(0)).setAlpha(dark ? 0.85f : 1f);
        loadBackground(c);
        renderGrid(c);
    }

    private void loadBackground(Context c) {
        Bitmap bmp = null;
        File custom = new File(HomePage.dir(c), "background.jpg");
        File pub = HomePage.publicDir();
        if (pub != null) {
            File f = new File(pub, "background.jpg");
            if (f.isFile() && f.canRead()) custom = f;
        }
        try {
            if (custom.isFile() && custom.canRead()) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeFile(custom.getAbsolutePath(), o);
                int sample = 1;
                while (o.outWidth / sample > 1080 || o.outHeight / sample > 1920) sample *= 2;
                BitmapFactory.Options o2 = new BitmapFactory.Options();
                o2.inSampleSize = sample;
                bmp = BitmapFactory.decodeFile(custom.getAbsolutePath(), o2);
            } else {
                InputStream in = c.getAssets().open("home/bg" + (HomeConfig.bgIndex(c) + 1) + ".jpg");
                bmp = BitmapFactory.decodeStream(in);
                in.close();
            }
        } catch (Exception ignored) {}
        bgView.setImageBitmap(bmp);
    }

    /** 严格 4 列网格：固定行高、图标尺寸、文字高度，空位用透明占位补齐。 */
    private void renderGrid(Context c) {
        grid.removeAllViews();
        JSONArray list = HomeConfig.shortcuts(c);
        int addIndex = list.length();              // 只有这一个「添加」，其余空位留白
        int total = addIndex + 1;
        int rows = (total + 3) / 4;
        int cellH = dp(84), icoS = dp(52), labelH = dp(18);
        int idx = 0;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(c);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            for (int col = 0; col < 4; col++, idx++) {
                LinearLayout cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
                cell.setLayoutParams(new LinearLayout.LayoutParams(0, cellH, 1));

                if (idx > addIndex) {           // 透明占位，保证每行高度/列宽一致
                    cell.addView(new View(c), new LinearLayout.LayoutParams(icoS, icoS));
                } else if (idx == addIndex) {
                    TextView ico = new TextView(c);
                    ico.setText("＋");
                    ico.setTextSize(25);
                    ico.setTextColor(0xFF8B909A);
                    ico.setGravity(Gravity.CENTER);
                    GradientDrawable gd = new GradientDrawable();
                    gd.setColor(Color.WHITE);
                    gd.setCornerRadius(icoS / 2f);
                    gd.setStroke(dp(1.5f), 0xFFCDD2DB);
                    ico.setBackground(gd);
                    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(icoS, icoS);
                    ip.bottomMargin = dp(8);
                    cell.addView(ico, ip);
                    cell.addView(label(c, "添加", labelH));
                    cell.setOnClickListener(v -> cb.onAddShortcut());
                } else {
                    JSONObject o = list.optJSONObject(idx);
                    if (o == null) { row.addView(cell); continue; }
                    final String url = o.optString("url");
                    final int pos = idx;
                    String name = o.optString("name", "?");
                    int c1 = parseColor(o.optString("color", "#9aa3b0"), 0xFF9AA3B0);
                    int c2 = shade(c1);
                    TextView ico = new TextView(c);
                    ico.setText(name.isEmpty() ? "?" : name.substring(0, 1));
                    ico.setTextColor(Color.WHITE);
                    ico.setTextSize(19);
                    ico.setGravity(Gravity.CENTER);
                    GradientDrawable gd = new GradientDrawable(
                            GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
                    gd.setShape(GradientDrawable.OVAL);
                    ico.setBackground(gd);
                    ico.setElevation(dp(3));
                    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(icoS, icoS);
                    ip.bottomMargin = dp(8);
                    cell.addView(ico, ip);
                    cell.addView(label(c, name, labelH));
                    cell.setOnClickListener(v -> cb.onOpen(url));
                    // 长按直接编辑这一格
                    cell.setOnLongClickListener(v -> { cb.onEditShortcut(pos); return true; });
                }
                row.addView(cell);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(MATCH_PARENT, cellH);
            if (r < rows - 1) rp.bottomMargin = dp(18);
            grid.addView(row, rp);
        }
    }

    private TextView label(Context c, String text, int h) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(12);
        t.setTextColor(0xFF3C414A);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setLayoutParams(new LinearLayout.LayoutParams(MATCH_PARENT, h));
        return t;
    }

    private static int parseColor(String s, int fallback) {
        try { return Color.parseColor(s); } catch (Exception e) { return fallback; }
    }

    private static int shade(int c) {
        float[] hsv = new float[3];
        Color.colorToHSV(c, hsv);
        hsv[2] = Math.max(0.18f, hsv[2] * 0.72f);
        return Color.HSVToColor(hsv);
    }
}
