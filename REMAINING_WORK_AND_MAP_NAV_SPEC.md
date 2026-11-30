# Survival Android: Remaining Work Items & Map & Navigation Technical Implementation Specification

> Generated from project review of F:\WORK_IN_PROGRESS\Survival\Survival (branch: `feature/android-foundation`).
> Milestone 2 (Android Foundation) is complete and validated on Android emulator (`emulator-5554`).
> Milestones 3-8 require work, detailed in Section 1.
> Section 2 contains the proposed Map & Navigation technical implementation specification.

---

# Section 1: Remaining Work Items (Milestones 3-8)

## Milestone 3 — Knowledge Engine (Partially Implemented)

### Completed
- Knowledge schema (`KnowledgeEntity`, `KnowledgeDao`, `SourceEntity`)
- SQLite/Room persistence with FTS4 full-text search
- Source catalogue (`SourceEntity`) with 7 UK sources
- Sample seed data (`SurvivalSeedData`) — 12 knowledge records and 6 preparedness items
- All seed data records marked `PENDING_REVIEW` (not yet approved)
- Basic UI showing review status, jurisdiction, source title, and version

### Remaining to meet exit criteria
- **Package manifest, integrity validation, staged import, rollback** — No system exists for downloading/validating/activating knowledge packages. Need a versioned, integrity-checked update mechanism that retains last-known-good data.
- **Source and freshness UI** — Basic status shown but needs refinement; map content freshness and jurisdiction visibility needs improvement.
- **Search and read work in airplane mode** — Partially works but requires end-to-end offline verification.
- **Invalid update cannot replace last-known-good data** — No package update/rollback system implemented.

---

## Milestone 4 — Local AI Integration (Not Started)

### Not implemented
- Local inference adapter and capability reporting
- Model download/import and integrity verification
- Device-tier profiling (RAM/storage thresholds per model profile)
- Retrieval-grounded assistant prototype (currently `answerOfflineQuery` does keyword matching only — no LLM)
- No-AI fallback behaviour beyond basic keyword search
- GGUF/llama.cpp Android integration (architecture spec lists this as initial candidate but not locked)
- Model licensing and redistribution terms validation
- Minimum RAM/storage thresholds for each model profile

### Exit criteria not met
- Compatible device cannot run a validated local model
- Unsupported device retains all non-AI core features (basic fallback exists but no model load/generation failure path)
- Model load/generation failure does not crash or disable emergency references

---

## Milestone 5 — Knowledge and Training Pipeline (Not Started)

### Not implemented
- Source acquisition and provenance workflow
- Reviewed scenario dataset and coverage matrix (currently ~12 records, all PENDING_REVIEW; no coverage analysis)
- Train/validation/test split with leakage controls
- Baseline evaluation and candidate fine-tuning experiments
- Dataset provenance and licensing recording
- Model candidates evaluated against frozen tests
- Critical safety regression testing

### Planning context
- Original target: ~300 reviewed scenarios (Qwen-Survival / Qwen-Survival-finetuned)
- Qwen3.5-2B is the starting candidate; model card, licence, and redistribution permissions require confirmation

---

## Milestone 6 — Safety Engine (Not Started)

### Not implemented
- Risk classification and deterministic escalation (`answerOfflineQuery` has basic urgency detection but no formal risk classification)
- Emergency regional data model
- Grounding/output validation
- Adversarial and critical-scenario test suite
- Reviewed fallback works without AI (basic fallback exists but no formal safety layer)

### Exit criteria not met
- Critical scenarios meet pre-agreed escalation criteria
- No fabricated emergency data in release suite
- Reviewed fallback works without AI (partially via keyword search)

---

## Milestone 7 — Preparedness Tools (Partially Implemented)

### Completed
- Basic preparedness items (6 seed records): water, food, first-aid kit, torch/batteries/power bank, whistle/foil blanket/warm layers, contacts/household plan
- Checklist UI with progress tracking
- Toggle checked state persisted via Room

