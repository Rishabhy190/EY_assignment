package com.hybridtrack.integrity;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hybridtrack.integrity")
public record IntegrityProperties(Duration nonceTtl, Duration clockSkewTolerance, double suspiciousAccuracyM,
                                  int staticCoordinateRepeats, double maxTravelSpeedKmh) {
}
