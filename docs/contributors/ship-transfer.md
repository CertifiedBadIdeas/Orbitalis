<!--
The Orbitalis Developers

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

# Surface/orbit ship transfer

The optional Sable adapter transfers one independent construction and an optional pilot, including a seated survival player
between ordinary Overworld or the [lunar surface](lunar-surface.md) and `orbitalis:space`. Use a disposable world and the isolated flight
consumer. See [finite-body flight](flat-gravity.md) for gravity, altitude-triggered mission handoffs
and the current low orbit. Journal staging pauses physics; this does not establish seamless rendering.

## Manual scenario

Launch from `consumers/flight` using `./gradlew runClient`. Install the
[terrain ship fixture](flight-consumer.md#repeatable-terrain-ship-fixture) on a clear Overworld pad,
assemble it, disable creative flight and stand on deck. With manual controls off, use:

```mcfunction
/orbitalis flight sample
/orbitalis flight transfer
```

Wait for completion before using controls. Inspect the ship and chest contents. Run `transfer` again
on deck to return. The manual command supplies no propulsion; external flight controllers provide powered ascent and return. There are no `flight enter`, `flight leave` or `transfer space` commands.

`FlatPlanetFrame` adds 4096 to physical Y in space. Axes, inertial linear/angular velocities and
player view direction are unchanged. Both worlds sample the same physical finite-body field.
Transfer snapshots and represented pilots must remain within 100 km of the physical origin. Automatic
handoffs use distance to the reference body from above, beside or below, with 3000 m outward and
2000 m inward thresholds. Plot size, cargo and passenger limits still apply. External integrations may call
`SableFlightIntegration.transferService(server).begin(player, body, targetDimension)` on the server
thread. They must remain idle while the journal owns travel and reacquire the native ship by UUID
after readiness. Automatic handoffs need no controller or command.

## Supported boundary

The adapter accepts one independent ship with at most 25 occupied native plot chunks, a native
bounding volume of 65,536 blocks, and at most 64 blocks on each native axis. This includes a
52 x 22 x 15 freighter. Native bounds include empty interior space. The separate world AABB limit
is 112 m on every axis, allowing a supported hull to rotate without failing destination or journal
validation. An off-centre 64-block footprint may straddle five native chunk rows and columns.
The compressed and decoded journal payload remains limited to 16 MiB; larger inventories or
third-party metadata can still exceed that independent budget.

Prefer the original native plot address when free; otherwise choose an available address from
Sable's occupancy bitmap, including unloaded-ship reservations. A full destination rejects before
modifying the source. Persist the selected address in PREPARED, then recheck it before reconstruction;
a claimed slot cancels safely. Foreign ships are never moved to make room. Physical destination
obstructions still reject transfer. Destination terrain/nearby entities must be clear.
Other players may stay in either participating level.
Read-created empty plot chunks are omitted only after live proof of no blocks, block entities,
pending ticks, attached entities, auxiliary lights or chunk attachments. Meaningful chunks remain
subject to the 25-chunk journal limit. Native disk saves and journal schemas remain unchanged.
Old records remain readable; older builds can reject active larger-ship records, so finish active
transfers before downgrading. DONE receipts carry no replayable ship snapshot.

Connected/overlapping native chains, kinematic contraptions, more than one onboard player and
pending block/fluid ticks are rejected. Up to 32 native serializable entities can travel, including
a minecart and its player passenger. The manifest stores UUIDs, native entity NBT, explicit plot/world
coordinate ownership and mount edges. Cycles, duplicate identities and external mount references
are rejected. Plot-space positions follow the selected plot relocation; world-space positions follow
the frame translation. Non-player entity ticks are held during staging, and changed source entity
data cancels preparation. Players use their existing native player data, never an NBT clone.
After client ship tracking and teleport acknowledgment, passenger edges are restored with native
`startRiding`. Server GameTests exercise this with an inert connection; visual/client riding still
needs an interactive check. A modded entity must accept dimension changes and native serialization;
this does not certify every third-party entity or its external references.
Create Super Glue (`create:super_glue`) and Simulated Honey Glue (`simulated:honey_glue`) are the
supported metadata-entity exceptions: their NBT/UUID is captured and reconstructed
in the selected destination plot coordinates. Preflight also recognizes this exception in Sable's world-space
entity queries, which include projected plot entities. Glue outside the selected plot remains an obstruction.
Native entity chunks must finish loading before cleanup. Block-entity types are not allowlisted:
vanilla and modded blocks use native Sable/Minecraft serialization. Preflight checks registry identity;
staging checks that every block entity is reconstructed at its recorded position with its complete
saved payload. A real serialization or reconstruction failure cancels preparation while preserving
the authoritative source. The pinned creative thruster's transient connectivity rebuild flag remains
the existing narrow comparison exception; cargo and engine configuration must match.
Native dependency chains are checked; arbitrary third-party constraints created outside Sable's
reported actor connections remain unsupported. Native serialization does not establish the semantics
of external mod networks, world references or unsaved state.

## Authority and persistence

`ShipTransferJournal` writes version 7 compressed NBT records for new Earth and lunar transfers to
`<save>/data/orbitalis-transfers/<ship-uuid>.nbt`. A record contains transaction/ship/pilot UUIDs, source
side, native source/destination snapshots (including glue metadata), exact linear/angular velocities, pilot pose/motion, the
source's previous native save pointer, phase, orbital dimension and offline-pilot recovery flags. Unknown versions,
missing state, identity mismatches and invalid numeric state fail closed. Compressed and decompressed
records are bounded to 16 MiB. Native payloads remain tied to the pinned Sable serialization format;
future Sable/Orbitalis migrations must handle unfinished records before changing that format.
Version 4 requires explicit `surface_dimension=minecraft:overworld` and
`orbital_dimension=orbitalis:space`. The 4096-m Earth translation remains unchanged.
Version 7 freezes both surface routes at one celestial sample, including Earth spin. Versions 3–5 retain translation-only Earth recovery and version 6 retains its frozen lunar basis.
Version 6 requires `surface_dimension=orbitalis:moon` and a versioned frozen celestial profile/epoch.
It transports full rigid motion and validates recovery against that persisted sample.
Active version-3/4 Earth records remain readable; version 4 adds optional pilots and entity/mount manifests.
Version 5 extends Earth physical coordinate bounds for edge/underside flight. Version 6 adds the lunar route.

The retired `flight_test`, `orbit_test` and `space_test` dimensions are no longer registered. Their
save directories are not deleted or converted. Legacy version-1/2 journals and version-3/4 diagnostic
pairs are recognized only for retirement: a DONE receipt with no pending pilot is ignored without
rewriting the file. An unfinished transaction or pending pilot fails closed with an explicit recovery
message. Restore a backup and finish recovery using the previous version before upgrading; never
rename an old dimension or edit its journal into the active pair. Unknown routes/versions remain errors.

Journal compression, reads and atomic file replacement/fsync run on one dedicated worker. Only copied
NBT crosses threads. Minecraft world, player, plot and native storage calls remain on the server thread.
Native physics in all three managed levels is paused while a transaction is active. Existing pause states
are restored afterward. Player interactions are blocked during the operation and source content/pilot
position are revalidated after asynchronous preparation. Block-entity ticks in the held source/staged
plot chunks are suspended by the loader's Minecraft ticker hook. This includes persisted engine counters;
payload comparison preserves cargo and configuration. Block entities are matched by plot coordinates because
Sable serializes an unordered position set; list order carries no meaning. Missing, extra or duplicate
positions and NBT field changes reject reconstruction by default. With Propulsion installed, its
optional adapter normalizes validated native reconstruction flags in comparison copies only:
`UpdateConnectivity` for creative thrusters, liquid thruster tank animation `Level.Force`, and
`NeedsSpeedUpdate` for the pinned portable generator, simple kinetic and mechanical pump types.
Native loading re-arms these work requests; snapshots and live destination flags remain unchanged.
Fuel quantities, fractional drain accumulators, coal inventories, burn clocks, speed, network/source
references and all other payload fields remain exact. Without the adapter, comparison remains strict.
A payload rejection identifies the
block type, plot position and changed fields. Other chunks and clients are unaffected by that hook.
Ordinary scheduled/random block ticks are not globally stopped; a changed payload still cancels preparation.
Cancellation reports distinguish block-data changes, native save-pointer changes and pilot movement.
Transfer-specific native loading tickets and block-entity tick leases are released on completion.

1. `PREPARED`: the source remains authoritative. A full durable snapshot precedes staging. Where
   source-world entity data is required, warm its now-stationary chunk area and repeat preflight before
   reconstruction; a fast ship must not outrun this load. Objects-mode vacuum omits fixed-terrain
   readiness, while plot and explicit world-space passenger/recovery data still load normally. Reconstruct
   the destination with the same ship UUID and verify block/cargo data. Restore exact motion separately
   from Sable's save/load retention and small-velocity thresholds. Preparation failures retain the source.
2. `COMMITTED`: durable destination authority precedes deleting the source and moving the pilot. Native
   Sable owns both reconstruction and removal; no direct edits to its region files or copied implementation
   are used. Source removal happens before dimension travel because Sable's tracking-removal packet carries
   plot coordinates without a dimension identifier. Once native destination tracking has queued the complete
   ship bundle, a second teleport places the pilot back on the recorded deck position. Physics and block-entity
   ticks remain paused until vanilla acknowledges that teleport and Sable reports the pilot attached to the
   destination ship. The acknowledgment follows the ship bundle on TCP; no new network payload is introduced.
   Each readiness phase is bounded to 200 server ticks. An unavailable pilot or timeout retains COMMITTED
   destination authority and paused physics for reconciliation. The same barrier protects recovery/login handoffs.
   A native checkpoint calls Sable's holding-map `saveAll` (the same entry point as its ServerLevel
   save hook), flushes its storage and saves allocation/ticket SavedData plus players. It verifies the
   destination's native saved identity and cargo before completion. Ordinary terrain is unchanged by
   a handoff and remains under Minecraft's regular save lifecycle; the handoff does not synchronously
   flush every vanilla chunk visited along an orbit. These native checkpoint APIs still require the
   server thread. This prototype does not claim a latency suitable for seamless flight.
