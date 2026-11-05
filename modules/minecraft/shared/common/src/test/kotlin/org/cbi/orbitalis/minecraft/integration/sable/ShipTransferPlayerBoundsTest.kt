/*
 * The Orbitalis Developers
 *
 * Copyright 2026 Vsevolod Petrov (lazyhat)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.cbi.orbitalis.minecraft.integration.sable

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import org.joml.Quaterniond
import org.joml.Vector3d
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ShipTransferPlayerBoundsTest {
    private fun state() =
        CompoundTag().apply {
            putDouble("x", 0.0)
            putDouble("y", 0.0)
            putDouble("z", 0.0)
            putDouble("yaw", 0.0)
            putDouble("pitch", 0.0)
            putDouble("vx", 0.0)
            putDouble("vy", -0.007)
            putDouble("vz", 0.0)
            putBoolean("ship_relative_motion", true)
            put(
                "body_bounds",
                CompoundTag().apply {
                    putDouble("cx", 0.0)
                    putDouble("cy", 0.9)
                    putDouble("cz", 0.0)
                    putDouble("hx", 0.3)
                    putDouble("hy", 0.9)
                    putDouble("hz", 0.3)
                },
            )
        }

    private fun position(state: CompoundTag) = Vector3d(state.getDouble("x"), state.getDouble("y"), state.getDouble("z"))

    // The lowest point of the world-upright player box measured above the rotated deck plane.
    private fun gap(
        state: CompoundTag,
        normal: Vector3d,
    ): Double {
        val center = position(state).add(0.0, 0.9, 0.0)
        return center.dot(normal) - abs(normal.x) * 0.3 - abs(normal.y) * 0.9 - abs(normal.z) * 0.3
    }

    @Test fun capturedRotatingEarthHandoffDoesNotPutPlayerBoxThroughFloor() {
        val source = state()
        // Actual native receipt: source up ~Y, destination up=(0.653,-0.758,0.001).
        val orientation = Quaterniond().rotationZ(-2.430309)
        val normal = orientation.transform(Vector3d(0.0, 1.0, 0.0))
        val legacy = source.copy()
        assertTrue(gap(legacy, normal) < -1.5, "The captured geometry must reproduce a box below its supporting deck")
        val moved = legacy.copy()
        ShipTransferPlayerBounds.rebase(source, moved, Quaterniond(), orientation)
        assertTrue(abs(gap(moved, normal)) < 1e-10, "Player support plane changed during chart rotation")
        assertEquals(source.getDouble("vy"), moved.getDouble("vy"))
        assertEquals(state(), source)
    }

    @Test fun supportGapAndTangentialCenterSurviveEveryFrameAngleAndRoundTrip() {
        for (angle in listOf(0.0, PI / 6, PI / 2, 2.0, PI, 4.0, 2 * PI)) {
            val source = state()
            val orientation = Quaterniond().rotationZ(angle)
            val normal = orientation.transform(Vector3d(0.0, 1.0, 0.0))
            val moved = source.copy()
            ShipTransferPlayerBounds.rebase(source, moved, Quaterniond(), orientation)
            assertTrue(abs(gap(moved, normal)) < 1e-10, "Deck gap changed at $angle")
            val tangent = orientation.transform(Vector3d(1.0, 0.0, 0.0))
            assertTrue(abs(position(moved).add(0.0, 0.9, 0.0).dot(tangent)) < 1e-10, "Contact moved along the deck at $angle")
            val returned = moved.copy()
            val originalPoint = orientation.transformInverse(position(moved))
            returned.putDouble("x", originalPoint.x)
            returned.putDouble("y", originalPoint.y)
            returned.putDouble("z", originalPoint.z)
            ShipTransferPlayerBounds.rebase(moved, returned, orientation, Quaterniond())
            assertTrue(position(returned).length() < 1e-10, "Roundtrip moved the player at $angle")
        }
    }

    @Test fun legacyAndFreePlayerPlacementRemainUnchanged() {
        for (source in listOf(state().apply { remove("body_bounds") }, state().apply { putBoolean("ship_relative_motion", false) })) {
            val moved = source.copy()
            ShipTransferPlayerBounds.rebase(source, moved, Quaterniond(), Quaterniond().rotationZ(PI))
            assertEquals(source, moved)
        }
    }

    @Test fun passengerManifestValidatesOptionalBoundsAndStillAcceptsLegacyState() {
        fun manifest(state: CompoundTag) =
            ListTag().apply {
                add(
                    CompoundTag().apply {
                        putUUID("uuid", UUID.randomUUID())
                        putBoolean("player", true)
                        putBoolean("plot", false)
                        put("state", state)
                    },
                )
            }
        ShipTransferPassengers.validate(manifest(state()))
        ShipTransferPassengers.validate(manifest(state().apply { remove("body_bounds") }))
        assertFailsWith<IllegalArgumentException> {
            ShipTransferPassengers.validate(manifest(state().apply { getCompound("body_bounds").remove("hy") }))
        }
    }

    @Test fun invalidBoundsFailClosedWhileLegacyStateStillLoads() {
        ShipTransferPlayerBounds.validate(CompoundTag())
        val malformed =
            listOf(
                state().apply { putString("body_bounds", "wrong") },
                state().apply { getCompound("body_bounds").remove("hy") },
                state().apply { getCompound("body_bounds").putDouble("hy", 0.0) },
                state().apply { getCompound("body_bounds").putDouble("hx", Double.NaN) },
                state().apply { getCompound("body_bounds").putDouble("cz", 17.0) },
            )
        for (source in malformed) assertFailsWith<IllegalArgumentException> { ShipTransferPlayerBounds.validate(source) }
    }
}
