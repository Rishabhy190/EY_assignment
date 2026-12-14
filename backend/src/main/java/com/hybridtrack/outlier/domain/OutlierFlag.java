package com.hybridtrack.outlier.domain;

/** One reason a member was flagged, with the observed value and the threshold it crossed. */
public record OutlierFlag(String rule, Severity severity, String observed, String threshold, String reason) {
}
