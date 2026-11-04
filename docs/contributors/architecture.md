<!--
The Orbitalis Developers

Copyright 2026 The Compukters Developers
Copyright 2026 Vsevolod Petrov (lazyhat)

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

# Architecture and Minecraft version boundaries

The initial target is Minecraft 1.21.1 / NeoForge 21.1.252. Versions are pinned in
 gradle/libs.versions.toml, based on Compukters' working 1.21.1 toolchain.
Architectury Loom 1.17.491 and Kotlin 2.4.10 are deliberately pinned, not dynamically updated.
Gradle runs on JDK 25, while shared/domain and 1.21.1 code compiles to Java 21.

## Ownership

| Area | Owns | Dependencies |
| --- | --- | --- |
| modules/common/core | Domain models, simulation and independent contracts as added | Kotlin/JDK 21 only |
| modules/minecraft/shared/common | Canonical Minecraft behavior and presentation | Core and Minecraft; no NeoForge |
| modules/minecraft/shared/neoforge | Registration, events, networking and loader adapters | Core, common and NeoForge |
| modules/minecraft/v1_21_1 | Target-specific compatibility and archive composition | Shared sources and target libraries |
| consumers/flight | Independent development run composition and ship fixtures; no distributable mod | Consumes the current Orbitalis development JAR and external Create/Sable/Aeronautics/Propulsion runtime |
| build-scripts | JVM conventions and canonical shared source wiring | Gradle plugins |
| tools | Isolated builds, cache publication, worktree lifecycle and verification | Python, Git and GNU tools |

The surface is an ordinary finite flat Overworld with a saved 10,000-by-10,000-block terrain
footprint centred at (0,0), independent of its distant native movement border. Minecraft and other mods retain normal coordinates,
block storage, fluids and neighbour logic. No projection, rotated player frame or Sable
planet chart is installed. The cube experiment, its dimension `orbitalis:planet_lab`, commands,
resources and compatibility mixins have been retired. Old save directories are never deleted or
converted. Start a new world; opening an old cube save with this version is unsupported.
See [flat surface](flat-surface.md) for border initialization, finite terrain generation and persistence.

`FlatOverworld` in shared/common initializes the saved terrain footprint and distant movement border
before initial spawn generation. Version-three SavedData owns generation bounds; native world data
owns administrative border centre, size and lerp. Legacy default walls migrate outward; custom walls
and future/malformed records are preserved. Two narrow loader
hooks omit vanilla border delegation into Orbitalis diagnostic dimensions and stop surface-border
broadcasts reaching their players. Vanilla Nether/End delegation and recipients remain unchanged.

`FiniteSurfaceTerrain` in shared/common bounds new Overworld terrain against immutable saved-footprint
snapshots. Two loader mixins adapt native `ChunkStep` work and `WorldGenRegion` writes/spawns. They
preserve native dependency/status/light completion, allow empty exterior chunks and leave runtime
placement and completed terrain untouched. Other dimensions and Sable plot generation stay native.
Optional WorldGenV2 search and cancellation adapters belong to shared/common and shared/neoforge;
the independently installed client stack is still composed by the flight consumer. No third-party
Voxy or WorldGen implementation is bundled or required by the production mod.

Earth, Moon, Mercury and Venus each have a native surface chart. Near Earth they share
`orbitalis:space`; distant flight uses [bounded local orbital sectors](orbital-sectors.md).
[Mercury and Venus](inner-planets.md) use derived physical profiles and independent finite surfaces.
The legacy space chart
adds 4096 to root Y; Earth's terrain chart rotates about its in-plane +Z axis, while the lunar
chart follows the Moon's orbit and synchronous spin. Shared `FrameKinematics` provides
[tested rotating-frame transforms](rotating-frames.md), including position, velocity, acceleration
and angular transport. `CelestialFlight` requires explicit root/native conversions rather than
using a Minecraft dimension as an inertial-root alias. Core also provides
[prescribed celestial ephemerides](celestial-orbits.md) and sampled body hierarchies. Common lifecycle
advances the existing persisted orbital clock and stores a versioned compact catalogue with that
index; the orbital map displays its synchronized bodies and orbit curves. The [lunar surface](lunar-surface.md) adds a tidally locked native Moon dimension and shared moving
force samples for physics, unloaded evolution and forecasts. `SableFlightGravity` applies core
rectangular-body gravity and a conservative surface compatibility layer to constructions and players.
Gravity is vertical through Y=320 within the initial footprint and finite-body gravity above Y=3064.
Players retain native jumps with 32 m/s² at the surface; the exterior field shares the ship mass
model. Native collisions remain, with split field impulses and vacuum inertia above the atmosphere.
Atmospheric drag and elytra lift fade to zero at ascent altitude; creative flight coasts in vacuum.
Surface block/fluid logic remains native. A temporary per-tick contact-step budget raises Sable precision
near terrain for fast hulls, restoring configured values afterward. A narrow orbital cleanup hook admits
the supported physical flight volume below the native surface-oriented Y cutoff. The client samples
the same catalogue for a procedural, camera-relative solar photosphere and corona in space, lunar
skies and the map. LOD illumination follows the same physical Sun. An opt-in saved Overworld sky mode
connects native daylight to Earth rotation independently of sleep and `/time`; no solar native world or astronomical-coordinate Sable body is created.
The space frame uses the flat-body [space presentation](space-visuals.md), combining a persisted
server-owned coarse Overworld surface atlas with illustrative fallback for unknown cells. Shared/common
owns native sampling, SavedData, bounded packets and the client relief renderer; NeoForge owns chunk/
player/tick lifecycle and network wiring. This presentation never requests terrain loads or generation.
Two dedicated read-only region workers backfill saved terrain without installing chunks; native
compression/palette codecs and server-thread colour hooks preserve Minecraft ownership. Independent
512-metre sector meshes use local immutable halos, bounded background CPU jobs and incremental GPU
uploads; map and orbital rendering share their cached buffers.
The former `flight_test`, `orbit_test` and
`space_test` IDs, their resources and spherical mission have been retired; save directories remain
untouched. Completed old receipts are ignored; unfinished old transfers require previous-version
recovery. Old launch bookmarks are skipped, never reinterpreted as Overworld sites.

