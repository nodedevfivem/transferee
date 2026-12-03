package com.nodedev.transferee;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Animated intro: the arrows icon spins once, then the circular Transferee
 * logo zooms in with a red glow, then the app opens.
 * A deep link (a scanned QR opened by the phone camera) skips straight to the app.
 */
public class SplashActivity extends Activity {

    private boolean launched = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent in = getIntent();
        if (in != null && Intent.ACTION_VIEW.equals(in.getAction()) && in.getData() != null) {
            openMain(in.getData().toString(), false);
            return;
        }

        setContentView(R.layout.activity_splash);
        View arrows = findViewById(R.id.arrows);
        View logo = findViewById(R.id.logo);
        View glow = findViewById(R.id.glow);
        View byline = findViewById(R.id.byline);

        // 1) arrows spin once
        ObjectAnimator spin = ObjectAnimator.ofFloat(arrows, View.ROTATION, 0f, 360f);
        spin.setDuration(700);
        spin.setInterpolator(new AccelerateDecelerateInterpolator());

        // 2) arrows fade out, logo zooms in with glow
        ObjectAnimator arrowsOut = ObjectAnimator.ofFloat(arrows, View.ALPHA, 1f, 0f);
        arrowsOut.setDuration(250);
        ObjectAnimator logoIn = ObjectAnimator.ofFloat(logo, View.ALPHA, 0f, 1f);
        logoIn.setDuration(350);
        ObjectAnimator logoSx = ObjectAnimator.ofFloat(logo, View.SCALE_X, 0.4f, 1f);
        ObjectAnimator logoSy = ObjectAnimator.ofFloat(logo, View.SCALE_Y, 0.4f, 1f);
        logoSx.setDuration(600);
        logoSy.setDuration(600);
        logoSx.setInterpolator(new OvershootInterpolator(1.6f));
        logoSy.setInterpolator(new OvershootInterpolator(1.6f));
        ObjectAnimator glowIn = ObjectAnimator.ofFloat(glow, View.ALPHA, 0f, 1f, 0.55f);
        glowIn.setDuration(900);
        ObjectAnimator glowSx = ObjectAnimator.ofFloat(glow, View.SCALE_X, 0.5f, 1.1f);
        ObjectAnimator glowSy = ObjectAnimator.ofFloat(glow, View.SCALE_Y, 0.5f, 1.1f);
        glowSx.setDuration(900);
        glowSy.setDuration(900);
        glowSx.setInterpolator(new DecelerateInterpolator());
        glowSy.setInterpolator(new DecelerateInterpolator());
        ObjectAnimator byIn = ObjectAnimator.ofFloat(byline, View.ALPHA, 0f, 1f);
        byIn.setDuration(400);
        byIn.setStartDelay(300);

        AnimatorSet reveal = new AnimatorSet();
        reveal.playTogether(arrowsOut, logoIn, logoSx, logoSy, glowIn, glowSx, glowSy, byIn);

        AnimatorSet all = new AnimatorSet();
        all.playSequentially(spin, reveal);
        all.setStartDelay(150);
        all.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                View root = findViewById(R.id.root);
                root.postDelayed(() -> root.animate().alpha(0f).setDuration(250)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> openMain(null, true)).start(), 450);
            }
        });
        all.start();

        // tap to skip
        findViewById(R.id.root).setOnClickListener(v -> openMain(null, true));
    }

    private void openMain(String url, boolean fade) {
        if (launched) return;
        launched = true;
        Intent i = new Intent(this, MainActivity.class);
        if (url != null) i.putExtra(MainActivity.EXTRA_URL, url);
        startActivity(i);
        if (fade) overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