### Remaining
- Household plans, contacts, supplies, checklists — expanded beyond 6 items
- Local privacy protections (Android Keystore-backed encryption for sensitive local records)
- Export/delete controls for user preparedness data
- Accessibility and usability testing

---

## Milestone 8 — Public Release Preparation (Not Started)

### Not implemented
- Physical-device compatibility matrix
- Security, privacy, accessibility, content, and licensing reviews
- Regional content governance (no country/language advertised as supported until emergency data reviewed for that jurisdiction)
- Crash/thermal/battery/performance testing
- Store listing, support, update and incident-response plans

### Policy constraint
- No worldwide support claim until regional content and emergency information have been reviewed for each supported jurisdiction

---

# Section 2: Survival Android: Map & Navigation Technical Implementation Specification

**Feature:** Offline Map Viewer, Digital Compass, GPS Positioning and Bearing Navigation  
**Project:** Survival  
**Platform:** Android  
**Language:** Kotlin  
**UI:** Jetpack Compose + Material 3  
**Minimum Android:** API 29 (Android 10)  
**Architecture:** Offline-first, local processing, no mandatory Google services  
**Status:** Proposed implementation specification

---

## 1. Purpose

Implement a compact, integrated navigation workspace that allows users to:

1. View previously downloaded maps without internet access.
2. Determine their current geographical position using device GNSS/GPS.
3. View their compass heading.
4. Select a destination on the map.
5. Calculate the direction and straight-line distance to that destination.
6. Display the bearing to the destination.
7. Navigate using a combination of map, compass and GPS information.

All map-related functionality must be available from one screen.

The essential navigation features must continue working without:
- Mobile data.
- Wi-Fi.
- Internet access.
- A user account.
- An AI model.
- An external navigation service.

The phone must not be presented as a complete replacement for a physical map and compass. Sensor accuracy, battery consumption and satellite reception limitations must be communicated clearly.

---

## 2. Scope

### Included

- Single-screen map and navigation interface.
- Offline map rendering.
- Locally stored map data.
- GPS/GNSS location acquisition.
- Digital compass.
- Compass calibration guidance.
- Destination selection.
- Current-to-destination bearing calculation.
- Straight-line distance calculation.
- Position accuracy indication.
- GPS availability and sensor status.
- Basic map controls.
- Local persistence of selected destinations.

### Excluded from this implementation

These subjects will be researched and taught through the AI training dataset rather than implemented as navigation features in this milestone:

- Advanced map-reading instruction.
- Advanced topographic navigation.
- Physical compass training.
- Advanced dead reckoning.
- Advanced route planning.
- Route recording and route history.
- Family communication planner.
- Emergency radio reference.
- Radio scanning and radio communication.

The navigation architecture should allow these capabilities to be added later without restructuring the screen.

---

## 3. Single-screen user interface

Screen name: `MapNavigationScreen`

The interface must remain compact and usable on ordinary Android phones.

The map is the primary visual element. Navigation information should be displayed in small panels rather than separate screens.

### Header

Display:
- Screen title: Map & Navigation.
- GPS status indicator.
- Offline map availability indicator.
- Compass status indicator.

### Main map

The map should occupy approximately 60–70% of the available screen height, subject to available device dimensions.

Map functionality:
- Pan.
- Zoom in and out.
- Show current position.
- Show destination marker.
- Show destination bearing line.
- Centre on current position.
- Centre on destination.
- Display map scale.
- Display current map coverage status.

The map must continue displaying its cached content when the device is offline.

### Navigation information panel

Display:
- Current latitude and longitude.
- Current compass heading.
- Destination bearing.
- Distance to destination.
- GPS accuracy.
- Destination coordinates.

Use compact text and icons.

### Bottom controls

Provide:
- Locate me.
- Set destination.
- Clear destination.
- Re-centre map.
- Compass calibration guidance.

Avoid unnecessary buttons or large decorative elements.

