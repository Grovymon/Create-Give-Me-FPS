package dev.creategmf.optimization.animations;

import org.junit.jupiter.api.Test;

import static dev.creategmf.optimization.animations.DistantAnimationController.AnimationPolicy.*;
import static org.junit.jupiter.api.Assertions.*;

class AnimationFrameSampleTest {
    @Test
    void distanceTransitionsSampleFreezeAndResume() {
        var sample = new AnimationFrameSample();
        assertEquals(20f, sample.apply(FULL, 1, 20f));
        assertEquals(35f, sample.apply(REDUCED, 1, 35f));
        assertEquals(35f, sample.apply(REDUCED, 1, 50f));
        assertEquals(55f, sample.apply(REDUCED, 2, 55f));
        assertEquals(0f, sample.apply(STATIC, 2, 65f));
        assertEquals(70f, sample.apply(REDUCED, 2, 70f));
        assertEquals(80f, sample.apply(FULL, 2, 80f));
        assertEquals(90f, sample.apply(FULL, 2, 90f));
    }

    @Test
    void scopeIncludesSharedKineticPartsWithoutMatchingUnlistedMods() {
        for (String id : new String[] {"aeronautics", "simulated", "offroad", "createpropulsion",
                "aerocali", "aeronautics_dyeable_components", "aerowarptics", "cbcaeronauticsmissiles",
                "create_aeronautics_automated_logistics", "aeronautics_utility_objects", "createdeliveryrequired",
                "aeroclaims", "create_aeronautics_toolgun", "create_aeronautics_throwable_rope_connector"}) {
            assertTrue(AirshipAnimationScope.containsNamespace(id), id);
        }
        assertFalse(AirshipAnimationScope.containsNamespace("create"));
        assertFalse(AirshipAnimationScope.containsNamespace("minecraft"));
    }
}
