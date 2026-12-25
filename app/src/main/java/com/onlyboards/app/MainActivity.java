
package com.onlyboards.app;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.URLUtil;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

public class MainActivity extends Activity {

    private WebView webView;
    private ProgressBar progressBar;

    private static final int STORAGE_PERMISSION_CODE = 100;

    private String pendingUrl;
    private String pendingUserAgent;
    private String pendingContentDisposition;
    private String pendingMimeType;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);

        webView = new WebView(this);

        progressBar = new ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        );

        progressBar.setMax(100);

        root.addView(
            webView,
            new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        );

        root.addView(
            progressBar,
            new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                6
            )
        );

        setContentView(root);

        WebSettings settings = webView.getSettings();

        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);

        webView.setWebViewClient(new WebViewClient() {

            @Override
            public boolean shouldOverrideUrlLoading(
                WebView view,
                WebResourceRequest request
            ) {
                Uri uri = request.getUrl();
                String host = uri.getHost();

                if ("onlyboards.in".equals(host) ||
                    (host != null &&
                     host.endsWith(".onlyboards.in"))) {
                    return false;
                }

                if ("https".equals(uri.getScheme())) {
                    startActivity(
                        new Intent(Intent.ACTION_VIEW, uri)
                    );
                }

                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {

            @Override
            public void onProgressChanged(
                WebView view,
                int newProgress
            ) {
                progressBar.setProgress(newProgress);

                progressBar.setVisibility(
                    newProgress == 100
                        ? View.GONE
                        : View.VISIBLE
                );
            }
        });

        // DOWNLOAD SUPPORT

        webView.setDownloadListener(
            new DownloadListener() {

                @Override
                public void onDownloadStart(
                    String url,
                    String userAgent,
                    String contentDisposition,
                    String mimeType,
                    long contentLength
                ) {

                    startFileDownload(
                        url,
                        userAgent,
                        contentDisposition,
                        mimeType
                    );
                }
            }
        );

        if (savedInstanceState == null) {
            webView.loadUrl(
                "https://www.onlyboards.in/app#/home"
            );
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    private void startFileDownload(
        String url,
        String userAgent,
        String contentDisposition,
        String mimeType
    ) {

        if (url == null || url.startsWith("blob:")) {

            Toast.makeText(
                this,
                "This download type needs additional support.",
                Toast.LENGTH_LONG
            ).show();

            return;
        }

        if (Build.VERSION.SDK_INT < 29 &&
            checkSelfPermission(
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED) {

            pendingUrl = url;
            pendingUserAgent = userAgent;
            pendingContentDisposition = contentDisposition;
            pendingMimeType = mimeType;

            requestPermissions(
                new String[]{
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                },
                STORAGE_PERMISSION_CODE
            );

            return;
        }

        enqueueDownload(
            url,
            userAgent,
            contentDisposition,
            mimeType
        );
    }

    private void enqueueDownload(
        String url,
        String userAgent,
        String contentDisposition,
        String mimeType
    ) {

        try {

            DownloadManager manager =
                (DownloadManager) getSystemService(
                    Context.DOWNLOAD_SERVICE
                );

            DownloadManager.Request request =
                new DownloadManager.Request(
                    Uri.parse(url)
                );

            String fileName = URLUtil.guessFileName(
                url,
                contentDisposition,
                mimeType
            );

            request.setTitle(fileName);

            request.setDescription(
                "Downloading from OnlyBoards"
            );

            if (mimeType != null) {
                request.setMimeType(mimeType);
            }

            request.setNotificationVisibility(
                DownloadManager.Request
                    .VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            );

            request.setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                fileName
            );

            String cookies =
                CookieManager.getInstance().getCookie(url);

            if (cookies != null) {
                request.addRequestHeader(
                    "Cookie",
                    cookies
                );
            }

            if (userAgent != null) {
                request.addRequestHeader(
                    "User-Agent",
                    userAgent
                );
            }

            manager.enqueue(request);

            Toast.makeText(
                this,
                "Download started! Check Downloads.",
                Toast.LENGTH_LONG
            ).show();

        } catch (Exception e) {

            Toast.makeText(
                this,
                "Download failed: " + e.getMessage(),
                Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
        int requestCode,
        String[] permissions,
        int[] grantResults
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        );

        if (requestCode == STORAGE_PERMISSION_CODE) {

            if (grantResults.length > 0 &&
                grantResults[0] ==
                PackageManager.PERMISSION_GRANTED) {

                enqueueDownload(
                    pendingUrl,
                    pendingUserAgent,
                    pendingContentDisposition,
                    pendingMimeType
                );

            } else {

                Toast.makeText(
                    this,
                    "Storage permission denied.",
                    Toast.LENGTH_LONG
                ).show();
            }

            pendingUrl = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {

        webView.saveState(outState);

        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {

        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {

        if (webView != null) {
            webView.destroy();
        }

        super.onDestroy();
    }
}
