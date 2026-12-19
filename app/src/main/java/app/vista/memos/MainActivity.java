package app.vista.memos;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.InputType;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.MimeTypeMap;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebBackForwardList;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String SERVER = "server";
    private static final int PICK_FILE = 101;

    private SharedPreferences settings;
    private SharedDraft draft;
    private ServerAddress server;
    private FrameLayout content;
    private WebView web;
    private View panel;
    private EditText serverInput;
    private ValueCallback<Uri[]> fileResult;
    private String hideNewScript;
    private String insertScript;
    private String composeScript;
    private String loadingUrl;
    private boolean loading;
    private boolean failed;
    private boolean configuring;
    private boolean resumed;
    private boolean evaluatingHandoff;
    private boolean automaticDraftPaused;
    private boolean waitingForExistingDraft;
    private volatile ShareHandoff shareHandoff;
    private final Handler shareHandler = new Handler(Looper.getMainLooper());
    private final Runnable fillSharedDraft = this::fillSharedDraft;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        settings = getSharedPreferences("memos_settings", MODE_PRIVATE);
        server = ServerAddress.parse(settings.getString(SERVER, ""));
        createLayout();

        if (server == null || state != null && state.getBoolean("configuring")) {
            showServerSettings();
            if (state != null && state.containsKey("address_input")) {
                serverInput.setText(state.getString("address_input"));
            }
        } else {
            String savedPage = state == null ? null : state.getString("page");
            loadPage(server.contains(savedPage) ? savedPage : server.url);
        }
        draft = new SharedDraft(this);
        if (state == null) receiveShare(getIntent());
        setIntent(new Intent(this, MainActivity.class));
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        receiveShare(intent);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        automaticDraftPaused = false;
        scheduleAutomaticDraft(0);
    }

    @Override protected void onPause() {
        resumed = false;
        shareHandler.removeCallbacks(fillSharedDraft);
        if (web != null) CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("configuring", configuring);
        if (trustedPage()) state.putString("page", web.getUrl());
        if (serverInput != null) state.putString("address_input", serverInput.getText().toString());
        super.onSaveInstanceState(state);
    }

    @Override public void onConfigurationChanged(Configuration configuration) {
        super.onConfigurationChanged(configuration);
        content.requestApplyInsets();
    }

    @Override public void onBackPressed() {
        if (configuring && server != null) {
            closeServerSettings();
        } else if (!configuring && !failed && web != null && web.canGoBack()) {
            WebBackForwardList history = web.copyBackForwardList();
            if (server.contains(history.getItemAtIndex(history.getCurrentIndex() - 1).getUrl())) {
                web.goBack();
            } else {
                leavePage();
            }
        } else {
            leavePage();
        }
    }

    private void leavePage() {
        // Keep the live WebView on root Back, including on Android 8–11.
        if (isTaskRoot() && !configuring && !failed && web != null && moveTaskToBack(false)) return;
        super.onBackPressed();
    }

    @Override protected void onDestroy() {
        finishFileChoice(null);
        destroyWebView();
        super.onDestroy();
    }

    private void createLayout() {
        content = new FrameLayout(this);
        content.setBackgroundColor(getColor(R.color.surface));
        setContentView(content);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            content.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets padding = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                view.setPadding(padding.left, padding.top, padding.right, padding.bottom);
                return WindowInsets.CONSUMED;
            });
        }
    }

    private TextView label(String text, int size, int color) {
        TextView line = new TextView(this);
        line.setText(text);
        line.setTextSize(size);
        line.setTextColor(getColor(color));
        return line;
    }

    private LinearLayout showPanel() {
        removePanel();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.surface));
        scroll.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20), dp(24), dp(20), dp(20));
        scroll.addView(column, new ScrollView.LayoutParams(-1, -2));
        content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        panel = scroll;
        if (web != null) web.setVisibility(View.GONE);
        return column;
    }

    private void removePanel() {
        if (panel != null) content.removeView(panel);
        panel = null;
        serverInput = null;
    }

    private void showServerSettings() {
        configuring = true;
        LinearLayout column = showPanel();
        TextView heading = label("连接 Memos", 22, R.color.ink);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        column.addView(heading);
        TextView hint = label("填写平板能访问的 Memos 网页地址。", 14, R.color.muted);
        hint.setPadding(0, dp(8), 0, dp(12));
        column.addView(hint);
        serverInput = new EditText(this);
        serverInput.setSingleLine(true);
        serverInput.setHint("https://memos.example.com");
        serverInput.setContentDescription("服务器地址");
        serverInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        serverInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        serverInput.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        if (server != null) serverInput.setText(server.url);
        serverInput.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            saveServerAddress();
            return true;
        });
        column.addView(serverInput, new LinearLayout.LayoutParams(-1, -2));
        addPanelButton(column, "打开 Memos", this::saveServerAddress);
        if (server != null) addPanelButton(column, "取消", this::closeServerSettings);
        column.setFocusableInTouchMode(true);
        column.requestFocus();
    }

    private void addPanelButton(LinearLayout column, String text, Runnable click) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setOnClickListener(view -> click.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.topMargin = dp(8);
        column.addView(button, params);
    }

    private void saveServerAddress() {
        ServerAddress next = ServerAddress.parse(serverInput.getText().toString());
        if (next == null) {
            serverInput.setError("请输入有效的 HTTP 或 HTTPS 地址");
            return;
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(serverInput.getWindowToken(), 0);
        boolean originChanged = server != null && !server.origin.equals(next.origin);
        server = next;
        settings.edit().putString(SERVER, next.url).apply();
        if (originChanged) destroyWebView();
        loadPage(next.url);
    }

    private void closeServerSettings() {
        configuring = false;
        removePanel();
        if (web == null) loadPage(server.url);
        else if (failed) showError("检查平板能否访问服务器，然后重试。");
        else web.setVisibility(View.VISIBLE);
        scheduleAutomaticDraft(0);
    }

    private void showError(String message) {
        loading = false;
        failed = true;
        if (configuring) return;
        LinearLayout column = showPanel();
        column.addView(label("无法打开 Memos", 22, R.color.ink));
        TextView reason = label(message, 14, R.color.muted);
        reason.setPadding(0, dp(8), 0, dp(8));
        column.addView(reason);
        addPanelButton(column, "重试", () -> loadPage(server.contains(loadingUrl) ? loadingUrl : server.url));
        addPanelButton(column, "服务器地址", this::showServerSettings);
    }

    private void loadPage(String url) {
        configuring = false;
        failed = false;
        loading = true;
        automaticDraftPaused = false;
        loadingUrl = url;
        removePanel();
        if (web == null) createWebView();
        web.setVisibility(View.VISIBLE);
        web.loadUrl(url);
    }

    private void createWebView() {
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.surface));
        WebSettings browser = web.getSettings();
        browser.setJavaScriptEnabled(true);
        browser.setDomStorageEnabled(true);
        browser.setAllowFileAccess(false);
        browser.setAllowContentAccess(false);
        browser.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        browser.setJavaScriptCanOpenWindowsAutomatically(false);
        browser.setUseWideViewPort(true);
        browser.setLoadWithOverviewMode(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false);

        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                ShareHandoff handoff = shareHandoff;
                return handoff == null ? null : handoff.intercept(request);
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (!request.isForMainFrame()) return ServerAddress.httpUri(url) == null;
                if (server.contains(url)) return false;
                if (request.hasGesture()) {
                    openExternally(url);
                } else if (loading) {
                    showError("服务器跳转到了另一个地址。请填写浏览器地址栏中的最终网址。");
                }
                return true;
            }

            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap icon) {
                resetHandoff();
                if (server.contains(url)) {
                    loading = true;
                    failed = false;
                    loadingUrl = url;
                } else {
                    view.stopLoading();
                }
            }

            @Override public void onPageFinished(WebView view, String url) {
                if (server.contains(url) && server.contains(view.getUrl())) {
                    if (hideNewScript == null) hideNewScript = readScript("hide-new.js");
                    if (!hideNewScript.isEmpty()) {
                        view.evaluateJavascript(hideNewScript + "(" + JSONObject.quote(server.origin) + ")", null);
                    }
                    loading = false;
                    scheduleAutomaticDraft(0);
                }
            }

            @Override public void doUpdateVisitedHistory(WebView view, String url, boolean reload) {
                if (server.contains(url)) scheduleAutomaticDraft(0);
            }

            @Override public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError error) {
                if (req.isForMainFrame()) showError("检查平板能否访问服务器，然后重试。");
            }

            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                if (error.getUrl().equals(loadingUrl)) showError("HTTPS 证书校验失败。请检查域名与服务器证书。");
            }

            @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (view == web) {
                    finishFileChoice(null);
                    destroyWebView();
                    showError("网页进程已退出，点重试重新加载。");
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                return chooseFiles(callback, params);
            }
        });
        content.addView(web, 0, new FrameLayout.LayoutParams(-1, -1));
    }

    private void destroyWebView() {
        resetHandoff();
        if (web == null) return;
        content.removeView(web);
        web.destroy();
        web = null;
    }

    private boolean trustedPage() {
        return server != null && web != null && !loading && !failed && server.contains(web.getUrl());
    }

    private void openExternally(String url) {
        Uri target = Uri.parse(url);
        if (ServerAddress.httpUri(url) == null && !"mailto".equals(target.getScheme())
                && !"tel".equals(target.getScheme())) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, target));
        } catch (ActivityNotFoundException | SecurityException exception) {
            toast("没有可打开此链接的 App");
        }
    }

    private void receiveShare(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        boolean selectedText = Intent.ACTION_PROCESS_TEXT.equals(action);
        if (!selectedText && !Intent.ACTION_SEND.equals(action) && !Intent.ACTION_SEND_MULTIPLE.equals(action)) return;
        try {
            CharSequence incoming = intent.getCharSequenceExtra(selectedText ? Intent.EXTRA_PROCESS_TEXT : Intent.EXTRA_TEXT);
            ClipData clip = intent.getClipData();
            if (!selectedText && TextUtils.isEmpty(incoming) && clip != null && clip.getItemCount() > 0) {
                incoming = clip.getItemAt(0).getText();
            }
            boolean accepted = draft.appendText(incoming);
            if (!accepted) toast("分享文字过长，请分段导入");

            List<Uri> sources = selectedText ? new ArrayList<>() : SharedDraft.imageUris(intent);
            if (!sources.isEmpty()) {
                draft.importImages(sources, failures -> {
                    if (isDestroyed()) return;
                    if (failures > 0) toast(failures + " 张图片未能导入");
                    scheduleAutomaticDraft(0);
                });
            }
            if (!sources.isEmpty() || accepted && !TextUtils.isEmpty(incoming)) {
                automaticDraftPaused = false;
                if (waitingForExistingDraft) resetHandoff();
                scheduleAutomaticDraft(0);
            }
        } catch (RuntimeException exception) {
            toast("无法读取这次分享");
        }
    }

    private void scheduleAutomaticDraft(long delay) {
        shareHandler.removeCallbacks(fillSharedDraft);
        if (resumed && !automaticDraftPaused) shareHandler.postDelayed(fillSharedDraft, delay);
    }

    private void fillSharedDraft() {
        if (!resumed || !trustedPage() || configuring || automaticDraftPaused || evaluatingHandoff) return;
        if (draft.importingImages() || fileResult != null) {
            scheduleAutomaticDraft(350);
            return;
        }

        ShareHandoff current = shareHandoff;
        if (current == null) {
            String text = draft.text();
            List<Uri> photos = draft.images();
            if (text.isEmpty() && photos.isEmpty()) return;
            if (composeScript == null) composeScript = readScript("compose-shared-draft.js");
            if (insertScript == null) insertScript = readScript("insert-shared-text.js");
            if (composeScript.isEmpty() || insertScript.isEmpty()) {
                pauseAutomaticDraft("分享内容已暂存，下次打开 App 时重试。");
                return;
            }
            current = new ShareHandoff(this, server, text, photos);
            if (current.text.isEmpty() && current.photos.isEmpty()) {
                pauseAutomaticDraft("图片已暂存，下次打开 App 时重试。");
                return;
            }
            shareHandoff = current;
        }
        evaluateHandoff(current, false);
    }

    private void evaluateHandoff(ShareHandoff handoff, boolean includePayload) {
        String argument = includePayload ? handoff.payload + "," + insertScript : "null,null";
        String script = composeScript + "(" + JSONObject.quote(handoff.origin) + ","
                + JSONObject.quote(handoff.id) + "," + argument + ")";
        evaluatingHandoff = true;
        web.evaluateJavascript(script, result -> {
            if (shareHandoff != handoff) return;
            evaluatingHandoff = false;
            String status = result == null ? "" : result;
            switch (status) {
                case "\"ready\"":
                    if (resumed && trustedPage() && !configuring) evaluateHandoff(handoff, true);
                    break;
                case "\"done\"":
                case "\"text-only\"":
                case "\"images-only\"":
                    completeHandoff(handoff, status);
                    break;
                case "\"opening\"":
                    scheduleAutomaticDraft(160);
                    break;
                case "\"waiting\"":
                    scheduleAutomaticDraft(950);
                    break;
                case "\"existing-draft\"":
                    if (!waitingForExistingDraft) {
                        waitingForExistingDraft = true;
                        toast("分享内容已暂存，会填入下一份空白草稿。");
                    }
                    scheduleAutomaticDraft(950);
                    break;
                default:
                    pauseAutomaticDraft("分享内容已暂存，下次打开 App 时重试。");
            }
        });
    }

    private void completeHandoff(ShareHandoff handoff, String status) {
        boolean full = "\"done\"".equals(status);
        if ((full || "\"text-only\"".equals(status)) && !handoff.text.isEmpty()) {
            draft.removeInsertedText(handoff.text);
        }
        if ((full || "\"images-only\"".equals(status)) && !handoff.photos.isEmpty()) {
            draft.removeInsertedImages(handoff.photos);
        }
        resetHandoff();
        if (full) scheduleAutomaticDraft(0);
        else pauseAutomaticDraft("部分分享内容已填入。剩余内容已暂存。");
    }

    private void pauseAutomaticDraft(String message) {
        resetHandoff();
        automaticDraftPaused = true;
        toast(message);
    }

    private void resetHandoff() {
        shareHandler.removeCallbacks(fillSharedDraft);
        shareHandoff = null;
        evaluatingHandoff = false;
        waitingForExistingDraft = false;
    }

    private String readScript(String asset) {
        try (InputStream input = getAssets().open(asset)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int count; (count = input.read(buffer)) != -1;) output.write(buffer, 0, count);
            return output.toString("UTF-8");
        } catch (IOException exception) {
            return "";
        }
    }

    private boolean chooseFiles(ValueCallback<Uri[]> callback, WebChromeClient.FileChooserParams params) {
        if (!trustedPage() || configuring || fileResult != null) {
            callback.onReceiveValue(null);
            return true;
        }
        fileResult = callback;
        boolean multiple = params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;
        pickDocuments(acceptedTypes(params.getAcceptTypes()), multiple);
        return true;
    }

    private static List<String> acceptedTypes(String[] accept) {
        LinkedHashSet<String> types = new LinkedHashSet<>();
        for (String value : accept) {
            for (String part : value.split(",")) {
                String type = part.trim().toLowerCase(Locale.ROOT);
                if (type.startsWith(".")) type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(type.substring(1));
                if (type != null && type.contains("/")) types.add(type);
            }
        }
        return new ArrayList<>(types);
    }

    private void pickDocuments(List<String> types, boolean multiple) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType(types.size() == 1 ? types.get(0) : "*/*");
        if (types.size() > 1) picker.putExtra(Intent.EXTRA_MIME_TYPES, types.toArray(new String[0]));
        picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
        try {
            startActivityForResult(picker, PICK_FILE);
        } catch (ActivityNotFoundException exception) {
            finishFileChoice(null);
            toast("平板没有可用的文件选择器");
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_FILE) return;
        ArrayList<Uri> items = new ArrayList<>();
        if (resultCode == RESULT_OK && data != null) {
            ClipData clip = data.getClipData();
            if (clip == null) items.add(data.getData());
            else for (int i = 0; i < clip.getItemCount(); i++) items.add(clip.getItemAt(i).getUri());
        }
        items.removeIf(uri -> uri == null || !"content".equals(uri.getScheme()));
        finishFileChoice(items.isEmpty() ? null : items.toArray(new Uri[0]));
    }

    private void finishFileChoice(Uri[] files) {
        ValueCallback<Uri[]> callback = fileResult;
        fileResult = null;
        if (callback != null) callback.onReceiveValue(trustedPage() ? files : null);
        scheduleAutomaticDraft(0);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
