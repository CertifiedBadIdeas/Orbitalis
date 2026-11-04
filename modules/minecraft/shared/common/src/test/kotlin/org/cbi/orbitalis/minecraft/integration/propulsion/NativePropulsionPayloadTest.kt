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

package org.cbi.orbitalis.minecraft.integration.propulsion

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class NativePropulsionPayloadTest {
    private fun motor() =
        CompoundTag().apply {
            putString("id", "create:motor")
            putFloat("Speed", 256f)
            putInt("ScrollValue", 256)
            put("Network", CompoundTag().apply { putLong("Id", 42) })
        }

    @Test fun rebuiltMotorMayRequestNativeKineticAttachmentWithoutChangingSavedPayloads() {
        val original = motor()
        val rebuilt = original.copy().apply { putBoolean("NeedsSpeedUpdate", true) }
        val before = rebuilt.copy()
        assertEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(rebuilt))
        assertEquals(before, rebuilt)
        for (changed in listOf(
            original.copy().apply { putInt("ScrollValue", -256) },
            original.copy().apply { putFloat("Speed", 0f) },
            original.copy().apply { getCompound("Network").putLong("Id", 43) },
        )) {
            assertNotEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(changed))
        }
    }

    @Test fun rebuiltStirlingRetainsNativeDriveState() {
        val original =
            motor().apply {
                putString("id", "createpropulsion:stirling_engine_block_entity")
                putInt("activeTicks", 40)
                putBoolean("isPowered", true)
                putBoolean("computerActive", false)
            }
        val rebuilt = original.copy().apply { putBoolean("NeedsSpeedUpdate", true) }
        val before = rebuilt.copy()
        assertEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(rebuilt))
        assertEquals(before, rebuilt)
        for (changed in listOf(
            original.copy().apply { putInt("activeTicks", 39) },
            original.copy().apply { putBoolean("isPowered", false) },
            original.copy().apply { putBoolean("computerActive", true) },
            original.copy().apply { putInt("ScrollValue", -256) },
            original.copy().apply { putFloat("Speed", 0f) },
            original.copy().apply { getCompound("Network").putLong("Id", 43) },
        )) {
            assertNotEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(changed))
        }
        assertFailsWith<IllegalStateException> {
            NativePropulsionPayload.forComparison(original.copy().apply { putBoolean("NeedsSpeedUpdate", false) })
        }
    }

    @Test fun liquidTankAnimationRebuildKeepsFiniteFuelAndDriveValuesExact() {
        for (type in listOf("createpropulsion:thruster_block_entity", "createpropulsion:liquid_burner_block_entity")) {
            val original =
                CompoundTag().apply {
                    putString("id", type)
                    put(
                        "Tanks",
                        ListTag().apply {
                            add(
                                CompoundTag().apply {
                                    put(
                                        "Level",
                                        CompoundTag().apply {
                                            putFloat("Speed", 0.25f)
                                            putFloat("Target", 1f)
                                            putFloat("Value", 1f)
                                        },
                                    )
                                    put(
                                        "TankContent",
                                        CompoundTag().apply {
                                            put(
                                                "Fluid",
                                                CompoundTag().apply {
                                                    putInt("amount", 200)
                                                    putString("id", "createpropulsion:turpentine")
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        },
                    )
                }
            val rebuilt = original.copy().apply { getList("Tanks", 10).getCompound(0).getCompound("Level").putBoolean("Force", true) }
            val before = rebuilt.copy()
            assertEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(rebuilt))
            assertEquals(before, rebuilt)
            for (changed in listOf(
                original.copy().apply {
                    getList(
                        "Tanks",
                        10,
                    ).getCompound(0).getCompound("TankContent").getCompound("Fluid").putInt("amount", 201)
                },
                original.copy().apply {
                    getList("Tanks", 10)
                        .getCompound(0)
                        .getCompound("TankContent")
                        .getCompound("Fluid")
                        .putString("id", "minecraft:water")
                },
                original.copy().apply { getList("Tanks", 10).getCompound(0).getCompound("Level").putFloat("Value", 0.5f) },
                original.copy().apply { getList("Tanks", 10).getCompound(0).getCompound("Level").putFloat("Target", 0.5f) },
                original.copy().apply { getList("Tanks", 10).getCompound(0).getCompound("Level").putFloat("Speed", 0.5f) },
            )) {
                assertNotEquals(NativePropulsionPayload.forComparison(original), NativePropulsionPayload.forComparison(changed))
            }
            assertFailsWith<IllegalStateException> {
                NativePropulsionPayload.forComparison(
                    original.copy().apply {
                        getList("Tanks", 10).getCompound(0).getCompound("Level").putBoolean("Force", false)
                    },
                )
            }
        }
    }

    @Test fun malformedOrUnrelatedWorkFlagsAreNotSilentlyDiscarded() {
        for (malformed in listOf(
            motor().apply { putString("NeedsSpeedUpdate", "true") },
            motor().apply { putBoolean("NeedsSpeedUpdate", false) },
        )) {
            assertFailsWith<IllegalStateException> { NativePropulsionPayload.forComparison(malformed) }
        }
        val unrelated =
            motor().apply {
                putString("id", "other:motor")
                putBoolean("NeedsSpeedUpdate", true)
            }
        assertEquals(unrelated, NativePropulsionPayload.forComparison(unrelated))
    }
}
