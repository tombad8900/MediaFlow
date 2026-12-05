package web.hook;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Message;
import android.util.SparseBooleanArray;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.constraintlayout.motion.widget.Key;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import com.google.android.material.appbar.AppBarLayout;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Random;
import org.apache.http.HttpHost;
import org.apache.http.cookie.SM;
import org.apache.http.protocol.HTTP;
import org.json.JSONArray;
import org.json.JSONObject;
import web.hook.RequestNetwork;

/* loaded from: classes59.dex */
public class HomeActivity extends AppCompatActivity {
    private AppBarLayout _app_bar;
    private CoordinatorLayout _coordinator;
    private DrawerLayout _drawer;
    private ImageView _drawer_imageview1;
    private ImageView _drawer_imageview2;
    private ImageView _drawer_imageview3;
    private ImageView _drawer_imageview4;
    private LinearLayout _drawer_linear1;
    private LinearLayout _drawer_linear2;
    private LinearLayout _drawer_linear3;
    private LinearLayout _drawer_linear4;
    private LinearLayout _drawer_linear5;
    private TextView _drawer_textview1;
    private TextView _drawer_textview2;
    private TextView _drawer_textview3;
    private TextView _drawer_textview4;
    private Toolbar _toolbar;
    private RequestNetwork.RequestListener _w_request_listener;
    private Button button1;
    private Button button2;
    private EditText edittext1;
    private LinearLayout linear1;
    private LinearLayout linear2;
    private LinearLayout linear3;
    private LinearLayout linear4;
    private LinearLayout linear6;
    private LinearLayout linear7;
    private TextView textview1;
    private TextView textview3;
    private RequestNetwork w;
    private WebView webview1;
    private Intent t = new Intent();
    private Intent i = new Intent();
    private Intent x = new Intent();
    private Intent y = new Intent();

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.home);
        initialize(bundle);
        initializeLogic();
    }

    private void initialize(Bundle bundle) {
        this._app_bar = (AppBarLayout) findViewById(R.id._app_bar);
        this._coordinator = (CoordinatorLayout) findViewById(R.id._coordinator);
        Toolbar toolbar = (Toolbar) findViewById(R.id._toolbar);
        this._toolbar = toolbar;
        setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        getSupportActionBar().setHomeButtonEnabled(true);
        this._toolbar.setNavigationOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.1
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.onBackPressed();
            }
        });
        this._drawer = (DrawerLayout) findViewById(R.id._drawer);
        ActionBarDrawerToggle actionBarDrawerToggle = new ActionBarDrawerToggle(this, this._drawer, this._toolbar, R.string.app_name, R.string.app_name);
        this._drawer.addDrawerListener(actionBarDrawerToggle);
        actionBarDrawerToggle.syncState();
        LinearLayout linearLayout = (LinearLayout) findViewById(R.id._nav_view);
        this.linear1 = (LinearLayout) findViewById(R.id.linear1);
        this.textview3 = (TextView) findViewById(R.id.textview3);
        this.linear3 = (LinearLayout) findViewById(R.id.linear3);
        this.linear2 = (LinearLayout) findViewById(R.id.linear2);
        this.linear6 = (LinearLayout) findViewById(R.id.linear6);
        this.linear4 = (LinearLayout) findViewById(R.id.linear4);
        this.linear7 = (LinearLayout) findViewById(R.id.linear7);
        this.edittext1 = (EditText) findViewById(R.id.edittext1);
        this.textview1 = (TextView) findViewById(R.id.textview1);
        this.button1 = (Button) findViewById(R.id.button1);
        this.button2 = (Button) findViewById(R.id.button2);
        WebView webView = (WebView) findViewById(R.id.webview1);
        this.webview1 = webView;
        webView.getSettings().setJavaScriptEnabled(true);
        this.webview1.getSettings().setSupportZoom(true);
        this._drawer_linear4 = (LinearLayout) linearLayout.findViewById(R.id.linear4);
        this._drawer_imageview3 = (ImageView) linearLayout.findViewById(R.id.imageview3);
        this._drawer_linear3 = (LinearLayout) linearLayout.findViewById(R.id.linear3);
        this._drawer_linear2 = (LinearLayout) linearLayout.findViewById(R.id.linear2);
        this._drawer_linear1 = (LinearLayout) linearLayout.findViewById(R.id.linear1);
        this._drawer_textview3 = (TextView) linearLayout.findViewById(R.id.textview3);
        this._drawer_imageview2 = (ImageView) linearLayout.findViewById(R.id.imageview2);
        this._drawer_textview2 = (TextView) linearLayout.findViewById(R.id.textview2);
        this._drawer_linear5 = (LinearLayout) linearLayout.findViewById(R.id.linear5);
        this._drawer_imageview4 = (ImageView) linearLayout.findViewById(R.id.imageview4);
        this._drawer_textview4 = (TextView) linearLayout.findViewById(R.id.textview4);
        this._drawer_imageview1 = (ImageView) linearLayout.findViewById(R.id.imageview1);
        this._drawer_textview1 = (TextView) linearLayout.findViewById(R.id.textview1);
        this.w = new RequestNetwork(this);
        this.textview1.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.x.setAction("android.intent.action.VIEW");
                HomeActivity.this.x.setData(Uri.parse("https://t.me/Shadow_Dev_2007"));
                HomeActivity homeActivity = HomeActivity.this;
                homeActivity.startActivity(homeActivity.x);
            }
        });
        this.button1.setOnClickListener(new AnonymousClass3());
        this.button2.setOnClickListener(new AnonymousClass4());
        this.webview1.setWebViewClient(new WebViewClient() { // from class: web.hook.HomeActivity.5
            @Override // android.webkit.WebViewClient
            public void onPageStarted(WebView webView2, String str, Bitmap bitmap) {
                super.onPageStarted(webView2, str, bitmap);
            }

            @Override // android.webkit.WebViewClient
            public void onPageFinished(WebView webView2, String str) {
                super.onPageFinished(webView2, str);
            }
        });
        this._w_request_listener = new RequestNetwork.RequestListener() { // from class: web.hook.HomeActivity.6
            @Override // web.hook.RequestNetwork.RequestListener
            public void onErrorResponse(String str, String str2) {
            }

            @Override // web.hook.RequestNetwork.RequestListener
            public void onResponse(String str, String str2, HashMap<String, Object> map) {
            }
        };
        this._drawer_linear3.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.7
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.t.setAction("android.intent.action.VIEW");
                HomeActivity.this.t.setData(Uri.parse("https://www.youtube.com/@Shadow-Dev-2007"));
                HomeActivity homeActivity = HomeActivity.this;
                homeActivity.startActivity(homeActivity.t);
            }
        });
        this._drawer_linear1.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.8
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.i.setAction("android.intent.action.VIEW");
                HomeActivity.this.i.setData(Uri.parse("https://t.me/Shadow_Dev_2007"));
                HomeActivity homeActivity = HomeActivity.this;
                homeActivity.startActivity(homeActivity.i);
            }
        });
        this._drawer_linear5.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.9
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.this.y.setAction("android.intent.action.VIEW");
                HomeActivity.this.y.setData(Uri.parse("https://youtube.com/@shadow-dev-2007-2"));
                HomeActivity homeActivity = HomeActivity.this;
                homeActivity.startActivity(homeActivity.y);
            }
        });
    }

    /* renamed from: web.hook.HomeActivity$3, reason: invalid class name */
    class AnonymousClass3 implements View.OnClickListener {
        AnonymousClass3() {
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View view) {
            new Thread(new Runnable() { // from class: web.hook.HomeActivity$3$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() throws IOException {
                    this.f$0.m23lambda$0$webhookHomeActivity$3();
                }
            }).start();
        }

        /* renamed from: lambda$0$web-hook-HomeActivity$3, reason: not valid java name */
        /* synthetic */ void m23lambda$0$webhookHomeActivity$3() throws IOException {
            try {
                HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
                httpURLConnection.setRequestMethod("GET");
                httpURLConnection.setConnectTimeout(5000);
                httpURLConnection.setReadTimeout(5000);
                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
                StringBuilder sb = new StringBuilder();
                while (true) {
                    String line = bufferedReader.readLine();
                    if (line != null) {
                        sb.append(line);
                    } else {
                        bufferedReader.close();
                        final JSONObject jSONObject = new JSONObject(sb.toString());
                        HomeActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$3$$ExternalSyntheticLambda0
                            @Override // java.lang.Runnable
                            public final void run() {
                                this.f$0.m24lambda$1$webhookHomeActivity$3(jSONObject);
                            }
                        });
                        return;
                    }
                }
            } catch (Exception unused) {
            }
        }

        /* renamed from: lambda$1$web-hook-HomeActivity$3, reason: not valid java name */
        /* synthetic */ void m24lambda$1$webhookHomeActivity$3(JSONObject jSONObject) {
            try {
                if (jSONObject.getBoolean("show")) {
                    HomeActivity.this.finishAffinity();
                    System.exit(0);
                }
            } catch (Exception unused) {
            }
        }
    }

    /* renamed from: web.hook.HomeActivity$4, reason: invalid class name */
    class AnonymousClass4 implements View.OnClickListener {
        AnonymousClass4() {
        }

        @Override // android.view.View.OnClickListener
        public void onClick(View view) {
            new Thread(new Runnable() { // from class: web.hook.HomeActivity$4$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() throws IOException {
                    this.f$0.m25lambda$0$webhookHomeActivity$4();
                }
            }).start();
        }

        /* renamed from: lambda$0$web-hook-HomeActivity$4, reason: not valid java name */
        /* synthetic */ void m25lambda$0$webhookHomeActivity$4() throws IOException {
            try {
                HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
                httpURLConnection.setRequestMethod("GET");
                httpURLConnection.setConnectTimeout(5000);
                httpURLConnection.setReadTimeout(5000);
                BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
                StringBuilder sb = new StringBuilder();
                while (true) {
                    String line = bufferedReader.readLine();
                    if (line != null) {
                        sb.append(line);
                    } else {
                        bufferedReader.close();
                        final JSONObject jSONObject = new JSONObject(sb.toString());
                        HomeActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$4$$ExternalSyntheticLambda1
                            @Override // java.lang.Runnable
                            public final void run() {
                                this.f$0.m26lambda$1$webhookHomeActivity$4(jSONObject);
                            }
                        });
                        return;
                    }
                }
            } catch (Exception unused) {
            }
        }

        /* renamed from: lambda$1$web-hook-HomeActivity$4, reason: not valid java name */
        /* synthetic */ void m26lambda$1$webhookHomeActivity$4(JSONObject jSONObject) {
            try {
                if (jSONObject.getBoolean("show")) {
                    HomeActivity.this.finishAffinity();
                    System.exit(0);
                }
            } catch (Exception unused) {
            }
        }
    }

    private void initializeLogic() {
        new Thread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m11lambda$0$webhookHomeActivity();
            }
        }).start();
        GradientDrawable gradientDrawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor("#000000"), Color.parseColor("#000000")});
        gradientDrawable.setCornerRadii(new float[]{25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f});
        gradientDrawable.setStroke(4, Color.parseColor("#000000"));
        this.linear2.setElevation(12.0f);
        this.linear2.setBackground(gradientDrawable);
        GradientDrawable gradientDrawable2 = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor("#101820"), Color.parseColor("#101820")});
        gradientDrawable2.setCornerRadii(new float[]{25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f});
        gradientDrawable2.setStroke(4, Color.parseColor("#FFFFFF"));
        this.linear4.setElevation(12.0f);
        this.linear4.setBackground(gradientDrawable2);
        GradientDrawable gradientDrawable3 = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor("#101820"), Color.parseColor("#101820")});
        gradientDrawable3.setCornerRadii(new float[]{15.0f, 15.0f, 15.0f, 15.0f, 15.0f, 15.0f, 15.0f, 15.0f});
        gradientDrawable3.setStroke(4, Color.parseColor("#FFFFFF"));
        this.linear7.setElevation(12.0f);
        this.linear7.setBackground(gradientDrawable3);
        GradientDrawable gradientDrawable4 = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor("#5857FF"), Color.parseColor("#000095")});
        gradientDrawable4.setCornerRadii(new float[]{25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f});
        gradientDrawable4.setStroke(0, Color.parseColor("#000000"));
        this.button1.setElevation(0.0f);
        this.button1.setBackground(gradientDrawable4);
        GradientDrawable gradientDrawable5 = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Color.parseColor("#D50000"), Color.parseColor("#D50000")});
        gradientDrawable5.setCornerRadii(new float[]{25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f, 25.0f});
        gradientDrawable5.setStroke(0, Color.parseColor("#000000"));
        this.button2.setElevation(0.0f);
        this.button2.setBackground(gradientDrawable5);
        this.webview1.getSettings().setJavaScriptEnabled(true);
        this.webview1.getSettings().setDomStorageEnabled(true);
        this.webview1.getSettings().setAllowFileAccess(true);
        this.button2.setVisibility(8);
        this.linear7.setVisibility(8);
        this.webview1.addJavascriptInterface(new AnonymousClass10(), "HTMLOUT");
        this.button1.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                String strTrim = HomeActivity.this.edittext1.getText().toString().trim();
                if (strTrim.isEmpty()) {
                    Toast.makeText(HomeActivity.this.getApplicationContext(), "ادخل رابط أولاً", 0).show();
                    return;
                }
                if (!strTrim.startsWith(HttpHost.DEFAULT_SCHEME_NAME)) {
                    strTrim = "https://" + strTrim;
                }
                HomeActivity.this.webview1.setAlpha(0.6f);
                HomeActivity.this.webview1.animate().alpha(1.0f).setDuration(500L).start();
                HomeActivity.this.linear7.setVisibility(0);
                HomeActivity.this.linear7.setAlpha(0.0f);
                HomeActivity.this.linear7.animate().alpha(1.0f).setDuration(300L).start();
                HomeActivity.this.button2.setVisibility(0);
                HomeActivity.this.button2.setAlpha(0.0f);
                HomeActivity.this.button2.animate().alpha(1.0f).setDuration(700L).start();
                HomeActivity.this.webview1.loadUrl(strTrim);
            }
        });
        this.webview1.setWebViewClient(new WebViewClient() { // from class: web.hook.HomeActivity.12
            @Override // android.webkit.WebViewClient
            public void onPageFinished(WebView webView, String str) {
                super.onPageFinished(webView, str);
                if (HomeActivity.this.button2.getVisibility() != 0) {
                    HomeActivity.this.button2.setAlpha(0.0f);
                    HomeActivity.this.button2.setVisibility(0);
                    HomeActivity.this.button2.animate().alpha(1.0f).setDuration(700L).start();
                }
            }

            @Override // android.webkit.WebViewClient
            public void onPageStarted(WebView webView, String str, Bitmap bitmap) {
                super.onPageStarted(webView, str, bitmap);
                if (HomeActivity.this.button2.getVisibility() != 0) {
                    HomeActivity.this.button2.setAlpha(0.0f);
                    HomeActivity.this.button2.setVisibility(0);
                    HomeActivity.this.button2.animate().alpha(1.0f).setDuration(700L).start();
                }
            }
        });
        this.button2.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.13
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                String url = HomeActivity.this.webview1.getUrl();
                if (url != null && !url.trim().isEmpty()) {
                    HomeActivity.this.linear7.setVisibility(0);
                    HomeActivity.this.linear7.setAlpha(0.0f);
                    HomeActivity.this.linear7.animate().alpha(1.0f).setDuration(300L).start();
                    HomeActivity.this.webview1.evaluateJavascript("(function(){var arr=[];document.querySelectorAll('link[href],script[src],img[src],source[src],video[src],audio[src]').forEach(function(n){ if(n.href) arr.push(n.href); if(n.src) arr.push(n.src); });var styles=Array.from(document.querySelectorAll('style')).map(n=>n.innerText);var html=document.documentElement.outerHTML;var base=location.href;var obj={assets:arr,styles:styles,html:html,base:base};try{window.HTMLOUT.process(JSON.stringify(obj));}catch(e){console.log(e);} })();", null);
                    return;
                }
                Toast.makeText(HomeActivity.this.getApplicationContext(), "افتح الموقع أولاً بزر 1", 0).show();
            }
        });
        if (!getSharedPreferences("prefs", 0).getBoolean("channels_clicked", false)) {
            final Dialog dialog = new Dialog(this);
            dialog.setContentView(R.layout.custom_dialoag);
            dialog.setCancelable(false);
            if (dialog.getWindow() != null) {
                dialog.getWindow().setBackgroundDrawable(new ColorDrawable(0));
                GradientDrawable gradientDrawable6 = new GradientDrawable();
                gradientDrawable6.setShape(0);
                gradientDrawable6.setCornerRadius(35.0f);
                gradientDrawable6.setColor(Color.parseColor("#0B1014"));
                gradientDrawable6.setStroke(4, -1);
                ((LinearLayout) dialog.findViewById(R.id.linear1)).setBackground(gradientDrawable6);
                GradientDrawable gradientDrawable7 = new GradientDrawable();
                gradientDrawable7.setShape(0);
                gradientDrawable7.setCornerRadius(35.0f);
                gradientDrawable7.setColor(Color.parseColor("#2962FF"));
                ((LinearLayout) dialog.findViewById(R.id.linear3)).setBackground(gradientDrawable7);
                GradientDrawable gradientDrawable8 = new GradientDrawable();
                gradientDrawable8.setShape(0);
                gradientDrawable8.setCornerRadius(35.0f);
                gradientDrawable8.setColor(-1);
                ((LinearLayout) dialog.findViewById(R.id.linear4)).setBackground(gradientDrawable8);
                ((LinearLayout) dialog.findViewById(R.id.linear5)).setBackground(gradientDrawable8);
                ((LinearLayout) dialog.findViewById(R.id.linear6)).setBackground(gradientDrawable8);
            }
            try {
                Typeface typefaceCreateFromAsset = Typeface.createFromAsset(getAssets(), "fonts/ggg.ttf");
                TextView textView = (TextView) dialog.findViewById(R.id.textview1);
                TextView textView2 = (TextView) dialog.findViewById(R.id.textview3);
                TextView textView3 = (TextView) dialog.findViewById(R.id.textview4);
                TextView textView4 = (TextView) dialog.findViewById(R.id.textview5);
                TextView textView5 = (TextView) dialog.findViewById(R.id.textview6);
                textView.setTypeface(typefaceCreateFromAsset);
                textView2.setTypeface(typefaceCreateFromAsset);
                textView3.setTypeface(typefaceCreateFromAsset);
                textView4.setTypeface(typefaceCreateFromAsset);
                textView5.setTypeface(typefaceCreateFromAsset);
            } catch (Exception unused) {
            }
            ImageView imageView = (ImageView) dialog.findViewById(R.id.circleimageview1);
            ObjectAnimator objectAnimatorOfFloat = ObjectAnimator.ofFloat(imageView, Key.ROTATION, 0.0f, 360.0f);
            objectAnimatorOfFloat.setDuration(3000L);
            objectAnimatorOfFloat.setRepeatCount(-1);
            objectAnimatorOfFloat.setInterpolator(new LinearInterpolator());
            objectAnimatorOfFloat.start();
            imageView.setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.14
                @Override // android.view.View.OnClickListener
                public void onClick(final View view) {
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(100L).withEndAction(new Runnable() { // from class: web.hook.HomeActivity.14.1
                        @Override // java.lang.Runnable
                        public void run() {
                            view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100L).start();
                        }
                    }).start();
                }
            });
            ((ImageView) dialog.findViewById(R.id.imageview4)).setOnClickListener(new View.OnClickListener() { // from class: web.hook.HomeActivity.15
                @Override // android.view.View.OnClickListener
                public void onClick(final View view) {
                    view.animate().scaleX(0.8f).scaleY(0.8f).setDuration(100L).withEndAction(new Runnable() { // from class: web.hook.HomeActivity.15.1
                        @Override // java.lang.Runnable
                        public void run() {
                            view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100L).start();
                            Toast.makeText(HomeActivity.this, "يجب الاشتراك في القنوات الثلاثة (اشتراك إجباري للإلغاء)", 1).show();
                        }
                    }).start();
                }
            });
            final int[] iArr = new int[1];
            View.OnClickListener onClickListener = new View.OnClickListener() { // from class: web.hook.HomeActivity.16
                @Override // android.view.View.OnClickListener
                public void onClick(final View view) {
                    String str;
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(100L).withEndAction(new Runnable() { // from class: web.hook.HomeActivity.16.1
                        @Override // java.lang.Runnable
                        public void run() {
                            view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(100L).start();
                        }
                    }).start();
                    switch (view.getId()) {
                        case R.id.linear4 /* 2131230983 */:
                            str = "https://youtube.com/@shadow-dev-2007?si=nbktngJBu4pa2CDS";
                            break;
                        case R.id.linear5 /* 2131230984 */:
                            str = "https://t.me/Shadow_Dev_2007";
                            break;
                        case R.id.linear6 /* 2131230985 */:
                            str = "https://whatsapp.com/channel/0029Vb6cg1yJuyAM4wI0SQ0T";
                            break;
                        default:
                            str = "";
                            break;
                    }
                    try {
                        Intent intent = new Intent("android.intent.action.VIEW");
                        intent.setData(Uri.parse(str));
                        HomeActivity.this.startActivity(intent);
                    } catch (Exception unused2) {
                        Toast.makeText(HomeActivity.this, "حدث خطأ أثناء فتح الرابط", 0).show();
                    }
                    int[] iArr2 = iArr;
                    int i = iArr2[0] + 1;
                    iArr2[0] = i;
                    if (i >= 3) {
                        HomeActivity.this.getSharedPreferences("prefs", 0).edit().putBoolean("channels_clicked", true).apply();
                        dialog.dismiss();
                        Toast.makeText(HomeActivity.this, "شكراً على الاشتراك في القنوات!", 1).show();
                    }
                }
            };
            LinearLayout linearLayout = (LinearLayout) dialog.findViewById(R.id.linear4);
            LinearLayout linearLayout2 = (LinearLayout) dialog.findViewById(R.id.linear5);
            LinearLayout linearLayout3 = (LinearLayout) dialog.findViewById(R.id.linear6);
            linearLayout.setOnClickListener(onClickListener);
            linearLayout2.setOnClickListener(onClickListener);
            linearLayout3.setOnClickListener(onClickListener);
            dialog.show();
            dialog.getWindow().setLayout(-2, -2);
            View decorView = dialog.getWindow().getDecorView();
            decorView.setAlpha(0.0f);
            decorView.setScaleX(0.8f);
            decorView.setScaleY(0.8f);
            decorView.animate().alpha(1.0f).scaleX(1.0f).scaleY(1.0f).setDuration(400L).setInterpolator(new DecelerateInterpolator()).start();
        }
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission("android.permission.READ_MEDIA_IMAGES") != 0 || checkSelfPermission("android.permission.READ_MEDIA_VIDEO") != 0 || checkSelfPermission("android.permission.READ_MEDIA_AUDIO") != 0) {
                requestPermissions(new String[]{"android.permission.READ_MEDIA_IMAGES", "android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO"}, 1000);
            }
        } else if (Build.VERSION.SDK_INT >= 23 && (checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") != 0 || checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE") != 0)) {
            requestPermissions(new String[]{"android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE"}, 1000);
        }
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            startActivity(new Intent("android.settings.MANAGE_ALL_FILES_ACCESS_PERMISSION"));
        }
        this.webview1.getSettings().setJavaScriptEnabled(true);
        this.webview1.getSettings().setDomStorageEnabled(true);
        this.webview1.getSettings().setJavaScriptCanOpenWindowsAutomatically(true);
        this.webview1.getSettings().setSupportMultipleWindows(true);
        this.webview1.getSettings().setLoadWithOverviewMode(true);
        this.webview1.getSettings().setUseWideViewPort(true);
        this.webview1.getSettings().setLoadsImagesAutomatically(true);
        this.webview1.getSettings().setAllowFileAccess(true);
        this.webview1.getSettings().setAllowContentAccess(true);
        this.webview1.getSettings().setDatabaseEnabled(true);
        this.webview1.getSettings().setSupportZoom(true);
        this.webview1.getSettings().setBuiltInZoomControls(true);
        this.webview1.getSettings().setDisplayZoomControls(false);
        this.webview1.getSettings().setCacheMode(-1);
        this.webview1.getSettings().setRenderPriority(WebSettings.RenderPriority.HIGH);
        this.webview1.getSettings().setEnableSmoothTransition(true);
        this.webview1.setWebViewClient(new WebViewClient() { // from class: web.hook.HomeActivity.17
            @Override // android.webkit.WebViewClient
            public boolean shouldOverrideUrlLoading(WebView webView, String str) {
                webView.loadUrl(str);
                return true;
            }
        });
        this.webview1.setWebChromeClient(new WebChromeClient() { // from class: web.hook.HomeActivity.18
            @Override // android.webkit.WebChromeClient
            public boolean onCreateWindow(WebView webView, boolean z, boolean z2, Message message) {
                WebView webView2 = new WebView(HomeActivity.this);
                webView2.getSettings().setJavaScriptEnabled(true);
                webView2.setWebChromeClient(this);
                Dialog dialog2 = new Dialog(HomeActivity.this);
                dialog2.setContentView(webView2);
                dialog2.show();
                ((WebView.WebViewTransport) message.obj).setWebView(webView2);
                message.sendToTarget();
                return true;
            }
        });
        this.webview1.setDownloadListener(new DownloadListener() { // from class: web.hook.HomeActivity.19
            @Override // android.webkit.DownloadListener
            public void onDownloadStart(String str, String str2, String str3, String str4, long j) {
                Intent intent = new Intent("android.intent.action.VIEW");
                intent.setData(Uri.parse(str));
                HomeActivity.this.startActivity(intent);
            }
        });
        TextView textView6 = (TextView) findViewById(R.id.textview1);
        this.textview1 = textView6;
        textView6.post(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda4
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m15lambda$2$webhookHomeActivity();
            }
        });
        new Thread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda5
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m17lambda$4$webhookHomeActivity();
            }
        }).start();
        try {
            if (!getPackageName().equals("web.hook")) {
                Toast.makeText(getApplicationContext(), "❌ تم التلاعب بالتطبيق!", 1).show();
                finishAffinity();
                System.exit(0);
            } else {
                Toast.makeText(getApplicationContext(), "✅ التطبيق سليم", 0).show();
            }
        } catch (Exception unused2) {
            Toast.makeText(getApplicationContext(), "⚠️ حدث خطأ أثناء الفحص", 1).show();
            finishAffinity();
            System.exit(0);
        }
    }

    /* renamed from: lambda$0$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m11lambda$0$webhookHomeActivity() throws IOException {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(5000);
            httpURLConnection.setReadTimeout(5000);
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line != null) {
                    sb.append(line);
                } else {
                    bufferedReader.close();
                    final JSONObject jSONObject = new JSONObject(sb.toString());
                    runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda8
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m12lambda$1$webhookHomeActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$1$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m12lambda$1$webhookHomeActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: web.hook.HomeActivity$10, reason: invalid class name */
    class AnonymousClass10 {
        AnonymousClass10() {
        }

        /* renamed from: web.hook.HomeActivity$10$1, reason: invalid class name */
        class AnonymousClass1 implements Runnable {
            private final /* synthetic */ String val$data;

            AnonymousClass1(String str) {
                this.val$data = str;
            }

            /* JADX WARN: Removed duplicated region for block: B:11:0x002b A[Catch: Exception -> 0x0688, TRY_ENTER, TryCatch #1 {Exception -> 0x0688, blocks: (B:3:0x0005, B:12:0x003a, B:29:0x008b, B:32:0x00da, B:39:0x0249, B:44:0x0254, B:52:0x043c, B:55:0x05a5, B:51:0x0431, B:38:0x022d, B:11:0x002b), top: B:64:0x0005 }] */
            /* JADX WARN: Removed duplicated region for block: B:54:0x0598 A[Catch: Exception -> 0x0027, TRY_ENTER, TRY_LEAVE, TryCatch #2 {Exception -> 0x0027, blocks: (B:5:0x001a, B:16:0x0049, B:19:0x0050, B:27:0x0085, B:31:0x00d7, B:35:0x01e7, B:43:0x0251, B:54:0x0598, B:22:0x005f, B:24:0x007d, B:25:0x0081), top: B:66:0x001a, inners: #3 }] */
            @Override // java.lang.Runnable
            /*
                Code decompiled incorrectly, please refer to instructions dump.
            */
            public void run() {
                AnonymousClass1 anonymousClass1;
                File file;
                AlertDialog alertDialogCreate;
                GradientDrawable gradientDrawable;
                GradientDrawable gradientDrawable2;
                try {
                    JSONObject jSONObject = new JSONObject(this.val$data);
                    String strOptString = jSONObject.optString("html", "");
                    String strOptString2 = jSONObject.optString("base", "");
                    if (strOptString2 != null) {
                        try {
                            if (strOptString2.trim().isEmpty()) {
                                strOptString2 = HomeActivity.this.webview1.getUrl();
                            }
                        } catch (Exception e) {
                            e = e;
                            anonymousClass1 = this;
                            Toast.makeText(HomeActivity.this.getApplicationContext(), "❌ خطأ: " + e.getMessage(), 1).show();
                            return;
                        }
                    }
                    String str = strOptString2;
                    LinkedHashSet linkedHashSet = new LinkedHashSet();
                    JSONArray jSONArrayOptJSONArray = jSONObject.optJSONArray("assets");
                    if (jSONArrayOptJSONArray != null) {
                        for (int i = 0; i < jSONArrayOptJSONArray.length(); i++) {
                            String strTrim = jSONArrayOptJSONArray.optString(i, "").trim();
                            if (!strTrim.isEmpty()) {
                                try {
                                    String string = new URL(new URL(str), strTrim).toURI().normalize().toString();
                                    int iIndexOf = string.indexOf(35);
                                    if (iIndexOf >= 0) {
                                        string = string.substring(0, iIndexOf);
                                    }
                                    linkedHashSet.add(string);
                                } catch (Exception unused) {
                                    linkedHashSet.add(strTrim);
                                }
                            }
                        }
                    }
                    int size = linkedHashSet.size();
                    String cookie = CookieManager.getInstance().getCookie(str);
                    String userAgentString = HomeActivity.this.webview1.getSettings().getUserAgentString();
                    String strReplaceAll = new URL(str).getHost().replaceAll("[^a-zA-Z0-9\\.\\-]", "_");
                    File file2 = new File(Environment.getExternalStorageDirectory(), "Web Hook/" + strReplaceAll);
                    if (!file2.exists()) {
                        file2.mkdirs();
                    }
                    ArrayList arrayList = new ArrayList(linkedHashSet);
                    String str2 = "/storage/emulated/0/Web Hook/" + strReplaceAll;
                    AlertDialog.Builder builder = new AlertDialog.Builder(HomeActivity.this, android.R.style.Theme.Translucent.NoTitleBar);
                    FrameLayout frameLayout = new FrameLayout(HomeActivity.this);
                    frameLayout.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
                    frameLayout.setBackgroundColor(Integer.MIN_VALUE);
                    frameLayout.setAlpha(0.0f);
                    LinearLayout linearLayout = new LinearLayout(HomeActivity.this);
                    linearLayout.setOrientation(1);
                    FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 320.0f), -2);
                    layoutParams.gravity = 17;
                    linearLayout.setLayoutParams(layoutParams);
                    linearLayout.setGravity(17);
                    final LinearLayout linearLayout2 = new LinearLayout(HomeActivity.this);
                    linearLayout2.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
                    linearLayout2.setPadding((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 20.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 20.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 20.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 20.0f));
                    linearLayout2.setOrientation(1);
                    linearLayout2.setGravity(17);
                    GradientDrawable gradientDrawable3 = new GradientDrawable();
                    gradientDrawable3.setColor(-1);
                    float f = HomeActivity.this.getResources().getDisplayMetrics().density * 25.0f;
                    gradientDrawable3.setCornerRadius(f);
                    if (Build.VERSION.SDK_INT < 21) {
                        gradientDrawable3.setStroke((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 2.0f), 1627363328);
                        linearLayout2.setBackground(gradientDrawable3);
                    } else {
                        GradientDrawable gradientDrawable4 = new GradientDrawable();
                        gradientDrawable4.setCornerRadius(f);
                        gradientDrawable4.setStroke((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 4.0f), 1627363328);
                        LayerDrawable layerDrawable = new LayerDrawable(new Drawable[]{gradientDrawable4, gradientDrawable3});
                        layerDrawable.setLayerInset(1, 2, 2, 2, 2);
                        linearLayout2.setBackground(layerDrawable);
                    }
                    if (Build.VERSION.SDK_INT >= 21) {
                        linearLayout2.setElevation(24.0f);
                    }
                    TextView textView = new TextView(HomeActivity.this);
                    textView.setPadding(0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), 0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f));
                    textView.setTextSize(2, 16.0f);
                    textView.setTypeface(null, 1);
                    textView.setTextColor(-305664);
                    textView.setGravity(17);
                    textView.setText("تم تفكيك الموقع وتم العثور على " + size + " ملف داخل الموقع");
                    final TextView textView2 = new TextView(HomeActivity.this);
                    textView2.setPadding(0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f), 0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f));
                    textView2.setTextSize(2, 18.0f);
                    textView2.setTypeface(null, 1);
                    textView2.setTextColor(-14565277);
                    textView2.setGravity(17);
                    textView2.setText("يتم الآن سحب ملفات الموقع");
                    TextView textView3 = new TextView(HomeActivity.this);
                    textView3.setPadding(0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f), 0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f));
                    textView3.setTextSize(2, 14.0f);
                    textView3.setTypeface(null, 1);
                    textView3.setTextColor(-6381922);
                    textView3.setGravity(17);
                    textView3.setText("يتم تخزين الملفات داخل المسار هذا\n" + str2);
                    ProgressBar progressBar = new ProgressBar(HomeActivity.this, null, android.R.attr.progressBarStyleHorizontal);
                    progressBar.setIndeterminate(false);
                    progressBar.setMax(Math.max(1, size));
                    LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 10.0f));
                    layoutParams2.setMargins(0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 10.0f), 0, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 10.0f));
                    progressBar.setLayoutParams(layoutParams2);
                    try {
                        gradientDrawable = new GradientDrawable();
                        gradientDrawable.setColor(543581798);
                        gradientDrawable.setCornerRadius(HomeActivity.this.getResources().getDisplayMetrics().density * 5.0f);
                        gradientDrawable2 = new GradientDrawable();
                        gradientDrawable2.setColor(-26624);
                        gradientDrawable2.setCornerRadius(HomeActivity.this.getResources().getDisplayMetrics().density * 5.0f);
                        file = file2;
                    } catch (Exception unused2) {
                        file = file2;
                    }
                    try {
                        progressBar.setProgressDrawable(new LayerDrawable(new Drawable[]{gradientDrawable, new ClipDrawable(gradientDrawable2, GravityCompat.START, 1)}));
                    } catch (Exception unused3) {
                        progressBar.getProgressDrawable().setColorFilter(-26624, PorterDuff.Mode.SRC_IN);
                        ScrollView scrollView = new ScrollView(HomeActivity.this);
                        scrollView.setLayoutParams(new LinearLayout.LayoutParams(-1, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 160.0f)));
                        GradientDrawable gradientDrawable5 = new GradientDrawable();
                        gradientDrawable5.setColor(-657931);
                        gradientDrawable5.setCornerRadius(HomeActivity.this.getResources().getDisplayMetrics().density * 15.0f);
                        scrollView.setBackground(gradientDrawable5);
                        scrollView.setPadding((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f));
                        LinearLayout linearLayout3 = new LinearLayout(HomeActivity.this);
                        linearLayout3.setOrientation(1);
                        linearLayout3.setPadding(0, 0, 0, 0);
                        TextView textView4 = new TextView(HomeActivity.this);
                        textView4.setPadding((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f));
                        textView4.setTextSize(2, 14.0f);
                        textView4.setTypeface(null, 1);
                        textView4.setTextColor(-7600635);
                        textView4.setText("index.html");
                        linearLayout3.addView(textView4);
                        scrollView.addView(linearLayout3);
                        linearLayout2.addView(textView);
                        linearLayout2.addView(textView2);
                        linearLayout2.addView(textView3);
                        linearLayout2.addView(progressBar);
                        linearLayout2.addView(scrollView);
                        linearLayout.addView(linearLayout2);
                        frameLayout.addView(linearLayout);
                        builder.setView(frameLayout);
                        alertDialogCreate = builder.create();
                        alertDialogCreate.setCancelable(true);
                        if (alertDialogCreate.getWindow() != null) {
                        }
                        alertDialogCreate.show();
                        linearLayout2.setAlpha(0.0f);
                        linearLayout2.setScaleX(0.5f);
                        linearLayout2.setScaleY(0.5f);
                        linearLayout2.setRotationX(10.0f);
                        frameLayout.animate().alpha(1.0f).setDuration(800L).setInterpolator(new DecelerateInterpolator()).start();
                        linearLayout2.animate().alpha(1.0f).scaleX(1.0f).scaleY(1.0f).rotationX(0.0f).setDuration(1200L).setInterpolator(new OvershootInterpolator(0.8f)).start();
                        linearLayout2.postDelayed(new Runnable() { // from class: web.hook.HomeActivity.10.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                ViewPropertyAnimator duration = linearLayout2.animate().translationXBy(10.0f).setDuration(100L);
                                final LinearLayout linearLayout4 = linearLayout2;
                                duration.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.1.1
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        ViewPropertyAnimator duration2 = linearLayout4.animate().translationXBy(-20.0f).setDuration(100L);
                                        final LinearLayout linearLayout5 = linearLayout4;
                                        duration2.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.1.1.1
                                            @Override // java.lang.Runnable
                                            public void run() {
                                                linearLayout5.animate().translationXBy(10.0f).setDuration(100L).start();
                                            }
                                        }).start();
                                    }
                                }).start();
                            }
                        }, 1250L);
                        final Handler handler = new Handler();
                        final String[] strArr = {"", ".", "..", "...", "....", " ..", " .", ""};
                        final boolean[] zArr = {true};
                        handler.post(new Runnable() { // from class: web.hook.HomeActivity.10.1.2
                            int i = 0;

                            @Override // java.lang.Runnable
                            public void run() {
                                if (zArr[0]) {
                                    TextView textView5 = textView2;
                                    StringBuilder sb = new StringBuilder("يتم الآن سحب ملفات الموقع ");
                                    String[] strArr2 = strArr;
                                    sb.append(strArr2[this.i % strArr2.length]);
                                    textView5.setText(sb.toString());
                                    this.i++;
                                    handler.postDelayed(this, 350L);
                                }
                            }
                        });
                        Toast.makeText(HomeActivity.this.getApplicationContext(), "📥 جاري التحميل...", 0).show();
                        new Thread(new AnonymousClass3(arrayList, str, file, userAgentString, cookie, strOptString, textView4, scrollView, zArr, frameLayout, linearLayout2, alertDialogCreate, textView, size, progressBar)).start();
                    }
                    ScrollView scrollView2 = new ScrollView(HomeActivity.this);
                    scrollView2.setLayoutParams(new LinearLayout.LayoutParams(-1, (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 160.0f)));
                    GradientDrawable gradientDrawable52 = new GradientDrawable();
                    gradientDrawable52.setColor(-657931);
                    gradientDrawable52.setCornerRadius(HomeActivity.this.getResources().getDisplayMetrics().density * 15.0f);
                    scrollView2.setBackground(gradientDrawable52);
                    scrollView2.setPadding((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f));
                    LinearLayout linearLayout32 = new LinearLayout(HomeActivity.this);
                    linearLayout32.setOrientation(1);
                    linearLayout32.setPadding(0, 0, 0, 0);
                    TextView textView42 = new TextView(HomeActivity.this);
                    textView42.setPadding((int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 8.0f), (int) (HomeActivity.this.getResources().getDisplayMetrics().density * 6.0f));
                    textView42.setTextSize(2, 14.0f);
                    textView42.setTypeface(null, 1);
                    textView42.setTextColor(-7600635);
                    textView42.setText("index.html");
                    linearLayout32.addView(textView42);
                    scrollView2.addView(linearLayout32);
                    linearLayout2.addView(textView);
                    linearLayout2.addView(textView2);
                    linearLayout2.addView(textView3);
                    linearLayout2.addView(progressBar);
                    linearLayout2.addView(scrollView2);
                    linearLayout.addView(linearLayout2);
                    frameLayout.addView(linearLayout);
                    builder.setView(frameLayout);
                    alertDialogCreate = builder.create();
                    alertDialogCreate.setCancelable(true);
                    if (alertDialogCreate.getWindow() != null) {
                        alertDialogCreate.getWindow().setBackgroundDrawable(new ColorDrawable(0));
                    }
                    alertDialogCreate.show();
                    linearLayout2.setAlpha(0.0f);
                    linearLayout2.setScaleX(0.5f);
                    linearLayout2.setScaleY(0.5f);
                    linearLayout2.setRotationX(10.0f);
                    frameLayout.animate().alpha(1.0f).setDuration(800L).setInterpolator(new DecelerateInterpolator()).start();
                    linearLayout2.animate().alpha(1.0f).scaleX(1.0f).scaleY(1.0f).rotationX(0.0f).setDuration(1200L).setInterpolator(new OvershootInterpolator(0.8f)).start();
                    linearLayout2.postDelayed(new Runnable() { // from class: web.hook.HomeActivity.10.1.1
                        @Override // java.lang.Runnable
                        public void run() {
                            ViewPropertyAnimator duration = linearLayout2.animate().translationXBy(10.0f).setDuration(100L);
                            final LinearLayout linearLayout4 = linearLayout2;
                            duration.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.1.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    ViewPropertyAnimator duration2 = linearLayout4.animate().translationXBy(-20.0f).setDuration(100L);
                                    final LinearLayout linearLayout5 = linearLayout4;
                                    duration2.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.1.1.1
                                        @Override // java.lang.Runnable
                                        public void run() {
                                            linearLayout5.animate().translationXBy(10.0f).setDuration(100L).start();
                                        }
                                    }).start();
                                }
                            }).start();
                        }
                    }, 1250L);
                    final Handler handler2 = new Handler();
                    final String[] strArr2 = {"", ".", "..", "...", "....", " ..", " .", ""};
                    final boolean[] zArr2 = {true};
                    handler2.post(new Runnable() { // from class: web.hook.HomeActivity.10.1.2
                        int i = 0;

                        @Override // java.lang.Runnable
                        public void run() {
                            if (zArr2[0]) {
                                TextView textView5 = textView2;
                                StringBuilder sb = new StringBuilder("يتم الآن سحب ملفات الموقع ");
                                String[] strArr22 = strArr2;
                                sb.append(strArr22[this.i % strArr22.length]);
                                textView5.setText(sb.toString());
                                this.i++;
                                handler2.postDelayed(this, 350L);
                            }
                        }
                    });
                    Toast.makeText(HomeActivity.this.getApplicationContext(), "📥 جاري التحميل...", 0).show();
                    new Thread(new AnonymousClass3(arrayList, str, file, userAgentString, cookie, strOptString, textView42, scrollView2, zArr2, frameLayout, linearLayout2, alertDialogCreate, textView, size, progressBar)).start();
                } catch (Exception e2) {
                    e = e2;
                    anonymousClass1 = this;
                }
            }

            /* renamed from: web.hook.HomeActivity$10$1$3, reason: invalid class name */
            class AnonymousClass3 implements Runnable {
                private final /* synthetic */ String val$base;
                private final /* synthetic */ AlertDialog val$dialog;
                private final /* synthetic */ ArrayList val$finalAssets;
                private final /* synthetic */ String val$finalCookie;
                private final /* synthetic */ String val$finalHtml;
                private final /* synthetic */ String val$finalUA;
                private final /* synthetic */ LinearLayout val$linear2;
                private final /* synthetic */ FrameLayout val$overlay;
                private final /* synthetic */ ProgressBar val$progressbar2;
                private final /* synthetic */ File val$rootDir;
                private final /* synthetic */ boolean[] val$runDots;
                private final /* synthetic */ TextView val$textview2;
                private final /* synthetic */ TextView val$textview5;
                private final /* synthetic */ int val$totalFound;
                private final /* synthetic */ ScrollView val$vscroll1;

                AnonymousClass3(ArrayList arrayList, String str, File file, String str2, String str3, String str4, TextView textView, ScrollView scrollView, boolean[] zArr, FrameLayout frameLayout, LinearLayout linearLayout, AlertDialog alertDialog, TextView textView2, int i, ProgressBar progressBar) {
                    this.val$finalAssets = arrayList;
                    this.val$base = str;
                    this.val$rootDir = file;
                    this.val$finalUA = str2;
                    this.val$finalCookie = str3;
                    this.val$finalHtml = str4;
                    this.val$textview5 = textView;
                    this.val$vscroll1 = scrollView;
                    this.val$runDots = zArr;
                    this.val$overlay = frameLayout;
                    this.val$linear2 = linearLayout;
                    this.val$dialog = alertDialog;
                    this.val$textview2 = textView2;
                    this.val$totalFound = i;
                    this.val$progressbar2 = progressBar;
                }

                /* JADX WARN: Removed duplicated region for block: B:60:0x0161 A[Catch: Exception -> 0x021c, TRY_ENTER, TRY_LEAVE, TryCatch #2 {Exception -> 0x021c, blocks: (B:15:0x0090, B:17:0x009b, B:19:0x00ac, B:21:0x00c2, B:24:0x00e2, B:25:0x00ea, B:60:0x0161, B:72:0x018e, B:73:0x0191, B:76:0x0195, B:80:0x019f, B:85:0x01d1, B:86:0x01fa, B:23:0x00cc, B:18:0x00a0), top: B:103:0x0090 }] */
                @Override // java.lang.Runnable
                /*
                    Code decompiled incorrectly, please refer to instructions dump.
                */
                public void run() throws Throwable {
                    HttpURLConnection httpURLConnection;
                    try {
                        HashMap map = new HashMap();
                        Iterator it = this.val$finalAssets.iterator();
                        boolean z = false;
                        int i = 0;
                        while (it.hasNext()) {
                            final String str = (String) it.next();
                            try {
                                URI uri = new URI(str);
                                URL url = uri.isAbsolute() ? uri.toURL() : new URL(new URL(this.val$base), str);
                                String string = url.toString();
                                String path = url.getPath();
                                String strSubstring = path.substring(path.lastIndexOf(47) + 1);
                                if (strSubstring == null || strSubstring.trim().isEmpty()) {
                                    strSubstring = "file_" + Math.abs(string.hashCode());
                                }
                                File file = new File(this.val$rootDir, strSubstring);
                                int i2 = 1;
                                while (file.exists()) {
                                    file = new File(this.val$rootDir, String.valueOf(strSubstring) + "_" + i2);
                                    i2++;
                                }
                                boolean z2 = false;
                                int i3 = 0;
                                while (!z2 && i3 < 2) {
                                    i3++;
                                    HttpURLConnection httpURLConnection2 = null;
                                    try {
                                        try {
                                            httpURLConnection = (HttpURLConnection) url.openConnection();
                                        } catch (Exception unused) {
                                        }
                                        try {
                                            try {
                                                httpURLConnection.setConnectTimeout(20000);
                                                httpURLConnection.setReadTimeout(30000);
                                                String str2 = this.val$finalUA;
                                                if (str2 != null) {
                                                    httpURLConnection.setRequestProperty(HTTP.USER_AGENT, str2);
                                                }
                                                String str3 = this.val$finalCookie;
                                                if (str3 != null) {
                                                    httpURLConnection.setRequestProperty(SM.COOKIE, str3);
                                                }
                                                if (httpURLConnection.getResponseCode() < 400) {
                                                    InputStream inputStream = httpURLConnection.getInputStream();
                                                    FileOutputStream fileOutputStream = new FileOutputStream(file);
                                                    byte[] bArr = new byte[8192];
                                                    while (true) {
                                                        int i4 = inputStream.read(bArr);
                                                        if (i4 == -1) {
                                                            break;
                                                        } else {
                                                            fileOutputStream.write(bArr, 0, i4);
                                                        }
                                                    }
                                                    fileOutputStream.close();
                                                    inputStream.close();
                                                    if (!file.exists() || file.length() <= 0) {
                                                        try {
                                                            file.delete();
                                                        } catch (Exception unused2) {
                                                        }
                                                        z2 = false;
                                                        if (httpURLConnection != null) {
                                                            httpURLConnection.disconnect();
                                                        }
                                                    } else {
                                                        z2 = true;
                                                        if (httpURLConnection != null) {
                                                        }
                                                    }
                                                } else {
                                                    z2 = false;
                                                    if (httpURLConnection != null) {
                                                    }
                                                }
                                            } catch (Throwable th) {
                                                th = th;
                                                httpURLConnection2 = httpURLConnection;
                                                if (httpURLConnection2 != null) {
                                                    httpURLConnection2.disconnect();
                                                }
                                                throw th;
                                            }
                                        } catch (Exception unused3) {
                                            httpURLConnection2 = httpURLConnection;
                                            try {
                                                if (url.getProtocol().equalsIgnoreCase("https")) {
                                                    url = new URL(url.toString().replaceFirst("^https", HttpHost.DEFAULT_SCHEME_NAME));
                                                }
                                            } catch (Exception unused4) {
                                            }
                                            if (httpURLConnection2 != null) {
                                                httpURLConnection2.disconnect();
                                            }
                                            z2 = false;
                                        }
                                    } catch (Throwable th2) {
                                        th = th2;
                                    }
                                }
                                if (!z2) {
                                    final String str4 = String.valueOf(strSubstring) + " (فشل)";
                                    HomeActivity homeActivity = HomeActivity.this;
                                    final TextView textView = this.val$textview5;
                                    final ScrollView scrollView = this.val$vscroll1;
                                    homeActivity.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.2
                                        @Override // java.lang.Runnable
                                        public void run() {
                                            String string2 = textView.getText().toString();
                                            if (string2 == null || string2.isEmpty()) {
                                                string2 = "";
                                            }
                                            if (string2.length() > 0) {
                                                string2 = String.valueOf(string2) + "\n";
                                            }
                                            textView.setText(String.valueOf(string2) + str4);
                                            final ScrollView scrollView2 = scrollView;
                                            scrollView2.post(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.2.1
                                                @Override // java.lang.Runnable
                                                public void run() {
                                                    scrollView2.fullScroll(130);
                                                }
                                            });
                                        }
                                    });
                                } else {
                                    map.put(string, file.getName());
                                    final int i5 = i + 1;
                                    try {
                                        final String name = file.getName();
                                        HomeActivity homeActivity2 = HomeActivity.this;
                                        final TextView textView2 = this.val$textview5;
                                        final ScrollView scrollView2 = this.val$vscroll1;
                                        final TextView textView3 = this.val$textview2;
                                        final int i6 = this.val$totalFound;
                                        final ProgressBar progressBar = this.val$progressbar2;
                                        homeActivity2.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.1
                                            @Override // java.lang.Runnable
                                            public void run() {
                                                String string2 = textView2.getText().toString();
                                                if (string2 == null || string2.isEmpty()) {
                                                    string2 = "";
                                                }
                                                if (string2.length() > 0) {
                                                    string2 = String.valueOf(string2) + "\n";
                                                }
                                                textView2.setText(String.valueOf(string2) + name);
                                                final ScrollView scrollView3 = scrollView2;
                                                scrollView3.post(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.1.1
                                                    @Override // java.lang.Runnable
                                                    public void run() {
                                                        scrollView3.fullScroll(130);
                                                    }
                                                });
                                                textView3.setText("تم تفكيك الموقع وتم العثور على " + i6 + " ملف داخل الموقع (" + i5 + "/" + i6 + ")");
                                                try {
                                                    progressBar.setMax(Math.max(1, i6));
                                                    progressBar.setProgress(i5);
                                                } catch (Exception unused5) {
                                                }
                                            }
                                        });
                                        i = i5;
                                    } catch (Exception unused5) {
                                        i = i5;
                                        if (str.length() > 60) {
                                            str = String.valueOf(str.substring(0, 60)) + "...";
                                        }
                                        HomeActivity homeActivity3 = HomeActivity.this;
                                        final TextView textView4 = this.val$textview5;
                                        final ScrollView scrollView3 = this.val$vscroll1;
                                        homeActivity3.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.3
                                            @Override // java.lang.Runnable
                                            public void run() {
                                                String string2 = textView4.getText().toString();
                                                if (string2 == null || string2.isEmpty()) {
                                                    string2 = "";
                                                }
                                                if (string2.length() > 0) {
                                                    string2 = String.valueOf(string2) + "\n";
                                                }
                                                textView4.setText(String.valueOf(string2) + str + " (خطأ)");
                                                final ScrollView scrollView4 = scrollView3;
                                                scrollView4.post(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.3.1
                                                    @Override // java.lang.Runnable
                                                    public void run() {
                                                        scrollView4.fullScroll(130);
                                                    }
                                                });
                                            }
                                        });
                                        z = false;
                                    }
                                }
                            } catch (Exception unused6) {
                            }
                            z = false;
                        }
                        String strReplace = this.val$finalHtml;
                        for (Map.Entry entry : map.entrySet()) {
                            String str5 = (String) entry.getKey();
                            String str6 = (String) entry.getValue();
                            if (str5 != null && str6 != null) {
                                strReplace = strReplace.replace(str5, str6).replace(str5.replaceAll("^https?:", ""), str6);
                            }
                        }
                        File file2 = new File(this.val$rootDir, "index.html");
                        FileOutputStream fileOutputStream2 = new FileOutputStream(file2, z);
                        fileOutputStream2.write(strReplace.getBytes(HTTP.UTF_8));
                        fileOutputStream2.close();
                        final String absolutePath = file2.getAbsolutePath();
                        HomeActivity homeActivity4 = HomeActivity.this;
                        final boolean[] zArr = this.val$runDots;
                        final FrameLayout frameLayout = this.val$overlay;
                        final LinearLayout linearLayout = this.val$linear2;
                        final AlertDialog alertDialog = this.val$dialog;
                        homeActivity4.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.4
                            @Override // java.lang.Runnable
                            public void run() {
                                zArr[0] = false;
                                frameLayout.animate().alpha(0.0f).setDuration(1000L).setInterpolator(new AccelerateInterpolator()).start();
                                ViewPropertyAnimator interpolator = linearLayout.animate().alpha(0.0f).scaleX(0.8f).scaleY(0.8f).rotationX(15.0f).setDuration(800L).setInterpolator(new AccelerateInterpolator());
                                final AlertDialog alertDialog2 = alertDialog;
                                final String str7 = absolutePath;
                                interpolator.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.4.1
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        try {
                                            alertDialog2.dismiss();
                                        } catch (Exception unused7) {
                                        }
                                        Toast.makeText(HomeActivity.this.getApplicationContext(), "✅ تم التخزين في: " + str7, 1).show();
                                    }
                                }).start();
                            }
                        });
                    } catch (Exception e) {
                        HomeActivity homeActivity5 = HomeActivity.this;
                        final boolean[] zArr2 = this.val$runDots;
                        final FrameLayout frameLayout2 = this.val$overlay;
                        final LinearLayout linearLayout2 = this.val$linear2;
                        final AlertDialog alertDialog2 = this.val$dialog;
                        homeActivity5.runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.5
                            @Override // java.lang.Runnable
                            public void run() {
                                zArr2[0] = false;
                                frameLayout2.animate().alpha(0.0f).setDuration(600L).start();
                                ViewPropertyAnimator duration = linearLayout2.animate().alpha(0.0f).scaleX(0.7f).scaleY(0.7f).setDuration(500L);
                                final AlertDialog alertDialog3 = alertDialog2;
                                final Exception exc = e;
                                duration.withEndAction(new Runnable() { // from class: web.hook.HomeActivity.10.1.3.5.1
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        try {
                                            alertDialog3.dismiss();
                                        } catch (Exception unused7) {
                                        }
                                        Toast.makeText(HomeActivity.this.getApplicationContext(), "❌ خطأ: " + exc.getMessage(), 1).show();
                                    }
                                }).start();
                            }
                        });
                    }
                }
            }
        }

        @JavascriptInterface
        public void process(String str) {
            HomeActivity.this.runOnUiThread(new AnonymousClass1(str));
        }
    }

    /* renamed from: lambda$2$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m15lambda$2$webhookHomeActivity() {
        final float fMeasureText = this.textview1.getPaint().measureText(this.textview1.getText().toString());
        ValueAnimator valueAnimatorOfFloat = ValueAnimator.ofFloat(0.0f, 3.0f * fMeasureText);
        valueAnimatorOfFloat.setDuration(4000L);
        valueAnimatorOfFloat.setRepeatCount(-1);
        valueAnimatorOfFloat.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda1
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                this.f$0.m16lambda$3$webhookHomeActivity(fMeasureText, valueAnimator);
            }
        });
        valueAnimatorOfFloat.start();
    }

    /* renamed from: lambda$3$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m16lambda$3$webhookHomeActivity(float f, ValueAnimator valueAnimator) {
        float fFloatValue = ((Float) valueAnimator.getAnimatedValue()).floatValue();
        this.textview1.getPaint().setShader(new LinearGradient(fFloatValue, 0.0f, fFloatValue + f, 0.0f, new int[]{-13611010, -12756226, -15064194}, (float[]) null, Shader.TileMode.MIRROR));
        this.textview1.invalidate();
    }

    /* renamed from: lambda$4$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m17lambda$4$webhookHomeActivity() throws IOException {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(5000);
            httpURLConnection.setReadTimeout(5000);
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line != null) {
                    sb.append(line);
                } else {
                    bufferedReader.close();
                    final JSONObject jSONObject = new JSONObject(sb.toString());
                    runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda6
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m18lambda$5$webhookHomeActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$5$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m18lambda$5$webhookHomeActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onStart() {
        super.onStart();
        new Thread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda9
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m19lambda$6$webhookHomeActivity();
            }
        }).start();
        if (SketchwareUtil.isConnected(getApplicationContext())) {
            new Thread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda10
                @Override // java.lang.Runnable
                public final void run() throws IOException {
                    this.f$0.m21lambda$8$webhookHomeActivity();
                }
            }).start();
        } else {
            this.x.setClass(getApplicationContext(), NoWifiActivity.class);
            startActivity(this.x);
            finish();
        }
        new Thread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda11
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m13lambda$10$webhookHomeActivity();
            }
        }).start();
        try {
            if (!getPackageName().equals("web.hook")) {
                Toast.makeText(getApplicationContext(), "❌ تم التلاعب بالتطبيق!", 1).show();
                finishAffinity();
                System.exit(0);
            } else {
                Toast.makeText(getApplicationContext(), "✅ التطبيق سليم", 0).show();
            }
        } catch (Exception unused) {
            Toast.makeText(getApplicationContext(), "⚠️ حدث خطأ أثناء الفحص", 1).show();
            finishAffinity();
            System.exit(0);
        }
    }

    /* renamed from: lambda$6$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m19lambda$6$webhookHomeActivity() throws IOException {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(5000);
            httpURLConnection.setReadTimeout(5000);
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line != null) {
                    sb.append(line);
                } else {
                    bufferedReader.close();
                    final JSONObject jSONObject = new JSONObject(sb.toString());
                    runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda2
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m20lambda$7$webhookHomeActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$7$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m20lambda$7$webhookHomeActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$8$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m21lambda$8$webhookHomeActivity() throws IOException {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(5000);
            httpURLConnection.setReadTimeout(5000);
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line != null) {
                    sb.append(line);
                } else {
                    bufferedReader.close();
                    final JSONObject jSONObject = new JSONObject(sb.toString());
                    runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda7
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m22lambda$9$webhookHomeActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$9$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m22lambda$9$webhookHomeActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$10$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m13lambda$10$webhookHomeActivity() throws IOException {
        try {
            HttpURLConnection httpURLConnection = (HttpURLConnection) new URL("https://pastebin.com/raw/iCFmHGhX").openConnection();
            httpURLConnection.setRequestMethod("GET");
            httpURLConnection.setConnectTimeout(5000);
            httpURLConnection.setReadTimeout(5000);
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(httpURLConnection.getInputStream()));
            StringBuilder sb = new StringBuilder();
            while (true) {
                String line = bufferedReader.readLine();
                if (line != null) {
                    sb.append(line);
                } else {
                    bufferedReader.close();
                    final JSONObject jSONObject = new JSONObject(sb.toString());
                    runOnUiThread(new Runnable() { // from class: web.hook.HomeActivity$$ExternalSyntheticLambda0
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m14lambda$11$webhookHomeActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$11$web-hook-HomeActivity, reason: not valid java name */
    /* synthetic */ void m14lambda$11$webhookHomeActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    @Override // androidx.activity.ComponentActivity, android.app.Activity
    public void onBackPressed() {
        if (this._drawer.isDrawerOpen(GravityCompat.START)) {
            this._drawer.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }

    @Deprecated
    public void showMessage(String str) {
        Toast.makeText(getApplicationContext(), str, 0).show();
    }

    @Deprecated
    public int getLocationX(View view) {
        int[] iArr = new int[2];
        view.getLocationInWindow(iArr);
        return iArr[0];
    }

    @Deprecated
    public int getLocationY(View view) {
        int[] iArr = new int[2];
        view.getLocationInWindow(iArr);
        return iArr[1];
    }

    @Deprecated
    public int getRandom(int i, int i2) {
        return new Random().nextInt((i2 - i) + 1) + i;
    }

    @Deprecated
    public ArrayList<Double> getCheckedItemPositionsToArray(ListView listView) {
        ArrayList<Double> arrayList = new ArrayList<>();
        SparseBooleanArray checkedItemPositions = listView.getCheckedItemPositions();
        for (int i = 0; i < checkedItemPositions.size(); i++) {
            if (checkedItemPositions.valueAt(i)) {
                arrayList.add(Double.valueOf(checkedItemPositions.keyAt(i)));
            }
        }
        return arrayList;
    }

    @Deprecated
    public float getDip(int i) {
        return TypedValue.applyDimension(1, i, getResources().getDisplayMetrics());
    }

    @Deprecated
    public int getDisplayWidthPixels() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    @Deprecated
    public int getDisplayHeightPixels() {
        return getResources().getDisplayMetrics().heightPixels;
    }
}