New orbital worlds use [sparse vacuum](sparse-orbital-world.md): the dedicated `orbitalis:vacuum`
generator, a versioned objects/legacy world model, construction restricted to native Sable plots,
and native terrain collision tickets disabled only in objects mode. A narrow region-worker hook omits
new, known regenerable vacuum while preserving existing entries and unknown mod data. Legacy saves
keep terrain collision and storage. Entities and native Sable storage remain authoritative. Independent constructions can retain
[unloaded orbital motion](unloaded-orbital-objects.md): common owns the versioned motion index and
worker, narrow loader hooks connect native holding-map persistence, and core owns numerical evolution.
The same persisted index/clock now supports the moving lunar force source; saved station coordinates remain Earth-relative.

The `SableShipTransfer` coordinator reconstructs one independent ship and an optional pilot on the explicit
Overworld/`orbitalis:space` and Moon/`orbitalis:space` routes. Version-seven receipts freeze
the full sampled frame for either body. Legacy lunar version-six and translation-only Earth
version-three through five receipts retain their original recovery semantics. Both dimensions,
an optional pilot and bounded entity/mount manifests are explicit. Common owns native snapshots, exact-motion restoration and the versioned asynchronous
journal and plot-chunk block-entity tick leases; NeoForge owns startup/tick/interaction wiring and
a narrow Minecraft ticker hook that honors those leases without loading optional Sable classes.
Optional `ShipTransferParticipant` adapters quiesce their own state asynchronously before native
snapshot capture. Exact native block-address maps include every occupied block, including ordinary backing blocks
with external attachments. Recovery reconstructs that map from the native snapshot section palettes;
no second address manifest is persisted. These maps guard staging; participant resolution runs after
obsolete copies are removed and before native checkpoint/DONE publication. Recovery opens guards
before loading either saved copy. A temporary startup ticker gate prevents copied block entities
from starting before journal reconciliation; ordinary completion, rollback and coordinator close
release their scopes. Orbitalis neither stores external VM data nor depends on a computer mod.
The sampled frame is frozen at initial quiescence, independent of checkpoint latency.
A second loader hook exposes vanilla's pending teleport acknowledgment without replacing its
acknowledgment protocol. Separate clientbound payloads synchronize surface gravity and
preserve exact local-player velocity across the native respawn/teleport reset. The native short motion
packet alone clamps each component to about 78 m/s.
Core owns distance/arrival bands around the reference volume; common owns automatic multidirectional
triggers, guidance reservations and independent native player travel.
Source entity chunks are loaded before participant selection. The transfer orders source tracking removal before dimension travel, then waits for the destination ship bundle,
a subsequent teleport acknowledgment and native deck contact (or available vehicle plus restored
passenger seat) before releasing physics. Travelling entities use a native entity-only checkpoint
hook before DONE, and dimension-change removal preserves container contents without dropping them.
PREPARED selects source authority, COMMITTED
selects destination authority, and DONE follows a verified native checkpoint. Completed records contain
receipts rather than stale ship payloads. Recovery does not make the journal a permanent ship store.
See [ship transfer](ship-transfer.md) for limits, failure handling and the server-thread checkpoint cost.
Block-entity types are not allowlisted: native serialization and exact staged reconstruction validate
saved payloads. Client [surface/space presentation](space-visuals.md) blends the same sky by physical altitude and
holds one fresh frame through native loading, then reveals the ready destination. Client-only hooks
observe respawn destinations and suppress loading-screen drawing without replacing ticks, receipts or
acknowledgments. Optional client [ship observation](ship-camera.md) uses native contact/interpolation,
a shared gravity-field factory and client-only input/render hooks; it never controls ship physics.

[Flight control](flight-control.md) belongs to external controllers such as Compukters Guest programs.
Orbitalis owns celestial physics, automatic transfers, read-only observations and navigation planning.
It contains no guidance executor, engine backend, control lease or steering mixin. Optional Propulsion
transfer compatibility compares native NBT only, without linking native actuator APIs.

