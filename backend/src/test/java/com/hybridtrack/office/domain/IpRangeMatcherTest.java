package com.hybridtrack.office.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class IpRangeMatcherTest {

    @ParameterizedTest(name = "{1} in {0} -> {2}")
    @CsvSource({
            "203.0.113.0/26,   203.0.113.0,    true",
            "203.0.113.0/26,   203.0.113.63,   true",
            "203.0.113.0/26,   203.0.113.64,   false",
            "203.0.113.64/26,  203.0.113.70,   true",
            "198.51.100.0/24,  198.51.100.255, true",
            "198.51.100.0/24,  198.51.101.1,   false",
            "10.0.0.0/8,       10.200.3.4,     true",
            "0.0.0.0/0,        8.8.8.8,        true",
            "192.0.2.10/32,    192.0.2.10,     true",
            "192.0.2.10/32,    192.0.2.11,     false",
            "2001:db8::/32,    2001:db8::1,    true",
            "2001:db8::/32,    2001:db9::1,    false",
            "203.0.113.0/26,   2001:db8::1,    false"
    })
    void matchesCidrRanges(String cidr, String ip, boolean expected) {
        assertThat(IpRangeMatcher.contains(cidr, ip)).isEqualTo(expected);
    }

    @Test
    void malformedInputNeverMatches() {
        assertThat(IpRangeMatcher.contains("203.0.113.0/26", "not-an-ip")).isFalse();
        assertThat(IpRangeMatcher.contains("203.0.113.0/26", "999.0.113.1")).isFalse();
        assertThat(IpRangeMatcher.contains("203.0.113.0/40", "203.0.113.1")).isFalse();
    }

    @Test
    void refusesHostNamesSoNoDnsLookupCanHappen() {
        assertThatThrownBy(() -> IpRangeMatcher.parseLiteral("example.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