### Suggested wireframe

    MAP & NAVIGATION          GPS ● OFFLINE MAP ●

    ┌───────────────────────────────────────┐
    │                                       │
    │             OFFLINE MAP               │
    │                                       │
    │       Current position ●              │
    │                    \                  │
    │                     \ Bearing         │
    │                      \                │
    │                       ◆ Destination   │
    │                                       │
    │                                +      │
    │                                -      │
    └───────────────────────────────────────┘

    POSITION             COMPASS
    51.5000, -0.1200     245°

    DESTINATION          NAVIGATION
    51.5100, -0.1300     310° / 1.4 km

    [LOCATE] [SET DESTINATION] [CLEAR]

This is a conceptual layout. Actual positioning and dimensions must adapt to screen size.

---

## 4. Offline map engine

### Requirements

The application must render locally available maps without depending on a remote tile server.

The map engine should support:
- Offline map data.
- Zoom levels.
- Pan gestures.
- Geographic coordinates.
- Markers.
- Lines and overlays.
- Map scale.
- Local map coverage detection.

### Recommended approach

Use a map-rendering abstraction so the rest of the application is not tied to one map provider.

Recommended initial evaluation:

**Option A: MapLibre Native for Android**

Advantages:
- Modern vector map rendering.
- Customisable map styles.
- Local map data support.
- Markers and geometry overlays.
- Suitable for future topographic map presentation.

**Option B: Mapsforge**

Advantages:
- Designed for offline vector maps.
- Suitable for locally stored OpenStreetMap-derived map files.
- No mandatory online map service.
- Potentially simpler offline-first operation.

Select one renderer following a small Android proof of concept.

Do not build application logic directly around a specific map SDK.

### Map data storage

Create an abstraction:

`OfflineMapRepository`

Responsibilities:
- Discover available local map files.
- Register map coverage.
- Open and close map resources.
- Determine whether a coordinate is covered.
- Report missing map data.
- Provide available map metadata.

Supported formats should be determined by the chosen rendering engine.

Potential formats:
- MBTiles.
- PMTiles, if supported by the chosen renderer.
- Mapsforge map files.
- Other documented local tile formats.

Do not assume all formats are interchangeable.

### Map data acquisition

Initial implementation should support importing compatible map files from local Android storage.

Use Android's Storage Access Framework rather than broad storage permissions.

The user should be able to:
1. Select a compatible map file.
2. Import or register it.
3. See its name and geographic coverage.
4. Open it while offline.
5. Remove it from the application's map catalogue.

Do not download maps automatically in this milestone.

### Map data licensing

Use appropriately licensed OpenStreetMap-derived or other permitted map data.

Preserve attribution requirements.

Do not assume that a free map tile server permits offline bulk downloading.

---

## 5. GPS and GNSS positioning

### Implementation

Use Android's platform `LocationManager` API as the initial location provider.

This avoids making Google Play Services mandatory.

Use GPS/GNSS positioning where available.

Potential providers:
- GPS_PROVIDER.
- NETWORK_PROVIDER, when available, as an optional fallback.

For offline positioning, GPS/GNSS must be the preferred source.

Network location should never be required.

### Android permissions

Request permissions only when the user activates location functionality.

Required:
- `android.permission.ACCESS_FINE_LOCATION`
- `android.permission.ACCESS_COARSE_LOCATION`

Do not request background location permission.

The navigation screen only needs foreground location updates.

Handle:
- Permission granted.
- Permission denied.
- Permission permanently denied.
- Location services disabled.
- GPS unavailable.
- No satellite fix.
- Poor accuracy.
- Stale location information.

### Location data model

Create:

`UserLocation`

Fields:
- `latitude: Double`
- `longitude: Double`
- `accuracyMeters: Float`
- `altitudeMeters: Double?`
- `speedMetersPerSecond: Float?`
- `bearingDegrees: Float?`
- `timestampMillis: Long`
- `provider: String?`

Validate that latitude and longitude are within valid geographic ranges.

Never silently display stale coordinates as live positioning.

### Location update behaviour

Suggested initial configuration:
- Navigation active: request updates approximately every 2–5 seconds.
- Map browsing without active navigation: reduce update frequency.
- Navigation inactive: stop location updates.
- Screen closed: release location resources.

