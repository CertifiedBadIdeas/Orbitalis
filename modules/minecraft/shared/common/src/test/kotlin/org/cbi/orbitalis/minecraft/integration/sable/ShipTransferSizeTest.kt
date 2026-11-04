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

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ShipTransferSizeTest {
    @Test fun acceptsFreighterAndLegacyCraft() {
        assertTrue(ShipTransferSize.acceptsNativeSize(22, 15, 52))
        assertTrue(ShipTransferSize.acceptsNativeSize(16, 16, 16))
        assertTrue(ShipTransferSize.acceptsNativeSize(64, 16, 64))
        assertTrue(ShipTransferSize.acceptsNativeSize(1, 1, 1))
    }

    @Test fun rejectsOversizedEmptyInvertedAndOverflowingNativeBounds() {
        for (axis in listOf(0L, -1L, 65L, Long.MAX_VALUE, Long.MIN_VALUE)) {
            assertFalse(ShipTransferSize.acceptsNativeSize(axis, 1, 1))
            assertFalse(ShipTransferSize.acceptsNativeSize(1, axis, 1))
            assertFalse(ShipTransferSize.acceptsNativeSize(1, 1, axis))
        }
        assertFalse(ShipTransferSize.acceptsNativeSize(64, 17, 64))
    }

    @Test fun worldBoundsAllowRotatedCraftAndRejectUnboundedCoordinates() {
        val diagonal = 64.0 * sqrt(3.0)
        assertTrue(ShipTransferSize.acceptsWorldSize(diagonal, diagonal, diagonal))
        for (axis in listOf(-1.0, 113.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFalse(ShipTransferSize.acceptsWorldSize(axis, 15.0, 52.0))
            assertFalse(ShipTransferSize.acceptsWorldSize(22.0, axis, 52.0))
            assertFalse(ShipTransferSize.acceptsWorldSize(22.0, 15.0, axis))
        }
    }
}