3. `DONE`: the checkpoint is complete. Replace payload snapshots with a small receipt so a stale cargo
   backup cannot rewind normal gameplay. Normal ship persistence returns entirely to Minecraft/Sable.
   The journal is an authority/recovery record, not a second continuously updated ship simulation.

At startup an unfinished record selects the winner by phase. Remove staged/stale copies, reconstruct
that authoritative snapshot, checkpoint and finish the record. Recovery looks at the frozen snapshot
anchor and the recorded prior native storage pointer, covering a ship saved before or during staging.
A crash during the transaction rolls the ship back to that transaction snapshot; it does not replay later
ordinary gameplay. A pilot who is offline follows the selected winner on login; only pose/motion is
restored, never a copied player inventory. The pending-login flag remains durable until reconciliation.
The route's supported flight worlds stay paused and the recovered ship stays loaded until that pilot logs in, keeping
the recovery anchor stable. This first prototype has no offline flight mode; ordinary block/entity simulation continues, but native construction physics and interactions in the
participating Overworld are held during this bounded recovery. A missing completed native checkpoint is an error, never an excuse to replay an old payload.
An unreadable journal or uncertain I/O failure retains paused flight physics and stops further
transfers for inspection/restart, instead of guessing ownership. Preserve the journal when investigating.

