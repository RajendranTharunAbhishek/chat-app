package uk.ac.wlv.simplechatapplication.utils;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import uk.ac.wlv.simplechatapplication.database.ChatDatabaseHelper;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;

public class ChatRepository {

    private static ChatRepository instance;

    private ChatDatabaseHelper dbHelper;
    private Context appContext;
    private final List<ChatContact> contactsList = new ArrayList<>();
    private final Map<String, List<ChatMessage>> chatMessagesMap = new HashMap<>();

    public interface OnDataChangeListener {
        void onDataChanged();
    }

    public interface OnPendingMessagesSentListener {
        void onPendingMessagesSent(int count);
    }

    private final List<OnDataChangeListener> listeners = new ArrayList<>();
    private final List<OnPendingMessagesSentListener> pendingSentListeners = new ArrayList<>();

    private ChatRepository() {
    }

    public static synchronized ChatRepository getInstance() {
        if (instance == null) {
            instance = new ChatRepository();
        }
        return instance;
    }

    public synchronized void init(Context context) {
        if (context != null) {
            appContext = context.getApplicationContext();
            if (dbHelper == null) {
                dbHelper = new ChatDatabaseHelper(appContext);
                loadDataFromDatabase();
            }
            if (NetworkUtils.isConnected(appContext)) {
                sendPendingMessages();
            }
        }
    }

    private void loadDataFromDatabase() {
        if (dbHelper != null) {
            dbHelper.deleteContactByName("JohnDoe");
            dbHelper.deleteContactByName("John Doe");
            contactsList.clear();
            contactsList.addAll(dbHelper.getAllContacts());
            chatMessagesMap.clear();
        }
    }

    public void addListener(OnDataChangeListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(OnDataChangeListener listener) {
        listeners.remove(listener);
    }

    public void addPendingSentListener(OnPendingMessagesSentListener listener) {
        if (listener != null && !pendingSentListeners.contains(listener)) {
            pendingSentListeners.add(listener);
        }
    }

    public void removePendingSentListener(OnPendingMessagesSentListener listener) {
        pendingSentListeners.remove(listener);
    }

    private void notifyListeners() {
        for (OnDataChangeListener listener : listeners) {
            listener.onDataChanged();
        }
    }

    public List<ChatContact> getContactsList() {
        return new ArrayList<>(contactsList);
    }

    /**
     * Returns contacts for the Chats page. All added or device-selected contacts
     * are displayed in the chats list, ordered by most recently active.
     */
    public List<ChatContact> getRecentChatsList() {
        return new ArrayList<>(contactsList);
    }

    public ChatContact getContactById(String id) {
        if (id == null) return null;
        for (ChatContact c : contactsList) {
            if (c.getId().equals(id)) return c;
        }
        if (dbHelper != null) {
            ChatContact contact = dbHelper.getContactById(id);
            if (contact != null) {
                contactsList.add(contact);
                return contact;
            }
        }
        return null;
    }

    private String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.replaceAll("[^0-9+]", "");
    }

    public void addContact(ChatContact contact) {
        if (contact == null) return;
        String newNormPhone = normalizePhone(contact.getPhoneNumber());
        // Prevent duplicate IDs or phone numbers if exists
        for (int i = 0; i < contactsList.size(); i++) {
            ChatContact existing = contactsList.get(i);
            boolean sameId = existing.getId().equals(contact.getId());
            boolean samePhone = !newNormPhone.isEmpty() && normalizePhone(existing.getPhoneNumber()).equals(newNormPhone);
            boolean sameName = existing.getName().equalsIgnoreCase(contact.getName());

            if (sameId || samePhone || (newNormPhone.isEmpty() && sameName)) {
                existing.setName(contact.getName());
                if (!contact.getPhoneNumber().isEmpty()) {
                    existing.setPhoneNumber(contact.getPhoneNumber());
                }
                // Move existing contact to the front
                contactsList.remove(i);
                contactsList.add(0, existing);
                if (dbHelper != null) {
                    dbHelper.insertOrUpdateContact(existing);
                }
                notifyListeners();
                return;
            }
        }
        contactsList.add(0, contact);
        if (dbHelper != null) {
            dbHelper.insertOrUpdateContact(contact);
        }
        if (!chatMessagesMap.containsKey(contact.getId())) {
            chatMessagesMap.put(contact.getId(), new ArrayList<>());
        }
        notifyListeners();
    }

