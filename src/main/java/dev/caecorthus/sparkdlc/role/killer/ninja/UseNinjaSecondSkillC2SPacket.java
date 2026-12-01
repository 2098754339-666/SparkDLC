package dev.caecorthus.sparkdlc.role.killer.ninja;

import dev.caecorthus.sparkdlc.SparkDLC;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Empty request for the Ninja's second skill (Role Skill 2 key). / 忍者二技能（职业技能 2 键）的空请求。 */
public record UseNinjaSecondSkillC2SPacket() implements CustomPayload {
    public static final Identifier PAYLOAD_ID = SparkDLC.id("use_ninja_second_skill");
    public static final Id<UseNinjaSecondSkillC2SPacket> ID = new Id<>(PAYLOAD_ID);
    public static final PacketCodec<RegistryByteBuf, UseNinjaSecondSkillC2SPacket> CODEC =
            PacketCodec.of(UseNinjaSecondSkillC2SPacket::write, UseNinjaSecondSkillC2SPacket::read);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public void write(PacketByteBuf buf) {
    }

    public static UseNinjaSecondSkillC2SPacket read(PacketByteBuf buf) {
        return new UseNinjaSecondSkillC2SPacket();
    }
}
