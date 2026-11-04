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

/** Bounded native cargo and rotation-safe world bounds shared by live and persisted transfers. */
object ShipTransferSize {
    const val MAX_NATIVE_AXIS = 64L
    const val MAX_BOUNDING_VOLUME = 65_536L

    // An off-centre 64-block footprint can touch five chunk rows and columns.
    const val MAX_OCCUPIED_CHUNKS = 25

    // A rotated 64-cube has an axis-aligned extent below 64 * sqrt(3).
    const val MAX_WORLD_AXIS = 112.0

    fun acceptsNativeSize(
        width: Long,
        height: Long,
        depth: Long,
    ): Boolean =
        listOf(width, height, depth).all { it in 1..MAX_NATIVE_AXIS } &&
            width * height * depth <= MAX_BOUNDING_VOLUME

    fun acceptsWorldSize(
        width: Double,
        height: Double,
        depth: Double,
    ): Boolean = listOf(width, height, depth).all { it.isFinite() && it >= 0.0 && it <= MAX_WORLD_AXIS }
}