    public List<ChatMessage> getMessagesForChat(String chatId) {
        if (chatId == null) return new ArrayList<>();
        List<ChatMessage> list = chatMessagesMap.get(chatId);
        if (list == null) {
            if (dbHelper != null) {
                list = dbHelper.getMessagesForChat(chatId);
                // Migrate any legacy content:// URIs to local internal storage if still accessible
                if (appContext != null && list != null) {
                    for (ChatMessage msg : list) {
                        if (msg.hasImage() && msg.getImageUri().startsWith("content://")) {
                            try {
                                String savedUri = ImageUtils.saveImageLocally(appContext, android.net.Uri.parse(msg.getImageUri()), msg.getId());
                                if (savedUri != null && !savedUri.equals(msg.getImageUri())) {
                                    msg.setImageUri(savedUri);
                                    dbHelper.updateMessageImageUri(msg.getId(), savedUri);
                                }
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
            } else {
                list = new ArrayList<>();
            }
            chatMessagesMap.put(chatId, list);
        }
        return new ArrayList<>(list);
    }

    public synchronized List<ChatMessage> searchAllMessages(String query) {
        if (query == null || query.trim().isEmpty()) return new ArrayList<>();
        if (dbHelper != null) {
            return dbHelper.searchAllMessages(query);
        }
        List<ChatMessage> results = new ArrayList<>();
        String lower = query.toLowerCase();
        for (List<ChatMessage> list : chatMessagesMap.values()) {
            for (ChatMessage msg : list) {
                if (msg.hasText() && msg.getText().toLowerCase().contains(lower)) {
                    results.add(msg);
                }
            }
        }
        return results;
    }

    public void sendMessage(ChatMessage message) {
        if (message == null) return;

        // Offline Queue: When mobile data / internet is OFF, message is saved as PENDING in SQLite.
        // Once network turns ON, it will be automatically sent.
        boolean isConnected = NetworkUtils.isConnected(appContext);
        if (isConnected) {
            message.setStatus(ChatMessage.STATUS_SENT);
        } else {
            message.setStatus(ChatMessage.STATUS_PENDING);
        }

        List<ChatMessage> list = chatMessagesMap.get(message.getChatId());
        if (list == null) {
            if (dbHelper != null) {
                list = dbHelper.getMessagesForChat(message.getChatId());
            } else {
                list = new ArrayList<>();
            }
            chatMessagesMap.put(message.getChatId(), list);
        }
        list.add(message);

        // Save message in SQLite with its status (pending or sent)
        if (dbHelper != null) {
            dbHelper.insertMessage(message);
        }

        // Update contact last message preview and move to top
        ChatContact contact = getContactById(message.getChatId());
        if (contact != null) {
            String preview = message.hasText() ? message.getText() : "image";
            contact.setLastMessage(preview);
            contact.setLastMessageTime(message.getTimestamp());
            contactsList.remove(contact);
            contactsList.add(0, contact);
            if (dbHelper != null) {
                dbHelper.updateContactLastMessage(contact.getId(), preview, message.getTimestamp());
            }
        }

        notifyListeners();
    }

    /**
     * Sends all messages that are currently marked as pending in the SQLite database,
     * transitioning their status to SENT and notifying UI listeners.
     * @return the number of pending messages that were sent.
     */
    public synchronized int sendPendingMessages() {
        if (dbHelper == null) return 0;
        if (appContext != null && !NetworkUtils.isConnected(appContext)) {
            return 0;
        }

        List<ChatMessage> pendingMessages = dbHelper.getPendingMessages();
        if (pendingMessages.isEmpty()) {
            return 0;
        }

        // 1. Mark all pending messages as sent in SQLite database
        dbHelper.markAllPendingMessagesAsSent();

        // 2. Update in-memory message caches
        for (List<ChatMessage> chatList : chatMessagesMap.values()) {
            for (ChatMessage msg : chatList) {
                if (msg.isPending()) {
                    msg.setStatus(ChatMessage.STATUS_SENT);
                }
            }
        }

        // 3. Update contact previews if needed
        for (ChatMessage msg : pendingMessages) {
            ChatContact contact = getContactById(msg.getChatId());
            if (contact != null) {
                String preview = msg.hasText() ? msg.getText() : "image";
                contact.setLastMessage(preview);
                contact.setLastMessageTime(msg.getTimestamp());
                if (dbHelper != null) {
                    dbHelper.updateContactLastMessage(contact.getId(), preview, msg.getTimestamp());
                }
            }
        }

        notifyListeners();
        for (OnPendingMessagesSentListener listener : new ArrayList<>(pendingSentListeners)) {
            listener.onPendingMessagesSent(pendingMessages.size());
        }
        return pendingMessages.size();
    }

    public int getPendingMessagesCount() {
        if (dbHelper == null) return 0;
        return dbHelper.getPendingMessages().size();
    }

    public void editMessage(String chatId, String messageId, String newText) {
        if (chatId == null || messageId == null) return;
        List<ChatMessage> list = chatMessagesMap.get(chatId);
        if (list == null && dbHelper != null) {
            list = dbHelper.getMessagesForChat(chatId);
            chatMessagesMap.put(chatId, list);
        }
        if (list != null) {
            for (ChatMessage msg : list) {
                if (msg.getId().equals(messageId)) {
                    msg.setText(newText);
                    break;
                }
            }
            if (dbHelper != null) {
                dbHelper.updateMessageText(messageId, newText);
            }

            // Update contact last message preview
            ChatContact contact = getContactById(chatId);
            if (contact != null && !list.isEmpty()) {
                ChatMessage last = list.get(list.size() - 1);
                String preview = last.hasText() ? last.getText() : "image";
                contact.setLastMessage(preview);
                contact.setLastMessageTime(last.getTimestamp());
                if (dbHelper != null) {
                    dbHelper.updateContactLastMessage(chatId, preview, last.getTimestamp());
                }
            }
            notifyListeners();
        }
    }

    public void deleteMessage(String chatId, String messageId) {
        if (chatId == null || messageId == null) return;
        List<ChatMessage> list = chatMessagesMap.get(chatId);
        if (list == null && dbHelper != null) {
            list = dbHelper.getMessagesForChat(chatId);
            chatMessagesMap.put(chatId, list);
        }
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).getId().equals(messageId)) {
                    ChatMessage removed = list.remove(i);
                    if (removed != null && removed.hasImage()) {
                        ImageUtils.deleteImageFile(removed.getImageUri());
                    }
                    break;
                }
            }
            if (dbHelper != null) {
                dbHelper.deleteMessage(messageId);
            }

            // Update contact last message preview
            ChatContact contact = getContactById(chatId);
            if (contact != null) {
                if (!list.isEmpty()) {
                    ChatMessage last = list.get(list.size() - 1);
                    String preview = last.hasText() ? last.getText() : "image";
                    contact.setLastMessage(preview);
                    contact.setLastMessageTime(last.getTimestamp());
                    if (dbHelper != null) {
                        dbHelper.updateContactLastMessage(chatId, preview, last.getTimestamp());
                    }
                } else {
                    contact.setLastMessage("last message");
                    contact.setLastMessageTime("Just now");
                    if (dbHelper != null) {
                        dbHelper.updateContactLastMessage(chatId, "last message", "Just now");
                    }
                }
            }
            notifyListeners();
        }
    }

