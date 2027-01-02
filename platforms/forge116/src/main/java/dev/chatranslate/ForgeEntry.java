package dev.chatranslate;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

@Mod("chatranslate")
public final class ForgeEntry {
    public ForgeEntry() {
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
                ()->Pair.of(()->FMLNetworkConstants.IGNORESERVERONLY,(version,server)->true));
        if (FMLEnvironment.dist==Dist.CLIENT) new LegacyClient();
    }
}
