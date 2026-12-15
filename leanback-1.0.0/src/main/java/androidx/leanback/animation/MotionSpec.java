package androidx.leanback.animation;

import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.Interpolator;

/**
 * MOD: one motion curve for the whole app (YouTube TV like). Animations that run together (fade and slide of the
 * player controls, the rail, focus) share this curve and their duration, so they start and land together.
 * A symmetric ease in and out: no overshoot, no spring, no long tail.
 */
public final class MotionSpec {
    public static final Interpolator EASE = new AccelerateDecelerateInterpolator();

    private MotionSpec() {
    }
}
