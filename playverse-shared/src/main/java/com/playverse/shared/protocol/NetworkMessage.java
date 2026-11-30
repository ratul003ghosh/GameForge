package com.playverse.shared.protocol;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Standard protocol envelope exchanged over WebSockets or TCP.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NetworkMessage implements Serializable {
    private MessageType type;
    private String senderId;
    private String roomId;
    private String error;
    private Long timestamp;
    private Map<String, Object> payload;

    public NetworkMessage() {
        this.timestamp = Instant.now().toEpochMilli();
        this.payload = new HashMap<>();
    }

    public NetworkMessage(MessageType type) {
        this();
        this.type = type;
    }

    public static NetworkMessage of(MessageType type) {
        return new NetworkMessage(type);
    }

    public static NetworkMessage error(String message) {
        NetworkMessage msg = new NetworkMessage(MessageType.ERROR);
        msg.setError(message);
        return msg;
    }

    public NetworkMessage withPayload(String key, Object value) {
        this.payload.put(key, value);
        return this;
    }

    public MessageType getType() {
        return type;
    }

    public void setType(MessageType type) {
        this.type = type;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getRoomId() {
        return roomId;
    }

    public void setRoomId(String roomId) {
        this.roomId = roomId;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public void setPayload(Map<String, Object> payload) {
        this.payload = payload;
    }
}