The [flight consumer](flight-consumer.md) owns its disposable Create, Aeronautics and Propulsion runtime,
fixture functions and native finite-fuel/snapshot tests. Ordinary Sable-only runs remain independent.

The [orbital map](orbital-map.md) uses the shared planet scene with an independent screen camera.
Leased server subscriptions provide bounded atlas/object snapshots from the surface or space, without
loading orbital bodies or terrain. Its optional Sable adapter reads native live state and the existing
motion index; no second simulation or native payload cache is created. A screen-owned worker derives
bounded coast previews from immutable motion snapshots and native gravity using core's real-field
predictor; periodic paths close after one revolution, while precessing or truncated paths remain open.

Independent [coast trajectory navigation](trajectory-navigation.md) copies native Sable state on the server,
forecasts with the same finite field on a bounded worker and sends validated physical path samples
to a separate client world overlay. Personal navigation markers have their own version-one SavedData. Neither the predictor nor overlay
owns engines, navball instruments or native ship movement.

There is no dependency on Compukters, its VM, Rust runtime or addon SDK. The first bounded planetary
force model is a finite uniform slab with a conservative surface compatibility layer; it does not
commit to a general planet system, rendering engine, rocket mechanics or external space integration.
The exploration-first direction, Sable source investigation and proposed seamless surface/orbit
experiments are recorded in [orbital-flight-feasibility.md](orbital-flight-feasibility.md).
That note distinguishes desired behavior and proposals from implemented or runtime-verified support.
The target leaf compiles shared sources directly. When a second target is implemented, the selected
orbitalisActiveMinecraftVersion owns canonical IDE roots; inactive targets compile generated mirrors.
Do not edit mirrors or configure a leaf to consume another version's source roots. Version differences
belong behind small compatibility contracts with implementations only in target leaves; introduce those
contracts when a real difference exists rather than predicting future APIs.

NeoForge's development runs group core, common and loader source sets as one mod. Metadata declares
the actual `orbitalis` mod ID, while development source grouping uses Loom's existing `main` group.
Do not add a second group for the same entry point: the loader may select the incomplete group and lose
access to shared classes/resources. `verifyDevelopmentModGroups` checks every configured game run.
Configure each run directly: Forge's run-local groups take precedence over global `loom.mods`.
Production packaging merges project outputs and lets Loom nest Kotlin stdlib and remap the 1.21.1 JAR. verifyProductionJar
inspects the resulting archive, including Java bytecode ceilings and legal notices.

## Adding the 26.1 family

1. Confirm the exact supported 26.1 patch, NeoForge and official toolchain requirements from pinned
   sources/documentation. Compukters uses a separate no-remap Loom leaf for this family; retain that
   separation because 1.21.1's remapping pipeline is not a generic future-version contract.
2. Add modules/minecraft/v26_1/v26_1-common and v26_1-neoforge plus version-specific pins. Include them
   explicitly in settings. Keep JVM 21 for the independent core and configure the new leaf's required
   bytecode/toolchain independently.
3. Extend the supported active-version validation in orbitalis-minecraft-shared; verify canonical versus
   generated ownership in both IDE selections and compile both targets. Never copy gameplay into leaves.
4. Extract only actual API differences into explicit compatibility interfaces. Keep server authority,
   dimension/resource IDs, networking and saved-data schemas stable or supply versioned migrations.
5. Give the new leaf its own metadata ranges, run directories and archive verification. Check both
   distributions and execute equivalent real world/server scenarios before claiming dual support.

This scaffold reduces ownership and build migration work; it does not establish source/API compatibility
with 26.1. Client-only classes must not load on dedicated servers. World authority belongs to the logical
server; validate packet bounds and identifiers at receipt and keep blocking work off the tick thread.

Earth's native terrain is a rotating leaf chart, with a saved spin epoch about +Z and a 1,196.723460-second sidereal period.
The geocentric physical root stays nonrotating; Space retains its fixed vertical offset. Never
use `Level.OVERWORLD` as a synonym for the inertial root: use the explicit root conversions in
`CelestialFlight`. Moon's separate synchronous leaf keeps its top facing Earth's centre.
See [axial rotation](earth-rotation.md) for velocity/force transport, migration and presentation.
Native daylight follows physical Earth spin only when `/orbitalis sky cosmic` is selected. Sleep
and time commands never move either physical spin. The default `vanilla` sky retains native daylight.

Cloud rendering uses a deterministic, periodic column field in `core.cloud`, with exterior sector
meshes cached by seed and detail level on the client. The field does not load Minecraft chunks.
[Earth cloud state](earth-cloud-state.md) documents the authoritative weather snapshot and shared
physical-time wind used on the surface, orbital map and in space.

Ship transfer size policy lives in `ShipTransferSize`: native axes up to 64 blocks, native bounding
volume up to 65,536 blocks, at most 25 occupied plot chunks, and a rotation-safe world AABB up to
112 metres per axis. Preflight, capture, destination and journal share these limits. The journal
keeps its existing schema and 16 MiB encoded/decoded payload budget. Empty read caches remain
excluded only after proof that they carry no persistent state. Older readers can reject larger
active snapshots; complete active transactions before downgrading.
