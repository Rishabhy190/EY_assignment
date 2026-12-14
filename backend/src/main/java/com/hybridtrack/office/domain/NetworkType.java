package com.hybridtrack.office.domain;

/** Classification of the network a request came from (by public egress IP). */
public enum NetworkType {
    /** A registered office LAN/Wi-Fi egress range: evidence of physical presence. */
    OFFICE_LAN,
    /** Corporate VPN egress: explicitly NOT evidence of presence (you can VPN in from home). */
    VPN,
    /** Anything else: home broadband, mobile data, public Wi-Fi. */
    OTHER
}
