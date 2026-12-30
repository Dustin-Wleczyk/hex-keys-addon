package dev.munebase.hexkeys.blocks

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.EntityBlock
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties

class BlockNoeticBookshelf(settings: BlockBehaviour.Properties) : Block(settings), EntityBlock {
    init {
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HAS_BOOKS, false))
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState) = BlockEntityNoeticBookshelf(pos, state)
    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, HAS_BOOKS)
    }

    override fun getStateForPlacement(context: BlockPlaceContext) =
        defaultBlockState().setValue(FACING, context.horizontalDirection.opposite)
    override fun rotate(state: BlockState, rotation: Rotation) = state.setValue(FACING, rotation.rotate(state.getValue(FACING)))
    override fun mirror(state: BlockState, mirror: Mirror) = state.rotate(mirror.getRotation(state.getValue(FACING)))
    override fun hasAnalogOutputSignal(state: BlockState) = true
    override fun getAnalogOutputSignal(state: BlockState, level: Level, pos: BlockPos, direction: Direction) =
        if (state.getValue(HAS_BOOKS)) 15 else 0

    override fun getDestroyProgress(state: BlockState, player: Player, level: BlockGetter, pos: BlockPos): Float =
        if (state.getValue(HAS_BOOKS)) 0f else super.getDestroyProgress(state, player, level, pos)

    override fun setPlacedBy(level: Level, pos: BlockPos, state: BlockState, placer: LivingEntity?, stack: ItemStack) {
        super.setPlacedBy(level, pos, state, placer, stack)
        if (placer is ServerPlayer) (level.getBlockEntity(pos) as? BlockEntityNoeticBookshelf)?.bind(placer)
    }

    companion object {
        @JvmField val FACING = BlockStateProperties.HORIZONTAL_FACING
        @JvmField val HAS_BOOKS = net.minecraft.world.level.block.state.properties.BooleanProperty.create("has_books")
        const val NOETIC_KEYBIND_ACTION_ID = "hexkeys:noetic_bookshelf"
    }
}
