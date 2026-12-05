package dev.eyeofsauron.net;

import dev.eyeofsauron.EyeOfSauron;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Never actually sent. Registering this optional channel on both sides is enough: NeoForge's
 * connection negotiation then tells the server which players have the mod installed.
 */
public record HelloPayload() implements CustomPacketPayload {
    public static final Type<HelloPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(EyeOfSauron.MODID, "hello"));
    public static final StreamCodec<ByteBuf, HelloPayload> CODEC = StreamCodec.unit(new HelloPayload());

    @Override
    public Type<HelloPayload> type() { return TYPE; }
}
