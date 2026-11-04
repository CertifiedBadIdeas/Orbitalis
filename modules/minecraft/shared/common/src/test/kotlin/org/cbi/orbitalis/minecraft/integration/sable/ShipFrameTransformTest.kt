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
import net.minecraft.world.level.Level
import org.cbi.orbitalis.core.orbit.SolarSystemProfile
import org.cbi.orbitalis.core.orbit.SurfaceFlightFrames
import org.cbi.orbitalis.core.planet.CartesianState
import org.cbi.orbitalis.core.planet.Vector3
import org.cbi.orbitalis.minecraft.flight.CelestialFlight
import org.cbi.orbitalis.minecraft.flight.FlatPlanetSpace
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ShipFrameTransformTest {
    private val sample = CelestialFlight(SurfaceFlightFrames(SolarSystemProfile(11.0, earthSpinEpochTick = 0L), 34718L))
    private val outbound = ShipFrameTransform(sample, Level.OVERWORLD, FlatPlanetSpace.SPACE)
    private val inbound = ShipFrameTransform(sample, FlatPlanetSpace.SPACE, Level.OVERWORLD)

    private fun state(velocity: Vector3) =
        CompoundTag().apply {
            putDouble("x", -38.0)
            putDouble("y", 3066.7)
            putDouble("z", 106.3)
            putDouble("vx", velocity.x)
            putDouble("vy", velocity.y)
            putDouble("vz", velocity.z)
            putDouble("yaw", 180.0)
            putDouble("pitch", 20.0)
        }

    private fun velocity(tag: CompoundTag) = Vector3(tag.getDouble("vx"), tag.getDouble("vy"), tag.getDouble("vz"))

    @Test fun stationaryDeckPassengerReceivesNoTransportImpulse() {
        val source = state(Vector3.ZERO).apply { putBoolean("ship_relative_motion", true) }
        val moved = outbound.player(source)
        assertEquals(Vector3.ZERO, velocity(moved))
        val returned = inbound.player(moved)
        assertEquals(Vector3.ZERO, velocity(returned))
        assertTrue(returned.getBoolean("ship_relative_motion"))
        assertTrue(
            (Vector3(returned.getDouble("x"), returned.getDouble("y"), returned.getDouble("z")) - Vector3(-38.0, 3066.7, 106.3)).length() <
                1e-8,
        )
    }

    @Test fun deckWalkingMotionRotatesWithoutAddingFrameVelocity() {
        val motion = Vector3(0.13, -0.007, -0.21)
        val source = state(motion).apply { putBoolean("ship_relative_motion", true) }
        val moved = outbound.player(source)
        val expected = sample.direction(motion, Level.OVERWORLD, FlatPlanetSpace.SPACE)
        assertTrue((velocity(moved) - expected).length() < 1e-10)
        assertTrue((velocity(inbound.player(moved)) - motion).length() < 1e-10)
    }

    @Test fun legacyAndFreePlayerMotionRetainsFullFrameTransport() {
        for (explicit in listOf(false, true)) {
            val source = state(Vector3.ZERO)
            if (explicit) source.putBoolean("ship_relative_motion", false)
            val moved = outbound.player(source)
            val expected =
                sample.state(CartesianState(Vector3(-38.0, 3066.7, 106.3), Vector3.ZERO), Level.OVERWORLD, FlatPlanetSpace.SPACE).velocity *
                    0.05
            assertTrue(expected.length() > 0.1)
            assertTrue((velocity(moved) - expected).length() < 1e-10)
        }
    }

    @Test fun passengerValidationRejectsMalformedMotionOwnership() {
        val entry =
            CompoundTag().apply {
                putUUID("uuid", UUID.randomUUID())
                putBoolean("player", true)
                putBoolean("plot", false)
                put("state", state(Vector3.ZERO).apply { putString("ship_relative_motion", "true") })
            }
        assertFailsWith<IllegalArgumentException> { ShipTransferPassengers.validate(ListTag().apply { add(entry) }) }
    }
}
