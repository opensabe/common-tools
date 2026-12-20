/*
 * Copyright 2025 opensabe-tech
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.opensabe.alive.codec;

import org.junit.jupiter.api.Test;

import com.google.protobuf.ByteString;

import io.github.opensabe.alive.protobuf.Message;
import io.github.opensabe.alive.protobuf.MessageType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

import static org.assertj.core.api.Assertions.assertThat;

class ProtoBufCodecRoundTripTest {

    @Test
    void encodeDecodePublishPreservesMethodIdAndBody() {
        Message.Publish original = Message.Publish.newBuilder()
                .setRequestId(11)
                .setProductCode(2)
                .setTopic("t")
                .setBody(ByteString.copyFromUtf8("x"))
                .build();

        EmbeddedChannel encoder = new EmbeddedChannel(new ProtoBufEncoder());
        assertThat(encoder.writeOutbound(original)).isTrue();
        ByteBuf framed = encoder.readOutbound();
        assertThat(framed.readShort()).isEqualTo(MessageType.PUBLISH_MESSAGE);

        byte[] body = new byte[framed.readableBytes()];
        framed.readBytes(body);
        framed.release();

        ByteBuf inbound = Unpooled.buffer();
        inbound.writeShort(MessageType.PUBLISH_MESSAGE);
        inbound.writeBytes(body);

        EmbeddedChannel decoder = new EmbeddedChannel(new ProtoBufDecoder());
        assertThat(decoder.writeInbound(inbound)).isTrue();
        Message.Publish parsed = decoder.readInbound();
        assertThat(parsed).isEqualTo(original);
    }

    @Test
    void encodeHeartBeatMethodId() {
        Message.HeartBeat hb = Message.HeartBeat.newBuilder().setRequestId(1).build();
        EmbeddedChannel encoder = new EmbeddedChannel(new ProtoBufEncoder());
        encoder.writeOutbound(hb);
        ByteBuf framed = encoder.readOutbound();
        assertThat(framed.readShort()).isEqualTo(MessageType.HEART_BEAT);
        framed.release();
    }
}
