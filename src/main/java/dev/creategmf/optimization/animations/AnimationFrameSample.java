package dev.creategmf.optimization.animations;

/** Per-render-path visual sample. Never stores or changes mechanism state. */
public final class AnimationFrameSample {
    private long bucket;
    private boolean sampled;
    private float value;

    public float apply(DistantAnimationController.AnimationPolicy policy, long nextBucket, float angle) {
        switch (policy) {
            case FULL -> {
                sampled = false;
                return angle;
            }
            case STATIC -> {
                sampled = false;
                return 0f;
            }
            case REDUCED -> {
                if (!sampled || bucket != nextBucket) {
                    sampled = true;
                    bucket = nextBucket;
                    value = angle;
                }
                return value;
            }
            default -> throw new AssertionError(policy);
        }
    }
}
