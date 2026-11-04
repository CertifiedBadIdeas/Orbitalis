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

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer
import dev.ryanhcode.sable.sublevel.ServerSubLevel
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.chunk.PalettedContainer

/** Participant ownership includes attachments on ordinary blocks, not only block entities. */
internal object ShipTransferBlocks {
    // Match the pinned native ServerLevelPlot producer. The receipt already owns these states;
    // recovery must not infer source membership from whichever live copy survived a crash.
    private val statesCodec by lazy {
        PalettedContainer.codecRW(
            Block.BLOCK_STATE_REGISTRY,
            net.minecraft.world.level.block.state.BlockState.CODEC,
            PalettedContainer.Strategy.SECTION_STATES,
            Blocks.AIR.defaultBlockState(),
        )
    }

    fun live(body: ServerSubLevel): Set<BlockPos> {
        val positions = linkedSetOf<BlockPos>()
        for (holder in body.plot.loadedChunks) {
            for ((index, section) in holder.chunk.sections.withIndex()) {
                if (section.hasOnlyAir()) continue
                val y = body.level.getSectionYFromSectionIndex(index) shl 4
                for (x in 0..15) {
                    for (dy in 0..15) {
                        for (z in 0..15) {
                            if (!section.getBlockState(x, dy, z).isAir) {
                                positions.add(BlockPos(holder.pos.minBlockX + x, y + dy, holder.pos.minBlockZ + z))
                                require(positions.size <= ShipTransferSize.MAX_BOUNDING_VOLUME) { "Too many transfer blocks" }
                            }
                        }
                    }
                }
            }
        }
        return bounded(positions)
    }

    fun captured(
        snapshot: CompoundTag,
        level: ServerLevel,
    ): Set<BlockPos> {
        val container = checkNotNull(SubLevelContainer.getContainer(level))
        val plot = snapshot.getCompound("plot")
        require(plot.getInt("log_size") == container.logPlotSize) { "Incompatible native plot size" }
        val side = 1 shl container.logSideLength
        val px = plot.getInt("plot_x")
        val pz = plot.getInt("plot_z")
        require(px in 0 until side && pz in 0 until side) { "Invalid native plot address" }
        val chunks = plot.getCompound("chunks")
        require(chunks.size() in 1..ShipTransferSize.MAX_OCCUPIED_CHUNKS) { "Invalid occupied chunk count" }
        val positions = linkedSetOf<BlockPos>()
        for (key in chunks.allKeys) {
            val local = ChunkPos(key.toLong())
            val plotSide = 1 shl container.logPlotSize
            require(local.x in 0 until plotSide && local.z in 0 until plotSide) { "Invalid plot-local chunk" }
            val chunkX = ((container.origin.x.toLong() + px) shl container.logPlotSize) + local.x
            val chunkZ = ((container.origin.y.toLong() + pz) shl container.logPlotSize) + local.z
            val x0 = Math.toIntExact(chunkX shl 4)
            val z0 = Math.toIntExact(chunkZ shl 4)
            val sections = chunks.getCompound(key).getCompound("sections")
            for (sectionKey in sections.allKeys) {
                val sectionIndex = sectionKey.toInt()
                require(sectionIndex in 0 until level.sectionsCount) { "Invalid native section index" }
                val sectionY = level.getSectionYFromSectionIndex(sectionIndex)
                val states = statesCodec.parse(NbtOps.INSTANCE, sections.getCompound(sectionKey).getCompound("block_states")).getOrThrow()
                for (x in 0..15) {
                    for (y in 0..15) {
                        for (z in 0..15) {
                            if (!states.get(x, y, z).isAir) {
                                positions.add(BlockPos(x0 + x, (sectionY shl 4) + y, z0 + z))
                                require(positions.size <= ShipTransferSize.MAX_BOUNDING_VOLUME) { "Too many transfer blocks" }
                            }
                        }
                    }
                }
            }
        }
        return bounded(positions)
    }

    private fun bounded(positions: Set<BlockPos>): Set<BlockPos> {
        require(positions.isNotEmpty()) { "Transfer has no occupied blocks" }
        require(
            ShipTransferSize.acceptsNativeSize(
                positions.maxOf { it.x }.toLong() - positions.minOf { it.x } + 1,
                positions.maxOf { it.y }.toLong() - positions.minOf { it.y } + 1,
                positions.maxOf { it.z }.toLong() - positions.minOf { it.z } + 1,
            ),
        ) { "Occupied transfer blocks exceed native bounds" }
        return positions
    }
}
