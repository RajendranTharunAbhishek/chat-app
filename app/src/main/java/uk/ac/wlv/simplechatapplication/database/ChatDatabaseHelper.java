package uk.ac.wlv.simplechatapplication.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;

public class ChatDatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "simple_chat.db";
    private static final int DATABASE_VERSION = 2;

    // Messages Table
    public static final String TABLE_MESSAGES = "messages";
    public static final String COL_MSG_ID = "id";
    public static final String COL_MSG_CHAT_ID = "chat_id";
    public static final String COL_MSG_TEXT = "text";
    public static final String COL_MSG_IMAGE_URI = "image_uri";
    public static final String COL_MSG_TIMESTAMP = "timestamp";
    public static final String COL_MSG_IS_SENT_BY_ME = "is_sent_by_me";
    public static final String COL_MSG_STATUS = "status";
    public static final String COL_MSG_CREATED_AT = "created_at";

    // Contacts Table
    public static final String TABLE_CONTACTS = "contacts";
    public static final String COL_CONTACT_ID = "id";
    public static final String COL_CONTACT_NAME = "name";
    public static final String COL_CONTACT_PHONE = "phone_number";
    public static final String COL_CONTACT_AVATAR_COLOR = "avatar_color_hex";
    public static final String COL_CONTACT_LAST_MSG = "last_message";
    public static final String COL_CONTACT_LAST_TIME = "last_message_time";
    public static final String COL_CONTACT_UPDATED_AT = "updated_at";

    public ChatDatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Create Contacts Table
        String createContactsTable = "CREATE TABLE " + TABLE_CONTACTS + " ("
                + COL_CONTACT_ID + " TEXT PRIMARY KEY, "
                + COL_CONTACT_NAME + " TEXT NOT NULL, "
                + COL_CONTACT_PHONE + " TEXT, "
                + COL_CONTACT_AVATAR_COLOR + " TEXT, "
                + COL_CONTACT_LAST_MSG + " TEXT, "
                + COL_CONTACT_LAST_TIME + " TEXT, "
                + COL_CONTACT_UPDATED_AT + " INTEGER"
                + ");";
        db.execSQL(createContactsTable);

        // Create Messages Table
        String createMessagesTable = "CREATE TABLE " + TABLE_MESSAGES + " ("
                + COL_MSG_ID + " TEXT PRIMARY KEY, "
                + COL_MSG_CHAT_ID + " TEXT NOT NULL, "
                + COL_MSG_TEXT + " TEXT, "
                + COL_MSG_IMAGE_URI + " TEXT, "
                + COL_MSG_TIMESTAMP + " TEXT, "
                + COL_MSG_IS_SENT_BY_ME + " INTEGER DEFAULT 1, "
                + COL_MSG_STATUS + " TEXT DEFAULT 'sent', "
                + COL_MSG_CREATED_AT + " INTEGER"
                + ");";
        db.execSQL(createMessagesTable);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_MESSAGES + " ADD COLUMN " + COL_MSG_STATUS + " TEXT DEFAULT 'sent'");
            } catch (Exception e) {
                // Column may already exist if newly created
            }
        }
    }

    // ==================== MESSAGES CRUD ====================

    public synchronized void insertMessage(ChatMessage message) {
        if (message == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MSG_ID, message.getId());
        values.put(COL_MSG_CHAT_ID, message.getChatId());
        values.put(COL_MSG_TEXT, message.getText());
        values.put(COL_MSG_IMAGE_URI, message.getImageUri());
        values.put(COL_MSG_TIMESTAMP, message.getTimestamp());
        values.put(COL_MSG_IS_SENT_BY_ME, message.isSentByMe() ? 1 : 0);
        values.put(COL_MSG_STATUS, message.getStatus() != null ? message.getStatus() : ChatMessage.STATUS_SENT);
        values.put(COL_MSG_CREATED_AT, System.currentTimeMillis());

        db.insertWithOnConflict(TABLE_MESSAGES, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized List<ChatMessage> getMessagesForChat(String chatId) {
        List<ChatMessage> list = new ArrayList<>();
        if (chatId == null) return list;

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_MESSAGES,
                null,
                COL_MSG_CHAT_ID + " = ?",
                new String[]{chatId},
                null,
                null,
                COL_MSG_CREATED_AT + " ASC"
        );

        if (cursor != null) {
            try {
                int idIdx = cursor.getColumnIndexOrThrow(COL_MSG_ID);
                int chatIdIdx = cursor.getColumnIndexOrThrow(COL_MSG_CHAT_ID);
                int textIdx = cursor.getColumnIndexOrThrow(COL_MSG_TEXT);
                int imageIdx = cursor.getColumnIndexOrThrow(COL_MSG_IMAGE_URI);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_MSG_TIMESTAMP);
                int sentIdx = cursor.getColumnIndexOrThrow(COL_MSG_IS_SENT_BY_ME);
                int statusIdx = cursor.getColumnIndex(COL_MSG_STATUS);

                while (cursor.moveToNext()) {
                    String id = cursor.getString(idIdx);
                    String cId = cursor.getString(chatIdIdx);
                    String text = cursor.getString(textIdx);
                    String image = cursor.getString(imageIdx);
                    String time = cursor.getString(timeIdx);
                    boolean isSent = cursor.getInt(sentIdx) == 1;
                    String status = statusIdx != -1 ? cursor.getString(statusIdx) : ChatMessage.STATUS_SENT;

                    list.add(new ChatMessage(id, cId, text, image, time, isSent, status));
                }
            } finally {
                cursor.close();
            }
        }
        return list;
    }

    public synchronized void updateMessageText(String messageId, String newText) {
        if (messageId == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MSG_TEXT, newText);
        db.update(TABLE_MESSAGES, values, COL_MSG_ID + " = ?", new String[]{messageId});
    }

    public synchronized void updateMessageImageUri(String messageId, String newImageUri) {
        if (messageId == null || newImageUri == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MSG_IMAGE_URI, newImageUri);
        db.update(TABLE_MESSAGES, values, COL_MSG_ID + " = ?", new String[]{messageId});
    }

    public synchronized void updateMessageStatus(String messageId, String status) {
        if (messageId == null || status == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MSG_STATUS, status);
        db.update(TABLE_MESSAGES, values, COL_MSG_ID + " = ?", new String[]{messageId});
    }

    public synchronized int markAllPendingMessagesAsSent() {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_MSG_STATUS, ChatMessage.STATUS_SENT);
        return db.update(TABLE_MESSAGES, values, COL_MSG_STATUS + " = ?", new String[]{ChatMessage.STATUS_PENDING});
    }

    public synchronized List<ChatMessage> getPendingMessages() {
        List<ChatMessage> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_MESSAGES,
                null,
                COL_MSG_STATUS + " = ?",
                new String[]{ChatMessage.STATUS_PENDING},
                null,
                null,
                COL_MSG_CREATED_AT + " ASC"
        );

        if (cursor != null) {
            try {
                int idIdx = cursor.getColumnIndexOrThrow(COL_MSG_ID);
                int chatIdIdx = cursor.getColumnIndexOrThrow(COL_MSG_CHAT_ID);
                int textIdx = cursor.getColumnIndexOrThrow(COL_MSG_TEXT);
                int imageIdx = cursor.getColumnIndexOrThrow(COL_MSG_IMAGE_URI);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_MSG_TIMESTAMP);
                int sentIdx = cursor.getColumnIndexOrThrow(COL_MSG_IS_SENT_BY_ME);
                int statusIdx = cursor.getColumnIndex(COL_MSG_STATUS);

                while (cursor.moveToNext()) {
                    String id = cursor.getString(idIdx);
                    String cId = cursor.getString(chatIdIdx);
                    String text = cursor.getString(textIdx);
                    String image = cursor.getString(imageIdx);
                    String time = cursor.getString(timeIdx);
                    boolean isSent = cursor.getInt(sentIdx) == 1;
                    String status = statusIdx != -1 ? cursor.getString(statusIdx) : ChatMessage.STATUS_PENDING;

                    list.add(new ChatMessage(id, cId, text, image, time, isSent, status));
                }
            } finally {
                cursor.close();
            }
        }
        return list;
    }

    public synchronized void deleteMessage(String messageId) {
        if (messageId == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_MESSAGES, COL_MSG_ID + " = ?", new String[]{messageId});
    }

    public synchronized void deleteMessages(Collection<String> messageIds) {
        if (messageIds == null || messageIds.isEmpty()) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (String id : messageIds) {
                db.delete(TABLE_MESSAGES, COL_MSG_ID + " = ?", new String[]{id});
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public synchronized List<ChatMessage> searchMessages(String chatId, String query) {
        List<ChatMessage> list = new ArrayList<>();
        if (chatId == null || query == null || query.trim().isEmpty()) return list;

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_MESSAGES,
                null,
                COL_MSG_CHAT_ID + " = ? AND " + COL_MSG_TEXT + " LIKE ?",
                new String[]{chatId, "%" + query.trim() + "%"},
                null,
                null,
                COL_MSG_CREATED_AT + " ASC"
        );

        if (cursor != null) {
            try {
                int idIdx = cursor.getColumnIndexOrThrow(COL_MSG_ID);
                int chatIdIdx = cursor.getColumnIndexOrThrow(COL_MSG_CHAT_ID);
                int textIdx = cursor.getColumnIndexOrThrow(COL_MSG_TEXT);
                int imageIdx = cursor.getColumnIndexOrThrow(COL_MSG_IMAGE_URI);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_MSG_TIMESTAMP);
                int sentIdx = cursor.getColumnIndexOrThrow(COL_MSG_IS_SENT_BY_ME);
                int statusIdx = cursor.getColumnIndex(COL_MSG_STATUS);

                while (cursor.moveToNext()) {
                    String id = cursor.getString(idIdx);
                    String cId = cursor.getString(chatIdIdx);
                    String text = cursor.getString(textIdx);
                    String image = cursor.getString(imageIdx);
                    String time = cursor.getString(timeIdx);
                    boolean isSent = cursor.getInt(sentIdx) == 1;
                    String status = statusIdx != -1 ? cursor.getString(statusIdx) : ChatMessage.STATUS_SENT;

                    list.add(new ChatMessage(id, cId, text, image, time, isSent, status));
                }
            } finally {
                cursor.close();
            }
        }
        return list;
    }

    public synchronized List<ChatMessage> searchAllMessages(String query) {
        List<ChatMessage> list = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) return list;

        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_MESSAGES,
                null,
                COL_MSG_TEXT + " LIKE ?",
                new String[]{"%" + query.trim() + "%"},
                null,
                null,
                COL_MSG_CREATED_AT + " DESC"
        );

        if (cursor != null) {
            try {
                int idIdx = cursor.getColumnIndexOrThrow(COL_MSG_ID);
                int chatIdIdx = cursor.getColumnIndexOrThrow(COL_MSG_CHAT_ID);
                int textIdx = cursor.getColumnIndexOrThrow(COL_MSG_TEXT);
                int imageIdx = cursor.getColumnIndexOrThrow(COL_MSG_IMAGE_URI);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_MSG_TIMESTAMP);
                int sentIdx = cursor.getColumnIndexOrThrow(COL_MSG_IS_SENT_BY_ME);
                int statusIdx = cursor.getColumnIndex(COL_MSG_STATUS);

                while (cursor.moveToNext()) {
                    String id = cursor.getString(idIdx);
                    String cId = cursor.getString(chatIdIdx);
                    String text = cursor.getString(textIdx);
                    String image = cursor.getString(imageIdx);
                    String time = cursor.getString(timeIdx);
                    boolean isSent = cursor.getInt(sentIdx) == 1;
                    String status = statusIdx != -1 ? cursor.getString(statusIdx) : ChatMessage.STATUS_SENT;

                    list.add(new ChatMessage(id, cId, text, image, time, isSent, status));
                }
            } finally {
                cursor.close();
            }
        }
        return list;
    }

    // ==================== CONTACTS CRUD ====================

    public synchronized void insertOrUpdateContact(ChatContact contact) {
        if (contact == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_CONTACT_ID, contact.getId());
        values.put(COL_CONTACT_NAME, contact.getName());
        values.put(COL_CONTACT_PHONE, contact.getPhoneNumber());
        values.put(COL_CONTACT_AVATAR_COLOR, contact.getAvatarColorHex() != null ? contact.getAvatarColorHex() : "#4CAF50");
        values.put(COL_CONTACT_LAST_MSG, contact.getLastMessage());
        values.put(COL_CONTACT_LAST_TIME, contact.getLastMessageTime());
        values.put(COL_CONTACT_UPDATED_AT, System.currentTimeMillis());

        db.insertWithOnConflict(TABLE_CONTACTS, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public synchronized void updateContactLastMessage(String contactId, String preview, String time) {
        if (contactId == null) return;
        SQLiteDatabase db = getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_CONTACT_LAST_MSG, preview);
        values.put(COL_CONTACT_LAST_TIME, time);
        values.put(COL_CONTACT_UPDATED_AT, System.currentTimeMillis());

        db.update(TABLE_CONTACTS, values, COL_CONTACT_ID + " = ?", new String[]{contactId});
    }

    public synchronized List<ChatContact> getAllContacts() {
        List<ChatContact> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_CONTACTS,
                null,
                null,
                null,
                null,
                null,
                COL_CONTACT_UPDATED_AT + " DESC"
        );

        if (cursor != null) {
            try {
                int idIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_ID);
                int nameIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_NAME);
                int phoneIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_PHONE);
                int colorIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_AVATAR_COLOR);
                int lastMsgIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_LAST_MSG);
                int timeIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_LAST_TIME);

                while (cursor.moveToNext()) {
                    String id = cursor.getString(idIdx);
                    String name = cursor.getString(nameIdx);
                    String phone = cursor.getString(phoneIdx);
                    String color = cursor.getString(colorIdx);
                    String lastMsg = cursor.getString(lastMsgIdx);
                    String time = cursor.getString(timeIdx);

                    list.add(new ChatContact(id, name, phone, color != null ? color : "#4CAF50", lastMsg, time));
                }
            } finally {
                cursor.close();
            }
        }
        return list;
    }

    public synchronized ChatContact getContactById(String id) {
        if (id == null) return null;
        SQLiteDatabase db = getReadableDatabase();
        Cursor cursor = db.query(
                TABLE_CONTACTS,
                null,
                COL_CONTACT_ID + " = ?",
                new String[]{id},
                null,
                null,
                null
        );

        if (cursor != null) {
            try {
                if (cursor.moveToFirst()) {
                    int idIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_ID);
                    int nameIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_NAME);
                    int phoneIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_PHONE);
                    int colorIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_AVATAR_COLOR);
                    int lastMsgIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_LAST_MSG);
                    int timeIdx = cursor.getColumnIndexOrThrow(COL_CONTACT_LAST_TIME);

                    String cId = cursor.getString(idIdx);
                    String name = cursor.getString(nameIdx);
                    String phone = cursor.getString(phoneIdx);
                    String color = cursor.getString(colorIdx);
                    String lastMsg = cursor.getString(lastMsgIdx);
                    String time = cursor.getString(timeIdx);

                    return new ChatContact(cId, name, phone, color != null ? color : "#4CAF50", lastMsg, time);
                }
            } finally {
                cursor.close();
            }
        }
        return null;
    }

    public synchronized void deleteContact(String contactId) {
        if (contactId == null) return;
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_CONTACTS, COL_CONTACT_ID + " = ?", new String[]{contactId});
        db.delete(TABLE_MESSAGES, COL_MSG_CHAT_ID + " = ?", new String[]{contactId});
    }

    public synchronized void deleteContactByName(String name) {
        if (name == null) return;
        SQLiteDatabase db = getWritableDatabase();
        Cursor cursor = db.query(TABLE_CONTACTS, new String[]{COL_CONTACT_ID}, COL_CONTACT_NAME + " LIKE ?", new String[]{name}, null, null, null);
        if (cursor != null) {
            try {
                while (cursor.moveToNext()) {
                    String id = cursor.getString(0);
                    db.delete(TABLE_MESSAGES, COL_MSG_CHAT_ID + " = ?", new String[]{id});
                }
            } finally {
                cursor.close();
            }
        }
        db.delete(TABLE_CONTACTS, COL_CONTACT_NAME + " LIKE ?", new String[]{name});
    }
}
