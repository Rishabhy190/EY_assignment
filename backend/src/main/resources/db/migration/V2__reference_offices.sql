-- Predefined office geofences and network egress ranges (PRD assumption: "geo-fencing
-- boundaries are predefined for office locations").
-- IP ranges use the RFC 5737 documentation blocks so no real network is referenced.

insert into office (id, name, latitude, longitude, radius_m, timezone, work_start, grace_minutes, capacity, network_required)
values ('0f000000-0000-0000-0000-000000000001', 'Bengaluru - Koramangala', 12.935200, 77.624500, 150, 'Asia/Kolkata', '09:30', 15, 400, true),
       ('0f000000-0000-0000-0000-000000000002', 'Gurugram - Cyber City',   28.494900, 77.088700, 200, 'Asia/Kolkata', '09:30', 15, 300, true),
       -- Mumbai allows mobile-data check-ins (no office Wi-Fi requirement) => MEDIUM trust instead of review
       ('0f000000-0000-0000-0000-000000000003', 'Mumbai - BKC',            19.059600, 72.865600, 150, 'Asia/Kolkata', '10:00', 15, 250, false);

insert into office_network (id, office_id, cidr, type, label)
values ('0e000000-0000-0000-0000-000000000001', '0f000000-0000-0000-0000-000000000001', '203.0.113.0/26',   'OFFICE_LAN', 'Bengaluru office Wi-Fi'),
       ('0e000000-0000-0000-0000-000000000002', '0f000000-0000-0000-0000-000000000002', '203.0.113.64/26',  'OFFICE_LAN', 'Gurugram office Wi-Fi'),
       ('0e000000-0000-0000-0000-000000000003', '0f000000-0000-0000-0000-000000000003', '203.0.113.128/26', 'OFFICE_LAN', 'Mumbai office Wi-Fi'),
       ('0e000000-0000-0000-0000-000000000004', null,                                   '198.51.100.0/24',  'VPN',        'Corporate VPN egress');