These are starting values and should be adjusted through device testing and battery measurements.

The application must clearly indicate when a position is old or inaccurate.

### Position accuracy

Display the reported GPS accuracy in metres.

Suggested UI states:
- Good: under 10 metres.
- Moderate: 10–30 metres.
- Poor: over 30 metres.
- Unavailable: no valid fix.

These are display categories, not guarantees of positional accuracy.

Never claim that a location is exact.

---

## 6. Digital compass

### Android sensor implementation

Use Android's `SensorManager`.

Preferred sensor:
- `TYPE_ROTATION_VECTOR`.

Fallback:
- `TYPE_MAGNETIC_FIELD`.
- `TYPE_ACCELEROMETER`.

Use the rotation vector to obtain device orientation where available.

When using the fallback sensors, calculate orientation using the appropriate Android sensor APIs.

### Compass behaviour

Display:
- Heading in degrees.
- Cardinal direction.
- Rotating compass indicator.
- Device sensor availability.
- Calibration guidance.

Example:

    245°
    WEST-SOUTH-WEST

The heading should be normalised to 0–359 degrees.

Account for device screen rotation and the chosen device orientation.

Avoid using raw magnetometer readings as a direct compass heading.

### Magnetic declination

The compass measures magnetic north, not true north.

Use Android's `GeomagneticField` API with the current location and date to estimate magnetic declination.

Provide:
- Magnetic bearing.
- True bearing.
- Clear indication of which reference is being displayed.

Do not mix magnetic and true bearings in the same calculation without conversion.

If the location is unavailable, explain that true-north correction may be unavailable or less reliable.

### Sensor calibration

Display a calibration warning when sensor readings are unreliable.

Provide simple guidance:
- Move away from metal objects.
- Move away from magnetic accessories.
- Move the phone through a figure-eight motion.
- Recheck the displayed heading.

Do not claim that calibration can eliminate environmental magnetic interference.

### Device compatibility

Not all Android phones contain the same sensors.

If a required sensor is missing:
- Disable the affected compass function.
- Explain the limitation.
- Keep GPS and map navigation available.

Do not crash or block the screen.

---

## 7. Destination and bearing navigation

### Destination selection

Allow the user to select a destination by:

1. Long-pressing a location on the map.
2. Entering latitude and longitude manually.

The selected destination should be displayed as a map marker.

Allow the destination to be cleared or replaced.

### Destination model

Create:

`NavigationDestination`

Fields:
- `id: String`
- `name: String?`
- `latitude: Double`
- `longitude: Double`
- `createdAt: Long`

Initially, one active destination is sufficient.

Allow optional persistence using Room so that the selected destination survives an application restart.

### Bearing calculation

Calculate the initial great-circle bearing between the user's current coordinates and the destination.

Use spherical trigonometry:

    Δφ = φ2 - φ1
    Δλ = λ2 - λ1

    y = sin(Δλ) × cos(φ2)

    x = cos(φ1) × sin(φ2)
        - sin(φ1) × cos(φ2) × cos(Δλ)

    θ = atan2(y, x)

    Bearing = (degrees(θ) + 360) % 360

All latitude and longitude inputs must be converted to radians before calculation.

This produces an initial bearing relative to true north.

If displaying a magnetic compass heading, convert the destination bearing to the same reference before calculating the heading difference.

### Distance calculation

Calculate straight-line distance using the Haversine formula.

Use an Earth mean radius of approximately 6,371,000 metres.

Display:
- Metres for shorter distances.
- Kilometres for longer distances.

Make it clear that this is straight-line distance, not walking distance or a safe travel route.

Do not imply that the displayed bearing represents a safe or passable route.

### Bearing indicator

Display:
- Destination bearing.
- Current compass heading.
- Angular difference between the two.

Example:

    Destination bearing: 310°
    Current heading: 245°
    Turn: 65° right

The direction calculation must correctly handle the 0°/360° boundary.

