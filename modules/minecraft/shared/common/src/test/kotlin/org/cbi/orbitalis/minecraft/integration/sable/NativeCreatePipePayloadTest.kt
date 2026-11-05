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
import net.minecraft.nbt.FloatTag
import net.minecraft.nbt.ListTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class NativeCreatePipePayloadTest {
    private fun pipe(id: String = "create:fluid_pipe") =
        CompoundTag().apply {
            putString("id", id)
            putInt("x", 120)
            putInt("y", 127)
            putInt("z", 240)
            put(
                "north",
                CompoundTag().apply {
                    put(
                        "Pressure",
                        ListTag().apply {
                            add(FloatTag.valueOf(0f))
                            add(FloatTag.valueOf(25.6f))
                        },
                    )
                    put(
                        "Flow",
                        CompoundTag().apply {
                            putBoolean("In", false)
                            put(
                                "Fluid",
                                CompoundTag().apply {
                                    putString("id", "createpropulsion:turpentine")
                                    putInt("amount", 1)
                                },
                            )
                        },
                    )
                    put(
                        "OpenEnd",
                        CompoundTag().apply {
                            putBoolean("Pulling", false)
                            put(
                                "Location",
                                CompoundTag().apply {
                                    putString("Face", "NORTH")
                                    putIntArray("Pos", intArrayOf(120, 127, 240))
                                },
                            )
                            put(
                                "Fluid",
                                CompoundTag().apply {
                                    putString("id", "minecraft:water")
                                    putInt("amount", 750)
                                },
                            )
                        },
                    )
                },
            )
        }

    @Test fun relocatedOpenEndsKeepEveryFluidAndFlowField() {
        for (id in listOf(
            "create:fluid_pipe",
            "create:encased_fluid_pipe",
            "create:glass_fluid_pipe",
            "create:mechanical_pump",
            "create:smart_fluid_pipe",
            "create:fluid_valve",
        )) {
            val original = pipe(id)
            val moved = original.copy()
            NativeCreatePipePayload.relocate(moved, 2048, -4096)
            val expected =
                original.copy().apply {
                    getCompound("north").getCompound("OpenEnd").getCompound("Location").putIntArray("Pos", intArrayOf(2168, 127, -3856))
                }
            assertEquals(expected, moved)
            assertEquals(pipe(id), original)
        }
    }

    @Test fun noRelocationAndUnrelatedPayloadsRemainExact() {
        val pipe = pipe()
        val original = pipe.copy()
        NativeCreatePipePayload.relocate(pipe, 0, 0)
        assertEquals(original, pipe)
        val other = pipe("test:pipe")
        val unchanged = other.copy()
        NativeCreatePipePayload.relocate(other, 100, 200)
        assertEquals(unchanged, other)
    }

    @Test fun malformedOrForeignOpenEndLocationsAreRejected() {
        val cases =
            listOf(
                pipe().apply { getCompound("north").putString("OpenEnd", "invalid") },
                pipe().apply { getCompound("north").getCompound("OpenEnd").remove("Location") },
                pipe().apply { getCompound("north").getCompound("OpenEnd").getCompound("Location").putIntArray("Pos", intArrayOf(1, 2)) },
                pipe().apply {
                    getCompound(
                        "north",
                    ).getCompound("OpenEnd").getCompound("Location").putIntArray("Pos", intArrayOf(121, 127, 240))
                },
                pipe().apply { getCompound("north").getCompound("OpenEnd").getCompound("Location").putString("Face", "SOUTH") },
            )
        for (payload in cases) assertFailsWith<IllegalArgumentException> { NativeCreatePipePayload.relocate(payload, 1, 2) }
    }
}
