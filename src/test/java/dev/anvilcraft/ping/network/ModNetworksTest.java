package dev.anvilcraft.ping.network;

import dev.anvilcraft.lib.v2.network.packet.ISensitiveBiPacket;
import dev.anvilcraft.ping.MiddleKeyPing;
import dev.anvilcraft.ping.network.payload.EntityPingPayload;
import dev.anvilcraft.ping.network.payload.PositionPingPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModNetworksTest {
    private static final String NETWORK_ANNOTATION_DESCRIPTOR =
        "Ldev/anvilcraft/lib/v2/network/register/Network;";

    @Test
    void payloadPackageIsAnnotatedWithNetwork() throws IOException {
        String resource = "dev/anvilcraft/ping/network/payload/package-info.class";
        byte[] bytes;
        try (InputStream stream = ModNetworks.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(stream, "Expected compiled package-info.class at " + resource);
            bytes = stream.readAllBytes();
        }
        String classBytes = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(
            classBytes.contains(NETWORK_ANNOTATION_DESCRIPTOR),
            "Payload package-info.class must contain @Network annotation for NetworkRegistrar discovery"
        );
    }

    @Test
    void pingPayloadsMeetNetworkRegistrarInvariants() throws Exception {
        assertValidPayload(PositionPingPayload.class, "position_inspection_state");
        assertValidPayload(EntityPingPayload.class, "entity_inspection_state");
    }

    private static void assertValidPayload(Class<?> payloadClass, String expectedPath) throws Exception {
        assertEquals("dev.anvilcraft.ping.network.payload", payloadClass.getPackageName());
        assertTrue(
            Arrays.stream(payloadClass.getInterfaces())
                .anyMatch(iface -> iface.getPackageName().startsWith("dev.anvilcraft.lib.v2.network.packet")
                    && ISensitiveBiPacket.class.isAssignableFrom(iface)),
            payloadClass.getName() + " must directly implement an AnvilLib packet interface"
        );

        Field typeField = payloadClass.getDeclaredField("TYPE");
        assertTrue(Modifier.isStatic(typeField.getModifiers()) && Modifier.isFinal(typeField.getModifiers()));
        CustomPacketPayload.Type<?> type = (CustomPacketPayload.Type<?>) typeField.get(null);
        assertEquals(MiddleKeyPing.of(expectedPath), type.id());

        Field codecField = payloadClass.getDeclaredField("STREAM_CODEC");
        assertTrue(Modifier.isStatic(codecField.getModifiers()) && Modifier.isFinal(codecField.getModifiers()));
        assertTrue(StreamCodec.class.isAssignableFrom(codecField.getType()));
        assertNotNull(codecField.get(null));
    }

    @Test
    void hasAllChannelsRequiresEveryPayloadToBeSupported() {
        CustomPacketPayload supportedA = () -> PositionPingPayload.TYPE;
        CustomPacketPayload supportedB = () -> EntityPingPayload.TYPE;
        CustomPacketPayload.Type<CustomPacketPayload> unsupportedType =
            new CustomPacketPayload.Type<>(MiddleKeyPing.of("unsupported_test_payload"));
        CustomPacketPayload unsupported = () -> unsupportedType;

        Set<CustomPacketPayload.Type<?>> supported = Set.of(PositionPingPayload.TYPE, EntityPingPayload.TYPE);

        assertTrue(ModNetworks.hasAllChannels(p -> supported.contains(p.type()), supportedA));
        assertTrue(ModNetworks.hasAllChannels(p -> supported.contains(p.type()), supportedA, supportedB));
        assertFalse(ModNetworks.hasAllChannels(p -> supported.contains(p.type()), unsupported));
        assertFalse(ModNetworks.hasAllChannels(p -> supported.contains(p.type()), supportedA, unsupported));
    }
}