If compass data is unavailable, show the destination bearing as a map-derived value and do not provide turn guidance.

### Bearing line

Draw a line between the current position and destination on the map.

Update it when:
- Current GPS position changes.
- Destination changes.

This is a straight-line direction indicator only.

It must not be presented as a safe route around buildings, water, terrain or hazards.

---

## 8. Navigation state and user interface states

The interface must explicitly handle the following:

**No map installed**
- Display an offline map unavailable message.
- Allow local map import.
- Keep compass and GPS tools accessible.

**Map installed, GPS unavailable**
- Continue map browsing.
- Allow manual destination selection.
- Explain that live position is unavailable.

**GPS available, compass unavailable**
- Show location and destination bearing.
- Hide live compass turn guidance.
- Explain that the device does not provide a usable heading sensor.

**No internet connection**
- Continue all locally available functionality.
- Do not repeatedly attempt network requests.

**No map coverage**
- Show that the selected coordinate is outside available map coverage.
- Do not substitute blank or misleading map imagery.

**Poor GPS accuracy**
- Show the accuracy warning.
- Avoid presenting the position as reliable.

**Stale GPS position**
- Clearly distinguish last known position from live position.

---

## 9. Architecture and Kotlin components

Follow the existing Survival project package conventions.

Suggested package structure:

    data/
      navigation/
        NavigationDestinationEntity.kt
        NavigationDestinationDao.kt
        NavigationRepository.kt
      maps/
        OfflineMapRepository.kt
        OfflineMapMetadata.kt

    navigation/
      location/
        LocationProvider.kt
        AndroidLocationProvider.kt
        UserLocation.kt
      compass/
        CompassProvider.kt
        AndroidCompassProvider.kt
        CompassReading.kt
      calculations/
        BearingCalculator.kt
        DistanceCalculator.kt
      map/
        OfflineMapRenderer.kt
        MapOverlay.kt

    ui/
      screens/
        MapNavigationScreen.kt
      components/
        NavigationHeader.kt
        OfflineMapView.kt
        CompassIndicator.kt
        NavigationInfoPanel.kt
        NavigationControls.kt
      viewmodels/
        MapNavigationViewModel.kt

The map renderer should be accessed through an interface.

Example responsibilities:

`LocationProvider`
- Request foreground location updates.
- Stop updates.
- Expose current location state.

`CompassProvider`
- Expose heading.
- Report sensor availability.
- Report sensor reliability.

`BearingCalculator`
- Calculate initial bearing.
- Convert magnetic and true bearings consistently.
- Calculate relative heading difference.

`DistanceCalculator`
- Calculate straight-line distance.

`OfflineMapRenderer`
- Display local maps.
- Display current position.
- Display destination.
- Display bearing overlay.
- Report map coverage.

`MapNavigationViewModel`
- Coordinate navigation state.
- Manage selected destination.
- Combine GPS and compass readings.
- Expose UI state.
- Stop unnecessary sensor and location work.

Use lifecycle-aware collection and ensure sensors are not left running unnecessarily.

---

## 10. Room persistence

Persist only information that needs to survive application restarts.

Suggested entities:

`NavigationDestinationEntity`
- ID.
- Optional name.
- Latitude.
- Longitude.
- Creation timestamp.

`OfflineMapMetadataEntity`
- ID.
- Display name.
- Local map identifier or URI.
- Format.
- Geographic coverage.
- Import timestamp.
- File size where available.

Do not store continuous GPS updates in Room in this milestone.

Do not store a route history.

Use explicit database migrations. Never use destructive migration as a fallback.

---

## 11. Battery and offline performance

The application must minimise energy consumption.

Requirements:
- Start GPS updates only when required.
- Stop sensor listeners when the screen is inactive.
- Reduce GPS update frequency when appropriate.
- Avoid constant background location services.
- Avoid network-dependent map rendering.
- Cache map resources locally.
- Avoid unnecessary map redraws.
- Provide a compact low-power navigation mode.

Compass and map viewing should remain available when GPS is disabled, subject to hardware availability.

---

## 12. Security and privacy

