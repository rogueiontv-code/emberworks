package com.rogueion.emberworks.machine;

import com.rogueion.emberworks.block.HeatBlock;
import com.rogueion.emberworks.heat.InstalledLining;
import com.rogueion.emberworks.registry.ModBlocks;
import com.rogueion.emberworks.world.PlayerUnits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A Crusher, Smelter or Press. Items go in at the back, top or sides, and come out of the front. */
public class MachineBlock extends BaseEntityBlock implements HeatBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    /** The lining is about to crack, or already has. The machine flashes and gives a redstone signal. */
    public static final BooleanProperty ALERT = BooleanProperty.create("alert");

    private final MachineKind kind;

    public MachineBlock(MachineKind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(GLOW, 0).setValue(ALERT, false));
    }

    public MachineKind kind() {
        return kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GLOW, ALERT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(ALERT) ? 15 : 0;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        // Only the server knows the recipes, so this side guesses that anything but a block is meant for the machine.
        if (level.isClientSide()) return stack.getItem() instanceof BlockItem ? InteractionResult.PASS : InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) return InteractionResult.PASS;

        if (stack.getItem() instanceof LiningItem) {
            machine.swapLining(stack, player, hand);
        } else if (machine.insert(stack, player)) {
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 0.7F);
        } else {
            return InteractionResult.PASS;
        }
        player.sendOverlayMessage(machine.describe(PlayerUnits.of(player)));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            ItemStack taken = machine.take(player.isShiftKeyDown());
            if (!taken.isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, taken);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 1.2F);
            }
            player.sendOverlayMessage(machine.describe(PlayerUnits.of(player)));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.MACHINE_ENTITY, level.isClientSide() ? MachineBlockEntity::clientTick : MachineBlockEntity::serverTick);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) return;
        InstalledLining lining = machine.lining();
        if (lining.fraction() >= InstalledLining.WORN || !lining.cracked() && state.getValue(GLOW) == 0) return;

        boolean failing = lining.fraction() < InstalledLining.FAILING;
        for (int i = failing ? 3 : 1; i > 0; i--) {
            level.addParticle(failing ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        }
        if (!lining.cracked() && random.nextInt(failing ? 3 : 12) == 0) {
            level.playLocalSound(pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.2F, 1.2F + random.nextFloat() * 0.4F, false);
        }
    }
}
