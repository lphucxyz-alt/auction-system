package com.auction.client.protocol;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/** Wire-level JSON envelope for client/server requests, responses, and push events. */
public final class Message {
  private static final Gson GSON = new Gson();

  private final String type;
  private final String requestId;
  private final JsonObject payload;

  /** Creates a protocol message, normalizing a {@code null} payload to an empty JSON object. */
  public Message(String type, String requestId, JsonObject payload) {
    this.type = type;
    this.requestId = requestId;
    this.payload = payload == null ? new JsonObject() : payload;
  }

  public static Message result(String requestId, JsonObject payload) {
    return new Message(MessageType.RESULT, requestId, payload);
  }

  /** Builds a standardized ERROR response message containing {@code code} and {@code text}. */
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

  public String toJson() {
    return GSON.toJson(this);
  }

  /** Parses a JSON-Lines frame into a validated {@link Message} instance. */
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
