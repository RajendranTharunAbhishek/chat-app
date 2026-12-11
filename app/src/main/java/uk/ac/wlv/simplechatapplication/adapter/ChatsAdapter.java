package uk.ac.wlv.simplechatapplication.adapter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;

public class ChatsAdapter extends RecyclerView.Adapter<ChatsAdapter.ViewHolder> {

    public interface OnChatClickListener {
        void onChatClick(ChatContact contact);
        default void onMessageSearchResultClick(ChatContact contact, ChatMessage message, String query) {
            onChatClick(contact);
        }
        default void onChatLongClick(ChatContact contact) {
        }
    }

    public static class MessageSearchResultItem {
        private final ChatContact contact;
        private final ChatMessage message;

        public MessageSearchResultItem(ChatContact contact, ChatMessage message) {
            this.contact = contact;
            this.message = message;
        }

        public ChatContact getContact() { return contact; }
        public ChatMessage getMessage() { return message; }
    }

    private List<ChatContact> contacts = new ArrayList<>();
    private List<MessageSearchResultItem> searchResults = new ArrayList<>();
    private boolean isMessageSearchMode = false;
    private String searchQuery = "";
    private final OnChatClickListener listener;

    public ChatsAdapter(OnChatClickListener listener) {
        this.listener = listener;
    }

    public void setContacts(List<ChatContact> contacts) {
        this.isMessageSearchMode = false;
        this.contacts = contacts != null ? contacts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setMessageSearchResults(List<MessageSearchResultItem> results, String query) {
        this.isMessageSearchMode = true;
        this.searchResults = results != null ? results : new ArrayList<>();
        this.searchQuery = query != null ? query : "";
        notifyDataSetChanged();
    }

    public void clearMessageSearch() {
        this.isMessageSearchMode = false;
        this.searchResults.clear();
        this.searchQuery = "";
        notifyDataSetChanged();
    }

    public boolean isMessageSearchMode() {
        return isMessageSearchMode;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Context context = holder.itemView.getContext();

        if (holder.ivAvatar != null) {
            holder.ivAvatar.setImageResource(R.drawable.ic_user_avatar);
        }

        if (isMessageSearchMode) {
            if (position < 0 || position >= searchResults.size()) return;
            MessageSearchResultItem item = searchResults.get(position);
            ChatContact contact = item.getContact();
            ChatMessage message = item.getMessage();

            String contactName = contact.getLocalizedName(context);
            holder.tvContactName.setText(contactName);
            holder.tvTime.setText(message.getTimestamp());

            // Build output message with contact name in front and highlighted query
            String messageText = message.hasText() ? message.getText() : (message.hasImage() ? "[Image]" : "");
            String prefix = contactName + ": ";
            SpannableStringBuilder ssb = new SpannableStringBuilder();
            ssb.append(prefix);
            ssb.setSpan(new StyleSpan(Typeface.BOLD), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#000000")), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

            int msgStart = ssb.length();
            ssb.append(messageText);

            if (!searchQuery.trim().isEmpty() && messageText.length() > 0) {
                String lowerMsg = messageText.toLowerCase();
                String lowerQuery = searchQuery.toLowerCase();
                int idx = lowerMsg.indexOf(lowerQuery);
                while (idx >= 0) {
                    int start = msgStart + idx;
                    int end = start + searchQuery.length();
                    ssb.setSpan(new BackgroundColorSpan(Color.parseColor("#FFE082")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    ssb.setSpan(new ForegroundColorSpan(Color.parseColor("#B71C1C")), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    idx = lowerMsg.indexOf(lowerQuery, idx + searchQuery.length());
                }
            }

            holder.tvLastMessage.setText(ssb);

            if (holder.ivMessageStatusIcon != null) {
                if (message.isSentByMe()) {
                    holder.ivMessageStatusIcon.setVisibility(View.VISIBLE);
                    if (message.isPending()) {
                        holder.ivMessageStatusIcon.setImageResource(R.drawable.ic_pending_clock);
                        holder.ivMessageStatusIcon.setColorFilter(Color.parseColor("#777777"));
                    } else {
                        holder.ivMessageStatusIcon.setImageResource(R.drawable.ic_double_check);
                        holder.ivMessageStatusIcon.setColorFilter(Color.parseColor("#FF3B47"));
                    }
                } else {
                    holder.ivMessageStatusIcon.setVisibility(View.GONE);
                }
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onMessageSearchResultClick(contact, message, searchQuery);
                }
            });
        } else {
            if (position < 0 || position >= contacts.size()) return;
            ChatContact contact = contacts.get(position);
            holder.tvContactName.setText(contact.getLocalizedName(context));
            holder.tvLastMessage.setText(contact.getLocalizedLastMessage(context));
            holder.tvTime.setText(contact.getLastMessageTime());

            if (holder.ivMessageStatusIcon != null) {
                holder.ivMessageStatusIcon.setVisibility(View.VISIBLE);
                holder.ivMessageStatusIcon.setImageResource(R.drawable.ic_double_check);
                holder.ivMessageStatusIcon.setColorFilter(Color.parseColor("#000000"));
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onChatClick(contact);
                }
            });

            holder.itemView.setOnLongClickListener(v -> {
                if (listener != null) {
                    listener.onChatLongClick(contact);
                    return true;
                }
                return false;
            });
        }
    }

    @Override
    public int getItemCount() {
        return isMessageSearchMode ? searchResults.size() : contacts.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvContactName, tvLastMessage, tvTime;
        ImageView ivAvatar, ivMessageStatusIcon;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvContactName = itemView.findViewById(R.id.tvContactName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            ivMessageStatusIcon = itemView.findViewById(R.id.ivMessageStatusIcon);
        }
    }
}
