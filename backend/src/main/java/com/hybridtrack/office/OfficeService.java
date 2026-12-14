package com.hybridtrack.office;

import com.hybridtrack.common.error.ApiException;
import com.hybridtrack.office.domain.GeoFence;
import com.hybridtrack.office.domain.GeoPoint;
import com.hybridtrack.office.domain.IpRangeMatcher;
import com.hybridtrack.office.domain.NetworkType;
import com.hybridtrack.office.domain.Zone;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Answers "where is this point relative to our offices?" and "which network is this IP on?". */
@Service
@Transactional(readOnly = true)
public class OfficeService {

    /** Result of locating a point: the nearest office, the distance to it and the zone. */
    public record LocationAssessment(Office nearestOffice, int distanceM, Zone zone) {
    }

    /** Result of classifying a client IP; {@code officeId} is set for OFFICE_LAN matches. */
    public record NetworkAssessment(NetworkType type, UUID officeId) {
    }

    private final OfficeRepository offices;
    private final OfficeNetworkRepository networks;
    private final GeofenceProperties geofence;

    public OfficeService(OfficeRepository offices, OfficeNetworkRepository networks, GeofenceProperties geofence) {
        this.offices = offices;
        this.networks = networks;
        this.geofence = geofence;
    }

    public List<Office> allOffices() {
        return offices.findAllByOrderByName();
    }

    public Office getOffice(UUID id) {
        return offices.findById(id).orElseThrow(() -> ApiException.notFound("Office"));
    }

    public List<OfficeNetwork> allNetworks() {
        return networks.findAll();
    }

    public LocationAssessment assessLocation(GeoPoint point) {
        Office nearest = allOffices().stream()
                .min(Comparator.comparingDouble(o -> GeoFence.distanceMeters(point, o.center())))
                .orElseThrow(() -> new IllegalStateException("No offices configured"));
        return assessAgainst(nearest, point);
    }

    public LocationAssessment assessAgainst(Office office, GeoPoint point) {
        double distance = GeoFence.distanceMeters(point, office.center());
        Zone zone = GeoFence.classify(distance, office.getRadiusM(), geofence.exitBufferM());
        return new LocationAssessment(office, (int) Math.round(distance), zone);
    }

    public NetworkAssessment classifyNetwork(String clientIp) {
        NetworkAssessment result = new NetworkAssessment(NetworkType.OTHER, null);
        for (OfficeNetwork network : networks.findAll()) {
            if (IpRangeMatcher.contains(network.getCidr(), clientIp)) {
                if (network.getType() == NetworkType.OFFICE_LAN) {
                    return new NetworkAssessment(NetworkType.OFFICE_LAN, network.getOfficeId());
                }
                result = new NetworkAssessment(network.getType(), null);
            }
        }
        return result;
    }
}
