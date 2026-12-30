package com.rogueion.emberworks.item;

import java.util.List;
import java.util.function.Consumer;

import com.rogueion.emberworks.block.ConduitBlock;
import com.rogueion.emberworks.heat.HeatBand;
import com.rogueion.emberworks.heat.HeatNetwork;
import com.rogueion.emberworks.heat.TemperatureUnit;
import com.rogueion.emberworks.registry.ModComponents;
import com.rogueion.emberworks.world.HeatManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Mines 3x3 while it has heat, and works like an iron pickaxe without. Hold it against a hot conduit to charge it. */
public class HandDrillItem extends Item {
    public static final int HEAT_PER_BLOCK = 8;
    public static final int FULL_CHARGE = 500 * HEAT_PER_BLOCK;
    private static final int CHARGE_PER_TICK = 40;
    private static final double MIN_TEMPERATURE = HeatBand.WARM.from();
    private static final float SPEED = 9;

    /** True while the drill breaks the blocks around the first one, so those don't each start a 3x3 of their own. */
    private static boolean drilling = false;

    public HandDrillItem(Properties properties) {
        super(properties);
    }

    public static int charge(ItemStack stack) {
        Integer charge = stack.get(ModComponents.HEAT_CHARGE);
        return charge == null ? 0 : charge;
    }

    /** Enough heat for at least one more block. */
    private static boolean isCharged(ItemStack stack) {
        return charge(stack) >= HEAT_PER_BLOCK;
    }

    /** An empty drill has no charge at all, which is also what switches off the glow on its model. */
    public static ItemStack setCharge(ItemStack stack, int charge) {
        stack.set(ModComponents.HEAT_CHARGE, charge < HEAT_PER_BLOCK ? null : Integer.valueOf(Math.min(charge, FULL_CHARGE)));
        return stack;
    }

    private static boolean drills(ItemStack stack, BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) && stack.isCorrectToolForDrops(state);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        float speed = super.getDestroySpeed(stack, state);
        return speed > 1 && isCharged(stack) ? SPEED : speed;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (miner instanceof ServerPlayer player && isCharged(stack) && drills(stack, state)) {
            setCharge(stack, charge(stack) - HEAT_PER_BLOCK);
            drillAround(stack, player, state, pos);
        }
        return super.mineBlock(stack, level, state, pos, miner);
    }

    /** Creative mode skips {@link #mineBlock}, so the 3x3 starts here instead. */
    @Override
    public boolean canDestroyBlock(ItemStack stack, BlockState state, Level level, BlockPos pos, LivingEntity miner) {
        if (miner instanceof ServerPlayer player && player.hasInfiniteMaterials() && isCharged(stack) && drills(stack, state)) {
            drillAround(stack, player, state, pos);
        }
        return super.canDestroyBlock(stack, state, level, pos, miner);
    }

    private static void drillAround(ItemStack stack, ServerPlayer player, BlockState first, BlockPos center) {
        if (drilling || player.isShiftKeyDown()) return;

        ServerLevel level = player.level();
        Direction.Axis into = minedFace(player, center).getAxis();
        drilling = true;
        try {
            for (BlockPos near : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
                if (near.equals(center) || into.choose(near.getX() - center.getX(), near.getY() - center.getY(), near.getZ() - center.getZ()) != 0) continue;
                if (!isCharged(stack)) return;

                BlockPos pos = near.immutable();
                BlockState state = level.getBlockState(pos);
                // Never takes out chests or machines by accident.
                if (state.isAir() || state.hasBlockEntity() || !drills(stack, state) || state.getDestroySpeed(level, pos) < 0) continue;
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            drilling = false;
        }
    }

    /** Which side of the block the player is looking at. It is already gone by now, so this looks at where it was. */
    private static Direction minedFace(Player player, BlockPos pos) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        BlockHitResult hit = AABB.clip(List.of(new AABB(0, 0, 0, 1, 1, 1)), eye, eye.add(look.scale(player.blockInteractionRange() + 2)), pos);
        return hit != null ? hit.getDirection() : Direction.getApproximateNearest(look);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = context.getClickedBlockState();
        Player player = context.getPlayer();
        if (player == null || !(state.getBlock() instanceof ConduitBlock)) return InteractionResult.PASS;

        if (charge(context.getItemInHand()) >= FULL_CHARGE) {
            if (!context.getLevel().isClientSide()) player.sendOverlayMessage(Component.translatable("message.emberworks.drill.full"));
            return InteractionResult.FAIL;
        }
        if (state.getValue(ConduitBlock.GLOW) == HeatBand.COLD.ordinal()) {
            if (!context.getLevel().isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.emberworks.drill.cold", TemperatureUnit.FAHRENHEIT.format(MIN_TEMPERATURE)));
            }
            return InteractionResult.FAIL;
        }
        player.startUsingItem(context.getHand());
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return APPROXIMATELY_INFINITE_USE_DURATION;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int ticksLeft) {
        if (!(level instanceof ServerLevel server) || !(user instanceof ServerPlayer player)) return;

        if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof ConduitBlock)
                || !chargeFrom(stack, HeatManager.of(server).networkAt(hit.getBlockPos()))) {
            player.stopUsingItem();
            return;
        }

        Vec3 at = hit.getLocation();
        if (ticksLeft % 3 == 0) server.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.005);
        if (ticksLeft % 12 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BLASTFURNACE_FIRE_CRACKLE,
                    SoundSource.PLAYERS, 0.7F, 0.8F + 0.7F * charge(stack) / FULL_CHARGE);
        }
        if (charge(stack) >= FULL_CHARGE) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.6F, 1.4F);
            player.sendOverlayMessage(Component.translatable("message.emberworks.drill.full"));
            player.stopUsingItem();
        }
    }

    /** Takes one tick of heat from the line, but never cools it below Warm. Returns false if it can't give any. */
    public static boolean chargeFrom(ItemStack stack, HeatNetwork network) {
        if (network == null) return false;
        double spare = (network.temperature() - MIN_TEMPERATURE) * network.capacity();
        int amount = (int) Math.min(spare, Math.min(CHARGE_PER_TICK, FULL_CHARGE - charge(stack)));
        if (amount <= 0) return false;

        network.draw(amount);
        // Kept as it is even below one block's worth, so a slow line still adds up.
        stack.set(ModComponents.HEAT_CHARGE, charge(stack) + amount);
        return true;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return charge(stack) < FULL_CHARGE;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round((float) MAX_BAR_WIDTH * charge(stack) / FULL_CHARGE);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFF7A1A;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("tooltip.emberworks.hand_drill.charge", charge(stack) / HEAT_PER_BLOCK, FULL_CHARGE / HEAT_PER_BLOCK)
                .withStyle(ChatFormatting.GOLD));
        lines.accept(Component.translatable("tooltip.emberworks.hand_drill.how").withStyle(ChatFormatting.GRAY));
    }
}
