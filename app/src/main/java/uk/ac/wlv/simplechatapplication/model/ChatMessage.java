package uk.ac.wlv.simplechatapplication.model;

import java.io.Serializable;

public class ChatMessage implements Serializable {

    public static final String STATUS_SENT = "sent";
    public static final String STATUS_PENDING = "pending";

    private String id;
    private String chatId;
    private String text;
    private String imageUri;
    private String timestamp;
    private boolean isSentByMe;
    private String status = STATUS_SENT;

    public ChatMessage(String id, String chatId, String text, String imageUri, String timestamp, boolean isSentByMe) {
        this(id, chatId, text, imageUri, timestamp, isSentByMe, STATUS_SENT);
    }

    public ChatMessage(String id, String chatId, String text, String imageUri, String timestamp, boolean isSentByMe, String status) {
        this.id = id;
        this.chatId = chatId;
        this.text = text;
        this.imageUri = imageUri;
        this.timestamp = timestamp;
        this.isSentByMe = isSentByMe;
        this.status = status != null ? status : STATUS_SENT;
    }

    public String getId() { return id; }
    public String getChatId() { return chatId; }
    public String getText() { return text; }
    public String getImageUri() { return imageUri; }
    public String getTimestamp() { return timestamp; }
    public boolean isSentByMe() { return isSentByMe; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isPending() {
        return STATUS_PENDING.equalsIgnoreCase(status);
    }

    public boolean isSent() {
        return STATUS_SENT.equalsIgnoreCase(status);
    }

    public boolean hasImage() {
        return imageUri != null && !imageUri.trim().isEmpty();
    }

    public boolean hasText() {
        return text != null && !text.trim().isEmpty();
    }

    public void setText(String text) {
        this.text = text;
    }

    public void setImageUri(String imageUri) {
        this.imageUri = imageUri;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }
}
