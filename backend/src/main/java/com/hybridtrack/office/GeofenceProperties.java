package com.hybridtrack.office;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "hybridtrack.geofence")
public record GeofenceProperties(int exitBufferM, int maxAccuracyM) {
}
