package web.hook;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.SparseBooleanArray;
import android.util.TypedValue;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.motion.widget.Key;
import androidx.core.view.ViewCompat;
import com.airbnb.lottie.LottieAnimationView;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;
import org.json.JSONObject;
import web.hook.RequestNetwork;

/* loaded from: classes59.dex */
public class MainActivity extends AppCompatActivity {
    private RequestNetwork.RequestListener _qifi_request_listener;
    private LinearLayout linear1;
    private LinearLayout linear2;
    private LinearLayout linear3;
    private LinearLayout linear4;
    private LottieAnimationView lottie1;
    private RequestNetwork qifi;
    private TextView textview1;
    private TextView textview2;
    private TimerTask timer;
    private Timer _timer = new Timer();
    private ObjectAnimator obj = new ObjectAnimator();
    private ObjectAnimator obj1 = new ObjectAnimator();
    private ObjectAnimator obj2 = new ObjectAnimator();
    private ObjectAnimator obj3 = new ObjectAnimator();
    private Intent i = new Intent();

    public interface ShimmerViewBase {
        float getGradientX();

        int getPrimaryColor();

        int getReflectionColor();

        boolean isSetUp();

        boolean isShimmering();

        void setAnimationSetupCallback(ShimmerViewHelper.AnimationSetupCallback animationSetupCallback);

        void setGradientX(float f);

        void setPrimaryColor(int i);

        void setReflectionColor(int i);

        void setShimmering(boolean z);
    }

    public void _onShimmerEnd() {
    }

    public void _shimmer() {
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        setContentView(R.layout.main);
        initialize(bundle);
        initializeLogic();
    }

    private void initialize(Bundle bundle) {
        this.linear1 = (LinearLayout) findViewById(R.id.linear1);
        this.linear3 = (LinearLayout) findViewById(R.id.linear3);
        this.lottie1 = (LottieAnimationView) findViewById(R.id.lottie1);
        this.linear2 = (LinearLayout) findViewById(R.id.linear2);
        this.linear4 = (LinearLayout) findViewById(R.id.linear4);
        this.textview1 = (TextView) findViewById(R.id.textview1);
        this.textview2 = (TextView) findViewById(R.id.textview2);
        this.qifi = new RequestNetwork(this);
        this._qifi_request_listener = new RequestNetwork.RequestListener() { // from class: web.hook.MainActivity.1
            @Override // web.hook.RequestNetwork.RequestListener
            public void onErrorResponse(String str, String str2) {
            }

            @Override // web.hook.RequestNetwork.RequestListener
            public void onResponse(String str, String str2, HashMap<String, Object> map) {
            }
        };
    }

