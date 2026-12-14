package com.hybridtrack.common.config;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Demo mode lets a client choose its own "network" (IP) for the simulator. That must never be possible
 * in production, so the application refuses to start if demo mode is combined with the prod profile.
 */
@Component
public class DemoSafetyGuard {

    public DemoSafetyGuard(Environment environment, DemoProperties demo) {
        if (demo.enabled() && environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("Demo mode must not be enabled with the 'prod' profile");
        }
    }
}
