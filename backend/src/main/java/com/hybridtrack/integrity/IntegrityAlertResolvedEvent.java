package com.hybridtrack.integrity;

import java.util.UUID;

/**
 * Published when a manager decides an alert. The attendance feature listens and credits or discards
 * the session. Using an event (instead of integrity calling attendance directly) avoids a circular
 * dependency between the two features.
 */
public record IntegrityAlertResolvedEvent(UUID alertId, UUID sessionId, boolean approved) {
}
