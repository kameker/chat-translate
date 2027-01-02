package dev.chatranslate;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
@Mod("chatranslate")
public final class ForgeEntry {
    public ForgeEntry() {
        RelayNetwork.register();
        if (FMLEnvironment.dist==Dist.CLIENT) ClientPlatform.register(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
