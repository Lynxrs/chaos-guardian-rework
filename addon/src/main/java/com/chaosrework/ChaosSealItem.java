package com.chaosrework;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Clic droit près d'une île du chaos dont le Gardien a été vaincu : relance son invocation. */
public class ChaosSealItem extends Item {
    public ChaosSealItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (!Config.SEAL_ENABLED.get()) {
            player.displayClientMessage(Component.translatable("item.betterchaosguardian.chaos_seal.disabled").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        Respawn.Result result = Respawn.respawn(server, player.position(), true);
        player.displayClientMessage(result.message().copy().withStyle(result.ok() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED), true);
        if (!result.ok()) return InteractionResultHolder.fail(stack);
        level.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.5f, 0.8f);
        ChaosRework.LOGGER.info("[Better Chaos Guardian] {} a utilisé un Sceau du Chaos", player.getName().getString());
        if (Config.SEAL_CONSUMED.get() && !player.getAbilities().instabuild) stack.shrink(1);
        player.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.betterchaosguardian.chaos_seal.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
