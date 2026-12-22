package dev.farsound;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;

public final class HorizonUI {
    public static Option<Integer> option() {
        boolean ru = Minecraft.getInstance().options.languageCode.startsWith("ru");
        return Option.<Integer>createBuilder().name(Component.literal(ru?"Дополнительные чанки":"Extra chunks"))
            .description(OptionDescription.of(Component.translatable("editGamerule.default",16).withStyle(ChatFormatting.GOLD),
                Component.empty(),Component.literal(ru?
                "Для взрывов прибавляется к меньшей дальности прорисовки игрока и сервера. На выделенном сервере действует также лимит администратора. Слышны только произошедшие взрывы.":
                "Extends explosion range beyond the lower of client and server view distances. Dedicated servers also enforce their own limit. Only explosions that actually occur can be heard.")))
            .binding(16,()->Horizon.extra,Horizon::save)
            .controller(o->IntegerSliderControllerBuilder.create(o).range(0,32).step(1)).build();
    }

    public static double range(double original, SoundInstance sound) {
        if (sound.getVolume()<3.99f && !sound.getLocation().getPath().contains("explode")) return original;
        int view = Minecraft.getInstance().options.getEffectiveRenderDistance();
        return Acoustics.blastRange(Math.clamp(view,2,32)+Horizon.extra,Client.reach.get());
    }
}
