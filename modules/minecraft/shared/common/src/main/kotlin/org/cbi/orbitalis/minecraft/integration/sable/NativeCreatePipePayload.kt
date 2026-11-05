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

/** Pinned Create 6 open ends serialize their owning pipe's absolute BlockFace address. */
internal object NativeCreatePipePayload {
    private val types =
        setOf(
            "create:fluid_pipe",
            "create:encased_fluid_pipe",
            "create:glass_fluid_pipe",
            "create:mechanical_pump",
            "create:smart_fluid_pipe",
            "create:fluid_valve",
        )
    private val faces = listOf("down", "up", "north", "south", "west", "east")

    /** Mutates only the already copied destination payload; fluid, pressure and flow stay exact. */
    fun relocate(
        payload: CompoundTag,
        dx: Int,
        dz: Int,
    ) {
        if (payload.getString("id") !in types) return
        for (face in faces) {
            val connection = payload.getCompound(face)
            if (!connection.contains("OpenEnd")) continue
            require(connection.contains("OpenEnd", 10)) { "Invalid native pipe open end" }
            val location = connection.getCompound("OpenEnd").getCompound("Location")
            val owner = location.getIntArray("Pos")
            require(
                owner.size == 3 && owner[0] == payload.getInt("x") && owner[1] == payload.getInt("y") &&
                    owner[2] == payload.getInt("z") && location.getString("Face") == face.uppercase(),
            ) {
                "Native pipe open end does not match its owning block and face"
            }
            location.putIntArray("Pos", intArrayOf(Math.addExact(owner[0], dx), owner[1], Math.addExact(owner[2], dz)))
        }
    }
}
