package com.chaosrework;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Composant du Sceau du Chaos (aucun effet propre). */
public class ComponentItem extends Item {
    public ComponentItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.betterchaosguardian.component.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
