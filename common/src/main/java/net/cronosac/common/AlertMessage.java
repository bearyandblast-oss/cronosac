package net.cronosac.common;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Objects;

public record AlertMessage(String player, String check, String details, String server) {
    private static final int PROTOCOL_VERSION = 1;

    public AlertMessage {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(check, "check");
        Objects.requireNonNull(details, "details");
        Objects.requireNonNull(server, "server");
    }

    public byte[] encode() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            output.writeByte(PROTOCOL_VERSION);
            output.writeUTF(player);
            output.writeUTF(check);
            output.writeUTF(details);
            output.writeUTF(server);
        }
        return bytes.toByteArray();
    }

    public static AlertMessage decode(byte[] payload) throws IOException {
        try (DataInputStream input = new DataInputStream(new ByteArrayInputStream(payload))) {
            int version = input.readUnsignedByte();
            if (version != PROTOCOL_VERSION) {
                throw new IOException("Unsupported CronosAC alert protocol version: " + version);
            }
            AlertMessage message = new AlertMessage(
                    input.readUTF(),
                    input.readUTF(),
                    input.readUTF(),
                    input.readUTF()
            );
            if (input.available() != 0) {
                throw new IOException("Unexpected trailing data in CronosAC alert");
            }
            return message;
        }
    }
}
