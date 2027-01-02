package dev.chatranslate;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class RelayHandlers {
    static void register(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent e)->e.registrar("1").optional()
                .playBidirectional(Original.TYPE,Original.CODEC,
                        (p,ctx)->OriginalRelay.receive(p,(ServerPlayer)ctx.player()),
                        (p,ctx)->OriginalRelay.receive(p,null)));
    }
}
