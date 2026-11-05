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
import net.minecraft.world.entity.Entity
import org.joml.Quaterniond
import org.joml.Quaterniondc
import org.joml.Vector3d
import kotlin.math.abs

/** Vanilla's player box stays upright in each chart; preserve its native deck support plane. */
internal object ShipTransferPlayerBounds {
    private val fields = listOf("cx", "cy", "cz", "hx", "hy", "hz")

    fun capture(player: Entity): CompoundTag {
        val box = player.boundingBox
        val center = box.center
        return CompoundTag().apply {
            putDouble("cx", center.x - player.x)
            putDouble("cy", center.y - player.y)
            putDouble("cz", center.z - player.z)
            putDouble("hx", box.xsize / 2.0)
            putDouble("hy", box.ysize / 2.0)
            putDouble("hz", box.zsize / 2.0)
        }
    }

    fun validate(state: CompoundTag) {
        if (!state.contains("body_bounds")) return
        require(state.contains("body_bounds", 10)) { "Invalid player body bounds" }
        val box = state.getCompound("body_bounds")
        require(fields.all { box.contains(it, 99) && box.getDouble(it).isFinite() && abs(box.getDouble(it)) <= 16.0 }) {
            "Invalid player body bounds"
        }
        require(listOf("hx", "hy", "hz").all { box.getDouble(it) > 0.0 }) { "Empty player body bounds" }
    }

    /** Adjust an already transformed foot point only for an unmounted, world-space deck player. */
    fun rebase(
        state: CompoundTag,
        destination: CompoundTag,
        sourceOrientation: Quaterniondc,
        destinationOrientation: Quaterniondc,
    ) {
        validate(state)
        if (!state.getBoolean("ship_relative_motion") || !state.contains("body_bounds")) return
        val box = state.getCompound("body_bounds")
        val offset = Vector3d(box.getDouble("cx"), box.getDouble("cy"), box.getDouble("cz"))
        val sourceNormal = sourceOrientation.transform(Vector3d(0.0, 1.0, 0.0)).normalize()
        val destinationNormal = destinationOrientation.transform(Vector3d(0.0, 1.0, 0.0)).normalize()

        fun support(normal: Vector3d): Double =
            abs(normal.x) * box.getDouble("hx") +
                abs(normal.y) * box.getDouble("hy") + abs(normal.z) * box.getDouble("hz")
        val rotation = Quaterniond(destinationOrientation).mul(Quaterniond(sourceOrientation).conjugate()).normalize()
        val adjustment =
            rotation
                .transform(Vector3d(offset))
                .sub(offset)
                .fma(support(destinationNormal) - support(sourceNormal), destinationNormal)
        destination.putDouble("x", destination.getDouble("x") + adjustment.x)
        destination.putDouble("y", destination.getDouble("y") + adjustment.y)
        destination.putDouble("z", destination.getDouble("z") + adjustment.z)
    }
}