- Location data remains on the device.
- No location analytics or remote tracking.
- No account requirement.
- No background location collection.
- No location transmission to third parties.
- No external map API keys required for essential offline functionality.
- Imported map files must be validated before use.
- Handle inaccessible or malformed map files safely.

---

## 13. Testing requirements

### Unit tests

`BearingCalculatorTest`
- North.
- East.
- South.
- West.
- Bearings crossing 0°.
- Identical coordinates.
- Invalid coordinates.
- Magnetic versus true bearing conversion.

`DistanceCalculatorTest`
- Very short distances.
- Known geographic distances.
- Long distances.
- Identical coordinates.
- Invalid coordinate handling.

### Location tests

- Permission denied.
- GPS disabled.
- No location fix.
- Poor accuracy.
- Stale location.
- Valid offline GPS fix.
- Location update lifecycle.

### Compass tests

- Sensor unavailable.
- Valid heading.
- Heading normalisation.
- Screen orientation changes.
- Magnetic declination conversion.
- Unreliable sensor readings.

### Map tests

- No map installed.
- Valid offline map loaded.
- Invalid map file.
- Map coverage detection.
- Offline map rendering.
- Destination marker.
- Position marker.
- Bearing line.
- Zoom and pan.

### Integration tests

1. Open Map & Navigation.
2. Load an imported offline map.
3. Enable GPS.
4. Confirm current position appears.
5. Select a destination.
6. Confirm destination marker appears.
7. Confirm bearing and distance calculations.
8. Rotate the device.
9. Confirm compass updates.
10. Disable internet access.
11. Confirm all available offline functions continue working.
12. Disable GPS.
13. Confirm map browsing and compass functionality remain available where supported.

Test on a physical Android device as well as an emulator. Emulators cannot fully validate real magnetometer behaviour or real-world GNSS reception.

---

## 14. Acceptance criteria

The feature is complete when:

- All map-related functions are accessible from one screen.
- A compatible map can be imported and displayed offline.
- Map panning and zooming work.
- Current GPS position is displayed when available.
- GPS status and accuracy are visible.
- Digital compass operates when compatible sensors exist.
- Compass calibration guidance is available.
- A destination can be selected on the map.
- Destination bearing is calculated correctly.
- Straight-line distance is calculated correctly.
- Magnetic and true north are not confused.
- The destination and bearing line appear on the map.
- GPS and compass failures are handled without crashes.
- No internet connection is required for core navigation.
- No background tracking occurs.
- No destructive database migration is introduced.
- The screen remains compact and usable on smaller devices.

---

## 15. Implementation sequence

**Milestone 1: Navigation foundation**
- Create navigation data models.
- Implement bearing and distance calculations.
- Implement compass provider.
- Implement GPS provider.
- Add unit tests.

**Milestone 2: Offline map viewer**
- Evaluate MapLibre Native and Mapsforge.
- Select the renderer.
- Implement map import and local storage.
- Render map and geographic overlays.

**Milestone 3: Integrated navigation screen**
- Build the single-screen Compose interface.
- Connect GPS and compass.
- Add destination selection.
- Display bearing and distance.
- Add position and destination overlays.

**Milestone 4: Offline and hardware validation**
- Test with no internet.
- Test on a physical handset.
- Validate battery behaviour.
- Test poor GPS and unavailable sensor conditions.
- Verify map coverage handling.

Do not proceed to additional radio integrations or route recording as part of this milestone.

---

## 16. Future integration points

Keep interfaces extensible for later additions:

- Advanced navigation lessons from the AI knowledge system.
- Map-reading tutorials.
- Dead-reckoning training.
- Route recording.
- Saved route history.
- Emergency meeting-point selection.
- Family communication planner.
- Emergency radio reference.
- External LoRa communication.
- USB SDR receiver integration.

These should not enlarge or complicate the initial Map & Navigation screen.

---

**Final design principle:** One screen, one navigation workspace. The map is central, compass and GPS are integrated, destination information is immediately visible, and all essential functionality works offline.