    public void deleteMessages(String chatId, Collection<String> messageIds) {
        if (chatId == null || messageIds == null || messageIds.isEmpty()) return;
        List<ChatMessage> list = chatMessagesMap.get(chatId);
        if (list == null && dbHelper != null) {
            list = dbHelper.getMessagesForChat(chatId);
            chatMessagesMap.put(chatId, list);
        }
        if (list != null) {
            for (ChatMessage msg : list) {
                if (messageIds.contains(msg.getId()) && msg.hasImage()) {
                    ImageUtils.deleteImageFile(msg.getImageUri());
                }
            }
            list.removeIf(msg -> messageIds.contains(msg.getId()));
            if (dbHelper != null) {
                dbHelper.deleteMessages(messageIds);
            }

            ChatContact contact = getContactById(chatId);
            if (contact != null) {
                if (!list.isEmpty()) {
                    ChatMessage last = list.get(list.size() - 1);
                    String preview = last.hasText() ? last.getText() : "image";
                    contact.setLastMessage(preview);
                    contact.setLastMessageTime(last.getTimestamp());
                    if (dbHelper != null) {
                        dbHelper.updateContactLastMessage(chatId, preview, last.getTimestamp());
                    }
                } else {
                    contact.setLastMessage("last message");
                    contact.setLastMessageTime("Just now");
                    if (dbHelper != null) {
                        dbHelper.updateContactLastMessage(chatId, "last message", "Just now");
                    }
                }
            }
            notifyListeners();
        }
    }

    public synchronized void deleteContact(String contactId) {
        if (contactId == null) return;
        contactsList.removeIf(c -> contactId.equals(c.getId()));
        List<ChatMessage> msgs = chatMessagesMap.remove(contactId);
        if (msgs != null) {
            for (ChatMessage msg : msgs) {
                if (msg.hasImage()) {
                    ImageUtils.deleteImageFile(msg.getImageUri());
                }
            }
        }
        if (dbHelper != null) {
            dbHelper.deleteContact(contactId);
        }
        notifyListeners();
    }

    public synchronized void deleteContactByName(String name) {
        if (name == null) return;
        List<String> idsToRemove = new ArrayList<>();
        for (ChatContact c : contactsList) {
            if (c.getName() != null && c.getName().toLowerCase().contains(name.toLowerCase())) {
                idsToRemove.add(c.getId());
            }
        }
        for (String id : idsToRemove) {
            deleteContact(id);
        }
        if (dbHelper != null) {
            dbHelper.deleteContactByName(name);
        }
        notifyListeners();
    }
}
