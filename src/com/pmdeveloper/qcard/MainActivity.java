package com.pmdeveloper.qcard;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QCard MainActivity — Dribbble/Mobbin Editorial Linen + Obsidian Titanium Bento Wallet,
 * Floating Bottom Navigation Dock + Raised Scan FAB, Tactile Business Card Stack,
 * 1-tap Call / Save-to-Phone-Contacts / CRM Excel / vCard (.vcf), and live ZXing vCard QR Code.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qcard_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final int REQ_PICK_IMAGE = 401;
    private static final int REQ_CAMERA = 402;
    private static final int REQ_CAMERA_PERM = 403;
    private static final int REQ_PICK_MY_PHOTO = 404;

    private static final int PAGE_WALLET = 0;
    private static final int PAGE_MY_CARD = 1;

    private static final String[] TAGS = { "VIP", "Client", "Partner", "Supplier", "Lead" };

    private enum EngineState { LOADING, READY, ERROR }

    private boolean lightTheme = true;
    private int currentPage = PAGE_WALLET;
    private String selectedTag = "ALL";
    private String searchQuery = "";
    private boolean scanning = false;
    private boolean nlpReady = false;
    private EngineState engineState = EngineState.LOADING;
    private String engineError = "";

    private long nativeHandle = 0L;
    private QCardModelManager modelManager;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adMobManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Uri pendingCameraUri;

    private LinearLayout cardListHost;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightTheme = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_LIGHT, true);
        modelManager = new QCardModelManager(this);
        proManager = new ProEntitlementManager(this, this);
        if (!ProEntitlementManager.isPro(this)) {
            adMobManager = new AdMobRewardedManager(this);
        }

        applySystemBars();
        rebuildUi();
        initEngineAsync();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) processCardUri(uri);
        }
    }

    private void initEngineAsync() {
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
            } catch (Throwable t) {
                engineState = EngineState.ERROR;
                engineError = t.getMessage() != null ? t.getMessage() : "init error";
            }
        });
    }

    private void ensureEngineLoaded() throws Exception {
        if (nativeHandle != 0L) return;
        File textModel = modelManager.ensureTextModel();
        File nlpModel = modelManager.ensureNlpModel();
        long h = QTensorOcrNative.nativeCreate(4);
        if (h == 0L) throw new IllegalStateException("nativeCreate failed");
        int rc = QTensorOcrNative.nativeLoadText(h, textModel.getAbsolutePath());
        if (rc != 0) throw new IllegalStateException("nativeLoadText rc=" + rc);
        QTensorOcrNative.nativeSetQualityMode(h, false);
        int rcNlp = QTensorOcrNative.nativeLoadNlp(h, nlpModel.getAbsolutePath());
        nlpReady = (rcNlp == 0);
        android.util.Log.i("QCardAI", "nativeLoadText rc=" + rc + " nativeLoadNlp rc=" + rcNlp);
        nativeHandle = h;
        engineState = EngineState.READY;
    }

    private void applySystemBars() {
        Window w = getWindow();
        int bg = lightTheme ? Color.parseColor("#FAF8F5") : Color.parseColor("#0C0B0A");
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View dec = w.getDecorView();
            int flags = dec.getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            dec.setSystemUiVisibility(flags);
        }
    }

    private String t(String key) { return AppLang.t(this, key); }
    private String tf(String key, Object... args) { return AppLang.tf(this, key, args); }
    private int dp(int v) { return CardTheme.dp(this, v); }

    private void rebuildUi() {
        applySystemBars();

        FrameLayout shell = new FrameLayout(this);
        shell.setBackground(CardTheme.canvasBackdrop(lightTheme));
        shell.setFitsSystemWindows(true);

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setPadding(dp(16), dp(12), dp(16), 0);

        mainCol.addView(buildHeader());
        if (scanning) {
            mainCol.addView(spaceV(8));
            TextView scanBanner = new TextView(this);
            scanBanner.setText(t("Reading business card..."));
            scanBanner.setTextSize(13f);
            scanBanner.setTypeface(Typeface.DEFAULT_BOLD);
            scanBanner.setGravity(Gravity.CENTER);
            scanBanner.setTextColor(Color.WHITE);
            scanBanner.setBackground(CardTheme.solidPill(this, 12, CardTheme.accent(lightTheme)));
            scanBanner.setPadding(dp(12), dp(10), dp(12), dp(10));
            mainCol.addView(scanBanner);
        }
        mainCol.addView(spaceV(10));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(106)); // clearance for Floating Bottom Dock + raised FAB

        if (currentPage == PAGE_WALLET) {
            buildWalletPage(body);
        } else {
            buildMyCardPage(body);
        }
        scroll.addView(body);
        mainCol.addView(scroll);

        shell.addView(mainCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View dock = buildFloatingDock();
        FrameLayout.LayoutParams dockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        dockLp.leftMargin = dp(18);
        dockLp.rightMargin = dp(18);
        dockLp.bottomMargin = dp(14);
        shell.addView(dock, dockLp);

        setContentView(shell);
    }

    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout monogram = new FrameLayout(this);
        monogram.setBackground(CardTheme.obsidianHero(this, 13));
        monogram.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_wallet);
        iv.setColorFilter(CardTheme.GOLD);
        monogram.addView(iv, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        row.addView(monogram);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        titles.setLayoutParams(tlp);

        TextView title = new TextView(this);
        title.setText("QCard");
        title.setTextSize(20f);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        titles.addView(title);

        boolean pro = ProEntitlementManager.isPro(this);
        TextView sub = new TextView(this);
        sub.setText(pro ? t("Pro Active") : tf("Free %d/5 today", DailyQuotaManager.getRemaining(this, false)));
        sub.setTextSize(12f);
        sub.setTextColor(CardTheme.textMuted(lightTheme));
        titles.addView(sub);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(CardTheme.surface(this, 13, lightTheme, true));
        menuBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        menuBtn.setClickable(true);
        ImageView menuIv = new ImageView(this);
        menuIv.setImageResource(R.drawable.ic_menu);
        menuIv.setColorFilter(CardTheme.textPrimary(lightTheme));
        menuBtn.addView(menuIv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn);
        return row;
    }

    private View buildFloatingDock() {
        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setClipChildren(false);
        wrapper.setClipToPadding(false);

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(CardTheme.dockCapsule(this, lightTheme));
        pill.setElevation(dp(8));
        pill.setPadding(dp(6), dp(6), dp(6), dp(6));

        pill.addView(dockNavBtn(PAGE_WALLET, R.drawable.ic_wallet, t("Wallet")));
        pill.addView(spaceH(138)); // room for center raised Scan FAB
        pill.addView(dockNavBtn(PAGE_MY_CARD, R.drawable.ic_qr, t("My Card")));

        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60), Gravity.BOTTOM);
        wrapper.addView(pill, pillLp);

        // Raised Center Scan FAB
        LinearLayout fab = new LinearLayout(this);
        fab.setOrientation(LinearLayout.HORIZONTAL);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(CardTheme.solidPill(this, 26, CardTheme.accent(lightTheme)));
        fab.setElevation(dp(12));
        fab.setPadding(dp(16), dp(10), dp(16), dp(10));
        fab.setClickable(true);
        fab.addView(CardTheme.vectorIcon(this, R.drawable.ic_camera, 18, Color.WHITE));
        TextView fabTv = new TextView(this);
        fabTv.setText(t("Scan Card"));
        fabTv.setTextSize(13f);
        fabTv.setSingleLine(true);
        fabTv.setTypeface(Typeface.DEFAULT_BOLD);
        fabTv.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.leftMargin = dp(6);
        fab.addView(fabTv, flp);
        fab.setOnClickListener(v -> showScanChooserSheet());

        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(52), Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
        fabLp.bottomMargin = dp(18);
        wrapper.addView(fab, fabLp);

        return wrapper;
    }

    private View dockNavBtn(int pageIdx, int iconRes, String label) {
        boolean sel = (currentPage == pageIdx);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        b.setClickable(true);
        int col = sel ? CardTheme.accent(lightTheme) : CardTheme.textMuted(lightTheme);
        ImageView iv = CardTheme.vectorIcon(this, iconRes, 19, col);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(19), dp(19));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        b.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(10.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(col);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER_HORIZONTAL;
        tlp.topMargin = dp(2);
        b.addView(tv, tlp);
        b.setOnClickListener(v -> {
            if (currentPage != pageIdx) {
                currentPage = pageIdx;
                rebuildUi();
            }
        });
        return b;
    }

    private void buildWalletPage(LinearLayout parent) {
        List<CardRecord> all = CardWalletStore.list(this);

        // 1. Live Search Pill
        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(CardTheme.surface(this, 16, lightTheme, false));
        searchBox.setPadding(dp(12), dp(4), dp(12), dp(4));
        searchBox.addView(CardTheme.vectorIcon(this, R.drawable.ic_search, 18, CardTheme.textMuted(lightTheme)));
        EditText searchEt = new EditText(this);
        searchEt.setBackgroundColor(Color.TRANSPARENT);
        searchEt.setHint(t("Search name, company, phone, LINE..."));
        searchEt.setText(searchQuery);
        searchEt.setSingleLine(true);
        searchEt.setTextSize(13.5f);
        searchEt.setTextColor(CardTheme.textPrimary(lightTheme));
        searchEt.setHintTextColor(CardTheme.textMuted(lightTheme));
        searchEt.setPadding(dp(10), dp(10), dp(6), dp(10));
        searchEt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                searchQuery = s != null ? s.toString() : "";
                populateCardStack();
            }
        });
        searchBox.addView(searchEt);
        parent.addView(searchBox);
        parent.addView(spaceV(12));

        // 2. Asymmetric Bento Row: Obsidian Hero Tile + Champagne Sand Tile
        LinearLayout bento = new LinearLayout(this);
        bento.setOrientation(LinearLayout.HORIZONTAL);

        // Left: Obsidian Hero Tile
        LinearLayout heroTile = new LinearLayout(this);
        heroTile.setOrientation(LinearLayout.VERTICAL);
        heroTile.setBackground(CardTheme.obsidianHero(this, 20));
        heroTile.setPadding(dp(16), dp(14), dp(14), dp(14));
        heroTile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.48f));

        TextView kLbl = new TextView(this);
        kLbl.setText(t("SAVED CARDS"));
        kLbl.setTextSize(10.5f);
        kLbl.setLetterSpacing(0.08f);
        kLbl.setTypeface(Typeface.DEFAULT_BOLD);
        kLbl.setTextColor(Color.parseColor("#D6CFC5"));
        heroTile.addView(kLbl);

        TextView kVal = new TextView(this);
        kVal.setText(String.valueOf(all.size()));
        kVal.setTextSize(30f);
        kVal.setTypeface(Typeface.DEFAULT_BOLD);
        kVal.setTextColor(Color.WHITE);
        heroTile.addView(kVal);
        heroTile.addView(spaceV(8));

        LinearLayout heroActions = new LinearLayout(this);
        heroActions.setOrientation(LinearLayout.HORIZONTAL);
        heroActions.addView(bentoMiniPill(t("Excel"), true, v -> exportWallet(false, false)));
        heroActions.addView(spaceH(6));
        heroActions.addView(bentoMiniPill(t(".vcf"), false, v -> exportVcfBundle(false)));
        heroTile.addView(heroActions);
        bento.addView(heroTile);
        bento.addView(spaceH(10));

        // Right: Champagne Bronze Tile (VIP & Leads)
        LinearLayout vipTile = new LinearLayout(this);
        vipTile.setOrientation(LinearLayout.VERTICAL);
        vipTile.setBackground(CardTheme.sandBento(this, 20, lightTheme));
        vipTile.setPadding(dp(14), dp(14), dp(14), dp(14));
        vipTile.setClickable(true);
        vipTile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView vLbl = new TextView(this);
        vLbl.setText(t("VIP & LEADS"));
        vLbl.setTextSize(10.5f);
        vLbl.setLetterSpacing(0.06f);
        vLbl.setTypeface(Typeface.DEFAULT_BOLD);
        vLbl.setTextColor(CardTheme.accent(lightTheme));
        vipTile.addView(vLbl);

        TextView vVal = new TextView(this);
        vVal.setText(String.valueOf(CardWalletStore.countHotTags(all)));
        vVal.setTextSize(30f);
        vVal.setTypeface(Typeface.DEFAULT_BOLD);
        vVal.setTextColor(CardTheme.textPrimary(lightTheme));
        vipTile.addView(vVal);
        vipTile.addView(spaceV(10));

        TextView vSub = new TextView(this);
        vSub.setText(t("Tap to filter"));
        vSub.setTextSize(11.5f);
        vSub.setTypeface(Typeface.DEFAULT_BOLD);
        vSub.setTextColor(CardTheme.accent(lightTheme));
        vipTile.addView(vSub);
        vipTile.setOnClickListener(v -> {
            selectedTag = "VIP".equals(selectedTag) ? "ALL" : "VIP";
            rebuildUi();
        });
        bento.addView(vipTile);
        parent.addView(bento);
        parent.addView(spaceV(12));

        // 3. Horizontal Tag Pills
        HorizontalScrollView tagScroll = new HorizontalScrollView(this);
        tagScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tagRow = new LinearLayout(this);
        tagRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] allTags = new String[TAGS.length + 1];
        allTags[0] = "ALL";
        System.arraycopy(TAGS, 0, allTags, 1, TAGS.length);
        for (int i = 0; i < allTags.length; i++) {
            final String tg = allTags[i];
            String label = "ALL".equals(tg) ? t("All") : t(tg);
            boolean sel = tg.equals(selectedTag);
            TextView pill = new TextView(this);
            pill.setText(label);
            pill.setTextSize(12f);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(14), dp(8), dp(14), dp(8));
            int col = "ALL".equals(tg) ? CardTheme.accent(lightTheme) : CardTheme.tagColor(tg);
            pill.setBackground(sel ? CardTheme.solidPill(this, 18, col) : CardTheme.surface(this, 18, lightTheme, true));
            pill.setTextColor(sel ? Color.WHITE : CardTheme.textPrimary(lightTheme));
            pill.setOnClickListener(v -> {
                if (!tg.equals(selectedTag)) {
                    selectedTag = tg;
                    rebuildUi();
                }
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            if (i > 0) tlp.leftMargin = dp(8);
            tagRow.addView(pill, tlp);
        }
        tagScroll.addView(tagRow);
        parent.addView(tagScroll);
        parent.addView(spaceV(12));

        // 4. Tactile Physical Business Card Stack Container
        cardListHost = new LinearLayout(this);
        cardListHost.setOrientation(LinearLayout.VERTICAL);
        parent.addView(cardListHost);
        populateCardStack();
    }

    private View bentoMiniPill(String label, boolean gold, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(11), dp(6), dp(11), dp(6));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(10));
        gd.setColor(gold ? CardTheme.GOLD : Color.parseColor("#2E2A26"));
        tv.setBackground(gd);
        tv.setTextColor(gold ? CardTheme.OBSIDIAN : Color.WHITE);
        tv.setClickable(true);
        tv.setOnClickListener(click);
        return tv;
    }

    private void populateCardStack() {
        if (cardListHost == null) return;
        cardListHost.removeAllViews();

        List<CardRecord> all = CardWalletStore.list(this);
        List<CardRecord> visible = CardWalletStore.filter(all, selectedTag, searchQuery);

        if (all.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(CardTheme.surface(this, 18, lightTheme, false));
            empty.setPadding(dp(20), dp(36), dp(20), dp(36));
            ImageView iv = CardTheme.vectorIcon(this, R.drawable.ic_wallet, 34, CardTheme.accent(lightTheme));
            empty.addView(iv);
            empty.addView(spaceV(10));
            TextView tv = new TextView(this);
            tv.setText(t("No cards yet — tap + Scan Card below"));
            tv.setTextSize(14f);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(CardTheme.textMuted(lightTheme));
            empty.addView(tv);
            cardListHost.addView(empty);
            return;
        }
        if (visible.isEmpty()) {
            TextView em = new TextView(this);
            em.setText(t("No contacts match search"));
            em.setTextSize(13.5f);
            em.setGravity(Gravity.CENTER);
            em.setTextColor(CardTheme.textMuted(lightTheme));
            em.setPadding(dp(16), dp(28), dp(16), dp(28));
            cardListHost.addView(em);
            return;
        }

        for (CardRecord c : visible) {
            int tCol = CardTheme.tagColor(c.tagKey);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(CardTheme.surface(this, 18, lightTheme, true));
            card.setPadding(dp(12), dp(12), dp(12), dp(10));
            card.setClickable(true);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            // Vertical tag accent stripe
            View stripe = new View(this);
            stripe.setBackground(CardTheme.stripeDrawable(this, tCol));
            stripe.setLayoutParams(new LinearLayout.LayoutParams(dp(4), dp(46)));
            top.addView(stripe);
            top.addView(spaceH(10));

            // Avatar / Monogram badge
            FrameLayout avatar = new FrameLayout(this);
            avatar.setBackground(CardTheme.tintBadge(this, 14, lightTheme, tCol));
            avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView initTv = new TextView(this);
            initTv.setText(initials(c.fullName));
            initTv.setTextSize(15f);
            initTv.setTypeface(Typeface.DEFAULT_BOLD);
            initTv.setTextColor(tCol);
            avatar.addView(initTv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            top.addView(avatar);
            top.addView(spaceH(10));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView nameTv = new TextView(this);
            nameTv.setText(c.fullName);
            nameTv.setTextSize(15f);
            nameTv.setSingleLine(true);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            nameTv.setTextColor(CardTheme.textPrimary(lightTheme));
            info.addView(nameTv);

            String subTxt = buildSubtitle(c);
            TextView subTv = new TextView(this);
            subTv.setText(subTxt);
            subTv.setTextSize(12.5f);
            subTv.setSingleLine(true);
            subTv.setEllipsize(TextUtils.TruncateAt.END);
            subTv.setTextColor(CardTheme.textMuted(lightTheme));
            info.addView(subTv);
            top.addView(info);

            Bitmap cardThumb = decodeSampledBitmap(c.imagePath, dp(112), dp(72));
            if (cardThumb != null) {
                top.addView(spaceH(8));
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(cardThumb);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setClipToOutline(true);
                GradientDrawable clip = new GradientDrawable();
                clip.setCornerRadius(dp(8));
                clip.setColor(Color.WHITE);
                iv.setBackground(clip);
                top.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(38)));
            }
            card.addView(top);

            // Bottom subtle quick-action strip (Call | Save Contact | Tag Badge)
            card.addView(spaceV(8));
            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tagPill = new TextView(this);
            tagPill.setText(t(c.tagKey != null && !c.tagKey.isEmpty() ? c.tagKey : "Client"));
            tagPill.setTextSize(11f);
            tagPill.setTypeface(Typeface.DEFAULT_BOLD);
            tagPill.setTextColor(tCol);
            tagPill.setBackground(CardTheme.tintBadge(this, 8, lightTheme, tCol));
            tagPill.setPadding(dp(8), dp(4), dp(8), dp(4));
            actRow.addView(tagPill);

            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            actRow.addView(spacer);

            if (c.phone != null && !c.phone.trim().isEmpty()) {
                actRow.addView(microIconAction(R.drawable.ic_phone, t("Call"), v -> dialPhone(c.phone)));
                actRow.addView(spaceH(6));
            }
            actRow.addView(microIconAction(R.drawable.ic_user_plus, t("Save Contact"), v -> insertToPhoneContacts(c)));
            card.addView(actRow);

            card.setOnClickListener(v -> showCardDetailDialog(c));
            card.setOnLongClickListener(v -> {
                CardWalletStore.deleteById(this, c.id);
                rebuildUi();
                return true;
            });
            cardListHost.addView(card);
            cardListHost.addView(spaceV(10));
        }
    }

    private View microIconAction(int iconRes, String label, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(CardTheme.mutedPill(this, 10, lightTheme));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.setClickable(true);
        b.addView(CardTheme.vectorIcon(this, iconRes, 14, CardTheme.accent(lightTheme)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(CardTheme.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        b.addView(tv, lp);
        b.setOnClickListener(click);
        return b;
    }

    private void buildMyCardPage(LinearLayout parent) {
        CardRecord me = CardWalletStore.getMyCard(this);

        // 1. Obsidian Titanium Digital Card
        LinearLayout execCard = new LinearLayout(this);
        execCard.setOrientation(LinearLayout.VERTICAL);
        execCard.setBackground(CardTheme.obsidianHero(this, 22));
        execCard.setPadding(dp(20), dp(18), dp(20), dp(18));
        execCard.setClickable(true);
        execCard.setOnClickListener(v -> showEditMyCardDialog(me));

        LinearLayout hdrRow = new LinearLayout(this);
        hdrRow.setOrientation(LinearLayout.HORIZONTAL);
        hdrRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout avatarBox = new FrameLayout(this);
        GradientDrawable avBg = new GradientDrawable();
        avBg.setCornerRadius(dp(18));
        avBg.setColor(Color.parseColor("#2A2218"));
        avBg.setStroke(dp(2), CardTheme.GOLD);
        avatarBox.setBackground(avBg);
        avatarBox.setClipToOutline(true);
        avatarBox.setClickable(true);
        avatarBox.setOnClickListener(v -> openMyCardPhotoPicker());

        Bitmap myAvatar = decodeSampledBitmap(me.imagePath, dp(160), dp(160));
        if (myAvatar != null) {
            ImageView avIv = new ImageView(this);
            avIv.setImageBitmap(myAvatar);
            avIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avatarBox.addView(avIv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            TextView avInit = new TextView(this);
            avInit.setText(initials(me.fullName));
            avInit.setTextSize(20f);
            avInit.setTypeface(Typeface.DEFAULT_BOLD);
            avInit.setTextColor(CardTheme.GOLD);
            avatarBox.addView(avInit, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        }
        hdrRow.addView(avatarBox, new LinearLayout.LayoutParams(dp(68), dp(68)));
        hdrRow.addView(spaceH(14));

        LinearLayout hdrText = new LinearLayout(this);
        hdrText.setOrientation(LinearLayout.VERTICAL);
        hdrText.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView kBadge = new TextView(this);
        kBadge.setText(t("YOUR DIGITAL CARD"));
        kBadge.setTextSize(10.5f);
        kBadge.setLetterSpacing(0.10f);
        kBadge.setTypeface(Typeface.DEFAULT_BOLD);
        kBadge.setTextColor(CardTheme.GOLD);
        hdrText.addView(kBadge);
        hdrText.addView(spaceV(4));

        TextView nameTv = new TextView(this);
        nameTv.setText(me.fullName);
        nameTv.setTextSize(20f);
        nameTv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        nameTv.setTextColor(Color.WHITE);
        hdrText.addView(nameTv);

        TextView roleTv = new TextView(this);
        roleTv.setText((me.jobTitle != null ? me.jobTitle : "")
                + (!TextUtils.isEmpty(me.company) ? " · " + me.company : ""));
        roleTv.setTextSize(13f);
        roleTv.setTextColor(Color.parseColor("#D6CFC5"));
        hdrText.addView(roleTv);

        hdrRow.addView(hdrText);
        execCard.addView(hdrRow);
        execCard.addView(spaceV(12));

        for (String line : new String[]{ me.phone, me.email, me.lineId, me.website }) {
            if (line == null || line.trim().isEmpty()) continue;
            TextView lt = new TextView(this);
            lt.setText(line.trim());
            lt.setTextSize(12.5f);
            lt.setTextColor(Color.parseColor("#FAF8F5"));
            lt.setPadding(0, dp(2), 0, dp(2));
            execCard.addView(lt);
        }
        parent.addView(execCard);
        parent.addView(spaceV(14));

        // 2. Crisp Scannable ZXing vCard QR Code Frame
        LinearLayout qrCard = new LinearLayout(this);
        qrCard.setOrientation(LinearLayout.VERTICAL);
        qrCard.setGravity(Gravity.CENTER_HORIZONTAL);
        qrCard.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        qrCard.setPadding(dp(18), dp(20), dp(18), dp(18));

        Bitmap qrBmp = VCardQrHelper.createQrBitmap(
                VCardQrHelper.toVCard(me), dp(220), CardTheme.OBSIDIAN, Color.WHITE);
        if (qrBmp != null) {
            FrameLayout qrBg = new FrameLayout(this);
            GradientDrawable whiteBox = new GradientDrawable();
            whiteBox.setColor(Color.WHITE);
            whiteBox.setCornerRadius(dp(16));
            whiteBox.setStroke(dp(1), Color.parseColor("#E7E2DA"));
            qrBg.setBackground(whiteBox);
            qrBg.setPadding(dp(12), dp(12), dp(12), dp(12));
            ImageView qiv = new ImageView(this);
            qiv.setImageBitmap(qrBmp);
            qrBg.addView(qiv, new FrameLayout.LayoutParams(dp(200), dp(200)));
            qrCard.addView(qrBg);
            qrCard.addView(spaceV(12));
        }

        TextView qrHint = new TextView(this);
        qrHint.setText(t("Scan QR with any camera to save my contact instantly"));
        qrHint.setTextSize(12.5f);
        qrHint.setGravity(Gravity.CENTER);
        qrHint.setTextColor(CardTheme.textMuted(lightTheme));
        qrCard.addView(qrHint);
        qrCard.addView(spaceV(14));

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.addView(compactActionBtn(R.drawable.ic_text, t("Edit My Card"), true, v -> showEditMyCardDialog(me)),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        btns.addView(spaceH(8));
        btns.addView(compactActionBtn(R.drawable.ic_photo, t("Share Card Image"), false, v -> shareMyCardImage(me)),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        qrCard.addView(btns);
        qrCard.addView(spaceV(8));

        LinearLayout btns2 = new LinearLayout(this);
        btns2.setOrientation(LinearLayout.HORIZONTAL);
        btns2.addView(compactActionBtn(R.drawable.ic_share, t("Share .vcf"), false, v -> shareSingleVcf(me)),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        btns2.addView(spaceH(8));
        boolean hasPhoto = !TextUtils.isEmpty(me.imagePath) && new File(me.imagePath).exists();
        btns2.addView(compactActionBtn(R.drawable.ic_camera, hasPhoto ? t("Change Photo") : t("Add Photo / Logo"), false, v -> openMyCardPhotoPicker()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        qrCard.addView(btns2);
        parent.addView(qrCard);
    }

    private void showScanChooserSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        sheet.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("Scan Business Card"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_camera, t("Take Card Photo"), true, v -> { dlg.dismiss(); openCameraCapture(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_photo, t("Select Card Photo"), false, v -> { dlg.dismiss(); openGalleryPicker(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_plus, t("Add Contact Manually"), false, v -> {
            dlg.dismiss();
            showEditCardDialog(BusinessCardParser.parse(""), false);
        }));

        dlg.setContentView(sheet);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void showCardDetailDialog(CardRecord rec) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        int tCol = CardTheme.tagColor(rec.tagKey);
        TextView tagBadge = new TextView(this);
        tagBadge.setText(t(rec.tagKey != null && !rec.tagKey.isEmpty() ? rec.tagKey : "Client"));
        tagBadge.setTextSize(11.5f);
        tagBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tagBadge.setTextColor(tCol);
        tagBadge.setBackground(CardTheme.tintBadge(this, 8, lightTheme, tCol));
        tagBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        box.addView(tagBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(spaceV(6));

        TextView nameTv = new TextView(this);
        nameTv.setText(rec.fullName);
        nameTv.setTextSize(19f);
        nameTv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        nameTv.setTextColor(CardTheme.textPrimary(lightTheme));
        box.addView(nameTv);

        String sub = buildSubtitle(rec);
        if (!sub.isEmpty()) {
            TextView subTv = new TextView(this);
            subTv.setText(sub);
            subTv.setTextSize(13.5f);
            subTv.setTextColor(CardTheme.textMuted(lightTheme));
            box.addView(subTv);
        }
        box.addView(spaceV(10));

        // 1-tap Executive Action Strip (Call | Save Contact | Email | Share .vcf)
        LinearLayout actStrip = new LinearLayout(this);
        actStrip.setOrientation(LinearLayout.HORIZONTAL);
        if (!TextUtils.isEmpty(rec.phone)) {
            actStrip.addView(compactActionBtn(R.drawable.ic_phone, t("Call"), true, v -> dialPhone(rec.phone)),
                    new LinearLayout.LayoutParams(0, dp(42), 1f));
            actStrip.addView(spaceH(6));
        }
        actStrip.addView(compactActionBtn(R.drawable.ic_user_plus, t("Save Contact"), TextUtils.isEmpty(rec.phone), v -> insertToPhoneContacts(rec)),
                new LinearLayout.LayoutParams(0, dp(42), 1.3f));
        actStrip.addView(spaceH(6));
        actStrip.addView(compactActionBtn(R.drawable.ic_share, ".vcf", false, v -> shareSingleVcf(rec)),
                new LinearLayout.LayoutParams(0, dp(42), 0.7f));
        box.addView(actStrip);
        box.addView(spaceV(10));

        // Structured contact summary grid
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setBackground(CardTheme.mutedPill(this, 14, lightTheme));
        grid.setPadding(dp(12), dp(8), dp(12), dp(8));
        if (!TextUtils.isEmpty(rec.phone)) grid.addView(statRow(t("Phone"), rec.phone));
        if (!TextUtils.isEmpty(rec.email)) grid.addView(statRow(t("Email"), rec.email));
        if (!TextUtils.isEmpty(rec.lineId)) grid.addView(statRow(t("LINE ID"), rec.lineId));
        if (!TextUtils.isEmpty(rec.website)) grid.addView(statRow(t("Website"), rec.website));
        if (!TextUtils.isEmpty(rec.address)) grid.addView(statRow(t("Address"), rec.address));
        if (!TextUtils.isEmpty(rec.note)) grid.addView(statRow(t("Note"), rec.note));
        box.addView(grid);

        Bitmap previewBmp = decodeSampledBitmap(rec.imagePath, 900, 900);
        if (previewBmp != null) {
            box.addView(spaceV(10));
            TextView imgLbl = new TextView(this);
            imgLbl.setText(t("Attached Card Photo") + " (" + t("Tap photo to zoom") + ")");
            imgLbl.setTextSize(12f);
            imgLbl.setTypeface(Typeface.DEFAULT_BOLD);
            imgLbl.setTextColor(CardTheme.textMuted(lightTheme));
            box.addView(imgLbl);
            box.addView(spaceV(6));

            ImageView iv = new ImageView(this);
            iv.setImageBitmap(previewBmp);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setMaxHeight(dp(145));
            iv.setBackground(CardTheme.mutedPill(this, 12, lightTheme));
            iv.setPadding(dp(4), dp(4), dp(4), dp(4));
            iv.setOnClickListener(v -> showFullPhotoDialog(rec.imagePath));
            box.addView(iv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        String cleanDetails = BusinessCardParser.sanitizeStoredDetail(rec.detailText);
        if (!cleanDetails.isEmpty()) {
            box.addView(spaceV(10));
            TextView detLbl = new TextView(this);
            detLbl.setText(t("Card Details"));
            detLbl.setTextSize(12.5f);
            detLbl.setTypeface(Typeface.DEFAULT_BOLD);
            detLbl.setTextColor(CardTheme.textPrimary(lightTheme));
            box.addView(detLbl);
            box.addView(spaceV(6));

            TextView detTv = new TextView(this);
            detTv.setText(cleanDetails);
            detTv.setTextSize(14f);
            detTv.setLineSpacing(dp(4), 1f);
            detTv.setTextColor(CardTheme.textPrimary(lightTheme));
            detTv.setBackground(CardTheme.mutedPill(this, 12, lightTheme));
            detTv.setPadding(dp(12), dp(10), dp(12), dp(10));
            detTv.setTextIsSelectable(true);
            box.addView(detTv);
        }

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(12));

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        btns.addView(compactActionBtn(R.drawable.ic_text, t("Edit"), true, v -> {
            dlg.dismiss();
            showEditCardDialog(rec, true);
        }), new LinearLayout.LayoutParams(0, dp(46), 1.2f));
        btns.addView(spaceH(8));
        btns.addView(compactActionBtn(R.drawable.ic_close, t("Delete"), false, v -> {
            CardWalletStore.deleteById(this, rec.id);
            dlg.dismiss();
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(46), 1f));
        btns.addView(spaceH(8));
        btns.addView(compactActionBtn(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 0.9f));
        outer.addView(btns);

        dlg.setContentView(outer);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(dp(400), getResources().getDisplayMetrics().widthPixels - dp(24));
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.88f);
            dlg.getWindow().setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(maxH - dp(80), dp(620))));
        }
        dlg.show();
    }

    private void showEditCardDialog(CardRecord rec, boolean isUpdate) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText(t("Edit Card Details"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(8));

        Bitmap thumb = decodeSampledBitmap(rec.imagePath, 720, 480);
        if (thumb != null) {
            ImageView pv = new ImageView(this);
            pv.setImageBitmap(thumb);
            pv.setAdjustViewBounds(true);
            pv.setMaxHeight(dp(130));
            pv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            pv.setBackground(CardTheme.mutedPill(this, 12, lightTheme));
            pv.setPadding(dp(4), dp(4), dp(4), dp(4));
            pv.setOnClickListener(v -> showFullPhotoDialog(rec.imagePath));
            box.addView(pv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            box.addView(spaceV(8));
        }

        final String[] selTag = { rec.tagKey != null && !rec.tagKey.isEmpty() ? rec.tagKey : "Client" };
        HorizontalScrollView tScroll = new HorizontalScrollView(this);
        tScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tRow = new LinearLayout(this);
        tRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] tBtns = new TextView[TAGS.length];
        Runnable refTags = () -> {
            for (int i = 0; i < TAGS.length; i++) {
                boolean act = TAGS[i].equals(selTag[0]);
                tBtns[i].setBackground(act ? CardTheme.solidPill(this, 10, CardTheme.tagColor(TAGS[i]))
                        : CardTheme.mutedPill(this, 10, lightTheme));
                tBtns[i].setTextColor(act ? Color.WHITE : CardTheme.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < TAGS.length; i++) {
            final String tg = TAGS[i];
            TextView tb = chipToggle(t(tg), tg.equals(selTag[0]), v -> { selTag[0] = tg; refTags.run(); });
            tb.setTextSize(12f);
            tb.setPadding(dp(12), dp(6), dp(12), dp(6));
            tBtns[i] = tb;
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            if (i > 0) tlp.leftMargin = dp(6);
            tRow.addView(tb, tlp);
        }
        refTags.run();
        tScroll.addView(tRow);
        box.addView(tScroll);
        box.addView(spaceV(8));

        EditText nameEt = inputField(t("Full Name"), rec.fullName);
        EditText roleEt = inputField(t("Job Title"), rec.jobTitle);
        EditText compEt = inputField(t("Company"), rec.company);
        EditText phoneEt = inputField(t("Phone"), rec.phone);
        phoneEt.setInputType(InputType.TYPE_CLASS_PHONE);
        EditText emailEt = inputField(t("Email"), rec.email);
        emailEt.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText lineEt = inputField(t("LINE ID"), rec.lineId);
        EditText webEt = inputField(t("Website"), rec.website);
        EditText noteEt = inputField(t("Note"), rec.note);
        EditText detEt = inputField(t("Card Details"),
                rec.detailText != null ? BusinessCardParser.sanitizeStoredDetail(rec.detailText) : "");
        detEt.setMinLines(2);
        detEt.setMaxLines(5);
        detEt.setGravity(Gravity.TOP | Gravity.START);

        for (EditText et : new EditText[]{ nameEt, roleEt, compEt, phoneEt, emailEt, lineEt, webEt, noteEt, detEt }) {
            box.addView(et);
            box.addView(spaceV(8));
        }

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        outer.addView(actionButton(R.drawable.ic_save, t(isUpdate ? "Save Changes" : "Save to Wallet"), true, v -> {
            rec.tagKey = selTag[0];
            rec.fullName = nameEt.getText().toString().trim();
            if (rec.fullName.isEmpty()) rec.fullName = "Contact";
            rec.jobTitle = roleEt.getText().toString().trim();
            rec.company = compEt.getText().toString().trim();
            rec.phone = phoneEt.getText().toString().trim();
            rec.email = emailEt.getText().toString().trim();
            rec.lineId = lineEt.getText().toString().trim();
            rec.website = webEt.getText().toString().trim();
            rec.note = noteEt.getText().toString().trim();
            rec.detailText = detEt.getText().toString().trim();
            if (isUpdate) CardWalletStore.update(this, rec);
            else CardWalletStore.add(this, rec);
            dlg.dismiss();
            currentPage = PAGE_WALLET;
            Toast.makeText(this, t("Saved to wallet"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(dp(395), getResources().getDisplayMetrics().widthPixels - dp(24));
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.88f);
            dlg.getWindow().setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(maxH - dp(135), dp(500))));
        }
        dlg.show();
    }

    private void showEditMyCardDialog(CardRecord me) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(t("Edit My Card"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        outer.addView(title);
        outer.addView(spaceV(10));

        LinearLayout photoRow = new LinearLayout(this);
        photoRow.setOrientation(LinearLayout.HORIZONTAL);
        boolean hasMyPhoto = !TextUtils.isEmpty(me.imagePath) && new File(me.imagePath).exists();
        photoRow.addView(compactActionBtn(R.drawable.ic_photo,
                hasMyPhoto ? t("Change Photo") : t("Add Photo / Logo"), false, v -> {
                    dlg.dismiss();
                    openMyCardPhotoPicker();
                }), new LinearLayout.LayoutParams(0, dp(42), 1f));
        if (hasMyPhoto) {
            photoRow.addView(spaceH(8));
            photoRow.addView(compactActionBtn(R.drawable.ic_close, t("Remove Photo"), false, v -> {
                me.imagePath = "";
                CardWalletStore.saveMyCard(this, me);
                dlg.dismiss();
                Toast.makeText(this, t("Profile photo updated"), Toast.LENGTH_SHORT).show();
                rebuildUi();
            }), new LinearLayout.LayoutParams(0, dp(42), 1f));
        }
        outer.addView(photoRow);
        outer.addView(spaceV(10));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        EditText nameEt = inputField(t("Full Name"), me.fullName);
        EditText roleEt = inputField(t("Job Title"), me.jobTitle);
        EditText compEt = inputField(t("Company"), me.company);
        EditText phoneEt = inputField(t("Phone"), me.phone);
        phoneEt.setInputType(InputType.TYPE_CLASS_PHONE);
        EditText emailEt = inputField(t("Email"), me.email);
        emailEt.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText lineEt = inputField(t("LINE ID"), me.lineId);
        EditText webEt = inputField(t("Website"), me.website);

        for (EditText et : new EditText[]{ nameEt, roleEt, compEt, phoneEt, emailEt, lineEt, webEt }) {
            box.addView(et);
            box.addView(spaceV(8));
        }
        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        outer.addView(actionButton(R.drawable.ic_save, t("Save Changes"), true, v -> {
            me.fullName = nameEt.getText().toString().trim();
            me.jobTitle = roleEt.getText().toString().trim();
            me.company = compEt.getText().toString().trim();
            me.phone = phoneEt.getText().toString().trim();
            me.email = emailEt.getText().toString().trim();
            me.lineId = lineEt.getText().toString().trim();
            me.website = webEt.getText().toString().trim();
            CardWalletStore.saveMyCard(this, me);
            dlg.dismiss();
            Toast.makeText(this, t("My Card updated"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int maxW = Math.min(dp(395), getResources().getDisplayMetrics().widthPixels - dp(24));
            int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.86f);
            dlg.getWindow().setLayout(maxW, ViewGroup.LayoutParams.WRAP_CONTENT);
            sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.min(maxH - dp(155), dp(420))));
        }
        dlg.show();
    }

    private void showFullPhotoDialog(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Bitmap bmp = decodeSampledBitmap(imagePath, 1440, 1440);
        if (bmp == null) {
            Toast.makeText(this, t("No photo attached"), Toast.LENGTH_SHORT).show();
            return;
        }
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0C0B0A"));
        root.setPadding(dp(12), dp(14), dp(12), dp(14));

        final boolean[] zoomed = { false };
        FrameLayout canvas = new FrameLayout(this);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable renderPhoto = () -> {
            canvas.removeAllViews();
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            if (!zoomed[0]) {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                canvas.addView(iv, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                ScrollView vScroll = new ScrollView(this);
                HorizontalScrollView hScroll = new HorizontalScrollView(this);
                int targetW = Math.max(bmp.getWidth(), getResources().getDisplayMetrics().widthPixels * 2);
                int targetH = Math.round((float) targetW * bmp.getHeight() / Math.max(1, bmp.getWidth()));
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                hScroll.addView(iv, new ViewGroup.LayoutParams(targetW, targetH));
                vScroll.addView(hScroll);
                canvas.addView(vScroll, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        };
        renderPhoto.run();
        root.addView(canvas);
        root.addView(spaceV(10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView zoomBtn = chipToggle(t("Zoom 100%"), false, null);
        zoomBtn.setOnClickListener(v -> {
            zoomed[0] = !zoomed[0];
            zoomBtn.setText(zoomed[0] ? t("Fit Screen") : t("Zoom 100%"));
            renderPhoto.run();
        });
        bar.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bar.addView(spaceH(10));
        bar.addView(actionButton(R.drawable.ic_close, t("Close"), true, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(bar);

        dlg.setContentView(root);
        dlg.show();
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(CardTheme.surface(this, 22, lightTheme, false));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Obsidian Dark") : t("Switch to Editorial Linen"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_share, t("Share CRM Excel"), false, v -> {
            dlg.dismiss();
            exportWallet(false, true);
        }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        if (!isPro) {
            sheet.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
                dlg.dismiss();
                if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
                adMobManager.showRewardedAd(this, () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    rebuildUi();
                    Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
                }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
            }));
            sheet.addView(spaceV(8));
        }
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QCard Pro Active (Unlimited)") : tf("Unlock QCard Pro (%s Lifetime)", price),
                !isPro, v -> { dlg.dismiss(); if (!isPro) showProPaywallDialog(); }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(CardTheme.mutedPill(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Card AI Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(CardTheme.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        String statusStr = engineState == EngineState.READY ? t("Thai/EN Business Card AI Ready 100%")
                : (engineState == EngineState.LOADING ? t("Preparing offline Thai/EN card AI...")
                : tf("Failed to load AI model: %s", engineError));
        eb.setText(statusStr + "\n" + t("Contacts and card photos stay 100% on-device. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(CardTheme.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(CardTheme.modalSurface(this, 24, lightTheme));
        box.setElevation(dp(18));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QCard Pro (%s · One-Time)", price));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(CardTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));
        TextView sub = new TextView(this);
        sub.setText(t("Build your private executive network — unlimited offline card scans, CRM Excel & vCard exports."));
        sub.setTextSize(13f);
        sub.setTextColor(CardTheme.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));
        for (String pk : new String[]{
                t("Unlimited daily business card scans (Thai + English)"),
                t("One-tap CRM Excel (.xlsx) & bulk vCard (.vcf) export"),
                t("100% on-device contact & photo vault with zero cloud leaks")
        }) {
            TextView pv = new TextView(this);
            pv.setText("• " + pk);
            pv.setTextSize(13f);
            pv.setTextColor(CardTheme.textPrimary(lightTheme));
            pv.setPadding(0, dp(3), 0, dp(3));
            box.addView(pv);
        }
        box.addView(spaceV(14));
        box.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
            dlg.dismiss();
            if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
            adMobManager.showRewardedAd(this, () -> {
                DailyQuotaManager.grantBonus(this, 2);
                rebuildUi();
                Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
            }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_crown, tf("Unlock Forever (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void dialPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return;
        startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.trim()))));
    }

    private void insertToPhoneContacts(CardRecord c) {
        Intent i = new Intent(ContactsContract.Intents.Insert.ACTION);
        i.setType(ContactsContract.RawContacts.CONTENT_TYPE);
        i.putExtra(ContactsContract.Intents.Insert.NAME, c.fullName);
        if (!TextUtils.isEmpty(c.company)) i.putExtra(ContactsContract.Intents.Insert.COMPANY, c.company);
        if (!TextUtils.isEmpty(c.jobTitle)) i.putExtra(ContactsContract.Intents.Insert.JOB_TITLE, c.jobTitle);
        if (!TextUtils.isEmpty(c.phone)) i.putExtra(ContactsContract.Intents.Insert.PHONE, c.phone);
        if (!TextUtils.isEmpty(c.email)) i.putExtra(ContactsContract.Intents.Insert.EMAIL, c.email);
        if (!TextUtils.isEmpty(c.lineId)) i.putExtra(ContactsContract.Intents.Insert.NOTES, "LINE: " + c.lineId + (!TextUtils.isEmpty(c.note) ? "\n" + c.note : ""));
        startActivity(i);
    }

    private void shareSingleVcf(CardRecord c) {
        executor.execute(() -> {
            try {
                File f = new File(CardShareProvider.getSharedDir(this), "contact_" + System.currentTimeMillis() + ".vcf");
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(VCardQrHelper.toVCardWithPhoto(c).getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                Uri u = CardShareProvider.getUriForFile(f);
                runOnUiThread(() -> {
                    Intent s = new Intent(Intent.ACTION_SEND).setType("text/x-vcard")
                            .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, t("Share .vcf")));
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void shareMyCardImage(CardRecord me) {
        executor.execute(() -> {
            Bitmap bmp = null;
            try {
                bmp = VCardQrHelper.renderShareCardBitmap(me);
                File f = new File(CardShareProvider.getSharedDir(this),
                        "QCard_MyCard_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
                    fos.flush();
                }
                Uri u = CardShareProvider.getUriForFile(f);
                runOnUiThread(() -> {
                    Intent s = new Intent(Intent.ACTION_SEND).setType("image/png")
                            .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, t("Share Card Image")));
                });
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            } finally {
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
            }
        });
    }

    private void exportVcfBundle(boolean shareAfter) {
        List<CardRecord> items = CardWalletStore.list(this);
        if (items.isEmpty()) {
            Toast.makeText(this, t("No cards to export yet"), Toast.LENGTH_SHORT).show();
            return;
        }
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        String name = "QCard_Contacts_" + ts + ".vcf";
        executor.execute(() -> {
            try {
                byte[] bytes = CardWalletStore.toAllVCards(items).getBytes(StandardCharsets.UTF_8);
                if (shareAfter) {
                    File f = new File(CardShareProvider.getSharedDir(this), name);
                    try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(bytes); fos.flush(); }
                    Uri u = CardShareProvider.getUriForFile(f);
                    runOnUiThread(() -> startActivity(Intent.createChooser(
                            new Intent(Intent.ACTION_SEND).setType("text/x-vcard")
                                    .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            t("Share .vcf"))));
                } else {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, "text/x-vcard");
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (u == null) throw new IllegalStateException("Downloads insert failed");
                    try (OutputStream os = getContentResolver().openOutputStream(u)) { os.write(bytes); os.flush(); }
                    runOnUiThread(() -> Toast.makeText(this, tf("Exported vCard to Downloads/%s", name), Toast.LENGTH_LONG).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void exportWallet(boolean asCsv, boolean shareAfter) {
        List<CardRecord> items = CardWalletStore.list(this);
        if (items.isEmpty()) {
            Toast.makeText(this, t("No cards to export yet"), Toast.LENGTH_SHORT).show();
            return;
        }
        TableGrid grid = CardWalletStore.toTableGrid(this, items);
        String ts = new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date());
        String name = "QCard_CRM_" + ts + (asCsv ? ".csv" : ".xlsx");
        String mime = asCsv ? "text/csv" : "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

        executor.execute(() -> {
            try {
                if (shareAfter) {
                    File f = new File(CardShareProvider.getSharedDir(this), name);
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        if (asCsv) fos.write(grid.toCsvUtf8Bom().getBytes(StandardCharsets.UTF_8));
                        else OcrExcelExporter.writeXlsxFromGrid(fos, grid, "QCard_CRM");
                        fos.flush();
                    }
                    Uri u = CardShareProvider.getUriForFile(f);
                    runOnUiThread(() -> startActivity(Intent.createChooser(
                            new Intent(Intent.ACTION_SEND).setType(mime)
                                    .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            t("Share CRM Excel"))));
                } else {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (u == null) throw new IllegalStateException("Downloads insert failed");
                    try (OutputStream os = getContentResolver().openOutputStream(u)) {
                        if (asCsv) os.write(grid.toCsvUtf8Bom().getBytes(StandardCharsets.UTF_8));
                        else OcrExcelExporter.writeXlsxFromGrid(os, grid, "QCard_CRM");
                        os.flush();
                    }
                    runOnUiThread(() -> Toast.makeText(this, tf("Exported Excel to Downloads/%s", name), Toast.LENGTH_LONG).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void openGalleryPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openMyCardPhotoPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_MY_PHOTO);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        File f = new File(CardShareProvider.getSharedDir(this), "card_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = CardShareProvider.getUriForFile(f);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        if (rc == REQ_CAMERA_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCameraCapture();
            else Toast.makeText(this, t("Camera permission is required to scan a business card"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int rc, int resCode, Intent data) {
        if (resCode != RESULT_OK) return;
        if (rc == REQ_PICK_IMAGE && data != null && data.getData() != null) processCardUri(data.getData());
        else if (rc == REQ_CAMERA && pendingCameraUri != null) processCardUri(pendingCameraUri);
        else if (rc == REQ_PICK_MY_PHOTO && data != null && data.getData() != null) saveMyCardPhoto(data.getData());
    }

    private void saveMyCardPhoto(Uri uri) {
        executor.execute(() -> {
            try {
                File tmp = new File(getCacheDir(), "my_card_pick.jpg");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while (is != null && (n = is.read(buf)) > 0) fos.write(buf, 0, n);
                }
                String savedPath = CardWalletStore.saveCardImage(this, tmp, "my_card_avatar");
                if (savedPath.isEmpty()) return;
                CardRecord me = CardWalletStore.getMyCard(this);
                me.imagePath = savedPath;
                CardWalletStore.saveMyCard(this, me);
                runOnUiThread(() -> {
                    Toast.makeText(this, t("Profile photo updated"), Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            } catch (Exception ignored) {
                runOnUiThread(() -> Toast.makeText(this, t("Could not read business card image"), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void processCardUri(Uri uri) {
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, pro)) {
            Toast.makeText(this, t("Daily free limit (5/5) reached — Unlock Pro for unlimited scans"), Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        scanning = true;
        rebuildUi();
        executor.execute(() -> {
            try {
                final String cardId = String.valueOf(System.currentTimeMillis());
                File tmp = new File(getCacheDir(), "scan_card.jpg");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while (is != null && (n = is.read(buf)) > 0) fos.write(buf, 0, n);
                }
                ensureEngineLoaded();
                String rawJsonOrText = nativeHandle != 0L ? QTensorOcrNative.nativeRunTextFile(nativeHandle, tmp.getAbsolutePath()) : "";
                String cleanText = BusinessCardParser.extractCleanOcrText(rawJsonOrText);
                String nlpJson = (nativeHandle != 0L && nlpReady && !cleanText.isEmpty())
                        ? QTensorOcrNative.nativeAnalyzeNlpJson(nativeHandle, cleanText)
                        : "";
                String savedImagePath = CardWalletStore.saveCardImage(this, tmp, cardId);
                CardRecord parsed = BusinessCardParser.parse(cleanText, nlpJson, savedImagePath);
                parsed.id = cardId;
                DailyQuotaManager.consumeOne(this, pro);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    showEditCardDialog(parsed, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    scanning = false;
                    Toast.makeText(this, t("Could not read business card image"), Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            }
        });
    }

    private Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int sample = 1;
            while ((opts.outWidth / sample) > reqW * 2 && (opts.outHeight / sample) > reqH * 2) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, dec);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) return "QC";
        String clean = name.trim();
        String[] parts = clean.split("\\s+");
        if (parts.length >= 2) {
            return (parts[0].substring(0, 1) + parts[1].substring(0, 1)).toUpperCase(Locale.US);
        }
        return clean.substring(0, Math.min(2, clean.length())).toUpperCase(Locale.US);
    }

    private String buildSubtitle(CardRecord c) {
        if (!TextUtils.isEmpty(c.jobTitle) && !TextUtils.isEmpty(c.company)) return c.jobTitle + " · " + c.company;
        if (!TextUtils.isEmpty(c.company)) return c.company;
        if (!TextUtils.isEmpty(c.jobTitle)) return c.jobTitle;
        return c.phone != null ? c.phone : "";
    }

    private View statRow(String label, String val) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setPadding(0, dp(4), 0, dp(4));
        TextView lt = new TextView(this);
        lt.setText(label);
        lt.setTextSize(12.5f);
        lt.setTextColor(CardTheme.textMuted(lightTheme));
        r.addView(lt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        TextView vt = new TextView(this);
        vt.setText(val);
        vt.setTextSize(13f);
        vt.setGravity(Gravity.END);
        vt.setTypeface(Typeface.DEFAULT_BOLD);
        vt.setTextColor(CardTheme.textPrimary(lightTheme));
        r.addView(vt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f));
        return r;
    }

    private EditText inputField(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextSize(13.5f);
        et.setTextColor(CardTheme.textPrimary(lightTheme));
        et.setHintTextColor(CardTheme.textMuted(lightTheme));
        et.setBackground(CardTheme.mutedPill(this, 12, lightTheme));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        return et;
    }

    private TextView chipToggle(String txt, boolean sel, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(13f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setBackground(sel ? CardTheme.solidPill(this, 10, CardTheme.accent(lightTheme))
                : CardTheme.mutedPill(this, 10, lightTheme));
        tv.setTextColor(sel ? Color.WHITE : CardTheme.textPrimary(lightTheme));
        if (click != null) tv.setOnClickListener(click);
        return tv;
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(48));
        btn.setPadding(dp(14), dp(12), dp(14), dp(12));
        btn.setMinimumHeight(dp(48));
        btn.setBackground(primary ? CardTheme.solidPill(this, 22, CardTheme.accent(lightTheme))
                : CardTheme.mutedPill(this, 22, lightTheme));
        CardTheme.applyButtonDepth(btn, primary, lightTheme);
        CardTheme.attachPressScale(btn);
        btn.setClickable(true);
        int fg = primary ? Color.WHITE : CardTheme.textPrimary(lightTheme);
        btn.addView(CardTheme.vectorIcon(this, iconRes, 18, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14f);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View compactActionBtn(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(8), dp(8), dp(8), dp(8));
        btn.setMinimumHeight(dp(44));
        btn.setBackground(primary ? CardTheme.solidPill(this, 18, CardTheme.accent(lightTheme))
                : CardTheme.mutedPill(this, 18, lightTheme));
        CardTheme.applyButtonDepth(btn, primary, lightTheme);
        CardTheme.attachPressScale(btn);
        btn.setClickable(true);
        int fg = primary ? Color.WHITE : CardTheme.textPrimary(lightTheme);
        btn.addView(CardTheme.vectorIcon(this, iconRes, 16, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12f);
        tv.setSingleLine(true);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View spaceV(int h) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(h))); return v; }
    private View spaceH(int w) { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), 1)); return v; }

    @Override public void onProStateChanged(boolean isPro) { rebuildUi(); }
    @Override public void onBillingMessage(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (proManager != null) proManager.destroy();
        if (nativeHandle != 0L) {
            long h = nativeHandle; nativeHandle = 0L;
            executor.execute(() -> QTensorOcrNative.nativeDestroy(h));
        }
        executor.shutdown();
    }
}
