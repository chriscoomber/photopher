# ADR 0014: Country lookup: Natural Earth boundaries with JTS

- **Status:** Proposed (feature priority: Should)
- **Date:** 2026-12-11

## Context
Grouping by country (REQ-GROUP-08) must work offline from the photo's GPS position, use English
names, and put a position outside every country (for example at sea) under the closest country.
Everything must come in the installer (REQ-NFR-OFF-02).

## Decision
- Bundle **Natural Earth Admin 0 country boundaries** (public domain, allowed by ADR 0003), at
  1:50m scale, converted at build time into a compact resource (well-known-binary geometries with
  ISO codes).
- Look up with **JTS Topology Suite** (EPL-2.0 / EDL-1.0): an STR-tree of country envelopes,
  point-in-polygon tests, and for points in no country the nearest country by distance.
- Store the ISO code per photo; English names come from the app's strings keyed by code, so they
  can be translated (REQ-NFR-USE-10).

## Alternatives considered
- **Hand-written point-in-polygon:** small, but nearest-polygon distance and robust geometry are
  what JTS provides.
- **City-level reverse-geocoding data (GeoNames):** much larger, CC-BY licence (not in ADR 0003's
  list), and more detail than needed.
- **Online lookups:** forbidden (REQ-NFR-OFF-01).

## Consequences
- A few MB in the installer.
- Natural Earth shows de facto boundaries; disputed areas follow its default view.
- The data is listed in the third-party notice for transparency.
