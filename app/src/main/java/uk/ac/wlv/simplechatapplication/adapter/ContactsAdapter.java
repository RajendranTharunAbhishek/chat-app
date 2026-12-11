package uk.ac.wlv.simplechatapplication.adapter;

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

public class ContactsAdapter extends RecyclerView.Adapter<ContactsAdapter.ViewHolder> {

    public interface OnContactClickListener {
        void onContactClick(ChatContact contact);
        default void onContactLongClick(ChatContact contact) {
        }
    }

    private List<ChatContact> contacts = new ArrayList<>();
    private final OnContactClickListener listener;

    public ContactsAdapter(OnContactClickListener listener) {
        this.listener = listener;
    }

    public void setContacts(List<ChatContact> contacts) {
        this.contacts = contacts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_contact, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChatContact contact = contacts.get(position);
        holder.tvContactName.setText(contact.getLocalizedName(holder.itemView.getContext()));
        holder.tvPhoneNumber.setText(contact.getPhoneNumber());
        holder.tvTime.setText(contact.getLastMessageTime());

        if (holder.ivAvatar != null) {
            holder.ivAvatar.setImageResource(R.drawable.ic_user_avatar);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onContactClick(contact);
        });

        holder.itemView.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onContactLongClick(contact);
                return true;
            }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return contacts.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvContactName, tvPhoneNumber, tvTime;
        ImageView ivAvatar;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvContactName = itemView.findViewById(R.id.tvContactName);
            tvPhoneNumber = itemView.findViewById(R.id.tvPhoneNumber);
            tvTime = itemView.findViewById(R.id.tvTime);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
        }
    }
}