Plot relocation shifts the serialized local rotation point, absolute block-entity x/z and attached
entity `Pos`, plus the pinned Create link's absolute `LastKnownPosition` and Propulsion 1.1.5
vector engines' four directional `*LastKnownPosition` addresses. Pinned Create pipe/pump/valve
open ends also move their `Location.Pos` owner address after verifying it matches the source block
and connection face. Their fluid, flow, pressure and direction remain exact. Frequencies remain unchanged. Physical world pose/bounds,
orientation, exact velocities, ship/entity UUIDs and payloads
remain unchanged apart from the existing world-frame height translation. Chunk keys are native
plot-relative coordinates. Pinned Super Glue/Honey Glue `From`/`To` bounds and Propulsion controller
offsets are relative, so they remain exact. Other saved fields are retained verbatim. Mod-specific
absolute references beyond these native coordinates may require an integration adapter; there is no
generic recursive rewrite of arbitrary NBT integers. Exact payload reconstruction detects data changes,
not the semantic validity of every third-party reference.
Active version-3/4/5/6 journals store independent source and destination plot snapshots; recovery uses
each recorded address. Plot relocation requires no schema change.

## Evidence and remaining work

Native GameTests exercise the Overworld/space round trip using a rotated ship, nonzero small linear/angular velocity,
a chest and pilot pose, relocation around loaded/unloaded foreign ships on outbound/return, full-plot
rejection, PREPARED rollback, COMMITTED recovery across unequal plot addresses with a stale
occupancy bitmap, offline pilot
reconciliation and preservation of post-DONE cargo changes. It also checks unordered block-entity
comparison, rejection of cargo/type/position/duplicate changes and the narrowly scoped engine work-flag exception.
The inert test pilot models delayed ship delivery and deck contact, handles the actual vanilla teleport
acknowledgment packet and exercises the loader accessor. It checks that physics stays paused during both
waits and that source removal precedes world travel. This is server-side evidence, not an observed client login.
An isolated headless flight-consumer probe on 2026-10-15 reconstructed a copy of a saved player ship
with its actual Create/Propulsion/Simulated block entities and three Honey Glue entities, then completed
surface-to-orbit and return transactions with cargo checks. This reproduced the unordered-list and
engine-connectivity-flag failures before their fixes; it does not establish client rendering or control continuity.
Retirement tests verify that completed old receipts remain untouched, unfinished old records are
rejected, and unknown pairs fail closed. Core tests cover the fixed-frame round trip
and continuous gravitational field. A synthetic interrupted journal is not a power-loss/fsync fault test
or a full separate-JVM restart. The Sable-only GameTest does not load Create and therefore does not verify actual Super Glue NBT
round trips. The separate consumer mission forces an unloaded destination-slot collision and carries
an unpowered native Redstone Link, Super Glue and Honey Glue through both handoffs, checking glue
identity/plot positions and native engine flight through orbital insertion and return/landing. The link
fixture is installed after its neighbours without creating scheduled ticks; the production pending-tick
restriction remains unchanged. Interactive Propulsion/glue operation, packet ordering, cockpit continuity,
second observers and frame-time stalls need their own client evidence. Scheduled ticks, arbitrary
passenger graphs, connected ships and global surface mapping remain later extensions.

