package uk.ac.wlv.simplechatapplication.model;

import android.content.Context;

import java.io.Serializable;

import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;

public class ChatContact implements Serializable {
    private String id;
    private String name;
    private String phoneNumber;
    private String avatarColorHex;
    private String lastMessage;
    private String lastMessageTime;
    private boolean isOnline;

    public ChatContact(String id, String name, String phoneNumber, String avatarColorHex, String lastMessage, String lastMessageTime) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.avatarColorHex = avatarColorHex;
        this.lastMessage = lastMessage;
        this.lastMessageTime = lastMessageTime;
        this.isOnline = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocalizedName(Context context) {
        if (context == null || name == null) return name;
        String lang = LocaleHelper.getLanguage(context);

        if ("si".equalsIgnoreCase(lang)) {
            return getSinhalaName(name);
        } else if ("ta".equalsIgnoreCase(lang)) {
            return getTamilName(name);
        }
        return name;
    }

    private static String getSinhalaName(String inputName) {
        if (inputName == null) return "";
        String trimmed = inputName.trim();
        if ("Shehan Sameera".equalsIgnoreCase(trimmed)) return "ෂෙහාන් සමීර";
        if ("Sandun Sathsara".equalsIgnoreCase(trimmed)) return "සඳුන් සත්සර";
        if ("Tharun Abhishek".equalsIgnoreCase(trimmed)) return "තරුන් අභිෂේක්";
        if ("User 01".equalsIgnoreCase(trimmed)) return "පරිශීලක 01";
        if ("User 02".equalsIgnoreCase(trimmed)) return "පරිශීලක 02";
        if ("User 03".equalsIgnoreCase(trimmed)) return "පරිශීලක 03";

        return transliterateName(trimmed, true);
    }

    private static String getTamilName(String inputName) {
        if (inputName == null) return "";
        String trimmed = inputName.trim();
        if ("Shehan Sameera".equalsIgnoreCase(trimmed)) return "ஷெஹான் சமீர";
        if ("Sandun Sathsara".equalsIgnoreCase(trimmed)) return "சந்தூன் சத்சர";
        if ("Tharun Abhishek".equalsIgnoreCase(trimmed)) return "தருண் அபிஷேக்";
        if ("User 01".equalsIgnoreCase(trimmed)) return "பயனர் 01";
        if ("User 02".equalsIgnoreCase(trimmed)) return "பயனர் 02";
        if ("User 03".equalsIgnoreCase(trimmed)) return "பயனர் 03";

        return transliterateName(trimmed, false);
    }

    private static String transliterateName(String text, boolean isSinhala) {
        if (text == null || text.isEmpty()) return text;
        String lower = text.toLowerCase();

        if (isSinhala) {
            String res = lower
                    .replace("shehan", "ෂෙහාන්")
                    .replace("sameera", "සමීර")
                    .replace("sandun", "සඳුන්")
                    .replace("sathsara", "සත්සර")
                    .replace("tharun", "තරුන්")
                    .replace("abhishek", "අභිෂේක්")
                    .replace("user", "පරිශීලක")
                    .replace("nimal", "නිමල්")
                    .replace("kamal", "කමල්")
                    .replace("amal", "අමල්")
                    .replace("kasun", "කසුන්")
                    .replace("perera", "පෙරේරා")
                    .replace("silva", "සිල්වා")
                    .replace("fernando", "ෆර්ඩිනැන්ඩු");
            if (!res.equals(lower)) {
                return capitalizeWords(res);
            }
        } else {
            String res = lower
                    .replace("shehan", "ஷெஹான்")
                    .replace("sameera", "சமீர")
                    .replace("sandun", "சந்தூன்")
                    .replace("sathsara", "சத்சர")
                    .replace("tharun", "தருண்")
                    .replace("abhishek", "அபிஷேக்")
                    .replace("user", "பயனர்")
                    .replace("nimal", "நிமல்")
                    .replace("kamal", "கமல்")
                    .replace("amal", "அமல்")
                    .replace("kasun", "கசுன்")
                    .replace("perera", "பெரேரா")
                    .replace("silva", "சில்வா")
                    .replace("fernando", "பெர்னாண்டோ");
            if (!res.equals(lower)) {
                return capitalizeWords(res);
            }
        }

        return text;
    }

    private static String capitalizeWords(String str) {
        if (str == null || str.isEmpty()) return str;
        String[] words = str.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            if (word.length() > 0) {
                sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
            }
        }
        return sb.toString().trim();
    }

    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }

    public String getAvatarColorHex() { return avatarColorHex; }
    public void setAvatarColorHex(String avatarColorHex) { this.avatarColorHex = avatarColorHex; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public String getLocalizedLastMessage(Context context) {
        if (lastMessage == null || context == null) return lastMessage;
        if (lastMessage.equalsIgnoreCase("last message") ||
            lastMessage.equals("අවසාන පණිවිඩය") ||
            lastMessage.equals("கடைசி செய்தி")) {
            return context.getString(uk.ac.wlv.simplechatapplication.R.string.mock_last_message);
        }
        return lastMessage;
    }

    public String getLastMessageTime() { return lastMessageTime; }
    public void setLastMessageTime(String lastMessageTime) { this.lastMessageTime = lastMessageTime; }

    public boolean isOnline() { return isOnline; }
    public void setOnline(boolean online) { isOnline = online; }
}
