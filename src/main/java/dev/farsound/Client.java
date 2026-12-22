package dev.farsound;

import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(value="far_sound",dist=Dist.CLIENT)
public final class Client {
    private static final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue enabled = b.define("enabled",true),
        delay = b.define("delay",true);
    public static final ModConfigSpec.IntValue speed = b.defineInRange("speed",343,150,700),
        reach = b.defineInRange("reach",100,25,100),
        air = b.defineInRange("air",100,50,200),
        masking = b.defineInRange("masking",50,0,100),
        doppler = b.defineInRange("doppler",100,0,300);
    private static final ModConfigSpec spec = b.build();
    public static boolean active() { return spec.isLoaded() && enabled.get(); }


    public Client(ModContainer mod) {
        mod.registerConfig(ModConfig.Type.CLIENT,spec);
        mod.registerExtensionPoint(IConfigScreenFactory.class,(IConfigScreenFactory)(m,p)->screen(p));
    }
    private static Component text(String key) { return Component.translatable("far_sound."+key); }
    private static OptionDescription help(String key,Component initial) {
        return OptionDescription.of(Component.translatable("editGamerule.default",initial)
            .withStyle(ChatFormatting.GOLD),Component.empty(),text(key+".help"));
    }
    private static Option<Boolean> toggle(String key,ModConfigSpec.BooleanValue value) {
        return Option.<Boolean>createBuilder().name(text(key))
            .description(help(key,Component.translatable(value.getDefault()?"options.on":"options.off")))
            .binding(value.getDefault(),value::get,value::set)
            .controller(o->BooleanControllerBuilder.create(o).coloured(true).onOffFormatter()).build();
    }
    private static Option<Integer> slider(String key,ModConfigSpec.IntValue value,int min,int max,int step) {
        java.util.function.Function<Integer,Component> fmt = i -> value==speed ?
            Component.translatable("far_sound.unit",i) : Component.literal(i+"%");
        return Option.<Integer>createBuilder().name(text(key))
            .description(help(key,fmt.apply(value.getDefault())))
            .binding(value.getDefault(),value::get,value::set)
            .controller(o->IntegerSliderControllerBuilder.create(o).range(min,max).step(step)
                .formatValue(fmt::apply)).build();
    }
    private static Screen screen(Screen parent) {
        return YetAnotherConfigLib.createBuilder().title(Component.literal("Far Sound"))
            .category(ConfigCategory.createBuilder().name(text("distance"))
                .group(OptionGroup.createBuilder().name(text("general"))
                    .option(toggle("enabled",enabled)).build())
                .group(OptionGroup.createBuilder().name(text("medium"))
                    .option(HorizonUI.option()).option(slider("reach",reach,25,100,5)).option(slider("air",air,50,200,5))
                    .option(slider("masking",masking,0,100,5)).build()).build())
            .category(ConfigCategory.createBuilder().name(text("motion"))
                .group(OptionGroup.createBuilder().name(text("travel"))
                    .option(toggle("delay",delay)).option(slider("speed",speed,150,700,1)).build())
                .group(OptionGroup.createBuilder().name(text("effect"))
                    .option(slider("doppler",doppler,0,300,5)).build()).build())
            .save(spec::save).build().generateScreen(parent);
    }
}