Journal v4 retains active v3 explicit routes; retired diagnostics follow the retirement policy above. A missing pilot is
valid only in v4 and cannot have a pending-pilot receipt. Source/destination passenger manifests
join the same PREPARED/COMMITTED authority decision as the ship. Recovery removes both entity
copies before reconstructing the winner and its mount graph. DONE strips entity payloads as well
as ship cargo: receipts never become a permanent vehicle/inventory backup. Pending-player recovery
retains the existing paused-anchor behavior until the player returns; general offline passenger
flight and multiple onboard players are not implemented.

For travelling entities, the checkpoint includes vanilla entity storage before the player save and
DONE. A narrow `ServerLevelEntityCheckpointMixin` exposes the native entity-only save barrier; it
does not change entity serialization or flush all visited terrain chunks. Mounted player vehicles
retain vanilla's player/RootVehicle ownership rules. Sable may create a LoginPoint during player
saving, so SavedData is flushed again afterwards. Source/losing entity copies use
`RemovalReason.CHANGED_DIMENSION`, which avoids the inventory drops caused by `discard()` on
container vehicles. These native save barriers run on the server thread and can still pause a busy
world; seamless/asynchronous native entity checkpoints are not claimed.

Transfer stage costs are logged as `ORBITALIS_TRANSFER_TIMING`, including asynchronous journal writes,
native checkpoints and total paused duration. ETA-based terrain preparation does not remove this
transaction's physics pause or prove seamless client rendering. Live player handoff preserves the
controlling client's captured velocity through a bounded custom payload; durable recovery instead
uses the recorded server velocity. The fixed +4096 frame and passenger/checkpoint layout are retained; version-five records admit edge/underside positions.

Block-entity comparison treats only an absent root `NeoForgeData` and an empty compound at that
key as equivalent. NeoForge can allocate this optional container during a metadata lookup without
changing gameplay data. This rule applies to both staging checks and native reconstruction, including
older journal snapshots. Saved payloads and live block entities are never rewritten by comparison.
Nonempty metadata, malformed tag types, nested cargo tags, coordinates, fuel and terrain remain exact.

Player checkpoint state may carry the optional byte `ship_relative_motion`. Sable deck contact or a
plot-owned mount marks this at capture: native deck transport is separate from player
`deltaMovement`. Such motion rotates into the destination basis without adding frame transport a
second time, on both server restoration and the existing client motion payload. Free-flight player
motion still uses the full inertial transform. Older states without this field retain their original
absolute-motion interpretation; existing journal versions and packet schemas are unchanged.

A live player snapshot also records optional `body_bounds` (center offsets `cx/cy/cz` and positive
half extents `hx/hy/hz`, all finite and bounded to 16 blocks) from the server-owned native AABB.
For an unmounted world-space deck player, chart placement transforms the box center and adjusts
along the transformed hull normal by the difference in the upright box support radii. This keeps
the same deck clearance when vanilla keeps its collision box upright in the destination chart.
Transforming only the old foot point can put the box through a rotated floor. Relative walking
motion and look direction use the existing frame transform; no continuous player force is added.
Plot-owned/mounted players keep native mount placement. Old snapshots without bounds retain their
existing foot-point interpretation. The optional data is validated in both passenger and pilot
journal readers; journal and network versions are unchanged.
