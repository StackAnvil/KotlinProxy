/*
 * This file is part of KotlinProxy - https://github.com/StackAnvil/KotlinProxy
 * Copyright (C) 2021-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package probe

import com.viaversion.viaversion.api.Via
import com.viaversion.viaversion.api.protocol.packet.Direction
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper
import com.viaversion.viaversion.api.protocol.packet.State
import com.viaversion.viaversion.api.type.Types
import com.viaversion.viaversion.api.type.types.LongArrayType
import com.viaversion.viaversion.connection.UserConnectionImpl
import com.viaversion.viaversion.exception.CancelException
import com.viaversion.viaversion.protocol.ProtocolPipelineImpl
import com.viaversion.viaversion.protocols.v1_19_3to1_19_4.packet.ServerboundPackets1_19_4
import com.viaversion.viaversion.protocols.v1_20to1_20_2.Protocol1_20To1_20_2
import com.viaversion.viaversion.protocols.v1_20to1_20_2.packet.ServerboundConfigurationPackets1_20_2
import io.netty.buffer.Unpooled
import io.netty.channel.embedded.EmbeddedChannel
import net.raphimc.viaproxy.ViaProxy
import net.raphimc.viaproxy.plugins.ViaProxyPlugin

class PackageProbe : ViaProxyPlugin() {

    override fun onEnable() {
        check(name == "PackageProbe" && version == "1" && depends.isEmpty())
        check(javaClass.classLoader === classLoader)

        // Exercise both sides of ViaVersion's bulk write threshold at a nonzero offset.
        for (size in intArrayOf(0, 31, 32, 33)) {
            val values = LongArray(size) { Long.MIN_VALUE + it }
            val buffer = Unpooled.buffer()
            try {
                buffer.writeByte(7)
                LongArrayType.writeFixedLength(buffer, values)
                check(buffer.readByte().toInt() == 7)
                check(values.contentEquals(LongArrayType.readFixedLength(buffer, size)))
                check(!buffer.isReadable)
            } finally {
                buffer.release()
            }
        }
        dataFolder.resolve("enabled").writeText(version)
    }

    override fun onDisable() {
        check(isEnabled && dataFolder.resolve("enabled").readText() == version)
        // The proxy loads the configuration after enabling plugins.
        try {
            checkConfigPackets()
        } catch (failure: Throwable) {
            // Log4j can stop before the plugin shutdown hook runs.
            dataFolder.resolve("failure.log").writeText(failure.stackTraceToString())
            throw failure
        }
        dataFolder.resolve("disabled").writeText(version)
    }

    private fun checkConfigPackets() {
        val config = ViaProxy.getConfig()
        val previous = config.shouldSkipConfigStatePacketQueue()
        val channel = EmbeddedChannel()
        val user = UserConnectionImpl(channel)
        try {
            val protocol = checkNotNull(Via.getManager().protocolManager.getProtocol(Protocol1_20To1_20_2::class.java))
            ProtocolPipelineImpl(user).add(protocol)
            for (skip in listOf(false, true)) {
                config.setSkipConfigStatePacketQueue(skip)
                for (packet in listOf(
                    ServerboundConfigurationPackets1_20_2.CUSTOM_PAYLOAD,
                    ServerboundConfigurationPackets1_20_2.KEEP_ALIVE,
                    ServerboundConfigurationPackets1_20_2.PONG
                )) {
                    val wrapper = PacketWrapper.create(packet, user)
                    when (packet) {
                        ServerboundConfigurationPackets1_20_2.CUSTOM_PAYLOAD -> wrapper.write(Types.STRING, "probe:test")
                        ServerboundConfigurationPackets1_20_2.KEEP_ALIVE -> wrapper.write(Types.LONG, 7L)
                        ServerboundConfigurationPackets1_20_2.PONG -> wrapper.write(Types.INT, 7)
                        else -> error("Unknown probe packet")
                    }
                    wrapper.resetReader()
                    try {
                        protocol.transform(Direction.SERVERBOUND, State.CONFIGURATION, wrapper)
                        check(skip && wrapper.packetType == ServerboundPackets1_19_4.valueOf(packet.name))
                    } catch (queued: CancelException) {
                        check(!skip && wrapper.isCancelled)
                    }
                }
            }
        } finally {
            config.setSkipConfigStatePacketQueue(previous)
            user.clearStoredObjects()
            channel.finishAndReleaseAll()
        }
    }

}
