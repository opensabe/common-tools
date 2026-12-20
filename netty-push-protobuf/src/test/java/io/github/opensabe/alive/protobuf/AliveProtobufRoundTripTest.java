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
package io.github.opensabe.alive.protobuf;

import org.junit.jupiter.api.Test;

import com.google.protobuf.ByteString;

import static org.assertj.core.api.Assertions.assertThat;

class AliveProtobufRoundTripTest {

    @Test
    void heartBeatRoundTrip() throws Exception {
        Message.HeartBeat original = Message.HeartBeat.newBuilder()
                .setRequestId(42)
                .setMessageId(1001L)
                .setAck(true)
                .build();
        Message.HeartBeat parsed = Message.HeartBeat.parseFrom(original.toByteArray());
        assertThat(parsed).isEqualTo(original);
        assertThat(MessageType.requestNameToMethodId.get(Message.HeartBeat.class.getName()))
                .isEqualTo(MessageType.HEART_BEAT);
    }

    @Test
    void publishRoundTrip() throws Exception {
        Message.Publish original = Message.Publish.newBuilder()
                .setRequestId(7)
                .setProductCode(9)
                .setTopic("orders")
                .setBody(ByteString.copyFromUtf8("payload"))
                .setPushType(Message.PushType.SPECIAL)
                .setDeviceId("dev-1")
                .build();
        Message.Publish parsed = Message.Publish.parseFrom(original.toByteArray());
        assertThat(parsed).isEqualTo(original);
        assertThat(MessageType.requestNameToMethodId.get(Message.Publish.class.getName()))
                .isEqualTo(MessageType.PUBLISH_MESSAGE);
    }

    @Test
    void responseRoundTripAndRetCodeOrdinalsStable() throws Exception {
        Message.Response original = Message.Response.newBuilder()
                .setRequestId(3)
                .setRetCode(Message.RetCode.SUCCESS)
                .setMessageId(88L)
                .build();
        Message.Response parsed = Message.Response.parseFrom(original.toByteArray());
        assertThat(parsed).isEqualTo(original);
        assertThat(Message.RetCode.SUCCESS.getNumber()).isEqualTo(1);
        assertThat(Message.RetCode.FAIL.getNumber()).isEqualTo(2);
        assertThat(Message.RetCode.NO_AUTH.getNumber()).isEqualTo(5);
        assertThat(Message.getDescriptor()).isNotNull();
    }
}