    private void initializeLogic() {
        _NavStatusBarColor("#000000", "#000000");
        GradientDrawable gradientDrawable = new GradientDrawable();
        int i = (int) getApplicationContext().getResources().getDisplayMetrics().density;
        gradientDrawable.setColor(-12434878);
        float f = i * 0;
        float f2 = i * 150;
        gradientDrawable.setCornerRadii(new float[]{f, f, f, f, f2, f2, f, f});
        this.linear3.setBackground(gradientDrawable);
        GradientDrawable gradientDrawable2 = new GradientDrawable();
        int i2 = (int) getApplicationContext().getResources().getDisplayMetrics().density;
        gradientDrawable2.setColor(-12434878);
        float f3 = i2 * 150;
        float f4 = i2 * 0;
        gradientDrawable2.setCornerRadii(new float[]{f3, f3, f4, f4, f4, f4, f4, f4});
        this.linear4.setBackground(gradientDrawable2);
        this.lottie1.setAnimation("7892-android-move.json");
        this.lottie1.setSpeed(1.0f);
        this.lottie1.playAnimation();
        this.obj1.setTarget(this.lottie1);
        this.obj1.setPropertyName("translationY");
        this.obj1.setFloatValues(-800.0f, 0.0f);
        this.obj1.setDuration(1000L);
        this.obj1.start();
        TimerTask timerTask = new TimerTask() { // from class: web.hook.MainActivity.2
            @Override // java.util.TimerTask, java.lang.Runnable
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.MainActivity.2.1
                    @Override // java.lang.Runnable
                    public void run() {
                        MainActivity.this.obj2.setTarget(MainActivity.this.lottie1);
                        MainActivity.this.obj2.setPropertyName("alpha");
                        MainActivity.this.obj2.setFloatValues(1.0f, 0.0f);
                        MainActivity.this.obj2.setDuration(2000L);
                        MainActivity.this.obj2.start();
                    }
                });
            }
        };
        this.timer = timerTask;
        this._timer.schedule(timerTask, 2000L);
        TimerTask timerTask2 = new TimerTask() { // from class: web.hook.MainActivity.3
            @Override // java.util.TimerTask, java.lang.Runnable
            public void run() {
                MainActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.MainActivity.3.1
                    @Override // java.lang.Runnable
                    public void run() {
                        MainActivity.this.obj.setTarget(MainActivity.this.lottie1);
                        MainActivity.this.obj.setPropertyName(Key.ROTATION);
                        MainActivity.this.obj.setFloatValues(360.0f, 0.0f);
                        MainActivity.this.obj.setDuration(2000L);
                        MainActivity.this.obj.start();
                    }
                });
            }
        };
        this.timer = timerTask2;
        this._timer.schedule(timerTask2, 3000L);
        AnonymousClass4 anonymousClass4 = new AnonymousClass4();
        this.timer = anonymousClass4;
        this._timer.schedule(anonymousClass4, 3000L);
        ShimmerTextView shimmerTextView = new ShimmerTextView(this);
        shimmerTextView.setText(" تطبيق سحب ملفات المواقع ");
        shimmerTextView.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        shimmerTextView.setTextSize(40.0f);
        shimmerTextView.setTextColor(ViewCompat.MEASURED_STATE_MASK);
        shimmerTextView.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/amar.ttf"), 0);
        this.linear2.addView(shimmerTextView);
        new Shimmer().start(shimmerTextView);
        this.textview1.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/amar.ttf"), 0);
        this.textview2.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/amar.ttf"), 0);
        new Thread(new Runnable() { // from class: web.hook.MainActivity$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m27lambda$0$webhookMainActivity();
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

    /* renamed from: web.hook.MainActivity$4, reason: invalid class name */
    class AnonymousClass4 extends TimerTask {
        AnonymousClass4() {
        }

        /* renamed from: web.hook.MainActivity$4$1, reason: invalid class name */
        class AnonymousClass1 implements Runnable {
            AnonymousClass1() {
            }

            @Override // java.lang.Runnable
            public void run() {
                MainActivity.this.obj3.setTarget(MainActivity.this.linear2);
                MainActivity.this.obj3.setPropertyName("alpha");
                MainActivity.this.obj3.setFloatValues(1.0f, 0.0f);
                MainActivity.this.obj3.setDuration(2000L);
                MainActivity.this.obj3.start();
                if (SketchwareUtil.isConnected(MainActivity.this.getApplicationContext())) {
                    MainActivity.this.timer = new TimerTask() { // from class: web.hook.MainActivity.4.1.1
                        @Override // java.util.TimerTask, java.lang.Runnable
                        public void run() {
                            MainActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.MainActivity.4.1.1.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    MainActivity.this.i.setClass(MainActivity.this.getApplicationContext(), HomeActivity.class);
                                    MainActivity.this.startActivity(MainActivity.this.i);
                                    MainActivity.this.finish();
                                }
                            });
                        }
                    };
                    MainActivity.this._timer.schedule(MainActivity.this.timer, 1500L);
                } else {
                    MainActivity.this.timer = new TimerTask() { // from class: web.hook.MainActivity.4.1.2
                        @Override // java.util.TimerTask, java.lang.Runnable
                        public void run() {
                            MainActivity.this.runOnUiThread(new Runnable() { // from class: web.hook.MainActivity.4.1.2.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    MainActivity.this.i.setClass(MainActivity.this.getApplicationContext(), NoWifiActivity.class);
                                    MainActivity.this.startActivity(MainActivity.this.i);
                                    MainActivity.this.finish();
                                }
                            });
                        }
                    };
                    MainActivity.this._timer.schedule(MainActivity.this.timer, 1500L);
                }
            }
        }

        @Override // java.util.TimerTask, java.lang.Runnable
        public void run() {
            MainActivity.this.runOnUiThread(new AnonymousClass1());
        }
    }

    /* renamed from: lambda$0$web-hook-MainActivity, reason: not valid java name */
    /* synthetic */ void m27lambda$0$webhookMainActivity() throws IOException {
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
                    runOnUiThread(new Runnable() { // from class: web.hook.MainActivity$$ExternalSyntheticLambda0
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m28lambda$1$webhookMainActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$1$web-hook-MainActivity, reason: not valid java name */
    /* synthetic */ void m28lambda$1$webhookMainActivity(JSONObject jSONObject) {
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
        new Thread(new Runnable() { // from class: web.hook.MainActivity$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() throws IOException {
                this.f$0.m29lambda$2$webhookMainActivity();
            }
        }).start();
    }

    /* renamed from: lambda$2$web-hook-MainActivity, reason: not valid java name */
    /* synthetic */ void m29lambda$2$webhookMainActivity() throws IOException {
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
                    runOnUiThread(new Runnable() { // from class: web.hook.MainActivity$$ExternalSyntheticLambda1
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m30lambda$3$webhookMainActivity(jSONObject);
                        }
                    });
                    return;
                }
            }
        } catch (Exception unused) {
        }
    }

    /* renamed from: lambda$3$web-hook-MainActivity, reason: not valid java name */
    /* synthetic */ void m30lambda$3$webhookMainActivity(JSONObject jSONObject) {
        try {
            if (jSONObject.getBoolean("show")) {
                finishAffinity();
                System.exit(0);
            }
        } catch (Exception unused) {
        }
    }

    public static class ShimmerViewHelper {
        private static final int DEFAULT_REFLECTION_COLOR = -1;
        private AnimationSetupCallback callback;
        private float gradientX;
        private boolean isSetUp;
        private boolean isShimmering;
        private LinearGradient linearGradient;
        private Matrix linearGradientMatrix;
        private Paint paint;
        private int primaryColor;
        private int reflectionColor;
        private View view;

        public interface AnimationSetupCallback {
            void onSetupAnimation(View view);
        }

        public ShimmerViewHelper(View view, Paint paint, AttributeSet attributeSet) {
            this.view = view;
            this.paint = paint;
            init(attributeSet);
        }

        public float getGradientX() {
            return this.gradientX;
        }

        public void setGradientX(float f) {
            this.gradientX = f;
            this.view.invalidate();
        }

        public boolean isShimmering() {
            return this.isShimmering;
        }

        public void setShimmering(boolean z) {
            this.isShimmering = z;
        }

        public boolean isSetUp() {
            return this.isSetUp;
        }

        public void setAnimationSetupCallback(AnimationSetupCallback animationSetupCallback) {
            this.callback = animationSetupCallback;
        }

        public int getPrimaryColor() {
            return this.primaryColor;
        }

        public void setPrimaryColor(int i) {
            this.primaryColor = i;
            if (this.isSetUp) {
                resetLinearGradient();
            }
        }

        public int getReflectionColor() {
            return this.reflectionColor;
        }

        public void setReflectionColor(int i) {
            this.reflectionColor = i;
            if (this.isSetUp) {
                resetLinearGradient();
            }
        }

        private void init(AttributeSet attributeSet) {
            this.reflectionColor = -1;
            if (attributeSet != null) {
                this.reflectionColor = -1;
            }
            this.linearGradientMatrix = new Matrix();
        }

        private void resetLinearGradient() {
            float f = -this.view.getWidth();
            int i = this.primaryColor;
            LinearGradient linearGradient = new LinearGradient(f, 0.0f, 0.0f, 0.0f, new int[]{i, this.reflectionColor, i}, new float[]{0.0f, 0.5f, 1.0f}, Shader.TileMode.CLAMP);
            this.linearGradient = linearGradient;
            this.paint.setShader(linearGradient);
        }

        protected void onSizeChanged() {
            resetLinearGradient();
            if (this.isSetUp) {
                return;
            }
            this.isSetUp = true;
            AnimationSetupCallback animationSetupCallback = this.callback;
            if (animationSetupCallback != null) {
                animationSetupCallback.onSetupAnimation(this.view);
            }
        }

        public void onDraw() {
            if (this.isShimmering) {
                if (this.paint.getShader() == null) {
                    this.paint.setShader(this.linearGradient);
                }
                this.linearGradientMatrix.setTranslate(this.gradientX * 2.0f, 10.0f);
                this.linearGradient.setLocalMatrix(this.linearGradientMatrix);
                return;
            }
            this.paint.setShader(null);
        }
    }

    public class ShimmerTextView extends TextView implements ShimmerViewBase {
        private ShimmerViewHelper shimmerViewHelper;

        public ShimmerTextView(Context context) {
            super(context);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), null);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        public ShimmerTextView(Context context, AttributeSet attributeSet) {
            super(context, attributeSet);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), attributeSet);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        public ShimmerTextView(Context context, AttributeSet attributeSet, int i) {
            super(context, attributeSet, i);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), attributeSet);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public float getGradientX() {
            return this.shimmerViewHelper.getGradientX();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setGradientX(float f) {
            this.shimmerViewHelper.setGradientX(f);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public boolean isShimmering() {
            return this.shimmerViewHelper.isShimmering();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setShimmering(boolean z) {
            this.shimmerViewHelper.setShimmering(z);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public boolean isSetUp() {
            return this.shimmerViewHelper.isSetUp();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setAnimationSetupCallback(ShimmerViewHelper.AnimationSetupCallback animationSetupCallback) {
            this.shimmerViewHelper.setAnimationSetupCallback(animationSetupCallback);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public int getPrimaryColor() {
            return this.shimmerViewHelper.getPrimaryColor();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setPrimaryColor(int i) {
            this.shimmerViewHelper.setPrimaryColor(i);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public int getReflectionColor() {
            return this.shimmerViewHelper.getReflectionColor();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setReflectionColor(int i) {
            this.shimmerViewHelper.setReflectionColor(i);
        }

        @Override // android.widget.TextView
        public void setTextColor(int i) {
            super.setTextColor(i);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
            }
        }

        @Override // android.widget.TextView
        public void setTextColor(ColorStateList colorStateList) {
            super.setTextColor(colorStateList);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
            }
        }

        @Override // android.view.View
        protected void onSizeChanged(int i, int i2, int i3, int i4) {
            super.onSizeChanged(i, i2, i3, i4);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.onSizeChanged();
            }
        }

        @Override // android.widget.TextView, android.view.View
        public void onDraw(Canvas canvas) {
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.onDraw();
            }
            super.onDraw(canvas);
        }
    }

    public class ShimmerButton extends Button implements ShimmerViewBase {
        private ShimmerViewHelper shimmerViewHelper;

        public ShimmerButton(Context context) {
            super(context);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), null);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        public ShimmerButton(Context context, AttributeSet attributeSet) {
            super(context, attributeSet);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), attributeSet);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        public ShimmerButton(Context context, AttributeSet attributeSet, int i) {
            super(context, attributeSet, i);
            ShimmerViewHelper shimmerViewHelper = new ShimmerViewHelper(this, getPaint(), attributeSet);
            this.shimmerViewHelper = shimmerViewHelper;
            shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public float getGradientX() {
            return this.shimmerViewHelper.getGradientX();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setGradientX(float f) {
            this.shimmerViewHelper.setGradientX(f);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public boolean isShimmering() {
            return this.shimmerViewHelper.isShimmering();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setShimmering(boolean z) {
            this.shimmerViewHelper.setShimmering(z);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public boolean isSetUp() {
            return this.shimmerViewHelper.isSetUp();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setAnimationSetupCallback(ShimmerViewHelper.AnimationSetupCallback animationSetupCallback) {
            this.shimmerViewHelper.setAnimationSetupCallback(animationSetupCallback);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public int getPrimaryColor() {
            return this.shimmerViewHelper.getPrimaryColor();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setPrimaryColor(int i) {
            this.shimmerViewHelper.setPrimaryColor(i);
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public int getReflectionColor() {
            return this.shimmerViewHelper.getReflectionColor();
        }

        @Override // web.hook.MainActivity.ShimmerViewBase
        public void setReflectionColor(int i) {
            this.shimmerViewHelper.setReflectionColor(i);
        }

        @Override // android.widget.TextView
        public void setTextColor(int i) {
            super.setTextColor(i);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
            }
        }

        @Override // android.widget.TextView
        public void setTextColor(ColorStateList colorStateList) {
            super.setTextColor(colorStateList);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.setPrimaryColor(getCurrentTextColor());
            }
        }

        @Override // android.view.View
        protected void onSizeChanged(int i, int i2, int i3, int i4) {
            super.onSizeChanged(i, i2, i3, i4);
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.onSizeChanged();
            }
        }

        @Override // android.widget.TextView, android.view.View
        public void onDraw(Canvas canvas) {
            ShimmerViewHelper shimmerViewHelper = this.shimmerViewHelper;
            if (shimmerViewHelper != null) {
                shimmerViewHelper.onDraw();
            }
            super.onDraw(canvas);
        }
    }

    public class Shimmer {
        public static final int ANIMATION_DIRECTION_LTR = 0;
        public static final int ANIMATION_DIRECTION_RTL = 1;
        private static final int DEFAULT_DIRECTION = 0;
        private static final long DEFAULT_DURATION = 2000;
        private static final int DEFAULT_REPEAT_COUNT = 0;
        private static final long DEFAULT_START_DELAY = 0;
        private ObjectAnimator animator;
        private Animator.AnimatorListener animatorListener;
        private int repeatCount = 0;
        private long duration = DEFAULT_DURATION;
        private long startDelay = 0;
        private int direction = 0;

        public Shimmer() {
        }

        public int getRepeatCount() {
            return this.repeatCount;
        }

        public Shimmer setRepeatCount(int i) {
            this.repeatCount = i;
            return this;
        }

        public long getDuration() {
            return this.duration;
        }

        public Shimmer setDuration(long j) {
            this.duration = j;
            return this;
        }

        public long getStartDelay() {
            return this.startDelay;
        }

        public Shimmer setStartDelay(long j) {
            this.startDelay = j;
            return this;
        }

        public int getDirection() {
            return this.direction;
        }

        public Shimmer setDirection(int i) {
            if (i != 0 && i != 1) {
                throw new IllegalArgumentException("The animation direction must be either ANIMATION_DIRECTION_LTR or ANIMATION_DIRECTION_RTL");
            }
            this.direction = i;
            return this;
        }

        public Animator.AnimatorListener getAnimatorListener() {
            return this.animatorListener;
        }

        public Shimmer setAnimatorListener(Animator.AnimatorListener animatorListener) {
            this.animatorListener = animatorListener;
            return this;
        }

        public <V extends View & ShimmerViewBase> void start(final V v) {
            if (isAnimating()) {
                return;
            }
            final Runnable runnable = new Runnable() { // from class: web.hook.MainActivity.Shimmer.1
                @Override // java.lang.Runnable
                public void run() {
                    ((ShimmerViewBase) v).setShimmering(true);
                    float width = v.getWidth();
                    float width2 = 0.0f;
                    if (Shimmer.this.direction == 1) {
                        width2 = v.getWidth();
                        width = 0.0f;
                    }
                    Shimmer.this.animator = ObjectAnimator.ofFloat(v, "gradientX", width2, width);
                    Shimmer.this.animator.setRepeatCount(Shimmer.this.repeatCount);
                    Shimmer.this.animator.setDuration(Shimmer.this.duration);
                    Shimmer.this.animator.setStartDelay(Shimmer.this.startDelay);
                    ObjectAnimator objectAnimator = Shimmer.this.animator;
                    final View view = v;
                    objectAnimator.addListener(new Animator.AnimatorListener() { // from class: web.hook.MainActivity.Shimmer.1.1
                        @Override // android.animation.Animator.AnimatorListener
                        public void onAnimationCancel(Animator animator) {
                        }

                        @Override // android.animation.Animator.AnimatorListener
                        public void onAnimationRepeat(Animator animator) {
                        }

                        @Override // android.animation.Animator.AnimatorListener
                        public void onAnimationStart(Animator animator) {
                        }

                        @Override // android.animation.Animator.AnimatorListener
                        public void onAnimationEnd(Animator animator) {
                            ((ShimmerViewBase) view).setShimmering(false);
                            MainActivity.this._onShimmerEnd();
                            if (Build.VERSION.SDK_INT < 16) {
                                view.postInvalidate();
                            } else {
                                view.postInvalidateOnAnimation();
                            }
                            Shimmer.this.animator = null;
                        }
                    });
                    if (Shimmer.this.animatorListener != null) {
                        Shimmer.this.animator.addListener(Shimmer.this.animatorListener);
                    }
                    Shimmer.this.animator.start();
                }
            };
            V v2 = v;
            if (!v2.isSetUp()) {
                v2.setAnimationSetupCallback(new ShimmerViewHelper.AnimationSetupCallback() { // from class: web.hook.MainActivity.Shimmer.2
                    @Override // web.hook.MainActivity.ShimmerViewHelper.AnimationSetupCallback
                    public void onSetupAnimation(View view) {
                        runnable.run();
                    }
                });
            } else {
                runnable.run();
            }
        }

        public void cancel() {
            ObjectAnimator objectAnimator = this.animator;
            if (objectAnimator != null) {
                objectAnimator.cancel();
            }
        }

        public boolean isAnimating() {
            ObjectAnimator objectAnimator = this.animator;
            return objectAnimator != null && objectAnimator.isRunning();
        }
    }

    public void _NavStatusBarColor(String str, String str2) {
        if (Build.VERSION.SDK_INT > 21) {
            Window window = getWindow();
            window.clearFlags(67108864);
            window.addFlags(Integer.MIN_VALUE);
            window.setStatusBarColor(Color.parseColor("#" + str.replace("#", "")));
            window.setNavigationBarColor(Color.parseColor("#" + str2.replace("#", "")));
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
