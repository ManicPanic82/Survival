# Offline map data

## Map renderer

The Android map is rendered by **MapLibre Native 13.8.0** using its OpenGL ES backend for broad Android-device compatibility. The Compose screen hosts the native MapView and forwards Android lifecycle events to it. The renderer reads local raster MBTiles archives directly through MapLibre's `mbtiles://` tile protocol. The map style contains no remote style, glyph, sprite or tile URLs, so displaying an installed map does not require a network connection.

The world overview is drawn first and the selected regional archive above it. GPS position, destination, bearing line, recorded route and return-point overlays are GeoJSON sources owned by the map view; their authoritative data remains in the existing navigation and track stores. Long-pressing the map still creates a waypoint.

The current importer and downloader intentionally remain **raster MBTiles** workflows (PNG/JPEG tiles). MapLibre Native can also read vector MBTiles, but rendering those requires a compatible vector style and source-layer definitions; arbitrary vector archives are not yet presented as supported imports. PMTiles is a possible future package format, but MapLibre Native's PMTiles source support does not provide offline-pack downloads or caching, so it is not substituted for the current local MBTiles workflow.

## Built-in world overview

The app ships with `assets/maps/world-overview.mbtiles` (~26 MiB):

- Real worldwide geography rendered from **Natural Earth 50m** data.
- Zooms **0–7** (country / region scale), including coastlines, country
  borders, major lakes and rivers, a graticule, country labels and major cities.
- Natural Earth is **public domain** (https://www.naturalearthdata.com).
- Regenerate or adjust it with:
  `python scripts/generate_world_basemap.py --data-dir <natural-earth-shapefiles> --output app/src/main/assets/maps/world-overview.mbtiles --max-zoom 7`

It is an overview basemap for orientation and for underlaying imported
regional maps. It is **not** a street-level or topographic navigation map.

## Detailed regional maps

Import any standard **MBTiles** archive through
*Map & Navigation → Set regional map → Import regional map…*. The file is
copied into app-private storage (`filesDir/maps`) after validation; no broad
storage permission is used. The selected regional map is remembered across
restarts (and can be cleared by selecting *World Overview*). When a regional
map is selected it is drawn above the world overview, so areas outside its
coverage still show the world map.

Sources of detailed MBTiles you can import:

- Your own offline tile server or a self-hosted OpenStreetMap rendering.
- **MOBAC** (Mobile Atlas Creator) or similar tools, using a map source whose
  terms allow offline caching. Choose the *MBTiles* output format, your area,
  and zooms 12–16 for walking-scale detail.
- Exported archives from other offline map tools that produce MBTiles.

Respect each tile provider's usage policy and licence. In particular,
`tile.openstreetmap.org` forbids bulk downloading and offline caching; use
self-hosted or explicitly offline-permitted sources instead. OpenStreetMap
data is ODbL and requires attribution; imported archives should carry their
attribution in the MBTiles `metadata` table, which the app displays through MapLibre's attribution control.

## Built-in downloader

*Map & Navigation → Set regional map → Download map…* downloads tiles from a
user-supplied XYZ tile source straight into a standard MBTiles archive:

- Tile URL template, e.g. `https://your-server/{z}/{x}/{y}.png` (`{-y}` for TMS
  rows is also supported). PNG and JPEG raster tiles are supported; mixed
  formats in one archive are rejected.
- Centre latitude/longitude, radius in kilometres, and zoom range.
- Live tile-count estimate, progress bar and cancellation.
- One download is capped at 50,000 tiles.
- The user must confirm that the provider permits offline use, and provide
  attribution that is stored in MBTiles metadata and shown through MapLibre's attribution control.
- The public `tile.openstreetmap.org` host is blocked by the downloader.
- Downloads are all-or-nothing: if any requested tile fails, the temporary
  archive is discarded instead of registering an incomplete map.
- Each tile is capped at 2 MiB. Successful archives are validated, stored in
  app-private storage, and selected as the regional map.

The downloader never contacts a source by itself, and there is no default tile
server: you must run one or use one whose terms permit offline downloads.
HTTPS is required for external tile sources. Cleartext HTTP is allowed only for loopback development servers such as `127.0.0.1` and `localhost`.

For development, `scripts/serve_test_tiles.py` serves synthetic tiles, and
`adb reverse tcp:8765 tcp:8765` exposes it to the app at
`http://127.0.0.1:8765/{z}/{x}/{y}.png`.

## Limits

- GPS and bearing work without a map; the map is context, not a substitute
  for a physical map and compass.
- Straight-line bearing/distance is not a safe route.
- The map catalogue displays declared `bounds`, but the live GPS coverage warning
  also checks whether the archive actually contains a tile for the current
  coordinate at any stored zoom level. This does not guarantee every zoom level
  is populated.
- Imported archives without attribution remain usable, but the map displays an
  attribution warning. Confirm their licence and attribution before use.


## Background GPS route recording

Route recording runs in a location foreground service, not in the map screen's lifecycle. Start or resume recording while the app is visible and keep the ongoing **Survival route recording** notification active. The notification includes a Stop recording action. GPS fixes continue to be sampled while the screen is off or the user switches apps; samples are filtered and stored locally by the existing bounded track store.

Android 13 and later require notification permission for the app to show the ongoing notification, so the app requests it before starting a new recording. Android 14 and later also require the location foreground-service permission and the service's declared `location` type; these are included in the manifest. The app does not request `ACCESS_BACKGROUND_LOCATION`: tracking is user-initiated while the activity is visible and continues under the location foreground service. If permission is revoked or Android terminates the process, the unfinished track remains as a paused local draft and can be resumed from the map screen. A device restart or force-stop may interrupt tracking; users should check the notification before relying on a recording.
