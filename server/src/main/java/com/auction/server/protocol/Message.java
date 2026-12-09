package com.auction.server.protocol;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/** Single-line JSON Lines protocol envelope exchanged over TCP sockets. */
public final class Message {
  private static final Gson GSON = new Gson();

  private final String type;
  private final String requestId;
  private final JsonObject payload;

  /** Creates a protocol message with type, optional request correlation id, and JSON payload. */
  public Message(String type, String requestId, JsonObject payload) {
    this.type = type;
    this.requestId = requestId;
    this.payload = payload == null ? new JsonObject() : payload;
  }

  /** Creates a successful {@code RESULT} response bound to {@code requestId}. */
  public static Message result(String requestId, JsonObject payload) {
    return new Message(MessageType.RESULT, requestId, payload);
  }

  /** Creates an {@code ERROR} response with a stable error code and user-facing message. */
  public static Message error(String requestId, String code, String text) {
    JsonObject p = new JsonObject();
    p.addProperty("code", code);
    p.addProperty("message", text);
    return new Message(MessageType.ERROR, requestId, p);
  }

  public String getType() {
    return type;
  }

  public String getRequestId() {
    return requestId;
  }

  public JsonObject getPayload() {
    return payload;
  }

  /** Serializes this envelope to compact single-line JSON. */
  public String toJson() {
    return GSON.toJson(this);
  }

  /** Parses a single-line JSON frame into a validated {@link Message}. */
  public static Message fromJson(String line) {
    try {
      Message m = GSON.fromJson(line, Message.class);
      if (m == null || m.type == null) {
        throw new IllegalArgumentException("Thiếu trường type");
      }
      return new Message(m.type, m.requestId, m.payload);
    } catch (JsonParseException e) {
      throw new IllegalArgumentException("JSON không hợp lệ: " + e.getMessage());
    }
  }
}
