package com.hybridtrack.office.domain;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * CIDR matching for IPv4 and IPv6. Only IP literals are accepted: host names are rejected so that
 * parsing can never trigger a DNS lookup.
 */
public final class IpRangeMatcher {

    private static final Pattern IPV4 = Pattern.compile("^(\\d{1,3})(\\.\\d{1,3}){3}$");
    private static final Pattern IPV6 = Pattern.compile("^[0-9a-fA-F:.]+$");

    private IpRangeMatcher() {
    }

    /** True if {@code ip} lies within {@code cidr} (e.g. "203.0.113.0/26"). False for malformed input. */
    public static boolean contains(String cidr, String ip) {
        try {
            String[] parts = cidr.split("/");
            byte[] network = parseLiteral(parts[0]);
            byte[] address = parseLiteral(ip);
            if (network.length != address.length) {
                return false; // IPv4 vs IPv6
            }
            int prefix = parts.length > 1 ? Integer.parseInt(parts[1]) : network.length * 8;
            if (prefix < 0 || prefix > network.length * 8) {
                return false;
            }
            int fullBytes = prefix / 8;
            for (int i = 0; i < fullBytes; i++) {
                if (network[i] != address[i]) {
                    return false;
                }
            }
            int remainingBits = prefix % 8;
            if (remainingBits == 0) {
                return true;
            }
            int mask = (0xFF << (8 - remainingBits)) & 0xFF;
            return (network[fullBytes] & mask) == (address[fullBytes] & mask);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static byte[] parseLiteral(String ip) {
        if (ip == null) {
            throw new IllegalArgumentException("IP is null");
        }
        String value = ip.trim();
        boolean v4 = IPV4.matcher(value).matches();
        boolean v6 = !v4 && value.contains(":") && IPV6.matcher(value).matches();
        if (!v4 && !v6) {
            throw new IllegalArgumentException("Not an IP literal: " + ip);
        }
        if (v4) {
            for (String octet : value.split("\\.")) {
                if (Integer.parseInt(octet) > 255) {
                    throw new IllegalArgumentException("Invalid IPv4 literal: " + ip);
                }
            }
        }
        try {
            return InetAddress.getByName(value).getAddress(); // literal only: no DNS lookup happens
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Invalid IP literal: " + ip, e);
        }
    }
}
