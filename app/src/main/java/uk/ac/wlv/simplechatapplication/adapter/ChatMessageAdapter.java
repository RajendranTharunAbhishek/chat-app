package uk.ac.wlv.simplechatapplication.adapter;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;
import uk.ac.wlv.simplechatapplication.utils.ImageUtils;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.ViewHolder> {

    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    public interface OnMessageClickListener {
        void onMessageClick(ChatMessage message, View bubbleView);
    }

    public interface OnMessageSelectionListener {
        void onSelectionChanged(int selectedCount);
    }

    private List<ChatMessage> messages = new ArrayList<>();
    private OnMessageClickListener messageClickListener;
    private OnMessageSelectionListener selectionListener;
    private String searchQuery = "";
    private String highlightedMessageId = null;

    private final Set<String> selectedMessageIds = new HashSet<>();
    private boolean isSelectionMode = false;

    public void setOnMessageClickListener(OnMessageClickListener listener) {
        this.messageClickListener = listener;
    }

    public void setOnMessageSelectionListener(OnMessageSelectionListener listener) {
        this.selectionListener = listener;
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public Set<String> getSelectedMessageIds() {
        return new HashSet<>(selectedMessageIds);
    }

    public void startSelection(String initialMessageId) {
        isSelectionMode = true;
        selectedMessageIds.clear();
        if (initialMessageId != null) {
            selectedMessageIds.add(initialMessageId);
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedMessageIds.size());
        }
    }

    public void toggleSelection(String messageId) {
        if (!isSelectionMode) {
            startSelection(messageId);
            return;
        }
        if (selectedMessageIds.contains(messageId)) {
            selectedMessageIds.remove(messageId);
        } else {
            selectedMessageIds.add(messageId);
        }
        if (selectedMessageIds.isEmpty()) {
            clearSelection();
        } else {
            notifyDataSetChanged();
            if (selectionListener != null) {
                selectionListener.onSelectionChanged(selectedMessageIds.size());
            }
        }
    }

    public void selectAll() {
        if (!isSelectionMode) {
            isSelectionMode = true;
        }
        selectedMessageIds.clear();
        for (ChatMessage msg : messages) {
            selectedMessageIds.add(msg.getId());
        }
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(selectedMessageIds.size());
        }
    }

    public void clearSelection() {
        isSelectionMode = false;
        selectedMessageIds.clear();
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(0);
        }
    }

    public void setMessages(List<ChatMessage> messages) {
        this.messages = messages;
        notifyDataSetChanged();
    }

    public List<ChatMessage> getMessages() {
        return messages;
    }

    public void setSearchQuery(String query) {
        this.searchQuery = query != null ? query : "";
        notifyDataSetChanged();
    }

    public void setHighlightedMessageId(String id) {
        this.highlightedMessageId = id;
        notifyDataSetChanged();
    }

    public void addMessage(ChatMessage message) {
        this.messages.add(message);
        notifyItemInserted(this.messages.size() - 1);
    }

    @Override
    public int getItemViewType(int position) {
        ChatMessage message = messages.get(position);
        return message.isSentByMe() ? TYPE_SENT : TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layoutRes = viewType == TYPE_SENT ? R.layout.item_message_sent : R.layout.item_message_received;
        View v = LayoutInflater.from(parent.getContext()).inflate(layoutRes, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChatMessage message = messages.get(position);

        // Handle Text with search query highlighting
        if (message.hasText()) {
            holder.tvMessageText.setVisibility(View.VISIBLE);
            holder.tvMessageText.setText(getHighlightedText(message.getText(), searchQuery));
        } else {
            holder.tvMessageText.setVisibility(View.GONE);
        }

        // Handle Image
        if (message.hasImage()) {
            holder.ivMessageImage.setVisibility(View.VISIBLE);
            ImageUtils.loadImageIntoView(holder.ivMessageImage, message.getImageUri(), 500, 400);
        } else {
            holder.ivMessageImage.setVisibility(View.GONE);
        }

        holder.tvTimestamp.setText(message.getTimestamp());
        if (holder.ivMessageStatus != null) {
            if (message.isPending()) {
                holder.ivMessageStatus.setImageResource(R.drawable.ic_pending_clock);
                holder.ivMessageStatus.setImageTintList(ColorStateList.valueOf(Color.parseColor("#777777")));
            } else {
                holder.ivMessageStatus.setImageResource(R.drawable.ic_double_check);
                holder.ivMessageStatus.setImageTintList(ColorStateList.valueOf(Color.parseColor("#FF3B47")));
            }
        }

        boolean isSelected = isSelectionMode && selectedMessageIds.contains(message.getId());

        if (holder.ivSelectCheck != null) {
            if (isSelectionMode) {
                holder.ivSelectCheck.setVisibility(View.VISIBLE);
                holder.ivSelectCheck.setImageResource(isSelected ? R.drawable.ic_check_circle_filled : R.drawable.ic_check_circle_outline);
            } else {
                holder.ivSelectCheck.setVisibility(View.GONE);
            }
        }

        holder.itemView.setBackgroundColor(Color.TRANSPARENT);

        View targetClickView = holder.layoutBubble != null ? holder.layoutBubble : holder.itemView;

        if (highlightedMessageId != null && highlightedMessageId.equals(message.getId())) {
            targetClickView.setScaleX(1.03f);
            targetClickView.setScaleY(1.03f);
            targetClickView.setAlpha(1.0f);
        } else {
            targetClickView.setScaleX(1.0f);
            targetClickView.setScaleY(1.0f);
            targetClickView.setAlpha(1.0f);
        }

        View.OnClickListener clickListener = v -> {
            if (isSelectionMode) {
                toggleSelection(message.getId());
            } else {
                if (messageClickListener != null) {
                    messageClickListener.onMessageClick(message, targetClickView);
                }
            }
        };

        View.OnLongClickListener longClickListener = v -> {
            if (!isSelectionMode) {
                startSelection(message.getId());
            } else {
                toggleSelection(message.getId());
            }
            return true;
        };

        targetClickView.setOnClickListener(clickListener);
        targetClickView.setOnLongClickListener(longClickListener);
        holder.itemView.setOnClickListener(clickListener);
        holder.itemView.setOnLongClickListener(longClickListener);
    }

    private CharSequence getHighlightedText(String text, String query) {
        if (query == null || query.trim().isEmpty() || text == null) {
            return text;
        }
        SpannableString spannable = new SpannableString(text);
        String lowerText = text.toLowerCase();
        String lowerQuery = query.toLowerCase();
        int index = lowerText.indexOf(lowerQuery);
        while (index >= 0) {
            spannable.setSpan(
                    new BackgroundColorSpan(Color.parseColor("#FFE082")),
                    index,
                    index + query.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            spannable.setSpan(
                    new ForegroundColorSpan(Color.parseColor("#B71C1C")),
                    index,
                    index + query.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            index = lowerText.indexOf(lowerQuery, index + query.length());
        }
        return spannable;
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessageText, tvTimestamp;
        ImageView ivMessageImage, ivMessageStatus, ivSelectCheck;
        View layoutBubble;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutBubble = itemView.findViewById(R.id.layoutBubble);
            tvMessageText = itemView.findViewById(R.id.tvMessageText);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            ivMessageStatus = itemView.findViewById(R.id.ivMessageStatus);
            ivSelectCheck = itemView.findViewById(R.id.ivSelectCheck);
        }
    }
}
